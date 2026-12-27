package com.example.domain.model

/**
 * Core clinical drug record exposed across domain and UI layers.
 * Designed to stay persistence-agnostic so local Room storage can be
 * decorated or merged with remote/multi-source providers in later phases.
 */
data class Drug(
    val id: Long,
    val externalId: String? = null,
    val name: String,
    val priceInr: Double?,
    val isDiscontinued: Boolean,
    val manufacturerName: String,
    val drugType: String,
    val packSizeLabel: String,
    val composition: String,
    val compositionParts: List<CompositionIngredient>,
    val compositionKey: String,
    val sourceTag: String = SOURCE_SEED,
    val lastViewedAt: Long? = null,
    val viewCount: Int = 0
) {
    val isRecentlyViewed: Boolean
        get() = lastViewedAt != null && viewCount > 0

    val isJanAushadhi: Boolean
        get() = sourceTag == SOURCE_JAN_AUSHADHI

    val medName: String get() = name
    val mrp: Double? get() = priceInr
    val manufacturer: String get() = manufacturerName
    val packSize: String get() = packSizeLabel
    val normalizedComposition: String get() = compositionKey
    val dosageForm: String get() = packSizeLabel
    val therapeuticClass: String get() = drugType

    companion object {
        const val SOURCE_SEED = "seed"
        const val SOURCE_BUNDLED_CATALOG = "bundled_catalog"
        const val SOURCE_CSV_IMPORT = "csv_import"
        const val SOURCE_JAN_AUSHADHI = "jan_aushadhi"
        const val JAN_AUSHADHI_MANUFACTURER = "Jan Aushadhi (PMBJP)"
    }
}

/**
 * Single parsed salt ingredient extracted from a combined composition string.
 * Example: "Amoxycillin (500mg)" -> saltName = "Amoxycillin", strength = "500mg".
 */
data class CompositionIngredient(
    val saltName: String,
    val strength: String?,
    val raw: String
)

/**
 * Outcome of a drug search query, including latency telemetry and whether
 * the bounded typo-recovery fallback path was used.
 */
data class DrugSearchResult(
    val items: List<Drug>,
    val usedTypoFallback: Boolean,
    val queryLatencyMs: Long,
    val matchedQuery: String,
    val totalMatchingCount: Int = items.size,
    val hasMore: Boolean = false
)

/**
 * Summary metadata for the currently indexed offline drug catalog.
 */
data class CatalogSummary(
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val sourceName: String = "Pre-seeded OPD Sample",
    val lastImportedAt: Long? = null,
    val isSeeded: Boolean = true,
    val bundledVersion: Int = 0,
    val isCustomImport: Boolean = false
)

/**
 * Background initialization lifecycle for the bundled 246k+ Indian Medicine catalog.
 */
sealed interface CatalogInitState {
    data object Idle : CatalogInitState
    data object Checking : CatalogInitState

    data class Indexing(
        val rowsImported: Int,
        val expectedRows: Int,
        val stage: ImportStage,
        val elapsedMs: Long
    ) : CatalogInitState {
        val fraction: Float?
            get() = if (expectedRows > 0) {
                (rowsImported.toFloat() / expectedRows.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class Ready(
        val totalCount: Int,
        val sourceName: String
    ) : CatalogInitState

    data class Failed(
        val message: String,
        val usingFallbackSeed: Boolean
    ) : CatalogInitState
}

/**
 * Streaming CSV import lifecycle emitted via StateFlow/Flow on Dispatchers.IO.
 */
sealed interface ImportProgress {
    data object Idle : ImportProgress

    data class Running(
        val bytesRead: Long,
        val totalBytes: Long,
        val rowsImported: Int,
        val rowsSkipped: Int,
        val stage: ImportStage,
        val elapsedMs: Long
    ) : ImportProgress {
        val fraction: Float?
            get() = if (totalBytes > 0L) {
                (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class Completed(
        val rowsImported: Int,
        val rowsSkipped: Int,
        val elapsedMs: Long,
        val fileName: String
    ) : ImportProgress

    data class Cancelled(
        val rowsImported: Int
    ) : ImportProgress

    data class Failed(
        val message: String
    ) : ImportProgress
}

enum class ImportStage {
    CONNECTING_REMOTE,
    INSPECTING_HEADERS,
    STREAMING_ROWS,
    OPTIMIZING_INDEX
}
