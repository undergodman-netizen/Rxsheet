package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.atlas.VisualAtlasEntry
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme
import kotlinx.coroutines.launch

/**
 * Compact, single-tap visual atlas strip shown cleanly inside the Rx Pad tab
 * without crowding dosing rows.
 */
@Composable
fun ClinicalVisualPeekStrip(
    entry: VisualAtlasEntry,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val haptics = LocalHapticFeedback.current
    val slide = entry.primarySlide

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onInspect()
            }
            .padding(horizontal = RxSpacing.lg, vertical = 10.dp)
            .testTag("visual_atlas_rx_peek"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RxCorners.SmallControl,
            border = BorderStroke(0.75.dp, ext.subtleOutline),
            color = colorScheme.surfaceContainerLow
        ) {
            Image(
                painter = painterResource(id = slide.drawableRes),
                contentDescription = stringResource(R.string.visual_atlas_cd_thumbnail, entry.conditionTitle),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 68.dp, height = 51.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${stringResource(R.string.visual_atlas_peek_prefix)} · ${entry.lesionClass}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                ),
                color = colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = slide.caption,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                ),
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.visual_atlas_inspect_cta),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colorScheme.primary
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Editorial Visual Clinical Atlas card displayed inside the Clinical Guide tab.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClinicalVisualAtlasGuideCard(
    entry: VisualAtlasEntry,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val haptics = LocalHapticFeedback.current
    val slide = entry.primarySlide

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RxSpacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.visual_atlas_section_title),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                ),
                color = colorScheme.primary
            )
            Surface(
                shape = RxCorners.Pill,
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, ext.subtleOutline)
            ) {
                Text(
                    text = stringResource(R.string.visual_atlas_ai_badge),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = ext.inkMuted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Surface(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onInspect()
            },
            shape = RxCorners.Panel,
            color = colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, colorScheme.outlineVariant),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .testTag("visual_atlas_guide_card")
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .background(Color(0xFFF6F4EE))
                ) {
                    Image(
                        painter = painterResource(id = slide.drawableRes),
                        contentDescription = stringResource(
                            R.string.visual_atlas_cd_thumbnail,
                            entry.conditionTitle
                        ),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        shape = RxCorners.Pill,
                        color = Color(0xFF141816).copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.visual_atlas_tap_to_zoom),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.visualOverview,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        color = colorScheme.onSurface
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RxCorners.SmallControl,
                            color = colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = entry.lesionClass,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = RxCorners.SmallControl,
                            color = colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = slide.skinToneNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fullscreen pinch-to-zoom, pan, and double-tap clinical diagram viewer with
 * collapsible structured disease breakdown.
 */
@Composable
fun ClinicalVisualAtlasViewerDialog(
    entry: VisualAtlasEntry,
    onDismiss: () -> Unit
) {
    val reduceMotion = RxTheme.reduceMotion
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val slide = entry.primarySlide

    val scaleAnim = remember { Animatable(1f) }
    val offsetAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var showClinicalNotes by rememberSaveable(entry.id) { mutableStateOf(true) }

    fun clampOffset(rawOffset: Offset, scale: Float): Offset {
        if (scale <= 1f || containerSize == IntSize.Zero) return Offset.Zero
        val maxX = (containerSize.width * (scale - 1f)) / 2f
        val maxY = (containerSize.height * (scale - 1f)) / 2f
        return Offset(
            x = rawOffset.x.coerceIn(-maxX, maxX),
            y = rawOffset.y.coerceIn(-maxY, maxY)
        )
    }

    fun resetZoom() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        coroutineScope.launch {
            if (reduceMotion) {
                scaleAnim.snapTo(1f)
                offsetAnim.snapTo(Offset.Zero)
            } else {
                launch { scaleAnim.animateTo(1f, spring()) }
                launch { offsetAnim.animateTo(Offset.Zero, spring()) }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1210))
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("visual_atlas_fullscreen_dialog")
        ) {
            // Interactive zoomable illustration canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { containerSize = it }
                    .pointerInput(reduceMotion) {
                        detectTapGestures(
                            onDoubleTap = {
                                val targetScale = if (scaleAnim.value > 1.3f) 1f else 2.5f
                                coroutineScope.launch {
                                    if (reduceMotion) {
                                        scaleAnim.snapTo(targetScale)
                                        if (targetScale == 1f) offsetAnim.snapTo(Offset.Zero)
                                    } else {
                                        launch { scaleAnim.animateTo(targetScale, spring()) }
                                        if (targetScale == 1f) {
                                            launch { offsetAnim.animateTo(Offset.Zero, spring()) }
                                        }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scaleAnim.value * zoom).coerceIn(1f, 4f)
                            val nextOffset = if (nextScale <= 1.01f) {
                                Offset.Zero
                            } else {
                                clampOffset(offsetAnim.value + pan, nextScale)
                            }
                            coroutineScope.launch {
                                scaleAnim.snapTo(nextScale)
                                offsetAnim.snapTo(nextOffset)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = slide.drawableRes),
                    contentDescription = stringResource(
                        R.string.visual_atlas_cd_fullscreen_diagram,
                        entry.conditionTitle
                    ),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 68.dp)
                        .graphicsLayer {
                            scaleX = scaleAnim.value
                            scaleY = scaleAnim.value
                            translationX = offsetAnim.value.x
                            translationY = offsetAnim.value.y
                        }
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            // Top bar with condition header & action controls (48dp minimum touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xFF0E1210).copy(alpha = 0.86f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp, end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = entry.conditionTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.lesionClass} · ${stringResource(R.string.visual_atlas_zoom_hint)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB5C0BA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (scaleAnim.value > 1.05f) {
                        IconButton(
                            onClick = { resetZoom() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("visual_atlas_reset_zoom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.visual_atlas_cd_reset_zoom),
                                tint = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = { showClinicalNotes = !showClinicalNotes },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("visual_atlas_toggle_notes_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = stringResource(R.string.visual_atlas_cd_toggle_notes),
                            tint = if (showClinicalNotes) Color(0xFF8FD3A8) else Color(0xFFB5C0BA)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("visual_atlas_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.visual_atlas_cd_close),
                            tint = Color.White
                        )
                    }
                }
            }

            // Collapsible structured disease visual breakdown overlay
            AnimatedVisibility(
                visible = showClinicalNotes,
                enter = if (reduceMotion) fadeIn(snap()) else slideInVertically { it } + fadeIn(),
                exit = if (reduceMotion) fadeOut(snap()) else slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    color = Color(0xFF171D1A).copy(alpha = 0.94f),
                    border = BorderStroke(0.75.dp, Color(0xFF2D3832)),
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = entry.visualOverview,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            ),
                            color = Color(0xFFF0F4F1)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Key Visual Hallmarks",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF8FD3A8)
                            )
                            entry.keyVisualHallmarks.forEach { hallmark ->
                                Text(
                                    text = "• $hallmark",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    ),
                                    color = Color(0xFFD8E0DC)
                                )
                            }
                        }

                        AtlasLabeledDetailLine(
                            label = "Distribution",
                            value = entry.typicalDistribution
                        )
                        AtlasLabeledDetailLine(
                            label = "Indian Skin Cue",
                            value = entry.indianSkinToneNote
                        )
                        AtlasLabeledDetailLine(
                            label = "Differentials",
                            value = entry.visualDifferentials.joinToString(" · ")
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.illustrationNotice,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = Color(0xFF93A199)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AtlasLabeledDetailLine(
    label: String,
    value: String
) {
    val line = remember(label, value) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFAAD9BC)
                )
            ) {
                append("$label: ")
            }
            append(value)
        }
    }
    Text(
        text = line,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        ),
        color = Color(0xFFD8E0DC)
    )
}
