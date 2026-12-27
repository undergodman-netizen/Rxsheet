package com.example.ui.shared

import androidx.compose.runtime.Immutable
import com.example.domain.model.CatalogInitState
import com.example.domain.model.Drug
import com.example.domain.repository.DrugSearchScope
import com.example.domain.usecase.SearchDrugsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DrugPickerState(
    val query: String = "",
    val results: List<Drug> = emptyList(),
    val recents: List<Drug> = emptyList(),
    val staples: List<Drug> = emptyList(),
    val isSearching: Boolean = false,
    val catalogInitState: CatalogInitState = CatalogInitState.Idle,
    val errorMessage: String? = null
)

/**
 * Reusable coroutine-safe drug picker delegate shared across Quick OPD, Clinical Assessment,
 * and Standalone Safety Sandbox so search debouncing, job cancellation, recents, staples,
 * and catalog init retry are implemented once.
 */
class DrugPickerDelegate(
    private val searchDrugsUseCase: SearchDrugsUseCase,
    private val scope: CoroutineScope,
    private val activeOnlyProvider: () -> Boolean = { true },
    private val searchLimit: Int = 35
) {
    private val _state = MutableStateFlow(DrugPickerState())
    val state: StateFlow<DrugPickerState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        scope.launch {
            searchDrugsUseCase.observeCatalogInitState().collect { initState ->
                _state.update { it.copy(catalogInitState = initState) }
                if (initState is CatalogInitState.Ready && _state.value.query.isNotBlank()) {
                    onQueryChanged(_state.value.query)
                }
            }
        }
        scope.launch {
            searchDrugsUseCase.observeRecents(activeOnly = true, limit = 12).collect { recents ->
                _state.update { it.copy(recents = recents.filterNot { drug -> drug.isDiscontinued }) }
            }
        }
        scope.launch {
            searchDrugsUseCase.observeQuickStaples(activeOnly = true, limit = 15).collect { staples ->
                _state.update { it.copy(staples = staples.filterNot { drug -> drug.isDiscontinued }) }
            }
        }
    }

    fun onQueryChanged(query: String) {
        _state.update {
            it.copy(
                query = query,
                isSearching = query.isNotBlank(),
                errorMessage = null
            )
        }
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update {
                it.copy(results = emptyList(), isSearching = false, errorMessage = null)
            }
            return
        }
        searchJob = scope.launch {
            delay(140L)
            try {
                val result = searchDrugsUseCase.search(
                    query = query.trim(),
                    activeOnly = activeOnlyProvider(),
                    recentsOnly = false,
                    limit = searchLimit,
                    scope = DrugSearchScope.ALL
                )
                val activeResults = result.items.filterNot { it.isDiscontinued }
                _state.update { current ->
                    if (current.query == query) {
                        current.copy(
                            results = activeResults,
                            isSearching = false,
                            errorMessage = null
                        )
                    } else current
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _state.update { current ->
                    if (current.query == query) {
                        current.copy(
                            isSearching = false,
                            errorMessage = t.localizedMessage ?: "Search failed."
                        )
                    } else current
                }
            }
        }
    }

    fun clear() {
        searchJob?.cancel()
        _state.update {
            it.copy(query = "", results = emptyList(), isSearching = false, errorMessage = null)
        }
    }

    fun recordView(drugId: Long) {
        scope.launch {
            searchDrugsUseCase.recordView(drugId)
        }
    }
}
