package com.example.domain.clinical.engine

import com.example.domain.clinical.BiologicalSex
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.ConditionSymptomEvidence
import com.example.domain.clinical.DifferentialConfidenceTier
import com.example.domain.clinical.RankedDifferential
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.BodhiSymptom
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Bilateral BODHI-S differential diagnosis ranking engine combining sensitivity P(S|C),
 * specificity P(C|S), pathognomonic predictors, qualifier variants, vitals, and red flags.
 */
object DifferentialRankingEngine {

    private val URGENT_SYMPTOM_KEYWORDS = listOf(
        "chest pain", "hemoptysis", "shortness of breath", "dyspnea", "breathlessness",
        "syncope", "seizure", "confusion", "altered sensorium", "hematemesis",
        "melena", "focal weakness", "paralysis", "cyanosis", "stridor", "oliguria"
    )

    fun isUrgentSymptomName(name: String): Boolean {
        val low = name.lowercase(Locale.ROOT)
        return URGENT_SYMPTOM_KEYWORDS.any { it in low }
    }

    fun rank(
        candidates: List<BodhiConditionMatch>,
        selectedSymptoms: List<BodhiSymptom>,
        negativeSymptoms: List<BodhiSymptom>,
        evidenceByCondition: Map<Long, List<ConditionSymptomEvidence>>,
        patientContext: ClinicalPatientContext
    ): List<RankedDifferential> {
        if (candidates.isEmpty()) return emptyList()

        val selectedById = selectedSymptoms.associateBy { it.id }
        val selectedIds = selectedById.keys
        val negativeIds = negativeSymptoms.map { it.id }.toSet()
        val selectedNamesLower = selectedSymptoms.map { it.name.lowercase(Locale.ROOT) }.toSet()
        val negativeNamesLower = negativeSymptoms.map { it.name.lowercase(Locale.ROOT) }.toSet()

        val rawScored = candidates.map { condition ->
            scoreCandidate(
                condition = condition,
                evidence = evidenceByCondition[condition.conditionId].orEmpty(),
                selectedById = selectedById,
                selectedIds = selectedIds,
                negativeIds = negativeIds,
                selectedNamesLower = selectedNamesLower,
                negativeNamesLower = negativeNamesLower,
                selectedSymptoms = selectedSymptoms,
                patientContext = patientContext
            )
        }.sortedWith(
            compareByDescending<ScoredCandidate> { it.adjustedScore }
                .thenByDescending { it.condition.matchedSymptomCount }
                .thenBy { it.condition.name }
        )

        val topScore = rawScored.firstOrNull()?.adjustedScore?.coerceAtLeast(1.0) ?: 1.0

        return rawScored.map { scored ->
            val relativeRatio = (scored.adjustedScore / topScore).coerceIn(0.1, 1.0)
            val blended = (relativeRatio * 0.65 + scored.coverageRatio * 0.35)
            val confidencePercent = (blended * 96.0).roundToInt().coerceIn(14, 96)
            val tier = when {
                confidencePercent >= 72 -> DifferentialConfidenceTier.HIGH
                confidencePercent >= 45 -> DifferentialConfidenceTier.MODERATE
                else -> DifferentialConfidenceTier.POSSIBLE
            }

            RankedDifferential(
                condition = scored.condition,
                adjustedScore = scored.adjustedScore,
                confidencePercent = confidencePercent,
                confidenceTier = tier,
                supportingSymptoms = scored.supporting,
                missingKeySymptoms = scored.missingKey,
                ruledOutSymptoms = scored.ruledOut,
                redFlagTriggered = scored.redFlagTriggered,
                redFlagSummary = scored.condition.redFlags.ifBlank {
                    "Monitor for clinical deterioration, hemodynamic instability, or persistent high-grade fever."
                },
                strongPredictorSymptoms = scored.strongPredictors,
                matchedVariants = scored.matchedVariants,
                loincLabs = scored.condition.loincLabs,
                secondarySpecialties = scored.condition.secondarySpecialties
            )
        }
    }

