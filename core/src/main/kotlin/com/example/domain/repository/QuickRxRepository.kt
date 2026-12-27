package com.example.domain.repository

import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.OpdTemplate
import kotlinx.coroutines.flow.Flow

/**
 * Typed domain container for the persisted active OPD draft.
 * Serialization details stay encapsulated inside the `:data` layer.
 */
data class QuickDraftContainer(
    val patientName: String,
    val draft: OpdPrescriptionDraft,
    val patientContext: ClinicalPatientContext,
    val updatedAt: Long
)

interface QuickRxRepository {
    fun observeTopTemplates(limit: Int = 200): Flow<List<OpdTemplate>>
    suspend fun searchTemplates(query: String, limit: Int = 200): List<OpdTemplate>
    suspend fun saveTemplate(template: OpdTemplate): Long
    suspend fun incrementUseCount(templateId: Long)
    suspend fun deleteTemplate(templateId: Long)

    fun observeActiveDraft(): Flow<QuickDraftContainer?>
    suspend fun saveActiveDraft(
        patientName: String,
        draft: OpdPrescriptionDraft,
        patientContext: ClinicalPatientContext
    )
    suspend fun clearActiveDraft()

    suspend fun getEditPatternCount(templateId: Long, editSig: String): Int
    suspend fun recordEditPattern(templateId: Long, editSig: String): Int
}
