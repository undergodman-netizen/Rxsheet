package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.clinical.ClinicalHomeSearchMode
import com.example.ui.designsystem.RxShimmerSkeletonList
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.state.ClinicalAssessmentAction
import com.example.ui.state.ClinicalAssessmentUiState
import com.example.ui.state.ClinicalPresets
import com.example.ui.state.ClinicalWizardStep
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxTheme

/**
 * Streamlined Clinical Decision & OPD Prescription Workstation using unified
 * [ClinicalAssessmentUiState] + [ClinicalAssessmentAction] dispatch.
 *
 * Eliminates multi-row stacked step rails so Clinical Think, Protocols, Treatment,
 * and OPD Prescription each pin at most one compact 52dp top bar (+ single search row where needed).
 */
@Composable
fun SymptomWizardPane(
    uiState: ClinicalAssessmentUiState,
    onAction: (ClinicalAssessmentAction) -> Unit,
    onFormatPrescriptionText: () -> String,
    modifier: Modifier = Modifier,
    onBackToHub: (() -> Unit)? = null,
    onExportPdf: (() -> Unit)? = null,
    onOpenOpdProtocol: ((Long) -> Unit)? = null
) {
    val activeDisease = if (uiState.wizardStep == ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS) {
        uiState.inspectedCondition
    } else null

    val selectedBrandDrug = uiState.selectedBrandDrug
    if (selectedBrandDrug != null) {
        BackHandler { onAction(ClinicalAssessmentAction.DismissBrandDetail) }
        DrugDetailPane(
            drug = selectedBrandDrug,
            alternatives = uiState.selectedBrandAlternatives,
            isLoadingAlternatives = uiState.isLoadingBrandAlternatives,
            clinicalIndications = uiState.selectedBrandIndications,
            onOpenClinicalIndication = null,
            onSelectAlternative = { onAction(ClinicalAssessmentAction.SelectBrandDrug(it)) },
            onPivotToSaltSearch = {},
            onPivotToManufacturerSearch = {},
            onBack = { onAction(ClinicalAssessmentAction.DismissBrandDetail) },
            onAddToActivePrescription = uiState.selectedGeneric?.let { generic ->
                { drug -> onAction(ClinicalAssessmentAction.AddBrandToPrescription(generic, drug)) }
            },
            isAddedToActivePrescription = uiState.prescriptionDraft?.items?.any {
                it.brandId == selectedBrandDrug.id
            } == true,
            rxItemCount = uiState.prescriptionDraft?.items?.size ?: 0,
            onOpenActiveRx = {
                onAction(ClinicalAssessmentAction.DismissBrandDetail)
                onAction(ClinicalAssessmentAction.OpenPrescriptionBuilder)
            },
            modifier = modifier.fillMaxSize()
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("symptom_wizard_pane")
    ) {
        if (uiState.wizardStep == ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS && activeDisease == null) {
            ClinicalHomeTopBar(
                uiState = uiState,
                onBackToHub = onBackToHub,
                onOpenPatientContextSheet = { onAction(ClinicalAssessmentAction.OpenPatientContext) },
                onOpenPrescriptionBuilder = { onAction(ClinicalAssessmentAction.OpenPrescriptionBuilder) },
                onOpenTreatment = { onAction(ClinicalAssessmentAction.SelectWizardStep(ClinicalWizardStep.GENERICS_AND_BRANDS)) },
                onResetWizard = { onAction(ClinicalAssessmentAction.ClearSelectedSymptoms) }
            )
        }

        when (uiState.wizardStep) {
            ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS -> {
                if (activeDisease != null) {
                    DiseaseDetailPane(
                        uiState = uiState,
                        condition = activeDisease,
                        onBack = { onAction(ClinicalAssessmentAction.CloseDiseaseDetail) },
                        onOpenPatientContextSheet = { onAction(ClinicalAssessmentAction.OpenPatientContext) },
                        onSelectSubtype = { onAction(ClinicalAssessmentAction.SelectInspectedSubtype(it)) },
                        onToggleSymptomForAssessment = { onAction(ClinicalAssessmentAction.AddSymptomFromDiseaseDetail(it)) },
                        onToggleInvestigationInDraft = { onAction(ClinicalAssessmentAction.ToggleInvestigationInDraft(it)) },
                        onAddAllRecommendedLabsToDraft = { onAction(ClinicalAssessmentAction.AddAllRecommendedLabsToDraft) },
                        onSelectGeneric = { onAction(ClinicalAssessmentAction.SelectGeneric(it)) },
                        onClearSelectedGeneric = { onAction(ClinicalAssessmentAction.ClearSelectedGeneric) },
                        onSwapToSafeGeneric = { bad, safe -> onAction(ClinicalAssessmentAction.SwapToSafeGeneric(bad, safe)) },
                        onSelectBrandDrug = { onAction(ClinicalAssessmentAction.SelectBrandDrug(it)) },
                        onAddBrandToPrescription = { g, b -> onAction(ClinicalAssessmentAction.AddBrandToPrescription(g, b)) },
                        onAddGenericToPrescription = { onAction(ClinicalAssessmentAction.AddGenericToPrescription(it)) },
                        onProceedToTreatment = { onAction(ClinicalAssessmentAction.ProceedToTreatmentFromDiseaseDetail) },
                        onOpenPrescriptionBuilder = { onAction(ClinicalAssessmentAction.OpenPrescriptionBuilder) },
                        matchedOpdTemplateId = uiState.inspectedMatchedOpdTemplateId,
                        matchedOpdTemplateLabel = uiState.inspectedMatchedOpdTemplateLabel,
                        onOpenOpdProtocol = onOpenOpdProtocol
                    )
                } else {
                    SymptomsAndConditionsStepContent(
                        uiState = uiState,
                        onAction = onAction
                    )
                }
            }

            ClinicalWizardStep.GENERICS_AND_BRANDS -> {
                BackHandler { onAction(ClinicalAssessmentAction.BackToConditions) }
                val condition = uiState.selectedCondition
                if (condition != null) {
                    DiseaseDetailPane(
                        uiState = uiState,
                        condition = condition,
                        startOnTreatment = true,
                        onBack = { onAction(ClinicalAssessmentAction.BackToConditions) },
                        onOpenPatientContextSheet = { onAction(ClinicalAssessmentAction.OpenPatientContext) },
                        onSelectSubtype = { onAction(ClinicalAssessmentAction.SelectConditionSubtype(it)) },
                        onToggleSymptomForAssessment = { onAction(ClinicalAssessmentAction.AddSymptomFromDiseaseDetail(it)) },
                        onToggleInvestigationInDraft = { onAction(ClinicalAssessmentAction.ToggleInvestigationInDraft(it)) },
                        onAddAllRecommendedLabsToDraft = { onAction(ClinicalAssessmentAction.AddAllRecommendedLabsToDraft) },
                        onSelectGeneric = { onAction(ClinicalAssessmentAction.SelectGeneric(it)) },
                        onClearSelectedGeneric = { onAction(ClinicalAssessmentAction.ClearSelectedGeneric) },
                        onSwapToSafeGeneric = { bad, safe -> onAction(ClinicalAssessmentAction.SwapToSafeGeneric(bad, safe)) },
                        onSelectBrandDrug = { onAction(ClinicalAssessmentAction.SelectBrandDrug(it)) },
                        onAddBrandToPrescription = { g, b -> onAction(ClinicalAssessmentAction.AddBrandToPrescription(g, b)) },
                        onAddGenericToPrescription = { onAction(ClinicalAssessmentAction.AddGenericToPrescription(it)) },
                        onProceedToTreatment = { onAction(ClinicalAssessmentAction.OpenPrescriptionBuilder) },
                        onOpenPrescriptionBuilder = { onAction(ClinicalAssessmentAction.OpenPrescriptionBuilder) },
                        matchedOpdTemplateId = uiState.selectedMatchedOpdTemplateId,
                        matchedOpdTemplateLabel = uiState.selectedMatchedOpdTemplateLabel,
                        onOpenOpdProtocol = onOpenOpdProtocol
                    )
                }
            }

            ClinicalWizardStep.OPD_PRESCRIPTION -> {
                BackHandler { onAction(ClinicalAssessmentAction.BackToManagement) }
                val draft = uiState.prescriptionDraft
                if (draft != null) {
                    OpdPrescriptionPane(
                        draft = draft,
                        patientContext = uiState.patientContext,
                        onBackToManagement = { onAction(ClinicalAssessmentAction.BackToManagement) },
                        onOpenPatientContext = { onAction(ClinicalAssessmentAction.OpenPatientContext) },
                        onToggleDiagnosisConfirmed = { onAction(ClinicalAssessmentAction.ToggleDiagnosisConfirmed) },
                        onStartAddAnotherDiagnosis = { onAction(ClinicalAssessmentAction.StartAddAnotherDiagnosis) },
                        onRemoveAdditionalDiagnosis = { onAction(ClinicalAssessmentAction.RemoveAdditionalDiagnosis(it)) },
                        onUpdateItem = { onAction(ClinicalAssessmentAction.UpdatePrescriptionItem(it)) },
                        onVerifyItemDose = { onAction(ClinicalAssessmentAction.VerifyPrescriptionItem(it)) },
                        onRemoveItem = { onAction(ClinicalAssessmentAction.RemovePrescriptionItem(it)) },
                        onAddCustomItem = { name, comp, dose, route, freq, dur, instr, role ->
                            onAction(
                                ClinicalAssessmentAction.AddCustomPrescriptionItem(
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
                        onAddInvestigation = { onAction(ClinicalAssessmentAction.AddInvestigation(it)) },
                        onRemoveInvestigation = { onAction(ClinicalAssessmentAction.RemoveInvestigation(it)) },
                        onUpdateFollowUpPlan = { onAction(ClinicalAssessmentAction.UpdateFollowUpPlan(it)) },
                        onUpdateClinicianNotes = { onAction(ClinicalAssessmentAction.UpdateClinicianNotes(it)) },
                        onApprovePrescription = { onAction(ClinicalAssessmentAction.ApprovePrescription) },
                        onFormatPrescriptionText = onFormatPrescriptionText,
                        drugPickerQuery = uiState.rxDrugPickerQuery,
                        drugPickerResults = uiState.rxDrugPickerResults,
                        drugPickerSuggestions = (uiState.rxDrugPickerRecents + uiState.rxDrugPickerStaples).distinctBy { it.id },
                        isSearchingDrugs = uiState.isSearchingRxDrugs,
                        catalogInitState = uiState.catalogInitState,
                        onDrugPickerQueryChanged = { onAction(ClinicalAssessmentAction.DrugPickerQueryChanged(it)) },
                        onAddCatalogDrugItem = { drug, dose, route, freq, dur, instr, role ->
                            onAction(
                                ClinicalAssessmentAction.AddCatalogDrugItem(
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
                        validationResult = uiState.validationResult,
                        onDismissValidationResult = { onAction(ClinicalAssessmentAction.DismissValidationResult) },
                        onExportPdf = onExportPdf
                    )
                }
            }
        }
    }
}

@Composable
private fun ClinicalHomeTopBar(
    uiState: ClinicalAssessmentUiState,
    onBackToHub: (() -> Unit)?,
    onOpenPatientContextSheet: () -> Unit,
    onOpenPrescriptionBuilder: () -> Unit,
    onOpenTreatment: () -> Unit,
    onResetWizard: () -> Unit
) {
    val ext = RxTheme.extended
    val isProtocols = uiState.homeSearchMode == ClinicalHomeSearchMode.DIAGNOSIS
    val rxCount = uiState.prescriptionDraft?.items?.size ?: 0
    val hasActiveWork = uiState.selectedSymptoms.isNotEmpty() ||
        uiState.selectedCondition != null ||
        uiState.prescriptionDraft != null

    CompactWorkspaceTopBar(
        title = "Clinical Guidelines",
        onBack = onBackToHub,
        backTestTag = "clinical_back_to_hub_button",
        backContentDescription = "Back to Home",
        actions = {
            if (uiState.selectedCondition != null && rxCount == 0) {
                Surface(
                    onClick = onOpenTreatment,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("step_rail_treat")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Treat",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (rxCount > 0) {
                QuietRxIconButton(
                    rxItemCount = rxCount,
                    onClick = onOpenPrescriptionBuilder,
                    testTag = "step_rail_rx"
                )
            }

            PatientContextPill(
                patientContext = uiState.patientContext,
                onClick = onOpenPatientContextSheet
            )

            if (!isProtocols && hasActiveWork) {
                IconButton(
                    onClick = onResetWizard,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .testTag("reset_clinical_wizard_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_restart_alt),
                        contentDescription = stringResource(R.string.clinical_clear_symptoms),
                        tint = ext.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    )
}

@Composable
private fun SymptomsAndConditionsStepContent(
    uiState: ClinicalAssessmentUiState,
    onAction: (ClinicalAssessmentAction) -> Unit
) {
    val ext = RxTheme.extended

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.isAddingAdditionalDiagnosis) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("active_rx_draft_banner"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select a co-diagnosis to add to active Rx",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = { onAction(ClinicalAssessmentAction.CancelAddAnotherDiagnosis) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelSmall)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
        }

        UnifiedInlineSearchHeader(
            mode = uiState.homeSearchMode,
            onSetMode = { onAction(ClinicalAssessmentAction.SetSearchMode(it)) },
            symptomQuery = uiState.symptomQuery,
            onSymptomQueryChanged = { onAction(ClinicalAssessmentAction.SymptomQueryChanged(it)) },
            onClearSymptomQuery = { onAction(ClinicalAssessmentAction.ClearSymptomQuery) },
            diagnosisQuery = uiState.diagnosisQuery,
            onDiagnosisQueryChanged = { onAction(ClinicalAssessmentAction.DiagnosisQueryChanged(it)) },
            onClearDiagnosisQuery = { onAction(ClinicalAssessmentAction.ClearDiagnosisQuery) }
        )
        if (uiState.homeSearchMode != ClinicalHomeSearchMode.DIAGNOSIS) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (uiState.homeSearchMode == ClinicalHomeSearchMode.DIAGNOSIS) {
            DiagnosisCatalogWorkspace(
                uiState = uiState,
                onAction = onAction,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                if (uiState.selectedSymptoms.isNotEmpty() || uiState.negativeSymptoms.isNotEmpty()) {
                    item(key = "consolidated_symptom_strip") {
                        ConsolidatedSymptomStrip(
                            selectedSymptoms = uiState.selectedSymptoms,
                            negativeSymptoms = uiState.negativeSymptoms,
                            requireAllSymptoms = uiState.requireAllSymptoms,
                            isPickerExpanded = uiState.isPickerExpanded,
                            onToggleSymptom = { onAction(ClinicalAssessmentAction.ToggleSymptom(it)) },
                            onRemoveNegative = { onAction(ClinicalAssessmentAction.RemoveNegativeSymptom(it)) },
                            onTogglePicker = { onAction(ClinicalAssessmentAction.TogglePickerExpanded) },
                            onSetRequireAll = { onAction(ClinicalAssessmentAction.SetRequireAllSymptoms(it)) },
                            onClearAll = { onAction(ClinicalAssessmentAction.ClearSelectedSymptoms) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                if (uiState.selectedSymptoms.isEmpty()) {
                    item(key = "quick_symptom_combos") {
                        QuickSymptomCombosSection(
                            combos = ClinicalPresets.QUICK_SYMPTOM_COMBOS,
                            onApplyCombo = { onAction(ClinicalAssessmentAction.ApplySymptomCombo(it)) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    item(key = "home_quick_opd_diseases") {
                        QuickCommonOpdDiseasesSection(
                            presets = ClinicalPresets.QUICK_OPD_DISEASES,
                            onSelectDisease = { onAction(ClinicalAssessmentAction.OpenQuickDisease(it)) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                item(key = "symptom_picker_drawer") {
                    CollapsibleSymptomPickerDrawer(
                        uiState = uiState,
                        onSelectCategory = { onAction(ClinicalAssessmentAction.SelectCategory(it)) },
                        onToggleSymptom = { onAction(ClinicalAssessmentAction.ToggleSymptom(it)) },
                        onSelectSymptomVariant = { s, v -> onAction(ClinicalAssessmentAction.SelectSymptomVariant(s, v)) }
                    )
                }

                val topQuestion = uiState.followUpQuestions.firstOrNull()
                if (uiState.selectedSymptoms.isNotEmpty() && topQuestion != null) {
                    item(key = "compact_followup_prompt") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            CompactFollowUpPrompt(
                                question = topQuestion,
                                totalRemaining = uiState.followUpQuestions.size,
                                onAnswer = { answer ->
                                    onAction(ClinicalAssessmentAction.AnswerFollowUp(topQuestion, answer))
                                }
                            )
                        }
                    }
                }

                if (uiState.selectedSymptoms.isNotEmpty()) {
                    item(key = "differential_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Differentials",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                RxStatusBadge(
                                    text = uiState.rankedDifferentials.size.toString(),
                                    tone = RxStatusTone.PRIMARY,
                                    monospace = true
                                )
                            }
                            Text(
                                text = "Decision support only",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.inkMuted
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    if (uiState.isLoadingConditions) {
                        item(key = "loading_conditions") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                RxShimmerSkeletonList(rowCount = 4)
                            }
                        }
                    } else if (uiState.rankedDifferentials.isEmpty()) {
                        item(key = "no_matching_conditions") {
                            NoMatchingConditionsRow(
                                requireAll = uiState.requireAllSymptoms,
                                onRelaxFilter = { onAction(ClinicalAssessmentAction.SetRequireAllSymptoms(false)) }
                            )
                        }
                    } else {
                        items(
                            items = uiState.rankedDifferentials,
                            key = { "diff_${it.condition.conditionId}" }
                        ) { differential ->
                            val isFirst = uiState.rankedDifferentials.firstOrNull()?.condition?.conditionId ==
                                differential.condition.conditionId
                            ExpandableDifferentialRow(
                                differential = differential,
                                isFirst = isFirst,
                                onOpenDetails = { onAction(ClinicalAssessmentAction.OpenDiseaseDetail(differential.condition)) },
                                onTreat = { onAction(ClinicalAssessmentAction.SelectCondition(differential.condition)) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}
