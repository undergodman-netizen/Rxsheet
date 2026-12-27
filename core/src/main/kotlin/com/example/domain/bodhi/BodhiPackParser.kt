package com.example.domain.bodhi

import com.example.domain.text.DrugNormalizer
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

/**
 * Streaming parser for the bundled offline BODHI Clinical Pack (`bodhi_clinical_pack.tsv`),
 * pre-compiled from the official Eka Care BODHI-S and BODHI-M open datasets
 * (CC-BY-SA-4.0, https://github.com/eka-care/BODHI).
 *
 * Line format (tab-separated, V2 and V3 compatible):
 * - `S \t normalized_name \t name \t category \t pipe_delimited_variants`
 * - `C \t normalized_name \t name \t specialty \t summary \t red_flags [\t triage_level \t acuity_type \t secondary_specialties \t condition_synonyms \t parent_condition_norm \t loinc_labs]`
 * - `L \t symptom_norm \t condition_norm \t weight [\t sensitivity_weight \t specificity_weight \t is_strong_predictor \t variant_modifiers]`
 * - `G \t condition_norm \t generic_name \t therapy_line \t dosage_note [\t therapeutic_class]`
 * - `Y \t clinical_term \t indian_salt_term`
 */
object BodhiLabelValidator {
    private val GARBLED_TOKEN_REGEX = Regex(".*[{}<>\\[\\]\\\\|^~`]+.*")
    private val NUMERIC_ONLY_REGEX = Regex("^[0-9.\\-+/\\s]+$")
    private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    private val HEX_HASH_REGEX = Regex("^[0-9a-fA-F]{16,}$")

    fun isValidClinicalLabel(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length < 2 || trimmed.length > 140) return false
        if (NUMERIC_ONLY_REGEX.matches(trimmed)) return false
        if (UUID_REGEX.matches(trimmed)) return false
        if (HEX_HASH_REGEX.matches(trimmed)) return false
        if (GARBLED_TOKEN_REGEX.matches(trimmed)) return false
        val lower = trimmed.lowercase()
        if (lower == "null" || lower == "nan" || lower == "none" || lower == "n/a" || lower == "unknown") {
            return false
        }
        return trimmed.any { it.isLetter() }
    }
}

object BodhiPackParser {

    const val ASSET_FILE_NAME = "bodhi_clinical_pack.tsv"

    /**
     * Current schema version of the bundled `bodhi_clinical_pack.tsv` asset.
     * Bumping this version triggers an automatic one-time upgrade of the local
     * BODHI tables on app startup.
     */
    const val CURRENT_PACK_VERSION = 4

    data class BundledBodhiSymptom(
        val normalizedName: String,
        val name: String,
        val category: String,
        val variantsCsv: String
    )

    data class BundledBodhiCondition(
        val normalizedName: String,
        val name: String,
        val specialty: String,
        val clinicalSummary: String,
        val redFlags: String,
        val triageLevel: String = "",
        val acuityType: String = "",
        val secondarySpecialtiesCsv: String = "",
        val conditionSynonymsCsv: String = "",
        val parentConditionNorm: String = "",
        val loincLabsCsv: String = ""
    )

    data class BundledSymptomConditionLink(
        val symptomNormalized: String,
        val conditionNormalized: String,
        val weight: Double,
        val sensitivityWeight: Double = weight,
        val specificityWeight: Double = weight,
        val isStrongPredictor: Boolean = false,
        val variantModifiersCsv: String = ""
    )

    data class BundledConditionGeneric(
        val conditionNormalized: String,
        val genericName: String,
        val normalizedGeneric: String,
        val therapyLine: String,
        val dosageNote: String,
        val therapeuticClass: String = ""
    )

    data class BundledSynonymPair(
        val clinicalTerm: String,
        val indianSaltTerm: String
    )

    data class BundledBodhiPack(
        val symptoms: List<BundledBodhiSymptom>,
        val conditions: List<BundledBodhiCondition>,
        val links: List<BundledSymptomConditionLink>,
        val generics: List<BundledConditionGeneric>,
        val synonyms: List<BundledSynonymPair>
    )

    fun parseGzip(inputStream: InputStream): BundledBodhiPack = parse(inputStream)

