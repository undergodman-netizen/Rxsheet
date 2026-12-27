package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.FinalizedPrescription
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.TemplateDrug
import com.example.domain.clinical.engine.DosingQuantityCalculator
import com.example.domain.clinical.engine.ManagementGuidanceEngine
import com.example.domain.clinical.engine.PrescriptionDraftComposer
import com.example.domain.clinical.engine.PrescriptionFormatter
import com.example.domain.clinical.engine.SmartDosingDefaultsEngine
import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.clinical.safety.PrescriptionValidationEngine
import com.example.domain.clinical.safety.PrescriptionValidationResult
import com.example.domain.format.PriceFormatter
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.Drug
import com.example.domain.model.SuggestedGeneric
import com.example.domain.model.UserPreferences
import com.example.domain.repository.PrescriptionHistoryRepository
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.UserPreferencesRepository
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class RecentFinalizedRx(
    val id: String,
    val timestamp: Long,
    val patientName: String,
    val diagnosisLabel: String,
    val specialty: String,
    val itemCount: Int,
    val draft: OpdPrescriptionDraft,
    val formattedText: String,
    val patientContext: ClinicalPatientContext = ClinicalPatientContext()
)

@Immutable
data class ClinicalSessionState(
    val clinicianName: String = UserPreferences.DEFAULT_CLINICIAN_NAME,
    val clinicSubtitle: String = UserPreferences.DEFAULT_CLINIC_SUBTITLE,
    val clinicalDisclaimerAccepted: Boolean? = null,
    val patientName: String = "",
    val patientContext: ClinicalPatientContext = ClinicalPatientContext(),
    val prescriptionDraft: OpdPrescriptionDraft? = null,
    val recentFinalizedRxs: List<RecentFinalizedRx> = emptyList(),
    val validationResult: PrescriptionValidationResult? = null
)

typealias ClinicalSessionStore = ActiveConsultationStore

/**
 * Single source of truth for cross-workspace clinical consultation state:
 * active patient context, live OPD prescription draft (persisted via Room),
 * clinician header metadata (DataStore), and finalized prescription history (Room).
 */
