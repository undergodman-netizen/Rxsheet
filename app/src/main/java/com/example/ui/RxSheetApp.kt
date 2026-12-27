package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.di.AppContainer
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.model.BodhiDatasetType
import com.example.ui.components.AiChatWorkspace
import com.example.ui.components.BodhiImportSheet
import com.example.ui.components.CsvImportSheet
import com.example.ui.components.DrugCatalogueWorkspace
import com.example.ui.components.Home3DLauncherGrid
import com.example.ui.components.LocalToastController
import com.example.ui.components.MinimalProfilePane
import com.example.ui.components.MyTemplatesManagerWorkspace
import com.example.ui.components.PatientContextBottomSheet
import com.example.ui.components.PediatricDoseCalcWorkspace
import com.example.ui.components.QuickRxPane
import com.example.ui.components.RecentRxLogWorkspace
import com.example.ui.components.StackedToastHost
import com.example.ui.components.StandaloneSafetyCheckWorkspace
import com.example.ui.components.SymptomWizardPane
import com.example.ui.components.ToastController
import com.example.ui.components.ToastTone
import com.example.ui.navigation.AppDestination
import com.example.ui.navigation.toAppDestination
import com.example.ui.platform.PlatformHelpers
import com.example.ui.state.AiChatViewModel
import com.example.ui.state.ClinicalAssessmentAction
import com.example.ui.state.ClinicalAssessmentViewModel
import com.example.ui.state.ClinicalToolsAction
import com.example.ui.state.ClinicalToolsViewModel
import com.example.ui.state.DrugCatalogueAction
import com.example.ui.state.DrugSearchViewModel
import com.example.ui.state.ProfileAction
import com.example.ui.state.ProfilePreferencesViewModel
import com.example.ui.state.QuickOpdAction
import com.example.ui.state.QuickOpdViewModel
import kotlinx.coroutines.launch

/**
 * Clean, adaptive Navigation Compose shell for RxSheet using typed [AppDestination] routes.
 * Scopes each feature ViewModel lazily to its active NavBackStackEntry while sharing
 * consultation session state through [AppContainer.clinicalSessionStore].
 */
