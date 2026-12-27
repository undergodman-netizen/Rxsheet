package com.example.data

import android.content.Context
import com.example.data.export.PrescriptionPdfGenerator
import com.example.data.export.WorkspaceBackupManager
import com.example.data.local.PrebuiltDatabaseBootstrapper
import com.example.data.local.RxSheetDatabase
import com.example.data.preferences.DataStoreUserPreferencesRepository
import com.example.data.repository.DraftJsonSerializer
import com.example.data.repository.RoomAiChatRepository
import com.example.data.repository.RoomClinicalLookupRepository
import com.example.data.repository.RoomDrugImportRepository
import com.example.data.repository.RoomDrugRepository
import com.example.data.repository.RoomJanAushadhiRepository
import com.example.data.repository.RoomPrescriptionHistoryRepository
import com.example.data.repository.RoomQuickRxRepository
import com.example.data.repository.RoomRecentDrugRepository
import com.example.domain.ai.AiChatRepository
import com.example.domain.bodhi.BodhiPackParser
import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.repository.ClinicalLookupRepository
import com.example.domain.repository.DrugImportRepository
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.JanAushadhiRepository
import com.example.domain.repository.PrescriptionHistoryRepository
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.repository.UserPreferencesRepository
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Process-wide lazy dependency container inside `:data` so cold start touches zero disk/SQLite
 * on the main thread while WorkManager workers and `:app` share identical singleton instances.
 */
class RxSheetDataContainer(context: Context) {

    private val appContext = context.applicationContext
    private val warmUpStarted = AtomicBoolean(false)

    val appScope: CoroutineScope by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    val database: RxSheetDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RxSheetDatabase.getInstance(appContext)
    }

    private val drugDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { database.drugDao() }
    private val clinicalDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { database.clinicalLookupDao() }
    private val quickTemplateDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { database.quickTemplateDao() }
    private val finalizedPrescriptionDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { database.finalizedPrescriptionDao() }
    private val aiChatDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { database.aiChatDao() }
    private val janAushadhiDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { database.janAushadhiDao() }
    private val adultOpdProtocolDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { database.adultOpdProtocolDao() }

    internal val draftJsonSerializer: DraftJsonSerializer by lazy(LazyThreadSafetyMode.PUBLICATION) {
        DraftJsonSerializer()
    }

    private val bundledCatalogStreamProvider: () -> java.io.InputStream = {
        runCatching {
            appContext.assets.open(StreamingCsvParserCore.BUNDLED_ASSET_FILE_NAME)
        }.getOrElse {
            appContext.assets.open("indian_medicine_data.csv")
        }
    }
    private val filesDirProvider: () -> java.io.File = { appContext.filesDir }

    private val roomJanAushadhiRepository: RoomJanAushadhiRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomJanAushadhiRepository(
            database = database,
            janAushadhiDao = janAushadhiDao,
            context = appContext
        )
    }

    val janAushadhiRepository: JanAushadhiRepository
        get() = roomJanAushadhiRepository

    val userPreferencesRepository: UserPreferencesRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DataStoreUserPreferencesRepository(appContext)
    }

    val prescriptionHistoryRepository: PrescriptionHistoryRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomPrescriptionHistoryRepository(
            dao = finalizedPrescriptionDao,
            serializer = draftJsonSerializer
        )
    }

    val aiChatRepository: AiChatRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomAiChatRepository(dao = aiChatDao)
    }

    private val roomDrugRepository: RoomDrugRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomDrugRepository(
            database = database,
            drugDao = drugDao,
            janAushadhiRepository = janAushadhiRepository,
            bundledCatalogStreamProvider = bundledCatalogStreamProvider,
            internalFilesDirProvider = filesDirProvider,
            appScope = appScope
        )
    }

    val drugRepository: DrugRepository
        get() = roomDrugRepository

    val recentDrugRepository: RecentDrugRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomRecentDrugRepository(drugDao = drugDao)
    }

    val drugImportRepository: DrugImportRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomDrugImportRepository(
            database = database,
            drugDao = drugDao,
            janAushadhiRepository = janAushadhiRepository,
            bundledCatalogStreamProvider = bundledCatalogStreamProvider,
            internalFilesDirProvider = filesDirProvider,
            context = appContext,
            onCatalogMutated = {
                roomDrugRepository.invalidateCaches()
                roomJanAushadhiRepository.invalidateCaches()
            }
        )
    }

    val clinicalLookupRepository: ClinicalLookupRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomClinicalLookupRepository(
            context = appContext,
            database = database,
            clinicalDao = clinicalDao,
            drugDao = drugDao,
            bundledPackStreamProvider = {
                appContext.assets.open(BodhiPackParser.ASSET_FILE_NAME)
            }
        )
    }

    val quickRxRepository: QuickRxRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoomQuickRxRepository(
            context = appContext,
            quickTemplateDao = quickTemplateDao,
            drugDao = drugDao,
            adultOpdProtocolDao = adultOpdProtocolDao,
            database = database,
            serializer = draftJsonSerializer
        )
    }

    val pdfGenerator: PrescriptionPdfGenerator by lazy(LazyThreadSafetyMode.PUBLICATION) {
        PrescriptionPdfGenerator(appContext)
    }

    val workspaceBackupManager: WorkspaceBackupManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WorkspaceBackupManager(
            context = appContext,
            quickRxRepository = quickRxRepository,
            historyRepository = prescriptionHistoryRepository,
            serializer = draftJsonSerializer
        )
    }

    /**
     * Triggers non-blocking background extraction (on fresh install) and Room WAL/PRAGMA open
     * strictly on [Dispatchers.IO] so the first UI frame renders immediately without disk stalls.
     */
    fun warmUpAsync() {
        if (!warmUpStarted.compareAndSet(false, true)) return
        appScope.launch {
            runCatching {
                PrebuiltDatabaseBootstrapper.ensurePrebuiltExtractedForFreshInstall(
                    context = appContext,
                    dbName = RxSheetDatabase.DATABASE_NAME
                )
                database.openHelper.readableDatabase
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: RxSheetDataContainer? = null

        fun getInstance(context: Context): RxSheetDataContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: RxSheetDataContainer(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
