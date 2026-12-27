package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.designsystem.RxChip
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxMonoStyles
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

@Composable
fun EditorialHairlineDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp
) {
    HorizontalDivider(
        modifier = if (startIndent > 0.dp) modifier.padding(start = startIndent) else modifier,
        thickness = 1.dp,
        color = RxTheme.extended.subtleOutline
    )
}

@Composable
fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(RxSpacing.sm))
            trailingContent()
        } else if (!trailingText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(RxSpacing.sm))
            Text(
                text = trailingText,
                style = RxMonoStyles.Telemetry,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun EditorialSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    inputTestTag: String,
    clearButtonTestTag: String,
    onClear: () -> Unit,
    clearContentDescription: String,
    modifier: Modifier = Modifier,
    trailingTelemetry: String? = null
) {
    RxSearchBar(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        inputTestTag = inputTestTag,
        clearButtonTestTag = clearButtonTestTag,
        onClear = onClear,
        clearContentDescription = clearContentDescription,
        trailingTelemetry = trailingTelemetry,
        modifier = modifier
    )
}

@Composable
fun EditorialFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    RxChip(
        label = label,
        selected = selected,
        onClick = onClick,
        testTag = testTag,
        icon = icon,
        modifier = modifier
    )
}

@Composable
fun EditorialStatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
    borderColor: Color? = null
) {
    RxStatusBadge(
        text = text,
        containerColor = containerColor,
        contentColor = contentColor,
        borderColor = borderColor,
        monospace = monospace,
        modifier = modifier
    )
}

@Composable
fun EditorialHeaderActionButton(
    label: String,
    icon: ImageVector,
    contentDescription: String?,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val glass = RxTheme.glass
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RxCorners.SmallControl,
        color = glass.cardSurface,
        border = BorderStroke(1.dp, glass.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun EditorialBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    useMonoFont: Boolean = false,
    borderColor: Color? = null
) {
    RxStatusBadge(
        text = text,
        containerColor = containerColor,
        contentColor = contentColor,
        borderColor = borderColor,
        monospace = useMonoFont,
        modifier = modifier
    )
}

@Composable
fun SectionHeaderLabel(
    title: String,
    iconRes: Int? = null,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colorScheme.onSurface
        )
    }
}

/**
 * Standardized 52 dp Neo-Glass frosted top bar for all secondary RxSheet workspaces.
 */
@Composable
fun CompactWorkspaceTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    backTestTag: String? = null,
    backContentDescription: String = stringResource(R.string.action_back),
    titleBadge: (@Composable () -> Unit)? = null,
    actions: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val glass = RxTheme.glass
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(glass.elevatedSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(
                    start = if (onBack != null) 4.dp else 16.dp,
                    end = 12.dp,
                    top = 4.dp,
                    bottom = 4.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .let { base -> if (backTestTag != null) base.testTag(backTestTag) else base }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = backContentDescription,
                        tint = colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                titleBadge?.invoke()
            }

            if (actions != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = actions
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = glass.cardBorder)
    }
}

/**
 * Quiet, secondary top-bar prescription icon button with an optional count pill.
 * Replaces intrusive sticky bottom bars while keeping Rx drafting one tap away.
 */
@Composable
fun QuietRxIconButton(
    rxItemCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAdded: Boolean = false,
    showWhenEmpty: Boolean = false,
    contentDescription: String = "Open active prescription",
    testTag: String = "quiet_rx_icon_button"
) {
    if (!showWhenEmpty && rxItemCount <= 0 && !isAdded) return
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val glass = RxTheme.glass
    val tint = when {
        isAdded -> ext.verifiedGreen
        rxItemCount > 0 -> colorScheme.primary
        else -> colorScheme.onSurfaceVariant
    }
    val containerColor = when {
        isAdded -> ext.verifiedMint
        rxItemCount > 0 -> colorScheme.primaryContainer.copy(alpha = 0.72f)
        else -> glass.cardSurface
    }
    val borderColor = when {
        isAdded -> ext.successBorder
        rxItemCount > 0 -> colorScheme.primary.copy(alpha = 0.35f)
        else -> glass.cardBorder
    }

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = RxCorners.SmallControl,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isAdded) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                } else if (rxItemCount > 0) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_clinical_notes),
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (rxItemCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = if (isAdded) ext.verifiedGreen else colorScheme.primary
                    ) {
                        Text(
                            text = rxItemCount.toString(),
                            style = RxMonoStyles.Telemetry.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

