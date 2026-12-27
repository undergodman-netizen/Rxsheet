package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.domain.clinical.OpdTemplate
import com.example.ui.designsystem.RxBottomSheet
import com.example.ui.designsystem.RxEmptyStateCard
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

/**
 * Clean My Templates Workspace following Card-vs-Inside-View discipline:
 * - Each card displays Template Name, Specialty pill, and Meds/Use count (zero inline Delete buttons).
 * - Tapping any card opens [TemplateDetailSheet] with full preview, primary "Use Template" CTA,
 *   and confirmation-guarded Delete for custom clinician templates.
 */
@Composable
fun MyTemplatesManagerWorkspace(
    templates: List<OpdTemplate>,
    onSelectTemplate: (OpdTemplate) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val toastController = LocalToastController.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedSpecialty by remember { mutableStateOf<String?>(null) }
    var inspectedTemplate by remember { mutableStateOf<OpdTemplate?>(null) }

    inspectedTemplate?.let { template ->
        TemplateDetailSheet(
            template = template,
            onUseTemplate = {
                inspectedTemplate = null
                onSelectTemplate(template)
            },
            onDeleteTemplate = {
                inspectedTemplate = null
                onDeleteTemplate(template.id)
                toastController.show(
                    title = "Template deleted",
                    subtitle = template.diagnosisName,
                    tone = ToastTone.INFO
                )
            },
            onDismiss = { inspectedTemplate = null }
        )
    }

    val specialties = remember(templates) {
        listOf("All") + templates.map { it.specialty }.distinct().sorted()
    }

    val filteredTemplates = remember(templates, searchQuery, selectedSpecialty) {
        templates.filter { tmpl ->
            val matchesQuery = searchQuery.isBlank() ||
                tmpl.diagnosisName.contains(searchQuery, ignoreCase = true) ||
                tmpl.specialty.contains(searchQuery, ignoreCase = true) ||
                tmpl.aliases.any { it.contains(searchQuery, ignoreCase = true) }
            val matchesSpec = selectedSpecialty == null ||
                selectedSpecialty == "All" ||
                tmpl.specialty.equals(selectedSpecialty, ignoreCase = true)
            matchesQuery && matchesSpec
        }.sortedByDescending { it.useCount }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("my_templates_manager_workspace")
    ) {
        CompactWorkspaceTopBar(
            title = "My Templates",
            onBack = onBack,
            backTestTag = "templates_back_button",
            titleBadge = {
                RxStatusBadge(
                    text = "${templates.size}",
                    tone = RxStatusTone.NEUTRAL,
                    monospace = true
                )
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(RxSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "templates_search_and_filters", contentType = "search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RxSearchBar(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Search templates (Fever, Asthma, GERD)…",
                        inputTestTag = "templates_search_input",
                        clearButtonTestTag = "templates_search_clear"
                    )

                    if (specialties.size > 2) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(specialties, key = { it }) { spec ->
                                val selected = selectedSpecialty == spec || (selectedSpecialty == null && spec == "All")
                                CompactFilterPill(
                                    label = spec,
                                    selected = selected,
                                    onClick = { selectedSpecialty = if (spec == "All") null else spec }
                                )
                            }
                        }
                    }
                }
            }

            if (filteredTemplates.isEmpty()) {
                item(key = "templates_empty", contentType = "empty_state") {
                    RxEmptyStateCard(
                        title = "No matching OPD templates",
                        subtitle = "Try another diagnosis keyword or save your custom regimens from the OPD Rx studio.",
                        icon = Icons.Rounded.Star
                    )
                }
            } else {
                items(
                    items = filteredTemplates,
                    key = { "tmpl_${it.id}" },
                    contentType = { "template_card" }
                ) { template ->
                    TemplateManagementCard(
                        template = template,
                        onClick = { inspectedTemplate = template },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

/**
 * Clean 2-line Template Card (<= 3 data points, single tap target).
 */
@Composable
fun TemplateManagementCard(
    template: OpdTemplate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended

    RxGlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("template_card_${template.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = template.diagnosisName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = RxSpacing.sm)
                )
                RxStatusBadge(
                    text = template.specialty,
                    tone = RxStatusTone.PRIMARY
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${template.items.size} meds · Used ${template.useCount}x",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = ext.inkSecondary,
                    maxLines = 1
                )
                if (!template.isBuiltIn && template.isMine) {
                    RxStatusBadge(
                        text = "Custom",
                        tone = RxStatusTone.INFO
                    )
                }
            }
        }
    }
}

/**
 * Inside-View Sheet for inspecting an OPD template before loading or deleting (with confirmation).
 */
@Composable
fun TemplateDetailSheet(
    template: OpdTemplate,
    onUseTemplate: () -> Unit,
    onDeleteTemplate: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    var showConfirmDelete by remember { mutableStateOf(false) }

    if (showConfirmDelete) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            shape = RxCorners.Sheet,
            title = { Text(stringResource(R.string.template_delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.template_delete_confirm_body, template.diagnosisName))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDelete = false
                        onDeleteTemplate()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError
                    ),
                    shape = RxCorners.Input,
                    modifier = Modifier.testTag("confirm_delete_template_button")
                ) {
                    Text(stringResource(R.string.action_confirm_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    RxBottomSheet(
        title = template.diagnosisName,
        subtitle = "${template.specialty} · ${template.items.size} medications · Used ${template.useCount}x",
        onDismiss = onDismiss,
        sheetTestTag = "template_detail_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.md)
        ) {
            if (template.items.isNotEmpty()) {
                Text(
                    text = "Included Regimen (${template.items.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ext.inkSecondary
                )
                RxGlassCard(
                    contentPadding = PaddingValues(RxSpacing.md),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)) {
                        template.items.forEachIndexed { idx, drug ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${idx + 1}. ${drug.brandName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = listOf(drug.doseStrength, drug.frequency, drug.duration, drug.instructions)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ext.inkSecondary
                                )
                            }
                            if (idx < template.items.lastIndex) {
                                HorizontalDivider(color = colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            if (template.investigations.isNotEmpty()) {
                Text(
                    text = "Labs: ${template.investigations.joinToString(" · ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }

            if (template.advice.isNotEmpty()) {
                Text(
                    text = "Advice: ${template.advice.joinToString(" · ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }

            Button(
                onClick = onUseTemplate,
                shape = RxCorners.Input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("template_detail_use_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_use_template),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!template.isBuiltIn && template.isMine) {
                OutlinedButton(
                    onClick = { showConfirmDelete = true },
                    shape = RxCorners.Input,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("template_detail_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_delete_template))
                }
            }
        }
    }
}
