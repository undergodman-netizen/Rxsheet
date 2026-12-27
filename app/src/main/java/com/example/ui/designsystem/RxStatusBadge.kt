package com.example.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxTheme

enum class RxStatusTone {
    NEUTRAL,
    PRIMARY,
    SUCCESS,
    WARNING,
    ERROR,
    INFO
}

/**
 * Unified accessible clinical status pill.
 * Supports an optional leading [icon] so clinical severity is never communicated by color alone.
 */
@Composable
fun RxStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: RxStatusTone = RxStatusTone.NEUTRAL,
    icon: ImageVector? = null,
    monospace: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    val (container, content, border) = when (tone) {
        RxStatusTone.NEUTRAL -> Triple(
            colorScheme.surfaceVariant,
            ext.inkSecondary,
            colorScheme.outlineVariant
        )
        RxStatusTone.PRIMARY -> Triple(
            colorScheme.primaryContainer,
            colorScheme.primary,
            colorScheme.primary.copy(alpha = 0.25f)
        )
        RxStatusTone.SUCCESS -> Triple(
            ext.successContainer,
            ext.successContent,
            ext.successBorder
        )
        RxStatusTone.WARNING -> Triple(
            ext.warningContainer,
            ext.warningContent,
            ext.warningBorder
        )
        RxStatusTone.ERROR -> Triple(
            ext.emergencyContainer,
            ext.emergencyContent,
            ext.emergencyBorder
        )
        RxStatusTone.INFO -> Triple(
            ext.infoContainer,
            ext.infoContent,
            ext.infoBorder
        )
    }

    RxStatusBadge(
        text = text,
        containerColor = container,
        contentColor = content,
        borderColor = border,
        icon = icon,
        monospace = monospace,
        modifier = modifier
    )
}

@Composable
fun RxStatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    icon: ImageVector? = null,
    monospace: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = borderColor?.let { BorderStroke(0.75.dp, it) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = if (monospace) {
                    RxMonoStyles.Telemetry.copy(fontWeight = FontWeight.Medium)
                } else {
                    MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                },
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
