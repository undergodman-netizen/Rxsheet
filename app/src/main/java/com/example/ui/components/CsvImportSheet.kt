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
import com.example.domain.model.CatalogSummary
import com.example.domain.model.ImportProgress
import com.example.domain.model.ImportStage
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CsvImportSheet(
    catalogSummary: CatalogSummary,
    importProgress: ImportProgress,
    onPickCsvFile: () -> Unit,
    onImportFromGitHub: () -> Unit,
    onCancelImport: () -> Unit,
    onRestoreBundled: () -> Unit = {},
    onResetToSeed: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = RxTheme.extended
    val isRunning = importProgress is ImportProgress.Running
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
                    text = stringResource(R.string.import_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.import_sheet_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )
            }

            // Current Catalog Identification Panel
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RxCorners.Panel,
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = catalogSummary.sourceName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "${PriceFormatter.formatCount(catalogSummary.activeCount)} active medicines",
                            style = RxMonoStyles.Telemetry,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    EditorialStatusBadge(
                        text = when {
                            catalogSummary.isSeeded -> "Seed"
                            catalogSummary.isCustomImport -> "Custom"
                            else -> "Bundled"
                        },
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                        monospace = true
                    )
                }
            }

            // Dynamic Import Lifecycle Body
            when (importProgress) {
                ImportProgress.Idle -> {
                    Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)) {
                        Button(
                            onClick = onImportFromGitHub,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("import_github_csv_button"),
                            shape = RxCorners.Input,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.ic_cloud_download),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(RxSpacing.sm))
                            Text(
                                text = stringResource(R.string.import_from_github),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Text(
                            text = stringResource(R.string.import_from_github_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = onPickCsvFile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_csv_file_button"),
                        shape = RxCorners.Input,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_upload_file),
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(RxSpacing.sm))
                        Text(
                            text = stringResource(R.string.import_pick_file),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (catalogSummary.isCustomImport ||
                        catalogSummary.isSeeded ||
                        catalogSummary.bundledVersion < com.example.domain.csv.StreamingCsvParserCore.BUNDLED_CATALOG_VERSION
                    ) {
                        OutlinedButton(
                            onClick = onRestoreBundled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("restore_bundled_catalog_button"),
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
                                text = "Restore Bundled 246k+ Catalog",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else if (!catalogSummary.isSeeded) {
                        OutlinedButton(
                            onClick = { showConfirmResetDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_seed_button"),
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
                                text = stringResource(R.string.import_reset_seed),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                is ImportProgress.Running -> {
                    val stageLabel = when (importProgress.stage) {
                        ImportStage.CONNECTING_REMOTE -> stringResource(R.string.import_connecting)
                        ImportStage.INSPECTING_HEADERS -> stringResource(R.string.import_preparing)
                        ImportStage.STREAMING_ROWS -> "Streaming rows into local SQLite index…"
                        ImportStage.OPTIMIZING_INDEX -> stringResource(R.string.import_indexing)
                    }
                    val fraction = importProgress.fraction
                    val mbProgress = PriceFormatter.formatTransferProgress(
                        bytesRead = importProgress.bytesRead,
                        totalBytes = importProgress.totalBytes
                    )
                    val rowsPerSec = PriceFormatter.formatRowsPerSecond(
                        rowsImported = importProgress.rowsImported,
                        elapsedMs = importProgress.elapsedMs
                    )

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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stageLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (fraction != null) {
                                    Text(
                                        text = "${(fraction * 100f).roundToInt()}%",
                                        style = RxMonoStyles.PriceRow,
                                        color = colorScheme.primary
                                    )
                                }
                            }

                            if (fraction != null && importProgress.stage == ImportStage.STREAMING_ROWS) {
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${PriceFormatter.formatCount(importProgress.rowsImported)} rows imported",
                                    style = RxMonoStyles.Telemetry,
                                    color = colorScheme.onSurface
                                )
                                if (mbProgress.isNotEmpty()) {
                                    Text(
                                        text = mbProgress,
                                        style = RxMonoStyles.Telemetry,
                                        color = colorScheme.primary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = rowsPerSec ?: "${importProgress.rowsSkipped} skipped",
                                    style = RxMonoStyles.Telemetry,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (rowsPerSec != null) {
                                        "${importProgress.rowsSkipped} skipped · ${PriceFormatter.formatDuration(importProgress.elapsedMs)}"
                                    } else {
                                        PriceFormatter.formatDuration(importProgress.elapsedMs)
                                    },
                                    style = RxMonoStyles.Telemetry,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onCancelImport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cancel_import_button"),
                        shape = RxCorners.Input,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Text(text = stringResource(R.string.import_cancel))
                    }
                }

                is ImportProgress.Completed -> {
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
                                    text = "Imported ${PriceFormatter.formatCount(importProgress.rowsImported)} medicines",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = extended.successContent
                                )
                                Text(
                                    text = "${importProgress.fileName} · ${PriceFormatter.formatDuration(importProgress.elapsedMs)}",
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
                                    text = "${PriceFormatter.formatCount(importProgress.rowsSkipped)} rows were skipped due to missing brand name or malformed CSV columns.",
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

                is ImportProgress.Cancelled -> {
                    Text(
                        text = "Import cancelled after ${PriceFormatter.formatCount(importProgress.rowsImported)} rows. Your catalog remains searchable.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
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

                is ImportProgress.Failed -> {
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
                                text = "Recovery tips: Check internet connectivity for GitHub download, or select a UTF-8 CSV file with a 'name' column from local storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onImportFromGitHub,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RxCorners.Input
                    ) {
                        Text(text = "Retry GitHub Download")
                    }
                    OutlinedButton(
                        onClick = onPickCsvFile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RxCorners.Input,
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Text(text = stringResource(R.string.import_pick_file))
                    }
                }
            }
        }
    }

    if (showConfirmResetDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmResetDialog = false },
            shape = RxCorners.Sheet,
            title = { Text("Restore Bundled Seed Catalog?") },
            text = {
                Text(
                    "This will replace your imported CSV dataset (${PriceFormatter.formatCount(catalogSummary.totalCount)} rows) with the bundled offline starter catalog."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmResetDialog = false
                        onResetToSeed()
                    },
                    shape = RxCorners.Input,
                    modifier = Modifier.testTag("confirm_reset_seed_button")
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
