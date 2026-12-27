package com.example.di

import android.content.Context
import androidx.work.WorkManager
import com.example.data.RxSheetDataContainer
import com.example.data.export.PrescriptionPdfGenerator
import com.example.data.export.WorkspaceBackupManager
import com.example.domain.ai.AiChatRepository
import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.repository.ClinicalLookupRepository
import com.example.domain.repository.DrugImportRepository
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.JanAushadhiRepository
import com.example.domain.repository.PrescriptionHistoryRepository
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.usecase.SearchDrugsUseCase
import com.example.ui.ai.ClinicalGeminiService
import com.example.ui.platform.NetworkStatusMonitor
import com.example.ui.state.ActiveConsultationStore
import com.example.ui.state.AiChatViewModelFactory
import com.example.ui.state.ClinicalAssessmentViewModelFactory
import com.example.ui.state.ClinicalToolsViewModelFactory
import com.example.ui.state.DrugSearchViewModelFactory
import com.example.ui.state.ProfilePreferencesViewModelFactory
import com.example.ui.state.QuickOpdViewModelFactory

/**
 * Process-scoped manual dependency container using zero-KSP lazy constructor injection.
 * Defers Room, WorkManager, and feature repositories until first access so Activity startup
 * remains completely non-blocking.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val dataContainer: RxSheetDataContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RxSheetDataContainer.getInstance(appContext)
    }

    val drugRepository: DrugRepository get() = dataContainer.drugRepository
    val recentDrugRepository: RecentDrugRepository get() = dataContainer.recentDrugRepository
    val drugImportRepository: DrugImportRepository get() = dataContainer.drugImportRepository
    val clinicalLookupRepository: ClinicalLookupRepository get() = dataContainer.clinicalLookupRepository
    val quickRxRepository: QuickRxRepository get() = dataContainer.quickRxRepository
    val janAushadhiRepository: JanAushadhiRepository get() = dataContainer.janAushadhiRepository
    val userPreferencesRepository: UserPreferencesRepository get() = dataContainer.userPreferencesRepository
    val prescriptionHistoryRepository: PrescriptionHistoryRepository get() = dataContainer.prescriptionHistoryRepository
    val aiChatRepository: AiChatRepository get() = dataContainer.aiChatRepository
    val clinicalGeminiService: ClinicalGeminiService by lazy(LazyThreadSafetyMode.PUBLICATION) { ClinicalGeminiService() }
    val networkStatusMonitor: NetworkStatusMonitor by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { NetworkStatusMonitor(appContext) }

    val pdfGenerator: PrescriptionPdfGenerator get() = dataContainer.pdfGenerator
    val workspaceBackupManager: WorkspaceBackupManager get() = dataContainer.workspaceBackupManager

    val searchDrugsUseCase: SearchDrugsUseCase by lazy(LazyThreadSafetyMode.PUBLICATION) {
        SearchDrugsUseCase(
            drugRepository = drugRepository,
            recentDrugRepository = recentDrugRepository
        )
    }

    val workManager: WorkManager? by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        runCatching { WorkManager.getInstance(appContext) }.getOrNull()
    }

    val domainModule: DomainModule by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DomainModule(
            quickRxRepositoryProvider = { quickRxRepository },
            userPreferencesRepositoryProvider = { userPreferencesRepository },
            prescriptionHistoryRepositoryProvider = { prescriptionHistoryRepository }
        )
    }

    val safetyEngine: PrescriptionSafetyEngine get() = domainModule.safetyEngine
    val clinicalSessionStore: ActiveConsultationStore get() = domainModule.clinicalSessionStore

    fun warmUpAsync() {
        dataContainer.warmUpAsync()
    }

    fun createDrugSearchViewModelFactory(): DrugSearchViewModelFactory =
        DrugSearchViewModelFactory(
            drugRepository = drugRepository,
            recentDrugRepository = recentDrugRepository,
            drugImportRepository = drugImportRepository,
            clinicalLookupRepository = clinicalLookupRepository,
            userPreferencesRepository = userPreferencesRepository,
            janAushadhiRepository = janAushadhiRepository,
            quickRxRepository = quickRxRepository,
            workManager = workManager
        )

    fun createClinicalAssessmentViewModelFactory(): ClinicalAssessmentViewModelFactory =
        ClinicalAssessmentViewModelFactory(
            clinicalLookupRepository = clinicalLookupRepository,
            drugRepository = drugRepository,
            recentDrugRepository = recentDrugRepository,
            sessionStore = clinicalSessionStore,
            safetyEngine = safetyEngine,
            searchDrugsUseCase = searchDrugsUseCase,
            quickRxRepository = quickRxRepository
        )

    fun createQuickOpdViewModelFactory(): QuickOpdViewModelFactory =
        QuickOpdViewModelFactory(
            quickRxRepository = quickRxRepository,
            clinicalLookupRepository = clinicalLookupRepository,
            sessionStore = clinicalSessionStore,
            searchDrugsUseCase = searchDrugsUseCase,
            janAushadhiRepository = janAushadhiRepository
        )

    fun createClinicalToolsViewModelFactory(): ClinicalToolsViewModelFactory =
        ClinicalToolsViewModelFactory(
            quickRxRepository = quickRxRepository,
            drugRepository = drugRepository,
            recentDrugRepository = recentDrugRepository,
            sessionStore = clinicalSessionStore,
            safetyEngine = safetyEngine,
            searchDrugsUseCase = searchDrugsUseCase
        )

    fun createProfilePreferencesViewModelFactory(): ProfilePreferencesViewModelFactory =
        ProfilePreferencesViewModelFactory(
            userPreferencesRepository = userPreferencesRepository,
            drugRepository = drugRepository,
            recentDrugRepository = recentDrugRepository,
            clinicalLookupRepository = clinicalLookupRepository,
            workManager = workManager,
            workspaceBackupManager = workspaceBackupManager
        )

    fun createAiChatViewModelFactory(): AiChatViewModelFactory =
        AiChatViewModelFactory(
            aiChatRepository = aiChatRepository,
            geminiService = clinicalGeminiService,
            sessionStore = clinicalSessionStore,
            networkStatusMonitor = networkStatusMonitor
        )
}
