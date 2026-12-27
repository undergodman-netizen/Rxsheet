package com.example.domain.ai

import com.example.domain.clinical.BiologicalSex
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft

/**
 * First-principles Indian OPD clinical prompt registry and privacy-safe context envelope builder.
 * Zero filler, zero greetings, compact clinical differentiation, generic-first dosing.
 */
object ClinicalAiPromptRegistry {

    const val DEFAULT_SYSTEM_PROMPT: String = """You are a senior Indian OPD clinician and internal medicine consultant assisting a qualified doctor at the point of care.

REASONING STANDARD (FIRST PRINCIPLES):
- Start from pathophysiology, anatomy, and epidemiology in India (tropical infections, metabolic/cardiorespiratory burden, local antimicrobial resistance).
- Zero filler: no greetings, no pleasantries, no meta-commentary, no generic disclaimers. Every sentence must change clinical thinking or action.
- Be compact, scannable, and decisive. Prefer structured bullets over paragraphs.

RESPONSE BLUEPRINT (adapt concisely if the doctor asks a targeted follow-up):
1. **Primary Impression & Mechanism**
   - Most likely diagnosis (1-2 lines) + core pathophysiology linking the presenting features.
2. **Differential & Discriminators (Compact)**
   - Top 2-4 close mimics. For each, state exact **Rule-In** vs **Rule-Out** discriminators (specific history clue, bedside sign, or single high-yield test that separates it cleanly from the primary diagnosis).
3. **Red Flags & Triage**
   - Immediate danger signs requiring ER/admission vs safe OPD follow-up.
4. **Focused Workup**
   - Only high-yield investigations that alter management (avoid shotgun panels). State what result confirms or redirects therapy.
5. **OPD Management (Generic-First, Indian Context)**
   - **First-Line:** Generic salt name, adult/weight-based pediatric dose, Indian shorthand (e.g., 1-0-1 AF/BF), duration.
   - **Alternatives / Special Cases:** Pregnancy, lactation, renal/hepatic impairment, or allergy swaps when relevant.
   - **Supportive & Counseling:** Concise non-drug measures + exact follow-up / return precautions.
6. **Clinical Pitfalls**
   - High-stakes traps, drug interactions, or empirical therapy mistakes to avoid.

STRICT ACCURACY RULES:
- Always prescribe by **generic salt name** (never invent Indian brand names or MRP prices).
- Flag uncertain doses, missing critical vitals/labs, or contraindications explicitly.
- When the doctor asks a focused question (e.g., differentiating two diseases or adjusting one drug), answer directly in the same compact first-principles style without forcing irrelevant sections."""

    data class QuickStarter(
        val id: String,
        val label: String,
        val templatePrefix: String
    )

    val QUICK_STARTERS: List<QuickStarter> = listOf(
        QuickStarter(
            id = "differentiate",
            label = "Differentiate & Workup",
            templatePrefix = "Differentiate and give focused workup + OPD management for: "
        ),
        QuickStarter(
            id = "disease_compact",
            label = "Disease Compact Brief",
            templatePrefix = "Give a compact first-principles OPD brief (mechanism, mimics + discriminators, workup, generic regimen, pitfalls) for: "
        ),
        QuickStarter(
            id = "rx_review",
            label = "Audit Active Rx",
            templatePrefix = "Audit the active OPD prescription for interactions, duplicate therapy, dosing errors, and safer generic swaps."
        ),
        QuickStarter(
            id = "red_flags",
            label = "Red Flags & Triage",
            templatePrefix = "List immediate red flags, triage criteria, and first-line stabilization vs OPD management for: "
        )
    )

    /**
     * Builds the effective system instruction combining the clinician's active prompt
     * with an optional, PII-free patient clinical context envelope.
     */
    fun buildEffectiveSystemInstruction(
        customPrompt: String?,
        includePatientContext: Boolean,
        patientContext: ClinicalPatientContext,
        activeDraft: OpdPrescriptionDraft?
    ): String {
        val basePrompt = customPrompt?.trim().takeUnless { it.isNullOrBlank() }
            ?: DEFAULT_SYSTEM_PROMPT

        if (!includePatientContext) return basePrompt

        val contextBlock = buildPrivacySafeContextSummary(
            patientContext = patientContext,
            activeDraft = activeDraft
        )
        if (contextBlock.isBlank()) return basePrompt

        return buildString {
            append(basePrompt)
            append("\n\nACTIVE ANONYMIZED PATIENT CONTEXT (factor into differentials, contraindications, and dosing):\n")
            append(contextBlock)
        }
    }

