package com.example.ui.components

import androidx.compose.runtime.Immutable
import com.example.domain.clinical.OpdTemplate

/**
 * Clean clinical chapter definition ordered by real-world Indian adult OPD prevalence
 * rather than alphabetical specialty order.
 */
@Immutable
data class OpdChapterOption(
    val key: String,
    val title: String,
    val shortLabel: String,
    val count: Int
)

/**
 * Precomputed, immutable row model for [QuickRxProtocolList] so scrolling performs zero
 * regex work, string splitting, or chapter classification during recomposition.
 */
@Immutable
data class OpdProtocolRowModel(
    val template: OpdTemplate,
    val cleanTitle: String,
    val chiefComplaintsList: List<String>,
    val subtitlePreview: String,
    val chapterKey: String,
    val chapterTitle: String,
    val chapterOrder: Int,
    val footfallRank: Int,
    val acuityCue: OpdAcuityCue?,
    val isCustom: Boolean,
    val normalizedTitle: String,
    val normalizedAliases: List<String>,
    val searchCorpus: String
)

@Immutable
data class OpdAcuityCue(
    val label: String,
    val isCritical: Boolean,
    val isWarning: Boolean
)

@Immutable
data class OpdChapterSection(
    val key: String,
    val title: String,
    val items: List<OpdProtocolRowModel>
)

@Immutable
data class OpdProtocolCatalogIndex(
    val allItems: List<OpdProtocolRowModel>,
    val chapters: List<OpdChapterOption>
)

/**
 * Deterministic clinical chapter mapping, OPD footfall ranking, clean presentation formatting,
 * and ranked reference search for the Adult OPD Protocols workspace.
 */
object OpdProtocolChapters {
    const val ALL_KEY = "all"
    const val CUSTOM_KEY = "custom_kits"

    private data class ChapterSpec(
        val key: String,
        val title: String,
        val shortLabel: String,
        val order: Int
    )

    private val CUSTOM_SPEC = ChapterSpec(CUSTOM_KEY, "My Saved Kits", "Saved Kits", 0)
    private val FEVER_INFECTIONS = ChapterSpec("fever_infections", "Fever & Infections", "Fever & Infections", 1)
    private val RESPIRATORY = ChapterSpec("respiratory", "Respiratory", "Respiratory", 2)
    private val GASTRO = ChapterSpec("gastroenterology", "Gastroenterology", "GI & Liver", 3)
    private val CARDIO_METABOLIC = ChapterSpec("cardio_metabolic", "Cardio-Metabolic", "Cardio-Metabolic", 4)
    private val DERMATOLOGY = ChapterSpec("dermatology", "Dermatology", "Dermatology", 5)
    private val MSK_PAIN = ChapterSpec("msk_pain", "MSK & Pain", "MSK & Pain", 6)
    private val UROLOGY_RENAL = ChapterSpec("urology_renal", "Urology & Renal", "Urology & Renal", 7)
    private val NEUROLOGY = ChapterSpec("neurology", "Neurology & Headache", "Neurology", 8)
    private val ENT_EYE_DENTAL = ChapterSpec("ent_eye_dental", "ENT, Eye & Dental", "ENT, Eye & Dental", 9)
    private val HEMATOLOGY = ChapterSpec("hematology", "Hematology & Nutrition", "Hematology", 10)
    private val GYNECOLOGY = ChapterSpec("gynecology", "Gynecology", "Gynecology", 11)
    private val PSYCHIATRY = ChapterSpec("psychiatry", "Psychiatry & Sleep", "Psychiatry", 12)
    private val EMERGENCY = ChapterSpec("emergency", "Emergency & Allergy", "Emergency", 13)
    private val GENERAL = ChapterSpec("general_opd", "General OPD", "General OPD", 14)

    private val CLEAN_TITLE_REGEX = Regex(
        pattern = "\\s*(?:\\(Adult\\)|,\\s*OPD criteria|\\(OPD-manageable\\))",
        option = RegexOption.IGNORE_CASE
    )
    private val PARENTHETICAL_REGEX = Regex("\\s*\\([^)]{18,}\\)")

