package com.example.ui.state

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.worker.CsvImportWorker
import com.example.domain.clinical.engine.ClinicalCrossLinkMatcher
import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.model.CatalogInitState
import com.example.domain.model.CatalogSummary
import com.example.domain.model.Drug
import com.example.domain.model.DrugClinicalIndication
import com.example.domain.model.ImportProgress
import com.example.domain.model.ImportStage
import com.example.domain.repository.ClinicalLookupRepository
import com.example.domain.repository.DrugImportRepository
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.DrugSearchScope
import com.example.domain.repository.JanAushadhiRepository
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.search.CompositionFilterSpec
import com.example.domain.search.DosageFormFilterSpec
import com.example.domain.search.DrugFilterCriteria
import com.example.domain.search.DrugFilterPipeline
import com.example.domain.search.DrugSortSpec
import com.example.domain.text.DrugNormalizer
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Search scope filter for the RxSheet Drug Catalogue.
 */
enum class SearchMode(val label: String, val scope: DrugSearchScope) {
    ALL("All Fields", DrugSearchScope.ALL),
    BRAND("Brand", DrugSearchScope.BRAND),
    SALT("Salt / Generic", DrugSearchScope.SALT),
    MANUFACTURER("Maker", DrugSearchScope.MANUFACTURER)
}

/**
 * Secondary filter for dosage form in the RxSheet Drug Catalogue (delegates to `:core`).
 */
enum class DosageFormFilter(val label: String, val spec: DosageFormFilterSpec) {
    ALL("Form", DosageFormFilterSpec.ALL),
    TABLET_CAPSULE("Tab / Cap", DosageFormFilterSpec.TABLET_CAPSULE),
    SYRUP_LIQUID("Syrup / Liquid", DosageFormFilterSpec.SYRUP_LIQUID),
    INJECTION("Injection", DosageFormFilterSpec.INJECTION),
    TOPICAL("Topical", DosageFormFilterSpec.TOPICAL),
    DROPS("Drops", DosageFormFilterSpec.DROPS),
    INHALER("Inhaler", DosageFormFilterSpec.INHALER);

    fun matches(drug: Drug): Boolean = spec.matches(drug)
}

/**
 * Secondary filter for single salt vs fixed-dose combination (delegates to `:core`).
 */
enum class CompositionFilter(val label: String, val spec: CompositionFilterSpec) {
    ALL("Salt Type", CompositionFilterSpec.ALL),
    SINGLE_SALT("Single Salt", CompositionFilterSpec.SINGLE_SALT),
    COMBINATION("Combination", CompositionFilterSpec.COMBINATION);

    fun matches(drug: Drug): Boolean = spec.matches(drug)
}

/**
 * Sort order for formulary results (delegates to `:core`).
 */
enum class DrugSortOrder(val label: String, val spec: DrugSortSpec) {
    RELEVANCE("Best Match", DrugSortSpec.RELEVANCE),
    PRICE_LOW_TO_HIGH("Lowest MRP", DrugSortSpec.PRICE_LOW_TO_HIGH),
    PRICE_HIGH_TO_LOW("Highest MRP", DrugSortSpec.PRICE_HIGH_TO_LOW),
    NAME_ASC("Name A–Z", DrugSortSpec.NAME_ASC)
}

/**
 * Active section display mode in DrugListPane.
 */
enum class ListSectionMode {
    QUICK_STAPLES,
    RECENTLY_VIEWED,
    SEARCH_RESULTS
}

/**
 * Sealed action contract for the Drug Formulary & Monograph workspace.
 */
sealed interface DrugCatalogueAction {
    data class QueryChanged(val query: String) : DrugCatalogueAction
    data object ClearQuery : DrugCatalogueAction
    data class SelectSearchMode(val mode: SearchMode) : DrugCatalogueAction
    data class SelectSortOrder(val order: DrugSortOrder) : DrugCatalogueAction
    data class SelectDosageFormFilter(val filter: DosageFormFilter) : DrugCatalogueAction
    data class SelectCompositionFilter(val filter: CompositionFilter) : DrugCatalogueAction
    data class SelectManufacturerFilter(val manufacturer: String?) : DrugCatalogueAction
    data object ClearSecondaryFilters : DrugCatalogueAction
    data object ToggleJanAushadhiOnly : DrugCatalogueAction
    data object ToggleRecentsOnly : DrugCatalogueAction
    data object ClearRecents : DrugCatalogueAction
    data object ResetFilters : DrugCatalogueAction
    data class SelectDrug(val drug: Drug) : DrugCatalogueAction
    data object ClearSelectedDrug : DrugCatalogueAction
    data object OpenImportSheet : DrugCatalogueAction
    data object DismissImportSheet : DrugCatalogueAction
    data class StartCsvImportUri(
        val uri: Uri,
        val fileName: String,
        val totalBytes: Long = -1L
    ) : DrugCatalogueAction
    data class StartCsvImport(
        val inputStreamProvider: () -> InputStream,
        val fileName: String,
        val totalBytes: Long = -1L
    ) : DrugCatalogueAction
    data object ImportFromGitHub : DrugCatalogueAction
    data object CancelImport : DrugCatalogueAction
    data object RetryBundledCatalogInit : DrugCatalogueAction
    data object RestoreBundledCatalog : DrugCatalogueAction
    data object ResetToSeedCatalog : DrugCatalogueAction
    data object LoadMoreResults : DrugCatalogueAction
}

