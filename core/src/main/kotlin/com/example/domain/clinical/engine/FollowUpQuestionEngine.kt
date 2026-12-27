package com.example.domain.clinical.engine

import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.ConditionSymptomEvidence
import com.example.domain.clinical.FollowUpQuestion
import com.example.domain.clinical.FollowUpQuestionKind
import com.example.domain.clinical.RankedDifferential
import com.example.domain.model.BodhiSymptom
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Generates high-information-gain follow-up questions that discriminate between top competing
 * BODHI-S differential diagnoses.
 */
object FollowUpQuestionEngine {

    private const val VITAL_QUESTION_ID = "vital_context_check"

    fun generate(
        topDifferentials: List<RankedDifferential>,
        selectedSymptoms: List<BodhiSymptom>,
        negativeSymptoms: List<BodhiSymptom>,
        skippedQuestionIds: Set<String>,
        evidenceByCondition: Map<Long, List<ConditionSymptomEvidence>>,
        symptomLookupById: Map<Long, BodhiSymptom>,
        patientContext: ClinicalPatientContext,
        maxQuestions: Int = 4
    ): List<FollowUpQuestion> {
        if (topDifferentials.isEmpty()) return emptyList()

        val askedSymptomIds = (selectedSymptoms.map { it.id } + negativeSymptoms.map { it.id }).toSet()
        val focusConditions = topDifferentials.take(5)
        val totalFocus = focusConditions.size

        val candidates = LinkedHashMap<Long, CandidateAccumulator>()
        for (diff in focusConditions) {
            val evList = evidenceByCondition[diff.condition.conditionId].orEmpty()
            for (ev in evList) {
                if (ev.symptomId in askedSymptomIds) continue
                val acc = candidates.getOrPut(ev.symptomId) {
                    CandidateAccumulator(
                        symptomId = ev.symptomId,
                        symptomName = ev.symptomName,
                        symptomCategory = ev.symptomCategory
                    )
                }
                val bilateral = (ev.sensitivityWeight * 0.4) + (ev.specificityWeight * 0.6)
                acc.maxSpecificityWeight = max(acc.maxSpecificityWeight, ev.specificityWeight)
                acc.sumBilateralWeight += bilateral
                if (ev.isStrongPredictor) {
                    acc.isStrongPredictorEdge = true
                }
                if (diff.condition.name !in acc.conditionNames) {
                    acc.conditionNames.add(diff.condition.name)
                }
            }
        }

        val discriminatorQuestions = candidates.values
            .mapNotNull { acc ->
                val qId = "sym_${acc.symptomId}"
                if (qId in skippedQuestionIds) return@mapNotNull null

                val targetSymptom = symptomLookupById[acc.symptomId] ?: BodhiSymptom(
                    id = acc.symptomId,
                    name = acc.symptomName,
                    normalizedName = acc.symptomName.lowercase(Locale.ROOT),
                    category = acc.symptomCategory
                )

                val presenceRatio = acc.conditionNames.size.toDouble() / max(1, totalFocus).toDouble()
                val splitQuality = 1.0 - abs(presenceRatio - 0.45)
                val isRedFlagSymptom = DifferentialRankingEngine.isUrgentSymptomName(acc.symptomName)
                val urgencyBonus = if (isRedFlagSymptom) 1.35 else 1.0
                val strongPredictorMultiplier = if (acc.isStrongPredictorEdge) 1.40 else 1.0
                val gainScore = (acc.maxSpecificityWeight * 0.65 + acc.sumBilateralWeight * 0.35) *
                    (0.55 + splitQuality) * urgencyBonus * strongPredictorMultiplier

                val targetCondPreview = acc.conditionNames.take(2).joinToString(" vs ")
                val rationale = when {
                    isRedFlagSymptom -> "Red-flag triage screen for ${acc.conditionNames.firstOrNull() ?: "acute illness"}"
                    acc.isStrongPredictorEdge -> "Strong BODHI-S predictor (high P(C|S)) for ${acc.conditionNames.firstOrNull().orEmpty()}"
                    acc.conditionNames.size == 1 -> "High-specificity discriminator for ${acc.conditionNames.first()}"
                    else -> "Helps differentiate $targetCondPreview"
                }

                FollowUpQuestion(
                    id = qId,
                    prompt = "Is ${acc.symptomName.lowercase(Locale.ROOT)} present?",
                    rationale = rationale,
                    kind = if (isRedFlagSymptom) {
                        FollowUpQuestionKind.RED_FLAG_SYMPTOM
                    } else {
                        FollowUpQuestionKind.DISCRIMINATOR_SYMPTOM
                    },
                    targetSymptom = targetSymptom,
                    targetConditionNames = acc.conditionNames.take(3),
                    informationGainScore = gainScore,
                    isStrongPredictorEdge = acc.isStrongPredictorEdge
                )
            }
            .sortedByDescending { it.informationGainScore }

        val result = discriminatorQuestions.take(maxQuestions).toMutableList()
        if (!patientContext.hasVitalsEntered &&
            VITAL_QUESTION_ID !in skippedQuestionIds &&
            result.size < maxQuestions
        ) {
            result.add(
                FollowUpQuestion(
                    id = VITAL_QUESTION_ID,
                    prompt = "Record baseline vitals (Temp, SpO₂, BP, Pulse) or allergies/comorbidities?",
                    rationale = "Improves severity triage and checks OPD prescription contraindications",
                    kind = FollowUpQuestionKind.VITAL_CHECK,
                    targetConditionNames = focusConditions.take(2).map { it.condition.name },
                    informationGainScore = 0.85
                )
            )
        }

        return result.take(maxQuestions)
    }

    private data class CandidateAccumulator(
        val symptomId: Long,
        val symptomName: String,
        val symptomCategory: String,
        var maxSpecificityWeight: Double = 0.0,
        var sumBilateralWeight: Double = 0.0,
        var isStrongPredictorEdge: Boolean = false,
        val conditionNames: MutableList<String> = mutableListOf()
    )
}
