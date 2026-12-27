package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.ClinicalFormatters
import com.example.domain.format.PriceFormatter
import com.example.domain.model.Drug
import com.example.domain.model.JanAushadhiItem
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme
import java.util.Locale

/**
 * Single unified drug list row used consistently across:
 * 1. Formulary search results ([DrugListPane])
 * 2. Same-salt alternatives in drug detail ([DrugDetailPane])
 * 3. Disease -> Indian market brands bottom sheet ([GenericBrandsBottomSheet])
 */
@Composable
fun UnifiedDrugRow(
    drug: Drug,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "drug_row_${drug.id}",
    subtitleOverride: String? = null,
    highlightTokens: List<String> = emptyList(),
    isSelected: Boolean = false,
    referenceMrp: Double? = null,
    showPriceDelta: Boolean = false,
    showUnitPrice: Boolean = false,
    showReleaseBadge: Boolean = true,
    isAddedToDraft: Boolean = false,
    onQuietAddToDraft: (() -> Unit)? = null,
    addActionTestTag: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    val rowBackground = if (isSelected) ext.selectedSurface else colorScheme.surface
    val releaseInfo = remember(drug.name, drug.packSizeLabel, showReleaseBadge) {
        if (showReleaseBadge) {
            ClinicalDisplayFormatter.classifyReleaseCharacteristic(drug.name, drug.packSizeLabel)
        } else {
            null
        }
    }
    val isJanAushadhi = remember(drug.externalId, drug.manufacturerName, drug.sourceTag) {
        drug.sourceTag == Drug.SOURCE_JAN_AUSHADHI ||
            drug.externalId?.startsWith("pmbjp", ignoreCase = true) == true ||
            drug.manufacturerName.contains("jan aushadhi", ignoreCase = true) ||
            drug.manufacturerName.contains("pmbjp", ignoreCase = true)
    }

    val primaryColor = colorScheme.primary
    val nameText = remember(drug.name, highlightTokens, primaryColor) {
        buildHighlightedDrugText(drug.name, highlightTokens, primaryColor)
    }

    val resolvedSubtitle = remember(drug, subtitleOverride) {
        subtitleOverride ?: drug.composition.ifBlank {
            listOf(
                ClinicalDisplayFormatter.shortenManufacturer(drug.manufacturerName),
                ClinicalDisplayFormatter.shortenPackLabel(drug.packSizeLabel)
            ).filter { it.isNotBlank() }.joinToString(" · ")
        }
    }
    val subtitleText = remember(resolvedSubtitle, highlightTokens, primaryColor) {
        buildHighlightedDrugText(resolvedSubtitle, highlightTokens, primaryColor)
    }

    val savingsLabel = remember(drug.priceInr, referenceMrp, showPriceDelta) {
        if (showPriceDelta) {
            ClinicalFormatters.formatSavingsBadge(
                candidateMrp = drug.priceInr,
                referenceMrp = referenceMrp
            )
        } else {
            null
        }
    }
    val isCheaper = remember(drug.priceInr, referenceMrp) {
        drug.priceInr != null && referenceMrp != null && drug.priceInr!! < referenceMrp
    }
    val unitPriceLabel = remember(drug.priceInr, drug.packSizeLabel, showUnitPrice) {
        if (showUnitPrice) {
            ClinicalFormatters.formatUnitPrice(drug.priceInr, drug.packSizeLabel)
        } else {
            null
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBackground)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .heightIn(min = 60.dp)
                    .background(colorScheme.primary)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = if (isSelected) 13.dp else RxSpacing.lg,
                    end = if (onQuietAddToDraft != null) RxSpacing.xs else RxSpacing.lg,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Line 1: Brand name + crisp right-aligned MRP
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = nameText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )

                Text(
                    text = PriceFormatter.formatInr(drug.priceInr),
                    style = RxMonoStyles.PriceRow.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                    maxLines = 1
                )
            }

            // Line 2: Composition / Maker · Pack + subtle metadata badge or delta
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = ext.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                when {
                    savingsLabel != null -> RxStatusBadge(
                        text = savingsLabel,
                        containerColor = if (isCheaper) ext.verifiedMint else colorScheme.surfaceVariant,
                        contentColor = if (isCheaper) ext.verifiedGreen else ext.inkSecondary,
                        monospace = true
                    )

                    isJanAushadhi -> RxStatusBadge(
                        text = "Jan Aushadhi",
                        containerColor = ext.successContainer,
                        contentColor = ext.successContent,
                        borderColor = ext.successBorder
                    )

                    releaseInfo?.shortBadge != null -> RxStatusBadge(
                        text = releaseInfo.shortBadge!!,
                        containerColor = ext.warningContainer,
                        contentColor = ext.warningContent,
                        borderColor = ext.warningBorder
                    )

                    unitPriceLabel != null -> Text(
                        text = unitPriceLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp
                        ),
                        color = ext.inkMuted,
                        maxLines = 1
                    )
                }
            }
        }

        if (onQuietAddToDraft != null) {
            QuietDraftActionIcon(
                isAdded = isAddedToDraft,
                onClick = onQuietAddToDraft,
                testTag = addActionTestTag
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
    }
}

