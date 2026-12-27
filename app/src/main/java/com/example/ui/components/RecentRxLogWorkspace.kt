package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.ui.designsystem.RxEmptyStateCard
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.platform.PlatformHelpers
import com.example.ui.state.RecentFinalizedRx
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

/**
 * Clean Recent Rx Log following Card-vs-Inside-View discipline:
 * - Each list card shows only Patient / Diagnosis, Date/Time, and Med count pill (single tap target).
 * - Tapping any card opens [RxHistoryDetailScreen] owning Export PDF, Share, Copy, and Reload to Draft.
 */
@Composable
fun RecentRxLogWorkspace(
    recentRxs: List<RecentFinalizedRx>,
    onReloadDraft: (OpdPrescriptionDraft, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialSelectedRxId: String? = null,
    onExportPdf: ((RecentFinalizedRx) -> Unit)? = null
) {
    val ext = RxTheme.extended
    var searchQuery by remember { mutableStateOf("") }
    var selectedRxId by rememberSaveable(initialSelectedRxId) { mutableStateOf(initialSelectedRxId) }

    val selectedRx = remember(recentRxs, selectedRxId) {
        selectedRxId?.let { id -> recentRxs.firstOrNull { it.id == id } }
    }

    if (selectedRx != null) {
        RxHistoryDetailScreen(
            rx = selectedRx,
            onReloadDraft = { onReloadDraft(selectedRx.draft, selectedRx.patientName) },
            onExportPdf = onExportPdf?.let { export -> { export(selectedRx) } },
            onBack = {
                if (initialSelectedRxId != null) {
                    onBack()
                } else {
                    selectedRxId = null
                }
            },
            modifier = modifier
        )
        return
    }

    val filteredRxs = remember(recentRxs, searchQuery) {
        if (searchQuery.isBlank()) {
            recentRxs
        } else {
            recentRxs.filter { rx ->
                rx.patientName.contains(searchQuery, ignoreCase = true) ||
                    rx.diagnosisLabel.contains(searchQuery, ignoreCase = true) ||
                    rx.specialty.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("recent_rx_log_workspace")
    ) {
        CompactWorkspaceTopBar(
            title = "Recent Rx",
            onBack = onBack,
            backTestTag = "recent_rx_back_button",
            titleBadge = {
                RxStatusBadge(
                    text = "${recentRxs.size}",
                    tone = RxStatusTone.NEUTRAL,
                    monospace = true
                )
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(RxSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.md)
        ) {
            item(key = "recent_rx_search", contentType = "search_bar") {
                RxSearchBar(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search patient name or diagnosis…",
                    inputTestTag = "recent_rx_search_input",
                    clearButtonTestTag = "recent_rx_search_clear"
                )
            }

            if (filteredRxs.isEmpty()) {
                item(key = "recent_rx_empty", contentType = "empty_state") {
                    RxEmptyStateCard(
                        title = "No signed-off prescriptions yet",
                        subtitle = "Approved OPD prescriptions are saved locally on this device for instant PDF export and recall.",
                        icon = Icons.Rounded.DateRange
                    )
                }
            } else {
                items(
                    items = filteredRxs,
                    key = { it.id },
                    contentType = { "recent_rx_card" }
                ) { rx ->
                    RecentRxLogCard(
                        rx = rx,
                        onClick = { selectedRxId = rx.id },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

/**
 * Scannable 2-line History Card (<= 3 data points, 1 primary tap target).
 */
@Composable
fun RecentRxLogCard(
    rx: RecentFinalizedRx,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val dateStr = remember(rx.timestamp) {
        android.text.format.DateFormat.format("dd MMM, hh:mm a", rx.timestamp).toString()
    }

    RxGlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recent_rx_card_${rx.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rx.patientName.ifBlank { "OPD Patient" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = RxSpacing.sm)
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = ext.inkMuted,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rx.diagnosisLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = RxSpacing.sm)
                )
                RxStatusBadge(
                    text = "${rx.itemCount} meds",
                    tone = RxStatusTone.SUCCESS,
                    monospace = true
                )
            }
        }
    }
}

/**
 * Dedicated Inside-View for a finalized OPD prescription record.
 * Owns formatted preview + bottom action bar (Export PDF, Share, Copy, Reload to Draft).
 */
@Composable
fun RxHistoryDetailScreen(
    rx: RecentFinalizedRx,
    onReloadDraft: () -> Unit,
    onExportPdf: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val glass = RxTheme.glass
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val toastController = LocalToastController.current
    val dateStr = remember(rx.timestamp) {
        android.text.format.DateFormat.format("dd MMM yyyy · hh:mm a", rx.timestamp).toString()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("rx_history_detail_screen")
    ) {
        CompactWorkspaceTopBar(
            title = stringResource(R.string.rx_history_detail_title),
            onBack = onBack,
            backTestTag = "rx_history_detail_back_button",
            titleBadge = {
                RxStatusBadge(
                    text = "${rx.itemCount} meds",
                    tone = RxStatusTone.SUCCESS,
                    monospace = true
                )
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(RxSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.md)
        ) {
            RxGlassCard(
                contentPadding = PaddingValues(RxSpacing.lg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = rx.patientName.ifBlank { "OPD Patient" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = rx.diagnosisLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary
                    )
                    Text(
                        text = "$dateStr · ${rx.specialty}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = ext.inkMuted
                    )
                }
            }

            RxGlassCard(
                contentPadding = PaddingValues(RxSpacing.lg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)) {
                    Text(
                        text = "Formatted OPD Prescription",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.inkSecondary
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    Text(
                        text = rx.formattedText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = colorScheme.onSurface
                    )
                }
            }
        }

        Surface(
            color = glass.elevatedSurface,
            border = BorderStroke(1.dp, glass.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.md),
                verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(rx.formattedText))
                            toastController.show(
                                title = "Prescription copied",
                                subtitle = rx.patientName.ifBlank { rx.diagnosisLabel },
                                tone = ToastTone.SUCCESS
                            )
                        },
                        shape = RxCorners.Input,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("rx_detail_copy_button")
                    ) {
                        Text(stringResource(R.string.action_copy), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            PlatformHelpers.sharePlainText(
                                context = context,
                                subject = "OPD Prescription - ${rx.patientName}",
                                text = rx.formattedText,
                                chooserTitle = "Share Prescription"
                            )
                        },
                        shape = RxCorners.Input,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("rx_detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_share), maxLines = 1)
                    }

                    if (onExportPdf != null) {
                        OutlinedButton(
                            onClick = onExportPdf,
                            shape = RxCorners.Input,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("rx_detail_pdf_button")
                        ) {
                            Text(stringResource(R.string.action_export_pdf), maxLines = 1)
                        }
                    }
                }

                Button(
                    onClick = onReloadDraft,
                    shape = RxCorners.Input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("rx_detail_reload_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_reload_draft),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
