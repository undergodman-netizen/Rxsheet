package com.example.domain.csv

import com.example.domain.bodhi.BodhiLabelValidator
import com.example.domain.text.DrugNormalizer
import com.example.domain.text.GenericSaltNormalizer
import java.util.Locale

data class BodhiSRowDraft(
    val symptomName: String,
    val symptomNorm: String,
    val symptomCategory: String,
    val conditionName: String,
    val conditionNorm: String,
    val specialty: String,
    val clinicalSummary: String,
    val redFlags: String?,
    val weight: Double
)

data class BodhiMRowDraft(
    val conditionName: String,
    val conditionNorm: String,
    val genericName: String,
    val genericNorm: String,
    val therapyLine: String,
    val dosageNote: String
)

data class SynonymBridgeRowDraft(
    val internationalName: String,
    val internationalNorm: String,
    val indianCompositionTerm: String,
    val indianNorm: String
)

data class BodhiSHeaderMapping(
    val symptomIndex: Int,
    val conditionIndex: Int,
    val weightIndex: Int,
    val categoryIndex: Int,
    val specialtyIndex: Int,
    val summaryIndex: Int,
    val redFlagsIndex: Int
) {
    val isValid: Boolean get() = symptomIndex >= 0 && conditionIndex >= 0
}

data class BodhiMHeaderMapping(
    val conditionIndex: Int,
    val genericIndex: Int,
    val therapyLineIndex: Int,
    val dosageNoteIndex: Int
) {
    val isValid: Boolean get() = conditionIndex >= 0 && genericIndex >= 0
}

data class SynonymHeaderMapping(
    val internationalIndex: Int,
    val indianIndex: Int
) {
    val isValid: Boolean get() = internationalIndex >= 0 && indianIndex >= 0
}

/**
 * Pure-JVM auto-detecting CSV parsers for BODHI-S, BODHI-M, and Synonym Bridge files.
 * Reuses [StreamingCsvParserCore.readNextRecord] for memory-safe RFC-4180 streaming.
 */
object BodhiCsvParserCore {

    private fun normalizeHeaders(rawHeaders: List<String>): Map<String, Int> {
        return rawHeaders.mapIndexed { idx, raw ->
            val cleaned = raw
                .removePrefix("\uFEFF")
                .trim()
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
            cleaned to idx
        }.toMap()
    }

    private fun Map<String, Int>.findAny(vararg aliases: String): Int {
        for (alias in aliases) {
            this[alias]?.let { return it }
        }
        for (alias in aliases) {
            entries.firstOrNull { (key, _) ->
                !key.endsWith("_uuid") && !key.endsWith("_id") && key != "uuid" && key != "id" && key.contains(alias)
            }?.let { return it.value }
        }
        return -1
    }

    fun detectBodhiSHeaders(rawHeaders: List<String>): BodhiSHeaderMapping {
        val map = normalizeHeaders(rawHeaders)
        return BodhiSHeaderMapping(
            symptomIndex = map.findAny("symptom", "symptom_name", "chief_complaint", "complaint", "sign"),
            conditionIndex = map.findAny("condition", "condition_name", "disease", "diagnosis", "disorder"),
            weightIndex = map.findAny("weight", "score", "confidence", "relevance", "priority"),
            categoryIndex = map.findAny("category", "system", "symptom_category", "body_system"),
            specialtyIndex = map.findAny("specialty", "department", "clinical_specialty"),
            summaryIndex = map.findAny("summary", "clinical_summary", "description", "notes"),
            redFlagsIndex = map.findAny("red_flags", "red_flag", "warnings", "warning")
        )
    }

    fun detectBodhiMHeaders(rawHeaders: List<String>): BodhiMHeaderMapping {
        val map = normalizeHeaders(rawHeaders)
        return BodhiMHeaderMapping(
            conditionIndex = map.findAny("condition", "condition_name", "disease", "diagnosis", "indication"),
            genericIndex = map.findAny("generic", "generic_name", "drug", "molecule", "medicine", "active_ingredient", "salt"),
            therapyLineIndex = map.findAny("therapy_line", "line", "tier", "role", "category"),
            dosageNoteIndex = map.findAny("dosage_note", "dosage", "dose", "regimen", "notes", "guidance")
        )
    }

