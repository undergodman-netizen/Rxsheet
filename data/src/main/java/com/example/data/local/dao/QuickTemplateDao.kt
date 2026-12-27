package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.OpdTemplateEntity
import com.example.data.local.entity.QuickRxDraftEntity
import com.example.data.local.entity.TemplateDrugEntity
import com.example.data.local.entity.TemplateEditPatternEntity
import kotlinx.coroutines.flow.Flow

data class TemplateWithDrugsTuple(
    val template: OpdTemplateEntity,
    val drugs: List<TemplateDrugEntity>
)

@Dao
interface QuickTemplateDao {

    @Query("SELECT * FROM opd_templates WHERE is_built_in = 0 ORDER BY use_count DESC, last_used_at DESC LIMIT :limit")
    fun observeTopTemplates(limit: Int = 200): Flow<List<OpdTemplateEntity>>

    @Query("SELECT * FROM opd_templates WHERE is_built_in = 1 ORDER BY use_count DESC, id ASC")
    suspend fun getBuiltInTemplatesSnapshot(): List<OpdTemplateEntity>

    @Query("SELECT * FROM opd_templates WHERE id = :templateId LIMIT 1")
    suspend fun getTemplateEntityById(templateId: Long): OpdTemplateEntity?

    @Query("SELECT * FROM template_drugs WHERE template_id = :templateId ORDER BY sort_order ASC")
    suspend fun getDrugsForTemplate(templateId: Long): List<TemplateDrugEntity>

    @Query("SELECT * FROM template_drugs WHERE template_id IN (:templateIds) ORDER BY template_id ASC, sort_order ASC")
    suspend fun getDrugsForTemplates(templateIds: List<Long>): List<TemplateDrugEntity>

    @Query(
        """
        SELECT * FROM opd_templates
        WHERE is_built_in = 0
          AND (
               diagnosis_name LIKE '%' || :query || '%'
            OR aliases_csv LIKE '%' || :query || '%'
            OR specialty LIKE '%' || :query || '%'
          )
        ORDER BY
            CASE WHEN diagnosis_name LIKE :query || '%' THEN 0 ELSE 1 END,
            use_count DESC,
            diagnosis_name ASC
        LIMIT :limit
        """
    )
    suspend fun searchTemplates(query: String, limit: Int = 200): List<OpdTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: OpdTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateDrugs(drugs: List<TemplateDrugEntity>)

    @Query("DELETE FROM template_drugs WHERE template_id = :templateId")
    suspend fun deleteDrugsForTemplate(templateId: Long)

    @Query("DELETE FROM opd_templates WHERE id = :templateId")
    suspend fun deleteTemplateById(templateId: Long)

    @Query("UPDATE opd_templates SET use_count = use_count + 1, last_used_at = :timestamp WHERE id = :templateId")
    suspend fun incrementUseCount(templateId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM quick_rx_draft WHERE id = 1 LIMIT 1")
    fun observeActiveDraft(): Flow<QuickRxDraftEntity?>

    @Query("SELECT * FROM quick_rx_draft WHERE id = 1 LIMIT 1")
    suspend fun getActiveDraft(): QuickRxDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveDraft(draft: QuickRxDraftEntity)

    @Query("DELETE FROM quick_rx_draft WHERE id = 1")
    suspend fun clearActiveDraft()

    @Query("SELECT * FROM template_edit_patterns WHERE template_id = :templateId AND edit_signature = :sig LIMIT 1")
    suspend fun getEditPattern(templateId: Long, sig: String): TemplateEditPatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEditPattern(pattern: TemplateEditPatternEntity)
}
