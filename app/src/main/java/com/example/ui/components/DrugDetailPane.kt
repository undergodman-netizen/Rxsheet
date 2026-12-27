package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.format.AlternativeComparisonResult
import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.ClinicalFormatters
import com.example.domain.format.ReleaseCharacteristic
import com.example.domain.model.Drug
import com.example.domain.model.DrugClinicalIndication
import com.example.ui.designsystem.RxShimmerSkeletonList
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

private data class ClassifiedAlternative(
    val drug: Drug,
    val comparison: AlternativeComparisonResult
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrugDetailPane(
    drug: Drug?,
    alternatives: List<Drug>,
    isLoadingAlternatives: Boolean,
    clinicalIndications: List<DrugClinicalIndication> = emptyList(),
    onOpenClinicalIndication: ((DrugClinicalIndication) -> Unit)? = null,
    onSelectAlternative: (Drug) -> Unit,
    onPivotToSaltSearch: (String) -> Unit,
    onPivotToManufacturerSearch: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    onAddToActivePrescription: ((Drug) -> Unit)? = null,
    isAddedToActivePrescription: Boolean = false,
    rxItemCount: Int = 0,
    onOpenActiveRx: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val haptics = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    var copiedComposition by remember(drug?.id) { mutableStateOf(false) }

    if (drug == null) {
        EmptyDetailPlaceholder(modifier = modifier)
        return
    }

    val formInfo = remember(drug.name, drug.packSizeLabel) {
        ClinicalDisplayFormatter.classifyDosageForm(drug.name, drug.packSizeLabel)
    }
    val releaseInfo = remember(drug.name, drug.packSizeLabel) {
        ClinicalDisplayFormatter.classifyReleaseCharacteristic(drug.name, drug.packSizeLabel)
    }

    val activeAlternatives = remember(alternatives) {
        alternatives.filterNot { it.isDiscontinued }
    }

    val (equivalentAlternatives, nonInterchangeableAlternatives) = remember(drug, activeAlternatives) {
        val classified = activeAlternatives.map { candidate ->
            ClassifiedAlternative(
                drug = candidate,
                comparison = ClinicalDisplayFormatter.classifyAlternativeEquivalence(drug, candidate)
            )
        }
        classified.partition { it.comparison.isDirectlyInterchangeable }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surface)
            .testTag("drug_detail_pane")
    ) {
        CompactWorkspaceTopBar(
            title = drug.medName,
            onBack = onBack,
            backTestTag = "detail_back_button",
            backContentDescription = stringResource(R.string.cd_navigate_back),
            actions = {
                if (rxItemCount > 0 && onOpenActiveRx != null) {
                    QuietRxIconButton(
                        rxItemCount = rxItemCount,
                        onClick = onOpenActiveRx,
                        showWhenEmpty = false,
                        testTag = "detail_quiet_rx_button"
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colorScheme.surface),
            contentPadding = PaddingValues(bottom = RxSpacing.xxl)
        ) {
            item(key = "hero_block") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = drug.medName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = drug.composition,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    clipboardManager.setText(
                                        AnnotatedString("${drug.medName} — ${drug.composition} (${ClinicalFormatters.formatRupeeMrp(drug.mrp)})")
                                    )
                                    copiedComposition = true
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                if (copiedComposition) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = ext.verifiedGreen,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = if (copiedComposition) "Copied" else "Copy",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (copiedComposition) ext.verifiedGreen else colorScheme.primary
                                )
                            }
                            if (onAddToActivePrescription != null) {
                                TextButton(
                                    onClick = {
                                        if (isAddedToActivePrescription && onOpenActiveRx != null) {
                                            onOpenActiveRx()
                                        } else {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onAddToActivePrescription(drug)
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("detail_add_to_rx_button")
                                ) {
                                    Text(
                                        text = if (isAddedToActivePrescription) {
                                            stringResource(R.string.brands_sheet_in_draft)
                                        } else {
                                            "+ Draft"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isAddedToActivePrescription) ext.verifiedGreen else ext.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RxStatusBadge(
                            text = "${formInfo.shortLabel} · ${formInfo.routeLabel}",
                            containerColor = colorScheme.surfaceContainerHigh,
                            contentColor = colorScheme.onSurfaceVariant
                        )
                        if (releaseInfo.characteristic != ReleaseCharacteristic.STANDARD_IMMEDIATE) {
                            RxStatusBadge(
                                text = releaseInfo.displayLabel,
                                containerColor = ext.warningContainer,
                                contentColor = ext.warningContent,
                                borderColor = ext.warningBorder
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = ClinicalFormatters.formatRupeeMrp(drug.mrp),
                                style = RxMonoStyles.PriceHero,
                                color = colorScheme.onSurface
                            )
                            ClinicalFormatters.formatUnitPrice(drug.mrp, drug.packSize)?.let { perUnit ->
                                Text(
                                    text = perUnit,
                                    style = RxMonoStyles.Telemetry,
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = drug.packSize,
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = colorScheme.outlineVariant)
            }

            item(key = "composition_section") {
                SectionStripHeader(title = "Composition")
                drug.compositionParts.forEachIndexed { index, part ->
                    val saltToken = remember(part) {
                        part.saltName.ifBlank { part.raw.substringBefore("(").trim() }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onPivotToSaltSearch(saltToken) }
                            .padding(horizontal = RxSpacing.lg, vertical = 10.dp)
                            .testTag("salt_pivot_$index"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = part.raw,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = ext.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (index < drug.compositionParts.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = RxSpacing.lg),
                            thickness = 0.5.dp,
                            color = colorScheme.outlineVariant
                        )
                    }
                }
                HorizontalDivider(color = colorScheme.outlineVariant)
            }

            item(key = "manufacturer_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable { onPivotToManufacturerSearch(drug.manufacturer) }
                        .padding(horizontal = RxSpacing.lg, vertical = 12.dp)
                        .testTag("manufacturer_pivot_card"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Manufacturer",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted
                        )
                        Text(
                            text = drug.manufacturer,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colorScheme.onSurface
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = ext.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                HorizontalDivider(color = colorScheme.outlineVariant)
            }

            if (clinicalIndications.isNotEmpty()) {
                item(key = "indications_header") {
                    SectionStripHeader(title = "Clinical Indications")
                }
                items(
                    items = clinicalIndications,
                    key = { "ind_${it.conditionId}_${it.opdTemplateId ?: 0L}_${it.conditionName}" }
                ) { ind ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = onOpenClinicalIndication != null) {
                                onOpenClinicalIndication?.invoke(ind)
                            }
                            .padding(horizontal = RxSpacing.lg, vertical = 12.dp)
                            .testTag("open_indication_protocol_${ind.conditionId}_${ind.opdTemplateId ?: 0L}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = ind.conditionName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (ind.dosageNote.isNotBlank()) {
                                Text(
                                    text = ind.dosageNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ext.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (onOpenClinicalIndication != null) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open protocol",
                                tint = ext.inkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = RxSpacing.lg),
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant
                    )
                }
                item(key = "indications_footer_divider") {
                    HorizontalDivider(color = colorScheme.outlineVariant)
                }
            }

            item(key = "alternatives_header") {
                SectionStripHeader(
                    title = "Alternatives",
                    trailing = if (equivalentAlternatives.isNotEmpty()) "${equivalentAlternatives.size} exact" else null
                )
            }

            if (isLoadingAlternatives) {
                item(key = "alternatives_loading") {
                    RxShimmerSkeletonList(rowCount = 3)
                }
            } else if (activeAlternatives.isEmpty()) {
                item(key = "alternatives_empty") {
                    Text(
                        text = stringResource(R.string.detail_no_alternatives),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.inkMuted,
                        modifier = Modifier.padding(horizontal = RxSpacing.lg, vertical = RxSpacing.md)
                    )
                }
            } else {
                items(
                    items = equivalentAlternatives,
                    key = { "alt_eq_${it.drug.id}" }
                ) { entry ->
                    AlternativeBrandRow(
                        alternative = entry.drug,
                        comparison = entry.comparison,
                        referenceMrp = drug.mrp,
                        onClick = { onSelectAlternative(entry.drug) }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = RxSpacing.lg),
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant
                    )
                }

                if (nonInterchangeableAlternatives.isNotEmpty()) {
                    item(key = "alt_diff_group_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ext.warningContainer)
                                .padding(horizontal = RxSpacing.lg, vertical = 8.dp)
                                .testTag("non_interchangeable_alternatives_header"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = ext.warningContent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Different form or release — verify before substituting",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.warningContent
                            )
                        }
                    }
                    items(
                        items = nonInterchangeableAlternatives,
                        key = { "alt_diff_${it.drug.id}" }
                    ) { entry ->
                        AlternativeBrandRow(
                            alternative = entry.drug,
                            comparison = entry.comparison,
                            referenceMrp = drug.mrp,
                            onClick = { onSelectAlternative(entry.drug) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = RxSpacing.lg),
                            thickness = 0.5.dp,
                            color = colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionStripHeader(
    title: String,
    trailing: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainerLow)
            .padding(horizontal = RxSpacing.lg, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colorScheme.onSurfaceVariant
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = RxMonoStyles.Telemetry,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AlternativeBrandRow(
    alternative: Drug,
    comparison: AlternativeComparisonResult,
    referenceMrp: Double?,
    onClick: () -> Unit
) {
    val subtitleText = remember(alternative.manufacturer, alternative.packSize, comparison) {
        if (!comparison.isDirectlyInterchangeable && !comparison.reasonBadge.isNullOrBlank()) {
            "${ClinicalDisplayFormatter.shortenManufacturer(alternative.manufacturer)} · ${comparison.reasonBadge}"
        } else {
            listOf(
                ClinicalDisplayFormatter.shortenManufacturer(alternative.manufacturer),
                ClinicalDisplayFormatter.shortenPackLabel(alternative.packSize)
            ).filter { it.isNotBlank() }.joinToString(" · ")
        }
    }

    UnifiedDrugRow(
        drug = alternative,
        onClick = onClick,
        testTag = "alternative_card_${alternative.id}",
        subtitleOverride = subtitleText,
        referenceMrp = referenceMrp,
        showPriceDelta = comparison.isDirectlyInterchangeable,
        showReleaseBadge = false
    )
}

@Composable
private fun EmptyDetailPlaceholder(modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surface)
            .padding(RxSpacing.xxxl)
            .testTag("empty_detail_placeholder"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_medication),
                contentDescription = null,
                tint = ext.inkMuted,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = stringResource(R.string.empty_detail_pane_title),
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}