    private fun scoreCandidate(
        condition: BodhiConditionMatch,
        evidence: List<ConditionSymptomEvidence>,
        selectedById: Map<Long, BodhiSymptom>,
        selectedIds: Set<Long>,
        negativeIds: Set<Long>,
        selectedNamesLower: Set<String>,
        negativeNamesLower: Set<String>,
        selectedSymptoms: List<BodhiSymptom>,
        patientContext: ClinicalPatientContext
    ): ScoredCandidate {
        val supporting = mutableListOf<String>()
        val missingKey = mutableListOf<String>()
        val ruledOut = mutableListOf<String>()
        val strongPredictors = mutableListOf<String>()
        val matchedVariants = mutableListOf<String>()

        var positiveWeight = 0.0
        var negativePenalty = 0.0
        var totalPossibleWeight = 0.0
        var variantBonus = 0.0
        var strongPredictorBonus = 0.0

        if (evidence.isNotEmpty()) {
            for (ev in evidence) {
                val bilateralBase = (ev.sensitivityWeight * 0.45) + (ev.specificityWeight * 0.55)
                totalPossibleWeight += bilateralBase
                val lowerSym = ev.symptomName.lowercase(Locale.ROOT)
                val isPositive = ev.symptomId in selectedIds || lowerSym in selectedNamesLower
                val isNegative = ev.symptomId in negativeIds || lowerSym in negativeNamesLower

                when {
                    isPositive -> {
                        supporting.add(ev.symptomName)
                        positiveWeight += bilateralBase
                        if (ev.isStrongPredictor) {
                            strongPredictors.add(ev.symptomName)
                            strongPredictorBonus += 0.70
                        }
                        val chosenVariant = selectedById[ev.symptomId]?.selectedVariant
                        if (!chosenVariant.isNullOrBlank()) {
                            val exactVariantMatch = ev.variantModifiers.any { mod ->
                                mod.equals(chosenVariant, ignoreCase = true) ||
                                    chosenVariant.contains(mod, ignoreCase = true) ||
                                    mod.contains(chosenVariant, ignoreCase = true)
                            }
                            if (exactVariantMatch) {
                                matchedVariants.add("${ev.symptomName}: $chosenVariant")
                                variantBonus += 0.65
                            } else {
                                variantBonus += computeHeuristicVariantBonus(condition, chosenVariant)
                            }
                        }
                    }

                    isNegative -> {
                        ruledOut.add(ev.symptomName)
                        val sensitivityMultiplier = if (ev.sensitivityWeight >= 2.2) 1.05 else 0.75
                        negativePenalty += ev.sensitivityWeight * sensitivityMultiplier
                    }

                    else -> {
                        if (ev.weight >= 1.5 || ev.isStrongPredictor || missingKey.size < 3) {
                            missingKey.add(ev.symptomName)
                        }
                    }
                }
            }
        } else {
            supporting.addAll(condition.matchedSymptomNames)
            positiveWeight = condition.relevanceScore
            totalPossibleWeight = max(condition.relevanceScore, condition.totalSymptomCount * 1.8)
        }

        val contextAdjustment = computePatientContextAdjustment(condition, patientContext)
        val redFlagTriggered = isRedFlagTriggered(condition, selectedSymptoms, patientContext)
        val adjustedScore = max(
            0.15,
            positiveWeight + strongPredictorBonus + variantBonus - negativePenalty + contextAdjustment
        )
        val coverageRatio = if (totalPossibleWeight > 0.0) {
            (positiveWeight / totalPossibleWeight).coerceIn(0.08, 1.0)
        } else {
            0.5
        }

        return ScoredCandidate(
            condition = condition,
            adjustedScore = adjustedScore,
            coverageRatio = coverageRatio,
            supporting = supporting.distinct(),
            missingKey = missingKey.distinct().take(4),
            ruledOut = ruledOut.distinct(),
            redFlagTriggered = redFlagTriggered,
            strongPredictors = strongPredictors.distinct(),
            matchedVariants = matchedVariants.distinct()
        )
    }

