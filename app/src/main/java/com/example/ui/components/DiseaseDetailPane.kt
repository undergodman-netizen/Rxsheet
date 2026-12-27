package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.Drug
import com.example.domain.model.SuggestedGeneric
import com.example.ui.atlas.ClinicalVisualAtlasRegistry
import com.example.ui.designsystem.RxShimmerSkeletonList
import com.example.ui.state.ClinicalAssessmentUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

/**
 * Unified 2-tab Disease Profile screen (`Rx Pad` | `Clinical Guide`) sharing the exact same
 * calm Swiss-clinical layout as [QuickRxDiseaseDetailPane].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiseaseDetailPane(
    uiState: ClinicalAssessmentUiState,
    condition: BodhiConditionMatch,
    onBack: () -> Unit,
    onOpenPatientContextSheet: () -> Unit,
    onSelectSubtype: (BodhiConditionMatch) -> Unit,
    onToggleSymptomForAssessment: (String) -> Unit,
    onToggleInvestigationInDraft: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onAddAllRecommendedLabsToDraft: () -> Unit,
    onSelectGeneric: (SuggestedGeneric) -> Unit,
    onClearSelectedGeneric: () -> Unit,
    onSwapToSafeGeneric: (SuggestedGeneric, SuggestedGeneric) -> Unit,
    onSelectBrandDrug: (Drug) -> Unit,
    onAddBrandToPrescription: (SuggestedGeneric, Drug) -> Unit,
    onAddGenericToPrescription: (SuggestedGeneric) -> Unit,
    @Suppress("UNUSED_PARAMETER") onProceedToTreatment: () -> Unit,
    onOpenPrescriptionBuilder: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") startOnTreatment: Boolean = false,
    matchedOpdTemplateId: Long? = null,
    matchedOpdTemplateLabel: String? = null,
    onOpenOpdProtocol: ((Long) -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    var activeTab by rememberSaveable(condition.conditionId) {
        mutableStateOf(DiseaseViewTab.RX_PAD)
    }
    var showVisualAtlasViewer by rememberSaveable(condition.conditionId) {
        mutableStateOf(false)
    }
    val visualAtlasEntry = remember(condition.name, condition.specialty) {
        ClinicalVisualAtlasRegistry.findForCondition(condition.name, condition.specialty)
    }

    val isUsingInspected = uiState.inspectedCondition?.conditionId == condition.conditionId
    val subtypes = if (isUsingInspected && uiState.inspectedConditionSubtypes.isNotEmpty()) {
        uiState.inspectedConditionSubtypes
    } else {
        uiState.conditionSubtypes.ifEmpty { uiState.inspectedConditionSubtypes }
    }
    val evidence = uiState.inspectedConditionEvidence
    val generics = if (isUsingInspected && uiState.inspectedConditionGenerics.isNotEmpty()) {
        uiState.inspectedConditionGenerics
    } else {
        uiState.suggestedGenerics.ifEmpty { uiState.inspectedConditionGenerics }
    }
    val guidance = if (isUsingInspected && uiState.inspectedConditionManagement != null) {
        uiState.inspectedConditionManagement
    } else {
        uiState.managementGuidance ?: uiState.inspectedConditionManagement
    }
    val safetyMap = if (isUsingInspected && uiState.inspectedConditionGenericSafety.isNotEmpty()) {
        uiState.inspectedConditionGenericSafety
    } else {
        uiState.genericSafetyEvaluations.ifEmpty { uiState.inspectedConditionGenericSafety }
    }

    val recommendedLabs = remember(condition.loincLabs, guidance) {
        (condition.loincLabs + guidance?.recommendedInvestigations.orEmpty())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    val adviceItems = remember(guidance) {
        (guidance?.nonPharmacologicalAdvice.orEmpty() + guidance?.dietAndHydration.orEmpty())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    val precautionItems = remember(guidance) {
        guidance?.precautionsAndRedFlags.orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    val rxCount = uiState.prescriptionDraft?.items?.size ?: 0
    val selectedSymptomNorms = remember(uiState.selectedSymptoms) {
        uiState.selectedSymptoms.map { it.normalizedName }.toSet()
    }
    val negativeSymptomNorms = remember(uiState.negativeSymptoms) {
        uiState.negativeSymptoms.map { it.normalizedName }.toSet()
    }

    val isEmergency = condition.triageLevel.equals("EMERGENCY", ignoreCase = true) ||
        condition.clinicalSummary.contains("emergency", ignoreCase = true)
    val isWorrisome = !isEmergency && (
        condition.triageLevel.contains("WORRISOME", ignoreCase = true) ||
            condition.clinicalSummary.contains("worrisome", ignoreCase = true)
        )
    val resolvedTriageLabel = remember(condition.triageLevel, isEmergency, isWorrisome) {
        when {
            isEmergency -> "Emergency Triage"
            isWorrisome -> "Worrisome Triage"
            condition.triageLevel.isNotBlank() -> "OPD Managed"
            else -> ""
        }
    }

    // Unified Indian Market Brands & Safety Sheet
    uiState.selectedGeneric?.let { tappedGeneric ->
        GenericBrandsBottomSheet(
            generic = tappedGeneric,
            resolution = uiState.brandResolution,
            isLoading = uiState.isLoadingBrands,
            addedBrandIds = uiState.prescriptionDraft?.items?.mapNotNull { it.brandId }?.toSet().orEmpty(),
            isGenericAdded = uiState.prescriptionDraft?.items?.any {
                it.genericName.equals(tappedGeneric.genericName, ignoreCase = true)
            } == true,
            safetyEvaluation = safetyMap[tappedGeneric.id],
            onAddGeneric = { onAddGenericToPrescription(tappedGeneric) },
            onAddBrand = { drug -> onAddBrandToPrescription(tappedGeneric, drug) },
            onSwapToSafeGeneric = { safeAlt -> onSwapToSafeGeneric(tappedGeneric, safeAlt) },
            onOpenBrandDetail = { drug ->
                onClearSelectedGeneric()
                onSelectBrandDrug(drug)
            },
            onDismiss = onClearSelectedGeneric
        )
    }

    if (showVisualAtlasViewer && visualAtlasEntry != null) {
        ClinicalVisualAtlasViewerDialog(
            entry = visualAtlasEntry,
            onDismiss = { showVisualAtlasViewer = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surface)
            .testTag("disease_detail_pane")
    ) {
        CompactWorkspaceTopBar(
            title = condition.name,
            onBack = onBack,
            backTestTag = "disease_detail_back_button",
            backContentDescription = stringResource(R.string.cd_navigate_back),
            actions = {
                PatientContextPill(
                    patientContext = uiState.patientContext,
                    onClick = onOpenPatientContextSheet
                )
                if (rxCount > 0) {
                    QuietRxIconButton(
                        rxItemCount = rxCount,
                        onClick = onOpenPrescriptionBuilder,
                        showWhenEmpty = false,
                        contentDescription = "Open active prescription draft",
                        testTag = "disease_quiet_rx_button"
                    )
                }
            }
        )

        RxPadTwoTabBar(
            activeTab = activeTab,
            onSelectTab = { activeTab = it }
        )

        if (subtypes.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.surface)
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = RxSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(subtypes, key = { "sub_pill_${it.conditionId}" }) { sub ->
                    val isSelected = sub.conditionId == condition.conditionId
                    val isParent = sub.parentConditionNorm == null
                    Surface(
                        onClick = { onSelectSubtype(sub) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colorScheme.primary else colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isParent) "All ${sub.name}" else sub.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colorScheme.surface),
            contentPadding = PaddingValues(bottom = RxSpacing.xxl)
        ) {
            when (activeTab) {
                DiseaseViewTab.RX_PAD -> {
                    // Quick jump to curated Indian OPD Rx Pad when one matches this BODHI condition
                    if (matchedOpdTemplateId != null && onOpenOpdProtocol != null) {
                        item(key = "bodhi_opd_protocol_jump") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colorScheme.primaryContainer.copy(alpha = 0.35f))
                                    .clickable { onOpenOpdProtocol(matchedOpdTemplateId) }
                                    .padding(horizontal = RxSpacing.lg, vertical = 12.dp)
                                    .testTag("bodhi_open_opd_protocol_card"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.rx_pad_opd_protocol_available),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = colorScheme.primary
                                    )
                                    if (!matchedOpdTemplateLabel.isNullOrBlank()) {
                                        Text(
                                            text = matchedOpdTemplateLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open Indian OPD protocol",
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    // Show concise red-flag warning banner on Rx Pad when emergency/red flags exist
                    if (condition.redFlags.isNotBlank()) {
                        item(key = "rx_pad_red_flags_banner") {
                            ClinicalGuideAlertStrip(
                                title = "Red Flags",
                                body = condition.redFlags,
                                isCritical = isEmergency
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (visualAtlasEntry != null) {
                        item(key = "bodhi_rx_pad_visual_atlas_peek") {
                            ClinicalVisualPeekStrip(
                                entry = visualAtlasEntry,
                                onInspect = { showVisualAtlasViewer = true }
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (uiState.isLoadingDiseaseDetail && generics.isEmpty()) {
                        item(key = "rx_pad_loading") {
                            RxShimmerSkeletonList(rowCount = 4)
                        }
                    } else if (generics.isEmpty()) {
                        item(key = "empty_disease_generics") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.xl),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.rx_pad_no_regimens_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.rx_pad_no_regimens_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.inkMuted
                                )
                            }
                        }
                    } else {
                        item(key = "bodhi_rx_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RxSpacing.lg, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.rx_pad_section_take_home),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = colorScheme.primary
                                )
                                Text(
                                    text = "${generics.size} regimens",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.inkMuted
                                )
                            }
                        }

                        itemsIndexed(
                            items = generics,
                            key = { _, gen -> "disease_gen_${gen.id}" }
                        ) { index, generic ->
                            val isInDraft = uiState.prescriptionDraft?.items?.any {
                                it.genericName.equals(generic.genericName, ignoreCase = true)
                            } == true
                            BodhiRegimenRxRow(
                                generic = generic,
                                isInDraft = isInDraft,
                                safetyEvaluation = safetyMap[generic.id],
                                onClick = { onSelectGeneric(generic) },
                                modifier = Modifier.animateItem()
                            )
                            if (index < generics.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = RxSpacing.lg),
                                    thickness = 0.5.dp,
                                    color = ext.subtleOutline.copy(alpha = 0.65f)
                                )
                            }
                        }

                        item(key = "bodhi_rx_bottom_spacer") {
                            Spacer(modifier = Modifier.navigationBarsPadding())
                        }
                    }
                }

                DiseaseViewTab.CLINICAL_GUIDE -> {
                    item(key = "guide_summary_and_meta") {
                        val metaLine = remember(condition.specialty, condition.acuityType, resolvedTriageLabel) {
                            listOf(condition.specialty.trim(), condition.acuityType.trim(), resolvedTriageLabel)
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .joinToString(" · ")
                        }
                        ClinicalGuideEditorialSection(title = "Overview & Triage") {
                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        isEmergency -> colorScheme.error
                                        isWorrisome -> ext.amberAccent
                                        else -> ext.inkSecondary
                                    }
                                )
                            }
                            val summary = condition.clinicalSummary.trim()
                            if (summary.isNotBlank() && !summary.equals(metaLine, ignoreCase = true)) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp
                                    ),
                                    color = colorScheme.onSurface
                                )
                            }
                            if (condition.secondarySpecialties.isNotEmpty()) {
                                ClinicalGuideKeyValueLine(
                                    label = "Co-Managing",
                                    value = condition.secondarySpecialties.joinToString(", ")
                                )
                            }
                            if (condition.conditionSynonyms.isNotEmpty()) {
                                ClinicalGuideKeyValueLine(
                                    label = "Also known as",
                                    value = condition.conditionSynonyms.joinToString(", ")
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                    }

                    if (visualAtlasEntry != null) {
                        item(key = "bodhi_guide_visual_atlas_card") {
                            ClinicalVisualAtlasGuideCard(
                                entry = visualAtlasEntry,
                                onInspect = { showVisualAtlasViewer = true }
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (condition.redFlags.isNotBlank()) {
                        item(key = "guide_red_flags") {
                            ClinicalGuideAlertStrip(
                                title = "Red Flags & Escalation",
                                body = condition.redFlags,
                                isCritical = isEmergency
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (evidence.isNotEmpty()) {
                        item(key = "guide_symptoms") {
                            ClinicalGuideEditorialSection(title = "Key Presenting Symptoms (${evidence.size})") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    evidence.forEach { item ->
                                        val norm = item.symptomName.trim().lowercase()
                                        val isMatched = norm in selectedSymptomNorms
                                        val isRuledOut = norm in negativeSymptomNorms
                                        Surface(
                                            onClick = { onToggleSymptomForAssessment(item.symptomName) },
                                            shape = RxCorners.SmallControl,
                                            color = when {
                                                isMatched -> colorScheme.primaryContainer
                                                isRuledOut -> ext.dangerTint.copy(alpha = 0.45f)
                                                item.isStrongPredictor -> colorScheme.surfaceContainerHigh
                                                else -> colorScheme.surfaceContainerLow
                                            },
                                            border = BorderStroke(
                                                width = 0.75.dp,
                                                color = when {
                                                    isMatched -> colorScheme.primary
                                                    isRuledOut -> colorScheme.error.copy(alpha = 0.5f)
                                                    else -> colorScheme.outlineVariant
                                                }
                                            )
                                        ) {
                                            Text(
                                                text = item.symptomName,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (item.isStrongPredictor || isMatched) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    }
                                                ),
                                                color = when {
                                                    isMatched -> colorScheme.onPrimaryContainer
                                                    isRuledOut -> colorScheme.error
                                                    else -> colorScheme.onSurface
                                                },
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (recommendedLabs.isNotEmpty() || !guidance?.followUpPlan.isNullOrBlank()) {
                        item(key = "guide_labs") {
                            val selectedDraftLabs = uiState.prescriptionDraft?.investigations.orEmpty()
                            ClinicalGuideEditorialSection(title = "Recommended Investigations") {
                                recommendedLabs.forEach { lab ->
                                    val isOrdered = selectedDraftLabs.any { it.equals(lab, ignoreCase = true) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 38.dp)
                                            .clickable { onToggleInvestigationInDraft(lab) }
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ClinicalGuideBulletItem(
                                            text = lab,
                                            dotColor = if (isOrdered) colorScheme.primary else ext.inkMuted,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isOrdered) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Added to draft",
                                                tint = colorScheme.primary,
                                                modifier = Modifier
                                                    .padding(start = 8.dp)
                                                    .size(16.dp)
                                            )
                                        }
                                    }
                                }
                                guidance?.followUpPlan?.takeIf { it.isNotBlank() }?.let { followUp ->
                                    ClinicalGuideKeyValueLine(
                                        label = "Follow-up",
                                        value = followUp.trim()
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (adviceItems.isNotEmpty() || precautionItems.isNotEmpty()) {
                        item(key = "guide_supportive_care") {
                            ClinicalGuideEditorialSection(title = "Supportive Care & Precautions") {
                                adviceItems.forEach { tip ->
                                    ClinicalGuideBulletItem(
                                        text = tip,
                                        dotColor = colorScheme.primary
                                    )
                                }
                                precautionItems.forEach { precaution ->
                                    ClinicalGuideBulletItem(
                                        text = precaution,
                                        dotColor = ext.amberAccent
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    item(key = "guide_bottom_spacer") {
                        Spacer(modifier = Modifier.navigationBarsPadding())
                    }
                }
            }
        }
    }
}
