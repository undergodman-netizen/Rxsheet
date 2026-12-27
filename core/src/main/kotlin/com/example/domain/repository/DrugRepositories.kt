package com.example.domain.repository

import com.example.domain.model.CatalogInitState
import com.example.domain.model.CatalogSummary
import com.example.domain.model.Drug
import com.example.domain.model.DrugSearchResult
import com.example.domain.model.ImportProgress
import com.example.domain.search.DrugFilterCriteria
import com.example.domain.search.DrugFilterPipeline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.InputStream

enum class DrugSearchScope {
    ALL,
    SALT,
    BRAND,
    MANUFACTURER
}

interface DrugRepository {
    suspend fun ensureSeeded()

    fun observeCatalogInitState(): StateFlow<CatalogInitState>

    suspend fun retryBundledCatalogInit()

    suspend fun search(
        query: String,
        activeOnly: Boolean,
        recentsOnly: Boolean,
        limit: Int = 50,
        scope: DrugSearchScope = DrugSearchScope.ALL
    ): DrugSearchResult

    suspend fun queryCatalog(
        query: String = "",
        activeOnly: Boolean = true,
        recentsOnly: Boolean = false,
        scope: DrugSearchScope = DrugSearchScope.ALL,
        criteria: DrugFilterCriteria = DrugFilterCriteria(),
        limit: Int = 100,
        offset: Int = 0
    ): DrugSearchResult {
        val raw = search(
            query = query,
            activeOnly = activeOnly,
            recentsOnly = recentsOnly,
            limit = (limit + offset).coerceAtLeast(150),
            scope = scope
        )
        val filtered = DrugFilterPipeline.apply(raw.items, criteria).displayedDrugs
        val page = filtered.drop(offset).take(limit)
        return raw.copy(
            items = page,
            totalMatchingCount = filtered.size,
            hasMore = offset + page.size < filtered.size
        )
    }

    suspend fun getDrugById(id: Long): Drug?

    suspend fun getDrugByExternalId(externalId: String): Drug? = null

    suspend fun getSameCompositionAlternatives(
        drug: Drug,
        activeOnly: Boolean,
        limit: Int = 40
    ): List<Drug>

    fun observeCatalogSummary(): Flow<CatalogSummary>

    fun observeQuickStaples(activeOnly: Boolean, limit: Int = 20): Flow<List<Drug>>
}

interface RecentDrugRepository {
    fun observeTopRecents(activeOnly: Boolean, limit: Int = 20): Flow<List<Drug>>

    suspend fun recordView(drugId: Long)

    suspend fun clearRecents()
}

interface DrugImportRepository {
    fun importCsvStream(
        inputStreamProvider: () -> InputStream,
        totalBytes: Long,
        fileName: String
    ): Flow<ImportProgress>

    fun importCsvFromUrl(
        url: String,
        fileName: String
    ): Flow<ImportProgress>

    suspend fun resetToSeedCatalog()

    suspend fun restoreBundledCatalog(): Flow<ImportProgress>
}
