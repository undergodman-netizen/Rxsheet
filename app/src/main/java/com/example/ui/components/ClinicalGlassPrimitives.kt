package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme
import kotlinx.coroutines.delay

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RxCorners.Card,
    containerColor: Color = RxTheme.glass.cardSurface,
    borderColor: Color = RxTheme.glass.cardBorder,
    elevation: Dp = RxTheme.glass.cardShadowElevation,
    content: @Composable () -> Unit
) {
    RxGlassCard(
        modifier = modifier,
        shape = shape,
        containerColor = containerColor,
        borderColor = borderColor,
        shadowElevation = elevation
    ) {
        content()
    }
}

@Composable
fun TactilePressScale(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = androidx.compose.material3.ripple(),
            enabled = enabled,
            role = role,
            onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

// ============================================================================
// TOAST NOTIFICATION SYSTEM (Respects LocalReduceMotion)
// ============================================================================

enum class ToastTone { SUCCESS, WARNING, ERROR, INFO }

data class ToastMessage(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val subtitle: String? = null,
    val tone: ToastTone = ToastTone.SUCCESS,
    val durationMs: Long = 3000L
)

class ToastController {
    val messages = mutableStateListOf<ToastMessage>()

    fun show(title: String, subtitle: String? = null, tone: ToastTone = ToastTone.SUCCESS) {
        val msg = ToastMessage(title = title, subtitle = subtitle, tone = tone)
        messages.add(msg)
    }

    fun dismiss(id: Long) {
        messages.removeAll { it.id == id }
    }
}

val LocalToastController = staticCompositionLocalOf { ToastController() }

@Composable
fun StackedToastHost(
    controller: ToastController,
    modifier: Modifier = Modifier
) {
    val reduceMotion = RxTheme.reduceMotion
    val glass = RxTheme.glass

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        controller.messages.takeLast(3).forEach { toast ->
            LaunchedEffect(toast.id) {
                delay(toast.durationMs)
                controller.dismiss(toast.id)
            }

            AnimatedVisibility(
                visible = true,
                enter = if (reduceMotion) fadeIn(snap()) else slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = if (reduceMotion) fadeOut(snap()) else slideOutVertically(targetOffsetY = { -it }) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = glass.elevatedSurface,
                    border = BorderStroke(1.dp, glass.cardBorder),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { controller.dismiss(toast.id) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val icon = when (toast.tone) {
                            ToastTone.SUCCESS -> Icons.Rounded.CheckCircle
                            ToastTone.WARNING -> Icons.Rounded.Warning
                            ToastTone.ERROR -> Icons.Rounded.Warning
                            ToastTone.INFO -> Icons.Rounded.Info
                        }
                        val tint = when (toast.tone) {
                            ToastTone.SUCCESS -> RxTheme.extended.verifiedGreen
                            ToastTone.WARNING -> RxTheme.extended.amberAccent
                            ToastTone.ERROR -> MaterialTheme.colorScheme.error
                            ToastTone.INFO -> MaterialTheme.colorScheme.primary
                        }

                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )

                        Column {
                            Text(
                                text = toast.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!toast.subtitle.isNullOrBlank()) {
                                Text(
                                    text = toast.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
