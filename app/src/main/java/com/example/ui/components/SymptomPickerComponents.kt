package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.clinical.ClinicalHomeSearchMode
import com.example.domain.model.BodhiSymptom
import com.example.ui.designsystem.RxEmptyStateCard
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.state.ClinicalAssessmentUiState
import com.example.ui.state.QuickDiseasePreset
import com.example.ui.state.QuickSymptomCombo
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

@Composable
internal fun UnifiedInlineSearchHeader(
    mode: ClinicalHomeSearchMode,
    onSetMode: (ClinicalHomeSearchMode) -> Unit,
    symptomQuery: String,
    onSymptomQueryChanged: (String) -> Unit,
    onClearSymptomQuery: () -> Unit,
    diagnosisQuery: String,
    onDiagnosisQueryChanged: (String) -> Unit,
    onClearDiagnosisQuery: () -> Unit
) {
    val ext = RxTheme.extended
    val glass = RxTheme.glass
    val activeQuery = if (mode == ClinicalHomeSearchMode.SYMPTOMS) symptomQuery else diagnosisQuery
    val tabs = remember {
        listOf(
            ClinicalHomeSearchMode.DIAGNOSIS to R.string.guidelines_tab_protocols,
            ClinicalHomeSearchMode.SYMPTOMS to R.string.guidelines_tab_symptom_triage
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(glass.elevatedSurface)
            .testTag("unified_bodhi_search_card")
    ) {
        // Minimal 2-tab underline strip (eliminates heavy nested pill boxes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            tabs.forEach { (entry, labelRes) ->
                val isSelected = mode == entry
                Surface(
                    onClick = { onSetMode(entry) },
                    color = glass.elevatedSurface,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(44.dp)
                        .testTag("search_mode_tab_${entry.name.lowercase()}")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else ext.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth(0.55f)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

        // Unified Bright Neo-Glass search input
        RxSearchBar(
            value = activeQuery,
            onValueChange = { next ->
                if (mode == ClinicalHomeSearchMode.SYMPTOMS) {
                    onSymptomQueryChanged(next)
                } else {
                    onDiagnosisQueryChanged(next)
                }
            },
            onClear = {
                if (mode == ClinicalHomeSearchMode.SYMPTOMS) {
                    onClearSymptomQuery()
                } else {
                    onClearDiagnosisQuery()
                }
            },
            placeholder = stringResource(
                if (mode == ClinicalHomeSearchMode.SYMPTOMS) {
                    R.string.guidelines_search_symptoms_hint
                } else {
                    R.string.guidelines_search_diagnosis_hint
                }
            ),
            inputTestTag = if (mode == ClinicalHomeSearchMode.SYMPTOMS) {
                "symptom_search_input"
            } else {
                "diagnosis_search_input"
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConsolidatedSymptomStrip(
    selectedSymptoms: List<BodhiSymptom>,
    negativeSymptoms: List<BodhiSymptom>,
    requireAllSymptoms: Boolean,
    isPickerExpanded: Boolean,
    onToggleSymptom: (BodhiSymptom) -> Unit,
    onRemoveNegative: (Long) -> Unit,
    onTogglePicker: () -> Unit,
    onSetRequireAll: (Boolean) -> Unit,
    onClearAll: () -> Unit
) {
    val ext = RxTheme.extended
    val glass = RxTheme.glass

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(glass.cardSurface)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            selectedSymptoms.forEach { symptom ->
                Surface(
                    onClick = { onToggleSymptom(symptom) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("selected_symptom_chip_${symptom.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = symptom.displayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove ${symptom.name}",
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            negativeSymptoms.forEach { neg ->
                Surface(
                    onClick = { onRemoveNegative(neg.id) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No ${neg.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove ruled out ${neg.name}",
                            tint = ext.inkMuted,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Surface(
                onClick = onTogglePicker,
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_symptom_drawer_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = if (isPickerExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isPickerExpanded) "Hide picker" else "Add",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedSymptoms.size > 1) {
                Surface(
                    onClick = { onSetRequireAll(!requireAllSymptoms) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (requireAllSymptoms) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    }
                ) {
                    Text(
                        text = if (requireAllSymptoms) "Matching ALL symptoms" else "Matching ANY symptom",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (requireAllSymptoms) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            ext.inkSecondary
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            TextButton(
                onClick = onClearAll,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Text(
                    text = "Clear all",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted
                )
            }
        }
    }
}

@Composable
internal fun QuickSymptomCombosSection(
    combos: List<QuickSymptomCombo>,
    onApplyCombo: (List<String>) -> Unit
) {
    val ext = RxTheme.extended

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .testTag("quick_symptom_combos_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Quick Presentations",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = ext.inkSecondary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items = combos, key = { it.id }) { combo ->
                RxGlassCard(
                    onClick = { onApplyCombo(combo.symptomNames) },
                    shape = RxCorners.Input,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .width(214.dp)
                        .testTag("quick_combo_${combo.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = combo.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = combo.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickCommonOpdDiseasesSection(
    presets: List<QuickDiseasePreset>,
    onSelectDisease: (QuickDiseasePreset) -> Unit
) {
    val ext = RxTheme.extended
    val glass = RxTheme.glass

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(glass.cardSurface)
            .padding(vertical = 10.dp)
            .testTag("quick_opd_diseases_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Common OPD Diseases",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = ext.inkSecondary
            )
            Text(
                text = "Tap for full profile",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkMuted
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(items = presets, key = { "quick_disease_${it.id}" }) { preset ->
                Surface(
                    onClick = { onSelectDisease(preset) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("quick_disease_${preset.id}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CollapsibleSymptomPickerDrawer(
    uiState: ClinicalAssessmentUiState,
    onSelectCategory: (String?) -> Unit,
    onToggleSymptom: (BodhiSymptom) -> Unit,
    onSelectSymptomVariant: (BodhiSymptom, String?) -> Unit
) {
    val ext = RxTheme.extended
    val glass = RxTheme.glass
    val shouldShowExpanded = uiState.isPickerExpanded ||
        uiState.selectedSymptoms.isEmpty() ||
        uiState.symptomQuery.isNotBlank()

    AnimatedVisibility(visible = shouldShowExpanded) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(glass.cardSurface)
                .padding(vertical = 10.dp)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {

                items(items = uiState.categories, key = { "cat_$it" }) { category ->
                    CompactFilterPill(
                        label = category,
                        selected = uiState.selectedCategory == category,
                        onClick = { onSelectCategory(category) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val isAllCommonView = uiState.symptomQuery.isBlank() && uiState.selectedCategory == null
            val visibleSymptoms = remember(uiState.availableSymptoms, uiState.symptomQuery, uiState.selectedCategory) {
                val limit = if (isAllCommonView) 36 else 48
                uiState.availableSymptoms.take(limit)
            }

            if (isAllCommonView && visibleSymptoms.isNotEmpty()) {
                val groupedSystems = remember(visibleSymptoms) {
                    groupCommonSymptomsBySystem(visibleSymptoms)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    groupedSystems.forEach { (systemLabel, systemSymptoms) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = systemLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ext.inkMuted
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                systemSymptoms.forEach { symptom ->
                                    val selectedItem = uiState.selectedSymptoms.firstOrNull { it.id == symptom.id }
                                    SymptomSelectableChip(
                                        symptom = selectedItem ?: symptom,
                                        isSelected = selectedItem != null,
                                        onTap = { onToggleSymptom(symptom) },
                                        onSelectVariant = { variant -> onSelectSymptomVariant(symptom, variant) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    visibleSymptoms.forEach { symptom ->
                        val selectedItem = uiState.selectedSymptoms.firstOrNull { it.id == symptom.id }
                        SymptomSelectableChip(
                            symptom = selectedItem ?: symptom,
                            isSelected = selectedItem != null,
                            onTap = { onToggleSymptom(symptom) },
                            onSelectVariant = { variant -> onSelectSymptomVariant(symptom, variant) }
                        )
                    }
                }
            }

            if (visibleSymptoms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Long-press a symptom for clinical qualifiers",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

private fun groupCommonSymptomsBySystem(
    symptoms: List<BodhiSymptom>
): List<Pair<String, List<BodhiSymptom>>> =
    com.example.domain.clinical.engine.SymptomClusterEngine.groupCommonSymptomsBySystem(symptoms)

@Composable
fun CompactFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = RxTheme.glass
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            glass.cardSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else glass.cardBorder
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SymptomSelectableChip(
    symptom: BodhiSymptom,
    isSelected: Boolean,
    onTap: () -> Unit,
    onSelectVariant: (String?) -> Unit
) {
    var showVariantsMenu by remember { mutableStateOf(false) }
    val hasVariants = symptom.variants.isNotEmpty()
    val glass = RxTheme.glass

    Box {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                glass.elevatedSurface
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    glass.cardBorder
                }
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .combinedClickable(
                    onClick = onTap,
                    onLongClick = {
                        if (hasVariants) showVariantsMenu = true else onTap()
                    }
                )
                .testTag("symptom_chip_${symptom.id}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else RxTheme.extended.inkSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = symptom.displayLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }

        if (hasVariants) {
            DropdownMenu(
                expanded = showVariantsMenu,
                onDismissRequest = { showVariantsMenu = false }
            ) {
                Text(
                    text = "${symptom.name} qualifiers",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DropdownMenuItem(
                    text = {
                        Text(text = "${symptom.name} (General)", style = MaterialTheme.typography.bodySmall)
                    },
                    onClick = {
                        showVariantsMenu = false
                        onSelectVariant(null)
                    }
                )
                symptom.variants.forEach { variant ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${symptom.name} ($variant)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        onClick = {
                            showVariantsMenu = false
                            onSelectVariant(variant)
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun NoMatchingConditionsRow(
    requireAll: Boolean,
    onRelaxFilter: () -> Unit
) {
    RxEmptyStateCard(
        title = "No conditions match all symptoms",
        subtitle = "Switch to Match ANY to see broader differentials.",
        icon = Icons.Rounded.Search,
        actionLabel = if (requireAll) "Switch to Match ANY" else null,
        onAction = if (requireAll) onRelaxFilter else null
    )
}
