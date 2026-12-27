package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.clinical.GenericSafetyEvaluation
import com.example.domain.clinical.SafetySeverity
import com.example.domain.format.ClinicalFormatters
import com.example.domain.model.Drug
import com.example.domain.model.GenericBrandResolution
import com.example.domain.model.JanAushadhiItem
import com.example.domain.model.SuggestedGeneric
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

/**
 * Clean 2-line single-tap Treatment Generic row following Card-vs-Inside-View discipline:
 * - Shows Generic Name + Therapy Line pill (`1st Line`) + compact Safety Status badge
 *   (Check / Caution / Contraindicated icon + label).
 * - Tapping opens [GenericBrandsBottomSheet] owning full safety conflict rationale,
 *   1-tap Safe Swap alternatives, "Prescribe by Generic", and resolved Indian market brands.
 */
@Composable
fun SuggestedGenericRow(
    generic: SuggestedGeneric,
    isAddedToRx: Boolean,
    safetyEvaluation: GenericSafetyEvaluation? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val isFirstLine = generic.therapyLine.contains("First", ignoreCase = true)
    val isContraindicated = safetyEvaluation?.severity == SafetySeverity.CONTRAINDICATION
    val shortLine = when {
        isFirstLine -> "1st Line"
        generic.therapyLine.contains("Second", ignoreCase = true) -> "2nd Line"
        generic.therapyLine.contains("Support", ignoreCase = true) -> "Supportive"
        else -> generic.therapyLine
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                when {
                    isContraindicated -> ext.dangerTint.copy(alpha = 0.20f)
                    safetyEvaluation != null -> ext.amberContainer.copy(alpha = 0.18f)
                    else -> RxTheme.glass.cardSurface
                }
            )
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("generic_card_${generic.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = generic.genericName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                RxStatusBadge(
                    text = shortLine,
                    tone = if (isFirstLine) RxStatusTone.SUCCESS else RxStatusTone.NEUTRAL
                )
            }

            if (generic.dosageNote.isNotBlank()) {
                Text(
                    text = generic.dosageNote,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = ext.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Single trailing status indicator (never color-only: icon + label)
        when {
            isContraindicated -> RxStatusBadge(
                text = "Avoid",
                tone = RxStatusTone.ERROR,
                icon = Icons.Rounded.Warning
            )
            safetyEvaluation != null -> RxStatusBadge(
                text = "Caution",
                tone = RxStatusTone.WARNING,
                icon = Icons.Rounded.Warning
            )
            isAddedToRx -> RxStatusBadge(
                text = "In Rx",
                tone = RxStatusTone.SUCCESS,
                icon = Icons.Rounded.Check
            )
            else -> RxStatusBadge(
                text = "Safe",
                tone = RxStatusTone.SUCCESS,
                icon = Icons.Rounded.Check
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = ext.inkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Inside-View Bottom Sheet for a tapped generic regimen:
 * Owns full Safety Conflict details, 1-tap Safe Swap alternatives, "Prescribe by Generic",
 * and resolved Indian Market Brands from the 246k+ offline catalog.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GenericBrandsBottomSheet(
    generic: SuggestedGeneric,
    resolution: GenericBrandResolution?,
    isLoading: Boolean,
    addedBrandIds: Set<Long>,
    isGenericAdded: Boolean,
    onAddGeneric: () -> Unit,
    onAddBrand: (Drug) -> Unit,
    onOpenBrandDetail: (Drug) -> Unit,
    onDismiss: () -> Unit,
    safetyEvaluation: GenericSafetyEvaluation? = null,
    onSwapToSafeGeneric: ((SuggestedGeneric) -> Unit)? = null,
    janAushadhiMatches: List<JanAushadhiItem> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = RxTheme.extended
    val brands = remember(resolution) {
        resolution?.brands.orEmpty().filterNot { it.isDiscontinued }
    }
    val isContraindicated = safetyEvaluation?.severity == SafetySeverity.CONTRAINDICATION

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RxCorners.Sheet,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .heightIn(max = 600.dp)
        ) {
            // Sheet Header + Prescribe by Generic CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = generic.genericName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (generic.dosageNote.isNotBlank()) {
                        Text(
                            text = generic.dosageNote,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = ext.inkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onAddGeneric,
                    shape = RxCorners.SmallControl,
                    color = if (isGenericAdded) ext.verifiedMint else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isGenericAdded) {
                            ext.verifiedGreen.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .testTag("add_generic_rx_${generic.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isGenericAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (isGenericAdded) ext.verifiedGreen else ext.inkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(
                                if (isGenericAdded) R.string.brands_sheet_in_draft else R.string.brands_sheet_add_draft
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isGenericAdded) ext.verifiedGreen else ext.inkSecondary
                        )
                    }
                }
            }

            // Full Safety Conflict Explanation & 1-Tap Safe Swap Panel (Inside View!)
            if (safetyEvaluation != null) {
                Surface(
                    shape = RxCorners.Input,
                    color = if (isContraindicated) ext.dangerTint else ext.amberContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isContraindicated) ext.emergencyBorder else ext.warningBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(RxSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = "Clinical Safety Conflict",
                                tint = if (isContraindicated) MaterialTheme.colorScheme.error else ext.amberAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isContraindicated) "Contraindicated for Active Patient" else "Clinical Caution",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isContraindicated) MaterialTheme.colorScheme.error else ext.amberAccent
                            )
                        }
                        Text(
                            text = safetyEvaluation.conflicts.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (safetyEvaluation.recommendedSafeAlternatives.isNotEmpty() && onSwapToSafeGeneric != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                safetyEvaluation.recommendedSafeAlternatives.forEach { safeAlt ->
                                    Surface(
                                        onClick = { onSwapToSafeGeneric(safeAlt) },
                                        shape = RxCorners.SmallControl,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(34.dp)
                                            .testTag("swap_safe_generic_${generic.id}_to_${safeAlt.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Swap to ${safeAlt.genericName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Brand count header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isLoading) "Searching Indian brands…" else "${brands.size} Indian brands",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.inkSecondary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            } else if (brands.isEmpty() && janAushadhiMatches.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No matching brands in current catalog",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.clinical_empty_brands_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    if (janAushadhiMatches.isNotEmpty()) {
                        item(key = "jan_aushadhi_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PMBJP Jan Aushadhi",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ext.verifiedGreen
                                )
                                Text(
                                    text = "${janAushadhiMatches.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ext.inkMuted
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        items(
                            items = janAushadhiMatches,
                            key = { "sheet_ja_${it.drugCode}" }
                        ) { jaItem ->
                            val previewDrug = jaItem.toPreviewDrug()
                            val isAdded = previewDrug.id in addedBrandIds
                            UnifiedJanAushadhiRow(
                                item = jaItem,
                                isAddedToDraft = isAdded,
                                onQuietAddToDraft = { onAddBrand(previewDrug) }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = RxSpacing.lg),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                    if (brands.isEmpty()) {
                        item(key = "no_commercial_brands_note") {
                            Text(
                                text = "No commercial brands matched in current filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.inkMuted,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    } else {
                        items(
                            items = brands,
                            key = { "sheet_brand_${it.id}" }
                        ) { drug ->
                            val isAdded = drug.id in addedBrandIds
                            val brandMeta = listOf(drug.manufacturerName, drug.packSizeLabel)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            UnifiedDrugRow(
                                drug = drug,
                                onClick = { onOpenBrandDetail(drug) },
                                testTag = "resolved_brand_${drug.id}",
                                subtitleOverride = brandMeta,
                                showUnitPrice = true,
                                isAddedToDraft = isAdded,
                                onQuietAddToDraft = { onAddBrand(drug) },
                                addActionTestTag = "add_brand_rx_${drug.id}"
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = RxSpacing.lg),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
