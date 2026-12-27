package com.example.data.worker

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.RxSheetDataContainer
import com.example.domain.model.BodhiDatasetType
import com.example.domain.model.BodhiImportProgress
import kotlinx.coroutines.CancellationException

/**
 * Background [CoroutineWorker] for BODHI-S, BODHI-M, Synonym Bridge CSV imports,
 * and bundled BODHI clinical pack reloads.
 */
class BodhiImportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val mode = inputData.getString(KEY_MODE) ?: MODE_RELOAD_PACK
        val datasetName = inputData.getString(KEY_DATASET_TYPE)
            ?: BodhiDatasetType.SYMPTOM_CONDITION_LINKS.name
        val datasetType = BodhiDatasetType.entries.firstOrNull { it.name == datasetName }
            ?: BodhiDatasetType.SYMPTOM_CONDITION_LINKS

        val clinicalRepo = RxSheetDataContainer.getInstance(applicationContext).clinicalLookupRepository

        val flow = when (mode) {
            MODE_CSV_URI -> {
                val uriString = inputData.getString(KEY_URI)
                    ?: return Result.failure(errorData("Missing BODHI CSV URI."))
                val uri = Uri.parse(uriString)
                val fileName = inputData.getString(KEY_FILE_NAME) ?: "bodhi_import.csv"
                clinicalRepo.importBodhiCsv(
                    datasetType = datasetType,
                    inputStreamProvider = {
                        applicationContext.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Unable to open selected BODHI CSV.")
                    },
                    fileName = fileName
                )
            }
            else -> clinicalRepo.reloadBundledBodhiPack()
        }

        var terminalResult: Result? = null
        try {
            flow.collect { progress ->
                when (progress) {
                    is BodhiImportProgress.Running -> {
                        setProgress(
                            workDataOf(
                                KEY_DATASET_TYPE to progress.datasetType.name,
                                KEY_PROCESSED_ROWS to progress.processedRows,
                                KEY_IMPORTED_RECORDS to progress.importedRecords,
                                KEY_SKIPPED_ROWS to progress.skippedRows
                            )
                        )
                    }
                    is BodhiImportProgress.Completed -> {
                        terminalResult = Result.success(
                            workDataOf(
                                KEY_DATASET_TYPE to progress.datasetType.name,
                                KEY_PROCESSED_ROWS to progress.totalProcessedRows,
                                KEY_IMPORTED_RECORDS to progress.importedRecords,
                                KEY_SKIPPED_ROWS to progress.skippedRows,
                                KEY_DURATION_MS to progress.durationMs
                            )
                        )
                    }
                    is BodhiImportProgress.Failed -> {
                        terminalResult = Result.failure(errorData(progress.message))
                    }
                    BodhiImportProgress.Idle -> Unit
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            return Result.failure(errorData(t.localizedMessage ?: "BODHI clinical import failed."))
        }

        return terminalResult ?: Result.failure(errorData("BODHI import ended unexpectedly."))
    }

    private fun errorData(message: String): Data = workDataOf(KEY_ERROR_MESSAGE to message)

    companion object {
        const val UNIQUE_WORK_NAME = "bodhi_import"

        const val KEY_MODE = "mode"
        const val MODE_RELOAD_PACK = "reload_pack"
        const val MODE_CSV_URI = "csv_uri"

        const val KEY_DATASET_TYPE = "dataset_type"
        const val KEY_URI = "uri"
        const val KEY_FILE_NAME = "file_name"

        const val KEY_PROCESSED_ROWS = "processed_rows"
        const val KEY_IMPORTED_RECORDS = "imported_records"
        const val KEY_SKIPPED_ROWS = "skipped_rows"
        const val KEY_DURATION_MS = "duration_ms"
        const val KEY_ERROR_MESSAGE = "error_message"
    }
}
