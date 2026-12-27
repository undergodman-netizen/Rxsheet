package com.example.data.repository

import android.util.LruCache
import com.example.data.local.dao.ClinicalLookupDao
import com.example.data.local.entity.DrugEntity
import com.example.data.local.entity.toDomain
import com.example.domain.model.BrandResolutionStrategy
import com.example.domain.model.GenericBrandResolution
import com.example.domain.model.SuggestedGeneric
import com.example.domain.text.DrugNormalizer
import com.example.domain.text.GenericSaltNormalizer

/**
 * Resolves a BODHI-M [SuggestedGeneric] into matching Indian market medicine brands
 * via an FTS4-first 4-tier cascade (Dual-Salt Combo -> Synonym Bridge -> Direct Composition -> Fuzzy Token)
 * backed by a bounded [LruCache] to eliminate 246k-row full table scans.
 */
internal class BodhiBrandResolver(
    private val clinicalDao: ClinicalLookupDao
) {
    private val resolutionCache = LruCache<String, GenericBrandResolution>(256)

    fun clearCache() {
        resolutionCache.evictAll()
    }

    suspend fun resolve(
        generic: SuggestedGeneric,
        activeOnly: Boolean,
        limit: Int
    ): GenericBrandResolution {
        val cacheKey = buildString(96) {
            append(generic.normalizedGeneric)
            append('|')
            append(generic.synonymSearchTerms.joinToString(","))
            append('|')
            append(activeOnly)
            append('|')
            append(limit)
        }
        resolutionCache.get(cacheKey)?.let { cached ->
            return cached.copy(generic = generic)
        }

        val resolved = resolveUncached(generic, activeOnly, limit)
        resolutionCache.put(cacheKey, resolved)
        return resolved
    }

    private suspend fun resolveUncached(
        generic: SuggestedGeneric,
        activeOnly: Boolean,
        limit: Int
    ): GenericBrandResolution {
        val rawGeneric = generic.genericName
        if (rawGeneric.contains('+') || rawGeneric.contains('/')) {
            val parts = GenericSaltNormalizer.extractNormalizedSalts(rawGeneric)
                .map { expandFirstSynonym(it) }
                .filter { it.length >= 3 }
            if (parts.size >= 2) {
                val comboMatches = findDualSaltBrandsFast(
                    firstSalt = parts[0],
                    secondSalt = parts[1],
                    activeOnly = activeOnly,
                    limit = limit
                )
                if (comboMatches.isNotEmpty()) {
                    return GenericBrandResolution(
                        generic = generic,
                        matchedSearchTerm = "${parts[0]} + ${parts[1]}",
                        strategy = BrandResolutionStrategy.SYNONYM_BRIDGE,
                        brands = comboMatches.map { it.toDomain() }
                    )
                }
            }
        }

        val bridgedOnlyTerms = generic.synonymSearchTerms.filter { it != generic.normalizedGeneric }
        val expandedBridged = bridgedOnlyTerms.map { expandFirstSynonym(it) }.distinct()
        if (expandedBridged.size >= 2) {
            val comboMatches = findDualSaltBrandsFast(
                firstSalt = expandedBridged[0],
                secondSalt = expandedBridged[1],
                activeOnly = activeOnly,
                limit = limit
            )
            if (comboMatches.isNotEmpty()) {
                return GenericBrandResolution(
                    generic = generic,
                    matchedSearchTerm = "${expandedBridged[0]} + ${expandedBridged[1]}",
                    strategy = BrandResolutionStrategy.SYNONYM_BRIDGE,
                    brands = comboMatches.map { it.toDomain() }
                )
            }
        }

        for (term in expandedBridged) {
            if (term.length < 3) continue
            val hits = findSingleSaltBrandsFast(term, activeOnly, limit)
            if (hits.isNotEmpty()) {
                return GenericBrandResolution(
                    generic = generic,
                    matchedSearchTerm = term,
                    strategy = BrandResolutionStrategy.SYNONYM_BRIDGE,
                    brands = hits.map { it.toDomain() }
                )
            }
        }

        if (generic.normalizedGeneric.length >= 3) {
            val directHits = findSingleSaltBrandsFast(generic.normalizedGeneric, activeOnly, limit)
            if (directHits.isNotEmpty()) {
                return GenericBrandResolution(
                    generic = generic,
                    matchedSearchTerm = generic.normalizedGeneric,
                    strategy = BrandResolutionStrategy.DIRECT_COMPOSITION,
                    brands = directHits.map { it.toDomain() }
                )
            }
        }

        val tokenCandidates = GenericSaltNormalizer.extractNormalizedSalts(generic.genericName)
            .flatMap { it.split(' ') }
            .map { it.trim() }
            .filter { it.length >= 5 }
            .distinct()

        for (token in tokenCandidates) {
            val bridgedToken = expandFirstSynonym(token)
            val fuzzyHits = findSingleSaltBrandsFast(bridgedToken, activeOnly, limit)
            if (fuzzyHits.isNotEmpty()) {
                return GenericBrandResolution(
                    generic = generic,
                    matchedSearchTerm = bridgedToken,
                    strategy = BrandResolutionStrategy.FUZZY_TOKEN,
                    brands = fuzzyHits.map { it.toDomain() }
                )
            }
        }

        return GenericBrandResolution(
            generic = generic,
            matchedSearchTerm = generic.normalizedGeneric,
            strategy = BrandResolutionStrategy.NONE,
            brands = emptyList()
        )
    }

    private suspend fun findSingleSaltBrandsFast(
        normalizedSaltTerm: String,
        activeOnly: Boolean,
        limit: Int
    ): List<DrugEntity> {
        val tokens = DrugNormalizer.tokenizeQuery(normalizedSaltTerm)
        if (tokens.isNotEmpty()) {
            val ftsQuery = tokens.joinToString(" ") { "composition:${it}*" }
            val ftsHits = clinicalDao.findBrandsByFtsSalt(
                ftsQuery = ftsQuery,
                normalizedSaltTerm = normalizedSaltTerm,
                activeOnly = activeOnly,
                limit = limit
            )
            if (ftsHits.isNotEmpty()) return ftsHits
        }
        return clinicalDao.findBrandsBySaltSubstring(normalizedSaltTerm, activeOnly, limit)
    }

    private suspend fun findDualSaltBrandsFast(
        firstSalt: String,
        secondSalt: String,
        activeOnly: Boolean,
        limit: Int
    ): List<DrugEntity> {
        val combinedTokens = (DrugNormalizer.tokenizeQuery(firstSalt) + DrugNormalizer.tokenizeQuery(secondSalt))
            .distinct()
        if (combinedTokens.size >= 2) {
            val ftsQuery = combinedTokens.joinToString(" ") { "composition:${it}*" }
            val ftsHits = clinicalDao.findBrandsByFtsDualSalt(
                ftsQuery = ftsQuery,
                activeOnly = activeOnly,
                limit = limit
            )
            if (ftsHits.isNotEmpty()) return ftsHits
        }
        return clinicalDao.findBrandsByDualSaltSubstring(firstSalt, secondSalt, activeOnly, limit)
    }

    private fun expandFirstSynonym(normalizedSalt: String): String = when (normalizedSalt) {
        "amoxicillin" -> "amoxycillin"
        "acetaminophen", "pcm" -> "paracetamol"
        "clavulanate", "potassium clavulanate" -> "clavulanic acid"
        "albuterol" -> "salbutamol"
        "cholecalciferol" -> "vitamin d3"
        "cyanocobalamin", "mecobalamin" -> "methylcobalamin"
        "ors" -> "oral rehydration salts"
        else -> normalizedSalt
    }
}