/**
 * Focused UI state for the RxSheet Drug Catalogue screen.
 */
@Immutable
data class RxSheetUiState(
    val query: String = "",
    val highlightTokens: List<String> = emptyList(),
    val searchMode: SearchMode = SearchMode.ALL,
    val showRecentsOnly: Boolean = false,
    val sortOrder: DrugSortOrder = DrugSortOrder.RELEVANCE,
    val dosageFormFilter: DosageFormFilter = DosageFormFilter.ALL,
    val compositionFilter: CompositionFilter = CompositionFilter.ALL,
    val selectedManufacturer: String? = null,
    val results: List<Drug> = emptyList(),
    val quickStaples: List<Drug> = emptyList(),
    val topRecents: List<Drug> = emptyList(),
    val displayedDrugs: List<Drug> = emptyList(),
    val availableManufacturers: List<String> = emptyList(),
    val usedTypoFallback: Boolean = false,
    val matchedQuery: String = "",
    val queryLatencyMs: Long = 0L,
    val isLoading: Boolean = true,
    val hasMoreResults: Boolean = false,
    val isLoadingMore: Boolean = false,
    val selectedDrug: Drug? = null,
    val alternatives: List<Drug> = emptyList(),
    val isLoadingAlternatives: Boolean = false,
    val selectedDrugIndications: List<DrugClinicalIndication> = emptyList(),
    val catalogSummary: CatalogSummary = CatalogSummary(),
    val catalogInitState: CatalogInitState = CatalogInitState.Idle,
    val isImportSheetOpen: Boolean = false,
    val importProgress: ImportProgress = ImportProgress.Idle,
    val janAushadhiOnly: Boolean = false,
    val selectedJanAushadhiInfo: com.example.domain.model.JanAushadhiItem? = null
) {
    val recentDrugs: List<Drug> get() = topRecents
    val isLoadingResults: Boolean get() = isLoading
    val showImportSheet: Boolean get() = isImportSheetOpen
    val recentsOnly: Boolean get() = showRecentsOnly

    val hasSecondaryFilters: Boolean
        get() = dosageFormFilter != DosageFormFilter.ALL ||
            compositionFilter != CompositionFilter.ALL ||
            selectedManufacturer != null ||
            sortOrder != DrugSortOrder.RELEVANCE ||
            janAushadhiOnly

    val sectionMode: ListSectionMode
        get() = when {
            query.isNotBlank() || hasSecondaryFilters -> ListSectionMode.SEARCH_RESULTS
            showRecentsOnly -> ListSectionMode.RECENTLY_VIEWED
            else -> ListSectionMode.QUICK_STAPLES
        }

    val baseItems: List<Drug>
        get() = when (sectionMode) {
            ListSectionMode.SEARCH_RESULTS -> results
            ListSectionMode.RECENTLY_VIEWED -> topRecents
            ListSectionMode.QUICK_STAPLES -> quickStaples
        }
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DrugSearchViewModel(
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository,
    private val drugImportRepository: DrugImportRepository,
    private val clinicalLookupRepository: ClinicalLookupRepository? = null,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val janAushadhiRepository: JanAushadhiRepository? = null,
    private val quickRxRepository: QuickRxRepository? = null,
    private val workManager: WorkManager? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    companion object {
        const val SEARCH_DEBOUNCE_MS = 100L
        const val DEFAULT_RESULT_LIMIT = 100
        const val PAGE_SIZE = 100

        val SUGGESTED_FORMULARY_QUERIES: List<String> = listOf(
            "Amox Clav",
            "Paracetamol 650",
            "Pantoprazole",
            "Azithromycin",
            "Cefixime",
            "Montelukast",
            "Metformin",
            "Telmisartan"
        )
    }

    private val _uiState = MutableStateFlow(RxSheetUiState())
    val uiState: StateFlow<RxSheetUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")
    private val searchModeFlow = MutableStateFlow(SearchMode.ALL)
    private val recentsOnlyFlow = MutableStateFlow(false)
    private val searchRefreshTrigger = MutableStateFlow(0L)

    private val filterParamsFlow = MutableStateFlow(SecondaryFilterParams())
    private val rawListsFlow = MutableStateFlow(RawDrugLists())

    private var alternativesJob: Job? = null
    private var indicationsJob: Job? = null
    private var importJob: Job? = null
    private var loadMoreJob: Job? = null

    init {
        viewModelScope.launch {
            drugRepository.observeCatalogInitState().collect { initState ->
                _uiState.update { it.copy(catalogInitState = initState) }
                if (initState is CatalogInitState.Ready) {
                    searchRefreshTrigger.update { it + 1L }
                }
            }
        }

        viewModelScope.launch {
            drugRepository.ensureSeeded()
            searchRefreshTrigger.update { it + 1L }
        }

        workManager?.let { wm ->
            viewModelScope.launch {
                wm.getWorkInfosForUniqueWorkFlow(CsvImportWorker.UNIQUE_WORK_NAME).collect { infos ->
                    val activeInfo = infos.firstOrNull() ?: return@collect
                    val mapped = mapWorkInfoToCsvProgress(activeInfo) ?: return@collect
                    _uiState.update { it.copy(importProgress = mapped) }
                    if (mapped is ImportProgress.Completed) {
                        searchRefreshTrigger.update { it + 1L }
                    }
                }
            }
        }

        // Off-thread filtering, manufacturer facet extraction & sorting via pure domain pipeline
        viewModelScope.launch {
            combine(rawListsFlow, filterParamsFlow) { lists, filters ->
                val isCatalogQueryActive = filters.query.isNotBlank() || filters.hasSecondaryFilters
                val base = when {
                    isCatalogQueryActive -> lists.results
                    filters.showRecentsOnly -> lists.topRecents
                    else -> lists.quickStaples
                }
                val activeBase = base.filterNot { it.isDiscontinued }
                DrugFilterPipeline.apply(
                    baseList = activeBase,
                    criteria = DrugFilterCriteria(
                        dosageForm = filters.dosageFormFilter.spec,
                        composition = filters.compositionFilter.spec,
                        manufacturer = filters.selectedManufacturer,
                        sortOrder = filters.sortOrder.spec
                    )
                )
            }
                .distinctUntilChanged()
                .flowOn(computeDispatcher)
                .collect { outcome ->
                    _uiState.update { state ->
                        val activeTotal = state.catalogSummary.activeCount.takeIf { it > 0 }
                            ?: state.catalogSummary.totalCount
                        val effectiveHasMore = if (
                            state.query.isBlank() &&
                            !state.showRecentsOnly &&
                            !state.hasSecondaryFilters
                        ) {
                            activeTotal > outcome.displayedDrugs.size
                        } else {
                            state.hasMoreResults
                        }
                        state.copy(
                            displayedDrugs = outcome.displayedDrugs,
                            availableManufacturers = outcome.availableManufacturers,
                            hasMoreResults = effectiveHasMore
                        )
                    }
                }
        }

        // Reactive search & SQL-pushdown filter pipeline
        viewModelScope.launch {
            val debouncedQuery = queryFlow
                .debounce { raw -> if (raw.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
                .distinctUntilChanged()

            combine(
                debouncedQuery,
                searchModeFlow,
                recentsOnlyFlow,
                filterParamsFlow,
                searchRefreshTrigger
            ) { values ->
                val q = values[0] as String
                val mode = values[1] as SearchMode
                val recentsOnly = values[2] as Boolean
                val filters = values[3] as SecondaryFilterParams
                SearchPipelineParams(
                    query = q,
                    searchMode = mode,
                    recentsOnly = recentsOnly,
                    criteria = DrugFilterCriteria(
                        dosageForm = filters.dosageFormFilter.spec,
                        composition = filters.compositionFilter.spec,
                        manufacturer = filters.selectedManufacturer,
                        sortOrder = filters.sortOrder.spec,
                        janAushadhiOnly = filters.janAushadhiOnly
                    )
                )
            }
                .distinctUntilChanged()
                .collect { params ->
                    loadMoreJob?.cancel()
                    val shouldQueryDatabase = params.query.isNotBlank() ||
                        params.recentsOnly ||
                        params.criteria.hasActiveFilters

                    if (!shouldQueryDatabase) {
                        rawListsFlow.update { it.copy(results = emptyList()) }
                        _uiState.update { state ->
                            val activeTotal = state.catalogSummary.activeCount.takeIf { it > 0 }
                                ?: state.catalogSummary.totalCount
                            state.copy(
                                results = emptyList(),
                                usedTypoFallback = false,
                                matchedQuery = "",
                                queryLatencyMs = 0L,
                                isLoading = false,
                                isLoadingMore = false,
                                hasMoreResults = activeTotal > state.quickStaples.size
                            )
                        }
                        return@collect
                    }

                    _uiState.update { it.copy(isLoading = true, isLoadingMore = false) }
                    val searchResult = drugRepository.queryCatalog(
                        query = params.query,
                        activeOnly = true,
                        recentsOnly = params.recentsOnly,
                        scope = params.searchMode.scope,
                        criteria = params.criteria,
                        limit = DEFAULT_RESULT_LIMIT,
                        offset = 0
                    )
                    val drugs = searchResult.items.filterNot { it.isDiscontinued }
                    rawListsFlow.update { it.copy(results = drugs) }
                    _uiState.update { state ->
                        val currentSelectedId = state.selectedDrug?.id
                        val refreshedSelection = if (currentSelectedId != null) {
                            drugs.firstOrNull { it.id == currentSelectedId } ?: state.selectedDrug
                        } else null
                        state.copy(
                            results = drugs,
                            usedTypoFallback = searchResult.usedTypoFallback,
                            matchedQuery = searchResult.matchedQuery,
                            queryLatencyMs = searchResult.queryLatencyMs,
                            hasMoreResults = searchResult.hasMore,
                            isLoading = false,
                            isLoadingMore = false,
                            selectedDrug = refreshedSelection
                        )
                    }
                }
        }

        // Observe catalog statistics without triggering redundant search re-queries
        viewModelScope.launch {
            var previousKey: Triple<Int, Int, String>? = null
            drugRepository.observeCatalogSummary()
                .distinctUntilChanged()
                .collect { summary ->
                    val activeTotal = summary.activeCount.takeIf { it > 0 } ?: summary.totalCount
                    _uiState.update { state ->
                        val unfilteredHasMore = if (
                            state.query.isBlank() &&
                            !state.showRecentsOnly &&
                            !state.hasSecondaryFilters
                        ) {
                            activeTotal > state.displayedDrugs.size
                        } else {
                            state.hasMoreResults
                        }
                        state.copy(
                            catalogSummary = summary,
                            hasMoreResults = unfilteredHasMore
                        )
                    }
                    val nextKey = Triple(summary.totalCount, summary.activeCount, summary.sourceName)
                    if (previousKey != null && previousKey != nextKey) {
                        searchRefreshTrigger.update { it + 1L }
                    }
                    previousKey = nextKey
                }
        }

        // Observe quick staples for empty-query state
        viewModelScope.launch {
            drugRepository.observeQuickStaples(activeOnly = true, limit = 80)
                .collect { rawStaples ->
                    val staples = rawStaples.filterNot { it.isDiscontinued }
                    rawListsFlow.update { it.copy(quickStaples = staples) }
                    _uiState.update { state ->
                        val activeTotal = state.catalogSummary.activeCount.takeIf { it > 0 }
                            ?: state.catalogSummary.totalCount
                        state.copy(
                            quickStaples = staples,
                            hasMoreResults = if (
                                state.query.isBlank() &&
                                !state.showRecentsOnly &&
                                !state.hasSecondaryFilters
                            ) {
                                activeTotal > staples.size
                            } else {
                                state.hasMoreResults
                            }
                        )
                    }
                }
        }

        // Observe top recent lookups
        viewModelScope.launch {
            recentDrugRepository.observeTopRecents(activeOnly = true, limit = 30)
                .collect { rawRecents ->
                    val recents = rawRecents.filterNot { it.isDiscontinued }
                    rawListsFlow.update { it.copy(topRecents = recents) }
                    _uiState.update { it.copy(topRecents = recents) }
                }
        }
    }

    fun applyInitialFilter(initialFilter: String?, initialQuery: String? = null) {
        when (initialFilter?.lowercase()) {
            "jan_aushadhi" -> if (!_uiState.value.janAushadhiOnly) onToggleJanAushadhiOnly()
            "recents" -> if (!_uiState.value.showRecentsOnly) onToggleRecentsOnly()
        }
        val cleanQuery = initialQuery?.trim().orEmpty()
        if (cleanQuery.isNotEmpty() && _uiState.value.query != cleanQuery) {
            onQueryChanged(cleanQuery)
        }
    }

    fun loadDrugById(drugId: Long) {
        if (_uiState.value.selectedDrug?.id == drugId) return
        viewModelScope.launch {
            val drug = drugRepository.getDrugById(drugId) ?: return@launch
            if (drug.isDiscontinued) return@launch
            onSelectDrug(drug)
        }
    }

    fun onAction(action: DrugCatalogueAction) {
        when (action) {
            is DrugCatalogueAction.QueryChanged -> onQueryChanged(action.query)
            DrugCatalogueAction.ClearQuery -> onClearQuery()
            is DrugCatalogueAction.SelectSearchMode -> onSearchModeSelected(action.mode)
            is DrugCatalogueAction.SelectSortOrder -> onSelectSortOrder(action.order)
            is DrugCatalogueAction.SelectDosageFormFilter -> onSelectDosageFormFilter(action.filter)
            is DrugCatalogueAction.SelectCompositionFilter -> onSelectCompositionFilter(action.filter)
            is DrugCatalogueAction.SelectManufacturerFilter -> onSelectManufacturerFilter(action.manufacturer)
            DrugCatalogueAction.ClearSecondaryFilters -> onClearSecondaryFilters()
            DrugCatalogueAction.ToggleJanAushadhiOnly -> onToggleJanAushadhiOnly()
            DrugCatalogueAction.ToggleRecentsOnly -> onToggleRecentsOnly()
            DrugCatalogueAction.ClearRecents -> onClearRecents()
            DrugCatalogueAction.ResetFilters -> onResetFilters()
            is DrugCatalogueAction.SelectDrug -> onSelectDrug(action.drug)
            DrugCatalogueAction.ClearSelectedDrug -> onClearSelectedDrug()
            DrugCatalogueAction.OpenImportSheet -> onOpenImportSheet()
            DrugCatalogueAction.DismissImportSheet -> onDismissImportSheet()
            is DrugCatalogueAction.StartCsvImportUri -> onStartCsvImportUri(
                uri = action.uri,
                fileName = action.fileName,
                totalBytes = action.totalBytes
            )
            is DrugCatalogueAction.StartCsvImport -> onStartCsvImport(
                inputStreamProvider = action.inputStreamProvider,
                fileName = action.fileName,
                totalBytes = action.totalBytes
            )
            DrugCatalogueAction.ImportFromGitHub -> onImportFromGitHub()
            DrugCatalogueAction.CancelImport -> onCancelImport()
            DrugCatalogueAction.RetryBundledCatalogInit -> onRetryBundledCatalogInit()
            DrugCatalogueAction.RestoreBundledCatalog -> onRestoreBundledCatalog()
            DrugCatalogueAction.ResetToSeedCatalog -> onResetToSeedCatalog()
            DrugCatalogueAction.LoadMoreResults -> onLoadMoreResults()
        }
    }

    fun onLoadMoreResults() {
        val currentState = _uiState.value
        if (currentState.isLoading || currentState.isLoadingMore || !currentState.hasMoreResults) return
        if (currentState.showRecentsOnly && currentState.query.isBlank() && !currentState.hasSecondaryFilters) return

        val currentOffset = currentState.displayedDrugs.size
        if (currentOffset == 0) return

        _uiState.update { it.copy(isLoadingMore = true) }
        val criteria = DrugFilterCriteria(
            dosageForm = currentState.dosageFormFilter.spec,
            composition = currentState.compositionFilter.spec,
            manufacturer = currentState.selectedManufacturer,
            sortOrder = currentState.sortOrder.spec,
            janAushadhiOnly = currentState.janAushadhiOnly
        )
        val isQuickStaplesMode = currentState.query.isBlank() &&
            !currentState.showRecentsOnly &&
            !currentState.hasSecondaryFilters

        loadMoreJob = viewModelScope.launch {
            val nextBatch = drugRepository.queryCatalog(
                query = currentState.query,
                activeOnly = true,
                recentsOnly = currentState.showRecentsOnly,
                scope = currentState.searchMode.scope,
                criteria = criteria,
                limit = PAGE_SIZE,
                offset = currentOffset
            )
            val activeBatchItems = nextBatch.items.filterNot { it.isDiscontinued }

            if (isQuickStaplesMode) {
                val mergedStaples = (rawListsFlow.value.quickStaples + activeBatchItems)
                    .distinctBy { it.id }
                rawListsFlow.update { it.copy(quickStaples = mergedStaples) }
                _uiState.update {
                    it.copy(
                        quickStaples = mergedStaples,
                        hasMoreResults = nextBatch.hasMore && activeBatchItems.isNotEmpty(),
                        isLoadingMore = false
                    )
                }
            } else {
                val mergedResults = (rawListsFlow.value.results + activeBatchItems)
                    .distinctBy { it.id }
                rawListsFlow.update { it.copy(results = mergedResults) }
                _uiState.update {
                    it.copy(
                        results = mergedResults,
                        hasMoreResults = nextBatch.hasMore && activeBatchItems.isNotEmpty(),
                        isLoadingMore = false
                    )
                }
            }
        }
    }

    fun onQueryChanged(newQuery: String) {
        val tokens = DrugNormalizer.tokenizeQuery(newQuery)
        _uiState.update {
            it.copy(
                query = newQuery,
                highlightTokens = tokens,
                showRecentsOnly = if (newQuery.isNotBlank()) false else it.showRecentsOnly
            )
        }
        if (newQuery.isNotBlank() && recentsOnlyFlow.value) {
            recentsOnlyFlow.value = false
        }
        filterParamsFlow.update {
            it.copy(
                query = newQuery,
                showRecentsOnly = if (newQuery.isNotBlank()) false else it.showRecentsOnly
            )
        }
        queryFlow.value = newQuery
    }

    fun onClearQuery() = onQueryChanged("")

    fun onSearchModeSelected(mode: SearchMode) {
        _uiState.update { it.copy(searchMode = mode) }
        searchModeFlow.value = mode
    }

    fun onSelectSortOrder(order: DrugSortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
        filterParamsFlow.update { it.copy(sortOrder = order) }
    }

    fun onSelectDosageFormFilter(filter: DosageFormFilter) {
        _uiState.update { it.copy(dosageFormFilter = filter) }
        filterParamsFlow.update { it.copy(dosageFormFilter = filter) }
    }

    fun onSelectCompositionFilter(filter: CompositionFilter) {
        _uiState.update { it.copy(compositionFilter = filter) }
        filterParamsFlow.update { it.copy(compositionFilter = filter) }
    }

    fun onSelectManufacturerFilter(manufacturer: String?) {
        _uiState.update { it.copy(selectedManufacturer = manufacturer) }
        filterParamsFlow.update { it.copy(selectedManufacturer = manufacturer) }
    }

    fun onClearSecondaryFilters() {
        _uiState.update {
            it.copy(
                sortOrder = DrugSortOrder.RELEVANCE,
                dosageFormFilter = DosageFormFilter.ALL,
                compositionFilter = CompositionFilter.ALL,
                selectedManufacturer = null,
                janAushadhiOnly = false
            )
        }
        filterParamsFlow.update {
            it.copy(
                sortOrder = DrugSortOrder.RELEVANCE,
                dosageFormFilter = DosageFormFilter.ALL,
                compositionFilter = CompositionFilter.ALL,
                selectedManufacturer = null,
                janAushadhiOnly = false
            )
        }
    }

    fun onToggleJanAushadhiOnly() {
        val next = !_uiState.value.janAushadhiOnly
        _uiState.update { it.copy(janAushadhiOnly = next) }
        filterParamsFlow.update { it.copy(janAushadhiOnly = next) }
    }

    fun onToggleRecentsOnly() {
        val next = !_uiState.value.showRecentsOnly
        _uiState.update { it.copy(showRecentsOnly = next) }
        recentsOnlyFlow.value = next
        filterParamsFlow.update { it.copy(showRecentsOnly = next) }
    }

    fun onClearRecents() {
        viewModelScope.launch { recentDrugRepository.clearRecents() }
    }

    fun onResetFilters() {
        _uiState.update {
            it.copy(
                query = "",
                highlightTokens = emptyList(),
                searchMode = SearchMode.ALL,
                showRecentsOnly = false,
                sortOrder = DrugSortOrder.RELEVANCE,
                dosageFormFilter = DosageFormFilter.ALL,
                compositionFilter = CompositionFilter.ALL,
                selectedManufacturer = null,
                janAushadhiOnly = false
            )
        }
        searchModeFlow.value = SearchMode.ALL
        recentsOnlyFlow.value = false
        filterParamsFlow.value = SecondaryFilterParams()
        queryFlow.value = ""
    }

    fun onSelectDrug(drug: Drug) {
        _uiState.update {
            it.copy(
                selectedDrug = drug,
                selectedDrugIndications = emptyList(),
                selectedJanAushadhiInfo = null,
                isLoadingAlternatives = true
            )
        }
        viewModelScope.launch { recentDrugRepository.recordView(drug.id) }
        loadAlternativesFor(drug)
        loadClinicalIndicationsFor(drug)
        janAushadhiRepository?.let { repo ->
            viewModelScope.launch {
                val match = repo.findByExternalId(drug.externalId)
                    ?: repo.findByCanonicalSaltKey(drug.compositionKey).firstOrNull()
                _uiState.update { state ->
                    if (state.selectedDrug?.id == drug.id) {
                        state.copy(selectedJanAushadhiInfo = match)
                    } else state
                }
            }
        }
    }

    fun onClearSelectedDrug() {
        alternativesJob?.cancel()
        indicationsJob?.cancel()
        _uiState.update {
            it.copy(
                selectedDrug = null,
                alternatives = emptyList(),
                selectedDrugIndications = emptyList(),
                isLoadingAlternatives = false
            )
        }
    }

    private fun loadAlternativesFor(drug: Drug) {
        alternativesJob?.cancel()
        alternativesJob = viewModelScope.launch {
            val alternatives = drugRepository.getSameCompositionAlternatives(
                drug = drug,
                activeOnly = true,
                limit = 35
            )
            _uiState.update { state ->
                if (state.selectedDrug?.id == drug.id) {
                    state.copy(alternatives = alternatives, isLoadingAlternatives = false)
                } else state
            }
        }
    }

    private fun loadClinicalIndicationsFor(drug: Drug) {
        indicationsJob?.cancel()
        val repo = clinicalLookupRepository
        val opdRepo = quickRxRepository
        if (repo == null && opdRepo == null) return

        val bodhiFlow = repo?.observeClinicalIndicationsForDrug(drug) ?: flowOf(emptyList())
        val templatesFlow = opdRepo?.observeTopTemplates(200) ?: flowOf(emptyList())

        indicationsJob = viewModelScope.launch {
            combine(bodhiFlow, templatesFlow) { bodhiIndications, templates ->
                val opdMatches = ClinicalCrossLinkMatcher.findMatchingTemplatesForDrug(drug, templates)
                val enrichedBodhi = bodhiIndications.map { indication ->
                    val matchedTemplate = ClinicalCrossLinkMatcher.findMatchingOpdTemplate(
                        label = indication.conditionName,
                        templates = templates,
                        conditionId = indication.conditionId
                    )
                    indication.copy(opdTemplateId = matchedTemplate?.id)
                }
                val alreadyLinkedTemplateIds = enrichedBodhi.mapNotNull { it.opdTemplateId }.toSet()
                val opdOnlyIndications = opdMatches
                    .filterNot { (tmpl, _) -> tmpl.id in alreadyLinkedTemplateIds }
                    .map { (tmpl, td) ->
                        DrugClinicalIndication(
                            conditionId = -tmpl.id,
                            conditionName = tmpl.diagnosisName,
                            specialty = tmpl.specialty,
                            triageLevel = "",
                            genericName = td.genericName,
                            therapyLine = td.layer.ifBlank { td.therapyRole.ifBlank { "OPD Protocol" } },
                            therapeuticClass = tmpl.subCategory.ifBlank { tmpl.caseCategory },
                            dosageNote = td.indianShorthand.ifBlank {
                                listOf(td.doseStrength, td.frequency, td.duration)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                            },
                            loincLabs = tmpl.investigations.take(3),
                            opdTemplateId = tmpl.id
                        )
                    }
                (opdOnlyIndications + enrichedBodhi)
                    .distinctBy { "${it.opdTemplateId ?: 0L}_${it.conditionId}_${it.conditionName.lowercase()}" }
            }.collect { mergedIndications ->
                _uiState.update { state ->
                    if (state.selectedDrug?.id == drug.id) {
                        state.copy(selectedDrugIndications = mergedIndications)
                    } else state
                }
            }
        }
    }

    fun onOpenImportSheet() {
        _uiState.update { it.copy(isImportSheetOpen = true) }
    }

    fun onDismissImportSheet() {
        if (_uiState.value.importProgress is ImportProgress.Running) return
        _uiState.update {
            it.copy(isImportSheetOpen = false, importProgress = ImportProgress.Idle)
        }
    }

    fun onStartCsvImportUri(
        uri: Uri,
        fileName: String,
        totalBytes: Long = -1L
    ) {
        val wm = workManager ?: return
        _uiState.update {
            it.copy(
                importProgress = ImportProgress.Running(
                    bytesRead = 0L,
                    totalBytes = totalBytes,
                    rowsImported = 0,
                    rowsSkipped = 0,
                    stage = ImportStage.INSPECTING_HEADERS,
                    elapsedMs = 0L
                )
            )
        }
        val request = OneTimeWorkRequestBuilder<CsvImportWorker>()
            .setInputData(
                workDataOf(
                    CsvImportWorker.KEY_MODE to CsvImportWorker.MODE_URI,
                    CsvImportWorker.KEY_URI to uri.toString(),
                    CsvImportWorker.KEY_FILE_NAME to fileName
                )
            )
            .build()
        wm.enqueueUniqueWork(CsvImportWorker.UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun onStartCsvImport(
        inputStreamProvider: () -> InputStream,
        fileName: String,
        totalBytes: Long = -1L
    ) {
        if (importJob?.isActive == true) return
        importJob = viewModelScope.launch {
            try {
                drugImportRepository.importCsvStream(
                    inputStreamProvider = inputStreamProvider,
                    totalBytes = totalBytes,
                    fileName = fileName
                ).collect { progress ->
                    _uiState.update { it.copy(importProgress = progress) }
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(importProgress = ImportProgress.Idle) }
            }
        }
    }

    fun onImportFromGitHub() {
        val wm = workManager
        if (wm != null) {
            _uiState.update {
                it.copy(
                    importProgress = ImportProgress.Running(
                        bytesRead = 0L,
                        totalBytes = -1L,
                        rowsImported = 0,
                        rowsSkipped = 0,
                        stage = ImportStage.CONNECTING_REMOTE,
                        elapsedMs = 0L
                    )
                )
            }
            val request = OneTimeWorkRequestBuilder<CsvImportWorker>()
                .setInputData(
                    workDataOf(
                        CsvImportWorker.KEY_MODE to CsvImportWorker.MODE_GITHUB,
                        CsvImportWorker.KEY_URL to StreamingCsvParserCore.INDIAN_MEDICINE_GITHUB_URL,
                        CsvImportWorker.KEY_FILE_NAME to StreamingCsvParserCore.INDIAN_MEDICINE_FILE_NAME
                    )
                )
                .build()
            wm.enqueueUniqueWork(CsvImportWorker.UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            return
        }

        if (importJob?.isActive == true) return
        importJob = viewModelScope.launch {
            try {
                drugImportRepository.importCsvFromUrl(
                    url = StreamingCsvParserCore.INDIAN_MEDICINE_GITHUB_URL,
                    fileName = StreamingCsvParserCore.INDIAN_MEDICINE_FILE_NAME
                ).collect { progress ->
                    _uiState.update { it.copy(importProgress = progress) }
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(importProgress = ImportProgress.Idle) }
            }
        }
    }

    fun onCancelImport() {
        workManager?.cancelUniqueWork(CsvImportWorker.UNIQUE_WORK_NAME)
        importJob?.cancel()
        _uiState.update { it.copy(importProgress = ImportProgress.Idle) }
    }

    fun onRetryBundledCatalogInit() {
        viewModelScope.launch {
            drugRepository.retryBundledCatalogInit()
            searchRefreshTrigger.update { it + 1L }
        }
    }

    fun onRestoreBundledCatalog() {
        val wm = workManager
        if (wm != null) {
            _uiState.update {
                it.copy(
                    importProgress = ImportProgress.Running(
                        bytesRead = 0L,
                        totalBytes = -1L,
                        rowsImported = 0,
                        rowsSkipped = 0,
                        stage = ImportStage.INSPECTING_HEADERS,
                        elapsedMs = 0L
                    )
                )
            }
            val request = OneTimeWorkRequestBuilder<CsvImportWorker>()
                .setInputData(workDataOf(CsvImportWorker.KEY_MODE to CsvImportWorker.MODE_RESTORE_BUNDLED))
                .build()
            wm.enqueueUniqueWork(CsvImportWorker.UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            return
        }

        if (importJob?.isActive == true) return
        importJob = viewModelScope.launch {
            try {
                drugImportRepository.restoreBundledCatalog().collect { progress ->
                    _uiState.update { it.copy(importProgress = progress) }
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(importProgress = ImportProgress.Idle) }
            }
        }
    }

    fun onResetToSeedCatalog() {
        if (importJob?.isActive == true) return
        workManager?.cancelUniqueWork(CsvImportWorker.UNIQUE_WORK_NAME)
        viewModelScope.launch {
            drugImportRepository.resetToSeedCatalog()
            _uiState.update {
                it.copy(
                    selectedDrug = null,
                    alternatives = emptyList(),
                    selectedDrugIndications = emptyList(),
                    importProgress = ImportProgress.Idle,
                    isImportSheetOpen = false
                )
            }
        }
    }

    private fun mapWorkInfoToCsvProgress(info: WorkInfo): ImportProgress? {
        if (!_uiState.value.isImportSheetOpen && info.state.isFinished) return null
        return when (info.state) {
            WorkInfo.State.ENQUEUED,
            WorkInfo.State.BLOCKED,
            WorkInfo.State.RUNNING -> ImportProgress.Running(
                bytesRead = info.progress.getLong(CsvImportWorker.KEY_BYTES_READ, 0L),
                totalBytes = info.progress.getLong(CsvImportWorker.KEY_TOTAL_BYTES, -1L),
                rowsImported = info.progress.getInt(CsvImportWorker.KEY_ROWS_IMPORTED, 0),
                rowsSkipped = info.progress.getInt(CsvImportWorker.KEY_ROWS_SKIPPED, 0),
                stage = CsvImportWorker.stageFromData(info.progress),
                elapsedMs = info.progress.getLong(CsvImportWorker.KEY_ELAPSED_MS, 0L)
            )
            WorkInfo.State.SUCCEEDED -> ImportProgress.Completed(
                rowsImported = info.outputData.getInt(CsvImportWorker.KEY_ROWS_IMPORTED, 0),
                rowsSkipped = info.outputData.getInt(CsvImportWorker.KEY_ROWS_SKIPPED, 0),
                elapsedMs = info.outputData.getLong(CsvImportWorker.KEY_ELAPSED_MS, 0L),
                fileName = info.outputData.getString(CsvImportWorker.KEY_FILE_NAME) ?: "Catalog"
            )
            WorkInfo.State.FAILED -> ImportProgress.Failed(
                info.outputData.getString(CsvImportWorker.KEY_ERROR_MESSAGE)
                    ?: "CSV import failed."
            )
            WorkInfo.State.CANCELLED -> ImportProgress.Idle
        }
    }

    private data class SearchPipelineParams(
        val query: String,
        val searchMode: SearchMode,
        val recentsOnly: Boolean,
        val criteria: DrugFilterCriteria = DrugFilterCriteria()
    )

    private data class RawDrugLists(
        val results: List<Drug> = emptyList(),
        val quickStaples: List<Drug> = emptyList(),
        val topRecents: List<Drug> = emptyList()
    )

    private data class SecondaryFilterParams(
        val query: String = "",
        val showRecentsOnly: Boolean = false,
        val sortOrder: DrugSortOrder = DrugSortOrder.RELEVANCE,
        val dosageFormFilter: DosageFormFilter = DosageFormFilter.ALL,
        val compositionFilter: CompositionFilter = CompositionFilter.ALL,
        val selectedManufacturer: String? = null,
        val janAushadhiOnly: Boolean = false
    ) {
        val hasSecondaryFilters: Boolean
            get() = dosageFormFilter != DosageFormFilter.ALL ||
                compositionFilter != CompositionFilter.ALL ||
                selectedManufacturer != null ||
                sortOrder != DrugSortOrder.RELEVANCE ||
                janAushadhiOnly
    }
}

class DrugSearchViewModelFactory(
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository,
    private val drugImportRepository: DrugImportRepository,
    private val clinicalLookupRepository: ClinicalLookupRepository? = null,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val janAushadhiRepository: JanAushadhiRepository? = null,
    private val quickRxRepository: QuickRxRepository? = null,
    private val workManager: WorkManager? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DrugSearchViewModel::class.java)) {
            return DrugSearchViewModel(
                drugRepository = drugRepository,
                recentDrugRepository = recentDrugRepository,
                drugImportRepository = drugImportRepository,
                clinicalLookupRepository = clinicalLookupRepository,
                userPreferencesRepository = userPreferencesRepository,
                janAushadhiRepository = janAushadhiRepository,
                quickRxRepository = quickRxRepository,
                workManager = workManager
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
