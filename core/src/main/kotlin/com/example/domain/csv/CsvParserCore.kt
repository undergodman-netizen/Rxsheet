package com.example.domain.csv

import com.example.domain.model.Drug
import com.example.domain.text.DrugNormalizer
import java.io.BufferedReader
import java.util.Locale

data class CsvColumnMapping(
    val idIndex: Int,
    val nameIndex: Int,
    val priceIndex: Int,
    val discontinuedIndex: Int,
    val manufacturerIndex: Int,
    val typeIndex: Int,
    val packSizeIndex: Int,
    val composition1Index: Int,
    val composition2Index: Int,
    val singleCompositionIndex: Int
) {
    val isValid: Boolean
        get() = nameIndex >= 0
}

/**
 * Persistence-agnostic normalized row emitted by [StreamingCsvParserCore].
 */
data class CsvRowDraft(
    val externalId: String?,
    val name: String,
    val nameNorm: String,
    val priceInr: Double?,
    val isDiscontinued: Boolean,
    val manufacturerName: String,
    val drugType: String,
    val packSizeLabel: String,
    val composition: String,
    val compositionNorm: String,
    val compositionKey: String,
    val sourceTag: String
)

/**
 * Pure-JVM RFC-4180 streaming CSV parser & GitHub URL normalizer.
 * Tested directly in `:core:test` in ~1 second without Android runtime.
 */
object StreamingCsvParserCore {

    const val INDIAN_MEDICINE_GITHUB_URL =
        "https://github.com/junioralive/Indian-Medicine-Dataset/blob/main/DATA/updated_indian_medicine_data.csv"
    const val INDIAN_MEDICINE_FILE_NAME = "updated_indian_medicine_data.csv"
    const val BUNDLED_ASSET_FILE_NAME = "indian_medicine_data.csvgz"
    const val BUNDLED_CATALOG_VERSION = 1
    const val BUNDLED_EXPECTED_ROWS = 246_040

    fun normalizeGitHubRawUrl(url: String): String {
        val trimmed = url.trim()
        val match = Regex("^https?://github\\.com/([^/]+)/([^/]+)/blob/(.+)$")
            .matchEntire(trimmed)
        return if (match != null) {
            val (owner, repo, branchAndPath) = match.destructured
            "https://raw.githubusercontent.com/$owner/$repo/$branchAndPath"
        } else {
            trimmed
        }
    }

    fun readNextRecord(reader: BufferedReader): List<String>? {
        val firstLine = reader.readLine() ?: return null
        val builder = StringBuilder(firstLine)

        var continuations = 0
        while (hasUnclosedQuote(builder) && continuations < 6) {
            val nextLine = reader.readLine() ?: break
            builder.append('\n').append(nextLine)
            continuations++
        }

        return parseRecordLine(builder.toString())
    }

    fun parseRecordLine(line: String): List<String> {
        val fields = ArrayList<String>(10)
        val current = StringBuilder(64)
        var inQuotes = false
        var i = 0
        val len = line.length

        while (i < len) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    current.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        fields.add(current.toString())
                        current.setLength(0)
                    }
                    '\r' -> Unit
                    else -> current.append(ch)
                }
            }
            i++
        }
        fields.add(current.toString())
        return fields
    }

    fun detectHeaderMapping(rawHeaders: List<String>): CsvColumnMapping {
        val normalized = rawHeaders.mapIndexed { idx, raw ->
            val cleaned = raw
                .removePrefix("\uFEFF")
                .trim()
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
            cleaned to idx
        }.toMap()

        fun findAny(vararg aliases: String): Int {
            for (alias in aliases) {
                normalized[alias]?.let { return it }
            }
            for (alias in aliases) {
                val entry = normalized.entries.firstOrNull { it.key.contains(alias) }
                if (entry != null) return entry.value
            }
            return -1
        }

        return CsvColumnMapping(
            idIndex = findAny("id", "drug_id", "sku", "code"),
            nameIndex = findAny("name", "brand_name", "medicine_name", "drug_name", "product_name", "brand"),
            priceIndex = findAny("price", "mrp", "price_inr", "price_rs", "cost", "rate"),
            discontinuedIndex = findAny("is_discontinued", "discontinued", "status"),
            manufacturerIndex = findAny("manufacturer_name", "manufacturer", "marketer", "company", "maker"),
            typeIndex = findAny("type", "drug_type", "category", "system"),
            packSizeIndex = findAny("pack_size_label", "pack_size", "packaging", "pack", "form"),
            composition1Index = findAny("short_composition1", "composition1", "salt1", "salt_1"),
            composition2Index = findAny("short_composition2", "composition2", "salt2", "salt_2"),
            singleCompositionIndex = findAny("composition", "salt_composition", "salts", "generic_name", "active_ingredients", "salt")
        )
    }

    fun rowToDraft(
        fields: List<String>,
        mapping: CsvColumnMapping,
        sourceTag: String = Drug.SOURCE_CSV_IMPORT
    ): CsvRowDraft? {
        fun field(index: Int): String {
            return if (index in fields.indices) fields[index].trim() else ""
        }

        val name = DrugNormalizer.cleanDisplayText(field(mapping.nameIndex))
        if (name.isEmpty()) return null

        val composition = DrugNormalizer.combineCompositions(
            part1 = if (mapping.composition1Index >= 0) field(mapping.composition1Index) else null,
            part2 = if (mapping.composition2Index >= 0) field(mapping.composition2Index) else null,
            singleComposition = if (mapping.singleCompositionIndex >= 0) field(mapping.singleCompositionIndex) else null
        )

        val manufacturer = DrugNormalizer.cleanDisplayText(field(mapping.manufacturerIndex))
            .ifEmpty { "Unknown Manufacturer" }
        val packSize = DrugNormalizer.cleanDisplayText(field(mapping.packSizeIndex))
            .ifEmpty { "Standard pack" }
        val drugType = DrugNormalizer.cleanDisplayText(field(mapping.typeIndex))
            .ifEmpty { "allopathy" }
        val externalId = field(mapping.idIndex).takeIf { it.isNotEmpty() }

        return CsvRowDraft(
            externalId = externalId,
            name = name,
            nameNorm = DrugNormalizer.normalizeSearchText(name),
            priceInr = DrugNormalizer.parsePrice(field(mapping.priceIndex)),
            isDiscontinued = DrugNormalizer.parseDiscontinued(field(mapping.discontinuedIndex)),
            manufacturerName = manufacturer,
            drugType = drugType,
            packSizeLabel = packSize,
            composition = composition,
            compositionNorm = DrugNormalizer.normalizeSearchText(composition),
            compositionKey = DrugNormalizer.buildCompositionKey(composition),
            sourceTag = sourceTag
        )
    }

    private fun hasUnclosedQuote(text: CharSequence): Boolean {
        var inQuotes = false
        var i = 0
        val len = text.length
        while (i < len) {
            if (text[i] == '"') {
                if (inQuotes && i + 1 < len && text[i + 1] == '"') {
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            }
            i++
        }
        return inQuotes
    }
}
