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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.format.PriceFormatter
import com.example.domain.model.BodhiGraphSummary
import com.example.domain.model.CatalogSummary
import com.example.domain.model.UserPreferences
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxThemeMode
import java.util.Locale

/**
 * Clinician Profile & Offline Database Settings:
 * Organized into 4 crisp Clinical Paper sections:
 * 1. Clinician Identity
 * 2. Appearance & Defaults
 * 3. Offline Databases (Drug Formulary + BODHI Knowledge Graph)
 * 4. Storage & Diagnostics
 */
@Composable
fun MinimalProfilePane(
    catalogSummary: CatalogSummary,
    bodhiSummary: BodhiGraphSummary,
    onOpenImportSheet: () -> Unit,
    onOpenBodhiImportSheet: () -> Unit,
    onOpenRxSheet: () -> Unit,
    modifier: Modifier = Modifier,
    themeMode: RxThemeMode = RxThemeMode.SYSTEM,
    onSelectThemeMode: (RxThemeMode) -> Unit = {},
    clinicianName: String = UserPreferences.DEFAULT_CLINICIAN_NAME,
    clinicSubtitle: String = UserPreferences.DEFAULT_CLINIC_SUBTITLE,
    recentCount: Int = 0,
    onUpdateClinicianIdentity: (String, String) -> Unit = { _, _ -> },
    onClearRecents: () -> Unit = {},
    backupStatusMessage: String? = null,
    isBackupBusy: Boolean = false,
    onExportWorkspaceBackup: () -> Unit = {},
    onImportWorkspaceBackup: () -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()

    var showEditIdentityDialog by remember { mutableStateOf(false) }
    var showConfirmClearRecents by remember { mutableStateOf(false) }
    var showDisclaimerDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
    ) {
        // Standardized 52dp single-row Top Bar
        CompactWorkspaceTopBar(
            title = stringResource(R.string.profile_title),
            onBack = onBack,
            backTestTag = "profile_back_button",
            backContentDescription = "Back to Home"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.lg),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(RxSpacing.lg)
            ) {
                // 1. Clinician Identity
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RxCorners.Panel,
                    color = colorScheme.surface,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(RxSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RxSpacing.md)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RxCorners.Input)
                                .background(colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = clinicianName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = clinicSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { showEditIdentityDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_clinician_identity_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit clinician identity",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // 2. Appearance & Defaults
                Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)) {
                    EditorialSectionHeader(
                        title = "Appearance & defaults",
                        trailingText = themeMode.label
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RxCorners.Panel,
                        color = colorScheme.surface,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RxThemeMode.entries.forEach { mode ->
                                    val selected = themeMode == mode
                                    Surface(
                                        selected = selected,
                                        onClick = { onSelectThemeMode(mode) },
                                        shape = RxCorners.SmallControl,
                                        color = if (selected) {
                                            colorScheme.primaryContainer
                                        } else {
                                            colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) colorScheme.primary else colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("theme_mode_${mode.name.lowercase(Locale.ROOT)}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) colorScheme.primary else colorScheme.onSurface
                                            )
                                            Text(
                                                text = mode.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) {
                                                    colorScheme.primary.copy(alpha = 0.85f)
                                                } else {
                                                    colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            EditorialHairlineDivider()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = RxSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Recent formulary lookups",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (recentCount > 0) {
                                            "$recentCount recently viewed"
                                        } else {
                                            "No recent lookups recorded"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showConfirmClearRecents = true },
                                    enabled = recentCount > 0,
                                    shape = RxCorners.SmallControl,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 38.dp)
                                        .testTag("profile_clear_recents_button")
                                ) {
                                    Text(
                                        text = "Clear",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Offline Databases (Drug Formulary & BODHI Knowledge Pack)
                Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)) {
                    EditorialSectionHeader(title = "Offline databases")

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RxCorners.Panel,
                        color = colorScheme.surface,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ProfileKeyValueRow(
                                label = "Active brands",
                                value = PriceFormatter.formatCount(catalogSummary.activeCount)
                            )
                            EditorialHairlineDivider()
                            ProfileKeyValueRow(
                                label = "Clinical protocols",
                                value = PriceFormatter.formatCount(bodhiSummary.conditionCount)
                            )
                            EditorialHairlineDivider()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(RxSpacing.lg),
                                verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                            ) {
                                Button(
                                    onClick = onOpenImportSheet,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_manage_catalog_button"),
                                    shape = RxCorners.Input,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary
                                    )
                                ) {
                                    Icon(
                                        imageVector = ImageVector.vectorResource(R.drawable.ic_upload_file),
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(RxSpacing.sm))
                                    Text(
                                        text = stringResource(R.string.profile_manage_catalog),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                OutlinedButton(
                                    onClick = onOpenBodhiImportSheet,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_manage_bodhi_button"),
                                    shape = RxCorners.Input,
                                    border = BorderStroke(1.dp, colorScheme.outlineVariant)
                                ) {
                                    Icon(
                                        imageVector = ImageVector.vectorResource(R.drawable.ic_clinical_notes),
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(RxSpacing.sm))
                                    Text(
                                        text = stringResource(R.string.profile_manage_bodhi),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }


                            }
                        }
                    }
                }

                // 4. Backup & Clinical Notice
                Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)) {
                    EditorialSectionHeader(title = "Backup & clinical notice")

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RxCorners.Panel,
                        color = colorScheme.surface,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDisclaimerDialog = true }
                                    .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.md)
                                    .testTag("profile_clinical_disclaimer_row"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_disclaimer_title),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.profile_disclaimer_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "View",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.primary
                                )
                            }
                            EditorialHairlineDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(RxSpacing.lg),
                                verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                            ) {
                                if (backupStatusMessage != null) {
                                    Surface(
                                        shape = RxCorners.SmallControl,
                                        color = colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.3f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = backupStatusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurface,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                                ) {
                                    OutlinedButton(
                                        onClick = onExportWorkspaceBackup,
                                        enabled = !isBackupBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("export_workspace_backup_button"),
                                        shape = RxCorners.Input,
                                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = if (isBackupBusy) "Working…" else "Backup JSON",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onImportWorkspaceBackup,
                                        enabled = !isBackupBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("import_workspace_backup_button"),
                                        shape = RxCorners.Input,
                                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = "Restore JSON",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditIdentityDialog) {
        var nameInput by remember(clinicianName) { mutableStateOf(clinicianName) }
        var subtitleInput by remember(clinicSubtitle) { mutableStateOf(clinicSubtitle) }

        AlertDialog(
            onDismissRequest = { showEditIdentityDialog = false },
            shape = RxCorners.Sheet,
            title = { Text("Clinician identity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.md)) {
                    Text(
                        text = "Included in exported OPD prescriptions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Clinician / Desk name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinician_name_input")
                    )
                    OutlinedTextField(
                        value = subtitleInput,
                        onValueChange = { subtitleInput = it },
                        label = { Text("Department / Clinic line") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinic_subtitle_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateClinicianIdentity(nameInput, subtitleInput)
                        showEditIdentityDialog = false
                    },
                    shape = RxCorners.Input,
                    modifier = Modifier.testTag("save_clinician_identity_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditIdentityDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showConfirmClearRecents) {
        AlertDialog(
            onDismissRequest = { showConfirmClearRecents = false },
            shape = RxCorners.Sheet,
            title = { Text("Clear recent lookups?") },
            text = {
                Text("This clears your recently viewed formulary history on this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmClearRecents = false
                        onClearRecents()
                    },
                    shape = RxCorners.Input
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

    if (showDisclaimerDialog) {
        AlertDialog(
            onDismissRequest = { showDisclaimerDialog = false },
            shape = RxCorners.Sheet,
            title = { Text(stringResource(R.string.disclaimer_title)) },
            text = {
                Text(
                    text = stringResource(R.string.disclaimer_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = { showDisclaimerDialog = false },
                    shape = RxCorners.Input
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ProfileKeyValueRow(
    label: String,
    value: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(RxSpacing.md))
        Text(
            text = value,
            style = RxMonoStyles.Telemetry.copy(fontWeight = FontWeight.Medium),
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
