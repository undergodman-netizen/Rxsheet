package com.example.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.common.UiResourceState
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

/**
 * Unified state container rendering Loading, Empty, Error (with Retry), or Content
 * with reduce-motion aware transitions.
 */
@Composable
fun <T> RxStateView(
    state: UiResourceState<T>,
    emptyTitle: String,
    emptySubtitle: String,
    modifier: Modifier = Modifier,
    emptyIcon: ImageVector = Icons.Rounded.Info,
    onRetry: (() -> Unit)? = null,
    content: @Composable (T) -> Unit
) {
    val reduceMotion = RxTheme.reduceMotion

    AnimatedContent(
        targetState = state,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            }
        },
        label = "rx_state_view",
        modifier = modifier
    ) { current ->
        when (current) {
            is UiResourceState.Loading -> {
                RxShimmerSkeletonList(rowCount = 4)
            }

            is UiResourceState.Empty -> {
                RxEmptyStateCard(
                    title = emptyTitle,
                    subtitle = current.message.ifBlank { emptySubtitle },
                    icon = emptyIcon
                )
            }

            is UiResourceState.Error -> {
                RxErrorStateCard(
                    message = current.message,
                    onRetry = onRetry
                )
            }

            is UiResourceState.Success -> {
                content(current.data)
            }
        }
    }
}

@Composable
fun RxEmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    RxGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.xl),
        contentPadding = PaddingValues(RxSpacing.xl)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(RxSpacing.xs))
                Button(
                    onClick = onAction,
                    shape = RxCorners.Input,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(actionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onSecondaryAction,
                    shape = RxCorners.Input,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}

@Composable
fun RxErrorStateCard(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    RxGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.xl),
        borderColor = ext.emergencyBorder,
        contentPadding = PaddingValues(RxSpacing.xl)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(RxSpacing.xs))
                Button(
                    onClick = onRetry,
                    shape = RxCorners.Input
                ) {
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
    }
}