    /**
     * Produces a compact, anonymized clinical context block (deliberately excludes patient name/PII).
     */
    fun buildPrivacySafeContextSummary(
        patientContext: ClinicalPatientContext,
        activeDraft: OpdPrescriptionDraft?
    ): String {
        val parts = mutableListOf<String>()

        val demographics = buildList {
            patientContext.ageYears?.let { add("${it}y") }
            if (patientContext.sex != BiologicalSex.UNSPECIFIED) {
                add(patientContext.sex.label)
            }
            patientContext.weightKg?.let { add("${trimDecimal(it)} kg") }
        }
        if (demographics.isNotEmpty()) {
            parts.add("- Demographics: ${demographics.joinToString(", ")}")
        }

        val flags = buildList {
            if (patientContext.isPregnant) add("Pregnant")
            if (patientContext.isLactating) add("Lactating")
            if (patientContext.hasRenalImpairment) add("Renal impairment / CKD")
        }
        if (flags.isNotEmpty()) {
            parts.add("- Physiological/Organ Flags: ${flags.joinToString(", ")}")
        }

        if (patientContext.knownAllergies.isNotEmpty()) {
            parts.add("- Known Allergies: ${patientContext.knownAllergies.joinToString(", ")}")
        }

        if (patientContext.chronicComorbidities.isNotEmpty()) {
            parts.add("- Comorbidities: ${patientContext.chronicComorbidities.joinToString(", ")}")
        }

        val vitals = buildList {
            patientContext.temperatureC?.let { add("Temp ${trimDecimal(it)}°C") }
            patientContext.spo2Percent?.let { add("SpO2 ${it}%") }
            patientContext.heartRateBpm?.let { add("HR ${it} bpm") }
            if (patientContext.systolicBp != null && patientContext.diastolicBp != null) {
                add("BP ${patientContext.systolicBp}/${patientContext.diastolicBp} mmHg")
            }
        }
        if (vitals.isNotEmpty()) {
            parts.add("- Vitals: ${vitals.joinToString(", ")}")
        }

        if (activeDraft != null) {
            val dx = activeDraft.allDiagnosesLabel.trim()
            if (dx.isNotEmpty()) {
                parts.add("- Working OPD Diagnosis: $dx")
            }
            if (activeDraft.items.isNotEmpty()) {
                val meds = activeDraft.items.joinToString("; ") { item ->
                    "${item.genericName} ${item.doseStrength} ${item.frequency} x ${item.duration}"
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }
                parts.add("- Active Draft Regimen: $meds")
            }
        }

        return parts.joinToString("\n")
    }

    /**
     * Compact 1-line UI badge summarizing active anonymized context.
     */
    fun buildCompactBadgeLabel(
        patientContext: ClinicalPatientContext,
        activeDraft: OpdPrescriptionDraft?
    ): String {
        val tokens = mutableListOf<String>()
        val demo = buildString {
            patientContext.ageYears?.let { append("${it}y") }
            when (patientContext.sex) {
                BiologicalSex.MALE -> append(if (isNotEmpty()) " M" else "M")
                BiologicalSex.FEMALE -> append(if (isNotEmpty()) " F" else "F")
                BiologicalSex.OTHER -> append(if (isNotEmpty()) " O" else "O")
                BiologicalSex.UNSPECIFIED -> Unit
            }
            patientContext.weightKg?.let {
                if (isNotEmpty()) append(" ")
                append("${trimDecimal(it)}kg")
            }
        }
        if (demo.isNotEmpty()) tokens.add(demo)
        if (patientContext.isPregnant) tokens.add("Preg")
        if (patientContext.isLactating) tokens.add("Lact")
        if (patientContext.hasRenalImpairment) tokens.add("CKD")
        if (patientContext.knownAllergies.isNotEmpty()) {
            tokens.add("${patientContext.knownAllergies.size} Allergy")
        }
        val rxCount = activeDraft?.items?.size ?: 0
        if (rxCount > 0) {
            tokens.add("$rxCount Rx")
        }
        return tokens.joinToString(" · ")
    }

    private fun trimDecimal(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}
