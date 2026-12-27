package com.example.domain.text

import com.example.domain.search.SearchRankingEngine

/**
 * Normalizes international INN/USAN generic names and handles safe fallback
 * matching when a BODHI generic has no explicit row in `synonym_bridge`.
 */
object GenericSaltNormalizer {

    private val SALT_MODIFIERS = setOf(
        "hydrochloride", "hcl", "sodium", "potassium", "calcium", "magnesium",
        "maleate", "trihydrate", "dihydrate", "monohydrate", "besylate", "besilate",
        "fumarate", "tartrate", "phosphate", "sulfate", "sulphate", "succinate",
        "mesylate", "mesilate", "acetate", "citrate", "dipropionate", "furoate",
        "bromide", "chloride", "nitrate", "oxalate", "lactate", "gluconate",
        "clavulanate", "proxetil", "axetil", "estolate", "stearate", "hyclate",
        "oral", "tablet", "tablets", "capsule", "capsules", "syrup", "inhaler",
        "solution", "suspension", "injection", "cream", "ointment", "gel"
    )

    private val COMBO_SPLIT_REGEX = Regex("[+/&,;]+|\\bwith\\b|\\band\\b", RegexOption.IGNORE_CASE)

    /**
     * Canonical normalized key for table lookup (`synonym_bridge`, `bodhi_condition_generics`).
     */
    fun normalizeGenericKey(raw: String): String {
        val cleaned = DrugNormalizer.normalizeSearchText(raw)
        if (cleaned.isEmpty()) return ""
        return cleaned
    }

    /**
     * Strips pharmaceutical salt forms and dosage words so an unbridged generic like
     * "Cetirizine Hydrochloride" or "Amoxicillin Trihydrate" resolves cleanly against
     * Indian composition strings.
     */
    fun stripSaltModifiers(raw: String): String {
        val tokens = DrugNormalizer.tokenizeQuery(raw)
        if (tokens.isEmpty()) return ""
        val core = tokens.filterNot { it in SALT_MODIFIERS || it.all(Char::isDigit) }
        return if (core.isNotEmpty()) core.joinToString(" ") else tokens.joinToString(" ")
    }

    /**
     * Splits a multi-component generic (e.g., "Amoxicillin + Clavulanic Acid") into
     * normalized core molecule terms for FTS4 AND-matching.
     */
    fun extractCoreTokens(raw: String): List<String> {
        val parts = COMBO_SPLIT_REGEX.split(raw)
            .map { stripSaltModifiers(it) }
            .filter { it.isNotBlank() }

        val tokens = parts
            .flatMap { DrugNormalizer.tokenizeQuery(it) }
            .filter { it.length >= 2 }
            .distinct()

        return if (tokens.isNotEmpty()) tokens else DrugNormalizer.tokenizeQuery(raw)
    }

    fun extractNormalizedSalts(raw: String): List<String> = extractCoreTokens(raw)

    /**
     * Builds a safe FTS4 prefix query for a resolved composition term or generic name.
     */
    fun buildCompositionFtsQuery(term: String): String {
        val tokens = extractCoreTokens(term)
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { token -> "composition:${token}*" }
    }

    /**
     * Computes fuzzy similarity between a query string and a candidate symptom or salt label,
     * supporting prefix matches and typos via Damerau-Levenshtein + trigram Dice scoring.
     */
    fun fuzzyLabelSimilarity(query: String, candidate: String): Double {
        val qNorm = DrugNormalizer.normalizeSearchText(query)
        val cNorm = DrugNormalizer.normalizeSearchText(candidate)
        if (qNorm.isEmpty() || cNorm.isEmpty()) return 0.0
        if (cNorm == qNorm) return 1.0
        if (cNorm.startsWith(qNorm)) return 0.96
        if (cNorm.contains(qNorm)) return 0.90

        val qTokens = qNorm.split(' ').filter { it.isNotEmpty() }
        val cTokens = cNorm.split(' ').filter { it.isNotEmpty() }
        if (qTokens.isEmpty() || cTokens.isEmpty()) return 0.0

        var sum = 0.0
        for (qt in qTokens) {
            var bestToken = 0.0
            for (ct in cTokens) {
                val sim = SearchRankingEngine.tokenSimilarity(qt, ct)
                if (sim > bestToken) bestToken = sim
            }
            sum += bestToken
        }
        return sum / qTokens.size
    }
}
