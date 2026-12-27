package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.Drug
import com.example.domain.model.DrugClinicalIndication
import com.example.domain.model.SuggestedGeneric
import com.example.ui.state.DrugCatalogueAction
import com.example.ui.state.RxSheetUiState
import com.example.ui.state.SearchMode

/**
 * Adaptive Compact / Expanded two-pane Drug Formulary & Monograph workspace.
 * Pins only a single-row 56 dp search bar (with Back navigation wired to Hub) while
 * filter, scope, suggestions, and section headers scroll smoothly with the drug list.
 */
@Composable
fun DrugCatalogueWorkspace(
    isExpandedWidth: Boolean,
    uiState: RxSheetUiState,
    activeCondition: BodhiConditionMatch?,
    activeGeneric: SuggestedGeneric?,
    prescriptionDraft: OpdPrescriptionDraft?,
    onAction: (DrugCatalogueAction) -> Unit,
    onAddBrandToActivePrescription: (SuggestedGeneric, Drug) -> Unit,
    onOpenIndicationProtocol: (DrugClinicalIndication) -> Unit,
    onNavigateBackToHub: () -> Unit,
    modifier: Modifier = Modifier,
    onAddDirectToActivePrescription: ((Drug) -> Unit)? = null,
    onOpenActiveRx: (() -> Unit)? = null
) {

    val addBrandCallback: ((Drug) -> Unit)? = when {
        activeCondition != null && activeGeneric != null -> { drug ->
            onAddBrandToActivePrescription(activeGeneric, drug)
        }
        onAddDirectToActivePrescription != null -> onAddDirectToActivePrescription
        else -> null
    }

    if (isExpandedWidth) {
        Column(modifier = modifier.fillMaxSize()) {
            FormularyPinnedSearchBar(
                query = uiState.query,
                searchMode = uiState.searchMode,
                queryLatencyMs = uiState.queryLatencyMs,
                onQueryChanged = { onAction(DrugCatalogueAction.QueryChanged(it)) },
                onClearQuery = { onAction(DrugCatalogueAction.ClearQuery) },
                onOpenImportSheet = { onAction(DrugCatalogueAction.OpenImportSheet) },
                onBack = onNavigateBackToHub,
                rxItemCount = prescriptionDraft?.items?.size ?: 0,
                onOpenActiveRx = onOpenActiveRx
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                FormularyDrugList(
                    uiState = uiState,
                    isTwoPane = true,
                    onAction = onAction,
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                )

                VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp),
                    color = MaterialTheme.colorScheme.outline
                )

                DrugDetailPane(
                    drug = uiState.selectedDrug,
                    alternatives = uiState.alternatives,
                    isLoadingAlternatives = uiState.isLoadingAlternatives,
                    clinicalIndications = uiState.selectedDrugIndications,
                    onOpenClinicalIndication = onOpenIndicationProtocol,
                    onSelectAlternative = { onAction(DrugCatalogueAction.SelectDrug(it)) },
                    onPivotToSaltSearch = { saltToken ->
                        onAction(DrugCatalogueAction.SelectSearchMode(SearchMode.SALT))
                        onAction(DrugCatalogueAction.QueryChanged(saltToken))
                    },
                    onPivotToManufacturerSearch = { mfg ->
                        onAction(DrugCatalogueAction.SelectSearchMode(SearchMode.MANUFACTURER))
                        onAction(DrugCatalogueAction.QueryChanged(mfg))
                    },
                    onBack = null,
                    onAddToActivePrescription = addBrandCallback,
                    isAddedToActivePrescription = prescriptionDraft?.items?.any {
                        it.brandId == uiState.selectedDrug?.id
                    } == true,
                    rxItemCount = prescriptionDraft?.items?.size ?: 0,
                    onOpenActiveRx = onOpenActiveRx,
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                )
            }
        }
    } else {
        BackHandler(enabled = uiState.selectedDrug != null) {
            onAction(DrugCatalogueAction.ClearSelectedDrug)
        }

        AnimatedContent(
            targetState = uiState.selectedDrug,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "DrugDetailTransition",
            modifier = modifier.fillMaxSize()
        ) { selectedDrug ->
            if (selectedDrug != null) {
                DrugDetailPane(
                    drug = selectedDrug,
                    alternatives = uiState.alternatives,
                    isLoadingAlternatives = uiState.isLoadingAlternatives,
                    clinicalIndications = uiState.selectedDrugIndications,
                    onOpenClinicalIndication = onOpenIndicationProtocol,
                    onSelectAlternative = { onAction(DrugCatalogueAction.SelectDrug(it)) },
                    onPivotToSaltSearch = { saltToken ->
                        onAction(DrugCatalogueAction.ClearSelectedDrug)
                        onAction(DrugCatalogueAction.SelectSearchMode(SearchMode.SALT))
                        onAction(DrugCatalogueAction.QueryChanged(saltToken))
                    },
                    onPivotToManufacturerSearch = { mfg ->
                        onAction(DrugCatalogueAction.ClearSelectedDrug)
                        onAction(DrugCatalogueAction.SelectSearchMode(SearchMode.MANUFACTURER))
                        onAction(DrugCatalogueAction.QueryChanged(mfg))
                    },
                    onBack = { onAction(DrugCatalogueAction.ClearSelectedDrug) },
                    onAddToActivePrescription = addBrandCallback,
                    isAddedToActivePrescription = prescriptionDraft?.items?.any {
                        it.brandId == selectedDrug.id
                    } == true,
                    rxItemCount = prescriptionDraft?.items?.size ?: 0,
                    onOpenActiveRx = onOpenActiveRx
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    FormularyPinnedSearchBar(
                        query = uiState.query,
                        searchMode = uiState.searchMode,
                        queryLatencyMs = uiState.queryLatencyMs,
                        onQueryChanged = { onAction(DrugCatalogueAction.QueryChanged(it)) },
                        onClearQuery = { onAction(DrugCatalogueAction.ClearQuery) },
                        onOpenImportSheet = { onAction(DrugCatalogueAction.OpenImportSheet) },
                        onBack = onNavigateBackToHub,
                        rxItemCount = prescriptionDraft?.items?.size ?: 0,
                        onOpenActiveRx = onOpenActiveRx
                    )

                    FormularyDrugList(
                        uiState = uiState,
                        isTwoPane = false,
                        onAction = onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FormularyDrugList(
    uiState: RxSheetUiState,
    isTwoPane: Boolean,
    onAction: (DrugCatalogueAction) -> Unit,
    modifier: Modifier = Modifier
) {
    DrugListPane(
        drugs = uiState.displayedDrugs,
        query = uiState.query,
        sectionMode = uiState.sectionMode,
        usedTypoFallback = uiState.usedTypoFallback,
        queryLatencyMs = uiState.queryLatencyMs,
        selectedDrugId = if (isTwoPane) uiState.selectedDrug?.id else null,
        isTwoPane = isTwoPane,
        recentsOnly = uiState.showRecentsOnly,
        addBottomNavigationInset = false,
        onSelectDrug = { onAction(DrugCatalogueAction.SelectDrug(it)) },
        unfilteredResultCount = uiState.baseItems.size,
        hasSecondaryFilters = uiState.hasSecondaryFilters,
        activeFilterSummary = buildActiveFilterSummary(uiState),
        catalogTotalCount = uiState.catalogSummary.activeCount.takeIf { it > 0 }
            ?: uiState.catalogSummary.totalCount,
        hasMoreResults = uiState.hasMoreResults,
        isLoadingMore = uiState.isLoadingMore,
        onLoadMore = { onAction(DrugCatalogueAction.LoadMoreResults) },
        onClearSecondaryFilters = { onAction(DrugCatalogueAction.ClearSecondaryFilters) },
        onSelectSuggestion = { onAction(DrugCatalogueAction.QueryChanged(it)) },
        onClearRecents = { onAction(DrugCatalogueAction.ClearRecents) },
        catalogInitState = uiState.catalogInitState,
        onRetryBundledCatalogInit = { onAction(DrugCatalogueAction.RetryBundledCatalogInit) },
        highlightTokens = uiState.highlightTokens,
        scrollableHeaderContent = {
            FormularyScrollableFilterControls(
                query = uiState.query,
                recentsOnly = uiState.showRecentsOnly,
                janAushadhiOnly = uiState.janAushadhiOnly,
                searchMode = uiState.searchMode,
                sortOrder = uiState.sortOrder,
                dosageFormFilter = uiState.dosageFormFilter,
                compositionFilter = uiState.compositionFilter,
                selectedManufacturer = uiState.selectedManufacturer,
                availableManufacturers = uiState.availableManufacturers,
                hasSecondaryFilters = uiState.hasSecondaryFilters,
                onSelectSearchMode = { onAction(DrugCatalogueAction.SelectSearchMode(it)) },
                onSelectSortOrder = { onAction(DrugCatalogueAction.SelectSortOrder(it)) },
                onSelectDosageFormFilter = { onAction(DrugCatalogueAction.SelectDosageFormFilter(it)) },
                onSelectCompositionFilter = { onAction(DrugCatalogueAction.SelectCompositionFilter(it)) },
                onSelectManufacturerFilter = { onAction(DrugCatalogueAction.SelectManufacturerFilter(it)) },
                onToggleRecentsOnly = { onAction(DrugCatalogueAction.ToggleRecentsOnly) },
                onToggleJanAushadhiOnly = { onAction(DrugCatalogueAction.ToggleJanAushadhiOnly) },
                onClearSecondaryFilters = { onAction(DrugCatalogueAction.ClearSecondaryFilters) }
            )
        },
        modifier = modifier
    )
}

private fun buildActiveFilterSummary(uiState: RxSheetUiState): String? {
    val parts = ArrayList<String>(4)
    if (uiState.dosageFormFilter != com.example.ui.state.DosageFormFilter.ALL) {
        parts.add(uiState.dosageFormFilter.label)
    }
    if (uiState.compositionFilter != com.example.ui.state.CompositionFilter.ALL) {
        parts.add(uiState.compositionFilter.label)
    }
    if (!uiState.selectedManufacturer.isNullOrBlank()) {
        parts.add(uiState.selectedManufacturer)
    }
    if (uiState.sortOrder != com.example.ui.state.DrugSortOrder.RELEVANCE) {
        parts.add(uiState.sortOrder.label)
    }
    return if (parts.isEmpty()) null else parts.joinToString(", ")
}
