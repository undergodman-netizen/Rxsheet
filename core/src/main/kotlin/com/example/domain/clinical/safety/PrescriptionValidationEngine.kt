package com.example.domain.clinical.safety

import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.SafetySeverity
import java.util.Locale

data class ValidationIssue(
    val code: String,
    val message: String,
    val itemId: String? = null,
    val isDecisionSupport: Boolean = true
)

data class PrescriptionValidationResult(
    val blockingErrors: List<ValidationIssue> = emptyList(),
    val warnings: List<ValidationIssue> = emptyList(),
    val decisionSupportLabel: String = "Clinical Decision Support (Not a Diagnosis) — Final clinician verification required."
) {
    val isValidForApproval: Boolean
        get() = blockingErrors.isEmpty()
}

/**
 * Pure domain validator gating OPD prescription approval before sign-off.
 * Surfaces missing dosing attributes, placeholder tokens, malformed units, unverified items,
 * duplicate salts, and therapeutic class overlaps without silently dropping or guessing fields.
 */
object PrescriptionValidationEngine {

    private val DOSAGE_UNIT_REGEX = Regex(
        """\b(?:mg|mcg|g|gm|ml|iu|drops?|puffs?|%|units?|tabs?|caps?|sachets?)\b|\bthin\s+layer\b""",
        RegexOption.IGNORE_CASE
    )

    fun validateDraft(
        draft: OpdPrescriptionDraft,
        patientContext: ClinicalPatientContext,
        safetyEngine: PrescriptionSafetyEngine = PrescriptionSafetyEngine.Default
    ): PrescriptionValidationResult {
        val blocking = mutableListOf<ValidationIssue>()
        val warnings = mutableListOf<ValidationIssue>()

        if (draft.conditionName.isBlank()) {
            blocking += ValidationIssue(
                code = "MISSING_DIAGNOSIS",
                message = "Enter a working or confirmed diagnosis before signing off."
            )
        }

        if (draft.items.isEmpty()) {
            blocking += ValidationIssue(
                code = "EMPTY_ITEMS",
                message = "Add at least one medication before approving the prescription."
            )
        }

        draft.items.forEach { item ->
            validateItem(item, blocking, warnings)
        }

        // Detect exact same-generic repeat even when composition strings are empty
        val seenGenerics = HashMap<String, String>()
        draft.items.forEach { item ->
            val key = item.genericName.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty()) {
                val firstBrand = seenGenerics.putIfAbsent(key, item.brandName.ifBlank { item.genericName })
                if (firstBrand != null) {
                    warnings += ValidationIssue(
                        code = "SAME_GENERIC_REPEAT",
                        message = "Repeated generic (${item.genericName}) across $firstBrand and ${item.brandName.ifBlank { item.genericName }}.",
                        itemId = item.id
                    )
                }
            }
        }

        val safetyAlerts = safetyEngine.evaluatePrescription(draft.items, patientContext)
        safetyAlerts.forEach { alert ->
            warnings += ValidationIssue(
                code = "SAFETY_${alert.severity.name}",
                message = "${alert.title}: ${alert.detail}"
            )
        }

        return PrescriptionValidationResult(
            blockingErrors = blocking.distinctBy { "${it.code}:${it.itemId}" },
            warnings = warnings.distinctBy { "${it.code}:${it.message}" }
        )
    }

    private fun validateItem(
        item: PrescriptionItem,
        blocking: MutableList<ValidationIssue>,
        warnings: MutableList<ValidationIssue>
    ) {
        val displayLabel = item.brandName.ifBlank { item.genericName }.ifBlank { "Unnamed item" }

        if (item.genericName.isBlank() && item.brandName.isBlank()) {
            blocking += ValidationIssue(
                code = "MISSING_DRUG_NAME",
                message = "A prescription row is missing both generic and brand names.",
                itemId = item.id
            )
        } else if (item.genericName.isBlank() || item.brandName.isBlank()) {
            warnings += ValidationIssue(
                code = "PARTIAL_DRUG_NAME",
                message = "$displayLabel is missing either its generic salt or brand label.",
                itemId = item.id
            )
        }

        if (item.hasUnverifiedPlaceholders) {
            blocking += ValidationIssue(
                code = "UNVERIFIED_PLACEHOLDER",
                message = "$displayLabel still contains an unverified placeholder dose/schedule token.",
                itemId = item.id
            )
        }

        if (!item.isDoseVerifiedByClinician) {
            blocking += ValidationIssue(
                code = "DOSE_NOT_VERIFIED",
                message = "Confirm and verify dosing for $displayLabel before approval.",
                itemId = item.id
            )
        }

        val missingFields = buildList {
            if (item.doseStrength.isBlank()) add("dose/strength")
            if (item.route.isBlank()) add("route")
            if (item.frequency.isBlank()) add("frequency")
            if (item.duration.isBlank()) add("duration")
        }
        if (missingFields.isNotEmpty()) {
            blocking += ValidationIssue(
                code = "MISSING_DOSING_FIELDS",
                message = "$displayLabel is missing: ${missingFields.joinToString(", ")}.",
                itemId = item.id
            )
        } else if (!item.hasUnverifiedPlaceholders && !DOSAGE_UNIT_REGEX.containsMatchIn(item.doseStrength)) {
            warnings += ValidationIssue(
                code = "UNRECOGNIZED_DOSE_UNIT",
                message = "$displayLabel strength '${item.doseStrength}' lacks a standard unit (mg, mcg, g, mL, IU, drops, puffs, %).",
                itemId = item.id
            )
        }
    }
}
