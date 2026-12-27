package com.example.data.repository

import android.content.Context
import android.util.LruCache
import androidx.room.withTransaction
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.JanAushadhiDao
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.data.seed.JanAushadhiJsonParser
import com.example.domain.model.JanAushadhiGroupSummary
import com.example.domain.model.JanAushadhiItem
import com.example.domain.model.JanAushadhiScopeFilter
import com.example.domain.repository.JanAushadhiRepository
import com.example.domain.text.DrugNormalizer
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Room + FTS4 backed [JanAushadhiRepository] replacing full-catalog JSON parsing and
 * linear in-memory scanning with sub-millisecond SQLite index/FTS4 queries + small LRU caches.
 */
class RoomJanAushadhiRepository(
    private val database: RxSheetDatabase,
    private val janAushadhiDao: JanAushadhiDao,
    private val context: Context? = null
) : JanAushadhiRepository {

    private val populateMutex = Mutex()
    @Volatile
    private var populated: Boolean = false

    private val groupsCache = ConcurrentHashMap<JanAushadhiScopeFilter, List<JanAushadhiGroupSummary>>()
    private val externalIdCache = LruCache<String, CachedLookup>(256)

    private class CachedLookup(val item: JanAushadhiItem?)

    fun invalidateCaches() {
        populated = false
        groupsCache.clear()
        externalIdCache.evictAll()
    }

    private suspend fun ensurePopulated() {
        if (populated) return
        populateMutex.withLock {
            if (populated) return@withLock
            if (janAushadhiDao.countAll() > 0) {
                populated = true
                return@withLock
            }
            val ctx = context ?: return@withLock
            val parsed = JanAushadhiJsonParser.parseAsset(ctx)
            if (parsed.isNotEmpty()) {
                database.withTransaction {
                    parsed.map { it.toEntity() }.chunked(500).forEach { chunk ->
                        janAushadhiDao.insertAll(chunk)
                    }
                }
                database.rebuildJanAushadhiFts()
                populated = true
            }
        }
    }

    override suspend fun getAllItems(): List<JanAushadhiItem> = withContext(Dispatchers.IO) {
        ensurePopulated()
        janAushadhiDao.getAll().map { it.toDomain() }
    }

    override suspend fun getGroups(scope: JanAushadhiScopeFilter): List<JanAushadhiGroupSummary> =
        withContext(Dispatchers.IO) {
            ensurePopulated()
            groupsCache[scope]?.let { return@withContext it }
            val result = janAushadhiDao.getGroups(scope.toMode()).map { row ->
                JanAushadhiGroupSummary(
                    name = row.name,
                    priority = row.priority,
                    isConsumable = row.is_consumable != 0,
                    count = row.count
                )
            }
            if (result.isNotEmpty()) {
                groupsCache[scope] = result
            }
            result
        }

    override suspend fun search(
        query: String,
        scope: JanAushadhiScopeFilter,
        therapeuticGroup: String?
    ): List<JanAushadhiItem> = withContext(Dispatchers.IO) {
        ensurePopulated()
        val scopeMode = scope.toMode()
        val cleanGroup = therapeuticGroup?.trim()?.takeIf { it.isNotEmpty() }
        val tokens = DrugNormalizer.tokenizeQuery(query)
        if (tokens.isEmpty()) {
            return@withContext janAushadhiDao.browse(
                scopeMode = scopeMode,
                therapeuticGroup = cleanGroup,
                limit = 2500
            ).map { it.toDomain() }
        }

        val ftsQuery = DrugNormalizer.buildFtsPrefixQuery(tokens)
        val rawQuery = query.trim()
        val ftsHits = if (ftsQuery.isNotEmpty()) {
            janAushadhiDao.searchFts(
                ftsQuery = ftsQuery,
                rawQuery = rawQuery,
                scopeMode = scopeMode,
                therapeuticGroup = cleanGroup,
                limit = 500
            )
        } else {
            emptyList()
        }
        ftsHits.map { it.toDomain() }
    }

    override suspend fun findByDrugCode(drugCode: String): JanAushadhiItem? =
        withContext(Dispatchers.IO) {
            if (drugCode.isBlank()) return@withContext null
            ensurePopulated()
            janAushadhiDao.findByDrugCode(drugCode.trim())?.toDomain()
        }

    override suspend fun findByExternalId(externalId: String?): JanAushadhiItem? =
        withContext(Dispatchers.IO) {
            val key = externalId?.trim()
            if (key.isNullOrEmpty()) return@withContext null
            externalIdCache.get(key)?.let { return@withContext it.item }
            ensurePopulated()
            val found = janAushadhiDao.findByExternalId(key)?.toDomain()
            externalIdCache.put(key, CachedLookup(found))
            found
        }

    override suspend fun findByCanonicalSaltKey(saltKey: String): List<JanAushadhiItem> =
        withContext(Dispatchers.IO) {
            val clean = saltKey.trim()
            if (clean.isEmpty()) return@withContext emptyList()
            ensurePopulated()
            val exact = janAushadhiDao.findByCanonicalSaltKey(clean)
            if (exact.isNotEmpty()) {
                return@withContext exact.map { it.toDomain() }
            }
            val tokens = DrugNormalizer.tokenizeQuery(clean)
            if (tokens.isEmpty()) return@withContext emptyList()
            val ftsQuery = tokens.joinToString(" ") { "composition:${it}*" }
            janAushadhiDao.findBySaltFts(ftsQuery).map { it.toDomain() }
        }

    private fun JanAushadhiScopeFilter.toMode(): Int = when (this) {
        JanAushadhiScopeFilter.MEDICINES_ONLY -> 0
        JanAushadhiScopeFilter.ALL -> 1
        JanAushadhiScopeFilter.CONSUMABLES_ONLY -> 2
    }
}
