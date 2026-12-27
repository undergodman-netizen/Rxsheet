package com.example.domain.clinical

/**
 * OPD workstation operational mode:
 * - [QUICK]: 5-tap Quick Mode (Diagnosis -> Template -> Rx in under 15s)
 * - [THINK]: BODHI-S & BODHI-M Symptom Wizard Think Mode
 */
enum class OpdMode(val label: String, val badge: String) {
    QUICK("Quick", "⚡ Quick"),
    THINK("Think", "🧠 Think")
}

/**
 * Structured OPD template containing diagnosis, condition link, aliases,
 * complete protocol drug spectrum, parenteral/daycare order sets, triage checks,
 * safety swaps, escalation ladder, investigation order sets, and patient advice.
 */
data class OpdTemplate(
    val id: Long,
    val diagnosisName: String,
    val conditionId: Long?,
    val specialty: String,
    val aliases: List<String>,
    val items: List<TemplateDrug>,
    val investigations: List<String>,
    val advice: List<String>,
    val followUpPlan: String,
    val useCount: Int,
    val lastUsedAt: Long,
    val isMine: Boolean,
    val isBuiltIn: Boolean,
    val caseCategory: String = "General OPD",
    val conditionKey: String = "",
    val icd10Code: String = "",
    val subCategory: String = "",
    val targetGroup: String = "Adult",
    val opdFootfallTier: String = "high",
    val bodhiMappingTags: List<String> = emptyList(),
    val clinicalTags: List<String> = emptyList(),
    val presentingSymptomsSummary: String = "",
    val chiefComplaints: List<String> = emptyList(),
    val associatedSymptoms: List<String> = emptyList(),
    val clinicalSummary: String = "",
    val triageVitals: List<String> = emptyList(),
    val historyScreen: List<String> = emptyList(),
    val differentialDiagnoses: List<String> = emptyList(),
    val injectableNeed: String = "Not routinely needed",
    val statInjectables: List<StatInjectable> = emptyList(),
    val daycareDrips: List<DaycareDrip> = emptyList(),
    val clinicProcedures: List<String> = emptyList(),
    val shortCourseParenteralSwitch: List<String> = emptyList(),
    val patientExpectationSafeOption: String = "",
    val injectableTrapsToAvoid: List<String> = emptyList(),
    val adultOpdDrugs: List<AdultOpdDrug> = emptyList(),
    val safetySwaps: SafetySwaps? = null,
    val irrationalFdcsToAvoid: List<String> = emptyList(),
    val pointOfCareTests: List<String> = emptyList(),
    val immediateLabs: List<String> = emptyList(),
    val persistentLabs: List<String> = emptyList(),
    val dietAndHydration: List<String> = emptyList(),
    val redFlags: List<String> = emptyList(),
    val escalationLadder: List<EscalationStep> = emptyList(),
    val guidelineRefs: List<String> = emptyList(),
    val acuity: String = "",
    val triageNote: String = "",
    val injectableSafetyTrap: String = "",
    val escalationLadderSummary: String = ""
) {
    val aliasesDisplay: String
        get() = aliases.joinToString(", ")
}

/**
 * Template drug prescription item template representing either a default active Rx drug
 * or an optional/conditional protocol drug in the condition's spectrum.
 */
data class TemplateDrug(
    val genericName: String,
    val brandName: String,
    val doseStrength: String,
    val route: String,
    val frequency: String,
    val duration: String,
    val instructions: String,
    val therapyRole: String,
    val preferredBrandId: Long? = null,
    val brandSampleFull: String = brandName,
    val formulation: String = "",
    val layer: String = "Primary",
    val timingCode: String = "",
    val indianShorthand: String = "",
    val maxDailyCap: String? = null,
    val clinicalRationale: String = "",
    val isDefaultSelected: Boolean = true,
    val conditionalTag: String? = null,
    val saltSearchKeys: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val canonicalSaltKey: String = "",
    val clinicalNote: String = ""
)

/**
 * UI state for Quick OPD prescribing mode.
 */
data class QuickRxUiState(
    val mode: OpdMode = OpdMode.QUICK,
    val patientName: String = "",
    val diagnosisQuery: String = "",
    val templateSuggestions: List<OpdTemplate> = emptyList(),
    val myTopTemplates: List<OpdTemplate> = emptyList(),
    val recentTemplates: List<OpdTemplate> = emptyList(),
    val selectedTemplate: OpdTemplate? = null,
    val templateSavePrompt: TemplateSavePromptState? = null,
    val autoLearnPrompt: AutoLearnPromptState? = null
)

/**
 * Prompt state when saving edits to a built-in template.
 */
sealed interface TemplateSavePromptState {
    data class BuiltInOverwriteOrCopy(
        val template: OpdTemplate,
        val updatedDraft: OpdPrescriptionDraft
    ) : TemplateSavePromptState
}

/**
 * Prompt state when 3x identical edits trigger auto-learn template update.
 */
data class AutoLearnPromptState(
    val template: OpdTemplate,
    val updatedDraft: OpdPrescriptionDraft,
    val editSignature: String
)
