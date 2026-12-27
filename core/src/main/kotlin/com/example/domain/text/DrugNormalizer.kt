package com.example.domain.text

import com.example.domain.model.CompositionIngredient
import java.util.Locale

/**
 * Normalization utilities for clinical brand names, salt compositions,
 * FTS4 query sanitization, and CSV field parsing.
 */
object DrugNormalizer {

    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val UNIT_SPACE_REGEX = Regex("(\\d)\\s*(mg|mcg|µg|ug|g|gm|ml|iu|%|w/v|w/w|v/v)\\b")
    private val SLASH_SPACE_REGEX = Regex("\\s*/\\s*")
    private val TRAILING_DECIMAL_ZERO_REGEX = Regex("(\\d+\\.\\d*?[1-9])0+(?=[a-z%])|(\\d+)\\.0+(?=[a-z%])")
    private val STRENGTH_PARENS_REGEX = Regex("^(.+?)\\s*\\(([^()]+)\\)\\s*$")
    private val TRAILING_NA_PARENS_REGEX = Regex("\\(\\s*(?:na|n/a|null)\\s*\\)", RegexOption.IGNORE_CASE)
    private val TRAILING_STRENGTH_REGEX =
        Regex("^(.+?)\\s+(\\d+(?:\\.\\d+)?\\s*(?:mg|mcg|g|gm|ml|iu|%|w/v|w/w|v/v)(?:/\\d+(?:\\.\\d+)?\\s*(?:ml|g))?)$", RegexOption.IGNORE_CASE)
    private val PRICE_CLEAN_REGEX = Regex("[^0-9.]")

    private val SALT_ALIAS_REPLACEMENTS: List<Pair<Regex, String>> = listOf(
        Regex("\\bparacetamol\\s*/\\s*acetaminophen\\b") to "paracetamol",
        Regex("\\bacetaminophen\\s*/\\s*paracetamol\\b") to "paracetamol",
        Regex("\\bacetaminophen\\b") to "paracetamol",
        Regex("\\bpcm\\b") to "paracetamol",
        Regex("\\bamoxicillin\\b") to "amoxycillin",
        Regex("\\bpotassium\\s+clavulanate\\b") to "clavulanic acid",
        Regex("\\bclavulanate\\s+potassium\\b") to "clavulanic acid",
        Regex("\\bclavulanate\\b") to "clavulanic acid",
        Regex("\\blevocetrizine\\b") to "levocetirizine",
        Regex("\\bcholecalciferol\\b") to "vitamin d3",
        Regex("\\bcolecalciferol\\b") to "vitamin d3",
        Regex("\\bfrusemide\\b") to "furosemide",
        Regex("\\blignocaine\\b") to "lidocaine",
        Regex("\\balbuterol\\b") to "salbutamol",
        Regex("\\bphenobarbitone\\b") to "phenobarbital",
        Regex("\\bglyburide\\b") to "glibenclamide",
        Regex("\\badrenaline\\b") to "epinephrine"
    )

    fun normalizeSearchText(raw: String): String {
        if (raw.isBlank()) return ""
        return NON_ALNUM_REGEX
            .replace(raw.lowercase(Locale.ROOT), " ")
            .trim()
    }

    fun normalize(raw: String): String = normalizeSearchText(raw)

