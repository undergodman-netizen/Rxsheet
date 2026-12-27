package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.DaycareDrip
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.StatInjectable
import com.example.domain.clinical.TemplateDrug
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.CrossLinkTarget
import com.example.domain.model.Drug
import com.example.domain.model.GenericBrandResolution
import com.example.domain.model.JanAushadhiItem
import com.example.domain.model.SuggestedGeneric
import com.example.ui.atlas.ClinicalVisualAtlasRegistry
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme

private sealed interface RegimenEntry {
    val stableKey: String

    data class Injectable(val index: Int, val item: StatInjectable) : RegimenEntry {
        override val stableKey: String = "inj_${index}_${item.id}"
    }

    data class Drip(val index: Int, val item: DaycareDrip) : RegimenEntry {
        override val stableKey: String = "drip_${index}_${item.id}"
    }

    data class Procedure(val index: Int, val name: String) : RegimenEntry {
        override val stableKey: String = "proc_${index}_$name"
    }

    data class OralOrAdjuvant(val index: Int, val drug: TemplateDrug) : RegimenEntry {
        override val stableKey: String = "med_${index}_${drug.genericName}_${drug.doseStrength}"
    }
}

@Composable
fun QuickRxDiseaseDetailPane(
    template: OpdTemplate,
    patientContext: ClinicalPatientContext,
    patientName: String,
    onOpenPatientContext: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onBuildPrescription: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    rxItemCount: Int = 0,
    onOpenPrescriptionBuilder: () -> Unit = onBuildPrescription,
    linkedBodhiCondition: BodhiConditionMatch? = null,
    @Suppress("UNUSED_PARAMETER") differentialLinks: Map<String, CrossLinkTarget> = emptyMap(),
    inspectedTemplateDrug: TemplateDrug? = null,
    inspectedDrugBrands: GenericBrandResolution? = null,
    inspectedJanAushadhiMatches: List<JanAushadhiItem> = emptyList(),
    isLoadingDrugBrands: Boolean = false,
    addedBrandIds: Set<Long> = emptySet(),
    onInspectDrug: (TemplateDrug) -> Unit = {},
    onDismissDrugSheet: () -> Unit = {},
    onAddDrugToRx: (TemplateDrug, Drug?) -> Unit = { _, _ -> },
    onOpenDrugDetail: ((Long) -> Unit)? = null,
    onOpenBodhiCondition: ((Long) -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenDifferentialTarget: ((CrossLinkTarget) -> Unit)? = null,
    onDeleteCustom: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val haptics = LocalHapticFeedback.current
    val toastController = LocalToastController.current

    var activeTab by rememberSaveable(template.id) { mutableStateOf(DiseaseViewTab.RX_PAD) }
    var quickSelectedGenerics by rememberSaveable(template.id) { mutableStateOf(setOf<String>()) }
    var showVisualAtlasViewer by rememberSaveable(template.id) { mutableStateOf(false) }

    val visualAtlasEntry = remember(template.diagnosisName, template.caseCategory) {
        ClinicalVisualAtlasRegistry.findForCondition(template.diagnosisName, template.caseCategory)
    }

    val cleanTitle = remember(template.diagnosisName) {
        OpdProtocolChapters.formatCleanTitle(template.diagnosisName)
    }
    val chiefComplaints = remember(template.chiefComplaints, template.presentingSymptomsSummary) {
        OpdProtocolChapters.resolveChiefComplaints(template)
    }
    val associatedSymptoms = remember(template.associatedSymptoms, chiefComplaints) {
        val chiefSet = chiefComplaints.map { it.lowercase() }.toSet()
        template.associatedSymptoms
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.lowercase() !in chiefSet }
            .distinct()
    }
    val triageVitals = remember(template.triageVitals) {
        template.triageVitals.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val historyScreen = remember(template.historyScreen) {
        template.historyScreen.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val differentialDiagnoses = remember(template.differentialDiagnoses) {
        template.differentialDiagnoses.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val guidelineRefs = remember(template.guidelineRefs) {
        template.guidelineRefs.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    val allPrecautions = remember(template.redFlags) {
        template.redFlags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val allAdvice = remember(template.advice, template.dietAndHydration) {
        (template.advice + template.dietAndHydration)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    val resolvedLabs = remember(
        template.investigations,
        template.pointOfCareTests,
        template.immediateLabs,
        template.persistentLabs
    ) {
        (template.persistentLabs + template.pointOfCareTests + template.immediateLabs + template.investigations)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    val resolvedSafetyTrap = remember(template.injectableSafetyTrap, template.injectableTrapsToAvoid) {
        template.injectableSafetyTrap.ifBlank {
            template.injectableTrapsToAvoid.joinToString(" • ")
        }.trim()
    }
    val resolvedEscalation = remember(template.escalationLadderSummary, template.escalationLadder) {
        template.escalationLadderSummary.ifBlank {
            template.escalationLadder.joinToString(" → ") { step ->
                if (step.scenario.isNotBlank()) "${step.scenario}: ${step.regimen}" else step.regimen
            }
        }.trim()
    }

    val clinicEntries = remember(template) {
        buildList<RegimenEntry> {
            template.statInjectables.forEachIndexed { idx, inj ->
                add(RegimenEntry.Injectable(idx, inj))
            }
            template.daycareDrips.forEachIndexed { idx, drip ->
                add(RegimenEntry.Drip(idx, drip))
            }
            template.clinicProcedures.forEachIndexed { idx, proc ->
                if (proc.isNotBlank()) add(RegimenEntry.Procedure(idx, proc))
            }
        }
    }
    val primaryOralEntries = remember(template) {
        template.items
            .filter { it.isDefaultSelected }
            .mapIndexed { idx, drug -> RegimenEntry.OralOrAdjuvant(idx, drug) }
    }
    val optionalOralEntries = remember(template) {
        val offset = template.items.count { it.isDefaultSelected }
        template.items
            .filter { !it.isDefaultSelected }
            .mapIndexed { idx, drug -> RegimenEntry.OralOrAdjuvant(offset + idx, drug) }
    }
    val hasAnyRegimen = clinicEntries.isNotEmpty() ||
        primaryOralEntries.isNotEmpty() ||
        optionalOralEntries.isNotEmpty()

    if (inspectedTemplateDrug != null) {
        val suggestedGeneric = remember(inspectedTemplateDrug) {
            val searchTerms = (inspectedTemplateDrug.saltSearchKeys + inspectedTemplateDrug.canonicalSaltKey.split('|'))
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
            SuggestedGeneric(
                id = 0L,
                conditionId = 0L,
                genericName = inspectedTemplateDrug.genericName,
                normalizedGeneric = inspectedTemplateDrug.genericName.lowercase(),
                therapyLine = inspectedTemplateDrug.therapyRole.ifBlank { inspectedTemplateDrug.layer },
                dosageNote = inspectedTemplateDrug.indianShorthand.ifBlank {
                    listOf(
                        inspectedTemplateDrug.doseStrength,
                        inspectedTemplateDrug.frequency,
                        inspectedTemplateDrug.duration
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                },
                synonymSearchTerms = searchTerms
            )
        }
        val isGenericSelected = inspectedTemplateDrug.genericName.lowercase() in quickSelectedGenerics
        GenericBrandsBottomSheet(
            generic = suggestedGeneric,
            resolution = inspectedDrugBrands,
            isLoading = isLoadingDrugBrands,
            addedBrandIds = addedBrandIds,
            isGenericAdded = isGenericSelected,
            onAddGeneric = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onAddDrugToRx(inspectedTemplateDrug, null)
                quickSelectedGenerics = quickSelectedGenerics + inspectedTemplateDrug.genericName.lowercase()
                toastController.show(
                    title = "Added to draft",
                    subtitle = inspectedTemplateDrug.genericName,
                    tone = ToastTone.SUCCESS
                )
            },
            onAddBrand = { brand ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onAddDrugToRx(inspectedTemplateDrug, brand)
                quickSelectedGenerics = quickSelectedGenerics + inspectedTemplateDrug.genericName.lowercase()
                toastController.show(
                    title = "Added to draft",
                    subtitle = "${brand.name} (${inspectedTemplateDrug.genericName})",
                    tone = ToastTone.SUCCESS
                )
            },
            onOpenBrandDetail = { brand ->
                onDismissDrugSheet()
                onOpenDrugDetail?.invoke(brand.id)
            },
            onDismiss = onDismissDrugSheet,
            janAushadhiMatches = inspectedJanAushadhiMatches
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
            title = cleanTitle,
            onBack = onBack,
            backTestTag = "disease_detail_back_button",
            backContentDescription = stringResource(R.string.cd_navigate_back),
            actions = {
                PatientContextPill(
                    patientContext = patientContext,
                    patientName = patientName,
                    onClick = onOpenPatientContext
                )
                if (onDeleteCustom != null) {
                    IconButton(
                        onClick = onDeleteCustom,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("disease_detail_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete_template),
                            tint = colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (rxItemCount > 0) {
                    QuietRxIconButton(
                        rxItemCount = rxItemCount,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenPrescriptionBuilder()
                        },
                        showWhenEmpty = false,
                        contentDescription = "Open active prescription draft",
                        testTag = "disease_detail_build_rx_button"
                    )
                }
            }
        )

        RxPadTwoTabBar(
            activeTab = activeTab,
            onSelectTab = { activeTab = it }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colorScheme.surface),
            contentPadding = PaddingValues(bottom = RxSpacing.xxl)
        ) {
            when (activeTab) {
                DiseaseViewTab.RX_PAD -> {
                    if (chiefComplaints.isNotEmpty()) {
                        item(key = "rx_pad_presentation_strip") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colorScheme.surfaceContainerLow)
                                    .padding(horizontal = RxSpacing.lg, vertical = 12.dp)
                                    .testTag("protocol_rx_presentation_strip"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val headerMeta = remember(template.caseCategory, template.icd10Code, template.acuity) {
                                    listOf(
                                        template.caseCategory.trim(),
                                        template.icd10Code.trim(),
                                        template.acuity.trim()
                                    ).filter { it.isNotEmpty() }.joinToString(" · ")
                                }
                                if (headerMeta.isNotBlank()) {
                                    Text(
                                        text = headerMeta,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.2.sp
                                        ),
                                        color = colorScheme.primary
                                    )
                                }
                                Text(
                                    text = chiefComplaints.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp
                                    ),
                                    color = colorScheme.onSurface
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                        }
                    }

                    if (visualAtlasEntry != null) {
                        item(key = "rx_pad_visual_atlas_peek") {
                            ClinicalVisualPeekStrip(
                                entry = visualAtlasEntry,
                                onInspect = { showVisualAtlasViewer = true }
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (!hasAnyRegimen) {
                        item(key = "regimen_empty") {
                            Text(
                                text = stringResource(R.string.rx_pad_empty_protocol),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.inkMuted,
                                modifier = Modifier.padding(horizontal = RxSpacing.lg, vertical = RxSpacing.xl)
                            )
                        }
                    } else {
                        // Zone 1: Clinic / STAT Injections, Drips & Nebulization
                        if (clinicEntries.isNotEmpty()) {
                            itemsIndexed(
                                items = clinicEntries,
                                key = { _, entry -> entry.stableKey }
                            ) { index, entry ->
                                when (entry) {
                                    is RegimenEntry.Injectable -> {
                                        val inj = entry.item
                                        val templateDrug = remember(inj) { inj.toTemplateDrug() }
                                        val display = remember(inj) { buildInjectableRxDisplay(inj) }
                                        val isInDraft = inj.genericName.lowercase() in quickSelectedGenerics
                                        ClinicRxPadRow(
                                            display = display,
                                            isInDraft = isInDraft,
                                            testTag = "regimen_inj_${inj.id}",
                                            onInspect = { onInspectDrug(templateDrug) }
                                        )
                                    }

                                    is RegimenEntry.Drip -> {
                                        val drip = entry.item
                                        val templateDrug = remember(drip) { drip.toTemplateDrug() }
                                        val display = remember(drip) { buildDripRxDisplay(drip) }
                                        val isInDraft = drip.protocolName.lowercase() in quickSelectedGenerics
                                        ClinicRxPadRow(
                                            display = display,
                                            isInDraft = isInDraft,
                                            testTag = "regimen_drip_${drip.id}",
                                            onInspect = { onInspectDrug(templateDrug) }
                                        )
                                    }

                                    is RegimenEntry.Procedure -> {
                                        val display = remember(entry.name) {
                                            ClinicRxDisplay(
                                                prefix = "",
                                                name = entry.name.trim(),
                                                volumeOrDose = "",
                                                routeBadge = "OPD",
                                                brandText = "",
                                                noteText = ""
                                            )
                                        }
                                        ClinicRxPadRow(
                                            display = display,
                                            isInDraft = false,
                                            testTag = "regimen_proc_${entry.index}",
                                            onInspect = null
                                        )
                                    }

                                    is RegimenEntry.OralOrAdjuvant -> Unit
                                }

                                if (index < clinicEntries.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = RxSpacing.lg),
                                        thickness = 0.5.dp,
                                        color = ext.subtleOutline.copy(alpha = 0.65f)
                                    )
                                }
                            }
                        }

                        // Signature Rx Pad Horizontal Rule separating Clinic STAT from Take-Home Medicines
                        val hasOralEntries = primaryOralEntries.isNotEmpty() || optionalOralEntries.isNotEmpty()
                        if (clinicEntries.isNotEmpty() && hasOralEntries) {
                            item(key = "rx_pad_section_rule") {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = RxSpacing.lg, vertical = 10.dp),
                                    thickness = 1.5.dp,
                                    color = colorScheme.outline.copy(alpha = 0.85f)
                                )
                            }
                        }

                        // Zone 2: Take-Home Oral & Topical Medications
                        if (hasOralEntries) {
                            item(key = "rx_pad_columns_header") {
                                RxPadColumnHeaderRow()
                            }

                            itemsIndexed(
                                items = primaryOralEntries,
                                key = { _, entry -> entry.stableKey }
                            ) { index, entry ->
                                val med = entry.drug
                                val isInDraft = med.genericName.lowercase() in quickSelectedGenerics
                                OralRxPadRow(
                                    med = med,
                                    isInDraft = isInDraft,
                                    isOptional = false,
                                    onInspect = { onInspectDrug(med) }
                                )
                                if (index < primaryOralEntries.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = RxSpacing.lg),
                                        thickness = 0.5.dp,
                                        color = ext.subtleOutline.copy(alpha = 0.65f)
                                    )
                                }
                            }

                            if (optionalOralEntries.isNotEmpty()) {
                                if (primaryOralEntries.isNotEmpty()) {
                                    item(key = "rx_pad_optional_header") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    start = RxSpacing.lg,
                                                    end = RxSpacing.lg,
                                                    top = 16.dp,
                                                    bottom = 4.dp
                                                ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.rx_pad_section_optional),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.inkMuted
                                            )
                                            HorizontalDivider(
                                                modifier = Modifier.weight(1f),
                                                thickness = 0.5.dp,
                                                color = ext.subtleOutline
                                            )
                                        }
                                    }
                                }

                                itemsIndexed(
                                    items = optionalOralEntries,
                                    key = { _, entry -> entry.stableKey }
                                ) { index, entry ->
                                    val med = entry.drug
                                    val isInDraft = med.genericName.lowercase() in quickSelectedGenerics
                                    OralRxPadRow(
                                        med = med,
                                        isInDraft = isInDraft,
                                        isOptional = true,
                                        onInspect = { onInspectDrug(med) }
                                    )
                                    if (index < optionalOralEntries.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = RxSpacing.lg),
                                            thickness = 0.5.dp,
                                            color = ext.subtleOutline.copy(alpha = 0.65f)
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "rx_pad_bottom_spacer") {
                            Spacer(modifier = Modifier.navigationBarsPadding())
                        }
                    }
                }

                DiseaseViewTab.CLINICAL_GUIDE -> {
                    if (visualAtlasEntry != null) {
                        item(key = "guide_visual_atlas_card") {
                            ClinicalVisualAtlasGuideCard(
                                entry = visualAtlasEntry,
                                onInspect = { showVisualAtlasViewer = true }
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (chiefComplaints.isNotEmpty() || associatedSymptoms.isNotEmpty() || differentialDiagnoses.isNotEmpty()) {
                        item(key = "guide_clinical_presentation") {
                            ClinicalGuideEditorialSection(
                                title = "Clinical Presentation",
                                modifier = Modifier.testTag("guide_clinical_presentation_section")
                            ) {
                                if (chiefComplaints.isNotEmpty()) {
                                    Text(
                                        text = "Chief Complaints",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = ext.inkSecondary
                                    )
                                    chiefComplaints.forEach { complaint ->
                                        ClinicalGuideBulletItem(
                                            text = complaint,
                                            dotColor = colorScheme.primary
                                        )
                                    }
                                }

                                if (associatedSymptoms.isNotEmpty()) {
                                    Text(
                                        text = "Associated Features",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = ext.inkSecondary,
                                        modifier = Modifier.padding(top = if (chiefComplaints.isNotEmpty()) 4.dp else 0.dp)
                                    )
                                    associatedSymptoms.forEach { symptom ->
                                        ClinicalGuideBulletItem(
                                            text = symptom,
                                            dotColor = ext.inkMuted,
                                            textColor = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (differentialDiagnoses.isNotEmpty()) {
                                    ClinicalGuideKeyValueLine(
                                        label = "Differentials",
                                        value = differentialDiagnoses.joinToString(" · "),
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    item(key = "guide_meta_triage") {
                        val metaLine = remember(template.caseCategory, template.icd10Code, template.acuity, template.injectableNeed) {
                            listOf(
                                template.caseCategory.trim(),
                                template.icd10Code.trim(),
                                template.acuity.trim(),
                                template.injectableNeed.trim().takeIf { it.isNotEmpty() }?.let { "Injectable: $it" } ?: ""
                            ).filter { it.isNotEmpty() }.joinToString(" · ")
                        }
                        val triageNote = template.triageNote.ifBlank { template.clinicalSummary }.trim()
                        if (metaLine.isNotBlank() || triageNote.isNotBlank() || triageVitals.isNotEmpty() || historyScreen.isNotEmpty()) {
                            ClinicalGuideEditorialSection(title = "Triage & Examination") {
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.inkSecondary
                                    )
                                }
                                if (triageVitals.isNotEmpty()) {
                                    ClinicalGuideKeyValueLine(
                                        label = "Vitals",
                                        value = triageVitals.joinToString(" · ")
                                    )
                                }
                                if (historyScreen.isNotEmpty()) {
                                    historyScreen.forEach { screenItem ->
                                        ClinicalGuideBulletItem(
                                            text = screenItem,
                                            dotColor = ext.inkMuted,
                                            textColor = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (triageNote.isNotBlank()) {
                                    Text(
                                        text = triageNote,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.5.sp,
                                            lineHeight = 20.sp
                                        ),
                                        color = colorScheme.onSurface
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (resolvedSafetyTrap.isNotBlank()) {
                        item(key = "guide_safety_trap") {
                            ClinicalGuideAlertStrip(
                                title = "Injectable Trap to Avoid",
                                body = resolvedSafetyTrap,
                                isCritical = true
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    template.safetySwaps?.takeIf { it.hasAnyContent }?.let { swaps ->
                        item(key = "guide_safety_swaps") {
                            ClinicalGuideEditorialSection(
                                title = "Safety Swaps",
                                titleColor = ext.amberAccent
                            ) {
                                if (swaps.pregnancy.isNotBlank()) ClinicalGuideKeyValueLine("Pregnancy", swaps.pregnancy)
                                if (swaps.ckdElderly.isNotBlank()) ClinicalGuideKeyValueLine("CKD / Elderly", swaps.ckdElderly)
                                if (swaps.gastritisPud.isNotBlank()) ClinicalGuideKeyValueLine("Gastritis / PUD", swaps.gastritisPud)
                                if (swaps.hepaticImpairment.isNotBlank()) ClinicalGuideKeyValueLine("Hepatic", swaps.hepaticImpairment)
                                if (swaps.drugAllergy.isNotBlank()) ClinicalGuideKeyValueLine("Allergy", swaps.drugAllergy)
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (resolvedEscalation.isNotBlank()) {
                        item(key = "guide_escalation") {
                            ClinicalGuideEditorialSection(title = "Escalation Path") {
                                Text(
                                    text = resolvedEscalation,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp
                                    ),
                                    color = colorScheme.onSurface
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (template.irrationalFdcsToAvoid.isNotEmpty()) {
                        item(key = "guide_avoid_fdcs") {
                            ClinicalGuideEditorialSection(
                                title = "Avoid",
                                titleColor = colorScheme.error
                            ) {
                                template.irrationalFdcsToAvoid.forEach { fdc ->
                                    ClinicalGuideBulletItem(
                                        text = fdc,
                                        dotColor = colorScheme.error
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (allPrecautions.isNotEmpty()) {
                        item(key = "guide_red_flags") {
                            ClinicalGuideEditorialSection(
                                title = "Red Flags",
                                titleColor = ext.amberAccent
                            ) {
                                allPrecautions.forEach { flag ->
                                    ClinicalGuideBulletItem(
                                        text = flag,
                                        dotColor = ext.amberAccent
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (allAdvice.isNotEmpty()) {
                        item(key = "guide_advice") {
                            ClinicalGuideEditorialSection(title = "Home Care & Diet") {
                                allAdvice.forEach { item ->
                                    ClinicalGuideBulletItem(
                                        text = item,
                                        dotColor = colorScheme.primary
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (resolvedLabs.isNotEmpty() || template.followUpPlan.isNotBlank()) {
                        item(key = "guide_workup") {
                            ClinicalGuideEditorialSection(title = "Workup & Follow-Up") {
                                resolvedLabs.forEach { lab ->
                                    ClinicalGuideBulletItem(
                                        text = lab,
                                        dotColor = ext.inkMuted,
                                        textColor = colorScheme.onSurfaceVariant
                                    )
                                }
                                if (template.followUpPlan.isNotBlank()) {
                                    Text(
                                        text = template.followUpPlan.trim(),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = 20.sp
                                        ),
                                        color = colorScheme.onSurface
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (linkedBodhiCondition != null && onOpenBodhiCondition != null) {
                        item(key = "guide_bodhi_link") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenBodhiCondition(linkedBodhiCondition.conditionId) }
                                    .padding(horizontal = RxSpacing.lg, vertical = 14.dp)
                                    .testTag("opd_to_bodhi_crosslink_card"),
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
                                        text = "BODHI Differential & Case Profile",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = colorScheme.primary
                                    )
                                    Text(
                                        text = linkedBodhiCondition.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open BODHI condition profile",
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.subtleOutline)
                        }
                    }

                    if (guidelineRefs.isNotEmpty()) {
                        item(key = "guide_references_footer") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RxSpacing.lg, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Guideline References",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = ext.inkMuted
                                )
                                Text(
                                    text = guidelineRefs.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    ),
                                    color = ext.inkMuted
                                )
                            }
                        }
                    }

                    item(key = "guide_bottom_nav_spacer") {
                        Spacer(modifier = Modifier.navigationBarsPadding())
                    }
                }
            }
        }
    }
}