    fun buildIndex(templates: List<OpdTemplate>): OpdProtocolCatalogIndex {
        if (templates.isEmpty()) {
            return OpdProtocolCatalogIndex(
                allItems = emptyList(),
                chapters = listOf(OpdChapterOption(ALL_KEY, "All Chapters", "All", 0))
            )
        }

        val rows = templates.map { template ->
            val isCustom = !template.isBuiltIn && template.isMine
            val chapter = resolveChapter(template, isCustom)
            val cleanTitle = formatCleanTitle(template.diagnosisName)
            val chiefList = resolveChiefComplaints(template)
            val subtitlePreview = buildCleanSubtitle(chiefList, template.presentingSymptomsSummary)
            val acuityCue = resolveAcuityCue(template.acuity)

            val drugNames = template.items.joinToString(" ") { it.genericName }
            val corpus = buildString(256) {
                append(cleanTitle.lowercase())
                append(' ')
                append(template.diagnosisName.lowercase())
                append(' ')
                append(template.icd10Code.lowercase())
                append(' ')
                append(chapter.title.lowercase())
                append(' ')
                append(template.specialty.lowercase())
                append(' ')
                append(template.subCategory.lowercase())
                if (template.aliases.isNotEmpty()) {
                    append(' ')
                    append(template.aliases.joinToString(" ").lowercase())
                }
                if (template.presentingSymptomsSummary.isNotBlank()) {
                    append(' ')
                    append(template.presentingSymptomsSummary.lowercase())
                }
                if (drugNames.isNotBlank()) {
                    append(' ')
                    append(drugNames.lowercase())
                }
            }

            OpdProtocolRowModel(
                template = template,
                cleanTitle = cleanTitle,
                chiefComplaintsList = chiefList,
                subtitlePreview = subtitlePreview,
                chapterKey = chapter.key,
                chapterTitle = chapter.title,
                chapterOrder = chapter.order,
                footfallRank = footfallTierRank(template.opdFootfallTier),
                acuityCue = acuityCue,
                isCustom = isCustom,
                normalizedTitle = cleanTitle.lowercase(),
                normalizedAliases = template.aliases.map { it.lowercase() },
                searchCorpus = corpus
            )
        }.sortedWith(
            compareBy<OpdProtocolRowModel> { it.chapterOrder }
                .thenBy { it.footfallRank }
                .thenByDescending { it.template.useCount }
                .thenBy { it.normalizedTitle }
        )

        val groupedCounts = rows.groupingBy { it.chapterKey }.eachCount()
        val chapterSpecsByKey = rows
            .distinctBy { it.chapterKey }
            .sortedBy { it.chapterOrder }

        val options = buildList(chapterSpecsByKey.size + 1) {
            add(
                OpdChapterOption(
                    key = ALL_KEY,
                    title = "All Chapters",
                    shortLabel = "All",
                    count = rows.size
                )
            )
            chapterSpecsByKey.forEach { sample ->
                val spec = specByKey(sample.chapterKey)
                add(
                    OpdChapterOption(
                        key = sample.chapterKey,
                        title = spec.title,
                        shortLabel = spec.shortLabel,
                        count = groupedCounts[sample.chapterKey] ?: 0
                    )
                )
            }
        }

        return OpdProtocolCatalogIndex(
            allItems = rows,
            chapters = options
        )
    }

    fun filterItems(
        index: OpdProtocolCatalogIndex,
        selectedChapterKey: String,
        query: String
    ): List<OpdProtocolRowModel> {
        val chapterScoped = if (selectedChapterKey == ALL_KEY) {
            index.allItems
        } else {
            index.allItems.filter { it.chapterKey == selectedChapterKey }
        }

        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isEmpty()) return chapterScoped

        val tokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val scored = chapterScoped.mapNotNull { row ->
            if (!tokens.all { token -> row.searchCorpus.contains(token) }) {
                return@mapNotNull null
            }
            val score = when {
                row.normalizedTitle == cleanQuery -> 0
                row.normalizedTitle.startsWith(cleanQuery) -> 1
                row.normalizedAliases.any { it == cleanQuery || it.startsWith(cleanQuery) } -> 2
                row.normalizedTitle.contains(cleanQuery) -> 3
                row.normalizedAliases.any { it.contains(cleanQuery) } -> 4
                else -> 5
            }
            score to row
        }

