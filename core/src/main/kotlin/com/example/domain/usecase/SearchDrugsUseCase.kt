package com.example.domain.usecase

import com.example.domain.model.CatalogInitState
import com.example.domain.model.Drug
import com.example.domain.model.DrugSearchResult
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.DrugSearchScope
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.search.DrugFilterCriteria
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Unified drug formulary search, recents, and quick-staple use case shared across
 * Formulary, Quick Rx, Clinical Assessment, Jan Aushadhi, and Safety Checker.
 */
class SearchDrugsUseCase(
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository
) {
    fun observeCatalogInitState(): StateFlow<CatalogInitState> =
        drugRepository.observeCatalogInitState()

    fun observeRecents(activeOnly: Boolean = true, limit: Int = 12): Flow<List<Drug>> =
        recentDrugRepository.observeTopRecents(activeOnly = activeOnly, limit = limit)

    fun observeQuickStaples(activeOnly: Boolean = true, limit: Int = 14): Flow<List<Drug>> =
        drugRepository.observeQuickStaples(activeOnly = activeOnly, limit = limit)

    suspend fun search(
        query: String,
        activeOnly: Boolean = true,
        recentsOnly: Boolean = false,
        limit: Int = 25,
        scope: DrugSearchScope = DrugSearchScope.ALL,
        criteria: DrugFilterCriteria = DrugFilterCriteria()
    ): DrugSearchResult {
        if (criteria == DrugFilterCriteria()) {
            return drugRepository.search(
                query = query,
                activeOnly = activeOnly,
                recentsOnly = recentsOnly,
                limit = limit,
                scope = scope
            )
        }
        return drugRepository.queryCatalog(
            query = query,
            activeOnly = activeOnly,
            recentsOnly = recentsOnly,
            scope = scope,
            criteria = criteria,
            limit = limit,
            offset = 0
        )
    }

    suspend fun recordView(drugId: Long) {
        recentDrugRepository.recordView(drugId)
    }
}
