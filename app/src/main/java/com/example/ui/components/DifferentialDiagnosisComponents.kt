package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.clinical.DifferentialConfidenceTier
import com.example.domain.clinical.RankedDifferential
import com.example.domain.model.BodhiConditionMatch
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.theme.RxTheme

/**
 * Clean single-tap Differential Diagnosis card (<= 3 data points: Condition Name,
 * Confidence % / Matched Symptoms, Red-Flag indicator).
 * Tapping opens unified [DiseaseDetailPane] which owns Labs, Regimens & Build OPD Rx.
 */
@Composable
fun ExpandableDifferentialRow(
    differential: RankedDifferential,
    isFirst: Boolean = false,
    onOpenDetails: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onTreat: () -> Unit = onOpenDetails,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val condition = differential.condition

    val isUrgent = differential.redFlagTriggered ||
        condition.triageLevel.equals("EMERGENCY", ignoreCase = true)

    val confidenceColor = when (differential.confidenceTier) {
        DifferentialConfidenceTier.HIGH -> MaterialTheme.colorScheme.primary
        DifferentialConfidenceTier.MODERATE -> ext.amberAccent
        DifferentialConfidenceTier.POSSIBLE -> ext.inkMuted
    }
    val confidenceTone = when (differential.confidenceTier) {
        DifferentialConfidenceTier.HIGH -> RxStatusTone.PRIMARY
        DifferentialConfidenceTier.MODERATE -> RxStatusTone.WARNING
        DifferentialConfidenceTier.POSSIBLE -> RxStatusTone.NEUTRAL
    }

    val evidenceLine = buildString {
        if (differential.supportingSymptoms.isNotEmpty()) {
            append(differential.supportingSymptoms.take(3).joinToString(", "))
            if (differential.supportingSymptoms.size > 3) {
                append(" +${differential.supportingSymptoms.size - 3}")
            }
        } else {
            append("${condition.matchedSymptomCount} matched")
        }
        if (differential.strongPredictorSymptoms.isNotEmpty()) {
            append(" · Key clue")
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isFirst) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.18f)
                } else {
                    RxTheme.glass.cardSurface
                }
            )
            .clickable(onClick = onOpenDetails)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("condition_card_${condition.conditionId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isUrgent) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = "Urgent red flag",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = condition.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isFirst) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            RxStatusBadge(
                text = "${differential.confidencePercent}%",
                tone = confidenceTone,
                monospace = true
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ext.inkMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (differential.confidencePercent / 100f).coerceIn(0.08f, 1f))
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(confidenceColor)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = evidenceLine,
            style = MaterialTheme.typography.bodySmall,
            color = ext.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean single-tap Diagnosis Protocol row (<= 3 data points, zero secondary button clutter).
 * Tapping anywhere opens unified [DiseaseDetailPane].
 */
@Composable
fun DiagnosisProtocolRow(
    condition: BodhiConditionMatch,
    onOpenDetails: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onTreat: () -> Unit = onOpenDetails,
    modifier: Modifier = Modifier,
    showSpecialtyTag: Boolean = true,
    endExtraPadding: Dp = 0.dp
) {
    val ext = RxTheme.extended
    val isEmergency = condition.triageLevel.equals("EMERGENCY", ignoreCase = true)
    val isWorrisome = condition.triageLevel.contains("WORRISOME", ignoreCase = true)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .semantics(mergeDescendants = true) {}
            .padding(start = 16.dp, end = 12.dp + endExtraPadding, top = 13.dp, bottom = 13.dp)
            .testTag("diagnosis_protocol_card_${condition.conditionId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (isEmergency || isWorrisome) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (isEmergency) MaterialTheme.colorScheme.error else ext.amberAccent
                            )
                    )
                }
                Text(
                    text = condition.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            val subLine = buildList {
                if (showSpecialtyTag && condition.specialty.isNotBlank()) add(condition.specialty)
                if (condition.totalSymptomCount > 0) add("${condition.totalSymptomCount} sx")
                if (condition.loincLabs.isNotEmpty()) add("${condition.loincLabs.size} labs")
            }.joinToString(" · ")

            val secondaryText = subLine.ifBlank {
                condition.conditionSynonyms.take(2).joinToString(" · ")
            }

            if (secondaryText.isNotBlank()) {
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isEmergency) {
            RxStatusBadge(
                text = "Urgent",
                tone = RxStatusTone.ERROR,
                icon = Icons.Rounded.Warning
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = ext.inkMuted.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp)
        )
    }
}
