package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CatalogSummary
import com.example.ui.designsystem.RxChip
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.state.CompositionFilter
import com.example.ui.state.DosageFormFilter
import com.example.ui.state.DrugSortOrder
import com.example.ui.state.SearchMode
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import java.util.Locale

@Composable
fun FormularyPinnedSearchBar(
    query: String,
    searchMode: SearchMode,
    @Suppress("UNUSED_PARAMETER") queryLatencyMs: Long,
    onQueryChanged: (String) -> Unit,
    onClearQuery: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenImportSheet: () -> Unit,
    onBack: (() -> Unit)? = null,
    rxItemCount: Int = 0,
    onOpenActiveRx: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val searchPlaceholder = when (searchMode) {
        SearchMode.ALL -> stringResource(R.string.search_placeholder)
        SearchMode.BRAND -> "Search brand…"
        SearchMode.SALT -> "Search salt…"
        SearchMode.MANUFACTURER -> "Search manufacturer…"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (onBack != null) 4.dp else RxSpacing.lg,
                    end = RxSpacing.md,
                    top = 6.dp,
                    bottom = 6.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drug_index_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colorScheme.primary
                    )
                }
            }

            RxSearchBar(
                value = query,
                onValueChange = onQueryChanged,
                placeholder = searchPlaceholder,
                inputTestTag = "search_input",
                clearButtonTestTag = "clear_search_button",
                onClear = onClearQuery,
                clearContentDescription = stringResource(R.string.search_clear_cd),
                trailingTelemetry = null,
                modifier = Modifier.weight(1f)
            )

            if (rxItemCount > 0 && onOpenActiveRx != null) {
                QuietRxIconButton(
                    rxItemCount = rxItemCount,
                    onClick = onOpenActiveRx,
                    testTag = "formulary_quiet_rx_button"
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
    }
}

