package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.clinical.engine.PediatricDoseCalculator
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.state.ClinicalToolsAction
import com.example.ui.state.ClinicalToolsUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme
import java.util.Locale

@Composable
fun PediatricDoseCalcWorkspace(
    uiState: ClinicalToolsUiState,
    onAction: (ClinicalToolsAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val haptics = LocalHapticFeedback.current
    val toastController = LocalToastController.current
    val calculation = uiState.doseCalculation
    val selectedPreset = uiState.selectedPreset
    val quickWeights = remember { listOf("6", "10", "14", "18", "24", "30") }
    val parsedWeightKg = uiState.weightKgInput.trim().toDoubleOrNull()
    val weightOutOfPediatricRange = parsedWeightKg == null || parsedWeightKg < 2.0 || parsedWeightKg > 60.0

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.primary
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("pediatric_dose_calc_workspace")
    ) {
        // Standardized 52dp single-row Top Bar
        CompactWorkspaceTopBar(
            title = "Dose Calculator",
            onBack = onBack,
            backTestTag = "dose_calc_back_button",
            actions = {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAction(ClinicalToolsAction.AddCalculatedDoseToActiveRx)
                        toastController.show(
                            title = "${selectedPreset.name} Syrup added",
                            subtitle = "${String.format(Locale.US, "%.1f mL", calculation.singleDoseMl)} appended to active Rx",
                            tone = ToastTone.SUCCESS
                        )
                        onBack()
                    },
                    enabled = parsedWeightKg != null && parsedWeightKg > 0.0,
                    shape = RxCorners.SmallControl,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 38.dp)
                        .testTag("add_calculated_dose_to_rx_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = "+ Rx (${String.format(Locale.US, "%.1f mL", calculation.singleDoseMl)})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Patient Weight Input + Quick Weight Presets
            item(key = "weight_input") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Child weight (kg)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = uiState.weightKgInput,
                        onValueChange = { onAction(ClinicalToolsAction.WeightInputChanged(it)) },
                        placeholder = { Text("Enter weight in kg") },
                        suffix = {
                            Text(
                                text = "kg",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = ext.inkMuted
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RxCorners.Input,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("child_weight_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickWeights, key = { "wt_$it" }) { wt ->
                            CompactFilterPill(
                                label = "$wt kg",
                                selected = uiState.weightKgInput.trim() == wt,
                                onClick = { onAction(ClinicalToolsAction.WeightInputChanged(wt)) }
                            )
                        }
                    }
                }
            }

            // Drug Presets
            item(key = "drug_presets") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pediatric medication",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PediatricDoseCalculator.PRESETS, key = { it.name }) { preset ->
                            FilterChip(
                                selected = selectedPreset.name == preset.name,
                                onClick = { onAction(ClinicalToolsAction.SelectPediatricPreset(preset)) },
                                colors = chipColors,
                                label = { Text(preset.name) }
                            )
                        }
                    }
                }
            }

            // Suspension Strength Selector
            item(key = "suspension_strength") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Syrup or suspension strength",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectedPreset.availableStrengthsMgPer5Ml, key = { it }) { strength ->
                            FilterChip(
                                selected = uiState.selectedStrengthMgPer5Ml == strength,
                                onClick = { onAction(ClinicalToolsAction.SelectSuspensionStrength(strength)) },
                                colors = chipColors,
                                label = {
                                    Text(
                                        text = "${strength.toInt()} mg / 5 mL",
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Live Calculation Card (Clinical Paper + Cobalt Ink)
            item(key = "calculation_result") {
                Surface(
                    shape = RxCorners.Panel,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedPreset.genericName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = selectedPreset.defaultFrequency,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Single dose",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.inkMuted
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f mg", calculation.singleDoseMg),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Volume per dose",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.inkMuted
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f mL", calculation.singleDoseMl),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (weightOutOfPediatricRange) {
                            Surface(
                                shape = RxCorners.SmallControl,
                                color = ext.amberContainer,
                                border = BorderStroke(1.dp, ext.warningBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = ext.amberAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (parsedWeightKg == null) {
                                            "Enter a valid child weight (2–60 kg) or tap a quick weight pill above."
                                        } else {
                                            "Weight (${parsedWeightKg} kg) is outside typical pediatric range (2–60 kg); verify adult dosing cap."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RxCorners.SmallControl,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = calculation.directionsText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
