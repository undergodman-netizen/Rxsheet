package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import com.example.data.local.entity.CatalogMetaEntity
import com.example.data.local.entity.DrugEntity
import com.example.data.local.entity.DrugWithRecentTuple
import com.example.data.local.entity.RecentDrugEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DrugDao {

    @RawQuery(observedEntities = [DrugEntity::class, RecentDrugEntity::class])
    suspend fun rawQueryDrugs(query: SupportSQLiteQuery): List<DrugWithRecentTuple>

    @RawQuery(observedEntities = [DrugEntity::class, RecentDrugEntity::class])
    suspend fun rawCountDrugs(query: SupportSQLiteQuery): Int

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        INNER JOIN drugs_fts f ON d.id = f.rowid
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE drugs_fts MATCH :ftsQuery
          AND (:activeOnly = 0 OR d.is_discontinued = 0)
          AND (:recentsOnly = 0 OR r.drug_id IS NOT NULL)
        LIMIT :limit
        """
    )
    suspend fun searchFts(
        ftsQuery: String,
        activeOnly: Int,
        recentsOnly: Int,
        limit: Int
    ): List<DrugWithRecentTuple>

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE d.name_norm >= :lowerBound AND d.name_norm < :upperBound
          AND (:activeOnly = 0 OR d.is_discontinued = 0)
          AND (:recentsOnly = 0 OR r.drug_id IS NOT NULL)
        LIMIT :limit
        """
    )
    suspend fun fetchByNamePrefixRange(
        lowerBound: String,
        upperBound: String,
        activeOnly: Int,
        recentsOnly: Int,
        limit: Int
    ): List<DrugWithRecentTuple>

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE d.composition_norm >= :lowerBound AND d.composition_norm < :upperBound
          AND (:activeOnly = 0 OR d.is_discontinued = 0)
          AND (:recentsOnly = 0 OR r.drug_id IS NOT NULL)
        LIMIT :limit
        """
    )
    suspend fun fetchByCompositionPrefixRange(
        lowerBound: String,
        upperBound: String,
        activeOnly: Int,
        recentsOnly: Int,
        limit: Int
    ): List<DrugWithRecentTuple>

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE d.name_norm >= :charLower AND d.name_norm < :charUpper
          AND LENGTH(d.name_norm) BETWEEN :minLen AND :maxLen
          AND (:activeOnly = 0 OR d.is_discontinued = 0)
          AND (:recentsOnly = 0 OR r.drug_id IS NOT NULL)
        LIMIT :limit
        """
    )
    suspend fun fetchByFirstCharAndLength(
        charLower: String,
        charUpper: String,
        minLen: Int,
        maxLen: Int,
        activeOnly: Int,
        recentsOnly: Int,
        limit: Int
    ): List<DrugWithRecentTuple>

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE d.id = :id
        LIMIT 1
        """
    )
    suspend fun getDrugById(id: Long): DrugWithRecentTuple?

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE d.external_id = :externalId
        LIMIT 1
        """
    )
    suspend fun getDrugByExternalId(externalId: String): DrugWithRecentTuple?

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE d.composition_key = :compositionKey
          AND d.composition_key != ''
          AND d.id != :excludeId
          AND (:activeOnly = 0 OR d.is_discontinued = 0)
        ORDER BY d.is_discontinued ASC,
                 CASE WHEN d.price_inr IS NULL THEN 1 ELSE 0 END ASC,
                 d.price_inr ASC,
                 d.name ASC
        LIMIT :limit
        """
    )
    suspend fun getSameCompositionAlternatives(
        compositionKey: String,
        excludeId: Long,
        activeOnly: Int,
        limit: Int
    ): List<DrugWithRecentTuple>

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        INNER JOIN recent_drugs r ON d.id = r.drug_id
        WHERE (:activeOnly = 0 OR d.is_discontinued = 0)
        ORDER BY r.last_viewed_at DESC
        LIMIT :limit
        """
    )
    fun observeTopRecents(activeOnly: Int, limit: Int): Flow<List<DrugWithRecentTuple>>

    @Query(
        """
        SELECT d.*, r.last_viewed_at, r.view_count
        FROM drugs d
        LEFT JOIN recent_drugs r ON d.id = r.drug_id
        WHERE (:activeOnly = 0 OR d.is_discontinued = 0)
        ORDER BY d.is_discontinued ASC, d.id ASC
        LIMIT :limit
        """
    )
    fun observeQuickStaples(activeOnly: Int, limit: Int): Flow<List<DrugWithRecentTuple>>

    @Query("SELECT * FROM recent_drugs WHERE drug_id = :drugId LIMIT 1")
    suspend fun getRecentRecord(drugId: Long): RecentDrugEntity?

    @Upsert
    suspend fun upsertRecent(recent: RecentDrugEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDrugs(drugs: List<DrugEntity>)

    @Query("DELETE FROM drugs")
    suspend fun clearAllDrugs()

    @Query("DELETE FROM recent_drugs")
    suspend fun clearAllRecents()

    @Query("SELECT COUNT(*) FROM drugs")
    suspend fun countAllDrugs(): Int

    @Query("SELECT COUNT(*) FROM drugs WHERE source_tag = :sourceTag")
    suspend fun countBySourceTag(sourceTag: String): Int

    @Query("DELETE FROM drugs WHERE source_tag = :sourceTag")
    suspend fun deleteBySourceTag(sourceTag: String)

    @Query("SELECT COUNT(*) FROM drugs WHERE is_discontinued = 0")
    suspend fun countActiveDrugs(): Int

    @Upsert
    suspend fun upsertCatalogMeta(meta: CatalogMetaEntity)

    @Query("SELECT * FROM catalog_meta WHERE singleton_id = 1 LIMIT 1")
    fun observeCatalogMeta(): Flow<CatalogMetaEntity?>

    @Query("SELECT * FROM catalog_meta WHERE singleton_id = 1 LIMIT 1")
    suspend fun getCatalogMetaSnapshot(): CatalogMetaEntity?

    @Query("SELECT bodhi_pack_version FROM catalog_meta WHERE singleton_id = 1 LIMIT 1")
    suspend fun getBodhiPackVersion(): Int?

    @Query("UPDATE catalog_meta SET bodhi_pack_version = :version WHERE singleton_id = 1")
    suspend fun updateBodhiPackVersion(version: Int)
}
