package com.example.ui.shared

import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.TemplateDrug
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.Drug
import com.example.domain.usecase.SearchDrugsUseCase
import com.example.ui.state.ActiveConsultationStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Unified prescription editing actions shared across Quick OPD and Clinical Assessment
 * prescription composer tabs.
 */
sealed interface PrescriptionEditorAction {
    data class ToggleDiagnosisConfirmed(val fallbackCondition: BodhiConditionMatch? = null) : PrescriptionEditorAction
    data class UpdateItem(val item: PrescriptionItem) : PrescriptionEditorAction
    data class VerifyItem(val itemId: String) : PrescriptionEditorAction
    data class RemoveItem(val itemId: String) : PrescriptionEditorAction
    data class PromoteConditionalDrug(val drug: TemplateDrug) : PrescriptionEditorAction
    data class SwapBrand(val itemId: String, val drug: Drug) : PrescriptionEditorAction
    data class ToggleInjectable(val injectableId: String) : PrescriptionEditorAction
    data class ToggleDrip(val dripId: String) : PrescriptionEditorAction
    data class ToggleProcedure(val procedure: String) : PrescriptionEditorAction
    data class ToggleLab(val labName: String) : PrescriptionEditorAction
    data class AddCustomItem(
        val medicineName: String,
        val composition: String,
        val doseStrength: String,
        val route: String,
        val frequency: String,
        val duration: String,
        val instructions: String,
        val therapyRole: String,
        val fallbackCondition: BodhiConditionMatch? = null
    ) : PrescriptionEditorAction

    data class AddCatalogDrug(
        val drug: Drug,
        val doseStrength: String,
        val route: String,
        val frequency: String,
        val duration: String,
        val instructions: String,
        val therapyRole: String,
        val fallbackCondition: BodhiConditionMatch? = null
    ) : PrescriptionEditorAction

    data class AddInvestigation(val labName: String) : PrescriptionEditorAction
    data class RemoveInvestigation(val labName: String) : PrescriptionEditorAction
    data class UpdateFollowUp(val plan: String) : PrescriptionEditorAction
    data class UpdateNotes(val notes: String) : PrescriptionEditorAction
    data object Approve : PrescriptionEditorAction
}

/**
 * Shared prescription-editing delegate eliminating duplicate boilerplate between
 * [com.example.ui.state.QuickOpdViewModel] and [com.example.ui.state.ClinicalAssessmentViewModel].
 */
class PrescriptionEditorDelegate(
    private val sessionStore: ActiveConsultationStore,
    private val searchDrugsUseCase: SearchDrugsUseCase,
    private val scope: CoroutineScope
) {
    fun dispatch(action: PrescriptionEditorAction) {
        when (action) {
            is PrescriptionEditorAction.ToggleDiagnosisConfirmed ->
                sessionStore.toggleDiagnosisConfirmed(action.fallbackCondition)
            is PrescriptionEditorAction.UpdateItem ->
                sessionStore.updateItem(action.item)
            is PrescriptionEditorAction.VerifyItem ->
                sessionStore.verifyItem(action.itemId)
            is PrescriptionEditorAction.RemoveItem ->
                sessionStore.demoteOrRemoveItem(action.itemId)
            is PrescriptionEditorAction.PromoteConditionalDrug ->
                sessionStore.promoteConditionalDrug(action.drug)
            is PrescriptionEditorAction.SwapBrand -> {
                sessionStore.swapBrandForItem(action.itemId, action.drug)
                scope.launch { searchDrugsUseCase.recordView(action.drug.id) }
            }
            is PrescriptionEditorAction.ToggleInjectable ->
                sessionStore.toggleStatInjectable(action.injectableId)
            is PrescriptionEditorAction.ToggleDrip ->
                sessionStore.toggleDaycareDrip(action.dripId)
            is PrescriptionEditorAction.ToggleProcedure ->
                sessionStore.toggleClinicProcedure(action.procedure)
            is PrescriptionEditorAction.ToggleLab ->
                sessionStore.toggleDraftInvestigation(action.labName)
            is PrescriptionEditorAction.AddCustomItem -> sessionStore.addCustomItem(
                medicineName = action.medicineName,
                composition = action.composition,
                doseStrength = action.doseStrength,
                route = action.route,
                frequency = action.frequency,
                duration = action.duration,
                instructions = action.instructions,
                therapyRole = action.therapyRole,
                fallbackCondition = action.fallbackCondition
            )
            is PrescriptionEditorAction.AddCatalogDrug -> {
                sessionStore.addCatalogDrugItem(
                    drug = action.drug,
                    doseStrength = action.doseStrength,
                    route = action.route,
                    frequency = action.frequency,
                    duration = action.duration,
                    instructions = action.instructions,
                    therapyRole = action.therapyRole,
                    fallbackCondition = action.fallbackCondition
                )
                scope.launch { searchDrugsUseCase.recordView(action.drug.id) }
            }
            is PrescriptionEditorAction.AddInvestigation ->
                sessionStore.addInvestigation(action.labName)
            is PrescriptionEditorAction.RemoveInvestigation ->
                sessionStore.removeInvestigation(action.labName)
            is PrescriptionEditorAction.UpdateFollowUp ->
                sessionStore.updateFollowUpPlan(action.plan)
            is PrescriptionEditorAction.UpdateNotes ->
                sessionStore.updateClinicianNotes(action.notes)
            PrescriptionEditorAction.Approve ->
                sessionStore.approvePrescription()
        }
    }
}