    fun combineCompositions(
        part1: String?,
        part2: String?,
        singleComposition: String? = null
    ): String {
        val cleanedSingle = cleanDisplayText(singleComposition.orEmpty())
            .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) && !it.equals("na", ignoreCase = true) }

        val cleanedParts = listOfNotNull(part1, part2)
            .map { cleanDisplayText(it) }
            .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) && !it.equals("na", ignoreCase = true) }

        if (cleanedSingle != null) {
            val singleSaltCount = cleanedSingle.split('+').count { it.isNotBlank() }
            if (cleanedParts.isEmpty() || singleSaltCount >= cleanedParts.size) {
                return cleanedSingle
            }
        }
        if (cleanedParts.isNotEmpty()) {
            return cleanedParts.joinToString(" + ")
        }
        return ""
    }

    fun buildCompositionKey(composition: String): String {
        if (composition.isBlank()) return ""
        val parts = composition
            .split('+', '&')
            .map { rawPart ->
                var lowered = TRAILING_NA_PARENS_REGEX.replace(rawPart.lowercase(Locale.ROOT), " ")
                    .replace("(", " ")
                    .replace(")", " ")
                for ((pattern, replacement) in SALT_ALIAS_REPLACEMENTS) {
                    lowered = pattern.replace(lowered, replacement)
                }
                lowered = SLASH_SPACE_REGEX.replace(lowered, "/")
                lowered = UNIT_SPACE_REGEX.replace(lowered) { match ->
                    val rawUnit = match.groupValues[2]
                    val canonicalUnit = when (rawUnit) {
                        "gm" -> "g"
                        "µg", "ug" -> "mcg"
                        else -> rawUnit
                    }
                    "${match.groupValues[1]}$canonicalUnit"
                }
                lowered = lowered
                    .replace(Regex("(\\d)i\\.u\\.?\\b"), "$1iu")
                    .replace(Regex("(\\d)units?\\b"), "$1iu")
                    .replace(Regex("\\b0\\.5g\\b(?!/)"), "500mg")
                    .replace(Regex("\\b0\\.25g\\b(?!/)"), "250mg")
                    .replace(Regex("\\b1000mg\\b(?!/)"), "1g")
                lowered = TRAILING_DECIMAL_ZERO_REGEX.replace(lowered) { match ->
                    match.groupValues[1].ifEmpty { match.groupValues[2] }
                }
                MULTI_SPACE_REGEX.replace(lowered, " ").trim()
            }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        return parts.joinToString("|")
    }

    fun parseCompositionParts(composition: String): List<CompositionIngredient> {
        if (composition.isBlank()) return emptyList()
        return composition
            .split('+')
            .map { cleanDisplayText(TRAILING_NA_PARENS_REGEX.replace(it, "")) }
            .filter { it.isNotEmpty() }
            .map { raw ->
                val parensMatch = STRENGTH_PARENS_REGEX.find(raw)
                if (parensMatch != null) {
                    val candidateStrength = parensMatch.groupValues[2].trim()
                    val hasDigitOrUnit = candidateStrength.any { it.isDigit() } || candidateStrength.contains("%")
                    if (hasDigitOrUnit) {
                        CompositionIngredient(
                            saltName = parensMatch.groupValues[1].trim(),
                            strength = candidateStrength,
                            raw = raw
                        )
                    } else {
                        CompositionIngredient(
                            saltName = raw,
                            strength = null,
                            raw = raw
                        )
                    }
                } else {
                    val trailingMatch = TRAILING_STRENGTH_REGEX.find(raw)
                    if (trailingMatch != null) {
                        CompositionIngredient(
                            saltName = trailingMatch.groupValues[1].trim(),
                            strength = trailingMatch.groupValues[2].trim(),
                            raw = raw
                        )
                    } else {
                        CompositionIngredient(
                            saltName = raw,
                            strength = null,
                            raw = raw
                        )
                    }
                }
            }
    }

    fun tokenizeQuery(query: String): List<String> {
        val normalized = normalizeSearchText(query)
        if (normalized.isEmpty()) return emptyList()
        return normalized.split(' ').filter { it.isNotEmpty() }.take(8)
    }

    fun buildFtsPrefixQuery(tokens: List<String>): String {
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { token -> "${token}*" }
    }

    fun parsePrice(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = PRICE_CLEAN_REGEX.replace(raw.trim(), "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        return if (parsed.isFinite() && parsed >= 0.0) parsed else null
    }

    fun parseDiscontinued(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return when (raw.trim().lowercase(Locale.ROOT)) {
            "true", "1", "yes", "y", "discontinued", "disc" -> true
            else -> false
        }
    }

    fun cleanDisplayText(raw: String): String {
        return MULTI_SPACE_REGEX.replace(raw.trim(), " ")
    }
}
