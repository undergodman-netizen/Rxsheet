package com.example.domain.clinical

import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.BodhiSymptom
import com.example.domain.model.SuggestedGeneric

/**
 * Search mode toggle at the top of Clinical Home:
 * - [SYMPTOMS]: Symptom-First assessment (`BODHI-S`) -> Differential ranking
 * - [DIAGNOSIS]: Diagnosis-First protocol lookup (`BODHI-M`) -> Direct Stage 3 treatment protocol
 */
enum class ClinicalHomeSearchMode(val label: String, val badge: String) {
    SYMPTOMS("Symptoms", "BODHI-S"),
    DIAGNOSIS("Diagnosis", "BODHI-M")
}

/**
 * Patient biological sex option for clinical triage and safety screening.
 */
enum class BiologicalSex(val label: String) {
    UNSPECIFIED("Unspecified"),
    FEMALE("Female"),
    MALE("Male"),
    OTHER("Other")
}

/**
 * Structured patient demographics, vitals, allergy, and chronic comorbidity context
 * used across differential ranking, adaptive questioning, and OPD prescription safety checks.
 */
data class ClinicalPatientContext(
    val ageYears: Int? = null,
    val sex: BiologicalSex = BiologicalSex.UNSPECIFIED,
    val weightKg: Double? = null,
    val isPregnant: Boolean = false,
    val isLactating: Boolean = false,
    val hasRenalImpairment: Boolean = false,
    val knownAllergies: List<String> = emptyList(),
    val chronicComorbidities: List<String> = emptyList(),
    val temperatureC: Double? = null,
    val spo2Percent: Int? = null,
    val heartRateBpm: Int? = null,
    val systolicBp: Int? = null,
    val diastolicBp: Int? = null
) {
    val isPediatric: Boolean
        get() = ageYears != null && ageYears < 12

    val isGeriatric: Boolean
        get() = ageYears != null && ageYears >= 65

    val hasVitalsEntered: Boolean
        get() = temperatureC != null ||
            spo2Percent != null ||
            heartRateBpm != null ||
            systolicBp != null ||
            diastolicBp != null

    val hasAnySafetyContext: Boolean
        get() = ageYears != null ||
            isPregnant ||
            isLactating ||
            hasRenalImpairment ||
            knownAllergies.isNotEmpty() ||
            chronicComorbidities.isNotEmpty() ||
            hasVitalsEntered
}

/**
 * Bilateral symptom-to-condition evidence row from the BODHI-S graph (`edges_present_in`),
 * used by [DifferentialRankingEngine] and [FollowUpQuestionEngine] to rank differentials, penalize ruled-out high-sensitivity
 * symptoms, boost high-specificity strong predictors, and generate adaptive follow-up questions.
 */
data class ConditionSymptomEvidence(
    val conditionId: Long,
    val symptomId: Long,
    val symptomName: String,
    val symptomCategory: String,
    val weight: Double,
    val sensitivityWeight: Double = weight,
    val specificityWeight: Double = weight,
    val isStrongPredictor: Boolean = false,
    val variantModifiers: List<String> = emptyList()
)

/**
 * Grouped symptom cluster for clinician-friendly presentation synthesis.
 */
data class SymptomClusterGroup(
    val systemCategory: String,
    val symptoms: List<BodhiSymptom>
)

/**
 * Kind of adaptive follow-up question surfaced during clinical assessment.
 */
enum class FollowUpQuestionKind {
    DISCRIMINATOR_SYMPTOM,
    RED_FLAG_SYMPTOM,
    VITAL_CHECK
}

/**
 * Clinician answer to a dynamic follow-up question.
 */
enum class FollowUpAnswer {
    YES,
    NO,
    SKIP
}

/**
 * Adaptive question generated from BODHI-S symptom-condition edges and red-flag rules
 * to narrow down the top competing differential diagnoses.
 */
data class FollowUpQuestion(
    val id: String,
    val prompt: String,
    val rationale: String,
    val kind: FollowUpQuestionKind,
    val targetSymptom: BodhiSymptom? = null,
    val targetConditionNames: List<String> = emptyList(),
    val informationGainScore: Double = 1.0,
    val isStrongPredictorEdge: Boolean = false,
    val decisionSupportLabel: String = "Clinical Decision Support (Not a Diagnosis)"
)

