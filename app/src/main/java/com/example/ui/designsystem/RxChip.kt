package com.example.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

/**
 * Unified Neo-Glass selectable chip enforcing >= 48dp accessible touch target.
 */
@Composable
fun RxChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    icon: ImageVector? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val glass = RxTheme.glass
    val reduceMotion = RxTheme.reduceMotion
    val animSpec = if (reduceMotion) snap<androidx.compose.ui.graphics.Color>() else tween(140)

    val containerColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else glass.cardSurface,
        animationSpec = animSpec,
        label = "rx_chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
        animationSpec = animSpec,
        label = "rx_chip_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else glass.cardBorder,
        animationSpec = animSpec,
        label = "rx_chip_border"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RxCorners.SmallControl)
            .background(containerColor)
            .border(1.dp, borderColor, RxCorners.SmallControl)
            .clickable(
                role = Role.Checkbox,
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 11.dp, vertical = 7.dp)
            .let { base -> if (testTag != null) base.testTag(testTag) else base },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) contentColor else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
