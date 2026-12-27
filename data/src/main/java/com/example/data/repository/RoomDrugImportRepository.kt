package com.example.data.repository

import android.content.Context
import android.os.SystemClock
import com.example.data.csv.RemoteCsvStreamOpener
import com.example.data.local.PrebuiltDatabaseBootstrapper
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.DrugDao
import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.model.Drug
import com.example.domain.model.ImportProgress
import com.example.domain.model.ImportStage
import com.example.domain.repository.DrugImportRepository
import com.example.domain.repository.JanAushadhiRepository
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Room-backed [DrugImportRepository] coordinating local CSV streams, remote GitHub URL imports,
 * bundled catalog restores, and compact starter seed resets via [CsvCatalogLoader].
 */
class RoomDrugImportRepository(
    private val database: RxSheetDatabase,
    private val drugDao: DrugDao,
    private val janAushadhiRepository: JanAushadhiRepository,
    private val bundledCatalogStreamProvider: (() -> InputStream)? = null,
    private val internalFilesDirProvider: (() -> File)? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val context: Context? = null,
    private val onCatalogMutated: (() -> Unit)? = null
) : DrugImportRepository {

    override fun importCsvStream(
        inputStreamProvider: () -> InputStream,
        totalBytes: Long,
        fileName: String
    ): Flow<ImportProgress> = flow {
        val startMs = SystemClock.elapsedRealtime()
        emit(initialRunning(totalBytes, ImportStage.INSPECTING_HEADERS))

        if (!StorageSpaceGuard.hasEnoughStorage(internalFilesDirProvider?.invoke())) {
            emit(ImportProgress.Failed("Low internal storage (<140 MB free). Free up space before importing a full catalog."))
            return@flow
        }

        val outcome = CsvCatalogLoader.streamIntoRoom(
            database = database,
            drugDao = drugDao,
            openStream = { inputStreamProvider() to totalBytes },
            fileName = fileName,
            sourceTag = Drug.SOURCE_CSV_IMPORT,
            bundledVersion = 0,
            isCustomImport = true,
            skipDiscontinued = true,
            startMs = startMs,
            onProgress = { progress -> emit(progress) }
        )
        if (outcome is ImportProgress.Completed) {
            JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
            onCatalogMutated?.invoke()
        }
        emit(outcome)
    }.flowOn(ioDispatcher)

    override fun importCsvFromUrl(
        url: String,
        fileName: String
    ): Flow<ImportProgress> = flow {
        val startMs = SystemClock.elapsedRealtime()
        emit(initialRunning(-1L, ImportStage.CONNECTING_REMOTE))

        if (!StorageSpaceGuard.hasEnoughStorage(internalFilesDirProvider?.invoke())) {
            emit(ImportProgress.Failed("Low internal storage (<140 MB free). Free up space before downloading a full catalog."))
            return@flow
        }

        var openedRemote: RemoteCsvStreamOpener.OpenedRemoteStream? = null
        try {
            openedRemote = RemoteCsvStreamOpener.openStream(url)
            emit(
                ImportProgress.Running(
                    bytesRead = 0L,
                    totalBytes = openedRemote.contentLengthBytes,
                    rowsImported = 0,
                    rowsSkipped = 0,
                    stage = ImportStage.INSPECTING_HEADERS,
                    elapsedMs = SystemClock.elapsedRealtime() - startMs
                )
            )
            val outcome = CsvCatalogLoader.streamIntoRoom(
                database = database,
                drugDao = drugDao,
                openStream = { openedRemote.inputStream to openedRemote.contentLengthBytes },
                fileName = fileName,
                sourceTag = Drug.SOURCE_CSV_IMPORT,
                bundledVersion = 0,
                isCustomImport = true,
                skipDiscontinued = true,
                startMs = startMs,
                onProgress = { progress -> emit(progress) }
            )
            if (outcome is ImportProgress.Completed) {
                JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
                onCatalogMutated?.invoke()
            }
            emit(outcome)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            emit(ImportProgress.Failed(t.message ?: "Unable to download CSV from GitHub."))
        } finally {
            openedRemote?.close()
        }
    }.flowOn(ioDispatcher)

    override suspend fun resetToSeedCatalog() {
        withContext(ioDispatcher) {
            CsvCatalogLoader.restoreSeedInternal(database, drugDao)
            JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
            onCatalogMutated?.invoke()
        }
    }

    override suspend fun restoreBundledCatalog(): Flow<ImportProgress> = flow {
        val assetOpener = bundledCatalogStreamProvider
        if (assetOpener == null) {
            resetToSeedCatalog()
            val count = drugDao.countAllDrugs()
            emit(
                ImportProgress.Completed(
                    rowsImported = count,
                    rowsSkipped = 0,
                    elapsedMs = 1L,
                    fileName = RoomDrugRepository.SEED_SOURCE_NAME
                )
            )
            return@flow
        }

        if (!StorageSpaceGuard.hasEnoughStorage(internalFilesDirProvider?.invoke())) {
            emit(ImportProgress.Failed("Insufficient internal storage (<140 MB free) to restore bundled 246k catalog."))
            return@flow
        }

        val startMs = SystemClock.elapsedRealtime()
        emit(initialRunning(-1L, ImportStage.INSPECTING_HEADERS))

        if (context != null && PrebuiltDatabaseBootstrapper.restoreBundledDrugsFromPrebuilt(context, database)) {
            onCatalogMutated?.invoke()
            val count = drugDao.countAllDrugs()
            emit(
                ImportProgress.Completed(
                    rowsImported = count,
                    rowsSkipped = 0,
                    elapsedMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L),
                    fileName = RoomDrugRepository.BUNDLED_SOURCE_NAME
                )
            )
            return@flow
        }

        val outcome = CsvCatalogLoader.streamIntoRoom(
            database = database,
            drugDao = drugDao,
            openStream = { assetOpener() to -1L },
            fileName = RoomDrugRepository.BUNDLED_SOURCE_NAME,
            sourceTag = Drug.SOURCE_BUNDLED_CATALOG,
            bundledVersion = StreamingCsvParserCore.BUNDLED_CATALOG_VERSION,
            isCustomImport = false,
            skipDiscontinued = true,
            startMs = startMs,
            onProgress = { progress -> emit(progress) }
        )
        if (outcome is ImportProgress.Completed) {
            JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
            onCatalogMutated?.invoke()
        }
        emit(outcome)
    }.flowOn(ioDispatcher)

    private fun initialRunning(totalBytes: Long, stage: ImportStage) = ImportProgress.Running(
        bytesRead = 0L,
        totalBytes = totalBytes,
        rowsImported = 0,
        rowsSkipped = 0,
        stage = stage,
        elapsedMs = 0L
    )
}
