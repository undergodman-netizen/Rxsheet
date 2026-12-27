package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.TemplateDrug
import com.example.domain.clinical.engine.ClinicalCrossLinkMatcher
import com.example.domain.clinical.engine.PrescriptionDraftComposer
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.CrossLinkTarget
import com.example.domain.repository.ClinicalLookupRepository
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.JanAushadhiRepository
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.text.DrugNormalizer
import com.example.domain.usecase.SearchDrugsUseCase
import com.example.ui.shared.DrugPickerDelegate
import com.example.ui.shared.PrescriptionEditorAction
import com.example.ui.shared.PrescriptionEditorDelegate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Feature ViewModel for the Quick OPD Prescribing workspace.
 * Delegates drug picker search to [DrugPickerDelegate] and prescription mutations to
 * [PrescriptionEditorDelegate] + [ActiveConsultationStore].
 */
class QuickOpdViewModel(
    private val quickRxRepository: QuickRxRepository?,
    private val clinicalLookupRepository: ClinicalLookupRepository,
    private val sessionStore: ActiveConsultationStore,
    private val searchDrugsUseCase: SearchDrugsUseCase,
    private val janAushadhiRepository: JanAushadhiRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        QuickOpdUiState(
            patientName = sessionStore.state.value.patientName,
            patientContext = sessionStore.state.value.patientContext,
            prescriptionDraft = sessionStore.state.value.prescriptionDraft,
            validationResult = sessionStore.state.value.validationResult
        )
    )
    val uiState: StateFlow<QuickOpdUiState> = _uiState.asStateFlow()

    private val drugPickerDelegate = DrugPickerDelegate(
        searchDrugsUseCase = searchDrugsUseCase,
        scope = viewModelScope,
        activeOnlyProvider = { true }
    )
    private val editorDelegate = PrescriptionEditorDelegate(
        sessionStore = sessionStore,
        searchDrugsUseCase = searchDrugsUseCase,
        scope = viewModelScope
    )

    private var diagnosisSearchJob: Job? = null
    private var inspectCrossLinkJob: Job? = null
    private var drugBrandResolutionJob: Job? = null
    private var preloadedTemplateId: Long? = null
    private var preloadedInspectTemplateId: Long? = null

    init {
        viewModelScope.launch {
            sessionStore.state.collect { session ->
                _uiState.update {
                    it.copy(
                        patientName = session.patientName,
                        patientContext = session.patientContext,
                        prescriptionDraft = session.prescriptionDraft,
                        validationResult = session.validationResult
                    )
                }
            }
        }

        viewModelScope.launch {
            drugPickerDelegate.state.collect { picker ->
                _uiState.update {
                    it.copy(
                        drugPickerQuery = picker.query,
                        drugPickerResults = picker.results,
                        drugPickerRecents = picker.recents,
                        drugPickerStaples = picker.staples,
                        isSearchingDrugs = picker.isSearching,
                        catalogInitState = picker.catalogInitState
                    )
                }
            }
        }

        quickRxRepository?.let { repo ->
            viewModelScope.launch {
                repo.observeTopTemplates(200).collect { templates ->
                    _uiState.update {
                        it.copy(
                            myTopTemplates = templates,
                            recentTemplates = templates.sortedByDescending { t -> t.lastUsedAt }
                        )
                    }
                    val targetId = preloadedTemplateId
                    if (targetId != null) {
                        templates.firstOrNull { it.id == targetId }?.let { match ->
                            preloadedTemplateId = null
                            selectTemplate(match)
                        }
                    }
                    val inspectTargetId = preloadedInspectTemplateId
                    if (inspectTargetId != null) {
                        templates.firstOrNull { it.id == inspectTargetId }?.let { match ->
                            preloadedInspectTemplateId = null
                            resolveCrossLinksForInspectedTemplate(match)
                        }
                    }
                }
            }
        }
    }

    fun selectTemplateById(templateId: Long) {
        val cached = _uiState.value.myTopTemplates.firstOrNull { it.id == templateId }
        if (cached != null) {
            selectTemplate(cached)
        } else {
            preloadedTemplateId = templateId
        }
    }

    fun inspectTemplateById(templateId: Long?) {
        inspectCrossLinkJob?.cancel()
        if (templateId == null) {
            preloadedInspectTemplateId = null
            _uiState.update {
                it.copy(
                    inspectedTemplateId = null,
                    linkedBodhiCondition = null,
                    differentialLinks = emptyMap(),
                    inspectedTemplateDrug = null,
                    inspectedDrugBrands = null,
                    inspectedJanAushadhiMatches = emptyList(),
                    isLoadingDrugBrands = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                inspectedTemplateId = templateId,
                linkedBodhiCondition = null,
                differentialLinks = emptyMap(),
                inspectedTemplateDrug = null,
                inspectedDrugBrands = null,
                inspectedJanAushadhiMatches = emptyList(),
                isLoadingDrugBrands = false
            )
        }

        val cached = _uiState.value.myTopTemplates.firstOrNull { it.id == templateId }
        if (cached != null) {
            resolveCrossLinksForInspectedTemplate(cached)
        } else {
            preloadedInspectTemplateId = templateId
        }
    }

    fun onAction(action: QuickOpdAction) {
        when (action) {
            QuickOpdAction.OpenPatientContext -> sessionStore.openPatientContextSheet()
            is QuickOpdAction.UpdatePatientName -> sessionStore.updatePatientName(action.name)
            is QuickOpdAction.UpdatePatientContext -> sessionStore.updatePatientContext(action.context)
            is QuickOpdAction.DiagnosisQueryChanged -> searchDiagnoses(action.query)
            is QuickOpdAction.InspectTemplate -> inspectTemplateById(action.templateId)
            is QuickOpdAction.InspectTemplateDrug -> inspectTemplateDrug(action.drug)
            QuickOpdAction.ClearInspectedTemplateDrug -> {
                drugBrandResolutionJob?.cancel()
                _uiState.update {
                    it.copy(
                        inspectedTemplateDrug = null,
                        inspectedDrugBrands = null,
                        inspectedJanAushadhiMatches = emptyList(),
                        isLoadingDrugBrands = false
                    )
                }
            }
            is QuickOpdAction.AddTemplateDrugToRx -> {
                sessionStore.addTemplateDrug(
                    template = action.template,
                    templateDrug = action.drug,
                    brand = action.selectedBrand
                )
            }
            is QuickOpdAction.SelectTemplate -> selectTemplate(action.template)
            is QuickOpdAction.DeleteTemplate -> {
                viewModelScope.launch { quickRxRepository?.deleteTemplate(action.templateId) }
            }
            is QuickOpdAction.SelectBodhiCondition -> selectBodhiCondition(action.condition)
            is QuickOpdAction.CreateCustomDiagnosis -> createCustomDiagnosis(action.diagnosisName)
            QuickOpdAction.SwitchDiagnosis -> {
                clearSearchUi()
                sessionStore.clearDraft(clearPatientName = false)
            }
            QuickOpdAction.ToggleDiagnosisConfirmed ->
                editorDelegate.dispatch(PrescriptionEditorAction.ToggleDiagnosisConfirmed())
            is QuickOpdAction.UpdatePrescriptionItem ->
                editorDelegate.dispatch(PrescriptionEditorAction.UpdateItem(action.item))
            is QuickOpdAction.VerifyPrescriptionItem ->
                editorDelegate.dispatch(PrescriptionEditorAction.VerifyItem(action.itemId))
            is QuickOpdAction.RemovePrescriptionItem ->
                editorDelegate.dispatch(PrescriptionEditorAction.RemoveItem(action.itemId))
            is QuickOpdAction.PromoteConditionalDrug ->
                editorDelegate.dispatch(PrescriptionEditorAction.PromoteConditionalDrug(action.drug))
            is QuickOpdAction.SwapBrandForPrescriptionItem ->
                editorDelegate.dispatch(PrescriptionEditorAction.SwapBrand(action.itemId, action.drug))
            is QuickOpdAction.ToggleStatInjectable ->
                editorDelegate.dispatch(PrescriptionEditorAction.ToggleInjectable(action.injectableId))
            is QuickOpdAction.ToggleDaycareDrip ->
                editorDelegate.dispatch(PrescriptionEditorAction.ToggleDrip(action.dripId))
            is QuickOpdAction.ToggleClinicProcedure ->
                editorDelegate.dispatch(PrescriptionEditorAction.ToggleProcedure(action.procedure))
            is QuickOpdAction.ToggleInvestigationChip ->
                editorDelegate.dispatch(PrescriptionEditorAction.ToggleLab(action.labName))
            is QuickOpdAction.AddCustomPrescriptionItem -> editorDelegate.dispatch(
                PrescriptionEditorAction.AddCustomItem(
                    medicineName = action.medicineName,
                    composition = action.composition,
                    doseStrength = action.doseStrength,
                    route = action.route,
                    frequency = action.frequency,
                    duration = action.duration,
                    instructions = action.instructions,
                    therapyRole = action.therapyRole
                )
            )
            is QuickOpdAction.DrugPickerQueryChanged -> drugPickerDelegate.onQueryChanged(action.query)
            is QuickOpdAction.AddCatalogDrugItem -> editorDelegate.dispatch(
                PrescriptionEditorAction.AddCatalogDrug(
                    drug = action.drug,
                    doseStrength = action.doseStrength,
                    route = action.route,
                    frequency = action.frequency,
                    duration = action.duration,
                    instructions = action.instructions,
                    therapyRole = action.therapyRole
                )
            )
            is QuickOpdAction.AddInvestigation ->
                editorDelegate.dispatch(PrescriptionEditorAction.AddInvestigation(action.labName))
            is QuickOpdAction.RemoveInvestigation ->
                editorDelegate.dispatch(PrescriptionEditorAction.RemoveInvestigation(action.labName))
            is QuickOpdAction.UpdateFollowUpPlan ->
                editorDelegate.dispatch(PrescriptionEditorAction.UpdateFollowUp(action.plan))
            is QuickOpdAction.UpdateClinicianNotes ->
                editorDelegate.dispatch(PrescriptionEditorAction.UpdateNotes(action.notes))
            QuickOpdAction.ApprovePrescription ->
                editorDelegate.dispatch(PrescriptionEditorAction.Approve)
            QuickOpdAction.DismissValidationResult ->
                sessionStore.clearValidationResult()
            QuickOpdAction.NextPatient -> {
                clearSearchUi()
                drugPickerDelegate.clear()
                sessionStore.clearDraft(clearPatientName = true)
            }
            is QuickOpdAction.SaveAsTemplate -> saveCurrentDraftAsTemplate(action.templateName)
        }
    }

    fun formatPrescriptionText(): String = sessionStore.formatCurrentPrescriptionText()

    private fun searchDiagnoses(query: String) {
        _uiState.update { it.copy(diagnosisQuery = query) }
        diagnosisSearchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update {
                it.copy(templateSuggestions = emptyList(), bodhiConditionSuggestions = emptyList())
            }
            return
        }
        diagnosisSearchJob = viewModelScope.launch {
            delay(80L)
            val templates = quickRxRepository?.searchTemplates(query, limit = 100).orEmpty()
            val conditions = clinicalLookupRepository.searchConditionsByDiagnosis(query, limit = 15).first()
            _uiState.update { state ->
                if (state.diagnosisQuery == query) {
                    state.copy(
                        templateSuggestions = templates,
                        bodhiConditionSuggestions = conditions
                    )
                } else state
            }
        }
    }

    private fun selectTemplate(template: OpdTemplate) {
        viewModelScope.launch {
            quickRxRepository?.incrementUseCount(template.id)
            val draft = PrescriptionDraftComposer.fromTemplate(
                template = template,
                patientContext = sessionStore.state.value.patientContext
            )
            clearSearchUi()
            sessionStore.setDraft(draft)
        }
    }

    private fun selectBodhiCondition(condition: BodhiConditionMatch) {
        viewModelScope.launch {
            val ctx = sessionStore.state.value.patientContext
            val baseDraft = PrescriptionDraftComposer.createInitialDraft(condition, ctx)
            val generics = clinicalLookupRepository.observeGenericsForCondition(condition.conditionId).first()
            val items = generics.take(2).mapIndexed { idx, gen ->
                PrescriptionDraftComposer.buildStructuredItem(
                    generic = gen,
                    brand = null,
                    itemId = sessionStore.nextItemId("quick_gen_$idx")
                )
            }
            clearSearchUi()
            sessionStore.setDraft(baseDraft.copy(items = items))
        }
    }

    private fun createCustomDiagnosis(diagnosisName: String) {
        val clean = diagnosisName.trim()
        if (clean.isEmpty()) return
        val draft = PrescriptionDraftComposer.createCustomDraft(
            diagnosisName = clean,
            patientContext = sessionStore.state.value.patientContext
        )
        clearSearchUi()
        sessionStore.setDraft(draft)
    }

    private fun saveCurrentDraftAsTemplate(templateName: String) {
        val draft = sessionStore.state.value.prescriptionDraft ?: return
        val cleanName = templateName.trim().ifEmpty { draft.conditionName }
        viewModelScope.launch {
            val template = PrescriptionDraftComposer.toTemplate(draft, cleanName)
            quickRxRepository?.saveTemplate(template)
        }
    }

    private fun resolveCrossLinksForInspectedTemplate(template: OpdTemplate) {
        inspectCrossLinkJob?.cancel()
        inspectCrossLinkJob = viewModelScope.launch {
            val directCondition = template.conditionId
                ?.takeIf { it > 0L }
                ?.let { clinicalLookupRepository.getConditionById(it) }
            val matchedBodhi = directCondition ?: clinicalLookupRepository.findBestConditionMatch(
                diagnosisName = template.diagnosisName,
                aliases = template.aliases + template.bodhiMappingTags
            )

            val allTemplates = _uiState.value.myTopTemplates
            val diffLinks = buildMap<String, CrossLinkTarget> {
                template.differentialDiagnoses.forEach { diff ->
                    val diffOpd = ClinicalCrossLinkMatcher.findMatchingOpdTemplate(
                        label = diff,
                        templates = allTemplates
                    )?.takeIf { it.id != template.id }
                    if (diffOpd != null) {
                        put(
                            diff,
                            CrossLinkTarget.OpdProtocol(
                                templateId = diffOpd.id,
                                label = diffOpd.diagnosisName
                            )
                        )
                    } else {
                        val diffBodhi = clinicalLookupRepository.findBestConditionMatch(diff)
                        if (diffBodhi != null) {
                            put(
                                diff,
                                CrossLinkTarget.BodhiCondition(
                                    conditionId = diffBodhi.conditionId,
                                    label = diffBodhi.name
                                )
                            )
                        }
                    }
                }
            }

            _uiState.update { state ->
                if (state.inspectedTemplateId == template.id) {
                    state.copy(
                        linkedBodhiCondition = matchedBodhi,
                        differentialLinks = diffLinks
                    )
                } else state
            }
        }
    }

    private fun inspectTemplateDrug(drug: TemplateDrug) {
        drugBrandResolutionJob?.cancel()
        _uiState.update {
            it.copy(
                inspectedTemplateDrug = drug,
                inspectedDrugBrands = null,
                inspectedJanAushadhiMatches = emptyList(),
                isLoadingDrugBrands = true
            )
        }
        drugBrandResolutionJob = viewModelScope.launch {
            val expandedSaltKeys = (drug.saltSearchKeys + drug.canonicalSaltKey.split('|'))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val brandResolution = clinicalLookupRepository.resolveBrandsForSalt(
                genericName = drug.genericName,
                saltSearchKeys = expandedSaltKeys,
                activeOnly = true,
                limit = 35
            )

            val jaRepo = janAushadhiRepository
            val jaMatches = if (jaRepo != null) {
                val keys = (listOf(drug.genericName) + expandedSaltKeys)
                    .map { DrugNormalizer.normalize(it) }
                    .filter { it.length >= 3 }
                    .distinct()
                val direct = keys.flatMap { key ->
                    runCatching { jaRepo.findByCanonicalSaltKey(key) }.getOrDefault(emptyList())
                }
                val saltQuery = drug.canonicalSaltKey
                    .replace("|", " ")
                    .trim()
                    .ifBlank { expandedSaltKeys.joinToString(" ") }
                val saltSearched = if (direct.isEmpty() && saltQuery.isNotBlank()) {
                    runCatching { jaRepo.search(query = saltQuery) }.getOrDefault(emptyList())
                } else emptyList()
                val fallback = if (direct.isEmpty() && saltSearched.isEmpty()) {
                    runCatching { jaRepo.search(query = drug.genericName) }.getOrDefault(emptyList())
                } else emptyList()
                (direct + saltSearched + fallback).distinctBy { it.drugCode }.take(8)
            } else emptyList()

            _uiState.update { state ->
                if (state.inspectedTemplateDrug == drug) {
                    state.copy(
                        inspectedDrugBrands = brandResolution,
                        inspectedJanAushadhiMatches = jaMatches,
                        isLoadingDrugBrands = false
                    )
                } else state
            }
        }
    }

    private fun clearSearchUi() {
        _uiState.update {
            it.copy(
                diagnosisQuery = "",
                templateSuggestions = emptyList(),
                bodhiConditionSuggestions = emptyList()
            )
        }
    }
}