@Composable
fun FormularyScrollableFilterControls(
    @Suppress("UNUSED_PARAMETER") query: String,
    recentsOnly: Boolean,
    janAushadhiOnly: Boolean,
    searchMode: SearchMode,
    sortOrder: DrugSortOrder,
    dosageFormFilter: DosageFormFilter,
    compositionFilter: CompositionFilter,
    selectedManufacturer: String?,
    availableManufacturers: List<String>,
    hasSecondaryFilters: Boolean,
    onSelectSearchMode: (SearchMode) -> Unit,
    onSelectSortOrder: (DrugSortOrder) -> Unit,
    onSelectDosageFormFilter: (DosageFormFilter) -> Unit,
    onSelectCompositionFilter: (CompositionFilter) -> Unit,
    onSelectManufacturerFilter: (String?) -> Unit,
    onToggleRecentsOnly: () -> Unit,
    onToggleJanAushadhiOnly: () -> Unit,
    onClearSecondaryFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var showFormMenu by remember { mutableStateOf(false) }
    var showFiltersSheet by remember { mutableStateOf(false) }

    val sheetFilterCount = remember(searchMode, sortOrder, compositionFilter, selectedManufacturer, recentsOnly) {
        var count = 0
        if (searchMode != SearchMode.ALL) count++
        if (sortOrder != DrugSortOrder.RELEVANCE) count++
        if (compositionFilter != CompositionFilter.ALL) count++
        if (selectedManufacturer != null) count++
        if (recentsOnly) count++
        count
    }

    val anyActiveFilter = hasSecondaryFilters || janAushadhiOnly || recentsOnly || searchMode != SearchMode.ALL

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = RxSpacing.lg, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RxChip(
                label = "Jan Aushadhi",
                selected = janAushadhiOnly,
                icon = if (janAushadhiOnly) Icons.Rounded.Check else null,
                onClick = onToggleJanAushadhiOnly,
                testTag = "filter_jan_aushadhi_chip"
            )

            Box {
                CompactDropdownChip(
                    label = if (dosageFormFilter == DosageFormFilter.ALL) "Form" else dosageFormFilter.label,
                    selected = dosageFormFilter != DosageFormFilter.ALL,
                    testTag = "filter_dosage_form_chip",
                    onClick = { showFormMenu = true }
                )
                DropdownMenu(
                    expanded = showFormMenu,
                    onDismissRequest = { showFormMenu = false },
                    containerColor = colorScheme.surface
                ) {
                    DosageFormFilter.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (option == DosageFormFilter.ALL) "All Forms" else option.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (dosageFormFilter == option) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (dosageFormFilter == option) colorScheme.primary else colorScheme.onSurface
                                )
                            },
                            onClick = {
                                onSelectDosageFormFilter(option)
                                showFormMenu = false
                            }
                        )
                    }
                }
            }

            CompactDropdownChip(
                label = if (sheetFilterCount > 0) "Filters ($sheetFilterCount)" else "Filters",
                selected = sheetFilterCount > 0,
                testTag = "open_drug_filters_sheet_chip",
                onClick = { showFiltersSheet = true }
            )

            if (anyActiveFilter) {
                Surface(
                    onClick = {
                        onClearSecondaryFilters()
                        if (recentsOnly) onToggleRecentsOnly()
                        if (searchMode != SearchMode.ALL) onSelectSearchMode(SearchMode.ALL)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_secondary_filters_chip"),
                    shape = RxCorners.SmallControl,
                    color = colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Reset filters",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
    }

    if (showFiltersSheet) {
        DrugFiltersBottomSheet(
            searchMode = searchMode,
            sortOrder = sortOrder,
            compositionFilter = compositionFilter,
            selectedManufacturer = selectedManufacturer,
            availableManufacturers = availableManufacturers,
            recentsOnly = recentsOnly,
            onSelectSearchMode = onSelectSearchMode,
            onSelectSortOrder = onSelectSortOrder,
            onSelectCompositionFilter = onSelectCompositionFilter,
            onSelectManufacturerFilter = onSelectManufacturerFilter,
            onToggleRecentsOnly = onToggleRecentsOnly,
            onResetAll = {
                onClearSecondaryFilters()
                if (recentsOnly) onToggleRecentsOnly()
                if (searchMode != SearchMode.ALL) onSelectSearchMode(SearchMode.ALL)
            },
            onDismiss = { showFiltersSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DrugFiltersBottomSheet(
    searchMode: SearchMode,
    sortOrder: DrugSortOrder,
    compositionFilter: CompositionFilter,
    selectedManufacturer: String?,
    availableManufacturers: List<String>,
    recentsOnly: Boolean,
    onSelectSearchMode: (SearchMode) -> Unit,
    onSelectSortOrder: (DrugSortOrder) -> Unit,
    onSelectCompositionFilter: (CompositionFilter) -> Unit,
    onSelectManufacturerFilter: (String?) -> Unit,
    onToggleRecentsOnly: () -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RxCorners.Sheet,
        containerColor = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RxSpacing.xl)
                .padding(bottom = RxSpacing.xxl)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filters",
                    style = MaterialTheme.typography.titleLarge,
                    color = colorScheme.onSurface
                )
                TextButton(onClick = onResetAll) {
                    Text("Reset")
                }
            }

            FilterGroupSection(title = "Search Scope") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchMode.entries.forEach { mode ->
                        RxChip(
                            label = mode.label,
                            selected = searchMode == mode,
                            onClick = { onSelectSearchMode(mode) },
                            testTag = "search_scope_${mode.name.lowercase(Locale.ROOT)}"
                        )
                    }
                }
            }

            FilterGroupSection(title = "Sort By") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrugSortOrder.entries.forEach { order ->
                        RxChip(
                            label = order.label,
                            selected = sortOrder == order,
                            onClick = { onSelectSortOrder(order) },
                            testTag = "sort_order_${order.name.lowercase(Locale.ROOT)}"
                        )
                    }
                }
            }

            FilterGroupSection(title = "Salt Composition") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionFilter.entries.forEach { option ->
                        RxChip(
                            label = option.label,
                            selected = compositionFilter == option,
                            onClick = { onSelectCompositionFilter(option) },
                            testTag = "composition_filter_${option.name.lowercase(Locale.ROOT)}"
                        )
                    }
                }
            }

            FilterGroupSection(title = "History") {
                RxChip(
                    label = stringResource(R.string.filter_recents),
                    selected = recentsOnly,
                    icon = if (recentsOnly) Icons.Rounded.Check else null,
                    onClick = onToggleRecentsOnly,
                    testTag = "filter_recents_chip"
                )
            }

            if (availableManufacturers.size > 1 || selectedManufacturer != null) {
                FilterGroupSection(title = "Manufacturer") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RxChip(
                            label = "All",
                            selected = selectedManufacturer == null,
                            onClick = { onSelectManufacturerFilter(null) },
                            testTag = "filter_maker_all"
                        )
                        availableManufacturers.take(12).forEach { maker ->
                            RxChip(
                                label = maker,
                                selected = selectedManufacturer == maker,
                                onClick = { onSelectManufacturerFilter(maker) },
                                testTag = "filter_maker_$maker"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onDismiss,
                shape = RxCorners.Input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun FilterGroupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
fun CommandHeader(
    query: String,
    recentsOnly: Boolean,
    queryLatencyMs: Long,
    @Suppress("UNUSED_PARAMETER") catalogSummary: CatalogSummary,
    onQueryChanged: (String) -> Unit,
    onClearQuery: () -> Unit,
    onToggleRecentsOnly: () -> Unit,
    onOpenImportSheet: () -> Unit,
    modifier: Modifier = Modifier,
    searchMode: SearchMode = SearchMode.ALL,
    onSelectSearchMode: (SearchMode) -> Unit = {},
    sortOrder: DrugSortOrder = DrugSortOrder.RELEVANCE,
    dosageFormFilter: DosageFormFilter = DosageFormFilter.ALL,
    compositionFilter: CompositionFilter = CompositionFilter.ALL,
    selectedManufacturer: String? = null,
    availableManufacturers: List<String> = emptyList(),
    hasSecondaryFilters: Boolean = false,
    onSelectSortOrder: (DrugSortOrder) -> Unit = {},
    onSelectDosageFormFilter: (DosageFormFilter) -> Unit = {},
    onSelectCompositionFilter: (CompositionFilter) -> Unit = {},
    onSelectManufacturerFilter: (String?) -> Unit = {},
    onClearSecondaryFilters: () -> Unit = {},
    janAushadhiOnly: Boolean = false,
    onToggleJanAushadhiOnly: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    rxItemCount: Int = 0,
    onOpenActiveRx: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        FormularyPinnedSearchBar(
            query = query,
            searchMode = searchMode,
            queryLatencyMs = queryLatencyMs,
            onQueryChanged = onQueryChanged,
            onClearQuery = onClearQuery,
            onOpenImportSheet = onOpenImportSheet,
            onBack = onBack,
            rxItemCount = rxItemCount,
            onOpenActiveRx = onOpenActiveRx
        )
        FormularyScrollableFilterControls(
            query = query,
            recentsOnly = recentsOnly,
            janAushadhiOnly = janAushadhiOnly,
            searchMode = searchMode,
            sortOrder = sortOrder,
            dosageFormFilter = dosageFormFilter,
            compositionFilter = compositionFilter,
            selectedManufacturer = selectedManufacturer,
            availableManufacturers = availableManufacturers,
            hasSecondaryFilters = hasSecondaryFilters,
            onSelectSearchMode = onSelectSearchMode,
            onSelectSortOrder = onSelectSortOrder,
            onSelectDosageFormFilter = onSelectDosageFormFilter,
            onSelectCompositionFilter = onSelectCompositionFilter,
            onSelectManufacturerFilter = onSelectManufacturerFilter,
            onToggleRecentsOnly = onToggleRecentsOnly,
            onToggleJanAushadhiOnly = onToggleJanAushadhiOnly,
            onClearSecondaryFilters = onClearSecondaryFilters
        )
    }
}

@Composable
private fun CompactDropdownChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RxCorners.SmallControl,
        color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) colorScheme.primary else colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
