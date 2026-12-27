package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.example.domain.clinical.ClinicalHomeSearchMode
import com.example.domain.clinical.ClinicalManagementGuidance
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.ConditionSymptomEvidence
import com.example.domain.clinical.FollowUpAnswer
import com.example.domain.clinical.FollowUpQuestion
import com.example.domain.clinical.GenericSafetyEvaluation
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.RankedDifferential
import com.example.domain.clinical.SymptomClusterGroup
import com.example.domain.clinical.safety.PrescriptionValidationResult
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.BodhiSymptom
import com.example.domain.model.CatalogInitState
import com.example.domain.model.ClinicalGraphStats
import com.example.domain.model.Drug
import com.example.domain.model.DrugClinicalIndication
import com.example.domain.model.GenericBrandResolution
import com.example.domain.model.SpecialtyConditionCount
import com.example.domain.model.SuggestedGeneric

data class QuickSymptomCombo(
    val id: String,
    val title: String,
    val subtitle: String,
    val symptomNames: List<String>
)

data class QuickDiseasePreset(
    val id: String,
    val label: String,
    val searchTerm: String
)

enum class ClinicalWizardStep {
    SYMPTOMS_AND_CONDITIONS,
    GENERICS_AND_BRANDS,
    OPD_PRESCRIPTION
}

enum class HomeWorkspaceDestination {
    HUB,
    QUICK_OPD,
    THINK,
    PROTOCOLS,
    DRUG_INDEX,
    SAFETY_CHECK,
    MY_TEMPLATES,
    DOSE_CALC,
    RECENT_RX,
    PROFILE,
    AI_CHAT
}

@Immutable
data class SymptomTriageState(
    val symptomQuery: String = "",
    val categories: List<String> = emptyList(),
    val selectedCategory: String? = null,
    val availableSymptoms: List<BodhiSymptom> = emptyList(),
    val selectedSymptoms: List<BodhiSymptom> = emptyList(),
    val symptomClusters: List<SymptomClusterGroup> = emptyList(),
    val negativeSymptoms: List<BodhiSymptom> = emptyList(),
    val followUpQuestions: List<FollowUpQuestion> = emptyList(),
    val requireAllSymptoms: Boolean = false,
    val isPickerExpanded: Boolean = true,
    val matchingConditions: List<BodhiConditionMatch> = emptyList(),
    val rankedDifferentials: List<RankedDifferential> = emptyList(),
    val isLoadingConditions: Boolean = false
)

@Immutable
data class DiagnosisBrowseState(
    val diagnosisQuery: String = "",
    val diagnosisSpecialtyFilter: String? = null,
    val diagnosisTriageFilter: String? = null,
    val diagnosisSpecialties: List<SpecialtyConditionCount> = emptyList(),
    val recentDiagnoses: List<BodhiConditionMatch> = emptyList(),
    val diagnosisSearchResults: List<BodhiConditionMatch> = emptyList(),
    val isLoadingDiagnosisResults: Boolean = false,
    val inspectedCondition: BodhiConditionMatch? = null,
    val inspectedConditionEvidence: List<ConditionSymptomEvidence> = emptyList(),
    val inspectedConditionSubtypes: List<BodhiConditionMatch> = emptyList(),
    val inspectedConditionGenerics: List<SuggestedGeneric> = emptyList(),
    val inspectedConditionGenericSafety: Map<Long, GenericSafetyEvaluation> = emptyMap(),
    val inspectedConditionManagement: ClinicalManagementGuidance? = null,
    val matchedOpdTemplateId: Long? = null,
    val matchedOpdTemplateLabel: String? = null,
    val isLoadingDiseaseDetail: Boolean = false
)

