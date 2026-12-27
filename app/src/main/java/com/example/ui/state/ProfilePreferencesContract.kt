package com.example.ui.state

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.domain.model.BodhiDatasetType
import com.example.domain.model.BodhiImportProgress
import com.example.domain.model.CatalogSummary
import com.example.domain.model.ClinicalGraphStats
import com.example.domain.model.UserPreferences
import com.example.ui.theme.RxThemeMode
import java.io.InputStream

@Immutable
data class ProfilePreferencesUiState(
    val themeMode: RxThemeMode = RxThemeMode.SYSTEM,
    val defaultActiveOnly: Boolean = true,
    val clinicianName: String = UserPreferences.DEFAULT_CLINICIAN_NAME,
    val clinicSubtitle: String = UserPreferences.DEFAULT_CLINIC_SUBTITLE,
    val catalogSummary: CatalogSummary = CatalogSummary(),
    val graphStats: ClinicalGraphStats = ClinicalGraphStats(),
    val recentDrugCount: Int = 0,
    val showBodhiImportSheet: Boolean = false,
    val bodhiImportProgress: BodhiImportProgress = BodhiImportProgress.Idle,
    val backupStatusMessage: String? = null,
    val isBackupBusy: Boolean = false
)

sealed interface ProfileAction {
    data class SelectThemeMode(val mode: RxThemeMode) : ProfileAction
    data class UpdateClinicianIdentity(val name: String, val subtitle: String) : ProfileAction
    data object ClearRecents : ProfileAction
    data object OpenBodhiImportSheet : ProfileAction
    data object DismissBodhiImportSheet : ProfileAction
    data object ReloadBundledBodhiPack : ProfileAction
    data class ImportBodhiCsvUri(
        val datasetType: BodhiDatasetType,
        val uri: Uri,
        val fileName: String
    ) : ProfileAction
    data class ImportBodhiCsv(
        val datasetType: BodhiDatasetType,
        val inputStreamProvider: () -> InputStream,
        val fileName: String
    ) : ProfileAction
    data object CancelBodhiImport : ProfileAction
    data object ResetBodhiToSeed : ProfileAction
    data class ExportWorkspaceBackup(val uri: Uri) : ProfileAction
    data class ImportWorkspaceBackup(val uri: Uri) : ProfileAction
    data object ClearBackupStatus : ProfileAction
}
