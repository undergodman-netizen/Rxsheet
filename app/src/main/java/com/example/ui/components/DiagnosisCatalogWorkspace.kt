package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.BodhiConditionMatch
import com.example.ui.designsystem.RxEmptyStateCard
import com.example.ui.designsystem.RxShimmerSkeletonList
import com.example.ui.state.ClinicalAssessmentAction
import com.example.ui.state.ClinicalAssessmentUiState
import com.example.ui.state.ClinicalPresets
import com.example.ui.state.QuickDiseasePreset
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxTheme
import kotlinx.coroutines.launch

private sealed interface DiagnosisCatalogRowItem {
    data class SectionHeader(val letter: Char, val count: Int) : DiagnosisCatalogRowItem
    data class ConditionEntry(val condition: BodhiConditionMatch, val sectionLetter: Char) : DiagnosisCatalogRowItem
}

@Immutable
private data class AcuityFilterOption(
    val key: String?,
    val labelRes: Int
)

@Immutable
private data class AcuityChipColors(
    val bg: Color,
    val content: Color,
    val border: Color,
    val dot: Color
)

/**
 * Simplified, high-clarity Diagnosis Catalog Workspace (`BODHI-M`):
 * - Single unified filter bar (Acuity dropdown + clean Specialty chips) pinned cleanly above the list.
 * - Row-isolated frameless A–Z jump rail beside the LazyColumn so it never overlaps chips or text.
 * - Quiet editorial typography with inset hairline dividers and clear empty/loading states.
 */
