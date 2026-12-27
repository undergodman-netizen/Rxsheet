package com.example.data.export

import android.content.Context
import android.net.Uri
import com.example.data.repository.DraftJsonSerializer
import com.example.data.repository.FinalizedPrescriptionBackupDto
import com.example.data.repository.WorkspaceBackupEnvelopeDto
import com.example.data.repository.toBackupDto
import com.example.data.repository.toDomain
import com.example.data.repository.toDto
import com.example.domain.clinical.FinalizedPrescription
import com.example.domain.repository.PrescriptionHistoryRepository
import com.example.domain.repository.QuickRxRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class BackupExportSummary(
    val customTemplatesCount: Int,
    val finalizedPrescriptionsCount: Int
)

/**
 * Exports and restores user-authored custom `opd_templates` and `finalized_prescriptions`
 * using SAF document URIs and KSP-generated Moshi adapters.
 */
class WorkspaceBackupManager(
    private val context: Context,
    private val quickRxRepository: QuickRxRepository,
    private val historyRepository: PrescriptionHistoryRepository,
    private val serializer: DraftJsonSerializer
) {

    suspend fun exportToUri(uri: Uri): Result<BackupExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val allTemplates = quickRxRepository.observeTopTemplates(limit = 500).first()
            val customTemplates = allTemplates.filter { !it.isBuiltIn }
            val history = historyRepository.getAllSnapshot()

            val envelope = WorkspaceBackupEnvelopeDto(
                schemaVersion = 1,
                exportedAtMs = System.currentTimeMillis(),
                customTemplates = customTemplates.map { it.toBackupDto() },
                finalizedPrescriptions = history.map { entry ->
                    FinalizedPrescriptionBackupDto(
                        id = entry.id,
                        createdAtMs = entry.createdAtMs,
                        patientName = entry.patientName,
                        diagnosisLabel = entry.diagnosisLabel,
                        specialty = entry.specialty,
                        itemCount = entry.itemCount,
                        draft = entry.draft.toDto(),
                        patientContext = entry.patientContext.toDto(),
                        formattedText = entry.formattedText
                    )
                }
            )

            val json = serializer.encodeBackup(envelope)
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Cannot write to selected backup file.")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(json)
            }

            BackupExportSummary(
                customTemplatesCount = customTemplates.size,
                finalizedPrescriptionsCount = history.size
            )
        }
    }

    suspend fun importFromUri(uri: Uri): Result<BackupExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Cannot read selected backup file.")
            val json = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val envelope = serializer.decodeBackup(json)
                ?: throw IllegalArgumentException("Invalid RxSheet backup JSON format.")

            var restoredTemplates = 0
            envelope.customTemplates.forEach { dto ->
                if (dto.diagnosisName.isNotBlank()) {
                    quickRxRepository.saveTemplate(dto.toDomain())
                    restoredTemplates++
                }
            }

            val restoredHistory = envelope.finalizedPrescriptions.mapNotNull { dto ->
                if (dto.id.isBlank()) return@mapNotNull null
                val draft = dto.draft.toDomain()
                FinalizedPrescription(
                    id = dto.id,
                    createdAtMs = dto.createdAtMs,
                    patientName = dto.patientName,
                    diagnosisLabel = dto.diagnosisLabel,
                    specialty = dto.specialty,
                    itemCount = dto.itemCount,
                    draft = draft,
                    patientContext = dto.patientContext.toDomain(),
                    formattedText = dto.formattedText
                )
            }
            if (restoredHistory.isNotEmpty()) {
                historyRepository.saveAll(restoredHistory)
            }

            BackupExportSummary(
                customTemplatesCount = restoredTemplates,
                finalizedPrescriptionsCount = restoredHistory.size
            )
        }
    }
}
