package com.example.domain.clinical.safety

import com.example.domain.clinical.ClinicalPatientContext
import java.util.Locale

/**
 * Normalized snapshot of patient safety risk flags parsed once from [ClinicalPatientContext]
 * so individual safety rules never re-scan comorbidity or allergy strings.
 */
data class PatientRiskProfile(
    val source: ClinicalPatientContext,
    val normalizedAllergies: List<Pair<String, String>>,
    val isPregnant: Boolean,
    val isPediatric: Boolean,
    val ageYears: Int?,
    val hasCkd: Boolean,
    val hasPud: Boolean,
    val hasAsthma: Boolean,
    val hasCld: Boolean,
    val hasHtn: Boolean,
    val hasDm: Boolean,
    val hasG6pd: Boolean
) {
    companion object {
        fun from(context: ClinicalPatientContext): PatientRiskProfile {
            val comorbidities = context.chronicComorbidities
            fun hasComorbidity(vararg keywords: String): Boolean =
                comorbidities.any { entry -> keywords.any { kw -> entry.contains(kw, ignoreCase = true) } }

            return PatientRiskProfile(
                source = context,
                normalizedAllergies = context.knownAllergies.mapNotNull { raw ->
                    val normalized = raw.trim().lowercase(Locale.ROOT)
                    if (normalized.isEmpty()) null else raw.trim() to normalized
                },
                isPregnant = context.isPregnant,
                isPediatric = context.isPediatric,
                ageYears = context.ageYears,
                hasCkd = context.hasRenalImpairment || hasComorbidity("CKD", "Renal"),
                hasPud = hasComorbidity("Peptic", "Gastritis", "Ulcer"),
                hasAsthma = hasComorbidity("Asthma", "COPD"),
                hasCld = hasComorbidity("CLD", "Hepatic", "Liver"),
                hasHtn = hasComorbidity("Hypertension"),
                hasDm = hasComorbidity("Diabetes"),
                hasG6pd = hasComorbidity("G6PD")
            )
        }
    }
}
