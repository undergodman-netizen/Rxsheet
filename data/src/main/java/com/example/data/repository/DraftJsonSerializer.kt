package com.example.data.repository

import android.util.Log
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft
import kotlinx.serialization.json.Json

/**
 * Encapsulates compile-time kotlinx.serialization JSON encoding/decoding for active OPD drafts,
 * patient context, Adult OPD protocol payloads, and workspace backups inside `:data`.
 * Zero reflection, zero KSP overhead, and zero PHI in error logs.
 */
class DraftJsonSerializer(
    private val json: Json = defaultJson
) {
    fun encodeDraft(draft: OpdPrescriptionDraft): String =
        runCatching { json.encodeToString(OpdPrescriptionDraftDto.serializer(), draft.toDto()) }
            .onFailure { err -> Log.e(TAG, "Draft encode error: ${err.javaClass.simpleName}") }
            .getOrElse { "" }

    fun decodeDraft(raw: String): OpdPrescriptionDraft? =
        if (raw.isBlank()) {
            null
        } else {
            runCatching {
                json.decodeFromString(OpdPrescriptionDraftDto.serializer(), raw).toDomain()
            }.onFailure { err -> Log.e(TAG, "Draft decode error: ${err.javaClass.simpleName}") }
                .getOrNull()
        }

    fun encodePatientContext(context: ClinicalPatientContext): String =
        runCatching { json.encodeToString(ClinicalPatientContextDto.serializer(), context.toDto()) }
            .onFailure { err -> Log.e(TAG, "Context encode error: ${err.javaClass.simpleName}") }
            .getOrElse { "" }

    fun decodePatientContext(raw: String): ClinicalPatientContext =
        if (raw.isBlank()) {
            ClinicalPatientContext()
        } else {
            runCatching {
                json.decodeFromString(ClinicalPatientContextDto.serializer(), raw).toDomain()
            }.onFailure { err -> Log.e(TAG, "Context decode error: ${err.javaClass.simpleName}") }
                .getOrNull() ?: ClinicalPatientContext()
        }

    internal fun encodeProtocolPayload(payload: AdultOpdProtocolPayloadDto): String =
        runCatching { json.encodeToString(AdultOpdProtocolPayloadDto.serializer(), payload) }
            .onFailure { err -> Log.e(TAG, "Protocol encode error: ${err.javaClass.simpleName}") }
            .getOrElse { "{}" }

    internal fun decodeProtocolPayload(raw: String): AdultOpdProtocolPayloadDto =
        if (raw.isBlank()) {
            AdultOpdProtocolPayloadDto()
        } else {
            runCatching {
                json.decodeFromString(AdultOpdProtocolPayloadDto.serializer(), raw)
            }.onFailure { err -> Log.e(TAG, "Protocol decode error: ${err.javaClass.simpleName}") }
                .getOrElse { AdultOpdProtocolPayloadDto() }
        }

    internal fun encodeBackup(envelope: WorkspaceBackupEnvelopeDto): String =
        json.encodeToString(WorkspaceBackupEnvelopeDto.serializer(), envelope)

    internal fun decodeBackup(raw: String): WorkspaceBackupEnvelopeDto? =
        if (raw.isBlank()) {
            null
        } else {
            runCatching { json.decodeFromString(WorkspaceBackupEnvelopeDto.serializer(), raw) }
                .getOrNull()
        }

    private companion object {
        const val TAG = "DraftJsonSerializer"

        val defaultJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            encodeDefaults = false
        }
    }
}
