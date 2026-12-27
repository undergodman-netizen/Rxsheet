package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.engine.PediatricDoseCalculator
import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.model.Drug
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.DrugSearchScope
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.usecase.SearchDrugsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Feature ViewModel backing the clinical utility workspaces:
 * - Standalone Safety Sandbox (using [PrescriptionSafetyEngine] & [SearchDrugsUseCase])
 * - Pediatric Weight-Based Dose Calculator (using [PediatricDoseCalculator], appending to active Rx)
 * - My Templates Manager (with live Room observation and template deletion)
 * - Recent Finalized Rx Log (with one-tap reload into Quick OPD and PDF sharing)
 */
class ClinicalToolsViewModel(
    private val quickRxRepository: QuickRxRepository?,
    private val searchDrugsUseCase: SearchDrugsUseCase,
    private val sessionStore: ActiveConsultationStore,
    private val safetyEngine: PrescriptionSafetyEngine = PrescriptionSafetyEngine.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ClinicalToolsUiState(
            patientContext = sessionStore.state.value.patientContext,
            activePrescriptionDraft = sessionStore.state.value.prescriptionDraft,
            sandboxItems = sessionStore.state.value.prescriptionDraft?.items.orEmpty(),
            sandboxAlerts = safetyEngine.evaluatePrescription(
                sessionStore.state.value.prescriptionDraft?.items.orEmpty(),
                sessionStore.state.value.patientContext
            ),
            recentFinalizedRxs = sessionStore.state.value.recentFinalizedRxs
        )
    )
    val uiState: StateFlow<ClinicalToolsUiState> = _uiState.asStateFlow()

    private var safetySearchJob: Job? = null

    init {
        viewModelScope.launch {
            sessionStore.state.collect { session ->
                _uiState.update { current ->
                    current.copy(
                        patientContext = session.patientContext,
                        activePrescriptionDraft = session.prescriptionDraft,
                        recentFinalizedRxs = session.recentFinalizedRxs,
                        sandboxAlerts = safetyEngine.evaluatePrescription(
                            current.sandboxItems,
                            session.patientContext
                        )
                    )
                }
            }
        }

        quickRxRepository?.let { repo ->
            viewModelScope.launch {
                repo.observeTopTemplates(200).collect { templates ->
                    _uiState.update { it.copy(templates = templates) }
                }
            }
        }
    }

    fun onAction(action: ClinicalToolsAction) {
        when (action) {
            ClinicalToolsAction.SyncSandboxFromActiveDraft -> {
                val activeItems = sessionStore.state.value.prescriptionDraft?.items.orEmpty()
                val ctx = sessionStore.state.value.patientContext
                _uiState.update {
                    it.copy(
                        sandboxItems = activeItems,
                        sandboxAlerts = safetyEngine.evaluatePrescription(activeItems, ctx)
                    )
                }
            }

            is ClinicalToolsAction.SafetySearchQueryChanged -> searchSafetyDrugs(action.query)

            is ClinicalToolsAction.AddDrugToSandbox -> addDrugToSandbox(action.drug)

            is ClinicalToolsAction.RemoveDrugFromSandbox -> {
                _uiState.update { current ->
                    val updated = current.sandboxItems.filterNot { it.id == action.itemId }
                    current.copy(
                        sandboxItems = updated,
                        sandboxAlerts = safetyEngine.evaluatePrescription(updated, current.patientContext)
                    )
                }
            }

            ClinicalToolsAction.ClearSandbox -> {
                _uiState.update {
                    it.copy(sandboxItems = emptyList(), sandboxAlerts = emptyList())
                }
            }

            is ClinicalToolsAction.UpdatePatientContext -> {
                sessionStore.updatePatientContext(action.context)
            }

            is ClinicalToolsAction.WeightInputChanged -> {
                val cleaned = action.input.filter { it.isDigit() || it == '.' }
                _uiState.update { current ->
                    recalculateDose(current.copy(weightKgInput = cleaned))
                }
            }

            is ClinicalToolsAction.SelectPediatricPreset -> {
                _uiState.update { current ->
                    val updated = current.copy(
                        selectedPreset = action.preset,
                        selectedStrengthMgPer5Ml = action.preset.availableStrengthsMgPer5Ml.first(),
                        customMgPerKgInput = action.preset.defaultMgPerKg.toString()
                    )
                    recalculateDose(updated)
                }
            }

            is ClinicalToolsAction.SelectSuspensionStrength -> {
                _uiState.update { current ->
                    recalculateDose(current.copy(selectedStrengthMgPer5Ml = action.strengthMgPer5Ml))
                }
            }

            is ClinicalToolsAction.CustomMgPerKgChanged -> {
                val cleaned = action.input.filter { it.isDigit() || it == '.' }
                _uiState.update { current ->
                    recalculateDose(current.copy(customMgPerKgInput = cleaned))
                }
            }

            ClinicalToolsAction.AddCalculatedDoseToActiveRx -> {
                val calculation = _uiState.value.doseCalculation
                val item = PediatricDoseCalculator.toPrescriptionItem(
                    calculation = calculation,
                    itemId = sessionStore.nextItemId("dose_calc")
                )
                sessionStore.appendCalculatedItem(item)
            }

            is ClinicalToolsAction.DeleteTemplate -> {
                viewModelScope.launch {
                    quickRxRepository?.deleteTemplate(action.templateId)
                }
            }

            is ClinicalToolsAction.ReloadFinalizedDraft -> {
                sessionStore.reloadFinalizedDraft(action.draft, action.patientName)
            }
        }
    }

    private fun searchSafetyDrugs(query: String) {
        _uiState.update { it.copy(safetyDrugQuery = query) }
        safetySearchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(safetyDrugResults = emptyList()) }
            return
        }
        safetySearchJob = viewModelScope.launch {
            delay(100L)
            try {
                val result = searchDrugsUseCase.search(
                    query = query.trim(),
                    activeOnly = true,
                    recentsOnly = false,
                    limit = 20,
                    scope = DrugSearchScope.ALL
                )
                val activeItems = result.items.filterNot { it.isDiscontinued }
                _uiState.update { current ->
                    if (current.safetyDrugQuery == query) {
                        current.copy(safetyDrugResults = activeItems)
                    } else current
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Ignore transient search error in sandbox query
            }
        }
    }

    private fun addDrugToSandbox(drug: Drug) {
        _uiState.update { current ->
            val cleanGeneric = drug.compositionParts
                .joinToString(" + ") { it.saltName }
                .ifBlank { drug.composition.ifBlank { drug.name } }
            val item = PrescriptionItem(
                id = sessionStore.nextItemId("sandbox"),
                genericName = cleanGeneric,
                brandName = drug.name,
                brandId = drug.id,
                composition = drug.composition.ifBlank { drug.name },
                doseStrength = drug.packSizeLabel,
                route = "PO",
                frequency = "OD",
                duration = "5 days",
                instructions = "",
                therapyRole = "Check",
                isDoseVerifiedByClinician = true
            )
            val updated = current.sandboxItems + item
            current.copy(
                sandboxItems = updated,
                sandboxAlerts = safetyEngine.evaluatePrescription(updated, current.patientContext),
                safetyDrugQuery = "",
                safetyDrugResults = emptyList()
            )
        }
    }

    private fun recalculateDose(state: ClinicalToolsUiState): ClinicalToolsUiState {
        val weight = state.weightKgInput.toDoubleOrNull() ?: 0.0
        val mgPerKg = state.customMgPerKgInput.toDoubleOrNull() ?: state.selectedPreset.defaultMgPerKg
        val calculation = PediatricDoseCalculator.calculate(
            preset = state.selectedPreset,
            weightKg = weight,
            mgPerKg = mgPerKg,
            strengthMgPer5Ml = state.selectedStrengthMgPer5Ml
        )
        return state.copy(doseCalculation = calculation)
    }
}

class ClinicalToolsViewModelFactory(
    private val quickRxRepository: QuickRxRepository?,
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository,
    private val sessionStore: ActiveConsultationStore,
    private val safetyEngine: PrescriptionSafetyEngine = PrescriptionSafetyEngine.Default,
    private val searchDrugsUseCase: SearchDrugsUseCase = SearchDrugsUseCase(drugRepository, recentDrugRepository)
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ClinicalToolsViewModel::class.java)) {
            return ClinicalToolsViewModel(
                quickRxRepository = quickRxRepository,
                searchDrugsUseCase = searchDrugsUseCase,
                sessionStore = sessionStore,
                safetyEngine = safetyEngine
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
