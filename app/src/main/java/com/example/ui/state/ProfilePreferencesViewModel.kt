package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.export.WorkspaceBackupManager
import com.example.data.worker.BodhiImportWorker
import com.example.domain.format.PriceFormatter
import com.example.domain.model.BodhiDatasetType
import com.example.domain.model.BodhiImportProgress
import com.example.domain.model.UserPreferences
import com.example.domain.repository.ClinicalLookupRepository
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.ui.theme.toAppThemePreference
import com.example.ui.theme.toRxThemeMode
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Feature ViewModel owning clinician profile, DataStore preferences, workspace JSON backup/restore,
 * diagnostics export, and WorkManager-backed BODHI Clinical Knowledge Graph imports.
 */
class ProfilePreferencesViewModel(
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository,
    private val clinicalLookupRepository: ClinicalLookupRepository,
    private val workManager: WorkManager? = null,
    private val workspaceBackupManager: WorkspaceBackupManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfilePreferencesUiState())
    val uiState: StateFlow<ProfilePreferencesUiState> = _uiState.asStateFlow()

    private var bodhiImportJob: Job? = null

    init {
        userPreferencesRepository?.let { prefsRepo ->
            viewModelScope.launch {
                prefsRepo.preferencesFlow.collect { prefs ->
                    _uiState.update {
                        it.copy(
                            themeMode = prefs.themeMode.toRxThemeMode(),
                            defaultActiveOnly = true,
                            clinicianName = prefs.clinicianName,
                            clinicSubtitle = prefs.clinicSubtitle
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            drugRepository.observeCatalogSummary().collect { summary ->
                _uiState.update { it.copy(catalogSummary = summary) }
            }
        }

        viewModelScope.launch {
            clinicalLookupRepository.observeGraphStats().collect { stats ->
                _uiState.update { it.copy(graphStats = stats) }
            }
        }

        viewModelScope.launch {
            recentDrugRepository.observeTopRecents(activeOnly = true, limit = 15).collect { recents ->
                _uiState.update { it.copy(recentDrugCount = recents.size) }
            }
        }

        workManager?.let { wm ->
            viewModelScope.launch {
                wm.getWorkInfosForUniqueWorkFlow(BodhiImportWorker.UNIQUE_WORK_NAME).collect { infos ->
                    val activeInfo = infos.firstOrNull() ?: return@collect
                    val mapped = mapWorkInfoToBodhiProgress(activeInfo)
                    if (mapped != null) {
                        _uiState.update { it.copy(bodhiImportProgress = mapped) }
                    }
                }
            }
        }
    }

    fun onAction(action: ProfileAction) {
        when (action) {
            is ProfileAction.SelectThemeMode -> {
                _uiState.update { it.copy(themeMode = action.mode) }
                viewModelScope.launch {
                    userPreferencesRepository?.setThemeMode(action.mode.toAppThemePreference())
                }
            }
            is ProfileAction.UpdateClinicianIdentity -> {
                val cleanName = action.name.trim().ifEmpty { UserPreferences.DEFAULT_CLINICIAN_NAME }
                val cleanSubtitle = action.subtitle.trim().ifEmpty { UserPreferences.DEFAULT_CLINIC_SUBTITLE }
                _uiState.update {
                    it.copy(clinicianName = cleanName, clinicSubtitle = cleanSubtitle)
                }
                viewModelScope.launch {
                    userPreferencesRepository?.setClinicianIdentity(cleanName, cleanSubtitle)
                }
            }
            ProfileAction.ClearRecents -> {
                viewModelScope.launch { recentDrugRepository.clearRecents() }
            }
            ProfileAction.OpenBodhiImportSheet -> {
                _uiState.update { it.copy(showBodhiImportSheet = true) }
            }
            ProfileAction.DismissBodhiImportSheet -> {
                if (_uiState.value.bodhiImportProgress is BodhiImportProgress.Running) return
                _uiState.update {
                    it.copy(showBodhiImportSheet = false, bodhiImportProgress = BodhiImportProgress.Idle)
                }
            }
            ProfileAction.ReloadBundledBodhiPack -> reloadBundledBodhiPack()
            is ProfileAction.ImportBodhiCsvUri -> importBodhiCsvUri(
                datasetType = action.datasetType,
                uri = action.uri,
                fileName = action.fileName
            )
            is ProfileAction.ImportBodhiCsv -> importBodhiCsv(
                datasetType = action.datasetType,
                inputStreamProvider = action.inputStreamProvider,
                fileName = action.fileName
            )
            ProfileAction.CancelBodhiImport -> {
                workManager?.cancelUniqueWork(BodhiImportWorker.UNIQUE_WORK_NAME)
                bodhiImportJob?.cancel()
                _uiState.update { it.copy(bodhiImportProgress = BodhiImportProgress.Idle) }
            }
            ProfileAction.ResetBodhiToSeed -> resetBodhiToSeed()
            is ProfileAction.ExportWorkspaceBackup -> exportWorkspaceBackup(action.uri)
            is ProfileAction.ImportWorkspaceBackup -> importWorkspaceBackup(action.uri)
            ProfileAction.ClearBackupStatus -> _uiState.update { it.copy(backupStatusMessage = null) }
        }
    }

    fun buildDiagnosticsSummary(): String {
        val state = _uiState.value
        val cat = state.catalogSummary
        val bodhi = state.graphStats
        return buildString {
            appendLine("RXSHEET OFFLINE WORKSPACE DIAGNOSTICS")
            appendLine("=====================================")
            appendLine("Clinician: ${state.clinicianName}")
            appendLine("Desk: ${state.clinicSubtitle}")
            appendLine("Theme: ${state.themeMode.label} (${state.themeMode.subtitle})")
            appendLine("")
            appendLine("INDIAN MEDICINE CATALOGUE (Room FTS4)")
            appendLine("- Source: ${cat.sourceName}")
            appendLine("- Active Brands: ${PriceFormatter.formatCount(cat.activeCount)}")
            appendLine("")
            appendLine("BODHI CLINICAL KNOWLEDGE GRAPH")
            appendLine("- Source: ${bodhi.sourceName}")
            appendLine("- Symptoms: ${PriceFormatter.formatCount(bodhi.symptomCount)}")
            appendLine("- Conditions: ${PriceFormatter.formatCount(bodhi.conditionCount)}")
            appendLine("- Generic Regimens: ${PriceFormatter.formatCount(bodhi.genericMappingCount)}")
            appendLine("- Intl -> Indian Synonyms: ${PriceFormatter.formatCount(bodhi.synonymCount)}")
        }.trim()
    }

    private fun reloadBundledBodhiPack() {
        _uiState.update { it.copy(showBodhiImportSheet = true) }
        val wm = workManager
        if (wm != null) {
            _uiState.update {
                it.copy(
                    bodhiImportProgress = BodhiImportProgress.Running(
                        datasetType = BodhiDatasetType.SYMPTOM_CONDITION_LINKS,
                        processedRows = 0,
                        importedRecords = 0,
                        skippedRows = 0
                    )
                )
            }
            val request = OneTimeWorkRequestBuilder<BodhiImportWorker>()
                .setInputData(workDataOf(BodhiImportWorker.KEY_MODE to BodhiImportWorker.MODE_RELOAD_PACK))
                .build()
            wm.enqueueUniqueWork(BodhiImportWorker.UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            return
        }

        if (bodhiImportJob?.isActive == true) return
        bodhiImportJob = viewModelScope.launch {
            try {
                clinicalLookupRepository.reloadBundledBodhiPack().collect { progress ->
                    _uiState.update { it.copy(bodhiImportProgress = progress) }
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(bodhiImportProgress = BodhiImportProgress.Idle) }
            }
        }
    }

    private fun importBodhiCsvUri(
        datasetType: BodhiDatasetType,
        uri: Uri,
        fileName: String
    ) {
        val wm = workManager ?: return
        _uiState.update {
            it.copy(
                showBodhiImportSheet = true,
                bodhiImportProgress = BodhiImportProgress.Running(
                    datasetType = datasetType,
                    processedRows = 0,
                    importedRecords = 0,
                    skippedRows = 0
                )
            )
        }
        val request = OneTimeWorkRequestBuilder<BodhiImportWorker>()
            .setInputData(
                workDataOf(
                    BodhiImportWorker.KEY_MODE to BodhiImportWorker.MODE_CSV_URI,
                    BodhiImportWorker.KEY_DATASET_TYPE to datasetType.name,
                    BodhiImportWorker.KEY_URI to uri.toString(),
                    BodhiImportWorker.KEY_FILE_NAME to fileName
                )
            )
            .build()
        wm.enqueueUniqueWork(BodhiImportWorker.UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private fun importBodhiCsv(
        datasetType: BodhiDatasetType,
        inputStreamProvider: () -> InputStream,
        fileName: String
    ) {
        if (bodhiImportJob?.isActive == true) return
        _uiState.update { it.copy(showBodhiImportSheet = true) }
        bodhiImportJob = viewModelScope.launch {
            try {
                clinicalLookupRepository.importBodhiCsv(
                    datasetType = datasetType,
                    inputStreamProvider = inputStreamProvider,
                    fileName = fileName
                ).collect { progress ->
                    _uiState.update { it.copy(bodhiImportProgress = progress) }
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(bodhiImportProgress = BodhiImportProgress.Idle) }
            }
        }
    }

    private fun resetBodhiToSeed() {
        if (bodhiImportJob?.isActive == true) return
        workManager?.cancelUniqueWork(BodhiImportWorker.UNIQUE_WORK_NAME)
        viewModelScope.launch {
            clinicalLookupRepository.resetClinicalGraphToSeed()
            _uiState.update {
                it.copy(showBodhiImportSheet = false, bodhiImportProgress = BodhiImportProgress.Idle)
            }
        }
    }

    private fun exportWorkspaceBackup(uri: Uri) {
        val manager = workspaceBackupManager ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBackupBusy = true, backupStatusMessage = null) }
            manager.exportToUri(uri)
                .onSuccess { summary ->
                    _uiState.update {
                        it.copy(
                            isBackupBusy = false,
                            backupStatusMessage = "Backed up ${summary.customTemplatesCount} custom templates & ${summary.finalizedPrescriptionsCount} finalized Rx records."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBackupBusy = false,
                            backupStatusMessage = "Backup failed: ${err.localizedMessage ?: "Unknown error"}"
                        )
                    }
                }
        }
    }

    private fun importWorkspaceBackup(uri: Uri) {
        val manager = workspaceBackupManager ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBackupBusy = true, backupStatusMessage = null) }
            manager.importFromUri(uri)
                .onSuccess { summary ->
                    _uiState.update {
                        it.copy(
                            isBackupBusy = false,
                            backupStatusMessage = "Restored ${summary.customTemplatesCount} custom templates & ${summary.finalizedPrescriptionsCount} finalized Rx records."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBackupBusy = false,
                            backupStatusMessage = "Restore failed: ${err.localizedMessage ?: "Invalid backup file"}"
                        )
                    }
                }
        }
    }

    private fun mapWorkInfoToBodhiProgress(info: WorkInfo): BodhiImportProgress? {
        val showSheet = _uiState.value.showBodhiImportSheet
        if (!showSheet && info.state.isFinished) return null
        val datasetName = info.progress.getString(BodhiImportWorker.KEY_DATASET_TYPE)
            ?: info.outputData.getString(BodhiImportWorker.KEY_DATASET_TYPE)
        val datasetType = BodhiDatasetType.entries.firstOrNull { it.name == datasetName }
            ?: BodhiDatasetType.SYMPTOM_CONDITION_LINKS
        return when (info.state) {
            WorkInfo.State.ENQUEUED,
            WorkInfo.State.BLOCKED,
            WorkInfo.State.RUNNING -> BodhiImportProgress.Running(
                datasetType = datasetType,
                processedRows = info.progress.getInt(BodhiImportWorker.KEY_PROCESSED_ROWS, 0),
                importedRecords = info.progress.getInt(BodhiImportWorker.KEY_IMPORTED_RECORDS, 0),
                skippedRows = info.progress.getInt(BodhiImportWorker.KEY_SKIPPED_ROWS, 0)
            )
            WorkInfo.State.SUCCEEDED -> BodhiImportProgress.Completed(
                datasetType = datasetType,
                totalProcessedRows = info.outputData.getInt(BodhiImportWorker.KEY_PROCESSED_ROWS, 0),
                importedRecords = info.outputData.getInt(BodhiImportWorker.KEY_IMPORTED_RECORDS, 0),
                skippedRows = info.outputData.getInt(BodhiImportWorker.KEY_SKIPPED_ROWS, 0),
                durationMs = info.outputData.getLong(BodhiImportWorker.KEY_DURATION_MS, 0L)
            )
            WorkInfo.State.FAILED -> BodhiImportProgress.Failed(
                info.outputData.getString(BodhiImportWorker.KEY_ERROR_MESSAGE)
                    ?: "BODHI clinical import failed."
            )
            WorkInfo.State.CANCELLED -> BodhiImportProgress.Idle
        }
    }
}

class ProfilePreferencesViewModelFactory(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository,
    private val clinicalLookupRepository: ClinicalLookupRepository,
    private val workManager: WorkManager? = null,
    private val workspaceBackupManager: WorkspaceBackupManager? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfilePreferencesViewModel::class.java)) {
            return ProfilePreferencesViewModel(
                userPreferencesRepository = userPreferencesRepository,
                drugRepository = drugRepository,
                recentDrugRepository = recentDrugRepository,
                clinicalLookupRepository = clinicalLookupRepository,
                workManager = workManager,
                workspaceBackupManager = workspaceBackupManager
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
