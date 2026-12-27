package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.format.PriceFormatter
import com.example.domain.model.BodhiDatasetType
import com.example.domain.model.BodhiGraphSummary
import com.example.domain.model.BodhiImportProgress
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

/**
 * Bundled Offline BODHI Pack + Custom SAF CSV importer sheet for Eka Care BODHI-S, BODHI-M,
 * and the International-to-Indian Synonym Bridge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodhiImportSheet(
    graphSummary: BodhiGraphSummary,
    importProgress: BodhiImportProgress,
    onReloadBundledPack: () -> Unit,
    onCancelSync: () -> Unit,
    onPickBodhiCsv: (BodhiDatasetType) -> Unit,
    onResetToSeed: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = RxTheme.extended
    val isRunning = importProgress is BodhiImportProgress.Running
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !isRunning }
    )
    var showConfirmResetDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!isRunning) onDismiss() },
        sheetState = sheetState,
        sheetMaxWidth = 540.dp,
        shape = RxCorners.Sheet,
        containerColor = colorScheme.surface,
        contentColor = colorScheme.onSurface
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
            Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.xs)) {
                Text(
                    text = stringResource(R.string.bodhi_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.bodhi_sheet_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )
            }

            // Current Graph Summary Sheet
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RxCorners.Panel,
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = RxSpacing.lg, vertical = RxSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(RxSpacing.xs)
                ) {
                    Text(
                        text = graphSummary.sourceName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "${PriceFormatter.formatCount(graphSummary.symptomCount)} symptoms · " +
                            "${PriceFormatter.formatCount(graphSummary.conditionCount)} conditions · " +
                            "${PriceFormatter.formatCount(graphSummary.genericMappingCount)} regimens · " +
                            "${PriceFormatter.formatCount(graphSummary.synonymCount)} synonyms",
                        style = RxMonoStyles.Telemetry,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            when (importProgress) {
                BodhiImportProgress.Idle -> {
                    DatasetImportActionButton(
                        title = stringResource(R.string.bodhi_reload_pack),
                        subtitle = stringResource(R.string.bodhi_reload_pack_subtitle),
                        iconRes = R.drawable.ic_restart_alt,
                        primary = true,
                        testTag = "reload_bodhi_pack_button",
                        onClick = onReloadBundledPack
                    )

                    EditorialHairlineDivider()

                    DatasetImportActionButton(
                        title = stringResource(R.string.bodhi_import_s),
                        subtitle = "Columns: symptom, condition/disease, optional weight & red_flags",
                        iconRes = R.drawable.ic_upload_file,
                        primary = false,
                        testTag = "import_bodhi_s_button",
                        onClick = { onPickBodhiCsv(BodhiDatasetType.BODHI_S) }
                    )

                    DatasetImportActionButton(
                        title = stringResource(R.string.bodhi_import_m),
                        subtitle = "Columns: condition/disease, generic/drug, optional therapy_line & dosage",
                        iconRes = R.drawable.ic_upload_file,
                        primary = false,
                        testTag = "import_bodhi_m_button",
                        onClick = { onPickBodhiCsv(BodhiDatasetType.BODHI_M) }
                    )

                    DatasetImportActionButton(
                        title = stringResource(R.string.bodhi_import_synonym),
                        subtitle = "Columns: international_name (e.g. Acetaminophen), indian_name (Paracetamol)",
                        iconRes = R.drawable.ic_upload_file,
                        primary = false,
                        testTag = "import_synonym_bridge_button",
                        onClick = { onPickBodhiCsv(BodhiDatasetType.SYNONYM_BRIDGE) }
                    )

                    if (!graphSummary.isSeeded) {
                        OutlinedButton(
                            onClick = { showConfirmResetDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_bodhi_seed_button"),
                            shape = RxCorners.Input,
                            border = BorderStroke(1.dp, colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.ic_restart_alt),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(RxSpacing.sm))
                            Text(
                                text = stringResource(R.string.bodhi_reset_seed),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                is BodhiImportProgress.Running -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RxCorners.Panel,
                        color = colorScheme.surface,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(RxSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = importProgress.stageLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurface
                            )
                            val fraction = importProgress.progressFraction
                            if (fraction != null) {
                                LinearProgressIndicator(
                                    progress = { fraction.coerceIn(0f, 1f) },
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
                            Text(
                                text = "${PriceFormatter.formatCount(importProgress.rowsProcessed)} rows merged · ${importProgress.rowsSkipped} skipped",
                                style = RxMonoStyles.Telemetry,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onCancelSync,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cancel_bodhi_sync_button"),
                        shape = RxCorners.Input,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Text(text = stringResource(R.string.import_cancel))
                    }
                }

                is BodhiImportProgress.Completed -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RxCorners.Panel,
                        color = extended.successContainer,
                        border = BorderStroke(1.dp, extended.successBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(RxSpacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = extended.successContent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Merged ${PriceFormatter.formatCount(importProgress.rowsImported)} rows (${importProgress.datasetType.label})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = extended.successContent
                                )
                                Text(
                                    text = "${importProgress.fileName} · ${importProgress.rowsSkipped} skipped",
                                    style = RxMonoStyles.Telemetry,
                                    color = extended.successContent.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                    if (importProgress.rowsSkipped > 0) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RxCorners.Input,
                            color = extended.warningContainer,
                            border = BorderStroke(1.dp, extended.warningBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = extended.warningContent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${PriceFormatter.formatCount(importProgress.rowsSkipped)} rows were skipped due to incomplete columns or duplicate mappings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.warningContent
                                )
                            }
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RxCorners.Input
                    ) {
                        Text(text = stringResource(R.string.import_done))
                    }
                }

                is BodhiImportProgress.Failed -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RxCorners.Panel,
                        color = extended.emergencyContainer,
                        border = BorderStroke(1.dp, extended.emergencyBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(RxSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = ImageVector.vectorResource(R.drawable.ic_error_outline),
                                    contentDescription = null,
                                    tint = extended.emergencyContent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = importProgress.message,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = extended.emergencyContent
                                )
                            }
                            Text(
                                text = "Recovery tips: Ensure the selected CSV matches the required header columns for BODHI-S, BODHI-M, or Synonym Bridge, or reload the bundled offline clinical pack.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onReloadBundledPack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RxCorners.Input
                    ) {
                        Text(text = "Reload Bundled Pack")
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RxCorners.Input,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Text(text = stringResource(R.string.import_done))
                    }
                }
            }
        }
    }

    if (showConfirmResetDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmResetDialog = false },
            shape = RxCorners.Sheet,
            title = { Text("Restore Bundled BODHI Seed?") },
            text = {
                Text(
                    "This will replace custom BODHI-S, BODHI-M, and synonym CSV imports with the bundled offline clinical knowledge graph."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmResetDialog = false
                        onResetToSeed()
                    },
                    shape = RxCorners.Input,
                    modifier = Modifier.testTag("confirm_reset_bodhi_seed_button")
                ) {
                    Text("Restore Seed")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DatasetImportActionButton(
    title: String,
    subtitle: String,
    iconRes: Int,
    primary: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.xs)) {
        if (primary) {
            Button(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(testTag),
                shape = RxCorners.Input,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(RxSpacing.sm))
                Text(text = title, style = MaterialTheme.typography.labelLarge)
            }
        } else {
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(testTag),
                shape = RxCorners.Input,
                border = BorderStroke(1.dp, colorScheme.outline)
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(RxSpacing.sm))
                Text(text = title, style = MaterialTheme.typography.labelLarge)
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