@Immutable
data class ConditionTreatmentState(
    val selectedCondition: BodhiConditionMatch? = null,
    val conditionSubtypes: List<BodhiConditionMatch> = emptyList(),
    val managementGuidance: ClinicalManagementGuidance? = null,
    val suggestedGenerics: List<SuggestedGeneric> = emptyList(),
    val genericSafetyEvaluations: Map<Long, GenericSafetyEvaluation> = emptyMap(),
    val isLoadingGenerics: Boolean = false,
    val selectedGeneric: SuggestedGeneric? = null,
    val brandResolution: GenericBrandResolution? = null,
    val isLoadingBrands: Boolean = false,
    val selectedBrandDrug: Drug? = null,
    val selectedBrandAlternatives: List<Drug> = emptyList(),
    val selectedBrandIndications: List<DrugClinicalIndication> = emptyList(),
    val matchedOpdTemplateId: Long? = null,
    val matchedOpdTemplateLabel: String? = null,
    val isLoadingBrandAlternatives: Boolean = false
)

/**
 * Focused UI state for the BODHI-S / BODHI-M Clinical Assessment, Disease Profile,
 * Treatment Selection, and Wizard OPD Prescription flow, decomposed into scoped
 * [SymptomTriageState], [DiagnosisBrowseState], and [ConditionTreatmentState] sub-states.
 */
@Immutable
data class ClinicalAssessmentUiState(
    val graphStats: ClinicalGraphStats = ClinicalGraphStats(),
    val wizardStep: ClinicalWizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS,
    val homeSearchMode: ClinicalHomeSearchMode = ClinicalHomeSearchMode.SYMPTOMS,
    val patientContext: ClinicalPatientContext = ClinicalPatientContext(),
    val symptomState: SymptomTriageState = SymptomTriageState(),
    val diagnosisState: DiagnosisBrowseState = DiagnosisBrowseState(),
    val conditionDetailState: ConditionTreatmentState = ConditionTreatmentState(),
    val prescriptionDraft: OpdPrescriptionDraft? = null,
    val validationResult: PrescriptionValidationResult? = null,
    val isAddingAdditionalDiagnosis: Boolean = false,
    val rxDrugPickerQuery: String = "",
    val rxDrugPickerResults: List<Drug> = emptyList(),
    val rxDrugPickerRecents: List<Drug> = emptyList(),
    val rxDrugPickerStaples: List<Drug> = emptyList(),
    val isSearchingRxDrugs: Boolean = false,
    val catalogInitState: CatalogInitState = CatalogInitState.Idle
) {
    val symptomQuery: String get() = symptomState.symptomQuery
    val categories: List<String> get() = symptomState.categories
    val selectedCategory: String? get() = symptomState.selectedCategory
    val availableSymptoms: List<BodhiSymptom> get() = symptomState.availableSymptoms
    val selectedSymptoms: List<BodhiSymptom> get() = symptomState.selectedSymptoms
    val symptomClusters: List<SymptomClusterGroup> get() = symptomState.symptomClusters
    val negativeSymptoms: List<BodhiSymptom> get() = symptomState.negativeSymptoms
    val followUpQuestions: List<FollowUpQuestion> get() = symptomState.followUpQuestions
    val requireAllSymptoms: Boolean get() = symptomState.requireAllSymptoms
    val isPickerExpanded: Boolean get() = symptomState.isPickerExpanded
    val matchingConditions: List<BodhiConditionMatch> get() = symptomState.matchingConditions
    val rankedDifferentials: List<RankedDifferential> get() = symptomState.rankedDifferentials
    val isLoadingConditions: Boolean get() = symptomState.isLoadingConditions

    val diagnosisQuery: String get() = diagnosisState.diagnosisQuery
    val diagnosisSpecialtyFilter: String? get() = diagnosisState.diagnosisSpecialtyFilter
    val diagnosisTriageFilter: String? get() = diagnosisState.diagnosisTriageFilter
    val diagnosisSpecialties: List<SpecialtyConditionCount> get() = diagnosisState.diagnosisSpecialties
    val recentDiagnoses: List<BodhiConditionMatch> get() = diagnosisState.recentDiagnoses
    val diagnosisSearchResults: List<BodhiConditionMatch> get() = diagnosisState.diagnosisSearchResults
    val isLoadingDiagnosisResults: Boolean get() = diagnosisState.isLoadingDiagnosisResults
    val inspectedCondition: BodhiConditionMatch? get() = diagnosisState.inspectedCondition
    val inspectedConditionEvidence: List<ConditionSymptomEvidence> get() = diagnosisState.inspectedConditionEvidence
    val inspectedConditionSubtypes: List<BodhiConditionMatch> get() = diagnosisState.inspectedConditionSubtypes
    val inspectedConditionGenerics: List<SuggestedGeneric> get() = diagnosisState.inspectedConditionGenerics
    val inspectedConditionGenericSafety: Map<Long, GenericSafetyEvaluation> get() = diagnosisState.inspectedConditionGenericSafety
    val inspectedConditionManagement: ClinicalManagementGuidance? get() = diagnosisState.inspectedConditionManagement
    val inspectedMatchedOpdTemplateId: Long? get() = diagnosisState.matchedOpdTemplateId
    val inspectedMatchedOpdTemplateLabel: String? get() = diagnosisState.matchedOpdTemplateLabel
    val isLoadingDiseaseDetail: Boolean get() = diagnosisState.isLoadingDiseaseDetail

    val selectedCondition: BodhiConditionMatch? get() = conditionDetailState.selectedCondition
    val conditionSubtypes: List<BodhiConditionMatch> get() = conditionDetailState.conditionSubtypes
    val managementGuidance: ClinicalManagementGuidance? get() = conditionDetailState.managementGuidance
    val suggestedGenerics: List<SuggestedGeneric> get() = conditionDetailState.suggestedGenerics
    val genericSafetyEvaluations: Map<Long, GenericSafetyEvaluation> get() = conditionDetailState.genericSafetyEvaluations
    val isLoadingGenerics: Boolean get() = conditionDetailState.isLoadingGenerics
    val selectedGeneric: SuggestedGeneric? get() = conditionDetailState.selectedGeneric
    val brandResolution: GenericBrandResolution? get() = conditionDetailState.brandResolution
    val isLoadingBrands: Boolean get() = conditionDetailState.isLoadingBrands
    val selectedBrandDrug: Drug? get() = conditionDetailState.selectedBrandDrug
    val selectedBrandAlternatives: List<Drug> get() = conditionDetailState.selectedBrandAlternatives
    val selectedBrandIndications: List<DrugClinicalIndication> get() = conditionDetailState.selectedBrandIndications
    val selectedMatchedOpdTemplateId: Long? get() = conditionDetailState.matchedOpdTemplateId
    val selectedMatchedOpdTemplateLabel: String? get() = conditionDetailState.matchedOpdTemplateLabel
    val isLoadingBrandAlternatives: Boolean get() = conditionDetailState.isLoadingBrandAlternatives
}

