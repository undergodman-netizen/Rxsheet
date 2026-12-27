package com.example.domain.repository

import com.example.domain.clinical.FinalizedPrescription
import kotlinx.coroutines.flow.Flow

interface PrescriptionHistoryRepository {
    fun observeRecent(limit: Int = 50): Flow<List<FinalizedPrescription>>

    suspend fun getById(id: String): FinalizedPrescription?

    suspend fun getAllSnapshot(): List<FinalizedPrescription>

    suspend fun save(entry: FinalizedPrescription)

    suspend fun saveAll(entries: List<FinalizedPrescription>)

    suspend fun deleteById(id: String)
}
