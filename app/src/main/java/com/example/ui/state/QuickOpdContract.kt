package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.TemplateDrug
import com.example.domain.clinical.safety.PrescriptionValidationResult
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.CatalogInitState
import com.example.domain.model.CrossLinkTarget
import com.example.domain.model.Drug
import com.example.domain.model.GenericBrandResolution
import com.example.domain.model.JanAushadhiItem

@Immutable
data class QuickOpdUiState(
    val patientName: String = "",
    val patientContext: ClinicalPatientContext = ClinicalPatientContext(),
    val diagnosisQuery: String = "",
    val templateSuggestions: List<OpdTemplate> = emptyList(),
    val myTopTemplates: List<OpdTemplate> = emptyList(),
    val recentTemplates: List<OpdTemplate> = emptyList(),
    val bodhiConditionSuggestions: List<BodhiConditionMatch> = emptyList(),
    val prescriptionDraft: OpdPrescriptionDraft? = null,
    val validationResult: PrescriptionValidationResult? = null,
    val drugPickerQuery: String = "",
    val drugPickerResults: List<Drug> = emptyList(),
    val drugPickerRecents: List<Drug> = emptyList(),
    val drugPickerStaples: List<Drug> = emptyList(),
    val isSearchingDrugs: Boolean = false,
    val catalogInitState: CatalogInitState = CatalogInitState.Idle,
    val inspectedTemplateId: Long? = null,
    val linkedBodhiCondition: BodhiConditionMatch? = null,
    val differentialLinks: Map<String, CrossLinkTarget> = emptyMap(),
    val inspectedTemplateDrug: TemplateDrug? = null,
    val inspectedDrugBrands: GenericBrandResolution? = null,
    val inspectedJanAushadhiMatches: List<JanAushadhiItem> = emptyList(),
    val isLoadingDrugBrands: Boolean = false
) {
    val drugPickerSuggestions: List<Drug>
        get() = (drugPickerRecents + drugPickerStaples).distinctBy { it.id }
}

/**
 * Sealed action contract for the Quick OPD Prescribing workspace.
 */
sealed interface QuickOpdAction {
    data object OpenPatientContext : QuickOpdAction
    data class UpdatePatientName(val name: String) : QuickOpdAction
    data class UpdatePatientContext(val context: ClinicalPatientContext) : QuickOpdAction
    data class DiagnosisQueryChanged(val query: String) : QuickOpdAction
    data class InspectTemplate(val templateId: Long?) : QuickOpdAction
    data class InspectTemplateDrug(val drug: TemplateDrug) : QuickOpdAction
    data object ClearInspectedTemplateDrug : QuickOpdAction
    data class AddTemplateDrugToRx(
        val template: OpdTemplate,
        val drug: TemplateDrug,
        val selectedBrand: Drug? = null
    ) : QuickOpdAction
    data class SelectTemplate(val template: OpdTemplate) : QuickOpdAction
    data class DeleteTemplate(val templateId: Long) : QuickOpdAction
    data class SelectBodhiCondition(val condition: BodhiConditionMatch) : QuickOpdAction
    data class CreateCustomDiagnosis(val diagnosisName: String) : QuickOpdAction
    data object SwitchDiagnosis : QuickOpdAction
    data object ToggleDiagnosisConfirmed : QuickOpdAction
    data class UpdatePrescriptionItem(val item: PrescriptionItem) : QuickOpdAction
    data class VerifyPrescriptionItem(val itemId: String) : QuickOpdAction
    data class RemovePrescriptionItem(val itemId: String) : QuickOpdAction
    data class PromoteConditionalDrug(val drug: TemplateDrug) : QuickOpdAction
    data class SwapBrandForPrescriptionItem(val itemId: String, val drug: Drug) : QuickOpdAction
    data class ToggleStatInjectable(val injectableId: String) : QuickOpdAction
    data class ToggleDaycareDrip(val dripId: String) : QuickOpdAction
    data class ToggleClinicProcedure(val procedure: String) : QuickOpdAction
    data class ToggleInvestigationChip(val labName: String) : QuickOpdAction
    data class AddCustomPrescriptionItem(
        val medicineName: String,
        val composition: String,
        val doseStrength: String,
        val route: String,
        val frequency: String,
        val duration: String,
        val instructions: String,
        val therapyRole: String
    ) : QuickOpdAction
    data class DrugPickerQueryChanged(val query: String) : QuickOpdAction
    data class AddCatalogDrugItem(
        val drug: Drug,
        val doseStrength: String,
        val route: String,
        val frequency: String,
        val duration: String,
        val instructions: String,
        val therapyRole: String
    ) : QuickOpdAction
    data class AddInvestigation(val labName: String) : QuickOpdAction
    data class RemoveInvestigation(val labName: String) : QuickOpdAction
    data class UpdateFollowUpPlan(val plan: String) : QuickOpdAction
    data class UpdateClinicianNotes(val notes: String) : QuickOpdAction
    data object ApprovePrescription : QuickOpdAction
    data object DismissValidationResult : QuickOpdAction
    data object NextPatient : QuickOpdAction
    data class SaveAsTemplate(val templateName: String) : QuickOpdAction
}
