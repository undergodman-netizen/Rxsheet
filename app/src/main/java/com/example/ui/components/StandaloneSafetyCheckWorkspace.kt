package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.clinical.SafetyAlert
import com.example.domain.clinical.SafetySeverity
import com.example.domain.format.PriceFormatter
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.state.ClinicalToolsAction
import com.example.ui.state.ClinicalToolsUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StandaloneSafetyCheckWorkspace(
    uiState: ClinicalToolsUiState,
    onAction: (ClinicalToolsAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val haptics = LocalHapticFeedback.current
    val patientContext = uiState.patientContext
    val sandboxItems = uiState.sandboxItems
    val safetyAlerts = uiState.sandboxAlerts
    val prescriptionDraft = uiState.activePrescriptionDraft

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.primary
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("standalone_safety_check_workspace")
    ) {
        // Standardized 52dp single-row Top Bar
        CompactWorkspaceTopBar(
            title = "Safety Check",
            onBack = onBack,
            backTestTag = "safety_check_back_button",
            titleBadge = if (safetyAlerts.isNotEmpty()) {
                {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.dangerTint
                    ) {
                        Text(
                            text = "${safetyAlerts.size} ${if (safetyAlerts.size == 1) "alert" else "alerts"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            } else null,
            actions = {
                if (prescriptionDraft != null && prescriptionDraft.items.isNotEmpty()) {
                    TextButton(
                        onClick = { onAction(ClinicalToolsAction.SyncSandboxFromActiveDraft) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("import_active_rx_safety_button")
                    ) {
                        Text("Import Rx", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (sandboxItems.isNotEmpty()) {
                    TextButton(
                        onClick = { onAction(ClinicalToolsAction.ClearSandbox) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.inkSecondary
                        )
                    }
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
            // Patient Risk Flags & Comorbidities — chunked into Physiological vs Comorbidities (Rule 8)
            item(key = "safety_patient_flags") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Physiological factors",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = patientContext.isPregnant,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAction(
                                    ClinicalToolsAction.UpdatePatientContext(
                                        patientContext.copy(isPregnant = !patientContext.isPregnant)
                                    )
                                )
                            },
                            colors = chipColors,
                            label = { Text("Pregnant") }
                        )
                        FilterChip(
                            selected = patientContext.hasRenalImpairment,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAction(
                                    ClinicalToolsAction.UpdatePatientContext(
                                        patientContext.copy(hasRenalImpairment = !patientContext.hasRenalImpairment)
                                    )
                                )
                            },
                            colors = chipColors,
                            label = { Text("CKD / Renal") }
                        )
                        FilterChip(
                            selected = patientContext.isPediatric,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAction(
                                    ClinicalToolsAction.UpdatePatientContext(
                                        patientContext.copy(ageYears = if (patientContext.isPediatric) null else 6)
                                    )
                                )
                            },
                            colors = chipColors,
                            label = { Text("Pediatric (<12y)") }
                        )
                    }

                    Text(
                        text = "Comorbidities",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ComorbidityToggleChip(
                            label = "Peptic Ulcer",
                            matchToken = "Peptic",
                            canonicalName = "Peptic Ulcer",
                            currentList = patientContext.chronicComorbidities,
                            onUpdated = { updated ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAction(
                                    ClinicalToolsAction.UpdatePatientContext(
                                        patientContext.copy(chronicComorbidities = updated)
                                    )
                                )
                            }
                        )
                        ComorbidityToggleChip(
                            label = "Asthma / COPD",
                            matchToken = "Asthma",
                            canonicalName = "Bronchial Asthma",
                            currentList = patientContext.chronicComorbidities,
                            onUpdated = { updated ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAction(
                                    ClinicalToolsAction.UpdatePatientContext(
                                        patientContext.copy(chronicComorbidities = updated)
                                    )
                                )
                            }
                        )
                        ComorbidityToggleChip(
                            label = "G6PD Deficiency",
                            matchToken = "G6PD",
                            canonicalName = "G6PD Deficiency",
                            currentList = patientContext.chronicComorbidities,
                            onUpdated = { updated ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAction(
                                    ClinicalToolsAction.UpdatePatientContext(
                                        patientContext.copy(chronicComorbidities = updated)
                                    )
                                )
                            }
                        )
                    }
                }
            }

            // Quick Add Drug Search in Sandbox (Rule 11: Unified RxSearchBar)
            item(key = "safety_drug_search") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Add medicine to check",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    RxSearchBar(
                        value = uiState.safetyDrugQuery,
                        onValueChange = { onAction(ClinicalToolsAction.SafetySearchQueryChanged(it)) },
                        placeholder = "Search brand or salt (Paracetamol, Amoxycillin)…",
                        inputTestTag = "safety_drug_search_input",
                        clearButtonTestTag = "safety_drug_search_clear"
                    )

                    if (uiState.safetyDrugQuery.isNotBlank() && uiState.safetyDrugResults.isEmpty()) {
                        Surface(
                            shape = RxCorners.Input,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "No matching brands for \"${uiState.safetyDrugQuery}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.inkSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onAction(ClinicalToolsAction.SafetySearchQueryChanged("")) }) {
                                    Text("Clear")
                                }
                            }
                        }
                    }

                    val activeSafetyResults = remember(uiState.safetyDrugResults) {
                        uiState.safetyDrugResults.filterNot { it.isDiscontinued }
                    }
                    if (activeSafetyResults.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeSafetyResults.take(6).forEach { drug ->
                                val priceFormatted = PriceFormatter.formatInr(drug.priceInr)
                                Surface(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onAction(ClinicalToolsAction.AddDrugToSandbox(drug))
                                    },
                                    shape = RxCorners.Panel,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = drug.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = drug.composition,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.inkSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Text(
                                                    text = priceFormatted,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = ext.inkMuted
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Add",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(start = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sandbox Items Section
            item(key = "safety_sandbox_items") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Active regimen",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${sandboxItems.size} ${if (sandboxItems.size == 1) "drug" else "drugs"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = ext.inkMuted
                        )
                    }
                    if (sandboxItems.isEmpty()) {
                        Surface(
                            shape = RxCorners.Panel,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Search and add medicines above, or tap Import Rx to screen your active prescription.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.inkSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            sandboxItems.forEach { item ->
                                Surface(
                                    shape = RxCorners.Panel,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.brandName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.composition.isNotBlank()) {
                                                Text(
                                                    text = item.composition,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.inkSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = listOf(item.doseStrength, item.frequency)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" "),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = ext.inkMuted
                                            )
                                        }
                                        IconButton(
                                            onClick = { onAction(ClinicalToolsAction.RemoveDrugFromSandbox(item.id)) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Clear,
                                                contentDescription = "Remove drug",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Safety Evaluation Results
            item(key = "safety_evaluation_results") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Interaction & contraindication check",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (safetyAlerts.isEmpty()) {
                        Surface(
                            shape = RxCorners.Panel,
                            color = ext.successContainer,
                            border = BorderStroke(1.dp, ext.successContent.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = ext.successContent
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "No safety conflicts detected",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ext.successContent
                                    )
                                    Text(
                                        text = "Current regimen passes screening for the selected patient flags.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.successContent.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            safetyAlerts.forEach { alert ->
                                SafetyAlertCard(alert = alert)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComorbidityToggleChip(
    label: String,
    matchToken: String,
    canonicalName: String,
    currentList: List<String>,
    onUpdated: (List<String>) -> Unit
) {
    val isSelected = currentList.any { it.contains(matchToken, ignoreCase = true) }
    FilterChip(
        selected = isSelected,
        onClick = {
            val next = if (isSelected) {
                currentList.filterNot { it.contains(matchToken, ignoreCase = true) }
            } else {
                currentList + canonicalName
            }
            onUpdated(next)
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.primary
        ),
        label = { Text(label) }
    )
}

@Composable
fun SafetyAlertCard(alert: SafetyAlert) {
    val ext = RxTheme.extended
    val containerColor = when (alert.severity) {
        SafetySeverity.CONTRAINDICATION -> ext.emergencyContainer
        SafetySeverity.WARNING -> ext.amberContainer
        SafetySeverity.CAUTION -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when (alert.severity) {
        SafetySeverity.CONTRAINDICATION -> MaterialTheme.colorScheme.error
        SafetySeverity.WARNING -> ext.amberAccent
        SafetySeverity.CAUTION -> MaterialTheme.colorScheme.onSurface
    }
    val icon = when (alert.severity) {
        SafetySeverity.CONTRAINDICATION -> Icons.Rounded.Warning
        SafetySeverity.WARNING -> Icons.Rounded.Warning
        SafetySeverity.CAUTION -> Icons.Rounded.Info
    }

    Surface(
        shape = RxCorners.Panel,
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = alert.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (alert.offendingDrugs.isNotEmpty()) {
                    Text(
                        text = "Involved: ${alert.offendingDrugs.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = contentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