/**
 * Matching PMBJP Jan Aushadhi row built with the exact same calm visual rhythm as [UnifiedDrugRow].
 */
@Composable
fun UnifiedJanAushadhiRow(
    item: JanAushadhiItem,
    isAddedToDraft: Boolean,
    onQuietAddToDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    val metaText = remember(item.drugCode, item.unitSize) {
        listOf("PMBJP ${item.drugCode}", item.unitSize)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surface)
            .padding(start = RxSpacing.lg, end = 6.dp, top = 11.dp, bottom = 11.dp)
            .testTag("resolved_ja_${item.drugCode}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.genericName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        lineHeight = 19.sp
                    ),
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                )
                if (item.mrp > 0.0) {
                    Text(
                        text = ClinicalFormatters.formatRupeeMrp(item.mrp),
                        style = RxMonoStyles.PriceRow.copy(fontWeight = FontWeight.Bold),
                        color = ext.verifiedGreen,
                        maxLines = 1
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = ext.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                RxStatusBadge(
                    text = "Jan Aushadhi",
                    containerColor = ext.successContainer,
                    contentColor = ext.successContent,
                    borderColor = ext.successBorder
                )
            }
        }

        QuietDraftActionIcon(
            isAdded = isAddedToDraft,
            onClick = onQuietAddToDraft,
            testTag = "add_ja_rx_${item.drugCode}"
        )
    }
}

@Composable
private fun QuietDraftActionIcon(
    isAdded: Boolean,
    onClick: () -> Unit,
    testTag: String?
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(if (!testTag.isNullOrBlank()) Modifier.testTag(testTag) else Modifier)
    ) {
        Surface(
            shape = CircleShape,
            color = if (isAdded) ext.verifiedMint else Color.Transparent,
            border = BorderStroke(
                width = 1.dp,
                color = if (isAdded) ext.verifiedGreen.copy(alpha = 0.5f) else colorScheme.outlineVariant
            ),
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = stringResource(
                        if (isAdded) R.string.rx_pad_cd_added else R.string.rx_pad_cd_add
                    ),
                    tint = if (isAdded) ext.verifiedGreen else ext.inkMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

fun buildHighlightedDrugText(
    text: String,
    tokens: List<String>,
    highlightColor: Color
): AnnotatedString = buildAnnotatedString {
    append(text)
    if (tokens.isEmpty() || text.isEmpty()) return@buildAnnotatedString
    val lower = text.lowercase(Locale.ROOT)
    for (token in tokens) {
        if (token.length < 2) continue
        var startIdx = lower.indexOf(token)
        while (startIdx >= 0) {
            val endIdx = (startIdx + token.length).coerceAtMost(text.length)
            addStyle(
                style = SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.SemiBold
                ),
                start = startIdx,
                end = endIdx
            )
            startIdx = lower.indexOf(token, startIndex = endIdx)
        }
    }
}