/**
 * Unified sealed action contract for SymptomWizardPane and ClinicalAssessmentViewModel.
 */
sealed interface ClinicalAssessmentAction {
    data class SelectWizardStep(val step: ClinicalWizardStep) : ClinicalAssessmentAction
    data class SetSearchMode(val mode: ClinicalHomeSearchMode) : ClinicalAssessmentAction
    data class SymptomQueryChanged(val query: String) : ClinicalAssessmentAction
    data object ClearSymptomQuery : ClinicalAssessmentAction
    data class SelectCategory(val category: String?) : ClinicalAssessmentAction
    data object TogglePickerExpanded : ClinicalAssessmentAction
    data class ToggleSymptom(val symptom: BodhiSymptom) : ClinicalAssessmentAction
    data class SelectSymptomVariant(val symptom: BodhiSymptom, val variant: String?) : ClinicalAssessmentAction
    data class ApplySymptomCombo(val symptomNames: List<String>) : ClinicalAssessmentAction
    data object ClearSelectedSymptoms : ClinicalAssessmentAction
    data class SetRequireAllSymptoms(val requireAll: Boolean) : ClinicalAssessmentAction
    data class AnswerFollowUp(val question: FollowUpQuestion, val answer: FollowUpAnswer) : ClinicalAssessmentAction
    data class RemoveNegativeSymptom(val symptomId: Long) : ClinicalAssessmentAction
    data object OpenPatientContext : ClinicalAssessmentAction
    data class UpdatePatientContext(val context: ClinicalPatientContext) : ClinicalAssessmentAction
    data class DiagnosisQueryChanged(val query: String) : ClinicalAssessmentAction
    data object ClearDiagnosisQuery : ClinicalAssessmentAction
    data class SelectSpecialtyFilter(val specialty: String?) : ClinicalAssessmentAction
    data class SelectTriageFilter(val triage: String?) : ClinicalAssessmentAction
    data class OpenDiseaseDetail(val condition: BodhiConditionMatch) : ClinicalAssessmentAction
    data class OpenQuickDisease(val preset: QuickDiseasePreset) : ClinicalAssessmentAction
    data object CloseDiseaseDetail : ClinicalAssessmentAction
    data class SelectInspectedSubtype(val subtype: BodhiConditionMatch) : ClinicalAssessmentAction
    data object ProceedToTreatmentFromDiseaseDetail : ClinicalAssessmentAction
    data class AddSymptomFromDiseaseDetail(val symptomName: String) : ClinicalAssessmentAction
    data class SelectCondition(val condition: BodhiConditionMatch) : ClinicalAssessmentAction
    data class SelectConditionSubtype(val subtype: BodhiConditionMatch) : ClinicalAssessmentAction
    data object BackToConditions : ClinicalAssessmentAction
    data class SelectGeneric(val generic: SuggestedGeneric) : ClinicalAssessmentAction
    data object ClearSelectedGeneric : ClinicalAssessmentAction
    data class SwapToSafeGeneric(
        val conflicting: SuggestedGeneric,
        val safeAlternative: SuggestedGeneric
    ) : ClinicalAssessmentAction
    data class ToggleInvestigationInDraft(val labName: String) : ClinicalAssessmentAction
    data object AddAllRecommendedLabsToDraft : ClinicalAssessmentAction
    data object StartAddAnotherDiagnosis : ClinicalAssessmentAction
    data object CancelAddAnotherDiagnosis : ClinicalAssessmentAction
    data class RemoveAdditionalDiagnosis(val conditionId: Long) : ClinicalAssessmentAction
    data class SelectBrandDrug(val drug: Drug) : ClinicalAssessmentAction
    data object DismissBrandDetail : ClinicalAssessmentAction
    data class AddBrandToPrescription(val generic: SuggestedGeneric, val brand: Drug) : ClinicalAssessmentAction
    data class AddGenericToPrescription(val generic: SuggestedGeneric) : ClinicalAssessmentAction
    data object OpenPrescriptionBuilder : ClinicalAssessmentAction
    data object BackToManagement : ClinicalAssessmentAction
    data object ToggleDiagnosisConfirmed : ClinicalAssessmentAction
    data class UpdatePrescriptionItem(val item: PrescriptionItem) : ClinicalAssessmentAction
    data class VerifyPrescriptionItem(val itemId: String) : ClinicalAssessmentAction
    data class RemovePrescriptionItem(val itemId: String) : ClinicalAssessmentAction
    data class AddCustomPrescriptionItem(
        val medicineName: String,
        val composition: String,
        val doseStrength: String,
        val route: String,
        val frequency: String,
        val duration: String,
        val instructions: String,
        val therapyRole: String
    ) : ClinicalAssessmentAction
    data class AddInvestigation(val labName: String) : ClinicalAssessmentAction
    data class RemoveInvestigation(val labName: String) : ClinicalAssessmentAction
    data class UpdateFollowUpPlan(val plan: String) : ClinicalAssessmentAction
    data class UpdateClinicianNotes(val notes: String) : ClinicalAssessmentAction
    data object ApprovePrescription : ClinicalAssessmentAction
    data object DismissValidationResult : ClinicalAssessmentAction
    data class DrugPickerQueryChanged(val query: String) : ClinicalAssessmentAction
    data class AddCatalogDrugItem(
        val drug: Drug,
        val doseStrength: String,
        val route: String,
        val frequency: String,
        val duration: String,
        val instructions: String,
        val therapyRole: String
    ) : ClinicalAssessmentAction
}