    fun parse(inputStream: InputStream): BundledBodhiPack {
        val symptoms = ArrayList<BundledBodhiSymptom>(600)
        val conditions = ArrayList<BundledBodhiCondition>(600)
        val links = ArrayList<BundledSymptomConditionLink>(5200)
        val generics = ArrayList<BundledConditionGeneric>(1300)
        val synonyms = ArrayList<BundledSynonymPair>(120)

        val pb = java.io.PushbackInputStream(inputStream, 2)
        val b1 = pb.read()
        val b2 = pb.read()
        if (b2 != -1) pb.unread(b2)
        if (b1 != -1) pb.unread(b1)
        val effectiveStream: InputStream = if (b1 == 0x1f && b2 == 0x8b) {
            java.util.zip.GZIPInputStream(pb)
        } else {
            pb
        }

        BufferedReader(InputStreamReader(effectiveStream, Charsets.UTF_8), 32 * 1024).use { reader ->
            var line = reader.readLine()
            while (line != null) {
                val trimmed = line.trim()
                if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                    val parts = trimmed.split('\t')
                    when (parts[0]) {
                        "S" -> if (parts.size >= 4) {
                            val normName = parts[1].trim().ifEmpty { DrugNormalizer.normalize(parts[2]) }
                            val name = parts[2].trim()
                            val category = parts[3].trim().ifEmpty { "General Clinical" }
                            val variantsCsv = parts.getOrNull(4)?.trim().orEmpty()
                            if (normName.isNotEmpty() && BodhiLabelValidator.isValidClinicalLabel(name)) {
                                symptoms.add(BundledBodhiSymptom(normName, name, category, variantsCsv))
                            }
                        }

                        "C" -> if (parts.size >= 4) {
                            val normName = parts[1].trim().ifEmpty { DrugNormalizer.normalize(parts[2]) }
                            val name = parts[2].trim()
                            val specialty = parts[3].trim().ifEmpty { "General Medicine" }
                            val summary = parts.getOrNull(4)?.trim().orEmpty()
                            val redFlags = parts.getOrNull(5)?.trim().orEmpty()
                            val triageLevel = parts.getOrNull(6)?.trim().orEmpty()
                            val acuityType = parts.getOrNull(7)?.trim().orEmpty()
                            val secondarySpecialties = parts.getOrNull(8)?.trim().orEmpty()
                            val conditionSynonyms = parts.getOrNull(9)?.trim().orEmpty()
                            val parentConditionNorm = parts.getOrNull(10)?.trim().orEmpty()
                            val loincLabs = parts.getOrNull(11)?.trim().orEmpty()
                            if (normName.isNotEmpty() && BodhiLabelValidator.isValidClinicalLabel(name)) {
                                conditions.add(
                                    BundledBodhiCondition(
                                        normalizedName = normName,
                                        name = name,
                                        specialty = specialty,
                                        clinicalSummary = summary,
                                        redFlags = redFlags,
                                        triageLevel = triageLevel,
                                        acuityType = acuityType,
                                        secondarySpecialtiesCsv = secondarySpecialties,
                                        conditionSynonymsCsv = conditionSynonyms,
                                        parentConditionNorm = parentConditionNorm,
                                        loincLabsCsv = loincLabs
                                    )
                                )
                            }
                        }

                        "L" -> if (parts.size >= 4) {
                            val sNorm = parts[1].trim()
                            val cNorm = parts[2].trim()
                            val weight = parts[3].trim().toDoubleOrNull()?.coerceIn(0.1, 5.0) ?: 1.0
                            val sensWeight = parts.getOrNull(4)?.trim()?.toDoubleOrNull()?.coerceIn(0.1, 5.0) ?: weight
                            val specWeight = parts.getOrNull(5)?.trim()?.toDoubleOrNull()?.coerceIn(0.1, 5.0) ?: weight
                            val isStrong = parts.getOrNull(6)?.trim() == "1" ||
                                parts.getOrNull(6)?.trim().equals("true", ignoreCase = true)
                            val variantMods = parts.getOrNull(7)?.trim().orEmpty()
                            if (sNorm.isNotEmpty() && cNorm.isNotEmpty()) {
                                links.add(
                                    BundledSymptomConditionLink(
                                        symptomNormalized = sNorm,
                                        conditionNormalized = cNorm,
                                        weight = weight,
                                        sensitivityWeight = sensWeight,
                                        specificityWeight = specWeight,
                                        isStrongPredictor = isStrong,
                                        variantModifiersCsv = variantMods
                                    )
                                )
                            }
                        }

                        "G" -> if (parts.size >= 3) {
                            val cNorm = parts[1].trim()
                            val genericName = parts[2].trim()
                            val normGeneric = DrugNormalizer.normalize(genericName)
                            val therapyLine = parts.getOrNull(3)?.trim().orEmpty().ifEmpty { "First-Line" }
                            val dosageNote = parts.getOrNull(4)?.trim().orEmpty()
                            val therapeuticClass = parts.getOrNull(5)?.trim().orEmpty()
                            if (cNorm.isNotEmpty() && normGeneric.isNotEmpty()) {
                                generics.add(
                                    BundledConditionGeneric(
                                        conditionNormalized = cNorm,
                                        genericName = genericName,
                                        normalizedGeneric = normGeneric,
                                        therapyLine = therapyLine,
                                        dosageNote = dosageNote,
                                        therapeuticClass = therapeuticClass
                                    )
                                )
                            }
                        }

                        "Y" -> if (parts.size >= 3) {
                            val cTerm = DrugNormalizer.normalize(parts[1])
                            val sTerm = DrugNormalizer.normalize(parts[2])
                            if (cTerm.isNotEmpty() && sTerm.isNotEmpty()) {
                                synonyms.add(BundledSynonymPair(cTerm, sTerm))
                            }
                        }
                    }
                }
                line = reader.readLine()
            }
        }

        return BundledBodhiPack(
            symptoms = symptoms,
            conditions = conditions,
            links = links,
            generics = generics,
            synonyms = synonyms
        )
    }
}