    fun detectSynonymHeaders(rawHeaders: List<String>): SynonymHeaderMapping {
        val map = normalizeHeaders(rawHeaders)
        return SynonymHeaderMapping(
            internationalIndex = map.findAny(
                "international_name", "international", "bodhi_generic", "usan", "inn", "source_generic", "generic_name", "from"
            ),
            indianIndex = map.findAny(
                "indian_composition_term", "indian_name", "indian_generic", "indian", "composition", "indian_composition", "target_salt", "synonym", "to"
            )
        )
    }

    fun parseBodhiSRow(fields: List<String>, mapping: BodhiSHeaderMapping): BodhiSRowDraft? {
        fun field(idx: Int): String = if (idx in fields.indices) fields[idx].trim() else ""

        val symptom = DrugNormalizer.cleanDisplayText(field(mapping.symptomIndex))
        val condition = DrugNormalizer.cleanDisplayText(field(mapping.conditionIndex))
        if (!BodhiLabelValidator.isValidClinicalLabel(symptom) || !BodhiLabelValidator.isValidClinicalLabel(condition)) {
            return null
        }

        val symptomNorm = DrugNormalizer.normalizeSearchText(symptom)
        val conditionNorm = DrugNormalizer.normalizeSearchText(condition)
        if (symptomNorm.isEmpty() || conditionNorm.isEmpty()) return null

        val weight = field(mapping.weightIndex).toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        val category = DrugNormalizer.cleanDisplayText(field(mapping.categoryIndex)).ifEmpty { "General" }
        val specialty = DrugNormalizer.cleanDisplayText(field(mapping.specialtyIndex)).ifEmpty { "General OPD" }
        val summary = DrugNormalizer.cleanDisplayText(field(mapping.summaryIndex))
            .ifEmpty { "Clinical condition mapped from BODHI-S dataset." }
        val redFlags = DrugNormalizer.cleanDisplayText(field(mapping.redFlagsIndex)).takeIf { it.isNotEmpty() }

        return BodhiSRowDraft(
            symptomName = symptom,
            symptomNorm = symptomNorm,
            symptomCategory = category,
            conditionName = condition,
            conditionNorm = conditionNorm,
            specialty = specialty,
            clinicalSummary = summary,
            redFlags = redFlags,
            weight = weight
        )
    }

    fun parseBodhiMRow(fields: List<String>, mapping: BodhiMHeaderMapping): BodhiMRowDraft? {
        fun field(idx: Int): String = if (idx in fields.indices) fields[idx].trim() else ""

        val condition = DrugNormalizer.cleanDisplayText(field(mapping.conditionIndex))
        val generic = DrugNormalizer.cleanDisplayText(field(mapping.genericIndex))
        if (!BodhiLabelValidator.isValidClinicalLabel(condition) || !BodhiLabelValidator.isValidClinicalLabel(generic)) {
            return null
        }

        val conditionNorm = DrugNormalizer.normalizeSearchText(condition)
        val genericNorm = GenericSaltNormalizer.normalizeGenericKey(generic)
        if (conditionNorm.isEmpty() || genericNorm.isEmpty()) return null

        val therapyLine = DrugNormalizer.cleanDisplayText(field(mapping.therapyLineIndex)).ifEmpty { "First-Line" }
        val dosageNote = DrugNormalizer.cleanDisplayText(field(mapping.dosageNoteIndex))
            .ifEmpty { "Verify adult/pediatric dosing per OPD guidelines." }

        return BodhiMRowDraft(
            conditionName = condition,
            conditionNorm = conditionNorm,
            genericName = generic,
            genericNorm = genericNorm,
            therapyLine = therapyLine,
            dosageNote = dosageNote
        )
    }

    fun parseSynonymRow(fields: List<String>, mapping: SynonymHeaderMapping): SynonymBridgeRowDraft? {
        fun field(idx: Int): String = if (idx in fields.indices) fields[idx].trim() else ""

        val international = DrugNormalizer.cleanDisplayText(field(mapping.internationalIndex))
        val indian = DrugNormalizer.cleanDisplayText(field(mapping.indianIndex))
        if (!BodhiLabelValidator.isValidClinicalLabel(international) || !BodhiLabelValidator.isValidClinicalLabel(indian)) {
            return null
        }

        val intlNorm = GenericSaltNormalizer.normalizeGenericKey(international)
        val indianNorm = GenericSaltNormalizer.normalizeGenericKey(indian)
        if (intlNorm.isEmpty() || indianNorm.isEmpty()) return null

        return SynonymBridgeRowDraft(
            internationalName = international,
            internationalNorm = intlNorm,
            indianCompositionTerm = indian,
            indianNorm = indianNorm
        )
    }
}