/**
 * Confidence tier for a ranked differential diagnosis.
 */
enum class DifferentialConfidenceTier(val label: String) {
    HIGH("High Match"),
    MODERATE("Moderate Match"),
    POSSIBLE("Possible Match")
}

/**
 * Enriched differential diagnosis card model combining BODHI-S condition match
 * with bilateral supporting/missing/ruled-out evidence, strong predictors, LOINC labs,
 * secondary referral specialties, and red-flag alert state.
 */
data class RankedDifferential(
    val condition: BodhiConditionMatch,
    val adjustedScore: Double,
    val confidencePercent: Int,
    val confidenceTier: DifferentialConfidenceTier,
    val supportingSymptoms: List<String>,
    val missingKeySymptoms: List<String>,
    val ruledOutSymptoms: List<String>,
    val redFlagTriggered: Boolean,
    val redFlagSummary: String,
    val strongPredictorSymptoms: List<String> = emptyList(),
    val matchedVariants: List<String> = emptyList(),
    val loincLabs: List<String> = condition.loincLabs,
    val secondarySpecialties: List<String> = condition.secondarySpecialties,
    val decisionSupportLabel: String = "Clinical Decision Support (Not a Diagnosis)"
)

/**
 * Non-pharmacological management & investigation guidance synthesized from BODHI-M
 * condition summary, specialty, LOINC lab nodes, and red flags.
 */
data class ClinicalManagementGuidance(
    val conditionId: Long,
    val conditionName: String,
    val specialty: String,
    val recommendedInvestigations: List<String>,
    val nonPharmacologicalAdvice: List<String>,
    val dietAndHydration: List<String>,
    val precautionsAndRedFlags: List<String>,
    val followUpPlan: String
)

/**
 * Structured OPD prescription line item.
 *
 * Includes [isDoseVerifiedByClinician] and [hasUnverifiedPlaceholders] so placeholder
 * tokens such as `[select dose]` can never be finalized into an approved OPD prescription
 * without explicit clinician verification.
 */
data class PrescriptionItem(
    val id: String,
    val genericName: String,
    val brandName: String,
    val brandId: Long? = null,
    val composition: String,
    val doseStrength: String,
    val route: String,
    val frequency: String,
    val duration: String,
    val instructions: String,
    val therapyRole: String,
    val mrpFormatted: String? = null,
    val isDoseVerifiedByClinician: Boolean = true,
    val formulation: String = "",
    val layer: String = "Primary",
    val indianShorthand: String = "",
    val timingCode: String = "",
    val maxDailyCap: String? = null,
    val clinicalRationale: String = "",
    val conditionalTag: String? = null,
    val saltSearchKeys: List<String> = emptyList(),
    val isStatInjectable: Boolean = false,
    val dilutionAndRate: String = "",
    val contraindications: List<String> = emptyList(),
    val protocolSortOrder: Int = 0
) {
    /**
     * Returns true if any dosing field still contains an unverified placeholder token
     * (e.g. `[select dose]`, `[verify]`).
     */
    val hasUnverifiedPlaceholders: Boolean
        get() = doseStrength.contains('[') ||
            doseStrength.contains(']') ||
            frequency.contains('[') ||
            duration.contains('[')

    /**
     * Returns true when this line item requires clinician dose confirmation before
     * prescription sign-off can proceed.
     */
    val requiresClinicianVerification: Boolean
        get() = !isDoseVerifiedByClinician || hasUnverifiedPlaceholders
}

/**
 * Severity level for a prescription safety alert.
 */
enum class SafetySeverity(val label: String) {
    CONTRAINDICATION("Contraindicated / High Risk"),
    WARNING("Clinical Warning"),
    CAUTION("Caution / Dose Check")
}

/**
 * Safety alert triggered by duplicate salts, drug-drug interactions, allergy cross-reactivity,
 * pregnancy/pediatric/renal precautions, or chronic comorbidities.
 */
data class SafetyAlert(
    val id: String,
    val severity: SafetySeverity,
    val title: String,
    val detail: String,
    val offendingDrugs: List<String>
)