@Composable
internal fun DiagnosisCatalogWorkspace(
    uiState: ClinicalAssessmentUiState,
    onAction: (ClinicalAssessmentAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val isAlphabeticalMode = uiState.diagnosisQuery.isBlank()
    val hasActiveFilters = uiState.diagnosisSpecialtyFilter != null || uiState.diagnosisTriageFilter != null
    val showQuickOpd = isAlphabeticalMode && !hasActiveFilters

    // Exact count of scrollable header items rendered before catalogRows when results are non-empty:
    // 1) Recent & Common OPD (only when query blank and no filter active)
    // 2) Quiet protocol count line
    val headerItemCount = (if (showQuickOpd) 1 else 0) + 1

    val (catalogRows, letterToIndex, availableLetters) = remember(
        uiState.diagnosisSearchResults,
        isAlphabeticalMode
    ) {
        val results = uiState.diagnosisSearchResults
        if (!isAlphabeticalMode) {
            val rows = results.map { cond ->
                val ch = cond.name.trim().firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
                DiagnosisCatalogRowItem.ConditionEntry(cond, ch)
            }
            Triple(rows, emptyMap<Char, Int>(), emptySet<Char>())
        } else {
            val rows = ArrayList<DiagnosisCatalogRowItem>(results.size + 28)
            val indexMap = LinkedHashMap<Char, Int>()
            val countsByLetter = results.groupingBy { cond ->
                cond.name.trim().firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
            }.eachCount()

            var currentLetter: Char? = null
            for (cond in results) {
                val letter = cond.name.trim().firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
                if (letter != currentLetter) {
                    currentLetter = letter
                    indexMap[letter] = rows.size
                    rows.add(DiagnosisCatalogRowItem.SectionHeader(letter, countsByLetter[letter] ?: 0))
                }
                rows.add(DiagnosisCatalogRowItem.ConditionEntry(cond, letter))
            }
            Triple(rows, indexMap, indexMap.keys)
        }
    }

    val showAzIndexer = isAlphabeticalMode &&
        !uiState.isLoadingDiagnosisResults &&
        uiState.diagnosisSearchResults.size >= 12 &&
        availableLetters.size >= 3

    val activeVisibleLetter by remember(catalogRows, showAzIndexer, headerItemCount) {
        derivedStateOf {
            if (!showAzIndexer || catalogRows.isEmpty()) {
                null
            } else {
                val adjustedIdx = (listState.firstVisibleItemIndex - headerItemCount)
                    .coerceIn(0, catalogRows.lastIndex)
                when (val item = catalogRows[adjustedIdx]) {
                    is DiagnosisCatalogRowItem.SectionHeader -> item.letter
                    is DiagnosisCatalogRowItem.ConditionEntry -> item.sectionLetter
                }
            }
        }
    }

    var scrubbedLetter by remember { mutableStateOf<Char?>(null) }
    val specialtyNames = remember(uiState.diagnosisSpecialties) {
        uiState.diagnosisSpecialties.map { it.specialty }.ifEmpty { ClinicalPresets.DIAGNOSIS_SPECIALTIES }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Single unified filter strip cleanly separated above the list & A-Z rail
        UnifiedCatalogFilterBar(
            selectedSpecialty = uiState.diagnosisSpecialtyFilter,
            selectedTriage = uiState.diagnosisTriageFilter,
            specialties = specialtyNames,
            onSelectSpecialty = { spec ->
                onAction(ClinicalAssessmentAction.SelectSpecialtyFilter(spec))
                coroutineScope.launch { listState.scrollToItem(0) }
            },
            onSelectTriage = { tier ->
                onAction(ClinicalAssessmentAction.SelectTriageFilter(tier))
                coroutineScope.launch { listState.scrollToItem(0) }
            },
            onResetFilters = {
                if (uiState.diagnosisSpecialtyFilter != null) {
                    onAction(ClinicalAssessmentAction.SelectSpecialtyFilter(null))
                }
                if (uiState.diagnosisTriageFilter != null) {
                    onAction(ClinicalAssessmentAction.SelectTriageFilter(null))
                }
                coroutineScope.launch { listState.scrollToItem(0) }
            }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        // Main directory viewport: LazyColumn + dedicated non-overlapping right A-Z rail
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("diagnosis_catalog_list"),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    if (showQuickOpd) {
                        item(key = "catalog_recent_trending", contentType = "catalog_header") {
                            RecentTrendingDiagnosesSection(
                                recentDiagnoses = uiState.recentDiagnoses,
                                trendingPresets = ClinicalPresets.QUICK_OPD_DISEASES,
                                onOpenRecent = { onAction(ClinicalAssessmentAction.OpenDiseaseDetail(it)) },
                                onOpenTrending = { onAction(ClinicalAssessmentAction.OpenQuickDisease(it)) }
                            )
                        }
                    }

                    when {
                        uiState.isLoadingDiagnosisResults -> {
                            item(key = "catalog_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    RxShimmerSkeletonList(rowCount = 5)
                                }
                            }
                        }

                        uiState.diagnosisSearchResults.isEmpty() -> {
                            item(key = "catalog_empty") {
                                CatalogEmptyState(
                                    hasActiveFilters = hasActiveFilters || uiState.diagnosisQuery.isNotBlank(),
                                    onClearAll = {
                                        if (uiState.diagnosisQuery.isNotBlank()) {
                                            onAction(ClinicalAssessmentAction.ClearDiagnosisQuery)
                                        }
                                        if (uiState.diagnosisSpecialtyFilter != null) {
                                            onAction(ClinicalAssessmentAction.SelectSpecialtyFilter(null))
                                        }
                                        if (uiState.diagnosisTriageFilter != null) {
                                            onAction(ClinicalAssessmentAction.SelectTriageFilter(null))
                                        }
                                    }
                                )
                            }
                        }

                        else -> {
                            item(key = "catalog_results_summary", contentType = "catalog_header") {
                                val count = uiState.diagnosisSearchResults.size
                                val countText = if (count == 1) {
                                    stringResource(R.string.guidelines_protocols_count_one)
                                } else {
                                    stringResource(R.string.guidelines_protocols_count_many, count)
                                }
                                Text(
                                    text = countText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ext.inkMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = if (showQuickOpd) 6.dp else 12.dp,
                                            bottom = 2.dp
                                        )
                                )
                            }

                            items(
                                items = catalogRows,
                                key = { row ->
                                    when (row) {
                                        is DiagnosisCatalogRowItem.SectionHeader -> "az_header_${row.letter}"
                                        is DiagnosisCatalogRowItem.ConditionEntry -> "diag_protocol_${row.condition.conditionId}"
                                    }
                                },
                                contentType = { row ->
                                    when (row) {
                                        is DiagnosisCatalogRowItem.SectionHeader -> "section_header"
                                        is DiagnosisCatalogRowItem.ConditionEntry -> "condition_row"
                                    }
                                }
                            ) { row ->
                                when (row) {
                                    is DiagnosisCatalogRowItem.SectionHeader -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    start = 16.dp,
                                                    end = 12.dp,
                                                    top = 14.dp,
                                                    bottom = 4.dp
                                                ),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = row.letter.toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = row.count.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = ext.inkMuted
                                            )
                                        }
                                    }

                                    is DiagnosisCatalogRowItem.ConditionEntry -> {
                                        DiagnosisProtocolRow(
                                            condition = row.condition,
                                            onOpenDetails = {
                                                onAction(ClinicalAssessmentAction.OpenDiseaseDetail(row.condition))
                                            },
                                            onTreat = {
                                                onAction(ClinicalAssessmentAction.SelectCondition(row.condition))
                                            },
                                            showSpecialtyTag = uiState.diagnosisSpecialtyFilter == null,
                                            endExtraPadding = 0.dp
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showAzIndexer) {
                    AlphabeticalJumpIndexer(
                        availableLetters = availableLetters,
                        activeLetter = activeVisibleLetter,
                        scrubbedLetter = scrubbedLetter,
                        onScrubChanged = { scrubbedLetter = it },
                        onJumpToLetter = { letter ->
                            letterToIndex[letter]?.let { targetIdx ->
                                coroutineScope.launch {
                                    listState.scrollToItem(targetIdx + headerItemCount)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(end = 2.dp, top = 8.dp, bottom = 12.dp)
                    )
                }
            }

            // Floating magnified letter preview shown only while dragging the A–Z rail
            val currentScrub = scrubbedLetter
            if (showAzIndexer && currentScrub != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 42.dp)
                        .size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = currentScrub.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedCatalogFilterBar(
    selectedSpecialty: String?,
    selectedTriage: String?,
    specialties: List<String>,
    onSelectSpecialty: (String?) -> Unit,
    onSelectTriage: (String?) -> Unit,
    onResetFilters: () -> Unit
) {
    val hasActiveFilter = selectedSpecialty != null || selectedTriage != null
    val glass = RxTheme.glass

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(glass.elevatedSurface)
            .testTag("diagnosis_specialty_filter_strip")
    ) {
        item(key = "filter_acuity_dropdown") {
            AcuityDropdownChip(
                selectedTriage = selectedTriage,
                onSelectTriage = onSelectTriage
            )
        }

        if (hasActiveFilter) {
            item(key = "filter_reset_chip") {
                Surface(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("diagnosis_filter_reset_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.guidelines_filter_reset),
                            tint = RxTheme.extended.inkSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.guidelines_filter_reset),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = RxTheme.extended.inkSecondary
                        )
                    }
                }
            }
        }

        item(key = "filter_divider") {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }

        item(key = "spec_all") {
            CompactFilterPill(
                label = stringResource(R.string.guidelines_specialty_all),
                selected = selectedSpecialty == null,
                onClick = { onSelectSpecialty(null) }
            )
        }

        items(
            items = specialties,
            key = { "spec_$it" }
        ) { specialty ->
            CompactFilterPill(
                label = specialty,
                selected = selectedSpecialty == specialty,
                onClick = { onSelectSpecialty(specialty) }
            )
        }
    }
}

@Composable
private fun AcuityDropdownChip(
    selectedTriage: String?,
    onSelectTriage: (String?) -> Unit
) {
    val ext = RxTheme.extended
    var expanded by remember { mutableStateOf(false) }

    val options = remember {
        listOf(
            AcuityFilterOption(null, R.string.guidelines_acuity_all),
            AcuityFilterOption("OPD_MANAGED", R.string.guidelines_acuity_opd),
            AcuityFilterOption("WORRISOME", R.string.guidelines_acuity_worrisome),
            AcuityFilterOption("EMERGENCY", R.string.guidelines_acuity_emergency)
        )
    }

    val activeLabel = when (selectedTriage) {
        "OPD_MANAGED" -> stringResource(R.string.guidelines_acuity_opd)
        "WORRISOME" -> stringResource(R.string.guidelines_acuity_worrisome)
        "EMERGENCY" -> stringResource(R.string.guidelines_acuity_emergency)
        else -> stringResource(R.string.guidelines_acuity_label)
    }

    val (chipBg, chipContent, chipBorder, dotColor) = when (selectedTriage) {
        "EMERGENCY" -> AcuityChipColors(
            ext.emergencyContainer,
            ext.emergencyContent,
            ext.emergencyBorder,
            ext.emergencyContent
        )
        "WORRISOME" -> AcuityChipColors(
            ext.warningContainer,
            ext.warningContent,
            ext.warningBorder,
            ext.warningContent
        )
        "OPD_MANAGED" -> AcuityChipColors(
            ext.successContainer,
            ext.successContent,
            ext.successBorder,
            ext.successContent
        )
        else -> AcuityChipColors(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.outline,
            Color.Transparent
        )
    }

    Box(modifier = Modifier.testTag("diagnosis_triage_filter_strip")) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(999.dp),
            color = chipBg,
            border = BorderStroke(1.dp, chipBorder),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(32.dp)
                .testTag("diagnosis_acuity_dropdown_chip")
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (selectedTriage != null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = chipContent,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.guidelines_cd_acuity_filter),
                    tint = chipContent,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                val isSelected = selectedTriage == option.key
                val indicatorColor = when (option.key) {
                    "EMERGENCY" -> ext.emergencyContent
                    "WORRISOME" -> ext.warningContent
                    "OPD_MANAGED" -> ext.successContent
                    else -> null
                }
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (indicatorColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(indicatorColor)
                                )
                            }
                            Text(
                                text = stringResource(option.labelRes),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        if (option.key != selectedTriage) {
                            onSelectTriage(option.key)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun RecentTrendingDiagnosesSection(
    recentDiagnoses: List<BodhiConditionMatch>,
    trendingPresets: List<QuickDiseasePreset>,
    onOpenRecent: (BodhiConditionMatch) -> Unit,
    onOpenTrending: (QuickDiseasePreset) -> Unit
) {
    val ext = RxTheme.extended

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp)
            .testTag("recent_trending_diagnoses_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(
                if (recentDiagnoses.isNotEmpty()) {
                    R.string.guidelines_section_recent_common
                } else {
                    R.string.guidelines_section_common_opd
                }
            ),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = ext.inkMuted,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(
                items = recentDiagnoses,
                key = { "recent_diag_${it.conditionId}" }
            ) { recent ->
                Surface(
                    onClick = { onOpenRecent(recent) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("recent_diagnosis_${recent.conditionId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_history),
                            contentDescription = stringResource(R.string.guidelines_cd_recent),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = recent.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            items(
                items = trendingPresets,
                key = { "trending_disease_${it.id}" }
            ) { preset ->
                val glass = RxTheme.glass
                Surface(
                    onClick = { onOpenTrending(preset) },
                    shape = RoundedCornerShape(999.dp),
                    color = glass.cardSurface,
                    border = BorderStroke(1.dp, glass.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .testTag("quick_disease_${preset.id}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogEmptyState(
    hasActiveFilters: Boolean,
    onClearAll: () -> Unit
) {
    RxEmptyStateCard(
        title = stringResource(R.string.guidelines_empty_title),
        subtitle = stringResource(
            if (hasActiveFilters) {
                R.string.guidelines_empty_filtered_hint
            } else {
                R.string.guidelines_empty_search_hint
            }
        ),
        icon = Icons.Rounded.Search,
        actionLabel = if (hasActiveFilters) stringResource(R.string.guidelines_clear_filters) else null,
        onAction = if (hasActiveFilters) onClearAll else null,
        modifier = Modifier.testTag("catalog_empty_clear_filters")
    )
}

@Composable
private fun AlphabeticalJumpIndexer(
    availableLetters: Set<Char>,
    activeLetter: Char?,
    scrubbedLetter: Char?,
    onScrubChanged: (Char?) -> Unit,
    onJumpToLetter: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val letters = remember(availableLetters) {
        buildList {
            if ('#' in availableLetters) add('#')
            for (c in 'A'..'Z') add(c)
        }
    }
    var railHeightPx by remember { mutableIntStateOf(0) }

    fun resolveNearestAvailable(yOffsetPx: Float): Char? {
        if (railHeightPx <= 0 || letters.isEmpty()) return null
        val fraction = (yOffsetPx / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
        val rawIndex = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val direct = letters[rawIndex]
        if (direct in availableLetters) return direct
        for (delta in 1..letters.size) {
            val down = rawIndex + delta
            if (down < letters.size && letters[down] in availableLetters) return letters[down]
            val up = rawIndex - delta
            if (up >= 0 && letters[up] in availableLetters) return letters[up]
        }
        return null
    }

    // Frameless, edge-aligned index column — lives beside LazyColumn so it never overlaps content
    Column(
        modifier = modifier
            .width(22.dp)
            .onSizeChanged { railHeightPx = it.height }
            .pointerInput(letters, availableLetters) {
                detectTapGestures { offset ->
                    resolveNearestAvailable(offset.y)?.let(onJumpToLetter)
                }
            }
            .pointerInput(letters, availableLetters) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        resolveNearestAvailable(offset.y)?.let { target ->
                            onScrubChanged(target)
                            onJumpToLetter(target)
                        }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val target = resolveNearestAvailable(change.position.y)
                        if (target != null && target != scrubbedLetter) {
                            onScrubChanged(target)
                            onJumpToLetter(target)
                        }
                    },
                    onDragEnd = { onScrubChanged(null) },
                    onDragCancel = { onScrubChanged(null) }
                )
            }
            .testTag("az_alphabetical_jump_indexer"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        letters.forEach { ch ->
            val isAvailable = ch in availableLetters
            val isCurrent = (scrubbedLetter ?: activeLetter) == ch
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ch.toString(),
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.onPrimary
                        isAvailable -> RxTheme.extended.inkSecondary
                        else -> RxTheme.extended.inkMuted.copy(alpha = 0.28f)
                    }
                )
            }
        }
    }
}
