package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.clinical.OpdTemplate
import com.example.domain.model.CrossLinkTarget
import com.example.ui.state.QuickOpdAction
import com.example.ui.state.QuickOpdUiState
import com.example.ui.theme.RxTheme

private enum class QuickRxStep {
    LIST,
    DISEASE_DETAIL,
    PRESCRIPTION
}

/**
 * Quick OPD Protocol Browser, 3-Tier Disease Detail Page, and Prescribing Studio.
 * Navigation flow:
 * - [QuickRxStep.LIST]: Collapsible header + integrated Search/Specialty Dropdown + condition cards
 * - [QuickRxStep.DISEASE_DETAIL]: 3-tier Disease Case & Drug Intelligence workspace
 * - [QuickRxStep.PRESCRIPTION]: [OpdPrescriptionPane] active prescription builder
 */
@Composable
fun QuickRxPane(
    uiState: QuickOpdUiState,
    onAction: (QuickOpdAction) -> Unit,
    onFormatPrescriptionText: () -> String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialOpenBuilder: Boolean = false,
    onExportPdf: (() -> Unit)? = null,
    onNavigateToBodhiCondition: ((Long) -> Unit)? = null,
    onNavigateToDrugDetail: ((Long) -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val reduceMotion = RxTheme.reduceMotion
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    val prescriptionDraft = uiState.prescriptionDraft
    val patientContext = uiState.patientContext
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var templateNameInput by remember { mutableStateOf("") }
    var kitToDelete by remember { mutableStateOf<OpdTemplate?>(null) }
    var selectedChapterKey by rememberSaveable { mutableStateOf(OpdProtocolChapters.ALL_KEY) }
    var inspectedTemplateId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isPrescriptionEditorOpen by rememberSaveable { mutableStateOf(initialOpenBuilder) }

    LaunchedEffect(initialOpenBuilder) {
        if (initialOpenBuilder) {
            isPrescriptionEditorOpen = true
        }
    }

    LaunchedEffect(uiState.inspectedTemplateId) {
        if (uiState.inspectedTemplateId != null && uiState.inspectedTemplateId != inspectedTemplateId) {
            inspectedTemplateId = uiState.inspectedTemplateId
        }
    }

    LaunchedEffect(Unit) {
        val savedId = inspectedTemplateId
        if (savedId != null && uiState.inspectedTemplateId != savedId) {
            onAction(QuickOpdAction.InspectTemplate(savedId))
        }
    }

    val openTemplateDetail: (Long?) -> Unit = { nextId ->
        inspectedTemplateId = nextId
        onAction(QuickOpdAction.InspectTemplate(nextId))
    }

    val allTemplates = uiState.myTopTemplates
    val inspectedTemplate = remember(allTemplates, inspectedTemplateId) {
        inspectedTemplateId?.let { id -> allTemplates.firstOrNull { it.id == id } }
    }

    // Hide keyboard when scrolling the protocol list
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            keyboardController?.hide()
        }
    }

    val catalogIndex = remember(allTemplates) {
        OpdProtocolChapters.buildIndex(allTemplates)
    }

    val filteredItems = remember(catalogIndex, uiState.diagnosisQuery, selectedChapterKey) {
        OpdProtocolChapters.filterItems(
            index = catalogIndex,
            selectedChapterKey = selectedChapterKey,
            query = uiState.diagnosisQuery
        )
    }

    val groupedByChapter = remember(filteredItems) {
        OpdProtocolChapters.groupByChapter(filteredItems)
    }

    val currentStep = when {
        isPrescriptionEditorOpen && prescriptionDraft != null -> QuickRxStep.PRESCRIPTION
        inspectedTemplate != null -> QuickRxStep.DISEASE_DETAIL
        else -> QuickRxStep.LIST
    }

    if (currentStep == QuickRxStep.PRESCRIPTION) {
        BackHandler {
            if (initialOpenBuilder && inspectedTemplate == null) {
                onBack()
            } else {
                isPrescriptionEditorOpen = false
            }
        }
    }

    AnimatedContent(
        targetState = currentStep,
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .testTag("quick_rx_pane"),
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                val forward = targetState.ordinal > initialState.ordinal
                if (forward) {
                    (slideInHorizontally(tween(220)) { it / 5 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(140)))
                } else {
                    (slideInHorizontally(tween(220)) { -it / 5 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(200)) { it / 6 } + fadeOut(tween(140)))
                }
            }
        },
        label = "quick_rx_step_transition"
    ) { step ->
        when (step) {
            QuickRxStep.PRESCRIPTION -> {
                val activeDraft = prescriptionDraft
                if (activeDraft != null) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CompactWorkspaceTopBar(
                            title = "OPD Prescription",
                            onBack = {
                                if (initialOpenBuilder && inspectedTemplate == null) {
                                    onBack()
                                } else {
                                    isPrescriptionEditorOpen = false
                                }
                            },
                            backTestTag = "quick_opd_back_button",
                            backContentDescription = "Back",
                            titleBadge = {
                                QuickStatusDotPill(isApproved = activeDraft.isClinicianApproved)
                            },
                            actions = {
                                PatientContextPill(
                                    patientContext = patientContext,
                                    patientName = uiState.patientName,
                                    onClick = { onAction(QuickOpdAction.OpenPatientContext) }
                                )
                                Surface(
                                    onClick = {
                                        templateNameInput = activeDraft.conditionName
                                        showSaveTemplateDialog = true
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(34.dp)
                                        .testTag("quick_save_template_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Save as template kit",
                                            modifier = Modifier.size(14.dp),
                                            tint = colorScheme.primary
                                        )
                                        Text(
                                            text = "Save Kit",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.primary
                                        )
                                    }
                                }
                            }
                        )

                        OpdPrescriptionPane(
                            draft = activeDraft,
                            patientContext = patientContext,
                            onBackToManagement = {
                                if (initialOpenBuilder && inspectedTemplate == null) {
                                    onBack()
                                } else {
                                    isPrescriptionEditorOpen = false
                                }
                            },
                            onOpenPatientContext = { onAction(QuickOpdAction.OpenPatientContext) },
                            onToggleDiagnosisConfirmed = { onAction(QuickOpdAction.ToggleDiagnosisConfirmed) },
                            onUpdateItem = { onAction(QuickOpdAction.UpdatePrescriptionItem(it)) },
                            onVerifyItemDose = { onAction(QuickOpdAction.VerifyPrescriptionItem(it)) },
                            onRemoveItem = { onAction(QuickOpdAction.RemovePrescriptionItem(it)) },
                            onAddCustomItem = { name, comp, dose, route, freq, dur, instr, role ->
                                onAction(
                                    QuickOpdAction.AddCustomPrescriptionItem(
                                        medicineName = name,
                                        composition = comp,
                                        doseStrength = dose,
                                        route = route,
                                        frequency = freq,
                                        duration = dur,
                                        instructions = instr,
                                        therapyRole = role
                                    )
                                )
                            },
                            onAddInvestigation = { onAction(QuickOpdAction.AddInvestigation(it)) },
                            onRemoveInvestigation = { onAction(QuickOpdAction.RemoveInvestigation(it)) },
                            onUpdateFollowUpPlan = { onAction(QuickOpdAction.UpdateFollowUpPlan(it)) },
                            onUpdateClinicianNotes = { onAction(QuickOpdAction.UpdateClinicianNotes(it)) },
                            onApprovePrescription = { onAction(QuickOpdAction.ApprovePrescription) },
                            onFormatPrescriptionText = onFormatPrescriptionText,
                            showTopBar = false,
                            showRegimenAction = false,
                            onSwitchDiagnosis = {
                                isPrescriptionEditorOpen = false
                                openTemplateDetail(null)
                                onAction(QuickOpdAction.SwitchDiagnosis)
                            },
                            onNextPatient = {
                                isPrescriptionEditorOpen = false
                                openTemplateDetail(null)
                                onAction(QuickOpdAction.NextPatient)
                            },
                            patientName = uiState.patientName,
                            drugPickerQuery = uiState.drugPickerQuery,
                            drugPickerResults = uiState.drugPickerResults,
                            drugPickerSuggestions = uiState.drugPickerSuggestions,
                            isSearchingDrugs = uiState.isSearchingDrugs,
                            catalogInitState = uiState.catalogInitState,
                            onDrugPickerQueryChanged = { onAction(QuickOpdAction.DrugPickerQueryChanged(it)) },
                            onAddCatalogDrugItem = { drug, dose, route, freq, dur, instr, role ->
                                onAction(
                                    QuickOpdAction.AddCatalogDrugItem(
                                        drug = drug,
                                        doseStrength = dose,
                                        route = route,
                                        frequency = freq,
                                        duration = dur,
                                        instructions = instr,
                                        therapyRole = role
                                    )
                                )
                            },
                            onPromoteConditionalDrug = { onAction(QuickOpdAction.PromoteConditionalDrug(it)) },
                            onSwapBrandForItem = { itemId, drug ->
                                onAction(QuickOpdAction.SwapBrandForPrescriptionItem(itemId, drug))
                            },
                            onToggleStatInjectable = { onAction(QuickOpdAction.ToggleStatInjectable(it)) },
                            onToggleDaycareDrip = { onAction(QuickOpdAction.ToggleDaycareDrip(it)) },
                            onToggleClinicProcedure = { onAction(QuickOpdAction.ToggleClinicProcedure(it)) },
                            onToggleInvestigationChip = { onAction(QuickOpdAction.ToggleInvestigationChip(it)) },
                            validationResult = uiState.validationResult,
                            onDismissValidationResult = { onAction(QuickOpdAction.DismissValidationResult) },
                            onExportPdf = onExportPdf,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }

            QuickRxStep.DISEASE_DETAIL -> {
                val detailTemplate = inspectedTemplate
                if (detailTemplate != null) {
                    val rxCount = prescriptionDraft?.items?.size ?: 0
                    val addedBrandIds = remember(prescriptionDraft?.items) {
                        prescriptionDraft?.items?.mapNotNull { it.brandId }?.toSet().orEmpty()
                    }
                    QuickRxDiseaseDetailPane(
                        template = detailTemplate,
                        patientContext = patientContext,
                        patientName = uiState.patientName,
                        rxItemCount = rxCount,
                        linkedBodhiCondition = uiState.linkedBodhiCondition,
                        differentialLinks = uiState.differentialLinks,
                        inspectedTemplateDrug = uiState.inspectedTemplateDrug,
                        inspectedDrugBrands = uiState.inspectedDrugBrands,
                        inspectedJanAushadhiMatches = uiState.inspectedJanAushadhiMatches,
                        isLoadingDrugBrands = uiState.isLoadingDrugBrands,
                        addedBrandIds = addedBrandIds,
                        onOpenPatientContext = { onAction(QuickOpdAction.OpenPatientContext) },
                        onBuildPrescription = {
                            onAction(QuickOpdAction.SelectTemplate(detailTemplate))
                            isPrescriptionEditorOpen = true
                        },
                        onOpenPrescriptionBuilder = { isPrescriptionEditorOpen = true },
                        onInspectDrug = { drug -> onAction(QuickOpdAction.InspectTemplateDrug(drug)) },
                        onDismissDrugSheet = { onAction(QuickOpdAction.ClearInspectedTemplateDrug) },
                        onAddDrugToRx = { templateDrug, selectedBrand ->
                            onAction(
                                QuickOpdAction.AddTemplateDrugToRx(
                                    template = detailTemplate,
                                    drug = templateDrug,
                                    selectedBrand = selectedBrand
                                )
                            )
                        },
                        onOpenDrugDetail = onNavigateToDrugDetail,
                        onOpenBodhiCondition = onNavigateToBodhiCondition,
                        onOpenDifferentialTarget = { target ->
                            when (target) {
                                is CrossLinkTarget.OpdProtocol -> openTemplateDetail(target.templateId)
                                is CrossLinkTarget.BodhiCondition -> onNavigateToBodhiCondition?.invoke(target.conditionId)
                            }
                        },
                        onBack = { openTemplateDetail(null) },
                        onDeleteCustom = if (!detailTemplate.isBuiltIn && detailTemplate.isMine) {
                            { kitToDelete = detailTemplate }
                        } else null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            QuickRxStep.LIST -> {
                val rxCount = prescriptionDraft?.items?.size ?: 0
                QuickRxProtocolList(
                    topBar = {
                        CompactWorkspaceTopBar(
                            title = "OPD Protocols",
                            onBack = onBack,
                            backTestTag = "quick_opd_back_button",
                            backContentDescription = "Back to Home",
                            actions = {
                                if (rxCount > 0) {
                                    QuietRxIconButton(
                                        rxItemCount = rxCount,
                                        onClick = { isPrescriptionEditorOpen = true },
                                        testTag = "quick_opd_list_quiet_rx_button"
                                    )
                                }
                                PatientContextPill(
                                    patientContext = patientContext,
                                    patientName = uiState.patientName,
                                    onClick = { onAction(QuickOpdAction.OpenPatientContext) }
                                )
                            }
                        )
                    },
                    diagnosisQuery = uiState.diagnosisQuery,
                    onDiagnosisQueryChanged = { onAction(QuickOpdAction.DiagnosisQueryChanged(it)) },
                    selectedChapterKey = selectedChapterKey,
                    onSelectedChapterChanged = { selectedChapterKey = it },
                    chapters = catalogIndex.chapters,
                    filteredItems = filteredItems,
                    groupedByChapter = groupedByChapter,
                    listState = listState,
                    onOpenTemplateDetail = { template ->
                        keyboardController?.hide()
                        openTemplateDetail(template.id)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showSaveTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("Save OPD Kit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Save current prescription medications and labs as a reusable Quick OPD kit.")
                    OutlinedTextField(
                        value = templateNameInput,
                        onValueChange = { templateNameInput = it },
                        label = { Text("Kit Name / Diagnosis") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (templateNameInput.isNotBlank()) {
                            onAction(QuickOpdAction.SaveAsTemplate(templateNameInput))
                            showSaveTemplateDialog = false
                        }
                    }
                ) {
                    Text("Save Kit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    kitToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { kitToDelete = null },
            title = { Text("Remove Custom Kit") },
            text = { Text("Delete \"${target.diagnosisName}\" from your saved OPD kits?") },
            confirmButton = {
                Button(
                    onClick = {
                        if (inspectedTemplateId == target.id) {
                            openTemplateDetail(null)
                        }
                        onAction(QuickOpdAction.DeleteTemplate(target.id))
                        kitToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { kitToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QuickStatusDotPill(isApproved: Boolean) {
    val ext = RxTheme.extended
    val fg = if (isApproved) ext.verifiedGreen else ext.amberAccent
    val bg = if (isApproved) ext.verifiedMint else ext.amberContainer

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = if (isApproved) "Approved" else "Draft",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg
            )
        }
    }
}
