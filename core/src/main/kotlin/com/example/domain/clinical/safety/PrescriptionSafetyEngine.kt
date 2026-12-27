package com.example.domain.clinical.safety

import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.GenericSafetyEvaluation
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.SafetyAlert
import com.example.domain.clinical.SafetySeverity
import com.example.domain.model.SuggestedGeneric
import java.util.Locale

/**
 * Modular, open-for-extension clinical safety guardrail engine backed by pluggable
 * [PrescriptionSafetyRule] and [GenericSafetyRule] strategies.
 */
class PrescriptionSafetyEngine(
    private val prescriptionRules: List<PrescriptionSafetyRule> = defaultPrescriptionRules(),
    private val genericRules: List<GenericSafetyRule> = defaultGenericRules()
) {

    fun evaluatePrescription(
        items: List<PrescriptionItem>,
        patientContext: ClinicalPatientContext
    ): List<SafetyAlert> {
        if (items.isEmpty()) return emptyList()
        val indexed = items.map { DrugClassRegistry.indexItem(it) }
        val profile = PatientRiskProfile.from(patientContext)

        return prescriptionRules
            .flatMap { rule -> rule.evaluate(indexed, profile) }
            .distinctBy { it.id }
            .sortedBy { it.severity.ordinal }
    }

    fun evaluateGenericSafety(
        generic: SuggestedGeneric,
        allConditionGenerics: List<SuggestedGeneric>,
        patientContext: ClinicalPatientContext
    ): GenericSafetyEvaluation? {
        if (!patientContext.hasAnySafetyContext) return null
        val profile = PatientRiskProfile.from(patientContext)
        val conflicts = collectGenericConflicts(generic, profile)
        if (conflicts.isEmpty()) return null

        val highestSeverity = conflicts.minByOrNull { it.first.ordinal }?.first ?: SafetySeverity.WARNING
        val safeAlternatives = allConditionGenerics.filter { candidate ->
            candidate.id != generic.id &&
                collectGenericConflicts(candidate, profile).isEmpty() &&
                (!candidate.therapeuticClass.equals(generic.therapeuticClass, ignoreCase = true) ||
                    candidate.therapeuticClass.isBlank())
        }.take(3)

        return GenericSafetyEvaluation(
            genericId = generic.id,
            conflicts = conflicts.map { it.second },
            severity = highestSeverity,
            recommendedSafeAlternatives = safeAlternatives
        )
    }

    fun evaluateAllGenericsSafety(
        generics: List<SuggestedGeneric>,
        patientContext: ClinicalPatientContext
    ): Map<Long, GenericSafetyEvaluation> {
        if (!patientContext.hasAnySafetyContext || generics.isEmpty()) return emptyMap()
        val result = LinkedHashMap<Long, GenericSafetyEvaluation>()
        for (generic in generics) {
            evaluateGenericSafety(generic, generics, patientContext)?.let { eval ->
                result[generic.id] = eval
            }
        }
        return result
    }

    private fun collectGenericConflicts(
        generic: SuggestedGeneric,
        profile: PatientRiskProfile
    ): List<Pair<SafetySeverity, String>> {
        val text = (generic.genericName + " " + generic.normalizedGeneric).lowercase(Locale.ROOT)
        return genericRules
            .flatMap { rule -> rule.evaluateGeneric(text, profile) }
            .distinctBy { it.second }
    }

    companion object {
        val Default: PrescriptionSafetyEngine = PrescriptionSafetyEngine()

        fun defaultPrescriptionRules(): List<PrescriptionSafetyRule> {
            val allergyRule = AllergyCrossReactivityRule()
            val pregnancyRule = PregnancySafetyRule()
            val pediatricRule = PediatricSafetyRule()
            val comorbidityRule = OrganComorbidityRule()
            return listOf(
                DuplicateSaltRule(),
                TherapeuticClassOverlapRule(),
                DrugInteractionRule(),
                allergyRule,
                pregnancyRule,
                pediatricRule,
                comorbidityRule
            )
        }

        fun defaultGenericRules(): List<GenericSafetyRule> = listOf(
            AllergyCrossReactivityRule(),
            PregnancySafetyRule(),
            PediatricSafetyRule(),
            OrganComorbidityRule()
        )
    }
}
