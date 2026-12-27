package com.example.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

/**
 * Applies the unified Architectural Stone / Matte Carbon canvas background.
 */
fun Modifier.rxCanvasBackground(): Modifier = composed {
    background(color = MaterialTheme.colorScheme.background)
}

/**
 * Unified architectural surface primitive.
 * - Flat frosted surface (`RxTheme.glass.cardSurface`) with 1dp hairline border.
 * - Zero heavy shadows (architectural Swiss clinical precision).
 */
@Composable
fun RxGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    shape: Shape = RxCorners.Card,
    containerColor: Color = RxTheme.glass.cardSurface,
    borderColor: Color = if (highlighted) RxTheme.glass.highlightBorder else RxTheme.glass.cardBorder,
    shadowElevation: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    mergeSemantics: Boolean = onClick != null,
    content: @Composable ColumnScope.() -> Unit
) {
    val reduceMotion = RxTheme.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed && !reduceMotion) 0.99f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.85f, stiffness = 600f),
        label = "rx_glass_card_scale"
    )

    val cardModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .let { base ->
            if (mergeSemantics) base.semantics(mergeDescendants = true) {} else base
        }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = shadowElevation,
            modifier = cardModifier
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = shadowElevation,
            modifier = cardModifier
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}
