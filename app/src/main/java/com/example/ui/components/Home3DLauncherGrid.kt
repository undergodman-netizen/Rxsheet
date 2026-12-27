package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.ui.designsystem.RxBottomSheet
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.state.HomeWorkspaceDestination
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

/**
 * Bright Neo-Glass Home Hub:
 * - Clean clinician header + quiet active Rx indicator
 * - Instant Formulary Omnibar (search 246k+ Indian brands/salts in <= 2 taps)
 * - Conditional Resume Active Prescription banner when a draft is in progress
 * - 4 focused pillars in a balanced 2x2 grid + AI Clinical Consult card
 */
@Composable
fun Home3DLauncherGrid(
    clinicianName: String,
    prescriptionDraft: OpdPrescriptionDraft?,
    recentRxCount: Int,
    onSelectDestination: (HomeWorkspaceDestination) -> Unit,
    modifier: Modifier = Modifier,
    onOpenActiveRx: (() -> Unit)? = null,
    onSearchFormulary: ((String) -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val activeRxItemCount = prescriptionDraft?.items?.size ?: 0

    var showMoreToolsSheet by remember { mutableStateOf(false) }
    var omnibarQuery by rememberSaveable { mutableStateOf("") }

    val submitOmnibarSearch: () -> Unit = {
        val trimmed = omnibarQuery.trim()
        if (onSearchFormulary != null) {
            onSearchFormulary(trimmed)
        } else {
            onSelectDestination(HomeWorkspaceDestination.DRUG_INDEX)
        }
        omnibarQuery = ""
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("home_3d_launcher_grid_root"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RxSpacing.xl, vertical = RxSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.lg)
        ) {
            // 1. Clean Clinician Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onBackground
                    )
                    Text(
                        text = clinicianName,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (activeRxItemCount > 0 && onOpenActiveRx != null) {
                    QuietRxIconButton(
                        rxItemCount = activeRxItemCount,
                        onClick = onOpenActiveRx,
                        contentDescription = "Open active prescription draft",
                        testTag = "home_quiet_rx_button"
                    )
                }
            }

            // 2. Instant Formulary Omnibar
            RxSearchBar(
                value = omnibarQuery,
                onValueChange = { omnibarQuery = it },
                placeholder = stringResource(R.string.hub_omnibar_placeholder),
                inputTestTag = "hub_formulary_omnibar_input",
                clearButtonTestTag = "hub_formulary_omnibar_clear",
                onSearch = submitOmnibarSearch
            )

            // 3. Conditional Resume Active Prescription Banner
            if (prescriptionDraft != null && activeRxItemCount > 0 && onOpenActiveRx != null) {
                ResumeActiveDraftBanner(
                    draft = prescriptionDraft,
                    onClick = onOpenActiveRx
                )
            }

            // 4. Four Focused Pillars (2x2 Grid) + AI Consult
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(RxSpacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.md)
                ) {
                    HomeIconTile(
                        title = "Quick OPD",
                        icon = Icons.Rounded.Check,
                        highlighted = false,
                        onClick = { onSelectDestination(HomeWorkspaceDestination.QUICK_OPD) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_quick_opd")
                    )
                    HomeIconTile(
                        title = "Dx / Symptoms",
                        icon = Icons.AutoMirrored.Rounded.List,
                        highlighted = true,
                        onClick = { onSelectDestination(HomeWorkspaceDestination.PROTOCOLS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_protocols")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.md)
                ) {
                    HomeIconTile(
                        title = "Drugs",
                        icon = Icons.Rounded.Search,
                        highlighted = false,
                        onClick = { onSelectDestination(HomeWorkspaceDestination.DRUG_INDEX) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_drug_index")
                    )
                    HomeIconTile(
                        title = "More Tools",
                        icon = Icons.Rounded.Build,
                        highlighted = false,
                        onClick = { showMoreToolsSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_more_tools")
                    )
                }

                AiConsultModeCard(
                    onClick = { onSelectDestination(HomeWorkspaceDestination.AI_CHAT) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tile_ai_chat")
                )
            }
        }
    }

    if (showMoreToolsSheet) {
        MoreToolsBottomSheet(
            activeRxItemCount = activeRxItemCount,
            recentRxCount = recentRxCount,
            onOpenActiveRx = onOpenActiveRx?.let { cb ->
                {
                    showMoreToolsSheet = false
                    cb()
                }
            },
            onSelectDestination = { dest ->
                showMoreToolsSheet = false
                onSelectDestination(dest)
            },
            onDismiss = { showMoreToolsSheet = false }
        )
    }
}

@Composable
private fun ResumeActiveDraftBanner(
    draft: OpdPrescriptionDraft,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val count = draft.items.size
    val countLabel = if (count == 1) {
        stringResource(R.string.hub_resume_draft_count_one)
    } else {
        stringResource(R.string.hub_resume_draft_count_many, count)
    }

    RxGlassCard(
        onClick = onClick,
        highlighted = true,
        containerColor = colorScheme.primaryContainer.copy(alpha = 0.45f),
        contentPadding = PaddingValues(horizontal = RxSpacing.lg, vertical = RxSpacing.md),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hub_resume_active_draft_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RxSpacing.md)
        ) {
            Surface(
                shape = RxCorners.Input,
                color = colorScheme.primary,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.hub_resume_draft_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    RxStatusBadge(
                        text = if (draft.isClinicianApproved) "Approved" else "Draft",
                        tone = if (draft.isClinicianApproved) RxStatusTone.SUCCESS else RxStatusTone.WARNING
                    )
                }
                Text(
                    text = "${draft.allDiagnosesLabel} · $countLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HomeIconTile(
    title: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val glass = RxTheme.glass

    RxGlassCard(
        onClick = onClick,
        highlighted = highlighted,
        containerColor = if (highlighted) colorScheme.primaryContainer else glass.cardSurface,
        borderColor = if (highlighted) colorScheme.primary.copy(alpha = 0.35f) else glass.cardBorder,
        contentPadding = PaddingValues(RxSpacing.lg),
        modifier = modifier.aspectRatio(1.12f)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RxCorners.Input,
                color = if (highlighted) colorScheme.primary else colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (highlighted) colorScheme.onPrimary else colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.size(10.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AiConsultModeCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    RxGlassCard(
        onClick = onClick,
        highlighted = true,
        contentPadding = PaddingValues(horizontal = RxSpacing.lg, vertical = RxSpacing.md),
        modifier = modifier.heightIn(min = 68.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RxSpacing.md)
        ) {
            Surface(
                shape = RxCorners.Input,
                color = colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.hub_ai_consult_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MoreToolsBottomSheet(
    activeRxItemCount: Int,
    recentRxCount: Int,
    onOpenActiveRx: (() -> Unit)?,
    onSelectDestination: (HomeWorkspaceDestination) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    RxBottomSheet(
        title = stringResource(R.string.hub_tools_sheet_title),
        onDismiss = onDismiss,
        sheetTestTag = "hub_more_tools_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            val opdDraftLabel = stringResource(R.string.more_tools_opd_draft)
            val rows = buildList {
                add(Triple("Pediatric Dose Calculator", null as String?, "more_tools_dose_calc" to { onSelectDestination(HomeWorkspaceDestination.DOSE_CALC) }))
                add(Triple("Safety Check", null as String?, "more_tools_safety_check" to { onSelectDestination(HomeWorkspaceDestination.SAFETY_CHECK) }))
                if (onOpenActiveRx != null) {
                    add(
                        Triple(
                            opdDraftLabel,
                            if (activeRxItemCount > 0) "$activeRxItemCount" else null,
                            "more_tools_opd_draft" to onOpenActiveRx
                        )
                    )
                }
                if (recentRxCount > 0) {
                    add(
                        Triple(
                            "Recent Rx Log",
                            "$recentRxCount",
                            "more_tools_recent_rx" to { onSelectDestination(HomeWorkspaceDestination.RECENT_RX) }
                        )
                    )
                }
                add(Triple("Profile & Settings", null as String?, "more_tools_profile" to { onSelectDestination(HomeWorkspaceDestination.PROFILE) }))
            }

            rows.forEachIndexed { index, (title, badge, tagAndAction) ->
                FlatToolRow(
                    title = title,
                    trailingBadge = badge,
                    onClick = tagAndAction.second,
                    testTag = tagAndAction.first
                )
                if (index < rows.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FlatToolRow(
    title: String,
    onClick: () -> Unit,
    trailingBadge: String? = null,
    testTag: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!trailingBadge.isNullOrBlank()) {
                RxStatusBadge(
                    text = trailingBadge,
                    tone = RxStatusTone.PRIMARY,
                    monospace = true
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = ext.inkMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
