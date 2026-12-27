package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.SafetyAlert
import com.example.domain.clinical.engine.PediatricDoseCalculation
import com.example.domain.clinical.engine.PediatricDoseCalculator
import com.example.domain.clinical.engine.PediatricDrugPreset
import com.example.domain.model.Drug

@Immutable
data class ClinicalToolsUiState(
    val patientContext: ClinicalPatientContext = ClinicalPatientContext(),
    val activePrescriptionDraft: OpdPrescriptionDraft? = null,
    // Standalone Safety Sandbox
    val sandboxItems: List<PrescriptionItem> = emptyList(),
    val sandboxAlerts: List<SafetyAlert> = emptyList(),
    val safetyDrugQuery: String = "",
    val safetyDrugResults: List<Drug> = emptyList(),
    // Pediatric Dose Calculator
    val weightKgInput: String = "14.0",
    val selectedPreset: PediatricDrugPreset = PediatricDoseCalculator.PRESETS.first(),
    val selectedStrengthMgPer5Ml: Double = PediatricDoseCalculator.PRESETS.first().availableStrengthsMgPer5Ml.first(),
    val customMgPerKgInput: String = PediatricDoseCalculator.PRESETS.first().defaultMgPerKg.toString(),
    val doseCalculation: PediatricDoseCalculation = PediatricDoseCalculator.calculate(
        preset = PediatricDoseCalculator.PRESETS.first(),
        weightKg = 14.0
    ),
    // My Templates Manager
    val templates: List<OpdTemplate> = emptyList(),
    // Recent Rx Log
    val recentFinalizedRxs: List<RecentFinalizedRx> = emptyList()
)

sealed interface ClinicalToolsAction {
    // Safety Sandbox
    data object SyncSandboxFromActiveDraft : ClinicalToolsAction
    data class SafetySearchQueryChanged(val query: String) : ClinicalToolsAction
    data class AddDrugToSandbox(val drug: Drug) : ClinicalToolsAction
    data class RemoveDrugFromSandbox(val itemId: String) : ClinicalToolsAction
    data object ClearSandbox : ClinicalToolsAction
    data class UpdatePatientContext(val context: ClinicalPatientContext) : ClinicalToolsAction

    // Pediatric Dose Calculator
    data class WeightInputChanged(val input: String) : ClinicalToolsAction
    data class SelectPediatricPreset(val preset: PediatricDrugPreset) : ClinicalToolsAction
    data class SelectSuspensionStrength(val strengthMgPer5Ml: Double) : ClinicalToolsAction
    data class CustomMgPerKgChanged(val input: String) : ClinicalToolsAction
    data object AddCalculatedDoseToActiveRx : ClinicalToolsAction

    // Templates Manager
    data class DeleteTemplate(val templateId: Long) : ClinicalToolsAction

    // Recent Rx Log
    data class ReloadFinalizedDraft(val draft: OpdPrescriptionDraft, val patientName: String) : ClinicalToolsAction
}
