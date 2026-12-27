package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AdultOpdProtocolDao
import com.example.data.local.dao.AiChatDao
import com.example.data.local.dao.ClinicalLookupDao
import com.example.data.local.dao.DrugDao
import com.example.data.local.dao.FinalizedPrescriptionDao
import com.example.data.local.dao.JanAushadhiDao
import com.example.data.local.dao.QuickTemplateDao
import com.example.data.local.entity.AdultOpdProtocolEntity
import com.example.data.local.entity.AdultOpdProtocolFtsEntity
import com.example.data.local.entity.AiChatMessageEntity
import com.example.data.local.entity.AiChatPromptEntity
import com.example.data.local.entity.AiChatSessionEntity
import com.example.data.local.entity.BodhiConditionEntity
import com.example.data.local.entity.BodhiConditionFtsEntity
import com.example.data.local.entity.BodhiConditionGenericEntity
import com.example.data.local.entity.BodhiSymptomConditionCrossRef
import com.example.data.local.entity.BodhiSymptomEntity
import com.example.data.local.entity.CatalogMetaEntity
import com.example.data.local.entity.DrugEntity
import com.example.data.local.entity.DrugFtsEntity
import com.example.data.local.entity.FinalizedPrescriptionEntity
import com.example.data.local.entity.JanAushadhiEntity
import com.example.data.local.entity.JanAushadhiFtsEntity
import com.example.data.local.entity.OpdTemplateEntity
import com.example.data.local.entity.QuickRxDraftEntity
import com.example.data.local.entity.RecentDrugEntity
import com.example.data.local.entity.SynonymBridgeEntity
import com.example.data.local.entity.TemplateDrugEntity
import com.example.data.local.entity.TemplateEditPatternEntity

/**
 * Primary offline Room database for RxSheet (`rxsheet_clinical_v1.db`).
 *
 * Schema v9 adds:
 * - Precomputed `dosage_form_code`, `is_combination`, and 7 composite B-tree indexes on `drugs`
 * - Denormalized counts on `bodhi_symptoms` & `bodhi_conditions` + `bodhi_conditions_fts` (FTS4)
 * - Indexed SQLite + FTS4 tables `jan_aushadhi_items` and `adult_opd_protocols`
 * - Tuned SQLite WAL/cache/mmap PRAGMAs and atomic prebuilt v9 database bootstrapping
 */
@Database(
    entities = [
        DrugEntity::class,
        DrugFtsEntity::class,
        RecentDrugEntity::class,
        CatalogMetaEntity::class,
        BodhiSymptomEntity::class,
        BodhiConditionEntity::class,
        BodhiConditionFtsEntity::class,
        BodhiSymptomConditionCrossRef::class,
        BodhiConditionGenericEntity::class,
        SynonymBridgeEntity::class,
        OpdTemplateEntity::class,
        TemplateDrugEntity::class,
        QuickRxDraftEntity::class,
        TemplateEditPatternEntity::class,
        FinalizedPrescriptionEntity::class,
        AiChatSessionEntity::class,
        AiChatMessageEntity::class,
        AiChatPromptEntity::class,
        JanAushadhiEntity::class,
        JanAushadhiFtsEntity::class,
        AdultOpdProtocolEntity::class,
        AdultOpdProtocolFtsEntity::class
    ],
    version = 9,
    exportSchema = true
)
abstract class RxSheetDatabase : RoomDatabase() {

    abstract fun drugDao(): DrugDao

    abstract fun clinicalLookupDao(): ClinicalLookupDao

    abstract fun quickTemplateDao(): QuickTemplateDao

    abstract fun finalizedPrescriptionDao(): FinalizedPrescriptionDao

    abstract fun aiChatDao(): AiChatDao

    abstract fun janAushadhiDao(): JanAushadhiDao

    abstract fun adultOpdProtocolDao(): AdultOpdProtocolDao

    fun optimizeFtsIndex() {
        openHelper.writableDatabase.execSQL("INSERT INTO drugs_fts(drugs_fts) VALUES('optimize')")
    }

