package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.DosingPresets
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.TemplateDrug
import com.example.domain.clinical.engine.SmartDosingDefaultsEngine
import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.clinical.safety.PrescriptionValidationResult
import com.example.domain.clinical.SafetyAlert
import com.example.domain.clinical.SafetySeverity
import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.PriceFormatter
import com.example.domain.model.CatalogInitState
import com.example.domain.model.Drug
import androidx.compose.animation.core.snap
import com.example.ui.designsystem.RxChip
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.designsystem.RxSearchBar
import com.example.ui.designsystem.RxShimmerSkeletonList
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

private val FREQUENCY_PRESETS get() = DosingPresets.FREQUENCY_PRESETS
private val DURATION_PRESETS get() = DosingPresets.DURATION_PRESETS
private val INSTRUCTION_PRESETS get() = DosingPresets.INSTRUCTION_PRESETS

/**
 * Revamped Single-Page Indian OPD Clinical Prescription Studio.
 * Displays the full clinical spectrum for a selected condition:
 * 1. Diagnosis, ICD-10, Presenting Symptoms, Clinical Summary, Triage Vitals, History Screen & Differentials
 * 2. Top Stat Injections (Inj. Brand — Dose Route STAT), Daycare Drips & Clinic Nebulization/Procedures
 * 3. Active Checked Rx Medications in Real-World Indian Format:
 *      Tablet Dolo 650                                [T. 1-0-1 AF x 6d]
 *      12 tablets · 1-0-1 After Food for 6 days
 *    with 1-tap Schedule/Meal/Days steppers and 1-tap 246k Brand Swap
 * 4. Optional & Conditional Protocol Drugs directly below (1-tap promote into Active Rx)
 * 5. Streamlined Single-Page Clinical Cards (Safety Swaps & Irrational FDCs, Escalation Ladder,
 *    Point-of-Care & Tiered Investigations, Advice/Diet/Red Flags/Follow-Up/Guidelines)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpdPrescriptionPane(
    draft: OpdPrescriptionDraft,
    patientContext: ClinicalPatientContext,
    onBackToManagement: () -> Unit,
    onOpenPatientContext: () -> Unit,
    onToggleDiagnosisConfirmed: () -> Unit,
    onStartAddAnotherDiagnosis: (() -> Unit)? = null,
    onRemoveAdditionalDiagnosis: ((Long) -> Unit)? = null,
    onUpdateItem: (PrescriptionItem) -> Unit,
    onVerifyItemDose: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onAddCustomItem: (
        medicineName: String,
        composition: String,
        doseStrength: String,
        route: String,
        frequency: String,
        duration: String,
        instructions: String,
        therapyRole: String
    ) -> Unit,
    onAddInvestigation: (String) -> Unit,
    onRemoveInvestigation: (String) -> Unit,
    onUpdateFollowUpPlan: (String) -> Unit,
    onUpdateClinicianNotes: (String) -> Unit,
    onApprovePrescription: () -> Unit,
    onFormatPrescriptionText: () -> String,
    modifier: Modifier = Modifier,
    showTopBar: Boolean = true,
    showRegimenAction: Boolean = true,
    onSwitchDiagnosis: (() -> Unit)? = null,
    onNextPatient: (() -> Unit)? = null,
    patientName: String = "",
    drugPickerQuery: String = "",
    drugPickerResults: List<Drug> = emptyList(),
    drugPickerSuggestions: List<Drug> = emptyList(),
    isSearchingDrugs: Boolean = false,
    catalogInitState: CatalogInitState = CatalogInitState.Idle,
    onDrugPickerQueryChanged: (String) -> Unit = {},
    onAddCatalogDrugItem: ((
        drug: Drug,
        doseStrength: String,
        route: String,
        frequency: String,
        duration: String,
        instructions: String,
        therapyRole: String
    ) -> Unit)? = null,
    onPromoteConditionalDrug: ((TemplateDrug) -> Unit)? = null,
    onSwapBrandForItem: ((String, Drug) -> Unit)? = null,
    onToggleStatInjectable: ((String) -> Unit)? = null,
    onToggleDaycareDrip: ((String) -> Unit)? = null,
    onToggleClinicProcedure: ((String) -> Unit)? = null,
    onToggleInvestigationChip: ((String) -> Unit)? = null,
    validationResult: PrescriptionValidationResult? = null,
    onDismissValidationResult: (() -> Unit)? = null,
    onExportPdf: (() -> Unit)? = null
) {
    if (showTopBar) {
        BackHandler(onBack = onBackToManagement)
    }

    val ext = RxTheme.extended
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var showAddCustomMedicineSheet by remember { mutableStateOf(false) }
    var editingItemId by remember { mutableStateOf<String?>(null) }
    var itemForBrandSwap by remember { mutableStateOf<PrescriptionItem?>(null) }
    var showClinicalRefSheet by remember { mutableStateOf(false) }
    var newLabInput by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

    val editingItem = remember(editingItemId, draft.items) {
        draft.items.find { it.id == editingItemId }
    }
    val clinicalRefCount = remember(draft) {
        draft.investigations.size +
            draft.selectedStatInjectableIds.size +
            draft.selectedDaycareDripIds.size +
            draft.selectedClinicProcedures.size
    }

    if (showAddCustomMedicineSheet) {
        AddCustomMedicineBottomSheet(
            existingItems = draft.items,
            patientContext = patientContext,
            searchQuery = drugPickerQuery,
            searchResults = drugPickerResults,
            suggestedDrugs = drugPickerSuggestions,
            isSearching = isSearchingDrugs,
            catalogInitState = catalogInitState,
            onSearchQueryChanged = onDrugPickerQueryChanged,
            onAddCatalogDrug = { drug, dose, route, freq, dur, instr, role ->
                if (onAddCatalogDrugItem != null) {
                    onAddCatalogDrugItem(drug, dose, route, freq, dur, instr, role)
                } else {
                    onAddCustomItem(drug.name, drug.composition, dose, route, freq, dur, instr, role)
                }
                onDrugPickerQueryChanged("")
                showAddCustomMedicineSheet = false
            },
            onAddManual = { med, comp, dose, route, freq, dur, instr, role ->
                onAddCustomItem(med, comp, dose, route, freq, dur, instr, role)
                onDrugPickerQueryChanged("")
                showAddCustomMedicineSheet = false
            },
            onDismiss = {
                onDrugPickerQueryChanged("")
                showAddCustomMedicineSheet = false
            }
        )
    }

    itemForBrandSwap?.let { swapTarget ->
        SwapBrandBottomSheet(
            targetItem = swapTarget,
            searchQuery = drugPickerQuery,
            searchResults = drugPickerResults,
            suggestedDrugs = drugPickerSuggestions,
            isSearching = isSearchingDrugs,
            catalogInitState = catalogInitState,
            onSearchQueryChanged = onDrugPickerQueryChanged,
            onSelectBrand = { pickedDrug ->
                if (onSwapBrandForItem != null) {
                    onSwapBrandForItem(swapTarget.id, pickedDrug)
                } else {
                    onUpdateItem(
                        swapTarget.copy(
                            brandName = pickedDrug.name,
                            brandId = pickedDrug.id,
                            composition = pickedDrug.composition.ifBlank { swapTarget.composition },
                            mrpFormatted = PriceFormatter.formatInr(pickedDrug.priceInr)
                        )
                    )
                }
                onDrugPickerQueryChanged("")
                itemForBrandSwap = null
            },
            onDismiss = {
                onDrugPickerQueryChanged("")
                itemForBrandSwap = null
            }
        )
    }

    editingItem?.let { target ->
        EditRxItemBottomSheet(
            item = target,
            onUpdate = onUpdateItem,
            onRequestBrandSwap = {
                editingItemId = null
                val seedQuery = target.saltSearchKeys.firstOrNull()
                    ?: target.genericName.split("+", "/", "(").firstOrNull()?.trim().orEmpty()
                onDrugPickerQueryChanged(seedQuery)
                itemForBrandSwap = target
            },
            onRemove = { onRemoveItem(target.id) },
            onDismiss = { editingItemId = null }
        )
    }

    if (showClinicalRefSheet) {
        ClinicalReferenceBottomSheet(
            draft = draft,
            patientContext = patientContext,
            newLabInput = newLabInput,
            onNewLabInputChanged = { newLabInput = it },
            onToggleStatInjectable = { injId -> onToggleStatInjectable?.invoke(injId) },
            onToggleDaycareDrip = { dripId -> onToggleDaycareDrip?.invoke(dripId) },
            onToggleClinicProcedure = { proc -> onToggleClinicProcedure?.invoke(proc) },
            onToggleInvestigationChip = { lab ->
                if (onToggleInvestigationChip != null) {
                    onToggleInvestigationChip(lab)
                } else {
                    val exists = draft.investigations.any { it.equals(lab, ignoreCase = true) }
                    if (exists) onRemoveInvestigation(lab) else onAddInvestigation(lab)
                }
            },
            onAddCustomInvestigation = {
                if (newLabInput.isNotBlank()) {
                    onAddInvestigation(newLabInput)
                    newLabInput = ""
                }
            },
            onUpdateFollowUpPlan = onUpdateFollowUpPlan,
            onUpdateClinicianNotes = onUpdateClinicianNotes,
            onDismiss = { showClinicalRefSheet = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("opd_prescription_pane")
    ) {
        if (showTopBar) {
            CompactWorkspaceTopBar(
                title = "OPD Rx Studio",
                onBack = onBackToManagement,
                backTestTag = "back_to_management_button",
                backContentDescription = "Back to treatment",
                titleBadge = { StatusDotPill(isApproved = draft.isClinicianApproved) },
                actions = {
                    PatientContextPill(
                        patientContext = patientContext,
                        patientName = patientName,
                        onClick = onOpenPatientContext
                    )
                }
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            // 1. Minimal 1-Line Diagnosis, Clinical Ref Drawer Trigger & Switch Strip
            item(key = "rx_diagnosis_strip") {
                CompactDiagnosisTopStrip(
                    draft = draft,
                    onToggleDiagnosisConfirmed = onToggleDiagnosisConfirmed,
                    onSwitchDiagnosis = onSwitchDiagnosis,
                    onStartAddAnotherDiagnosis = onStartAddAnotherDiagnosis,
                    onRemoveAdditionalDiagnosis = onRemoveAdditionalDiagnosis,
                    clinicalRefBadgeCount = clinicalRefCount,
                    onOpenClinicalReference = { showClinicalRefSheet = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // 2. Automated Safety Alerts (if active patient context conflicts with checked drugs)
            if (draft.safetyAlerts.isNotEmpty()) {
                item(key = "rx_safety_alerts") {
                    SafetyAlertsStrip(alerts = draft.safetyAlerts)
                }
            }

            // 3. Clean Printable-Style Neo-Glass Prescription Pad (2-line rows -> tap to edit in sheet)
            item(key = "rx_unified_prescription_pad") {
                UnifiedPrescriptionPadSurface(
                    draft = draft,
                    onAddDrugClick = { showAddCustomMedicineSheet = true },
                    onSelectItemForEdit = { item -> editingItemId = item.id },
                    onPromoteConditionalDrug = { conditionalDrug ->
                        if (onPromoteConditionalDrug != null) {
                            onPromoteConditionalDrug(conditionalDrug)
                        } else {
                            onAddCustomItem(
                                conditionalDrug.brandName,
                                conditionalDrug.genericName,
                                conditionalDrug.doseStrength,
                                conditionalDrug.route,
                                conditionalDrug.frequency,
                                conditionalDrug.duration,
                                conditionalDrug.instructions,
                                conditionalDrug.therapyRole
                            )
                        }
                    }
                )
            }
        }

        // Validation Gate Notice (when approval blocked or warnings raised)
        if (validationResult != null &&
            (validationResult.blockingErrors.isNotEmpty() || validationResult.warnings.isNotEmpty())
        ) {
            ValidationGateBanner(
                result = validationResult,
                isDiagnosisConfirmed = draft.isDiagnosisConfirmed,
                onConfirmDiagnosis = onToggleDiagnosisConfirmed,
                onDismiss = onDismissValidationResult
            )
        }

        // Sticky Bottom Clinician Approval & Share Bar
        ClinicianSignOffBottomBar(
            draft = draft,
            copiedFeedback = copiedFeedback,
            onApprove = {
                copiedFeedback = false
                onApprovePrescription()
            },
            onCopyPrescription = {
                val formatted = onFormatPrescriptionText()
                if (formatted.isNotEmpty()) {
                    clipboardManager.setText(AnnotatedString(formatted))
                    copiedFeedback = true
                }
            },
            onSharePrescription = {
                val formatted = onFormatPrescriptionText()
                if (formatted.isNotEmpty()) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "OPD Prescription - ${draft.allDiagnosesLabel}")
                        putExtra(Intent.EXTRA_TEXT, formatted)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Share OPD Prescription")
                    )
                }
            },
            onExportPdf = onExportPdf,
            onNextPatient = onNextPatient
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwapBrandBottomSheet(
    targetItem: PrescriptionItem,
    searchQuery: String,
    searchResults: List<Drug>,
    suggestedDrugs: List<Drug>,
    isSearching: Boolean,
    catalogInitState: CatalogInitState,
    onSearchQueryChanged: (String) -> Unit,
    onSelectBrand: (Drug) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = RxTheme.extended

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Swap Brand for ${targetItem.genericName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Current: ${targetItem.brandName} (${targetItem.doseStrength}) · Tap any brand below to replace",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary
            )

            if (targetItem.saltSearchKeys.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    targetItem.saltSearchKeys.forEach { key ->
                        RxChip(
                            label = key,
                            selected = searchQuery.equals(key, ignoreCase = true),
                            onClick = { onSearchQueryChanged(key) }
                        )
                    }
                }
            }

            RxSearchBar(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = "Search brand or salt in 246k+ catalog…",
                inputTestTag = "swap_brand_search_input",
                clearButtonTestTag = "swap_brand_search_clear"
            )

            val listToShow = if (searchQuery.isBlank()) suggestedDrugs else searchResults

            if ((catalogInitState is CatalogInitState.Indexing || isSearching) && listToShow.isEmpty()) {
                RxShimmerSkeletonList(rowCount = 3)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (searchQuery.isNotBlank()) {
                    item(key = "swap_custom_shortcut") {
                        Surface(
                            onClick = {
                                val customDrug = Drug(
                                    id = System.currentTimeMillis(),
                                    name = searchQuery.trim(),
                                    priceInr = 0.0,
                                    isDiscontinued = false,
                                    manufacturerName = "Custom Brand",
                                    drugType = "Tablet",
                                    packSizeLabel = "1 unit",
                                    composition = targetItem.composition,
                                    compositionParts = emptyList(),
                                    compositionKey = targetItem.composition.lowercase()
                                )
                                onSelectBrand(customDrug)
                            },
                            shape = RxCorners.Input,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Use custom brand \"$searchQuery\"",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Tap to apply custom brand name immediately",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }

                items(listToShow.size, key = { idx -> "swap_brand_${listToShow[idx].id}" }) { idx ->
                    val drug = listToShow[idx]
                    CatalogDrugPickerRow(
                        drug = drug,
                        alreadyInRx = targetItem.brandId == drug.id,
                        onClick = { onSelectBrand(drug) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusDotPill(isApproved: Boolean) {
    RxStatusBadge(
        text = if (isApproved) "Approved" else "Draft",
        tone = if (isApproved) RxStatusTone.SUCCESS else RxStatusTone.WARNING,
        icon = if (isApproved) Icons.Rounded.Check else null
    )
}

@Composable
private fun SafetyAlertsStrip(alerts: List<SafetyAlert>) {
    val ext = RxTheme.extended

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("safety_alerts_section"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        alerts.forEach { alert ->
            val isContra = alert.severity == SafetySeverity.CONTRAINDICATION
            val bgColor = if (isContra) ext.emergencyContainer else ext.warningContainer
            val fgColor = if (isContra) ext.emergencyContent else ext.warningContent
            val borderColor = if (isContra) ext.emergencyBorder else ext.warningBorder

            RxGlassCard(
                containerColor = bgColor,
                borderColor = borderColor,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = alert.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fgColor
                        )
                    }
                    Text(
                        text = alert.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ValidationGateBanner(
    result: PrescriptionValidationResult,
    isDiagnosisConfirmed: Boolean,
    onConfirmDiagnosis: () -> Unit,
    onDismiss: (() -> Unit)?
) {
    val ext = RxTheme.extended
    val isBlocking = result.blockingErrors.isNotEmpty()
    val containerColor = if (isBlocking) ext.dangerTint else ext.amberContainer
    val accentColor = if (isBlocking) MaterialTheme.colorScheme.error else ext.amberAccent
    val headline = if (isBlocking) {
        "Verification required before sign-off"
    } else {
        "Clinical decision support notices"
    }
    val issues = if (isBlocking) result.blockingErrors else result.warnings

    Surface(
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rx_validation_gate_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
                if (onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = "Dismiss validation notice",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            issues.take(3).forEach { issue ->
                Text(
                    text = "• ${issue.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Rule 9 & 13: Calm 1-tap recovery when diagnosis confirmation is missing
            if (isBlocking && !isDiagnosisConfirmed) {
                OutlinedButton(
                    onClick = onConfirmDiagnosis,
                    shape = RxCorners.SmallControl,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Confirm Diagnosis Now",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                }
            }

            Text(
                text = result.decisionSupportLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkMuted
            )
        }
    }
}

@Composable
private fun ClinicianSignOffBottomBar(
    draft: OpdPrescriptionDraft,
    copiedFeedback: Boolean,
    onApprove: () -> Unit,
    onCopyPrescription: () -> Unit,
    onSharePrescription: () -> Unit,
    onExportPdf: (() -> Unit)? = null,
    onNextPatient: (() -> Unit)? = null
) {
    val ext = RxTheme.extended
    val reduceMotion = RxTheme.reduceMotion
    val haptics = LocalHapticFeedback.current
    val placeholderCount = draft.items.count { it.hasUnverifiedPlaceholders }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = RxTheme.glass.elevatedSurface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedContent(
                    targetState = draft.isClinicianApproved,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "signoff_bar_transition"
                ) { approved ->
                    if (!approved) {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onApprove()
                            },
                            enabled = draft.items.isNotEmpty() && placeholderCount == 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("approve_prescription_button"),
                            shape = RxCorners.Input,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val injCount = draft.selectedStatInjectableIds.size +
                                draft.selectedDaycareDripIds.size +
                                draft.selectedClinicProcedures.size
                            val summarySuffix = if (injCount > 0) {
                                " (${draft.items.size} Drugs + $injCount Inj/Neb)"
                            } else {
                                " (${draft.items.size} Drugs)"
                            }
                            Text(
                                text = when {
                                    draft.items.isEmpty() -> "Add at least 1 medicine"
                                    placeholderCount > 0 -> "Enter dose on $placeholderCount item(s)"
                                    draft.hasBlockingSafetyAlerts -> "Approve Rx (Override Alert)$summarySuffix"
                                    else -> "Approve & Sign Rx$summarySuffix"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCopyPrescription()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_prescription_button"),
                            shape = RxCorners.Input
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_clinical_notes),
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (copiedFeedback) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }

                        if (onExportPdf != null) {
                            OutlinedButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onExportPdf()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                                    .testTag("export_pdf_prescription_button"),
                                shape = RxCorners.Input
                            ) {
                                Text(
                                    text = "PDF",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSharePrescription()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_prescription_button"),
                            shape = RxCorners.Input,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.verifiedGreen,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Share",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        if (onNextPatient != null) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNextPatient()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1.05f)
                                    .height(48.dp)
                                    .testTag("next_patient_button"),
                                shape = RxCorners.Input,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    text = "Next Pt",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        }
                    }
                }
                Text(
                    text = "Clinical Decision Support — Verified by Clinician",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddCustomMedicineBottomSheet(
    existingItems: List<PrescriptionItem>,
    patientContext: ClinicalPatientContext,
    searchQuery: String,
    searchResults: List<Drug>,
    suggestedDrugs: List<Drug>,
    isSearching: Boolean,
    catalogInitState: CatalogInitState,
    onSearchQueryChanged: (String) -> Unit,
    onAddCatalogDrug: (Drug, String, String, String, String, String, String) -> Unit,
    onAddManual: (String, String, String, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = RxTheme.extended
    var selectedCatalogDrug by remember { mutableStateOf<Drug?>(null) }
    var isManualEntry by remember { mutableStateOf(false) }
    var medName by remember { mutableStateOf("") }
    var composition by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("500 mg") }
    var route by remember { mutableStateOf("PO (Oral)") }
    var frequency by remember { mutableStateOf("1-0-1 (BID)") }
    var duration by remember { mutableStateOf("5 days") }
    var instructions by remember { mutableStateOf("After food") }
    var role by remember { mutableStateOf("Supportive") }

    val selectCatalogDrug: (Drug) -> Unit = { drug ->
        val defaults = SmartDosingDefaultsEngine.buildDefaults(drug)
        selectedCatalogDrug = drug
        isManualEntry = false
        medName = drug.name
        composition = drug.composition
        dose = defaults.doseStrength
        route = defaults.route
        frequency = defaults.frequency
        duration = defaults.duration
        instructions = defaults.instructions
        role = defaults.therapyRole
    }

    val startManualEntry: (String) -> Unit = { initialName ->
        selectedCatalogDrug = null
        isManualEntry = true
        medName = initialName.trim()
        composition = ""
        dose = "500 mg"
        route = "PO (Oral)"
        frequency = "1-0-1 (BID)"
        duration = "5 days"
        instructions = "After food"
        role = "Supportive"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .testTag("smart_drug_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedCatalogDrug == null && !isManualEntry) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Drug from Catalog",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Search all 246k+ brands & salts, or add custom",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted
                        )
                    }
                    TextButton(onClick = { startManualEntry("") }) {
                        Text("Manual Entry", style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = { Text("Brand or salt (e.g. Telma, Augmentin, Dolo)") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RxCorners.Input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_drug_catalog_search_input")
                )

                if (catalogInitState is CatalogInitState.Indexing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else if (isSearching) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                val listToShow = if (searchQuery.isBlank()) suggestedDrugs else searchResults

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (searchQuery.isNotBlank()) {
                        item(key = "manual_custom_shortcut") {
                            Surface(
                                onClick = { startManualEntry(searchQuery) },
                                shape = RxCorners.Input,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Use custom drug \"$searchQuery\"",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Enter salt & dosing manually if unlisted",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.inkMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(listToShow.size, key = { idx -> "picker_drug_${listToShow[idx].id}" }) { idx ->
                        val drug = listToShow[idx]
                        val alreadyInRx = existingItems.any { it.brandId == drug.id }
                        CatalogDrugPickerRow(
                            drug = drug,
                            alreadyInRx = alreadyInRx,
                            onClick = { selectCatalogDrug(drug) }
                        )
                    }
                }
            } else {
                val previewItem = remember(selectedCatalogDrug, medName, composition, dose, route, frequency, duration, instructions, role) {
                    PrescriptionItem(
                        id = "preview_item",
                        genericName = selectedCatalogDrug?.compositionParts
                            ?.joinToString(" + ") { it.saltName }
                            ?.ifBlank { composition.ifBlank { medName } }
                            ?: medName,
                        brandName = medName,
                        brandId = selectedCatalogDrug?.id,
                        composition = composition.ifBlank { medName },
                        doseStrength = dose,
                        route = route,
                        frequency = frequency,
                        duration = duration,
                        instructions = instructions,
                        therapyRole = role
                    )
                }
                val previewAlerts = remember(existingItems, previewItem, patientContext) {
                    PrescriptionSafetyEngine.Default.evaluatePrescription(existingItems + previewItem, patientContext)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedCatalogDrug != null) "Confirm Dose & Sig" else "Add Custom Medicine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                selectedCatalogDrug = null
                                isManualEntry = false
                            }
                        ) {
                            Text("Change Drug")
                        }
                    }

                    if (selectedCatalogDrug == null) {
                        OutlinedTextField(
                            value = medName,
                            onValueChange = { medName = it },
                            label = { Text("Brand or Generic Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = composition,
                            onValueChange = { composition = it },
                            label = { Text("Active Salt Composition") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (previewAlerts.isNotEmpty()) {
                        Surface(
                            shape = RxCorners.SmallControl,
                            color = ext.amberContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, ext.warningBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                previewAlerts.take(2).forEach { alert ->
                                    Text(
                                        text = "${alert.title}: ${alert.detail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dose,
                            onValueChange = { dose = it },
                            label = { Text("Strength / Dose") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = route,
                            onValueChange = { route = it },
                            label = { Text("Route") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FREQUENCY_PRESETS.forEach { preset ->
                            RxChip(
                                label = preset,
                                selected = frequency == preset,
                                onClick = { frequency = preset }
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DURATION_PRESETS.forEach { preset ->
                            RxChip(
                                label = preset,
                                selected = duration == preset,
                                onClick = { duration = preset }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Instructions") },
                        singleLine = true,
                        shape = RxCorners.Input,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        INSTRUCTION_PRESETS.forEach { preset ->
                            RxChip(
                                label = preset,
                                selected = instructions == preset,
                                onClick = { instructions = preset }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val picked = selectedCatalogDrug
                            if (picked != null) {
                                onAddCatalogDrug(picked, dose, route, frequency, duration, instructions, role)
                            } else if (medName.isNotBlank()) {
                                onAddManual(medName, composition, dose, route, frequency, duration, instructions, role)
                            }
                        },
                        enabled = medName.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_add_drug_button"),
                        shape = RxCorners.Input
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add to Rx")
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun CatalogDrugPickerRow(
    drug: Drug,
    alreadyInRx: Boolean,
    onClick: () -> Unit
) {
    val ext = RxTheme.extended
    val mrp = PriceFormatter.formatInr(drug.priceInr)
    val pack = ClinicalDisplayFormatter.shortenPackLabel(drug.packSizeLabel)
    val mfg = ClinicalDisplayFormatter.shortenManufacturer(drug.manufacturerName)

    RxGlassCard(
        onClick = onClick,
        highlighted = alreadyInRx,
        shape = RxCorners.Input,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = drug.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (alreadyInRx) {
                        RxStatusBadge(
                            text = "In Rx",
                            tone = RxStatusTone.SUCCESS
                        )
                    }
                }
                if (drug.composition.isNotBlank()) {
                    Text(
                        text = drug.composition,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val metaParts = listOf(mfg, pack).filter { it.isNotBlank() }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (mrp != "N/A") {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = mrp,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