class QuickOpdViewModelFactory(
    private val quickRxRepository: QuickRxRepository?,
    private val clinicalLookupRepository: ClinicalLookupRepository,
    private val sessionStore: ActiveConsultationStore,
    private val searchDrugsUseCase: SearchDrugsUseCase,
    private val janAushadhiRepository: JanAushadhiRepository? = null
) : ViewModelProvider.Factory {
    constructor(
        quickRxRepository: QuickRxRepository?,
        clinicalLookupRepository: ClinicalLookupRepository,
        drugRepository: DrugRepository,
        recentDrugRepository: RecentDrugRepository,
        sessionStore: ActiveConsultationStore,
        janAushadhiRepository: JanAushadhiRepository? = null
    ) : this(
        quickRxRepository = quickRxRepository,
        clinicalLookupRepository = clinicalLookupRepository,
        sessionStore = sessionStore,
        searchDrugsUseCase = SearchDrugsUseCase(drugRepository, recentDrugRepository),
        janAushadhiRepository = janAushadhiRepository
    )

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(QuickOpdViewModel::class.java)) {
            return QuickOpdViewModel(
                quickRxRepository = quickRxRepository,
                clinicalLookupRepository = clinicalLookupRepository,
                sessionStore = sessionStore,
                searchDrugsUseCase = searchDrugsUseCase,
                janAushadhiRepository = janAushadhiRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
