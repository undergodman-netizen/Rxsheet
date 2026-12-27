package com.example.domain.clinical.engine

import com.example.domain.clinical.ClinicalManagementGuidance
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.model.BodhiConditionMatch
import java.util.Locale

/**
 * Synthesizes structured BODHI-M LOINC investigations, non-pharmacological guidance,
 * dietary/hydration advice, red-flag precautions, and follow-up plans for a condition.
 */
object ManagementGuidanceEngine {

    private val LAB_MONITORING_REGEX = Regex("Lab monitoring:\\s*([^|]+)", RegexOption.IGNORE_CASE)

    fun generate(
        condition: BodhiConditionMatch,
        patientContext: ClinicalPatientContext
    ): ClinicalManagementGuidance {
        val summary = condition.clinicalSummary
        val lowerName = condition.name.lowercase(Locale.ROOT)
        val lowerSpec = condition.specialty.lowercase(Locale.ROOT)

        val investigations = resolveInvestigations(condition, summary, lowerName, lowerSpec)
        val (nonPharm, diet) = resolveLifestyleAndDiet(lowerName, lowerSpec)
        val precautions = resolvePrecautions(condition, patientContext)
        val followUpPlan = resolveFollowUpPlan(condition, summary)

        return ClinicalManagementGuidance(
            conditionId = condition.conditionId,
            conditionName = condition.name,
            specialty = condition.specialty,
            recommendedInvestigations = investigations.distinct().take(6),
            nonPharmacologicalAdvice = nonPharm,
            dietAndHydration = diet,
            precautionsAndRedFlags = precautions.distinct().take(6),
            followUpPlan = followUpPlan
        )
    }

    private fun resolveInvestigations(
        condition: BodhiConditionMatch,
        summary: String,
        lowerName: String,
        lowerSpec: String
    ): List<String> {
        val investigations = mutableListOf<String>()
        condition.loincLabs.forEach { lab ->
            if (lab.isNotBlank() && lab !in investigations) {
                investigations.add(lab)
            }
        }
        LAB_MONITORING_REGEX.find(summary)?.groupValues?.getOrNull(1)
            ?.split(',', ';')
            ?.map { it.trim().trimEnd('.') }
            ?.filter { it.isNotEmpty() }
            ?.forEach { lab ->
                if (lab !in investigations) investigations.add(lab)
            }

        if (investigations.isNotEmpty()) return investigations

        return when {
            listOf("fever", "dengue", "malaria", "typhoid").any { it in lowerName } -> listOf(
                "CBC with Platelet Count & Hematocrit (LOINC 57021-8)",
                "CRP / ESR Inflammatory Markers (LOINC 1988-5)",
                "Targeted Fever Panel (NS1/IgM, Malaria Ag, or Blood Culture as clinically indicated)"
            )
            "urinary" in lowerName || "renal" in lowerSpec || "cystitis" in lowerName || "pyelonephritis" in lowerName -> listOf(
                "Urine Routine & Microscopy (LOINC 24356-8)",
                "Urine Culture & Sensitivity (LOINC 630-4)",
                "Serum Creatinine & Electrolytes (LOINC 2160-0)"
            )
            "pneumonia" in lowerName || "bronchitis" in lowerName || "asthma" in lowerName || "respiratory" in lowerSpec -> listOf(
                "Pulse Oximetry (SpO₂) Monitoring (LOINC 59408-5)",
                "CBC with Differential Count (LOINC 57021-8)",
                "Chest Radiograph (PA view) / Peak Expiratory Flow if persistent"
            )
            "diabetes" in lowerName || "hypertension" in lowerName || "cardio" in lowerSpec || "endocrin" in lowerSpec -> listOf(
                "Fasting & Post-Prandial Blood Glucose / HbA1c (LOINC 4548-4)",
                "Lipid Profile & Serum Creatinine / eGFR (LOINC 2160-0)",
                "12-Lead ECG & Urine Spot Albumin-Creatinine Ratio"
            )
            else -> listOf(
                "Complete Blood Count (CBC) (LOINC 57021-8)",
                "Baseline Renal & Hepatic Function Panel (RFT/LFT)"
            )
        }
    }