    fun captureAndDropDrugFtsTriggers(): List<String> {
        val db = openHelper.writableDatabase
        val triggers = mutableListOf<Pair<String, String>>()
        db.query(
            "SELECT name, sql FROM sqlite_master WHERE type = 'trigger' AND tbl_name = 'drugs' AND sql IS NOT NULL"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0) ?: continue
                val sql = cursor.getString(1) ?: continue
                triggers.add(name to sql)
            }
        }
        for ((name, _) in triggers) {
            val escaped = name.replace("`", "``")
            db.execSQL("DROP TRIGGER IF EXISTS `$escaped`")
        }
        return triggers.map { it.second }
    }

    fun restoreTriggers(triggerSqls: List<String>) {
        if (triggerSqls.isEmpty()) return
        val db = openHelper.writableDatabase
        for (sql in triggerSqls) {
            runCatching { db.execSQL(sql) }
        }
    }

    fun rebuildAndOptimizeFtsIndex() {
        val db = openHelper.writableDatabase
        db.execSQL("INSERT INTO drugs_fts(drugs_fts) VALUES('rebuild')")
        db.execSQL("INSERT INTO drugs_fts(drugs_fts) VALUES('optimize')")
    }

    fun rebuildBodhiConditionsFts() {
        val db = openHelper.writableDatabase
        db.execSQL("INSERT INTO bodhi_conditions_fts(bodhi_conditions_fts) VALUES('rebuild')")
        db.execSQL("INSERT INTO bodhi_conditions_fts(bodhi_conditions_fts) VALUES('optimize')")
    }

    fun rebuildJanAushadhiFts() {
        val db = openHelper.writableDatabase
        db.execSQL("INSERT INTO jan_aushadhi_fts(jan_aushadhi_fts) VALUES('rebuild')")
        db.execSQL("INSERT INTO jan_aushadhi_fts(jan_aushadhi_fts) VALUES('optimize')")
    }

    fun rebuildAdultOpdProtocolsFts() {
        val db = openHelper.writableDatabase
        db.execSQL("INSERT INTO adult_opd_protocols_fts(adult_opd_protocols_fts) VALUES('rebuild')")
        db.execSQL("INSERT INTO adult_opd_protocols_fts(adult_opd_protocols_fts) VALUES('optimize')")
    }

    companion object {
        const val DATABASE_NAME = "rxsheet_clinical_v1.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bodhi_symptoms` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `normalized_name` TEXT NOT NULL,
                        `category` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bodhi_symptoms_normalized_name` ON `bodhi_symptoms` (`normalized_name`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_bodhi_symptoms_category` ON `bodhi_symptoms` (`category`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bodhi_conditions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `normalized_name` TEXT NOT NULL,
                        `specialty` TEXT NOT NULL,
                        `clinical_summary` TEXT NOT NULL,
                        `red_flags` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bodhi_conditions_normalized_name` ON `bodhi_conditions` (`normalized_name`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_bodhi_conditions_specialty` ON `bodhi_conditions` (`specialty`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bodhi_symptom_condition_xref` (
                        `symptom_id` INTEGER NOT NULL,
                        `condition_id` INTEGER NOT NULL,
                        `weight` REAL NOT NULL,
                        PRIMARY KEY(`symptom_id`, `condition_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_bodhi_symptom_condition_xref_condition_id` ON `bodhi_symptom_condition_xref` (`condition_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_bodhi_symptom_condition_xref_symptom_id` ON `bodhi_symptom_condition_xref` (`symptom_id`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bodhi_condition_generics` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `condition_id` INTEGER NOT NULL,
                        `generic_name` TEXT NOT NULL,
                        `normalized_generic` TEXT NOT NULL,
                        `therapy_line` TEXT NOT NULL,
                        `dosage_note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bodhi_condition_generics_condition_id_normalized_generic` ON `bodhi_condition_generics` (`condition_id`, `normalized_generic`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_bodhi_condition_generics_normalized_generic` ON `bodhi_condition_generics` (`normalized_generic`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `synonym_bridge` (
                        `clinical_term` TEXT NOT NULL,
                        `indian_salt_term` TEXT NOT NULL,
                        PRIMARY KEY(`clinical_term`, `indian_salt_term`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_synonym_bridge_clinical_term` ON `synonym_bridge` (`clinical_term`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_synonym_bridge_indian_salt_term` ON `synonym_bridge` (`indian_salt_term`)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `bodhi_symptoms` ADD COLUMN `variants_csv` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `triage_level` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `acuity_type` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `secondary_specialties` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `condition_synonyms` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `parent_condition_norm` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `loinc_labs_csv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bodhi_conditions_parent_condition_norm` ON `bodhi_conditions` (`parent_condition_norm`)")

                db.execSQL("ALTER TABLE `bodhi_symptom_condition_xref` ADD COLUMN `sensitivity_weight` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `bodhi_symptom_condition_xref` ADD COLUMN `specificity_weight` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `bodhi_symptom_condition_xref` ADD COLUMN `is_strong_predictor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `bodhi_symptom_condition_xref` ADD COLUMN `variant_modifiers_csv` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `bodhi_condition_generics` ADD COLUMN `therapeutic_class` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `catalog_meta` ADD COLUMN `bundled_version` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `catalog_meta` ADD COLUMN `is_ready` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `catalog_meta` ADD COLUMN `is_custom_import` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `catalog_meta` SET `is_custom_import` = 1 WHERE `is_seeded` = 0")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `opd_templates` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `diagnosis_name` TEXT NOT NULL,
                        `condition_id` INTEGER,
                        `specialty` TEXT NOT NULL,
                        `aliases_csv` TEXT NOT NULL,
                        `follow_up_plan` TEXT NOT NULL,
                        `investigations_csv` TEXT NOT NULL,
                        `advice_csv` TEXT NOT NULL,
                        `use_count` INTEGER NOT NULL DEFAULT 0,
                        `last_used_at` INTEGER NOT NULL DEFAULT 0,
                        `is_mine` INTEGER NOT NULL DEFAULT 0,
                        `is_built_in` INTEGER NOT NULL DEFAULT 1,
                        `case_category` TEXT NOT NULL DEFAULT 'General OPD'
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opd_templates_diagnosis_name` ON `opd_templates` (`diagnosis_name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opd_templates_use_count` ON `opd_templates` (`use_count`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opd_templates_is_built_in` ON `opd_templates` (`is_built_in`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `template_drugs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `template_id` INTEGER NOT NULL,
                        `generic_name` TEXT NOT NULL,
                        `brand_name` TEXT NOT NULL,
                        `dose_strength` TEXT NOT NULL,
                        `route` TEXT NOT NULL,
                        `frequency` TEXT NOT NULL,
                        `duration` TEXT NOT NULL,
                        `instructions` TEXT NOT NULL,
                        `therapy_role` TEXT NOT NULL,
                        `preferred_brand_id` INTEGER,
                        `sort_order` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_template_drugs_template_id` ON `template_drugs` (`template_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `quick_rx_draft` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `patient_name` TEXT NOT NULL,
                        `draft_json` TEXT NOT NULL,
                        `patient_context_json` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `template_edit_patterns` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `template_id` INTEGER NOT NULL,
                        `edit_signature` TEXT NOT NULL,
                        `hit_count` INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_template_edit_patterns_template_id_edit_signature` ON `template_edit_patterns` (`template_id`, `edit_signature`)")

                seedBuiltInTemplatesSql(db)
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `finalized_prescriptions` (
                        `id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `patient_name` TEXT NOT NULL,
                        `diagnosis_label` TEXT NOT NULL,
                        `specialty` TEXT NOT NULL,
                        `item_count` INTEGER NOT NULL,
                        `draft_json` TEXT NOT NULL,
                        `patient_context_json` TEXT NOT NULL,
                        `formatted_text` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_finalized_prescriptions_created_at` ON `finalized_prescriptions` (`created_at`)"
                )
                db.execSQL(
                    "ALTER TABLE `catalog_meta` ADD COLUMN `bodhi_pack_version` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_sessions` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `last_preview` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_chat_sessions_updated_at` ON `ai_chat_sessions` (`updated_at`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `session_id` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `model_used` TEXT,
                        `is_error` INTEGER NOT NULL,
                        FOREIGN KEY(`session_id`) REFERENCES `ai_chat_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_session_id_created_at` ON `ai_chat_messages` (`session_id`, `created_at`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_prompt` (
                        `singleton_id` INTEGER NOT NULL,
                        `custom_prompt` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`singleton_id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Non-destructive upgrade from v8 -> v9: preserves 100% of user tables, templates,
         * drafts, finalized prescriptions, recents, AI chat history, and custom drugs while
         * adding indexed dosage/combination columns, composite indexes, denormalized BODHI counts,
         * and indexed SQLite + FTS4 tables for BODHI conditions, Jan Aushadhi, and Adult OPD protocols.
         */
        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Upgrade `drugs` with precomputed filter columns + composite B-tree indexes
                db.execSQL("ALTER TABLE `drugs` ADD COLUMN `dosage_form_code` TEXT NOT NULL DEFAULT 'OTHER'")
                db.execSQL("ALTER TABLE `drugs` ADD COLUMN `is_combination` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE `drugs`
                    SET `is_combination` = CASE WHEN instr(`composition`, '+') > 0 THEN 1 ELSE 0 END,
                        `dosage_form_code` = CASE
                            WHEN lower(`name` || ' ' || `pack_size_label`) LIKE '%injection%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '% inj%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%ampoule%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%vial%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%infusion%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%prefilled syringe%' THEN 'INJECTION'
                            WHEN lower(`name` || ' ' || `pack_size_label`) LIKE '%inhaler%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%rotacap%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%respule%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%mdi%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%nebul%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%transhaler%' THEN 'INHALER'
                            WHEN lower(`name` || ' ' || `pack_size_label`) LIKE '%eye drop%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%ophthalmic%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%eye ointment%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%ear drop%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%otic%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%nasal%' THEN 'DROPS'
                            WHEN lower(`name` || ' ' || `pack_size_label`) LIKE '%cream%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%ointment%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%gel%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%lotion%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%shampoo%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%soap%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%powder%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%dusting%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%patch%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%mouthwash%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%gargle%' THEN 'TOPICAL'
                            WHEN lower(`name` || ' ' || `pack_size_label`) LIKE '%oral drops%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%drops%' THEN 'ORAL_DROPS'
                            WHEN lower(`name` || ' ' || `pack_size_label`) LIKE '%syrup%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%suspension%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%oral solution%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%elixir%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%liquid%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%sachet%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '% ml%' THEN 'SYRUP_LIQUID'
                            WHEN lower(`name` || ' ' || `pack_size_label`) LIKE '%capsule%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '% cap%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%softgel%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%tablet%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '% tab%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%lozenge%'
                              OR lower(`name` || ' ' || `pack_size_label`) LIKE '%strip of%' THEN 'TABLET_CAPSULE'
                            ELSE 'OTHER'
                        END
                    """.trimIndent()
                )
                db.execSQL("DROP INDEX IF EXISTS `index_drugs_composition_key`")
                db.execSQL("DROP INDEX IF EXISTS `index_drugs_is_discontinued`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drugs_external_id` ON `drugs` (`external_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drugs_source_tag_is_discontinued` ON `drugs` (`source_tag`, `is_discontinued`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drugs_composition_key_is_discontinued_price_inr` ON `drugs` (`composition_key`, `is_discontinued`, `price_inr`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drugs_dosage_form_code_is_discontinued` ON `drugs` (`dosage_form_code`, `is_discontinued`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drugs_is_combination_is_discontinued` ON `drugs` (`is_combination`, `is_discontinued`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drugs_is_discontinued_price_inr` ON `drugs` (`is_discontinued`, `price_inr`)")

                // 2. Denormalized counts & FTS4 on BODHI clinical graph
                db.execSQL("ALTER TABLE `bodhi_symptoms` ADD COLUMN `condition_count` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `symptom_count` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `generic_count` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `bodhi_conditions` ADD COLUMN `subtype_count` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE `bodhi_symptoms`
                    SET `condition_count` = (SELECT COUNT(*) FROM `bodhi_symptom_condition_xref` x WHERE x.`symptom_id` = `bodhi_symptoms`.`id`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE `bodhi_conditions`
                    SET `symptom_count` = (SELECT COUNT(*) FROM `bodhi_symptom_condition_xref` x WHERE x.`condition_id` = `bodhi_conditions`.`id`),
                        `generic_count` = (SELECT COUNT(*) FROM `bodhi_condition_generics` g WHERE g.`condition_id` = `bodhi_conditions`.`id`),
                        `subtype_count` = (SELECT COUNT(*) FROM `bodhi_conditions` sub WHERE sub.`parent_condition_norm` = `bodhi_conditions`.`normalized_name`)
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `bodhi_conditions_fts` USING FTS4(`name` TEXT NOT NULL, `condition_synonyms` TEXT NOT NULL, `clinical_summary` TEXT NOT NULL, `specialty` TEXT NOT NULL, tokenize=unicode61, content=`bodhi_conditions`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_bodhi_conditions_fts_BEFORE_UPDATE BEFORE UPDATE ON `bodhi_conditions` BEGIN DELETE FROM `bodhi_conditions_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_bodhi_conditions_fts_BEFORE_DELETE BEFORE DELETE ON `bodhi_conditions` BEGIN DELETE FROM `bodhi_conditions_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_bodhi_conditions_fts_AFTER_UPDATE AFTER UPDATE ON `bodhi_conditions` BEGIN INSERT INTO `bodhi_conditions_fts`(`docid`, `name`, `condition_synonyms`, `clinical_summary`, `specialty`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`condition_synonyms`, NEW.`clinical_summary`, NEW.`specialty`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_bodhi_conditions_fts_AFTER_INSERT AFTER INSERT ON `bodhi_conditions` BEGIN INSERT INTO `bodhi_conditions_fts`(`docid`, `name`, `condition_synonyms`, `clinical_summary`, `specialty`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`condition_synonyms`, NEW.`clinical_summary`, NEW.`specialty`); END"
                )
                db.execSQL("INSERT INTO `bodhi_conditions_fts`(`bodhi_conditions_fts`) VALUES('rebuild')")
                db.execSQL("INSERT INTO `bodhi_conditions_fts`(`bodhi_conditions_fts`) VALUES('optimize')")

                // 3. Jan Aushadhi indexed table + FTS4
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `jan_aushadhi_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sr_no` INTEGER NOT NULL,
                        `drug_code` TEXT NOT NULL,
                        `external_id` TEXT NOT NULL,
                        `generic_name` TEXT NOT NULL,
                        `unit_size` TEXT NOT NULL,
                        `mrp` REAL NOT NULL,
                        `therapeutic_group` TEXT NOT NULL,
                        `group_priority` INTEGER NOT NULL,
                        `is_consumable` INTEGER NOT NULL,
                        `composition` TEXT NOT NULL,
                        `canonical_salt_key` TEXT NOT NULL,
                        `opd_diseases_csv` TEXT NOT NULL,
                        `clinical_role` TEXT NOT NULL,
                        `default_sig` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_jan_aushadhi_items_drug_code` ON `jan_aushadhi_items` (`drug_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_jan_aushadhi_items_external_id` ON `jan_aushadhi_items` (`external_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_jan_aushadhi_items_canonical_salt_key` ON `jan_aushadhi_items` (`canonical_salt_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_jan_aushadhi_items_is_consumable_group_priority_therapeutic_group` ON `jan_aushadhi_items` (`is_consumable`, `group_priority`, `therapeutic_group`)")
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `jan_aushadhi_fts` USING FTS4(`generic_name` TEXT NOT NULL, `composition` TEXT NOT NULL, `therapeutic_group` TEXT NOT NULL, `opd_diseases_csv` TEXT NOT NULL, `drug_code` TEXT NOT NULL, tokenize=unicode61, content=`jan_aushadhi_items`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_jan_aushadhi_fts_BEFORE_UPDATE BEFORE UPDATE ON `jan_aushadhi_items` BEGIN DELETE FROM `jan_aushadhi_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_jan_aushadhi_fts_BEFORE_DELETE BEFORE DELETE ON `jan_aushadhi_items` BEGIN DELETE FROM `jan_aushadhi_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_jan_aushadhi_fts_AFTER_UPDATE AFTER UPDATE ON `jan_aushadhi_items` BEGIN INSERT INTO `jan_aushadhi_fts`(`docid`, `generic_name`, `composition`, `therapeutic_group`, `opd_diseases_csv`, `drug_code`) VALUES (NEW.`rowid`, NEW.`generic_name`, NEW.`composition`, NEW.`therapeutic_group`, NEW.`opd_diseases_csv`, NEW.`drug_code`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_jan_aushadhi_fts_AFTER_INSERT AFTER INSERT ON `jan_aushadhi_items` BEGIN INSERT INTO `jan_aushadhi_fts`(`docid`, `generic_name`, `composition`, `therapeutic_group`, `opd_diseases_csv`, `drug_code`) VALUES (NEW.`rowid`, NEW.`generic_name`, NEW.`composition`, NEW.`therapeutic_group`, NEW.`opd_diseases_csv`, NEW.`drug_code`); END"
                )

                // 4. Adult OPD protocols indexed table + FTS4
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `adult_opd_protocols` (
                        `id` INTEGER NOT NULL,
                        `condition_key` TEXT NOT NULL,
                        `condition_id` INTEGER NOT NULL,
                        `diagnosis_name` TEXT NOT NULL,
                        `icd10_code` TEXT NOT NULL,
                        `specialty` TEXT NOT NULL,
                        `case_category` TEXT NOT NULL,
                        `sub_category` TEXT NOT NULL,
                        `opd_footfall_tier` TEXT NOT NULL,
                        `use_count` INTEGER NOT NULL,
                        `last_used_at` INTEGER NOT NULL,
                        `aliases_csv` TEXT NOT NULL,
                        `presenting_symptoms` TEXT NOT NULL,
                        `payload_json` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_adult_opd_protocols_condition_key` ON `adult_opd_protocols` (`condition_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_adult_opd_protocols_specialty` ON `adult_opd_protocols` (`specialty`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_adult_opd_protocols_case_category` ON `adult_opd_protocols` (`case_category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_adult_opd_protocols_use_count` ON `adult_opd_protocols` (`use_count`)")
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `adult_opd_protocols_fts` USING FTS4(`diagnosis_name` TEXT NOT NULL, `icd10_code` TEXT NOT NULL, `aliases_csv` TEXT NOT NULL, `presenting_symptoms` TEXT NOT NULL, `specialty` TEXT NOT NULL, `case_category` TEXT NOT NULL, tokenize=unicode61, content=`adult_opd_protocols`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_adult_opd_protocols_fts_BEFORE_UPDATE BEFORE UPDATE ON `adult_opd_protocols` BEGIN DELETE FROM `adult_opd_protocols_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_adult_opd_protocols_fts_BEFORE_DELETE BEFORE DELETE ON `adult_opd_protocols` BEGIN DELETE FROM `adult_opd_protocols_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_adult_opd_protocols_fts_AFTER_UPDATE AFTER UPDATE ON `adult_opd_protocols` BEGIN INSERT INTO `adult_opd_protocols_fts`(`docid`, `diagnosis_name`, `icd10_code`, `aliases_csv`, `presenting_symptoms`, `specialty`, `case_category`) VALUES (NEW.`rowid`, NEW.`diagnosis_name`, NEW.`icd10_code`, NEW.`aliases_csv`, NEW.`presenting_symptoms`, NEW.`specialty`, NEW.`case_category`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_adult_opd_protocols_fts_AFTER_INSERT AFTER INSERT ON `adult_opd_protocols` BEGIN INSERT INTO `adult_opd_protocols_fts`(`docid`, `diagnosis_name`, `icd10_code`, `aliases_csv`, `presenting_symptoms`, `specialty`, `case_category`) VALUES (NEW.`rowid`, NEW.`diagnosis_name`, NEW.`icd10_code`, NEW.`aliases_csv`, NEW.`presenting_symptoms`, NEW.`specialty`, NEW.`case_category`); END"
                )
            }
        }

        private fun seedBuiltInTemplatesSql(db: SupportSQLiteDatabase) {
            val seedPackages = com.example.data.seed.BuiltInOpdTemplates.getBuiltInTemplates()
            for (pkg in seedPackages) {
                val condId: Long? = pkg.template.conditionId
                db.execSQL(
                    "INSERT INTO opd_templates (diagnosis_name, condition_id, specialty, aliases_csv, follow_up_plan, investigations_csv, advice_csv, use_count, last_used_at, is_mine, is_built_in, case_category) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>(
                        pkg.template.diagnosisName,
                        condId,
                        pkg.template.specialty,
                        pkg.template.aliasesCsv,
                        pkg.template.followUpPlan,
                        pkg.template.investigationsCsv,
                        pkg.template.adviceCsv,
                        pkg.template.useCount,
                        pkg.template.lastUsedAt,
                        pkg.template.isMine,
                        pkg.template.isBuiltIn,
                        pkg.template.caseCategory
                    )
                )
                val cursor = db.query("SELECT last_insert_rowid()")
                var templateId = 1L
                if (cursor.moveToFirst()) {
                    templateId = cursor.getLong(0)
                }
                cursor.close()

                for (drug in pkg.drugs) {
                    val prefId: Long? = drug.preferredBrandId
                    db.execSQL(
                        "INSERT INTO template_drugs (template_id, generic_name, brand_name, dose_strength, route, frequency, duration, instructions, therapy_role, preferred_brand_id, sort_order) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(
                            templateId,
                            drug.genericName,
                            drug.brandName,
                            drug.doseStrength,
                            drug.route,
                            drug.frequency,
                            drug.duration,
                            drug.instructions,
                            drug.therapyRole,
                            prefId,
                            drug.sortOrder
                        )
                    )
                }
            }
        }

        private fun applyPerformancePragmas(db: SupportSQLiteDatabase) {
            // Execute PRAGMAs that return result rows via query().use{} so Android SQLite
            // never throws on API 24-36.
            val pragmas = listOf(
                "PRAGMA synchronous = NORMAL",
                "PRAGMA temp_store = MEMORY",
                "PRAGMA cache_size = -16384",
                "PRAGMA mmap_size = 67108864",
                "PRAGMA busy_timeout = 5000"
            )
            for (pragma in pragmas) {
                runCatching {
                    db.query(pragma).use { cursor -> cursor.moveToFirst() }
                }
            }
        }

        @Volatile
        private var INSTANCE: RxSheetDatabase? = null

        fun getInstance(context: Context): RxSheetDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): RxSheetDatabase {
            // Fresh install fast-path: extract prebuilt compressed SQLite v9 before Room opens
            PrebuiltDatabaseBootstrapper.ensurePrebuiltExtractedForFreshInstall(context, DATABASE_NAME)

            return Room.databaseBuilder(
                context,
                RxSheetDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9
                )
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        seedBuiltInTemplatesSql(db)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        applyPerformancePragmas(db)
                        if (!db.isReadOnly) {
                            PrebuiltDatabaseBootstrapper.hydrateMissingReferenceTables(context, db)
                        }
                    }
                })
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
        }
    }
}