@Composable
fun RxSheetApp(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val sessionStore = container.clinicalSessionStore
    val sessionState by sessionStore.state.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val toastController = remember { ToastController() }

    var showPatientContextSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(sessionStore) {
        sessionStore.openPatientContextRequests.collect {
            showPatientContextSheet = true
        }
    }

    val navigateTo: (AppDestination) -> Unit = remember(navController) {
        { destination ->
            navController.navigate(destination) {
                launchSingleTop = true
            }
        }
    }

    val navigateBackToHub: () -> Unit = remember(navController) {
        {
            if (!navController.popBackStack(AppDestination.Hub, inclusive = false)) {
                navController.navigate(AppDestination.Hub) {
                    launchSingleTop = true
                }
            }
        }
    }

    var pendingBodhiDatasetType by rememberSaveable {
        mutableStateOf(BodhiDatasetType.SYMPTOM_CONDITION_LINKS)
    }
    var csvUriCallback by remember { mutableStateOf<((Uri) -> Unit)?>(null) }
    var bodhiUriCallback by remember { mutableStateOf<((Uri, BodhiDatasetType) -> Unit)?>(null) }
    var backupExportCallback by remember { mutableStateOf<((Uri) -> Unit)?>(null) }
    var backupImportCallback by remember { mutableStateOf<((Uri) -> Unit)?>(null) }

    val csvDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            csvUriCallback?.invoke(uri)
        }
    }

    val bodhiCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            bodhiUriCallback?.invoke(uri, pendingBodhiDatasetType)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            backupExportCallback?.invoke(uri)
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            backupImportCallback?.invoke(uri)
        }
    }

    val dispatchDrugCsvUri: (DrugSearchViewModel, Uri) -> Unit = remember(context, container) {
        { vm, uri ->
            val fileName = PlatformHelpers.resolveFileName(context.contentResolver, uri) ?: "indian_medicines.csv"
            val fileSize = PlatformHelpers.resolveFileSize(context.contentResolver, uri)
            if (container.workManager != null) {
                vm.onAction(
                    DrugCatalogueAction.StartCsvImportUri(
                        uri = uri,
                        fileName = fileName,
                        totalBytes = fileSize
                    )
                )
            } else {
                vm.onAction(
                    DrugCatalogueAction.StartCsvImport(
                        inputStreamProvider = {
                            context.contentResolver.openInputStream(uri)
                                ?: throw IllegalStateException("Cannot open input stream for $uri")
                        },
                        fileName = fileName,
                        totalBytes = fileSize
                    )
                )
            }
        }
    }

    val dispatchBodhiCsvUri: (ProfilePreferencesViewModel, Uri, BodhiDatasetType) -> Unit = remember(context, container) {
        { vm, uri, datasetType ->
            val fileName = PlatformHelpers.resolveFileName(context.contentResolver, uri) ?: "bodhi_clinical.csv"
            if (container.workManager != null) {
                vm.onAction(
                    ProfileAction.ImportBodhiCsvUri(
                        datasetType = datasetType,
                        uri = uri,
                        fileName = fileName
                    )
                )
            } else {
                vm.onAction(
                    ProfileAction.ImportBodhiCsv(
                        datasetType = datasetType,
                        inputStreamProvider = {
                            context.contentResolver.openInputStream(uri)
                                ?: throw IllegalStateException("Cannot open input stream for $uri")
                        },
                        fileName = fileName
                    )
                )
            }
        }
    }

    val exportPdfDraft: (OpdPrescriptionDraft, ClinicalPatientContext, String, Long) -> Unit = remember(
        container,
        context,
        coroutineScope,
        sessionState.clinicianName,
        sessionState.clinicSubtitle,
        toastController
    ) {
        { draft, patientCtx, ptName, timestampMs ->
            coroutineScope.launch {
                container.pdfGenerator.generatePdf(
                    draft = draft,
                    patientContext = patientCtx,
                    clinicianName = sessionState.clinicianName,
                    clinicSubtitle = sessionState.clinicSubtitle,
                    patientName = ptName,
                    timestampMs = timestampMs
                ).onSuccess { pdfFile ->
                    PlatformHelpers.sharePdfFile(
                        context = context,
                        file = pdfFile,
                        subject = "OPD Prescription - ${draft.allDiagnosesLabel}",
                        chooserTitle = "Share OPD Prescription PDF"
                    )
                }.onFailure { err ->
                    toastController.show(
                        title = "PDF export failed",
                        subtitle = err.localizedMessage ?: "Unable to generate PDF slip",
                        tone = ToastTone.ERROR
                    )
                }
            }
        }
    }

    if (showPatientContextSheet) {
        PatientContextBottomSheet(
            initialContext = sessionState.patientContext,
            initialPatientName = sessionState.patientName,
            onSave = { updatedContext, updatedName ->
                sessionStore.updatePatientContextAndName(updatedContext, updatedName)
                showPatientContextSheet = false
            },
            onDismiss = { showPatientContextSheet = false }
        )
    }

    CompositionLocalProvider(LocalToastController provides toastController) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isExpandedWidth = maxWidth >= 840.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.Hub,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<AppDestination.Hub> {
                            Home3DLauncherGrid(
                                clinicianName = sessionState.clinicianName,
                                prescriptionDraft = sessionState.prescriptionDraft,
                                recentRxCount = sessionState.recentFinalizedRxs.size,
                                onSelectDestination = { destination ->
                                    navigateTo(destination.toAppDestination())
                                },
                                onOpenActiveRx = { navigateTo(AppDestination.RxBuilder()) },
                                onSearchFormulary = { query ->
                                    navigateTo(
                                        AppDestination.Formulary(
                                            initialQuery = query.trim().ifBlank { null }
                                        )
                                    )
                                }
                            )
                        }

                        composable<AppDestination.QuickRx> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppDestination.QuickRx>()
                            val quickOpdViewModel: QuickOpdViewModel = viewModel(
                                factory = container.createQuickOpdViewModelFactory()
                            )
                            val quickOpdUiState by quickOpdViewModel.uiState.collectAsStateWithLifecycle()

                            LaunchedEffect(args.templateId, args.openBuilder) {
                                args.templateId?.let { templateId ->
                                    if (args.openBuilder) {
                                        quickOpdViewModel.selectTemplateById(templateId)
                                    } else {
                                        quickOpdViewModel.inspectTemplateById(templateId)
                                    }
                                }
                            }

                            QuickRxPane(
                                uiState = quickOpdUiState,
                                onAction = quickOpdViewModel::onAction,
                                onFormatPrescriptionText = sessionStore::formatCurrentPrescriptionText,
                                onBack = navigateBackToHub,
                                initialOpenBuilder = args.openBuilder,
                                onNavigateToBodhiCondition = { conditionId ->
                                    navigateTo(AppDestination.DiseaseDetail(conditionId = conditionId))
                                },
                                onNavigateToDrugDetail = { drugId ->
                                    navigateTo(AppDestination.DrugDetail(drugId = drugId))
                                },
                                onExportPdf = {
                                    sessionState.prescriptionDraft?.let { activeDraft ->
                                        exportPdfDraft(
                                            activeDraft,
                                            sessionState.patientContext,
                                            sessionState.patientName,
                                            System.currentTimeMillis()
                                        )
                                    }
                                }
                            )
                        }

                        composable<AppDestination.RxBuilder> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppDestination.RxBuilder>()
                            val quickOpdViewModel: QuickOpdViewModel = viewModel(
                                factory = container.createQuickOpdViewModelFactory()
                            )
                            val quickOpdUiState by quickOpdViewModel.uiState.collectAsStateWithLifecycle()

                            LaunchedEffect(args.templateId) {
                                args.templateId?.let { quickOpdViewModel.selectTemplateById(it) }
                            }

                            QuickRxPane(
                                uiState = quickOpdUiState,
                                onAction = quickOpdViewModel::onAction,
                                onFormatPrescriptionText = sessionStore::formatCurrentPrescriptionText,
                                onBack = {
                                    if (!navController.popBackStack()) navigateBackToHub()
                                },
                                initialOpenBuilder = true,
                                onNavigateToBodhiCondition = { conditionId ->
                                    navigateTo(AppDestination.DiseaseDetail(conditionId = conditionId))
                                },
                                onNavigateToDrugDetail = { drugId ->
                                    navigateTo(AppDestination.DrugDetail(drugId = drugId))
                                },
                                onExportPdf = {
                                    sessionState.prescriptionDraft?.let { activeDraft ->
                                        exportPdfDraft(
                                            activeDraft,
                                            sessionState.patientContext,
                                            sessionState.patientName,
                                            System.currentTimeMillis()
                                        )
                                    }
                                }
                            )
                        }

                        composable<AppDestination.Clinical> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppDestination.Clinical>()
                            val assessmentViewModel: ClinicalAssessmentViewModel = viewModel(
                                factory = container.createClinicalAssessmentViewModelFactory()
                            )
                            val assessmentUiState by assessmentViewModel.uiState.collectAsStateWithLifecycle()

                            LaunchedEffect(args.initialMode, args.conditionId) {
                                assessmentViewModel.initializeRoute(
                                    initialMode = args.initialMode,
                                    conditionId = args.conditionId
                                )
                            }

                            SymptomWizardPane(
                                uiState = assessmentUiState,
                                onAction = assessmentViewModel::onAction,
                                onFormatPrescriptionText = sessionStore::formatCurrentPrescriptionText,
                                onBackToHub = navigateBackToHub,
                                onOpenOpdProtocol = { templateId ->
                                    navigateTo(AppDestination.QuickRx(templateId = templateId, openBuilder = false))
                                },
                                onExportPdf = {
                                    sessionState.prescriptionDraft?.let { activeDraft ->
                                        exportPdfDraft(
                                            activeDraft,
                                            sessionState.patientContext,
                                            sessionState.patientName,
                                            System.currentTimeMillis()
                                        )
                                    }
                                }
                            )
                        }

                        composable<AppDestination.DiseaseDetail> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppDestination.DiseaseDetail>()
                            val assessmentViewModel: ClinicalAssessmentViewModel = viewModel(
                                factory = container.createClinicalAssessmentViewModelFactory()
                            )
                            val assessmentUiState by assessmentViewModel.uiState.collectAsStateWithLifecycle()

                            LaunchedEffect(args.conditionId) {
                                assessmentViewModel.loadDiseaseDetailById(args.conditionId)
                            }

                            SymptomWizardPane(
                                uiState = assessmentUiState,
                                onAction = assessmentViewModel::onAction,
                                onFormatPrescriptionText = sessionStore::formatCurrentPrescriptionText,
                                onBackToHub = {
                                    if (!navController.popBackStack()) navigateBackToHub()
                                },
                                onOpenOpdProtocol = { templateId ->
                                    navigateTo(AppDestination.QuickRx(templateId = templateId, openBuilder = false))
                                },
                                onExportPdf = {
                                    sessionState.prescriptionDraft?.let { activeDraft ->
                                        exportPdfDraft(
                                            activeDraft,
                                            sessionState.patientContext,
                                            sessionState.patientName,
                                            System.currentTimeMillis()
                                        )
                                    }
                                }
                            )
                        }

                        composable<AppDestination.Formulary> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppDestination.Formulary>()
                            val drugViewModel: DrugSearchViewModel = viewModel(
                                factory = container.createDrugSearchViewModelFactory()
                            )
                            val drugUiState by drugViewModel.uiState.collectAsStateWithLifecycle()

                            LaunchedEffect(args.initialFilter, args.initialQuery) {
                                drugViewModel.applyInitialFilter(args.initialFilter, args.initialQuery)
                            }

                            if (drugUiState.isImportSheetOpen) {
                                CsvImportModalHost(
                                    drugUiState = drugUiState,
                                    drugViewModel = drugViewModel,
                                    onPickCsvFile = {
                                        csvUriCallback = { uri -> dispatchDrugCsvUri(drugViewModel, uri) }
                                        csvDocumentLauncher.launch(PlatformHelpers.CSV_MIME_TYPES)
                                    },
                                    onDismiss = { drugViewModel.onAction(DrugCatalogueAction.DismissImportSheet) }
                                )
                            }

                            DrugCatalogueWorkspace(
                                isExpandedWidth = isExpandedWidth,
                                uiState = drugUiState,
                                activeCondition = null,
                                activeGeneric = null,
                                prescriptionDraft = sessionState.prescriptionDraft,
                                onAction = drugViewModel::onAction,
                                onAddBrandToActivePrescription = { _, _ -> },
                                onAddDirectToActivePrescription = { drug ->
                                    sessionStore.addCatalogDrugToActiveDraft(drug)
                                    toastController.show(
                                        title = "Added to Active Rx",
                                        subtitle = drug.name,
                                        tone = ToastTone.SUCCESS
                                    )
                                },
                                onOpenIndicationProtocol = { ind ->
                                    drugViewModel.onAction(DrugCatalogueAction.ClearSelectedDrug)
                                    val opdId = ind.opdTemplateId
                                    if (opdId != null) {
                                        navigateTo(AppDestination.QuickRx(templateId = opdId, openBuilder = false))
                                    } else {
                                        navigateTo(AppDestination.DiseaseDetail(conditionId = ind.conditionId))
                                    }
                                },
                                onNavigateBackToHub = navigateBackToHub,
                                onOpenActiveRx = { navigateTo(AppDestination.RxBuilder()) }
                            )
                        }

                        composable<AppDestination.DrugDetail> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppDestination.DrugDetail>()
                            val drugViewModel: DrugSearchViewModel = viewModel(
                                factory = container.createDrugSearchViewModelFactory()
                            )
                            val drugUiState by drugViewModel.uiState.collectAsStateWithLifecycle()

                            LaunchedEffect(args.drugId) {
                                drugViewModel.loadDrugById(args.drugId)
                            }

                            DrugCatalogueWorkspace(
                                isExpandedWidth = isExpandedWidth,
                                uiState = drugUiState,
                                activeCondition = null,
                                activeGeneric = null,
                                prescriptionDraft = sessionState.prescriptionDraft,
                                onAction = drugViewModel::onAction,
                                onAddBrandToActivePrescription = { _, _ -> },
                                onAddDirectToActivePrescription = { drug ->
                                    sessionStore.addCatalogDrugToActiveDraft(drug)
                                    toastController.show(
                                        title = "Added to Active Rx",
                                        subtitle = drug.name,
                                        tone = ToastTone.SUCCESS
                                    )
                                },
                                onOpenIndicationProtocol = { ind ->
                                    drugViewModel.onAction(DrugCatalogueAction.ClearSelectedDrug)
                                    val opdId = ind.opdTemplateId
                                    if (opdId != null) {
                                        navigateTo(AppDestination.QuickRx(templateId = opdId, openBuilder = false))
                                    } else {
                                        navigateTo(AppDestination.DiseaseDetail(conditionId = ind.conditionId))
                                    }
                                },
                                onNavigateBackToHub = {
                                    if (!navController.popBackStack()) navigateBackToHub()
                                },
                                onOpenActiveRx = { navigateTo(AppDestination.RxBuilder()) }
                            )
                        }

                        composable<AppDestination.SafetyTools> {
                            val toolsViewModel: ClinicalToolsViewModel = viewModel(
                                factory = container.createClinicalToolsViewModelFactory()
                            )
                            val toolsUiState by toolsViewModel.uiState.collectAsStateWithLifecycle()

                            LaunchedEffect(Unit) {
                                toolsViewModel.onAction(ClinicalToolsAction.SyncSandboxFromActiveDraft)
                            }

                            StandaloneSafetyCheckWorkspace(
                                uiState = toolsUiState,
                                onAction = toolsViewModel::onAction,
                                onBack = navigateBackToHub
                            )
                        }

                        composable<AppDestination.Templates> {
                            val toolsViewModel: ClinicalToolsViewModel = viewModel(
                                factory = container.createClinicalToolsViewModelFactory()
                            )
                            val toolsUiState by toolsViewModel.uiState.collectAsStateWithLifecycle()

                            MyTemplatesManagerWorkspace(
                                templates = toolsUiState.templates,
                                onSelectTemplate = { template ->
                                    navigateTo(AppDestination.QuickRx(templateId = template.id, openBuilder = false))
                                },
                                onDeleteTemplate = { templateId ->
                                    toolsViewModel.onAction(ClinicalToolsAction.DeleteTemplate(templateId))
                                },
                                onBack = navigateBackToHub
                            )
                        }

                        composable<AppDestination.PediatricCalc> {
                            val toolsViewModel: ClinicalToolsViewModel = viewModel(
                                factory = container.createClinicalToolsViewModelFactory()
                            )
                            val toolsUiState by toolsViewModel.uiState.collectAsStateWithLifecycle()

                            PediatricDoseCalcWorkspace(
                                uiState = toolsUiState,
                                onAction = toolsViewModel::onAction,
                                onBack = navigateBackToHub
                            )
                        }

                        composable<AppDestination.RxHistory> {
                            val toolsViewModel: ClinicalToolsViewModel = viewModel(
                                factory = container.createClinicalToolsViewModelFactory()
                            )
                            val toolsUiState by toolsViewModel.uiState.collectAsStateWithLifecycle()

                            RecentRxLogWorkspace(
                                recentRxs = toolsUiState.recentFinalizedRxs,
                                onReloadDraft = { draft, patientName ->
                                    toolsViewModel.onAction(
                                        ClinicalToolsAction.ReloadFinalizedDraft(draft, patientName)
                                    )
                                    navigateTo(AppDestination.QuickRx(openBuilder = true))
                                },
                                onExportPdf = { rx ->
                                    exportPdfDraft(
                                        rx.draft,
                                        rx.patientContext,
                                        rx.patientName,
                                        rx.timestamp
                                    )
                                },
                                onBack = navigateBackToHub
                            )
                        }

                        composable<AppDestination.RxHistoryDetail> { backStackEntry ->
                            val args = backStackEntry.toRoute<AppDestination.RxHistoryDetail>()
                            val toolsViewModel: ClinicalToolsViewModel = viewModel(
                                factory = container.createClinicalToolsViewModelFactory()
                            )
                            val toolsUiState by toolsViewModel.uiState.collectAsStateWithLifecycle()

                            RecentRxLogWorkspace(
                                recentRxs = toolsUiState.recentFinalizedRxs,
                                initialSelectedRxId = args.rxId,
                                onReloadDraft = { draft, patientName ->
                                    toolsViewModel.onAction(
                                        ClinicalToolsAction.ReloadFinalizedDraft(draft, patientName)
                                    )
                                    navigateTo(AppDestination.QuickRx(openBuilder = true))
                                },
                                onExportPdf = { rx ->
                                    exportPdfDraft(
                                        rx.draft,
                                        rx.patientContext,
                                        rx.patientName,
                                        rx.timestamp
                                    )
                                },
                                onBack = {
                                    if (!navController.popBackStack()) navigateBackToHub()
                                }
                            )
                        }

                        composable<AppDestination.Profile> {
                            val profileViewModel: ProfilePreferencesViewModel = viewModel(
                                factory = container.createProfilePreferencesViewModelFactory()
                            )
                            val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
                            var showProfileCsvImportSheet by rememberSaveable { mutableStateOf(false) }

                            if (showProfileCsvImportSheet) {
                                val drugViewModel: DrugSearchViewModel = viewModel(
                                    factory = container.createDrugSearchViewModelFactory()
                                )
                                val drugUiState by drugViewModel.uiState.collectAsStateWithLifecycle()
                                LaunchedEffect(Unit) {
                                    if (!drugUiState.isImportSheetOpen) {
                                        drugViewModel.onAction(DrugCatalogueAction.OpenImportSheet)
                                    }
                                }
                                CsvImportModalHost(
                                    drugUiState = drugUiState,
                                    drugViewModel = drugViewModel,
                                    onPickCsvFile = {
                                        csvUriCallback = { uri -> dispatchDrugCsvUri(drugViewModel, uri) }
                                        csvDocumentLauncher.launch(PlatformHelpers.CSV_MIME_TYPES)
                                    },
                                    onDismiss = {
                                        drugViewModel.onAction(DrugCatalogueAction.DismissImportSheet)
                                        showProfileCsvImportSheet = false
                                    }
                                )
                            }

                            if (profileUiState.showBodhiImportSheet) {
                                BodhiImportModalHost(
                                    profileUiState = profileUiState,
                                    profileViewModel = profileViewModel,
                                    onPickBodhiCsv = { datasetType ->
                                        pendingBodhiDatasetType = datasetType
                                        bodhiUriCallback = { uri, type ->
                                            dispatchBodhiCsvUri(profileViewModel, uri, type)
                                        }
                                        bodhiCsvLauncher.launch(PlatformHelpers.CSV_MIME_TYPES)
                                    },
                                    onDismiss = {
                                        profileViewModel.onAction(ProfileAction.DismissBodhiImportSheet)
                                    }
                                )
                            }

                            MinimalProfilePane(
                                catalogSummary = profileUiState.catalogSummary,
                                bodhiSummary = profileUiState.graphStats,
                                onOpenImportSheet = { showProfileCsvImportSheet = true },
                                onOpenBodhiImportSheet = {
                                    profileViewModel.onAction(ProfileAction.OpenBodhiImportSheet)
                                },
                                onOpenRxSheet = { navigateTo(AppDestination.Formulary()) },
                                themeMode = profileUiState.themeMode,
                                onSelectThemeMode = {
                                    profileViewModel.onAction(ProfileAction.SelectThemeMode(it))
                                },
                                clinicianName = profileUiState.clinicianName,
                                clinicSubtitle = profileUiState.clinicSubtitle,
                                recentCount = profileUiState.recentDrugCount,
                                onUpdateClinicianIdentity = { name, subtitle ->
                                    profileViewModel.onAction(
                                        ProfileAction.UpdateClinicianIdentity(name, subtitle)
                                    )
                                },
                                onClearRecents = {
                                    profileViewModel.onAction(ProfileAction.ClearRecents)
                                },
                                backupStatusMessage = profileUiState.backupStatusMessage,
                                isBackupBusy = profileUiState.isBackupBusy,
                                onExportWorkspaceBackup = {
                                    backupExportCallback = { uri ->
                                        profileViewModel.onAction(ProfileAction.ExportWorkspaceBackup(uri))
                                    }
                                    backupExportLauncher.launch("rxsheet_backup_${System.currentTimeMillis()}.json")
                                },
                                onImportWorkspaceBackup = {
                                    backupImportCallback = { uri ->
                                        profileViewModel.onAction(ProfileAction.ImportWorkspaceBackup(uri))
                                    }
                                    backupImportLauncher.launch(PlatformHelpers.JSON_MIME_TYPES)
                                },
                                onBack = navigateBackToHub
                            )
                        }

                        composable<AppDestination.AiChat> {
                            val aiChatViewModel: AiChatViewModel = viewModel(
                                factory = container.createAiChatViewModelFactory()
                            )
                            val aiChatUiState by aiChatViewModel.uiState.collectAsStateWithLifecycle()

                            AiChatWorkspace(
                                uiState = aiChatUiState,
                                onAction = aiChatViewModel::onAction,
                                onBack = navigateBackToHub,
                                onOpenFormulary = { navigateTo(AppDestination.Formulary()) }
                            )
                        }
                    }
                }
            }

            StackedToastHost(
                controller = toastController,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun CsvImportModalHost(
    drugUiState: com.example.ui.state.RxSheetUiState,
    drugViewModel: DrugSearchViewModel,
    onPickCsvFile: () -> Unit,
    onDismiss: () -> Unit
) {
    CsvImportSheet(
        catalogSummary = drugUiState.catalogSummary,
        importProgress = drugUiState.importProgress,
        onPickCsvFile = onPickCsvFile,
        onImportFromGitHub = {
            drugViewModel.onAction(DrugCatalogueAction.ImportFromGitHub)
        },
        onCancelImport = { drugViewModel.onAction(DrugCatalogueAction.CancelImport) },
        onRestoreBundled = {
            drugViewModel.onAction(DrugCatalogueAction.RestoreBundledCatalog)
        },
        onResetToSeed = {
            drugViewModel.onAction(DrugCatalogueAction.ResetToSeedCatalog)
        },
        onDismiss = onDismiss
    )
}

@Composable
private fun BodhiImportModalHost(
    profileUiState: com.example.ui.state.ProfilePreferencesUiState,
    profileViewModel: ProfilePreferencesViewModel,
    onPickBodhiCsv: (BodhiDatasetType) -> Unit,
    onDismiss: () -> Unit
) {
    BodhiImportSheet(
        graphSummary = profileUiState.graphStats,
        importProgress = profileUiState.bodhiImportProgress,
        onReloadBundledPack = {
            profileViewModel.onAction(ProfileAction.ReloadBundledBodhiPack)
        },
        onCancelSync = {
            profileViewModel.onAction(ProfileAction.CancelBodhiImport)
        },
        onPickBodhiCsv = onPickBodhiCsv,
        onResetToSeed = {
            profileViewModel.onAction(ProfileAction.ResetBodhiToSeed)
        },
        onDismiss = onDismiss
    )
}
