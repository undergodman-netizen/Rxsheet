package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.engine.DosingQuantityCalculator
import com.example.ui.designsystem.RxChip
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

/**
 * Inside-View Bottom Sheet for editing an Active Prescription Item.
 * Strictly theme-aware (Light & Dark Bright Neo-Glass tokens), >= 48dp accessible targets,
 * live formatted Rx preview, 1-tap dose/frequency/timing/duration chips, brand swap, and removal.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditRxItemBottomSheet(
    item: PrescriptionItem,
    onUpdate: (PrescriptionItem) -> Unit,
    onRequestBrandSwap: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    val fullTitle = remember(item.formulation, item.route, item.brandName, item.doseStrength) {
        DosingQuantityCalculator.formatFormulationAndBrand(
            formulation = item.formulation,
            route = item.route,
            brandName = item.brandName,
            doseStrength = item.doseStrength
        )
    }
    val liveBadge = remember(item) {
        DosingQuantityCalculator.formatCompactRxBadge(item)
    }

    var doseText by remember(item.id, item.doseStrength) { mutableStateOf(item.doseStrength) }
    var frequencyText by remember(item.id, item.frequency, item.indianShorthand) {
        mutableStateOf(
            when {
                item.frequency.contains("1-1-1", true) ||
                    item.frequency.contains("TDS", true) ||
                    item.indianShorthand.contains("TDS", true) -> "TDS"
                item.frequency.contains("1-0-1", true) ||
                    item.frequency.contains("BD", true) ||
                    item.indianShorthand.contains("BD", true) -> "BD"
                item.frequency.contains("0-0-1", true) ||
                    item.frequency.contains("HS", true) ||
                    item.indianShorthand.contains("HS", true) -> "HS"
                item.frequency.contains("SOS", true) ||
                    item.indianShorthand.contains("SOS", true) -> "SOS"
                else -> "OD"
            }
        )
    }
    var mealTimingText by remember(item.id, item.instructions, item.timingCode) {
        mutableStateOf(
            when {
                item.instructions.contains("before", true) || item.timingCode.contains("BF", true) -> "Before Food (BF)"
                item.instructions.contains("with food", true) || item.instructions.contains("with meal", true) -> "With Food"
                else -> "After Food (AF)"
            }
        )
    }
    var durationText by remember(item.id, item.duration) { mutableStateOf(item.duration) }
    var instructionsText by remember(item.id, item.instructions) { mutableStateOf(item.instructions) }

    val dosePresets = remember { listOf("1 tab", "½ tab", "2 tabs") }
    val frequencyPresets = remember { listOf("OD", "BD", "TDS", "HS", "SOS") }
    val mealTimingPresets = remember { listOf("Before Food (BF)", "After Food (AF)", "With Food") }
    val durationPresets = remember { listOf("3 days", "5 days", "7 days", "14 days", "30 days") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surface,
        shape = RxCorners.Sheet,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
        ) {
            // Fixed Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = fullTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleText = buildList {
                        add(item.genericName)
                        if (!item.mrpFormatted.isNullOrBlank() && item.mrpFormatted != "N/A") {
                            add(item.mrpFormatted.orEmpty())
                        }
                    }.joinToString(" · ")
                    if (subtitleText.isNotBlank()) {
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        RxStatusBadge(
                            text = liveBadge,
                            tone = RxStatusTone.PRIMARY,
                            monospace = true
                        )
                        if (item.hasUnverifiedPlaceholders) {
                            RxStatusBadge(
                                text = "Verify dose",
                                tone = RxStatusTone.WARNING,
                                icon = Icons.Rounded.Warning
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Scrollable Middle Content Area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("edit_rx_item_sheet"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (item.clinicalRationale.isNotBlank()) {
                    RxGlassCard(
                        containerColor = colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = item.clinicalRationale,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkSecondary
                        )
                    }
                }

                // 1. Dose / Quantity
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Dose / Quantity",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.inkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dosePresets.forEach { preset ->
                            RxChip(
                                label = preset,
                                selected = doseText.equals(preset, ignoreCase = true),
                                onClick = {
                                    doseText = preset
                                    onUpdate(item.copy(doseStrength = preset))
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = doseText,
                        onValueChange = {
                            doseText = it
                            onUpdate(item.copy(doseStrength = it))
                        },
                        label = { Text("Custom Dose / Strength") },
                        singleLine = true,
                        shape = RxCorners.Input,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2. Frequency (OD, BD, TDS, HS, SOS)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Frequency",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.inkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        frequencyPresets.forEach { freq ->
                            RxChip(
                                label = freq,
                                selected = frequencyText.equals(freq, ignoreCase = true),
                                onClick = {
                                    frequencyText = freq
                                    onUpdate(DosingQuantityCalculator.applySchedulePattern(item, freq))
                                }
                            )
                        }
                    }
                }

                // 3. Meal Timing (Before Food (BF), After Food (AF), With Food)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Meal Timing",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.inkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        mealTimingPresets.forEach { timing ->
                            RxChip(
                                label = timing,
                                selected = mealTimingText.equals(timing, ignoreCase = true),
                                onClick = {
                                    mealTimingText = timing
                                    val updated = when {
                                        timing.contains("BF", true) ->
                                            DosingQuantityCalculator.applyTimingCode(item, "BF")
                                        timing.contains("With Food", true) ->
                                            DosingQuantityCalculator.applyTimingCode(item, "AF")
                                                .copy(instructions = "With food")
                                        else ->
                                            DosingQuantityCalculator.applyTimingCode(item, "AF")
                                    }
                                    instructionsText = updated.instructions
                                    onUpdate(updated)
                                }
                            )
                        }
                    }
                }

                // 4. Duration
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Duration",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.inkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val activeDays = DosingQuantityCalculator.parseDurationDays(durationText)
                        durationPresets.forEach { durLabel ->
                            val dDays = DosingQuantityCalculator.parseDurationDays(durLabel)
                            RxChip(
                                label = durLabel,
                                selected = activeDays == dDays,
                                onClick = {
                                    durationText = durLabel
                                    onUpdate(DosingQuantityCalculator.applyDurationDays(item, dDays))
                                }
                            )
                        }
                    }
                }

                // 5. Clinical Advice / Instructions Field
                OutlinedTextField(
                    value = instructionsText,
                    onValueChange = {
                        instructionsText = it
                        onUpdate(item.copy(instructions = it))
                    },
                    label = { Text("Clinical Advice / Instructions") },
                    singleLine = true,
                    shape = RxCorners.Input,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Pinned Bottom Action Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onRequestBrandSwap,
                        shape = RxCorners.Input,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_sheet_swap_brand_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_swap_brand),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onRemove()
                            onDismiss()
                        },
                        shape = RxCorners.Input,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colorScheme.error
                        ),
                        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("remove_rx_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_remove_item),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remove", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RxCorners.Input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
