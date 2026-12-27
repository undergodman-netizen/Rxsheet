package com.example.domain.clinical.engine

import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.TemplateDrug
import com.example.domain.model.Drug
import com.example.domain.text.DrugNormalizer

/**
 * Pure domain matcher bridging diagnosis labels, differentials, and drug salt compositions
 * with curated [OpdTemplate] clinical protocols.
 */
object ClinicalCrossLinkMatcher {

    private val STOP_TOKENS = setOf(
        "acute", "chronic", "mild", "moderate", "severe", "adult", "pediatric",
        "opd", "disease", "disorder", "syndrome", "infection", "unspecified",
        "viral", "bacterial", "with", "without", "type", "primary", "secondary"
    )

    private val ADULT_SUFFIX_REGEX = Regex("\\s*\\([^)]*\\)")

    fun findMatchingOpdTemplate(
        label: String,
        templates: List<OpdTemplate>,
        conditionId: Long? = null,
        aliases: List<String> = emptyList()
    ): OpdTemplate? {
        if (templates.isEmpty()) return null
        if (conditionId != null && conditionId > 0L) {
            templates.firstOrNull { it.conditionId == conditionId }?.let { return it }
        }

        val candidates = (listOf(label) + aliases)
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()

        if (candidates.isEmpty()) return null

        val normCandidates = candidates.flatMap { raw ->
            val clean = ADULT_SUFFIX_REGEX.replace(raw, "").trim()
            listOf(DrugNormalizer.normalize(raw), DrugNormalizer.normalize(clean))
        }.filter { it.length >= 3 }.distinct()

        // 1. Exact diagnosis name or alias normalized match
        for (tmpl in templates) {
            val tmplNorms = buildTemplateNormalizedNames(tmpl)
            if (normCandidates.any { cand -> tmplNorms.any { it == cand } }) {
                return tmpl
            }
        }

        // 2. Contained whole-phrase match for multi-word clinical labels
        for (cand in normCandidates) {
            if (cand.length < 5) continue
            for (tmpl in templates) {
                val tmplNorms = buildTemplateNormalizedNames(tmpl)
                if (tmplNorms.any { t ->
                        t.length >= 5 && (t.contains(cand) || cand.contains(t))
                    }
                ) {
                    return tmpl
                }
            }
        }

        // 3. Specific medical token overlap fallback
        val candTokens = normCandidates
            .flatMap { it.split(' ') }
            .filter { it.length >= 4 && it !in STOP_TOKENS }
            .toSet()

        if (candTokens.isEmpty()) return null

        var bestTemplate: OpdTemplate? = null
        var bestScore = 0.0
        for (tmpl in templates) {
            val tmplTokens = buildTemplateNormalizedNames(tmpl)
                .flatMap { it.split(' ') }
                .filter { it.length >= 4 && it !in STOP_TOKENS }
                .toSet()
            if (tmplTokens.isEmpty()) continue
            val overlap = candTokens.count { it in tmplTokens }
            if (overlap == 0) continue
            val union = (candTokens + tmplTokens).size.coerceAtLeast(1)
            val jaccard = overlap.toDouble() / union.toDouble()
            val coverage = overlap.toDouble() / minOf(candTokens.size, tmplTokens.size).toDouble()
            if ((overlap >= 2 && jaccard >= 0.45) || (overlap >= 1 && coverage >= 0.8 && candTokens.size <= 2)) {
                val score = jaccard + coverage
                if (score > bestScore) {
                    bestScore = score
                    bestTemplate = tmpl
                }
            }
        }
        return bestTemplate
    }

    fun findMatchingTemplatesForDrug(
        drug: Drug,
        templates: List<OpdTemplate>
    ): List<Pair<OpdTemplate, TemplateDrug>> {
        if (templates.isEmpty()) return emptyList()
        val drugSaltTokens = buildSet {
            drug.compositionParts.forEach { part ->
                val normSalt = DrugNormalizer.normalize(part.saltName)
                if (normSalt.length >= 4) add(normSalt)
                normSalt.split(' ').filter { it.length >= 4 }.forEach { add(it) }
            }
            val fullComp = DrugNormalizer.normalize(drug.composition)
            fullComp.split(' ').filter { it.length >= 4 && !it.all(Char::isDigit) }.forEach { add(it) }
        }
        if (drugSaltTokens.isEmpty()) return emptyList()

        val matches = mutableListOf<Pair<OpdTemplate, TemplateDrug>>()
        for (tmpl in templates) {
            val matchedDrug = tmpl.items.firstOrNull { td ->
                val tdKeys = buildSet {
                    add(DrugNormalizer.normalize(td.genericName))
                    td.saltSearchKeys.forEach { add(DrugNormalizer.normalize(it)) }
                }
                tdKeys.any { key ->
                    key.length >= 4 && drugSaltTokens.any { token ->
                        key == token || key.contains(token) || token.contains(key)
                    }
                }
            }
            if (matchedDrug != null) {
                matches.add(tmpl to matchedDrug)
            }
        }
        return matches.distinctBy { it.first.id }
    }

    private fun buildTemplateNormalizedNames(tmpl: OpdTemplate): List<String> =
        buildList {
            add(DrugNormalizer.normalize(tmpl.diagnosisName))
            add(DrugNormalizer.normalize(ADULT_SUFFIX_REGEX.replace(tmpl.diagnosisName, "")))
            tmpl.aliases.forEach { add(DrugNormalizer.normalize(it)) }
            tmpl.bodhiMappingTags.forEach { add(DrugNormalizer.normalize(it)) }
        }.filter { it.isNotEmpty() }.distinct()
}
