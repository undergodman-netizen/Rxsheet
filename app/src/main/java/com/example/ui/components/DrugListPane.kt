package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.PriceFormatter
import com.example.domain.model.CatalogInitState
import com.example.domain.model.Drug
import com.example.ui.designsystem.RxShimmerSkeletonList
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.state.ListSectionMode
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme
import java.util.Locale

@Composable
fun DrugListPane(
    drugs: List<Drug>,
    query: String,
    sectionMode: ListSectionMode,
    usedTypoFallback: Boolean,
    @Suppress("UNUSED_PARAMETER") queryLatencyMs: Long,
    selectedDrugId: Long?,
    isTwoPane: Boolean,
    recentsOnly: Boolean,
    addBottomNavigationInset: Boolean = true,
    onSelectDrug: (Drug) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") unfilteredResultCount: Int = drugs.size,
    hasSecondaryFilters: Boolean = false,
    activeFilterSummary: String? = null,
    @Suppress("UNUSED_PARAMETER") catalogTotalCount: Int = 0,
    hasMoreResults: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    onClearSecondaryFilters: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onSelectSuggestion: (String) -> Unit = {},
    onClearRecents: () -> Unit = {},
    catalogInitState: CatalogInitState = CatalogInitState.Idle,
    onRetryBundledCatalogInit: () -> Unit = {},
    highlightTokens: List<String> = emptyList(),
    scrollableHeaderContent: (@Composable () -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = RxTheme.extended
    var showConfirmClearRecents by remember { mutableStateOf(false) }

    val activeDrugs = remember(drugs) { drugs.filterNot { it.isDiscontinued } }
    val triggerLoadIndex = (activeDrugs.size - 12).coerceAtLeast(0)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surface)
            .testTag("drug_results_list"),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (scrollableHeaderContent != null) {
            item(key = "formulary_scrollable_controls") {
                scrollableHeaderContent()
            }
        }

        when (catalogInitState) {
            is CatalogInitState.Indexing -> {
                item(key = "catalog_indexing_banner") {
                    val fraction = catalogInitState.fraction
                    val pctText = fraction?.let { "${(it * 100f).toInt()}%" } ?: ""
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.sm)
                            .testTag("bundled_catalog_indexing_banner"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Preparing medicine catalog…",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                            if (pctText.isNotEmpty()) {
                                Text(
                                    text = pctText,
                                    style = RxMonoStyles.Telemetry,
                                    color = colorScheme.primary
                                )
                            }
                        }
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = colorScheme.primary,
                                trackColor = colorScheme.surfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = colorScheme.primary,
                                trackColor = colorScheme.surfaceVariant
                            )
                        }
                    }
                }
                if (activeDrugs.isEmpty()) {
                    item(key = "catalog_indexing_shimmer") {
                        RxShimmerSkeletonList(rowCount = 5)
                    }
                }
            }

            is CatalogInitState.Failed -> {
                item(key = "catalog_failed_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extended.warningContainer)
                            .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.sm)
                            .testTag("bundled_catalog_failed_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = catalogInitState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.warningContent,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetryBundledCatalogInit,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            else -> Unit
        }

        if (usedTypoFallback && activeDrugs.isNotEmpty()) {
            item(key = "typo_fallback_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extended.infoContainer)
                        .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.sm)
                        .testTag("typo_fallback_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_auto_fix_high),
                        contentDescription = null,
                        tint = extended.infoContent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.banner_typo_fallback, query.trim()),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.infoContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (activeDrugs.isNotEmpty() && (sectionMode == ListSectionMode.RECENTLY_VIEWED || !activeFilterSummary.isNullOrBlank())) {
            item(key = "formulary_section_header") {
                val sectionTitle = when {
                    sectionMode == ListSectionMode.RECENTLY_VIEWED -> stringResource(R.string.section_top_recents)
                    !activeFilterSummary.isNullOrBlank() -> activeFilterSummary
                    else -> ""
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorScheme.surfaceContainerLow)
                        .padding(horizontal = RxSpacing.lg, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (sectionMode == ListSectionMode.RECENTLY_VIEWED) {
                        TextButton(
                            onClick = { showConfirmClearRecents = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .testTag("clear_recents_button")
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.primary
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
            }
        }

        if (activeDrugs.isEmpty()) {
            item(key = "empty_list_state") {
                EmptyListState(
                    isRecentsEmpty = query.isBlank() && recentsOnly,
                    hasSecondaryFilters = hasSecondaryFilters,
                    onClearSecondaryFilters = onClearSecondaryFilters,
                    modifier = Modifier
                        .fillParentMaxWidth()
                        .padding(top = 48.dp)
                )
            }
        } else {
            itemsIndexed(
                items = activeDrugs,
                key = { _, drug -> drug.id }
            ) { index, drug ->
                if (hasMoreResults && !isLoadingMore && index >= triggerLoadIndex) {
                    LaunchedEffect(activeDrugs.size, hasMoreResults) {
                        onLoadMore()
                    }
                }

                UnifiedDrugRow(
                    drug = drug,
                    highlightTokens = highlightTokens,
                    isSelected = isTwoPane && selectedDrugId == drug.id,
                    onClick = { onSelectDrug(drug) },
                    modifier = Modifier.animateItem()
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = RxSpacing.lg),
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant
                )
            }

            if (isLoadingMore || hasMoreResults) {
                item(key = "pagination_footer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = RxSpacing.lg, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoadingMore) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.primary
                            )
                        } else {
                            OutlinedButton(
                                onClick = onLoadMore,
                                shape = RxCorners.SmallControl,
                                border = BorderStroke(1.dp, colorScheme.outlineVariant),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("load_more_drugs_button")
                            ) {
                                Text(
                                    text = "Load More",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (addBottomNavigationInset) {
            item(key = "bottom_nav_spacer") {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }

    if (showConfirmClearRecents) {
        AlertDialog(
            onDismissRequest = { showConfirmClearRecents = false },
            shape = RxCorners.Sheet,
            title = { Text("Clear Recents?") },
            text = { Text("Remove recently viewed medicines from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmClearRecents = false
                        onClearRecents()
                    },
                    shape = RxCorners.Input,
                    modifier = Modifier.testTag("confirm_clear_recents_button")
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearRecents = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmptyListState(
    isRecentsEmpty: Boolean,
    hasSecondaryFilters: Boolean,
    onClearSecondaryFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(horizontal = RxSpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
    ) {
        Text(
            text = when {
                hasSecondaryFilters -> "No matching medicines"
                isRecentsEmpty -> "No recent lookups"
                else -> "No results found"
            },
            style = MaterialTheme.typography.titleMedium,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (hasSecondaryFilters) {
            OutlinedButton(
                onClick = onClearSecondaryFilters,
                shape = RxCorners.Input,
                border = BorderStroke(1.dp, colorScheme.outline),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Reset Filters")
            }
        }
    }
}