class ActiveConsultationStore(
    private val quickRxRepository: QuickRxRepository? = null,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val prescriptionHistoryRepository: PrescriptionHistoryRepository? = null,
    private val safetyEngine: PrescriptionSafetyEngine = PrescriptionSafetyEngine.Default,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val quickRxRepositoryProvider: (() -> QuickRxRepository)? = quickRxRepository?.let { { it } },
    private val prescriptionHistoryRepositoryProvider: (() -> PrescriptionHistoryRepository)? = prescriptionHistoryRepository?.let { { it } }
) {
    private val _state = MutableStateFlow(ClinicalSessionState())
    val state: StateFlow<ClinicalSessionState> = _state.asStateFlow()

    private val _openPatientContextRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openPatientContextRequests: SharedFlow<Unit> = _openPatientContextRequests.asSharedFlow()

    private val rxItemIdCounter = AtomicLong(1L)
    private var persistDraftJob: Job? = null

    init {
        userPreferencesRepository?.let { repo ->
            scope.launch {
                repo.preferencesFlow.collect { prefs ->
                    _state.update {
                        it.copy(
                            clinicianName = prefs.clinicianName,
                            clinicSubtitle = prefs.clinicSubtitle,
                            clinicalDisclaimerAccepted = prefs.clinicalDisclaimerAccepted
                        )
                    }
                }
            }
        }

        quickRxRepositoryProvider?.let { provider ->
            scope.launch(ioDispatcher) {
                provider().observeActiveDraft().collect { container ->
                    if (container != null && _state.value.prescriptionDraft == null) {
                        _state.update {
                            it.copy(
                                patientName = container.patientName,
                                patientContext = container.patientContext,
                                prescriptionDraft = container.draft
                            )
                        }
                    }
                }
            }
        }

        prescriptionHistoryRepositoryProvider?.let { provider ->
            scope.launch(ioDispatcher) {
                provider().observeRecent(limit = 50).collect { entries ->
                    val mapped = entries.map { entry ->
                        RecentFinalizedRx(
                            id = entry.id,
                            timestamp = entry.createdAtMs,
                            patientName = entry.patientName,
                            diagnosisLabel = entry.diagnosisLabel,
                            specialty = entry.specialty,
                            itemCount = entry.itemCount,
                            draft = entry.draft,
                            formattedText = entry.formattedText,
                            patientContext = entry.patientContext
                        )
                    }
                    _state.update { it.copy(recentFinalizedRxs = mapped) }
                }
            }
        }
    }

    fun nextItemId(prefix: String = "rx"): String = "${prefix}_${rxItemIdCounter.getAndIncrement()}"

    fun openPatientContextSheet() {
        _openPatientContextRequests.tryEmit(Unit)
    }

    fun acceptClinicalDisclaimer() {
        _state.update { it.copy(clinicalDisclaimerAccepted = true) }
        userPreferencesRepository?.let { repo ->
            scope.launch(ioDispatcher) {
                repo.setClinicalDisclaimerAccepted(true)
            }
        }
    }

    fun clearValidationResult() {
        _state.update { it.copy(validationResult = null) }
    }

    fun updatePatientContext(context: ClinicalPatientContext) {
        updatePatientContextAndName(context = context, patientName = _state.value.patientName)
    }

    fun updatePatientContextAndName(context: ClinicalPatientContext, patientName: String) {
        _state.update { current ->
            val updatedDraft = current.prescriptionDraft?.let { draft ->
                draft.copy(
                    safetyAlerts = safetyEngine.evaluatePrescription(draft.items, context),
                    isClinicianApproved = false
                )
            }
            current.copy(
                patientName = patientName.trim(),
                patientContext = context,
                prescriptionDraft = updatedDraft,
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun updatePatientName(name: String) {
        _state.update { it.copy(patientName = name) }
        persistActiveDraft(debounced = true)
    }

    fun setDraft(draft: OpdPrescriptionDraft?) {
        _state.update { current ->
            val evaluated = draft?.let {
                it.copy(safetyAlerts = safetyEngine.evaluatePrescription(it.items, current.patientContext))
            }
            current.copy(prescriptionDraft = evaluated, validationResult = null)
        }
        if (draft == null) {
            clearPersistedDraft()
        } else {
            persistActiveDraft()
        }
    }

    fun clearDraft(clearPatientName: Boolean = false) {
        _state.update {
            it.copy(
                patientName = if (clearPatientName) "" else it.patientName,
                prescriptionDraft = null,
                validationResult = null
            )
        }
        clearPersistedDraft()
    }

    fun selectOrMergeConditionDraft(
        condition: BodhiConditionMatch,
        forceMerge: Boolean
    ): OpdPrescriptionDraft {
        var resultDraft: OpdPrescriptionDraft? = null
        _state.update { current ->
            val existing = current.prescriptionDraft
            val nextDraft = when {
                existing == null ->
                    PrescriptionDraftComposer.createInitialDraft(condition, current.patientContext)
                existing.conditionId == condition.conditionId -> existing
                forceMerge || existing.items.isNotEmpty() || existing.additionalDiagnoses.isNotEmpty() ->
                    PrescriptionDraftComposer.mergeConditionIntoDraft(existing, condition, current.patientContext)
                else ->
                    PrescriptionDraftComposer.createInitialDraft(condition, current.patientContext)
            }
            resultDraft = nextDraft
            current.copy(prescriptionDraft = nextDraft, validationResult = null)
        }
        persistActiveDraft()
        return requireNotNull(resultDraft)
    }

    fun refineDraftSubtype(
        currentCondition: BodhiConditionMatch?,
        subtype: BodhiConditionMatch
    ) {
        _state.update { current ->
            val existing = current.prescriptionDraft
            val guidance = ManagementGuidanceEngine.generate(subtype, current.patientContext)
            val updatedDraft = if (existing != null) {
                val mergedLabs = (guidance.recommendedInvestigations + existing.investigations).distinct().take(8)
                if (currentCondition == null || existing.conditionId == currentCondition.conditionId) {
                    existing.copy(
                        conditionId = subtype.conditionId,
                        conditionName = subtype.name,
                        specialty = subtype.specialty,
                        investigations = mergedLabs,
                        precautionsAndRedFlags = (guidance.precautionsAndRedFlags + existing.precautionsAndRedFlags)
                            .distinct().take(6),
                        isClinicianApproved = false
                    )
                } else {
                    val updatedAdditional = existing.additionalDiagnoses.map { entry ->
                        if (entry.conditionId == currentCondition.conditionId) {
                            entry.copy(
                                conditionId = subtype.conditionId,
                                conditionName = subtype.name,
                                specialty = subtype.specialty
                            )
                        } else entry
                    }
                    existing.copy(
                        additionalDiagnoses = updatedAdditional,
                        investigations = mergedLabs,
                        isClinicianApproved = false
                    )
                }
            } else {
                PrescriptionDraftComposer.createInitialDraft(subtype, current.patientContext)
            }
            current.copy(prescriptionDraft = updatedDraft, validationResult = null)
        }
        persistActiveDraft()
    }

    fun removeAdditionalDiagnosis(conditionId: Long) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            current.copy(
                prescriptionDraft = draft.copy(
                    additionalDiagnoses = draft.additionalDiagnoses.filterNot { it.conditionId == conditionId },
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun toggleDiagnosisConfirmed(fallbackCondition: BodhiConditionMatch? = null) {
        _state.update { current ->
            val draft = current.prescriptionDraft
                ?: fallbackCondition?.let { PrescriptionDraftComposer.createInitialDraft(it, current.patientContext) }
                ?: return@update current
            val nextConfirmed = !draft.isDiagnosisConfirmed
            current.copy(
                prescriptionDraft = draft.copy(
                    isDiagnosisConfirmed = nextConfirmed,
                    isClinicianApproved = if (!nextConfirmed) false else draft.isClinicianApproved
                )
            )
        }
        persistActiveDraft()
    }

    fun addBrandItem(
        condition: BodhiConditionMatch,
        generic: SuggestedGeneric,
        brand: Drug
    ) {
        _state.update { current ->
            val baseDraft = current.prescriptionDraft
                ?: PrescriptionDraftComposer.createInitialDraft(condition, current.patientContext)
            if (baseDraft.items.any { it.brandId == brand.id }) return@update current
            val item = PrescriptionDraftComposer.buildStructuredItem(generic, brand, nextItemId())
            val items = baseDraft.items + item
            current.copy(
                prescriptionDraft = baseDraft.copy(
                    items = items,
                    safetyAlerts = safetyEngine.evaluatePrescription(items, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun addGenericItem(
        condition: BodhiConditionMatch,
        generic: SuggestedGeneric
    ) {
        _state.update { current ->
            val baseDraft = current.prescriptionDraft
                ?: PrescriptionDraftComposer.createInitialDraft(condition, current.patientContext)
            val item = PrescriptionDraftComposer.buildStructuredItem(generic, null, nextItemId())
            val items = baseDraft.items + item
            current.copy(
                prescriptionDraft = baseDraft.copy(
                    items = items,
                    safetyAlerts = safetyEngine.evaluatePrescription(items, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun addTemplateDrug(
        template: OpdTemplate,
        templateDrug: TemplateDrug,
        brand: Drug? = null
    ) {
        _state.update { current ->
            val baseDraft = current.prescriptionDraft
                ?: PrescriptionDraftComposer.fromTemplate(
                    template = template,
                    patientContext = current.patientContext
                ).let { templateDraft ->
                    templateDraft.copy(
                        items = emptyList(),
                        conditionalDrugs = template.items,
                        safetyAlerts = emptyList()
                    )
                }

            if (brand != null && baseDraft.items.any { it.brandId == brand.id }) {
                return@update current
            }
            if (brand == null && baseDraft.items.any {
                    it.genericName.equals(templateDrug.genericName, ignoreCase = true) &&
                        it.doseStrength.equals(templateDrug.doseStrength, ignoreCase = true) &&
                        it.brandId == null
                }
            ) {
                return@update current
            }

            val baseItem = PrescriptionDraftComposer.templateDrugToPrescriptionItem(
                td = templateDrug,
                itemId = nextItemId("tmpl_drug")
            )
            val finalItem = if (brand != null) {
                baseItem.copy(
                    brandName = brand.name,
                    brandId = brand.id,
                    composition = brand.composition.ifBlank { baseItem.composition },
                    mrpFormatted = PriceFormatter.formatInr(brand.priceInr)
                )
            } else {
                baseItem
            }

            val updatedConditional = baseDraft.conditionalDrugs.filterNot {
                it.genericName.equals(templateDrug.genericName, ignoreCase = true) &&
                    it.doseStrength.equals(templateDrug.doseStrength, ignoreCase = true)
            }
            val updatedItems = baseDraft.items + finalItem
            current.copy(
                prescriptionDraft = baseDraft.copy(
                    items = updatedItems,
                    conditionalDrugs = updatedConditional,
                    safetyAlerts = safetyEngine.evaluatePrescription(updatedItems, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun swapGenericInDraft(
        conflictingGeneric: SuggestedGeneric,
        safeAlternative: SuggestedGeneric
    ) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val hadConflicting = draft.items.any {
                it.genericName.equals(conflictingGeneric.genericName, ignoreCase = true)
            }
            if (!hadConflicting) return@update current
            val filtered = draft.items.filterNot {
                it.genericName.equals(conflictingGeneric.genericName, ignoreCase = true)
            }
            val replacement = PrescriptionDraftComposer.buildStructuredItem(safeAlternative, null, nextItemId())
            val items = filtered + replacement
            current.copy(
                prescriptionDraft = draft.copy(
                    items = items,
                    safetyAlerts = safetyEngine.evaluatePrescription(items, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun promoteConditionalDrug(conditionalDrug: TemplateDrug) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val newItem = PrescriptionDraftComposer.templateDrugToPrescriptionItem(
                td = conditionalDrug,
                itemId = nextItemId("cond")
            )
            val updatedConditional = draft.conditionalDrugs.filterNot {
                it.genericName == conditionalDrug.genericName &&
                    it.brandName == conditionalDrug.brandName &&
                    it.doseStrength == conditionalDrug.doseStrength
            }
            val updatedItems = draft.items + newItem
            current.copy(
                prescriptionDraft = draft.copy(
                    items = updatedItems,
                    conditionalDrugs = updatedConditional,
                    safetyAlerts = safetyEngine.evaluatePrescription(updatedItems, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun demoteOrRemoveItem(itemId: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val target = draft.items.find { it.id == itemId } ?: return@update current
            val updatedItems = draft.items.filterNot { it.id == itemId }
            val demotedDrug = PrescriptionDraftComposer.prescriptionItemToTemplateDrug(target)
            val alreadyInConditional = draft.conditionalDrugs.any {
                it.genericName.equals(demotedDrug.genericName, ignoreCase = true) &&
                    it.doseStrength.equals(demotedDrug.doseStrength, ignoreCase = true)
            }
            val updatedConditional = if (alreadyInConditional) {
                draft.conditionalDrugs
            } else {
                (draft.conditionalDrugs + demotedDrug).sortedBy { it.sortOrder }
            }
            current.copy(
                prescriptionDraft = draft.copy(
                    items = updatedItems,
                    conditionalDrugs = updatedConditional,
                    safetyAlerts = safetyEngine.evaluatePrescription(updatedItems, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun swapBrandForItem(itemId: String, drug: Drug) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val updatedItems = draft.items.map { item ->
                if (item.id == itemId) {
                    item.copy(
                        brandName = drug.name,
                        brandId = drug.id,
                        composition = drug.composition.ifBlank { item.composition },
                        mrpFormatted = PriceFormatter.formatInr(drug.priceInr)
                    )
                } else item
            }
            current.copy(
                prescriptionDraft = draft.copy(
                    items = updatedItems,
                    safetyAlerts = safetyEngine.evaluatePrescription(updatedItems, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun toggleStatInjectable(injectableId: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val nextIds = if (injectableId in draft.selectedStatInjectableIds) {
                draft.selectedStatInjectableIds - injectableId
            } else {
                draft.selectedStatInjectableIds + injectableId
            }
            current.copy(
                prescriptionDraft = draft.copy(
                    selectedStatInjectableIds = nextIds,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun toggleDaycareDrip(dripId: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val nextIds = if (dripId in draft.selectedDaycareDripIds) {
                draft.selectedDaycareDripIds - dripId
            } else {
                draft.selectedDaycareDripIds + dripId
            }
            current.copy(
                prescriptionDraft = draft.copy(
                    selectedDaycareDripIds = nextIds,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun toggleClinicProcedure(procedure: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val nextProcs = if (procedure in draft.selectedClinicProcedures) {
                draft.selectedClinicProcedures - procedure
            } else {
                draft.selectedClinicProcedures + procedure
            }
            current.copy(
                prescriptionDraft = draft.copy(
                    selectedClinicProcedures = nextProcs,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun toggleDraftInvestigation(labName: String) {
        val clean = labName.trim()
        if (clean.isEmpty()) return
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val exists = draft.investigations.any { it.equals(clean, ignoreCase = true) }
            val nextLabs = if (exists) {
                draft.investigations.filterNot { it.equals(clean, ignoreCase = true) }
            } else {
                draft.investigations + clean
            }
            current.copy(
                prescriptionDraft = draft.copy(
                    investigations = nextLabs,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun addCustomItem(
        medicineName: String,
        composition: String,
        doseStrength: String,
        route: String,
        frequency: String,
        duration: String,
        instructions: String,
        therapyRole: String,
        fallbackCondition: BodhiConditionMatch? = null
    ) {
        addItemInternal(
            brandId = null,
            genericName = medicineName.trim(),
            brandName = medicineName.trim(),
            composition = composition.trim(),
            doseStrength = doseStrength,
            route = route,
            frequency = frequency,
            duration = duration,
            instructions = instructions,
            therapyRole = therapyRole,
            mrpFormatted = null,
            fallbackCondition = fallbackCondition
        )
    }

    fun addCatalogDrugItem(
        drug: Drug,
        doseStrength: String,
        route: String,
        frequency: String,
        duration: String,
        instructions: String,
        therapyRole: String,
        fallbackCondition: BodhiConditionMatch? = null
    ) {
        val cleanGeneric = drug.compositionParts
            .joinToString(" + ") { it.saltName }
            .ifBlank { drug.composition.ifBlank { drug.name } }
        addItemInternal(
            brandId = drug.id,
            genericName = cleanGeneric,
            brandName = drug.name,
            composition = drug.composition.ifBlank { drug.name },
            doseStrength = doseStrength,
            route = route,
            frequency = frequency,
            duration = duration,
            instructions = instructions,
            therapyRole = therapyRole,
            mrpFormatted = PriceFormatter.formatInr(drug.priceInr),
            fallbackCondition = fallbackCondition
        )
    }

    /**
     * Direct <=3-tap Formulary-to-Rx helper: adds a catalog [Drug] with inferred smart dosing
     * defaults to the active OPD draft, automatically creating a general OPD draft if none exists.
     */
    fun addCatalogDrugToActiveDraft(drug: Drug) {
        if (_state.value.prescriptionDraft == null) {
            _state.update { current ->
                current.copy(
                    prescriptionDraft = PrescriptionDraftComposer.createCustomDraft(
                        diagnosisName = "OPD Consultation",
                        specialty = "General OPD",
                        patientContext = current.patientContext
                    ),
                    validationResult = null
                )
            }
        }
        val existingDraft = _state.value.prescriptionDraft
        if (existingDraft?.items?.any { it.brandId == drug.id } == true) return

        val defaults = SmartDosingDefaultsEngine.buildDefaults(drug)
        addCatalogDrugItem(
            drug = drug,
            doseStrength = defaults.doseStrength,
            route = defaults.route,
            frequency = defaults.frequency,
            duration = defaults.duration,
            instructions = defaults.instructions,
            therapyRole = defaults.therapyRole
        )
    }

    fun appendCalculatedItem(
        item: PrescriptionItem,
        defaultDiagnosis: String = "Pediatric OPD Consultation",
        defaultSpecialty: String = "Pediatrics"
    ) {
        _state.update { current ->
            val existing = current.prescriptionDraft
            val baseDraft = existing ?: PrescriptionDraftComposer.createCustomDraft(
                diagnosisName = defaultDiagnosis,
                specialty = defaultSpecialty,
                patientContext = current.patientContext
            )
            val updatedItems = baseDraft.items + item
            current.copy(
                prescriptionDraft = baseDraft.copy(
                    items = updatedItems,
                    safetyAlerts = safetyEngine.evaluatePrescription(updatedItems, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    private fun addItemInternal(
        brandId: Long?,
        genericName: String,
        brandName: String,
        composition: String,
        doseStrength: String,
        route: String,
        frequency: String,
        duration: String,
        instructions: String,
        therapyRole: String,
        mrpFormatted: String?,
        fallbackCondition: BodhiConditionMatch?
    ) {
        val cleanBrand = brandName.trim()
        if (cleanBrand.isEmpty()) return
        _state.update { current ->
            val baseDraft = current.prescriptionDraft
                ?: fallbackCondition?.let { PrescriptionDraftComposer.createInitialDraft(it, current.patientContext) }
                ?: return@update current
            val cleanRoute = route.trim().ifBlank { "PO (Oral)" }
            val formulation = when {
                cleanRoute.contains("IV", ignoreCase = true) ||
                    cleanRoute.contains("IM", ignoreCase = true) -> "Injection"
                cleanBrand.contains("Syp", ignoreCase = true) ||
                    cleanBrand.contains("Syrup", ignoreCase = true) -> "Syrup"
                cleanBrand.contains("Cap", ignoreCase = true) -> "Capsule"
                cleanBrand.contains("Sachet", ignoreCase = true) -> "Sachet"
                else -> "Tablet"
            }
            val cleanFreq = frequency.trim().ifBlank { "1-0-1 (BID)" }
            val cleanDur = duration.trim().ifBlank { "5 days" }
            val cleanInstr = instructions.trim().ifBlank { "After food" }
            val timingCode = if (cleanInstr.contains("before", ignoreCase = true) ||
                cleanInstr.contains("empty stomach", ignoreCase = true)
            ) "BF" else "AF"
            val shorthand = DosingQuantityCalculator.buildIndianShorthand(
                formulation = formulation,
                frequency = cleanFreq,
                timingCode = timingCode,
                duration = cleanDur
            )
            val newItem = PrescriptionItem(
                id = nextItemId(),
                genericName = genericName.ifBlank { cleanBrand },
                brandName = cleanBrand,
                brandId = brandId,
                composition = composition.ifBlank { cleanBrand },
                formulation = formulation,
                layer = therapyRole.trim().ifBlank { "First-Line" },
                doseStrength = doseStrength.trim().ifBlank { "1 unit" },
                route = cleanRoute,
                frequency = cleanFreq,
                duration = cleanDur,
                instructions = cleanInstr,
                therapyRole = therapyRole.trim().ifBlank { "Supportive" },
                mrpFormatted = mrpFormatted,
                isDoseVerifiedByClinician = true,
                indianShorthand = shorthand,
                timingCode = timingCode,
                saltSearchKeys = listOf(genericName.ifBlank { cleanBrand })
            )
            val updatedItems = baseDraft.items + newItem
            current.copy(
                prescriptionDraft = baseDraft.copy(
                    items = updatedItems,
                    safetyAlerts = safetyEngine.evaluatePrescription(updatedItems, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun updateItem(updatedItem: PrescriptionItem) {
        val verified = updatedItem.copy(
            isDoseVerifiedByClinician = !updatedItem.hasUnverifiedPlaceholders
        )
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val updatedItems = draft.items.map { if (it.id == verified.id) verified else it }
            current.copy(
                prescriptionDraft = draft.copy(
                    items = updatedItems,
                    safetyAlerts = safetyEngine.evaluatePrescription(updatedItems, current.patientContext),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun verifyItem(itemId: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val updatedItems = draft.items.map { item ->
                if (item.id == itemId && !item.hasUnverifiedPlaceholders) {
                    item.copy(isDoseVerifiedByClinician = true)
                } else item
            }
            current.copy(
                prescriptionDraft = draft.copy(items = updatedItems),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun removeItem(itemId: String) {
        demoteOrRemoveItem(itemId)
    }

    fun toggleInvestigation(condition: BodhiConditionMatch, labName: String) {
        val clean = labName.trim()
        if (clean.isEmpty()) return
        _state.update { current ->
            val baseDraft = current.prescriptionDraft
                ?: PrescriptionDraftComposer.createInitialDraft(condition, current.patientContext)
            val exists = baseDraft.investigations.any { it.equals(clean, ignoreCase = true) }
            val updatedLabs = if (exists) {
                baseDraft.investigations.filterNot { it.equals(clean, ignoreCase = true) }
            } else {
                baseDraft.investigations + clean
            }
            current.copy(
                prescriptionDraft = baseDraft.copy(
                    investigations = updatedLabs,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun addAllRecommendedLabs(condition: BodhiConditionMatch, extraRecommended: List<String>) {
        _state.update { current ->
            val baseDraft = current.prescriptionDraft
                ?: PrescriptionDraftComposer.createInitialDraft(condition, current.patientContext)
            val recommended = (condition.loincLabs + extraRecommended)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            current.copy(
                prescriptionDraft = baseDraft.copy(
                    investigations = (baseDraft.investigations + recommended).distinct(),
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun addInvestigation(labName: String) {
        val clean = labName.trim()
        if (clean.isEmpty()) return
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            if (draft.investigations.any { it.equals(clean, ignoreCase = true) }) return@update current
            current.copy(
                prescriptionDraft = draft.copy(
                    investigations = draft.investigations + clean,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun removeInvestigation(labName: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            current.copy(
                prescriptionDraft = draft.copy(
                    investigations = draft.investigations.filterNot { it == labName },
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft()
    }

    fun updateFollowUpPlan(plan: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            current.copy(
                prescriptionDraft = draft.copy(
                    followUpPlan = plan,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft(debounced = true)
    }

    fun updateClinicianNotes(notes: String) {
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            current.copy(
                prescriptionDraft = draft.copy(
                    clinicianNotes = notes,
                    isClinicianApproved = false
                )
            )
        }
        persistActiveDraft(debounced = true)
    }

    fun approvePrescription(): Boolean {
        var approved = false
        var persistedEntry: FinalizedPrescription? = null
        _state.update { current ->
            val draft = current.prescriptionDraft ?: return@update current
            val validation = PrescriptionValidationEngine.validateDraft(
                draft = draft,
                patientContext = current.patientContext,
                safetyEngine = safetyEngine
            )
            if (!validation.isValidForApproval) {
                return@update current.copy(validationResult = validation)
            }

            val approvedDraft = draft.copy(
                items = draft.items.map { it.copy(isDoseVerifiedByClinician = true) },
                isDiagnosisConfirmed = true,
                isClinicianApproved = true
            )
            val formatted = PrescriptionFormatter.format(
                draft = approvedDraft,
                patientContext = current.patientContext,
                clinicianName = current.clinicianName,
                clinicSubtitle = current.clinicSubtitle,
                patientName = current.patientName
            )
            val now = System.currentTimeMillis()
            val rxId = "rx_$now"
            val entry = RecentFinalizedRx(
                id = rxId,
                timestamp = now,
                patientName = current.patientName,
                diagnosisLabel = approvedDraft.conditionName,
                specialty = approvedDraft.specialty,
                itemCount = approvedDraft.items.size,
                draft = approvedDraft,
                formattedText = formatted,
                patientContext = current.patientContext
            )
            persistedEntry = FinalizedPrescription(
                id = rxId,
                createdAtMs = now,
                patientName = current.patientName,
                diagnosisLabel = approvedDraft.conditionName,
                specialty = approvedDraft.specialty,
                itemCount = approvedDraft.items.size,
                draft = approvedDraft,
                patientContext = current.patientContext,
                formattedText = formatted
            )
            approved = true
            current.copy(
                prescriptionDraft = approvedDraft,
                recentFinalizedRxs = listOf(entry) + current.recentFinalizedRxs.filterNot { it.id == rxId },
                validationResult = validation
            )
        }
        if (approved) {
            persistActiveDraft(debounced = false)
            persistedEntry?.let { finalized ->
                prescriptionHistoryRepositoryProvider?.let { provider ->
                    scope.launch(ioDispatcher) {
                        provider().save(finalized)
                    }
                }
            }
        }
        return approved
    }

    fun reloadFinalizedDraft(
        draft: OpdPrescriptionDraft,
        patientName: String,
        patientContext: ClinicalPatientContext? = null
    ) {
        _state.update { current ->
            val nextCtx = patientContext ?: current.patientContext
            current.copy(
                patientName = patientName,
                patientContext = nextCtx,
                prescriptionDraft = draft.copy(
                    safetyAlerts = safetyEngine.evaluatePrescription(draft.items, nextCtx),
                    isClinicianApproved = false
                ),
                validationResult = null
            )
        }
        persistActiveDraft()
    }

    fun formatCurrentPrescriptionText(): String {
        val current = _state.value
        val draft = current.prescriptionDraft ?: return ""
        return PrescriptionFormatter.format(
            draft = draft,
            patientContext = current.patientContext,
            clinicianName = current.clinicianName,
            clinicSubtitle = current.clinicSubtitle,
            patientName = current.patientName
        )
    }

    private fun persistActiveDraft(debounced: Boolean = false) {
        val provider = quickRxRepositoryProvider ?: return
        persistDraftJob?.cancel()
        persistDraftJob = scope.launch(ioDispatcher) {
            if (debounced) {
                delay(300L)
            }
            val snapshot = _state.value
            val draft = snapshot.prescriptionDraft ?: return@launch
            provider().saveActiveDraft(
                patientName = snapshot.patientName,
                draft = draft,
                patientContext = snapshot.patientContext
            )
        }
    }

    private fun clearPersistedDraft() {
        persistDraftJob?.cancel()
        val provider = quickRxRepositoryProvider ?: return
        scope.launch(ioDispatcher) { provider().clearActiveDraft() }
    }
}
