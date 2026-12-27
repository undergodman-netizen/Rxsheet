package com.example.domain.search

import com.example.domain.model.Drug
import com.example.domain.text.DrugNormalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic clinical search ranking and bounded typo-recovery engine.
 */
object SearchRankingEngine {

    private const val ACTIVE_TIER_BONUS = 10_000.0
    private const val MIN_TYPO_SIMILARITY = 0.46

    fun rankFtsResults(
        candidates: List<Drug>,
        rawQuery: String,
        tokens: List<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Drug> {
        if (candidates.isEmpty()) return emptyList()
        val normalizedQuery = DrugNormalizer.normalizeSearchText(rawQuery)

        return candidates
            .map { drug ->
                drug to scoreFtsMatch(drug, normalizedQuery, tokens, nowMillis)
            }
            .sortedWith(
                compareByDescending<Pair<Drug, Double>> { it.second }
                    .thenBy { it.first.priceInr ?: Double.MAX_VALUE }
                    .thenBy { it.first.name.length }
            )
            .map { it.first }
    }

    private fun scoreFtsMatch(
        drug: Drug,
        normalizedQuery: String,
        tokens: List<String>,
        nowMillis: Long
    ): Double {
        var score = if (!drug.isDiscontinued) ACTIVE_TIER_BONUS else 0.0

        if (drug.drugType.equals("Surgical & Medical Consumables", ignoreCase = true)) {
            score -= 420.0
        }
        if (drug.isJanAushadhi) {
            score += 35.0
        }

        val nameNorm = DrugNormalizer.normalizeSearchText(drug.name)
        val compNorm = DrugNormalizer.normalizeSearchText(drug.composition)
        val mfgNorm = DrugNormalizer.normalizeSearchText(drug.manufacturerName)

        val nameWords = nameNorm.split(' ').filter { it.isNotEmpty() }
        val compWords = compNorm.split(' ').filter { it.isNotEmpty() }

        when {
            nameNorm == normalizedQuery -> score += 2_600.0
            nameNorm.startsWith(normalizedQuery) -> score += 1_900.0
            compNorm == normalizedQuery -> score += 1_750.0
            compNorm.startsWith(normalizedQuery) -> score += 1_450.0
        }

        var brandTokenHits = 0
        var compTokenHits = 0

        for (token in tokens) {
            val brandExact = nameWords.any { it == token }
            val brandPrefix = !brandExact && nameWords.any { it.startsWith(token) }
            val compExact = compWords.any { it == token }
            val compPrefix = !compExact && compWords.any { it.startsWith(token) }
            val mfgPrefix = mfgNorm.contains(token)

            when {
                brandExact -> {
                    score += 650.0
                    brandTokenHits++
                }
                brandPrefix -> {
                    score += 480.0
                    brandTokenHits++
                }
                compExact -> {
                    score += 560.0
                    compTokenHits++
                }
                compPrefix -> {
                    score += 420.0
                    compTokenHits++
                }
                mfgPrefix -> score += 140.0
            }
        }

        if (tokens.size > 1) {
            if (brandTokenHits == tokens.size) score += 520.0
            if (compTokenHits == tokens.size) score += 480.0
            if (brandTokenHits + compTokenHits >= tokens.size) score += 240.0
        }

        score -= min(nameNorm.length, 60) * 0.6
        score += recencyBoost(drug, nowMillis)

        return score
    }

    fun rankTypoCandidates(
        candidates: List<Drug>,
        rawQuery: String,
        tokens: List<String>,
        limit: Int = 30,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Drug> {
        if (candidates.isEmpty() || tokens.isEmpty()) return emptyList()
        val normalizedQuery = DrugNormalizer.normalizeSearchText(rawQuery)
        if (normalizedQuery.length < 3) return emptyList()

        val scored = ArrayList<Pair<Drug, Double>>(min(candidates.size, 64))

        for (drug in candidates) {
            val similarity = computeBestTypoSimilarity(drug, normalizedQuery, tokens)
            if (similarity >= MIN_TYPO_SIMILARITY) {
                val activeTier = if (!drug.isDiscontinued) ACTIVE_TIER_BONUS else 0.0
                val totalScore = activeTier + (similarity * 2_000.0) + recencyBoost(drug, nowMillis)
                scored.add(drug to totalScore)
            }
        }

        return scored
            .sortedWith(
                compareByDescending<Pair<Drug, Double>> { it.second }
                    .thenBy { it.first.priceInr ?: Double.MAX_VALUE }
            )
            .take(limit)
            .map { it.first }
    }

    private fun computeBestTypoSimilarity(
        drug: Drug,
        normalizedQuery: String,
        tokens: List<String>
    ): Double {
        val nameNorm = DrugNormalizer.normalizeSearchText(drug.name)
        val compNorm = DrugNormalizer.normalizeSearchText(drug.composition)
        val nameWords = nameNorm.split(' ').filter { it.length >= 3 }
        val compWords = compNorm.split(' ').filter { it.length >= 3 }

        if (tokens.size == 1) {
            val q = tokens[0]
            var best = tokenSimilarity(q, nameNorm)
            for (word in nameWords) {
                val s = tokenSimilarity(q, word)
                if (s > best) best = s
            }
            for (word in compWords) {
                val s = tokenSimilarity(q, word) * 0.96
                if (s > best) best = s
            }
            return best
        }

        val allWords = nameWords + compWords
        if (allWords.isEmpty()) return tokenSimilarity(normalizedQuery, nameNorm)

        var sum = 0.0
        for (token in tokens) {
            var bestForToken = 0.0
            for (word in allWords) {
                val s = tokenSimilarity(token, word)
                if (s > bestForToken) bestForToken = s
            }
            sum += bestForToken
        }
        return sum / tokens.size
    }

    fun tokenSimilarity(query: String, target: String): Double {
        if (query.isEmpty() || target.isEmpty()) return 0.0
        if (query == target) return 1.0
        if (target.startsWith(query)) return 0.94

        val windowTarget = if (target.length > query.length + 2) {
            target.substring(0, min(target.length, query.length + 2))
        } else {
            target
        }

        val editSimFull = normalizedDamerauSimilarity(query, target)
        val editSimPrefix = normalizedDamerauSimilarity(query, windowTarget) * 0.95
        val trigramSim = trigramDiceSimilarity(query, target)

        val bestEdit = max(editSimFull, editSimPrefix)
        return (bestEdit * 0.65) + (trigramSim * 0.35)
    }

    internal fun trigramDiceSimilarity(a: String, b: String): Double {
        if (a.length < 2 || b.length < 2) return 0.0
        val paddedA = " $a "
        val paddedB = " $b "
        val trigramsA = HashSet<String>(paddedA.length)
        for (i in 0..paddedA.length - 3) {
            trigramsA.add(paddedA.substring(i, i + 3))
        }
        val trigramsB = HashSet<String>(paddedB.length)
        for (i in 0..paddedB.length - 3) {
            trigramsB.add(paddedB.substring(i, i + 3))
        }
        if (trigramsA.isEmpty() || trigramsB.isEmpty()) return 0.0

        var intersection = 0
        for (gram in trigramsA) {
            if (gram in trigramsB) intersection++
        }
        return (2.0 * intersection) / (trigramsA.size + trigramsB.size)
    }

    internal fun normalizedDamerauSimilarity(a: String, b: String): Double {
        val lenA = a.length
        val lenB = b.length
        val maxLen = max(lenA, lenB)
        if (maxLen == 0) return 1.0
        if (abs(lenA - lenB) > max(3, maxLen / 2)) return 0.0

        val prev2 = IntArray(lenB + 1)
        var prev1 = IntArray(lenB + 1) { it }
        var curr = IntArray(lenB + 1)

        for (i in 1..lenA) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..lenB) {
                val cb = b[j - 1]
                val cost = if (ca == cb) 0 else 1
                var best = min(
                    min(prev1[j] + 1, curr[j - 1] + 1),
                    prev1[j - 1] + cost
                )
                if (i > 1 && j > 1 && ca == b[j - 2] && a[i - 2] == cb) {
                    best = min(best, prev2[j - 2] + 1)
                }
                curr[j] = best
            }
            System.arraycopy(prev1, 0, prev2, 0, lenB + 1)
            val tmp = prev1
            prev1 = curr
            curr = tmp
        }

        val distance = prev1[lenB]
        return (1.0 - (distance.toDouble() / maxLen.toDouble())).coerceAtLeast(0.0)
    }

