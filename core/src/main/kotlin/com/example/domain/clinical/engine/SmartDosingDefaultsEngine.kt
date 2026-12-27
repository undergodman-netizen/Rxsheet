package com.example.domain.clinical.engine

import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.DosageFormCategory
import com.example.domain.model.Drug
import java.util.Locale

data class SmartDrugDosingDefaults(
    val doseStrength: String,
    val route: String,
    val frequency: String,
    val duration: String,
    val instructions: String,
    val therapyRole: String
)

/**
 * Pure domain heuristic engine deriving sensible initial Indian OPD dosing defaults
 * from a [Drug] catalog entry's composition, form, and pack metadata.
 */
object SmartDosingDefaultsEngine {

    private val STRENGTH_FALLBACK_REGEX =
        Regex("""\b\d+(?:\.\d+)?\s*(?:mg|mcg|g|gm|ml|iu|%)\b""", RegexOption.IGNORE_CASE)

    private val PPI_SALTS = listOf(
        "pantoprazole", "rabeprazole", "omeprazole", "esomeprazole", "lansoprazole"
    )
    private val HS_SALTS = listOf(
        "montelukast", "atorvastatin", "rosuvastatin", "amitriptyline", "alprazolam", "zolpidem"
    )
    private val CHRONIC_SALTS = listOf(
        "telmisartan", "amlodipine", "metformin", "glimepiride", "losartan",
        "thyroxine", "levothyroxine", "atenolol", "metoprolol"
    )
    private val ANTIBIOTIC_SALTS = listOf(
        "amoxycillin", "amoxicillin", "clavulan", "cefixime", "cefuroxime",
        "ciprofloxacin", "levofloxacin", "ofloxacin", "doxycycline", "metronidazole"
    )
    private val SOS_ANALGESIC_SALTS = listOf(
        "paracetamol", "acetaminophen", "ibuprofen", "diclofenac",
        "aceclofenac", "domperidone", "ondansetron"
    )

    fun buildDefaults(drug: Drug): SmartDrugDosingDefaults {
        val formInfo = ClinicalDisplayFormatter.classifyDosageForm(drug.name, drug.packSizeLabel)
        val saltLower = (drug.composition + " " + drug.name).lowercase(Locale.ROOT)

        val parsedStrengths = drug.compositionParts
            .mapNotNull { it.strength?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .joinToString(" + ")
            .ifBlank {
                STRENGTH_FALLBACK_REGEX
                    .find(drug.name)
                    ?.value
                    .orEmpty()
            }

        val defaultRoute = when (formInfo.category) {
            DosageFormCategory.ORAL_TABLET,
            DosageFormCategory.ORAL_CAPSULE,
            DosageFormCategory.ORAL_LIQUID -> "PO (Oral)"
            DosageFormCategory.INJECTION -> "IV / IM"
            DosageFormCategory.TOPICAL -> "Topical (Apply)"
            DosageFormCategory.OPHTHALMIC_OTIC -> "Drops (Eye/Ear)"
            DosageFormCategory.NASAL -> "Nasal Spray"
            DosageFormCategory.INHALATION -> "Inhalation"
            DosageFormCategory.OTHER -> "PO (Oral)"
        }

        val doseStrength = when {
            formInfo.category == DosageFormCategory.ORAL_LIQUID ->
                if (parsedStrengths.isNotBlank()) "5 mL ($parsedStrengths)" else "5 mL"
            formInfo.category == DosageFormCategory.OPHTHALMIC_OTIC ||
                formInfo.category == DosageFormCategory.NASAL -> "2 drops"
            formInfo.category == DosageFormCategory.INHALATION -> "2 puffs"
            formInfo.category == DosageFormCategory.TOPICAL -> "Thin layer"
            parsedStrengths.isNotBlank() -> parsedStrengths
            else -> "1 unit"
        }

        val isPpi = PPI_SALTS.any { it in saltLower }
        val isHsDrug = HS_SALTS.any { it in saltLower }
        val isAzithro = "azithromycin" in saltLower
        val isChronic = CHRONIC_SALTS.any { it in saltLower }
        val isAntibiotic = ANTIBIOTIC_SALTS.any { it in saltLower }
        val isSosAnalgesic = SOS_ANALGESIC_SALTS.any { it in saltLower }

        val frequency = when {
            isPpi || isAzithro || isChronic -> "1-0-0 (OD)"
            isHsDrug -> "0-0-1 (HS)"
            isAntibiotic -> "1-0-1 (BID)"
            formInfo.category == DosageFormCategory.OPHTHALMIC_OTIC -> "1-1-1-1 (QID)"
            isSosAnalgesic -> "1-0-1 (BID)"
            else -> "1-0-1 (BID)"
        }

        val duration = when {
            isAzithro -> "3 days"
            isChronic -> "30 days"
            isAntibiotic -> "5 days"
            isSosAnalgesic -> "3 days"
            else -> "5 days"
        }

        val instructions = when {
            isPpi -> "Before breakfast"
            isHsDrug -> "At bedtime"
            formInfo.category == DosageFormCategory.ORAL_LIQUID -> "Shake well · After food"
            formInfo.category == DosageFormCategory.TOPICAL -> "Apply locally over affected area"
            formInfo.category == DosageFormCategory.OPHTHALMIC_OTIC -> "Instill in affected eye/ear"
            else -> "After food"
        }

        val role = when {
            isAntibiotic || isAzithro -> "Antibiotic"
            isPpi -> "Gastro Support"
            isChronic -> "Maintenance"
            isSosAnalgesic -> "Symptomatic"
            else -> "First-Line"
        }

        return SmartDrugDosingDefaults(
            doseStrength = doseStrength,
            route = defaultRoute,
            frequency = frequency,
            duration = duration,
            instructions = instructions,
            therapyRole = role
        )
    }
}
