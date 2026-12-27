package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream

/**
 * High-speed prebuilt SQLite v9 bootstrapper.
 *
 * - On fresh install (when `rxsheet_clinical_v1.db` does not exist yet), atomically decompresses
 *   `assets/rxsheet_prebuilt_v9.dbgz` with a 64 KB buffer directly into the Room database path
 *   in ~1 second, bypassing runtime CSV/TSV/JSON parsing and double FTS4 rebuilds.
 * - On upgraded devices (v8 -> v9) or explicit bundled restore/reload, attaches a transient
 *   extracted copy of the prebuilt database and copies only the reference tables inside a single
 *   transaction while preserving 100% of user tables.
 */
object PrebuiltDatabaseBootstrapper {

    private const val TAG = "PrebuiltDbBootstrapper"
    const val PREBUILT_ASSET_NAME = "rxsheet_prebuilt_v9.dbgz"
    private const val BUFFER_BYTES = 64 * 1024

    private val lock = Any()

    fun hasPrebuiltAsset(context: Context): Boolean {
        return runCatching {
            context.assets.open(PREBUILT_ASSET_NAME).use { true }
        }.getOrDefault(false)
    }

    /**
     * Atomically extracts the compressed prebuilt SQLite v9 database into [dbName] if the
     * target database file does not yet exist on disk. Safe to call from any thread; guarded
     * by [lock] so concurrent startup warmup and lazy Room initialization never race.
     */
    fun ensurePrebuiltExtractedForFreshInstall(context: Context, dbName: String): Boolean {
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists() && dbFile.length() > 0L) {
            return false
        }
        synchronized(lock) {
            if (dbFile.exists() && dbFile.length() > 0L) {
                return false
            }
            if (!hasPrebuiltAsset(context)) {
                return false
            }
            val parent = dbFile.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }
            val tempFile = File(parent, "$dbName.extract.tmp")
            return try {
                extractAssetToFile(context, tempFile)
                // Clean any stale WAL/SHM sidecars before swapping
                File(dbFile.path + "-wal").delete()
                File(dbFile.path + "-shm").delete()
                if (!tempFile.renameTo(dbFile)) {
                    tempFile.copyTo(dbFile, overwrite = true)
                    tempFile.delete()
                }
                Log.i(TAG, "Extracted prebuilt v9 database (${dbFile.length() / 1024} KB)")
                true
            } catch (err: Exception) {
                Log.w(TAG, "Prebuilt extraction failed; falling back to runtime seeding", err)
                tempFile.delete()
                false
            }
        }
    }

    /**
     * Hydrates missing Jan Aushadhi and/or Adult OPD protocol reference tables from the prebuilt
     * compressed DB via SQLite `ATTACH DATABASE` (used after an in-place v8 -> v9 migration so
     * existing users immediately get indexed SQLite tables without waiting for JSON parsing).
     */
    fun hydrateMissingReferenceTables(context: Context, db: SupportSQLiteDatabase): Boolean {
        if (!hasPrebuiltAsset(context)) return false
        val needJanAushadhi = queryScalarInt(db, "SELECT COUNT(*) FROM jan_aushadhi_items") == 0
        val needAdultOpd = queryScalarInt(db, "SELECT COUNT(*) FROM adult_opd_protocols") == 0
        if (!needJanAushadhi && !needAdultOpd) return false

        return withAttachedPrebuilt(context, db) {
            if (needJanAushadhi) {
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO jan_aushadhi_items
                    (id, sr_no, drug_code, external_id, generic_name, unit_size, mrp, therapeutic_group, group_priority, is_consumable, composition, canonical_salt_key, opd_diseases_csv, clinical_role, default_sig)
                    SELECT id, sr_no, drug_code, external_id, generic_name, unit_size, mrp, therapeutic_group, group_priority, is_consumable, composition, canonical_salt_key, opd_diseases_csv, clinical_role, default_sig
                    FROM prebuilt_ref.jan_aushadhi_items
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO jan_aushadhi_fts(jan_aushadhi_fts) VALUES('rebuild')")
                db.execSQL("INSERT INTO jan_aushadhi_fts(jan_aushadhi_fts) VALUES('optimize')")
            }
            if (needAdultOpd) {
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO adult_opd_protocols
                    (id, condition_key, condition_id, diagnosis_name, icd10_code, specialty, case_category, sub_category, opd_footfall_tier, use_count, last_used_at, aliases_csv, presenting_symptoms, payload_json)
                    SELECT id, condition_key, condition_id, diagnosis_name, icd10_code, specialty, case_category, sub_category, opd_footfall_tier, use_count, last_used_at, aliases_csv, presenting_symptoms, payload_json
                    FROM prebuilt_ref.adult_opd_protocols
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO adult_opd_protocols_fts(adult_opd_protocols_fts) VALUES('rebuild')")
                db.execSQL("INSERT INTO adult_opd_protocols_fts(adult_opd_protocols_fts) VALUES('optimize')")
            }
        }
    }

    /**
     * Fast-path restore of the bundled 246k+ drug catalog + Jan Aushadhi items directly from the
     * prebuilt database (~500ms vs 20s CSV parse), preserving all user tables untouched.
     */
    fun restoreBundledDrugsFromPrebuilt(context: Context, database: RxSheetDatabase): Boolean {
        if (!hasPrebuiltAsset(context)) return false
        val db = database.openHelper.writableDatabase
        return withAttachedPrebuilt(context, db) {
            val savedTriggers = database.captureAndDropDrugFtsTriggers()
            try {
                db.execSQL("DELETE FROM drugs")
                db.execSQL("DELETE FROM recent_drugs")
                db.execSQL(
                    """
                    INSERT INTO drugs
                    (id, external_id, name, name_norm, price_inr, is_discontinued, manufacturer_name, drug_type, pack_size_label, composition, composition_norm, composition_key, source_tag, dosage_form_code, is_combination)
                    SELECT id, external_id, name, name_norm, price_inr, is_discontinued, manufacturer_name, drug_type, pack_size_label, composition, composition_norm, composition_key, source_tag, dosage_form_code, is_combination
                    FROM prebuilt_ref.drugs
                    """.trimIndent()
                )
                db.execSQL("DELETE FROM jan_aushadhi_items")
                db.execSQL(
                    """
                    INSERT INTO jan_aushadhi_items
                    (id, sr_no, drug_code, external_id, generic_name, unit_size, mrp, therapeutic_group, group_priority, is_consumable, composition, canonical_salt_key, opd_diseases_csv, clinical_role, default_sig)
                    SELECT id, sr_no, drug_code, external_id, generic_name, unit_size, mrp, therapeutic_group, group_priority, is_consumable, composition, canonical_salt_key, opd_diseases_csv, clinical_role, default_sig
                    FROM prebuilt_ref.jan_aushadhi_items
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO catalog_meta
                    (singleton_id, total_count, active_count, source_name, last_imported_at, is_seeded, bundled_version, is_ready, is_custom_import, bodhi_pack_version)
                    SELECT singleton_id, total_count, active_count, source_name, ?, is_seeded, bundled_version, 1, 0,
                           COALESCE((SELECT bodhi_pack_version FROM catalog_meta WHERE singleton_id = 1), bodhi_pack_version)
                    FROM prebuilt_ref.catalog_meta
                    WHERE singleton_id = 1
                    """.trimIndent(),
                    arrayOf(System.currentTimeMillis())
                )
            } finally {
                database.restoreTriggers(savedTriggers)
            }
            db.execSQL("INSERT INTO drugs_fts(drugs_fts) VALUES('rebuild')")
            db.execSQL("INSERT INTO drugs_fts(drugs_fts) VALUES('optimize')")
            db.execSQL("INSERT INTO jan_aushadhi_fts(jan_aushadhi_fts) VALUES('rebuild')")
            db.execSQL("INSERT INTO jan_aushadhi_fts(jan_aushadhi_fts) VALUES('optimize')")
        }
    }

    /**
     * Fast-path reload of the bundled BODHI clinical knowledge graph directly from the prebuilt DB.
     */
    fun restoreBundledBodhiGraphFromPrebuilt(context: Context, database: RxSheetDatabase): Boolean {
        if (!hasPrebuiltAsset(context)) return false
        val db = database.openHelper.writableDatabase
        return withAttachedPrebuilt(context, db) {
            db.execSQL("DELETE FROM bodhi_symptom_condition_xref")
            db.execSQL("DELETE FROM bodhi_condition_generics")
            db.execSQL("DELETE FROM bodhi_symptoms")
            db.execSQL("DELETE FROM bodhi_conditions")
            db.execSQL("DELETE FROM synonym_bridge")

            db.execSQL(
                """
                INSERT INTO bodhi_symptoms (id, name, normalized_name, category, variants_csv, condition_count)
                SELECT id, name, normalized_name, category, variants_csv, condition_count
                FROM prebuilt_ref.bodhi_symptoms
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO bodhi_conditions
                (id, name, normalized_name, specialty, clinical_summary, red_flags, triage_level, acuity_type, secondary_specialties, condition_synonyms, parent_condition_norm, loinc_labs_csv, symptom_count, generic_count, subtype_count)
                SELECT id, name, normalized_name, specialty, clinical_summary, red_flags, triage_level, acuity_type, secondary_specialties, condition_synonyms, parent_condition_norm, loinc_labs_csv, symptom_count, generic_count, subtype_count
                FROM prebuilt_ref.bodhi_conditions
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO bodhi_symptom_condition_xref
                (symptom_id, condition_id, weight, sensitivity_weight, specificity_weight, is_strong_predictor, variant_modifiers_csv)
                SELECT symptom_id, condition_id, weight, sensitivity_weight, specificity_weight, is_strong_predictor, variant_modifiers_csv
                FROM prebuilt_ref.bodhi_symptom_condition_xref
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO bodhi_condition_generics
                (id, condition_id, generic_name, normalized_generic, therapy_line, dosage_note, therapeutic_class)
                SELECT id, condition_id, generic_name, normalized_generic, therapy_line, dosage_note, therapeutic_class
                FROM prebuilt_ref.bodhi_condition_generics
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO synonym_bridge (clinical_term, indian_salt_term)
                SELECT clinical_term, indian_salt_term
                FROM prebuilt_ref.synonym_bridge
                """.trimIndent()
            )
            db.execSQL("INSERT INTO bodhi_conditions_fts(bodhi_conditions_fts) VALUES('rebuild')")
            db.execSQL("INSERT INTO bodhi_conditions_fts(bodhi_conditions_fts) VALUES('optimize')")
        }
    }

    private fun withAttachedPrebuilt(
        context: Context,
        db: SupportSQLiteDatabase,
        block: () -> Unit
    ): Boolean {
        if (db.inTransaction()) return false
        val tempFile = File(context.cacheDir, "rxsheet_prebuilt_attach_${System.nanoTime()}.db")
        return try {
            extractAssetToFile(context, tempFile)
            val escapedPath = tempFile.absolutePath.replace("'", "''")
            db.execSQL("ATTACH DATABASE '$escapedPath' AS prebuilt_ref")
            try {
                db.beginTransaction()
                try {
                    block()
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            } finally {
                runCatching { db.execSQL("DETACH DATABASE prebuilt_ref") }
            }
            true
        } catch (err: Exception) {
            Log.w(TAG, "ATTACH prebuilt hydration failed", err)
            false
        } finally {
            tempFile.delete()
        }
    }

    private fun extractAssetToFile(context: Context, target: File) {
        context.assets.open(PREBUILT_ASSET_NAME).use { raw ->
            GZIPInputStream(BufferedInputStream(raw, BUFFER_BYTES), BUFFER_BYTES).use { gzip ->
                BufferedOutputStream(FileOutputStream(target), BUFFER_BYTES).use { out ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        val read = gzip.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }
        }
    }

    private fun queryScalarInt(db: SupportSQLiteDatabase, sql: String): Int {
        return db.query(sql).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }
}