        return scored
            .sortedWith(
                compareBy<Pair<Int, OpdProtocolRowModel>> { it.first }
                    .thenBy { it.second.footfallRank }
                    .thenBy { it.second.chapterOrder }
                    .thenBy { it.second.normalizedTitle }
            )
            .map { it.second }
    }

    fun groupByChapter(items: List<OpdProtocolRowModel>): List<OpdChapterSection> {
        if (items.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<OpdProtocolRowModel>>()
        items.forEach { item ->
            grouped.getOrPut(item.chapterKey) { mutableListOf() }.add(item)
        }
        return grouped.entries.map { (key, groupItems) ->
            OpdChapterSection(
                key = key,
                title = groupItems.first().chapterTitle,
                items = groupItems
            )
        }
    }

    fun formatCleanTitle(rawName: String): String {
        return rawName
            .replace(CLEAN_TITLE_REGEX, "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .trimEnd(',', '-')
            .trim()
    }

    fun resolveChiefComplaints(template: OpdTemplate): List<String> {
        if (template.chiefComplaints.isNotEmpty()) {
            return template.chiefComplaints.map { it.trim() }.filter { it.isNotEmpty() }
        }
        return splitTopLevelCommaList(template.presentingSymptomsSummary)
    }

    private fun buildCleanSubtitle(
        chiefComplaints: List<String>,
        fallbackSummary: String
    ): String {
        val source = if (chiefComplaints.isNotEmpty()) {
            chiefComplaints
        } else {
            splitTopLevelCommaList(fallbackSummary)
        }
        if (source.isEmpty()) return ""
        return source
            .take(3)
            .map { compactComplaintClause(it) }
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
    }

    private fun compactComplaintClause(raw: String): String {
        val cleaned = raw
            .replace(PARENTHETICAL_REGEX, "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        return cleaned.ifEmpty { raw.trim() }
    }

    private fun splitTopLevelCommaList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        for (ch in raw) {
            when (ch) {
                '(' -> {
                    depth++
                    current.append(ch)
                }
                ')' -> {
                    depth = maxOf(0, depth - 1)
                    current.append(ch)
                }
                ',' -> {
                    if (depth == 0) {
                        val trimmed = current.toString().trim()
                        if (trimmed.isNotEmpty()) parts.add(trimmed)
                        current.clear()
                    } else {
                        current.append(ch)
                    }
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) parts.add(tail)
        return parts
    }

    private fun resolveChapter(template: OpdTemplate, isCustom: Boolean): ChapterSpec {
        if (isCustom) return CUSTOM_SPEC

        val lowerName = template.diagnosisName.lowercase()
        val lowerCat = template.caseCategory.trim().lowercase()

        // Group febrile viral syndrome (ILI) with Fever & Infections for intuitive clinical browsing
        if (lowerName.contains("influenza-like") || lowerName.contains("ili)")) {
            return FEVER_INFECTIONS
        }

        return when {
            lowerCat.contains("infectious") || lowerCat.contains("fever") -> FEVER_INFECTIONS
            lowerCat.contains("respiratory") -> RESPIRATORY
            lowerCat.contains("gastro") -> GASTRO
            lowerCat.contains("cardio") || lowerCat.contains("endocrine") || lowerCat.contains("metabolic") -> CARDIO_METABOLIC
            lowerCat.contains("dermat") -> DERMATOLOGY
            lowerCat.contains("musculo") || lowerCat.contains("rheumat") || lowerCat.contains("ortho") -> MSK_PAIN
            lowerCat.contains("urology") || lowerCat.contains("renal") -> UROLOGY_RENAL
            lowerCat.contains("neuro") || lowerCat.contains("headache") -> NEUROLOGY
            lowerCat.contains("ent") || lowerCat.contains("eye") || lowerCat.contains("dental") -> ENT_EYE_DENTAL
            lowerCat.contains("hemat") || lowerCat.contains("deficien") -> HEMATOLOGY
            lowerCat.contains("gynec") -> GYNECOLOGY
            lowerCat.contains("psych") || lowerCat.contains("sleep") -> PSYCHIATRY
            lowerCat.contains("emergen") || lowerCat.contains("allergy") -> EMERGENCY
            else -> GENERAL
        }
    }

    private fun specByKey(key: String): ChapterSpec = when (key) {
        CUSTOM_SPEC.key -> CUSTOM_SPEC
        FEVER_INFECTIONS.key -> FEVER_INFECTIONS
        RESPIRATORY.key -> RESPIRATORY
        GASTRO.key -> GASTRO
        CARDIO_METABOLIC.key -> CARDIO_METABOLIC
        DERMATOLOGY.key -> DERMATOLOGY
        MSK_PAIN.key -> MSK_PAIN
        UROLOGY_RENAL.key -> UROLOGY_RENAL
        NEUROLOGY.key -> NEUROLOGY
        ENT_EYE_DENTAL.key -> ENT_EYE_DENTAL
        HEMATOLOGY.key -> HEMATOLOGY
        GYNECOLOGY.key -> GYNECOLOGY
        PSYCHIATRY.key -> PSYCHIATRY
        EMERGENCY.key -> EMERGENCY
        else -> GENERAL
    }

    private fun footfallTierRank(tier: String): Int = when (tier.trim().lowercase()) {
        "very_high" -> 0
        "high" -> 1
        "moderate" -> 2
        else -> 3
    }

    private fun resolveAcuityCue(acuity: String): OpdAcuityCue? {
        val lower = acuity.trim().lowercase()
        return when {
            lower.contains("emergency") || lower.contains("stat") -> OpdAcuityCue(
                label = "STAT",
                isCritical = true,
                isWarning = false
            )
            lower.contains("daycare") -> OpdAcuityCue(
                label = "Daycare",
                isCritical = false,
                isWarning = true
            )
            lower.contains("urgent") -> OpdAcuityCue(
                label = "Urgent",
                isCritical = false,
                isWarning = true
            )
            else -> null
        }
    }
}
