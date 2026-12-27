package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.clinical.OpdTemplate
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Industry-standard, Swiss-clinical OPD Protocol Reference Browser:
 * - Clinical chapters ordered by real Indian adult OPD prevalence (never alphabetical Dentistry-first)
 * - Clean single-row search bar + single-row scrollable clinical chapter rail
 * - Full-width editorial rows with crisp chief complaints (no awkward mid-sentence truncation)
 * - Zero redundant chrome, zero regex work during scroll, smooth enterAlways collapsible header
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickRxProtocolList(
    topBar: @Composable () -> Unit,
    diagnosisQuery: String,
    onDiagnosisQueryChanged: (String) -> Unit,
    selectedChapterKey: String,
    onSelectedChapterChanged: (String) -> Unit,
    chapters: List<OpdChapterOption>,
    filteredItems: List<OpdProtocolRowModel>,
    groupedByChapter: List<OpdChapterSection>,
    listState: LazyListState,
    onOpenTemplateDetail: (OpdTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val reduceMotion = RxTheme.reduceMotion
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val chapterRailState = rememberLazyListState()

    var collapsedChapters by remember { mutableStateOf<Set<String>>(emptySet()) }
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    var headerOffsetPx by rememberSaveable { mutableFloatStateOf(0f) }

    val selectedChapterOption = remember(chapters, selectedChapterKey) {
        chapters.firstOrNull { it.key == selectedChapterKey }
    }

    LaunchedEffect(filteredItems.size, selectedChapterKey, diagnosisQuery) {
        if (filteredItems.isEmpty() || !listState.canScrollForward) {
            headerOffsetPx = 0f
        }
    }

    LaunchedEffect(selectedChapterKey, chapters) {
        val targetIndex = chapters.indexOfFirst { it.key == selectedChapterKey }
        if (targetIndex >= 0) {
            chapterRailState.animateScrollToItem(index = (targetIndex - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress &&
            headerHeightPx > 0f &&
            headerOffsetPx < 0f &&
            headerOffsetPx > -headerHeightPx
        ) {
            val target = if (headerOffsetPx > -headerHeightPx / 2f || !listState.canScrollForward) {
                0f
            } else {
                -headerHeightPx
            }
            if (reduceMotion) {
                headerOffsetPx = target
            } else {
                val anim = Animatable(headerOffsetPx)
                anim.animateTo(target, tween(160)) {
                    headerOffsetPx = value
                }
            }
        }
    }

    val nestedScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (headerHeightPx <= 0f) return Offset.Zero
                val delta = available.y
                if (delta < 0f && !listState.canScrollForward && headerOffsetPx == 0f) {
                    return Offset.Zero
                }
                val oldOffset = headerOffsetPx
                val newOffset = (oldOffset + delta).coerceIn(-headerHeightPx, 0f)
                val consumed = newOffset - oldOffset
                headerOffsetPx = newOffset
                return Offset(0f, consumed)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surface)
            .nestedScroll(nestedScrollConnection)
    ) {
        // Collapsible TopBar + Clean Search + Single-Row Clinical Chapter Rail
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    headerHeightPx = placeable.height.toFloat()
                    val clampedOffset = headerOffsetPx.coerceIn(-headerHeightPx, 0f)
                    val visibleHeight = (placeable.height + clampedOffset.roundToInt())
                        .coerceIn(0, placeable.height)
                    layout(placeable.width, visibleHeight) {
                        placeable.placeRelative(0, clampedOffset.roundToInt())
                    }
                }
                .background(colorScheme.surface)
        ) {
            topBar()

            ProtocolReferenceSearchBar(
                query = diagnosisQuery,
                onQueryChanged = onDiagnosisQueryChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RxSpacing.lg)
                    .padding(top = 8.dp, bottom = 8.dp)
            )

            if (chapters.size > 1) {
                LazyRow(
                    state = chapterRailState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("opd_chapter_rail"),
                    contentPadding = PaddingValues(horizontal = RxSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = chapters,
                        key = { _, chapter -> chapter.key }
                    ) { _, chapter ->
                        val isSelected = chapter.key == selectedChapterKey
                        ChapterRailPill(
                            chapter = chapter,
                            isSelected = isSelected,
                            onClick = {
                                if (!isSelected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectedChapterChanged(chapter.key)
                                    headerOffsetPx = 0f
                                    scope.launch { listState.scrollToItem(0) }
                                }
                            }
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
        }

        val isGroupedAllView = diagnosisQuery.isBlank() &&
            selectedChapterKey == OpdProtocolChapters.ALL_KEY &&
            groupedByChapter.size > 1

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colorScheme.surface),
            contentPadding = PaddingValues(
                bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            )
        ) {
            if (filteredItems.isEmpty()) {
                item(key = "empty_search_state") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = ext.inkMuted,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = if (diagnosisQuery.isNotBlank()) {
                                "No protocols matching \"$diagnosisQuery\""
                            } else {
                                "No protocols in this chapter"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Try a diagnosis, symptom, alias, or generic drug name.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                onSelectedChapterChanged(OpdProtocolChapters.ALL_KEY)
                                onDiagnosisQueryChanged("")
                            },
                            shape = RxCorners.Input,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_opd_reset_filters_button")
                        ) {
                            Text("Show all chapters")
                        }
                    }
                }
            } else if (isGroupedAllView) {
                groupedByChapter.forEach { section ->
                    val isCollapsed = section.key in collapsedChapters

                    stickyHeader(key = "chapter_hdr_${section.key}") {
                        StickyChapterHeader(
                            title = section.title,
                            itemCount = section.items.size,
                            isCollapsed = isCollapsed,
                            onToggleCollapse = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                collapsedChapters = if (isCollapsed) {
                                    collapsedChapters - section.key
                                } else {
                                    collapsedChapters + section.key
                                }
                            }
                        )
                    }

                    if (!isCollapsed) {
                        itemsIndexed(
                            items = section.items,
                            key = { _, row -> "tmpl_${row.template.id}" }
                        ) { index, row ->
                            OpdProtocolRow(
                                row = row,
                                showChapterLabel = false,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenTemplateDetail(row.template)
                                }
                            )
                            if (index < section.items.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = RxSpacing.lg),
                                    thickness = 0.5.dp,
                                    color = ext.subtleOutline
                                )
                            } else {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "filtered_context_strip") {
                    val contextLabel = when {
                        diagnosisQuery.isNotBlank() && selectedChapterKey != OpdProtocolChapters.ALL_KEY ->
                            "${filteredItems.size} in ${selectedChapterOption?.title ?: "Chapter"}"
                        diagnosisQuery.isNotBlank() ->
                            "${filteredItems.size} matching protocol${if (filteredItems.size == 1) "" else "s"}"
                        else ->
                            "${selectedChapterOption?.title ?: "Chapter"} · ${filteredItems.size} protocol${if (filteredItems.size == 1) "" else "s"}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colorScheme.surfaceContainerLow)
                            .padding(horizontal = RxSpacing.lg, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = contextLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                }

                itemsIndexed(
                    items = filteredItems,
                    key = { _, row -> "tmpl_${row.template.id}" }
                ) { index, row ->
                    OpdProtocolRow(
                        row = row,
                        showChapterLabel = selectedChapterKey == OpdProtocolChapters.ALL_KEY,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenTemplateDetail(row.template)
                        }
                    )
                    if (index < filteredItems.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = RxSpacing.lg),
                            thickness = 0.5.dp,
                            color = ext.subtleOutline
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtocolReferenceSearchBar(
    query: String,
    onQueryChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val reduceMotion = RxTheme.reduceMotion
    val keyboardController = LocalSoftwareKeyboardController.current
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) colorScheme.primary else colorScheme.outlineVariant,
        animationSpec = if (reduceMotion) snap() else tween(140),
        label = "opd_search_border"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) colorScheme.surface else colorScheme.surfaceContainerLow,
        animationSpec = if (reduceMotion) snap() else tween(140),
        label = "opd_search_bg"
    )

    Surface(
        shape = RxCorners.Input,
        color = containerColor,
        modifier = modifier
            .heightIn(min = 48.dp)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RxCorners.Input
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (isFocused) colorScheme.primary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search condition, symptom, or drug…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("quick_diagnosis_search_input"),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { keyboardController?.hide() }
                    )
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(120)),
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(120))
            ) {
                IconButton(
                    onClick = { onQueryChanged("") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_diagnosis_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterRailPill(
    chapter: OpdChapterOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val bgColor = if (isSelected) colorScheme.primary else colorScheme.surfaceContainerLow
    val fgColor = if (isSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant
    val borderColor = if (isSelected) colorScheme.primary else colorScheme.outlineVariant

    Surface(
        onClick = onClick,
        shape = RxCorners.SmallControl,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .testTag("opd_chapter_chip_${chapter.key}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = chapter.shortLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1
            )
            if (isSelected) {
                Text(
                    text = "${chapter.count}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = fgColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun StickyChapterHeader(
    title: String,
    itemCount: Int,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val reduceMotion = RxTheme.reduceMotion
    val chevronRotation by animateFloatAsState(
        targetValue = if (isCollapsed) -90f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(160),
        label = "sticky_chapter_chevron"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleCollapse),
            color = colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = RxSpacing.lg, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.15.sp
                        ),
                        color = colorScheme.primary
                    )
                    Text(
                        text = "$itemCount",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = ext.inkMuted
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (isCollapsed) "Expand $title" else "Collapse $title",
                    tint = ext.inkMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
    }
}

@Composable
private fun OpdProtocolRow(
    row: OpdProtocolRowModel,
    showChapterLabel: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = RxSpacing.lg, vertical = 13.dp)
            .testTag("protocol_card_${row.template.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showChapterLabel) {
                Text(
                    text = row.chapterTitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    ),
                    color = colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = row.cleanTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.5.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (row.isCustom) {
                    RxStatusBadge(
                        text = "Saved",
                        tone = RxStatusTone.PRIMARY
                    )
                } else if (row.acuityCue != null) {
                    RxStatusBadge(
                        text = row.acuityCue.label,
                        tone = if (row.acuityCue.isCritical) RxStatusTone.ERROR else RxStatusTone.WARNING
                    )
                }
            }

            if (row.subtitlePreview.isNotBlank()) {
                Text(
                    text = row.subtitlePreview,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    ),
                    color = ext.inkSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open ${row.cleanTitle}",
            tint = ext.inkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