    private fun recencyBoost(drug: Drug, nowMillis: Long): Double {
        val viewedAt = drug.lastViewedAt ?: return 0.0
        if (drug.viewCount <= 0) return 0.0
        val ageHours = ((nowMillis - viewedAt).coerceAtLeast(0L)) / 3_600_000.0
        val decay = 1.0 / (1.0 + (ageHours / 48.0))
        val frequencyBonus = min(drug.viewCount, 20) * 18.0
        return (320.0 * decay) + frequencyBonus
    }

    fun resolveSearchMatchLabel(drug: Drug, tokens: List<String>): String? {
        val meaningful = tokens.filter { it.length >= 2 }
        if (meaningful.isEmpty()) return null
        val nameLower = drug.name.lowercase(java.util.Locale.ROOT)
        val compLower = drug.composition.lowercase(java.util.Locale.ROOT)
        val mfgLower = drug.manufacturerName.lowercase(java.util.Locale.ROOT)

        val matchesName = meaningful.any { nameLower.contains(it) }
        val matchesComp = meaningful.any { compLower.contains(it) }
        val matchesMfg = meaningful.any { mfgLower.contains(it) }

        return when {
            matchesComp && !matchesName -> "Salt match"
            matchesMfg && !matchesName && !matchesComp -> "Maker match"
            matchesName && matchesComp -> "Brand & Salt"
            matchesName -> "Brand match"
            else -> null
        }
    }
}