/**
 * Shift-left safety evaluation for a candidate [SuggestedGeneric] in Stage 3 Treatment Selection,
 * pairing any allergy, pregnancy, renal, or comorbidity conflicts with 1-tap safe alternatives
 * from a non-conflicting BODHI-M `therapeuticClass`.
 */
data class GenericSafetyEvaluation(
    val genericId: Long,
    val conflicts: List<String>,
    val severity: SafetySeverity,
    val recommendedSafeAlternatives: List<SuggestedGeneric> = emptyList()
)

/**
 * Represents an additional co-existing or comorbid condition added to a multi-condition
 * OPD Prescription draft.
 */
data class ConfirmedDiagnosisEntry(
    val conditionId: Long,
    val conditionName: String,
    val specialty: String,
    val isConfirmed: Boolean = true
)

/**
 * Complete OPD Prescription Draft requiring explicit clinician confirmation and sign-off.
 * Supports multi-condition OPD prescribing via [additionalDiagnoses].
 */
data class OpdPrescriptionDraft(
    val conditionId: Long,
    val conditionName: String,
    val specialty: String,
    val isDiagnosisConfirmed: Boolean = false,
    val additionalDiagnoses: List<ConfirmedDiagnosisEntry> = emptyList(),
    val items: List<PrescriptionItem> = emptyList(),
    val conditionalDrugs: List<TemplateDrug> = emptyList(),
    val statInjectables: List<StatInjectable> = emptyList(),
    val selectedStatInjectableIds: List<String> = emptyList(),
    val daycareDrips: List<DaycareDrip> = emptyList(),
    val selectedDaycareDripIds: List<String> = emptyList(),
    val clinicProcedures: List<String> = emptyList(),
    val selectedClinicProcedures: List<String> = emptyList(),
    val shortCourseParenteralSwitch: List<String> = emptyList(),
    val patientExpectationSafeOption: String = "",
    val injectableTrapsToAvoid: List<String> = emptyList(),
    val safetySwaps: SafetySwaps? = null,
    val irrationalFdcsToAvoid: List<String> = emptyList(),
    val pointOfCareTests: List<String> = emptyList(),
    val immediateInvestigations: List<String> = emptyList(),
    val persistentInvestigations: List<String> = emptyList(),
    val escalationLadder: List<EscalationStep> = emptyList(),
    val triageVitals: List<String> = emptyList(),
    val historyScreen: List<String> = emptyList(),
    val differentialDiagnoses: List<String> = emptyList(),
    val clinicalSummary: String = "",
    val presentingSymptomsSummary: String = "",
    val icd10Code: String = "",
    val subCategory: String = "",
    val opdFootfallTier: String = "",
    val injectableNeed: String = "Not routinely needed",
    val guidelineRefs: List<String> = emptyList(),
    val investigations: List<String> = emptyList(),
    val nonPharmacologicalAdvice: List<String> = emptyList(),
    val dietAndHydration: List<String> = emptyList(),
    val precautionsAndRedFlags: List<String> = emptyList(),
    val followUpPlan: String = "Review in 3–5 days or earlier if red-flag symptoms appear.",
    val safetyAlerts: List<SafetyAlert> = emptyList(),
    val isClinicianApproved: Boolean = false,
    val clinicianNotes: String = ""
) {
    val hasBlockingSafetyAlerts: Boolean
        get() = safetyAlerts.any { it.severity == SafetySeverity.CONTRAINDICATION }

    val hasUnverifiedDosingItems: Boolean
        get() = items.any { it.requiresClinicianVerification }

    val unverifiedDosingCount: Int
        get() = items.count { it.requiresClinicianVerification }

    /**
     * All active diagnosis names (primary + any co-managed diagnoses added during consultation).
     */
    val allDiagnosisNames: List<String>
        get() = buildList {
            add(conditionName)
            additionalDiagnoses.forEach { entry ->
                if (!entry.conditionName.equals(conditionName, ignoreCase = true)) {
                    add(entry.conditionName)
                }
            }
        }

    val allDiagnosesLabel: String
        get() = allDiagnosisNames.joinToString(" + ")
}
