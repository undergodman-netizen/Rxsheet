package com.example.data.repository

import com.example.data.local.dao.FinalizedPrescriptionDao
import com.example.data.local.entity.FinalizedPrescriptionEntity
import com.example.domain.clinical.FinalizedPrescription
import com.example.domain.repository.PrescriptionHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomPrescriptionHistoryRepository(
    private val dao: FinalizedPrescriptionDao,
    private val serializer: DraftJsonSerializer = DraftJsonSerializer()
) : PrescriptionHistoryRepository {

    override fun observeRecent(limit: Int): Flow<List<FinalizedPrescription>> {
        return dao.observeRecent(limit)
            .map { entities -> entities.mapNotNull { it.toDomainOrNull() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun getById(id: String): FinalizedPrescription? = withContext(Dispatchers.IO) {
        dao.getById(id)?.toDomainOrNull()
    }

    override suspend fun getAllSnapshot(): List<FinalizedPrescription> = withContext(Dispatchers.IO) {
        dao.getAllSnapshot().mapNotNull { it.toDomainOrNull() }
    }

    override suspend fun save(entry: FinalizedPrescription) {
        withContext(Dispatchers.IO) {
            dao.insert(entry.toEntity())
        }
    }

    override suspend fun saveAll(entries: List<FinalizedPrescription>) {
        if (entries.isEmpty()) return
        withContext(Dispatchers.IO) {
            dao.insertAll(entries.map { it.toEntity() })
        }
    }

    override suspend fun deleteById(id: String) {
        withContext(Dispatchers.IO) {
            dao.deleteById(id)
        }
    }

    private fun FinalizedPrescriptionEntity.toDomainOrNull(): FinalizedPrescription? {
        val draft = serializer.decodeDraft(draftJson) ?: return null
        val context = serializer.decodePatientContext(patientContextJson)
        return FinalizedPrescription(
            id = id,
            createdAtMs = createdAt,
            patientName = patientName,
            diagnosisLabel = diagnosisLabel,
            specialty = specialty,
            itemCount = itemCount,
            draft = draft,
            patientContext = context,
            formattedText = formattedText
        )
    }

    private fun FinalizedPrescription.toEntity(): FinalizedPrescriptionEntity {
        return FinalizedPrescriptionEntity(
            id = id,
            createdAt = createdAtMs,
            patientName = patientName,
            diagnosisLabel = diagnosisLabel,
            specialty = specialty,
            itemCount = itemCount,
            draftJson = serializer.encodeDraft(draft),
            patientContextJson = serializer.encodePatientContext(patientContext),
            formattedText = formattedText
        )
    }
}
