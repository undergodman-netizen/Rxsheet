package com.example.data.seed

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import com.example.domain.model.JanAushadhiGroupSummary
import com.example.domain.model.JanAushadhiItem
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Zero-reflection, zero-dependency streaming JSON parser for `jan_aushadhi_formulary.json`
 * backed by Android's built-in [JsonReader]. Used as a fallback hydrator when populating
 * Room tables from bundled assets.
 */
object JanAushadhiJsonParser {

    private const val TAG = "JanAushadhiJsonParser"
    const val ASSET_FILE_NAME = "jan_aushadhi_formulary.json"

    fun parseAsset(context: Context): List<JanAushadhiItem> {
        return runCatching {
            context.assets.open(ASSET_FILE_NAME).use { stream ->
                JsonReader(BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 16 * 1024)).use { reader ->
                    parseDatabase(reader).items
                }
            }
        }.onFailure { error ->
            Log.e(TAG, "Failed to parse $ASSET_FILE_NAME", error)
        }.getOrElse { emptyList() }
    }

    private data class ParsedDb(
        val items: List<JanAushadhiItem>,
        val groups: List<JanAushadhiGroupSummary>
    )

    private fun parseDatabase(reader: JsonReader): ParsedDb {
        var items = emptyList<JanAushadhiItem>()
        var groups = emptyList<JanAushadhiGroupSummary>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "groups" -> groups = parseGroupList(reader)
                "items" -> items = parseItemList(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return ParsedDb(items = items, groups = groups)
    }

    private fun parseGroupList(reader: JsonReader): List<JanAushadhiGroupSummary> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<JanAushadhiGroupSummary>()
        reader.beginArray()
        while (reader.hasNext()) {
            var name = ""
            var priority = 20
            var isConsumable = false
            var count = 0

            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "name" -> name = reader.nextStringOrEmpty()
                    "priority" -> priority = reader.nextIntOrDefault(20)
                    "is_consumable" -> isConsumable = reader.nextBooleanOrDefault(false)
                    "count" -> count = reader.nextIntOrDefault(0)
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            list.add(JanAushadhiGroupSummary(name, priority, isConsumable, count))
        }
        reader.endArray()
        return list
    }

    private fun parseItemList(reader: JsonReader): List<JanAushadhiItem> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<JanAushadhiItem>()
        reader.beginArray()
        while (reader.hasNext()) {
            var srNo = 0
            var drugCode = ""
            var genericName = ""
            var unitSize = ""
            var mrp = 0.0
            var therapeuticGroup = ""
            var groupPriority = 20
            var isConsumable = false
            var composition = ""
            var canonicalSaltKey = ""
            var opdDiseases = emptyList<String>()
            var clinicalRole = "Symptomatic"
            var defaultSig = "1-0-1 AF · 5d"

            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "sr_no" -> srNo = reader.nextIntOrDefault(0)
                    "drug_code" -> drugCode = reader.nextStringOrEmpty()
                    "generic_name" -> genericName = reader.nextStringOrEmpty()
                    "unit_size" -> unitSize = reader.nextStringOrEmpty()
                    "mrp" -> mrp = reader.nextDoubleOrDefault(0.0)
                    "therapeutic_group" -> therapeuticGroup = reader.nextStringOrEmpty()
                    "group_priority" -> groupPriority = reader.nextIntOrDefault(20)
                    "is_consumable" -> isConsumable = reader.nextBooleanOrDefault(false)
                    "composition" -> composition = reader.nextStringOrEmpty()
                    "canonical_salt_key" -> canonicalSaltKey = reader.nextStringOrEmpty()
                    "opd_diseases" -> opdDiseases = reader.nextStringList()
                    "clinical_role" -> clinicalRole = reader.nextStringOrEmpty()
                    "default_sig" -> defaultSig = reader.nextStringOrEmpty()
                    else -> reader.skipValue()
                }
            }
            reader.endObject()

            list.add(
                JanAushadhiItem(
                    srNo = srNo,
                    drugCode = drugCode,
                    genericName = genericName,
                    unitSize = unitSize,
                    mrp = mrp,
                    therapeuticGroup = therapeuticGroup,
                    groupPriority = groupPriority,
                    isConsumable = isConsumable,
                    composition = composition,
                    canonicalSaltKey = canonicalSaltKey,
                    opdDiseases = opdDiseases,
                    clinicalRole = clinicalRole,
                    defaultSig = defaultSig
                )
            )
        }
        reader.endArray()
        return list
    }

    private fun JsonReader.nextStringOrEmpty(): String {
        return when (peek()) {
            JsonToken.STRING, JsonToken.NUMBER -> nextString()
            JsonToken.NULL -> {
                nextNull()
                ""
            }
            else -> {
                skipValue()
                ""
            }
        }
    }

    private fun JsonReader.nextIntOrDefault(default: Int): Int {
        return when (peek()) {
            JsonToken.NUMBER, JsonToken.STRING -> runCatching { nextInt() }.getOrElse {
                runCatching { nextDouble().toInt() }.getOrElse { default }
            }
            JsonToken.NULL -> {
                nextNull()
                default
            }
            else -> {
                skipValue()
                default
            }
        }
    }

    private fun JsonReader.nextDoubleOrDefault(default: Double): Double {
        return when (peek()) {
            JsonToken.NUMBER, JsonToken.STRING -> runCatching { nextDouble() }.getOrElse { default }
            JsonToken.NULL -> {
                nextNull()
                default
            }
            else -> {
                skipValue()
                default
            }
        }
    }

    private fun JsonReader.nextBooleanOrDefault(default: Boolean): Boolean {
        return when (peek()) {
            JsonToken.BOOLEAN -> nextBoolean()
            JsonToken.NULL -> {
                nextNull()
                default
            }
            else -> {
                skipValue()
                default
            }
        }
    }

    private fun JsonReader.nextStringList(): List<String> {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            skipValue()
            return emptyList()
        }
        val list = mutableListOf<String>()
        beginArray()
        while (hasNext()) {
            if (peek() == JsonToken.STRING || peek() == JsonToken.NUMBER) {
                val s = nextString().trim()
                if (s.isNotEmpty()) list.add(s)
            } else {
                skipValue()
            }
        }
        endArray()
        return list
    }
}