    private fun computeHeuristicVariantBonus(
        condition: BodhiConditionMatch,
        variant: String?
    ): Double {
        if (variant.isNullOrBlank()) return 0.0
        val lowerVar = variant.lowercase(Locale.ROOT)
        val lowerSummary = (condition.name + " " + condition.clinicalSummary + " " + condition.acuityType).lowercase(Locale.ROOT)
        var bonus = 0.0
        if ("acute" in lowerVar && "acute" in lowerSummary) bonus += 0.35
        if ("chronic" in lowerVar && "chronic" in lowerSummary) bonus += 0.35
        if ("productive" in lowerVar && ("pneumonia" in lowerSummary || "bronchitis" in lowerSummary)) bonus += 0.4
        if ("dry" in lowerVar && ("asthma" in lowerSummary || "viral" in lowerSummary || "allergic" in lowerSummary || "atypical" in lowerSummary)) bonus += 0.35
        if ("high-grade" in lowerVar && ("dengue" in lowerSummary || "malaria" in lowerSummary || "typhoid" in lowerSummary || "pneumonia" in lowerSummary || "pyelonephritis" in lowerSummary)) bonus += 0.4
        if (("radiating" in lowerVar || "crushing" in lowerVar) &&
            ("coronary" in lowerSummary || "angina" in lowerSummary || "myocardial" in lowerSummary)
        ) {
            bonus += 0.6
        }
        return min(0.75, bonus)
    }

    private fun computePatientContextAdjustment(
        condition: BodhiConditionMatch,
        context: ClinicalPatientContext
    ): Double {
        var delta = 0.0
        val text = (condition.name + " " + condition.clinicalSummary).lowercase(Locale.ROOT)

        context.spo2Percent?.let { spo2 ->
            if (spo2 < 94 && ("pneumonia" in text || "asthma" in text || "copd" in text || "respiratory" in text || "embolism" in text)) {
                delta += 1.1
            }
        }
        context.temperatureC?.let { temp ->
            if (temp >= 38.3 && ("fever" in text || "infection" in text || "pneumonia" in text || "dengue" in text || "malaria" in text || "typhoid" in text || "pyelonephritis" in text)) {
                delta += 0.7
            }
        }
        context.systolicBp?.let { sbp ->
            if (sbp >= 140 && ("hypertension" in text || "cardiovascular" in text || "stroke" in text)) {
                delta += 0.9
            }
        }
        if (context.sex == BiologicalSex.MALE && ("pregnancy" in text || "ectopic" in text || "preeclampsia" in text || "menstrual" in text || "vaginal" in text || "ovarian" in text)) {
            delta -= 4.0
        }
        if (context.sex == BiologicalSex.FEMALE && ("prostate" in text || "prostatic" in text || "testicular" in text || "scrotal" in text)) {
            delta -= 4.0
        }
        return delta
    }

    private fun isRedFlagTriggered(
        condition: BodhiConditionMatch,
        selectedSymptoms: List<BodhiSymptom>,
        context: ClinicalPatientContext
    ): Boolean {
        if (condition.triageLevel.equals("EMERGENCY", ignoreCase = true) ||
            condition.clinicalSummary.contains("Triage: Emergency", ignoreCase = true)
        ) {
            return true
        }
        if (context.spo2Percent != null && context.spo2Percent < 92) return true
        if (context.systolicBp != null && (context.systolicBp >= 180 || context.systolicBp < 90)) return true
        if (context.temperatureC != null && context.temperatureC >= 39.5) return true

        val redText = condition.redFlags.lowercase(Locale.ROOT)
        return selectedSymptoms.any { sym ->
            val sLow = sym.name.lowercase(Locale.ROOT)
            isUrgentSymptomName(sLow) || (redText.isNotEmpty() && sLow in redText)
        }
    }

    private data class ScoredCandidate(
        val condition: BodhiConditionMatch,
        val adjustedScore: Double,
        val coverageRatio: Double,
        val supporting: List<String>,
        val missingKey: List<String>,
        val ruledOut: List<String>,
        val redFlagTriggered: Boolean,
        val strongPredictors: List<String>,
        val matchedVariants: List<String>
    )
}