    private fun resolveLifestyleAndDiet(
        lowerName: String,
        lowerSpec: String
    ): Pair<List<String>, List<String>> = when {
        "respiratory" in lowerSpec || listOf("cough", "pharyngitis", "rhinitis", "pneumonia", "asthma").any { it in lowerName } -> Pair(
            listOf(
                "Warm saline gargles or steam inhalation 2–3 times daily for airway soothing.",
                "Adequate rest in a well-ventilated room; avoid smoke, dust, and cold drafts.",
                "Monitor resting SpO₂ and respiratory rate twice daily."
            ),
            listOf(
                "Warm oral fluids (soups, warm water, herbal infusions) at least 2–2.5 L/day.",
                "Soft, high-protein, easily digestible meals; avoid chilled or artificially sweetened beverages."
            )
        )
        "gastro" in lowerSpec || listOf("diarrhea", "gastritis", "reflux", "ulcer", "vomiting").any { it in lowerName } -> Pair(
            listOf(
                "Avoid recumbent posture for at least 2 hours after meals; elevate head-end of bed by 15–20 cm if reflux present.",
                "Strict hand hygiene and safe drinking water precautions.",
                "Avoid self-medication with OTC NSAIDs (Ibuprofen, Diclofenac, Aspirin)."
            ),
            listOf(
                "WHO Oral Rehydration Solution (ORS) sips after each loose episode + small, frequent bland meals (curd rice, banana, khichdi).",
                "Avoid spicy, deep-fried, acidic foods, caffeine, tobacco, and alcohol."
            )
        )
        "cardio" in lowerSpec || "hypertension" in lowerName || "endocrin" in lowerSpec || "diabetes" in lowerName -> Pair(
            listOf(
                "Maintain a home BP / capillary blood glucose log book (morning & evening).",
                "30–45 minutes of brisk walking or moderate aerobic activity 5 days/week once medically stable.",
                "Stress reduction, tobacco cessation, and 7–8 hours of regular sleep."
            ),
            listOf(
                "DASH / low-glycemic diet: restrict dietary sodium (< 5 g salt/day) and eliminate refined sugars.",
                "High-fiber whole grains, green leafy vegetables, pulses, and adequate hydration."
            )
        )
        "musculoskeletal" in lowerSpec || listOf("arthritis", "back", "sprain").any { it in lowerName } -> Pair(
            listOf(
                "Relative rest of the affected joint/spine; avoid heavy lifting or sudden twisting movements.",
                "Local hot fomentation or cold pack application for 15 minutes 2–3 times daily.",
                "Guided isometric strengthening and posture correction once acute pain subsides."
            ),
            listOf("Adequate calcium, Vitamin D, and protein intake with 2–2.5 L/day hydration.")
        )
        "dermat" in lowerSpec || listOf("tinea", "eczema", "urticaria", "rash").any { it in lowerName } -> Pair(
            listOf(
                "Keep affected skin clean and dry; wear loose, breathable cotton clothing.",
                "Avoid sharing towels/linens and avoid harsh alkaline soaps or scratching lesions."
            ),
            listOf("Adequate oral hydration; avoid known food triggers if urticarial hypersensitivity is suspected.")
        )
        else -> Pair(
            listOf(
                "Adequate physical rest and structured daily symptom monitoring.",
                "Avoid self-medication or premature discontinuation of prescribed therapy."
            ),
            listOf("Maintain oral hydration (2.5–3 L/day unless fluid-restricted) and balanced, freshly prepared meals.")
        )
    }

    private fun resolvePrecautions(
        condition: BodhiConditionMatch,
        patientContext: ClinicalPatientContext
    ): List<String> {
        val precautions = condition.redFlags
            .split(',', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableList()

        if (precautions.isEmpty()) {
            precautions.add("Seek urgent medical care if breathlessness, chest pain, confusion, persistent vomiting, or high-grade fever develops.")
        }
        if (patientContext.isPregnant) {
            precautions.add("Pregnancy context active: verify fetal safety category for all systemic medications before administration.")
        }
        val hasRenalRisk = patientContext.hasRenalImpairment ||
            patientContext.chronicComorbidities.any { it.contains("CKD", ignoreCase = true) || it.contains("Renal", ignoreCase = true) }
        if (hasRenalRisk) {
            precautions.add("Renal impairment precaution: avoid nephrotoxic NSAIDs and adjust renally cleared antimicrobial dosing.")
        }
        if (patientContext.chronicComorbidities.isNotEmpty()) {
            precautions.add("Active comorbidities (${patientContext.chronicComorbidities.joinToString(", ")}): monitor for disease-drug interactions.")
        }
        return precautions
    }

    private fun resolveFollowUpPlan(condition: BodhiConditionMatch, summary: String): String = when {
        condition.triageLevel.equals("EMERGENCY", ignoreCase = true) ||
            summary.contains("Triage: Emergency", ignoreCase = true) ->
            "Immediate acute stabilization / inpatient referral advised; review within 24 hours if managed on outpatient observation."
        condition.triageLevel.equals("WORRISOME", ignoreCase = true) ||
            summary.contains("Triage: Worrisome", ignoreCase = true) ->
            "Close OPD review in 48–72 hours with baseline investigation reports, or immediately if red-flag symptoms appear."
        else ->
            "OPD review in 3–5 days to assess clinical response, or earlier if symptoms worsen."
    }
}
