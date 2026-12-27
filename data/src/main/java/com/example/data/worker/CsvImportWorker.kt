package com.example.data.worker

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.RxSheetDataContainer
import com.example.domain.model.ImportProgress
import com.example.domain.model.ImportStage
import kotlinx.coroutines.CancellationException

/**
 * Background [CoroutineWorker] for streaming large drug formulary CSV imports from local SAF URIs,
 * remote GitHub raw URLs, or bundled assets without leaking or cancelling on ViewModel/screen lifecycle.
 */
class CsvImportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val mode = inputData.getString(KEY_MODE) ?: MODE_RESTORE_BUNDLED
        val container = RxSheetDataContainer.getInstance(applicationContext)
        val importRepo = container.drugImportRepository

        val flow = when (mode) {
            MODE_URI -> {
                val uriString = inputData.getString(KEY_URI)
                    ?: return Result.failure(errorData("Missing CSV file URI."))
                val uri = Uri.parse(uriString)
                val resolver = applicationContext.contentResolver
                val fileName = inputData.getString(KEY_FILE_NAME)
                    ?: resolveDisplayName(uri)
                    ?: "imported_drugs.csv"
                val totalBytes = resolveFileSize(uri)
                importRepo.importCsvStream(
                    inputStreamProvider = {
                        resolver.openInputStream(uri)
                            ?: throw IllegalStateException("Cannot open selected CSV file.")
                    },
                    totalBytes = totalBytes,
                    fileName = fileName
                )
            }
            MODE_GITHUB -> {
                val url = inputData.getString(KEY_URL)
                    ?: return Result.failure(errorData("Missing remote CSV URL."))
                val fileName = inputData.getString(KEY_FILE_NAME) ?: "indian_medicine_data.csv"
                importRepo.importCsvFromUrl(url = url, fileName = fileName)
            }
            else -> importRepo.restoreBundledCatalog()
        }

        var terminalResult: Result? = null
        try {
            flow.collect { progress ->
                when (progress) {
                    is ImportProgress.Running -> {
                        setProgress(
                            workDataOf(
                                KEY_BYTES_READ to progress.bytesRead,
                                KEY_TOTAL_BYTES to progress.totalBytes,
                                KEY_ROWS_IMPORTED to progress.rowsImported,
                                KEY_ROWS_SKIPPED to progress.rowsSkipped,
                                KEY_STAGE to progress.stage.name,
                                KEY_ELAPSED_MS to progress.elapsedMs
                            )
                        )
                    }
                    is ImportProgress.Completed -> {
                        terminalResult = Result.success(
                            workDataOf(
                                KEY_ROWS_IMPORTED to progress.rowsImported,
                                KEY_ROWS_SKIPPED to progress.rowsSkipped,
                                KEY_ELAPSED_MS to progress.elapsedMs,
                                KEY_FILE_NAME to progress.fileName
                            )
                        )
                    }
                    is ImportProgress.Cancelled -> {
                        terminalResult = Result.failure(errorData("CSV import cancelled."))
                    }
                    is ImportProgress.Failed -> {
                        terminalResult = Result.failure(errorData(progress.message))
                    }
                    ImportProgress.Idle -> Unit
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            return Result.failure(errorData(t.localizedMessage ?: "CSV import failed."))
        }

        return terminalResult ?: Result.failure(errorData("CSV import ended unexpectedly."))
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        applicationContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull()

    private fun resolveFileSize(uri: Uri): Long = runCatching {
        applicationContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getLong(idx) else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    private fun errorData(message: String): Data = workDataOf(KEY_ERROR_MESSAGE to message)

    companion object {
        const val UNIQUE_WORK_NAME = "csv_import"

        const val KEY_MODE = "mode"
        const val MODE_URI = "uri"
        const val MODE_GITHUB = "github"
        const val MODE_RESTORE_BUNDLED = "restore_bundled"

        const val KEY_URI = "uri"
        const val KEY_URL = "url"
        const val KEY_FILE_NAME = "file_name"

        const val KEY_BYTES_READ = "bytes_read"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_ROWS_IMPORTED = "rows_imported"
        const val KEY_ROWS_SKIPPED = "rows_skipped"
        const val KEY_STAGE = "stage"
        const val KEY_ELAPSED_MS = "elapsed_ms"
        const val KEY_ERROR_MESSAGE = "error_message"

        fun stageFromData(data: Data): ImportStage {
            val name = data.getString(KEY_STAGE)
            return ImportStage.entries.firstOrNull { it.name == name } ?: ImportStage.STREAMING_ROWS
        }
    }
}
