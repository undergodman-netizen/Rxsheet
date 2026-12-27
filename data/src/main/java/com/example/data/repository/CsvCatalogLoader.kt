package com.example.data.repository

import android.os.SystemClock
import androidx.room.withTransaction
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.DrugDao
import com.example.data.local.entity.CatalogMetaEntity
import com.example.data.local.entity.DrugEntity
import com.example.data.local.entity.toEntity
import com.example.data.seed.SeedDrugCatalog
import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.model.ImportProgress
import com.example.domain.model.ImportStage
import java.io.BufferedReader
import java.io.FileNotFoundException
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.PushbackInputStream
import java.util.zip.GZIPInputStream
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Streaming bulk CSV / GZIP catalog loader that temporarily suspends FTS triggers,
 * inserts batched rows into Room, rebuilds/optimizes the FTS4 index, and safely recovers on error.
 */
internal object CsvCatalogLoader {

    private const val BATCH_SIZE = 5_000
    private const val PROGRESS_EMIT_INTERVAL_MS = 120L

    suspend fun streamIntoRoom(
        database: RxSheetDatabase,
        drugDao: DrugDao,
        openStream: () -> Pair<InputStream, Long>,
        fileName: String,
        sourceTag: String,
        bundledVersion: Int,
        isCustomImport: Boolean,
        skipDiscontinued: Boolean,
        startMs: Long,
        onProgress: suspend (ImportProgress) -> Unit
    ): ImportProgress {
        var importedCount = 0
        var skippedCount = 0
        var savedTriggers: List<String> = emptyList()

        try {
            val (rawStream, totalBytes) = openStream()
            rawStream.use { stream ->
                val countingStream = CountingInputStream(stream)
                val decodedStream = unwrapMaybeGzip(countingStream)
                BufferedReader(InputStreamReader(decodedStream, Charsets.UTF_8), 64 * 1024).use { reader ->
                    val headerFields = StreamingCsvParserCore.readNextRecord(reader)
                    if (headerFields.isNullOrEmpty()) {
                        return ImportProgress.Failed("Selected CSV file is empty.")
                    }

                    val firstHeader = headerFields.firstOrNull().orEmpty().trim()
                    if (firstHeader.startsWith("<!DOCTYPE", ignoreCase = true) ||
                        firstHeader.startsWith("<html", ignoreCase = true)
                    ) {
                        return ImportProgress.Failed("Downloaded content is an HTML page, not a valid CSV.")
                    }
                    if (firstHeader.startsWith("version https://git-lfs.github.com", ignoreCase = true)) {
                        return ImportProgress.Failed("Remote file is a Git LFS pointer rather than raw CSV data.")
                    }

                    val mapping = StreamingCsvParserCore.detectHeaderMapping(headerFields)
                    if (!mapping.isValid) {
                        return ImportProgress.Failed(
                            "Could not locate a drug/brand name column. Expected headers such as 'name', 'brand_name', or 'medicine_name'."
                        )
                    }

                    database.withTransaction {
                        drugDao.clearAllRecents()
                        drugDao.clearAllDrugs()
                        drugDao.upsertCatalogMeta(
                            CatalogMetaEntity(
                                totalCount = 0,
                                activeCount = 0,
                                sourceName = fileName,
                                lastImportedAt = null,
                                isSeeded = false,
                                bundledVersion = 0,
                                isReady = false,
                                isCustomImport = isCustomImport
                            )
                        )
                    }

                    savedTriggers = database.captureAndDropDrugFtsTriggers()
                    val batch = ArrayList<DrugEntity>(BATCH_SIZE)
                    var lastEmitMs = startMs

                    try {
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val record = StreamingCsvParserCore.readNextRecord(reader) ?: break
                            val draft = StreamingCsvParserCore.rowToDraft(
                                fields = record,
                                mapping = mapping,
                                sourceTag = sourceTag
                            )
                            if (draft == null || (skipDiscontinued && draft.isDiscontinued)) {
                                skippedCount++
                                continue
                            }

                            batch.add(draft.toEntity())
                            if (batch.size >= BATCH_SIZE) {
                                val toInsert = batch.toList()
                                batch.clear()
                                database.withTransaction {
                                    drugDao.insertDrugs(toInsert)
                                }
                                importedCount += toInsert.size

                                val now = SystemClock.elapsedRealtime()
                                if (now - lastEmitMs >= PROGRESS_EMIT_INTERVAL_MS) {
                                    lastEmitMs = now
                                    onProgress(
                                        ImportProgress.Running(
                                            bytesRead = countingStream.bytesRead,
                                            totalBytes = totalBytes,
                                            rowsImported = importedCount,
                                            rowsSkipped = skippedCount,
                                            stage = ImportStage.STREAMING_ROWS,
                                            elapsedMs = now - startMs
                                        )
                                    )
                                }
                            }
                        }

                        if (batch.isNotEmpty()) {
                            currentCoroutineContext().ensureActive()
                            val tail = batch.toList()
                            batch.clear()
                            database.withTransaction {
                                drugDao.insertDrugs(tail)
                            }
                            importedCount += tail.size
                        }
                    } finally {
                        withContext(NonCancellable) {
                            database.restoreTriggers(savedTriggers)
                        }
                    }

                    if (importedCount == 0) {
                        restoreSeedInternal(database, drugDao)
                        return ImportProgress.Failed("No valid active drug rows were found in $fileName.")
                    }

                    onProgress(
                        ImportProgress.Running(
                            bytesRead = max(countingStream.bytesRead, totalBytes),
                            totalBytes = totalBytes,
                            rowsImported = importedCount,
                            rowsSkipped = skippedCount,
                            stage = ImportStage.OPTIMIZING_INDEX,
                            elapsedMs = SystemClock.elapsedRealtime() - startMs
                        )
                    )

                    database.rebuildAndOptimizeFtsIndex()
                    val activeCount = drugDao.countActiveDrugs()
                    drugDao.upsertCatalogMeta(
                        CatalogMetaEntity(
                            totalCount = importedCount,
                            activeCount = activeCount,
                            sourceName = fileName,
                            lastImportedAt = System.currentTimeMillis(),
                            isSeeded = false,
                            bundledVersion = bundledVersion,
                            isReady = true,
                            isCustomImport = isCustomImport
                        )
                    )

                    return ImportProgress.Completed(
                        rowsImported = importedCount,
                        rowsSkipped = skippedCount,
                        elapsedMs = SystemClock.elapsedRealtime() - startMs,
                        fileName = fileName
                    )
                }
            }
        } catch (ce: CancellationException) {
            withContext(NonCancellable) {
                database.restoreTriggers(savedTriggers)
                val actualCount = drugDao.countAllDrugs()
                if (actualCount == 0) {
                    restoreSeedInternal(database, drugDao)
                } else {
                    database.rebuildAndOptimizeFtsIndex()
                    val activeCount = drugDao.countActiveDrugs()
                    drugDao.upsertCatalogMeta(
                        CatalogMetaEntity(
                            totalCount = actualCount,
                            activeCount = activeCount,
                            sourceName = "$fileName (partial)",
                            lastImportedAt = System.currentTimeMillis(),
                            isSeeded = false,
                            bundledVersion = 0,
                            isReady = false,
                            isCustomImport = isCustomImport
                        )
                    )
                }
            }
            throw ce
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                database.restoreTriggers(savedTriggers)
                if (drugDao.countAllDrugs() == 0) {
                    restoreSeedInternal(database, drugDao)
                } else {
                    runCatching { database.rebuildAndOptimizeFtsIndex() }
                }
            }
            val readableMessage = when (t) {
                is FileNotFoundException -> "Catalog asset or file not found (${t.message ?: fileName})."
                else -> t.message ?: "Failed to read CSV stream."
            }
            return ImportProgress.Failed(readableMessage)
        }
    }

    suspend fun restoreSeedInternal(database: RxSheetDatabase, drugDao: DrugDao) {
        val seedEntities = SeedDrugCatalog.createSeedEntities()
        database.withTransaction {
            drugDao.clearAllRecents()
            drugDao.clearAllDrugs()
            drugDao.insertDrugs(seedEntities)
            drugDao.upsertCatalogMeta(
                CatalogMetaEntity(
                    totalCount = seedEntities.size,
                    activeCount = seedEntities.count { !it.isDiscontinued },
                    sourceName = RoomDrugRepository.SEED_SOURCE_NAME,
                    lastImportedAt = null,
                    isSeeded = true,
                    bundledVersion = 0,
                    isReady = true,
                    isCustomImport = false
                )
            )
        }
    }

    private fun unwrapMaybeGzip(stream: InputStream): InputStream {
        val pb = PushbackInputStream(stream, 2)
        val sig = ByteArray(2)
        val n = pb.read(sig)
        if (n > 0) pb.unread(sig, 0, n)
        return if (n == 2 && sig[0] == 0x1f.toByte() && sig[1] == 0x8b.toByte()) {
            GZIPInputStream(pb, 64 * 1024)
        } else {
            pb
        }
    }

    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        @Volatile
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            val b = super.read()
            if (b != -1) bytesRead++
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = super.read(b, off, len)
            if (count > 0) bytesRead += count
            return count
        }
    }
}
