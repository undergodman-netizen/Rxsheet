package com.example.data.repository

import com.example.data.local.dao.DrugDao
import com.example.data.local.entity.RecentDrugEntity
import com.example.data.local.entity.toDomain
import com.example.domain.model.Drug
import com.example.domain.repository.RecentDrugRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed [RecentDrugRepository] managing recently viewed medicines.
 */
class RoomRecentDrugRepository(
    private val drugDao: DrugDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : RecentDrugRepository {

    override fun observeTopRecents(activeOnly: Boolean, limit: Int): Flow<List<Drug>> {
        return drugDao.observeTopRecents(
            activeOnly = if (activeOnly) 1 else 0,
            limit = limit
        ).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun recordView(drugId: Long) {
        withContext(ioDispatcher) {
            val existing = drugDao.getRecentRecord(drugId)
            drugDao.upsertRecent(
                RecentDrugEntity(
                    drugId = drugId,
                    lastViewedAt = System.currentTimeMillis(),
                    viewCount = (existing?.viewCount ?: 0) + 1
                )
            )
        }
    }

    override suspend fun clearRecents() {
        withContext(ioDispatcher) {
            drugDao.clearAllRecents()
        }
    }
}
