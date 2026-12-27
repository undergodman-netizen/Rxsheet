package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.BodhiConditionEntity
import com.example.data.local.entity.BodhiConditionGenericEntity
import com.example.data.local.entity.BodhiSymptomConditionCrossRef
import com.example.data.local.entity.BodhiSymptomEntity
import com.example.data.local.entity.ConditionGenericWithSynonymRow
import com.example.data.local.entity.ConditionMatchTuple
import com.example.data.local.entity.ConditionSymptomEvidenceTuple
import com.example.data.local.entity.DrugEntity
import com.example.data.local.entity.DrugIndicationTuple
import com.example.data.local.entity.SynonymBridgeEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for the BODHI-S -> BODHI-M -> Synonym Bridge -> Indian Brand
 * bidirectional clinical knowledge graph.
 */
@Dao
interface ClinicalLookupDao {

    @Query("SELECT COUNT(*) FROM bodhi_symptoms")
    suspend fun getSymptomCount(): Int

    @Query("SELECT COUNT(*) FROM bodhi_symptoms")
    fun observeSymptomCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM bodhi_conditions")
    fun observeConditionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM bodhi_condition_generics")
    fun observeGenericMappingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM synonym_bridge")
    fun observeSynonymBridgeCount(): Flow<Int>

    @Query("SELECT DISTINCT category FROM bodhi_symptoms ORDER BY category ASC")
    fun observeSymptomCategories(): Flow<List<String>>

    @Query(
        """
        SELECT specialty, COUNT(*) AS count
        FROM bodhi_conditions
        WHERE specialty != ''
          AND (:triageLevel IS NULL OR :triageLevel = '' OR triage_level = :triageLevel)
        GROUP BY specialty
        ORDER BY count DESC, specialty ASC
        """
    )
    fun observeConditionSpecialtyCounts(triageLevel: String?): Flow<List<SpecialtyCountTuple>>

    data class SpecialtyCountTuple(
        val specialty: String,
        val count: Int
    )

    @Query(
        """
        SELECT s.* FROM bodhi_symptoms s
        WHERE (:category IS NULL OR s.category = :category)
          AND (
              :normalizedQuery = ''
              OR s.normalized_name LIKE '%' || :normalizedQuery || '%'
              OR s.name LIKE '%' || :rawQuery || '%'
              OR s.variants_csv LIKE '%' || :normalizedQuery || '%'
          )
        ORDER BY
            CASE
                WHEN :normalizedQuery != '' AND s.normalized_name = :normalizedQuery THEN 0
                WHEN :normalizedQuery != '' AND s.normalized_name LIKE :normalizedQuery || '%' THEN 1
                ELSE 2
            END,
            CASE
                WHEN s.normalized_name IN (
                    'fever', 'cough', 'sore throat', 'headache', 'runny nose',
                    'nasal congestion', 'abdominal pain', 'nausea', 'vomit',
                    'diarrhea', 'breathlessness', 'chest pain', 'burning micturition',
                    'dysuria', 'back pain', 'joint pain', 'skin rash', 'fatigue'
                ) THEN 0
                WHEN s.normalized_name IN (
                    'generalized aches and pains', 'body ache', 'malaise', 'chill',
                    'dizziness', 'vertigo', 'sneezing', 'wheezing', 'throat pain',
                    'ear pain', 'heartburn', 'epigastric pain', 'acid regurgitation',
                    'constipation', 'indigestion', 'abdominal bloating', 'loss of appetite',
                    'low back pain', 'neck pain', 'muscle pain', 'knee pain',
                    'shoulder pain', 'joint swelling', 'itching', 'red eye',
                    'pain in eye', 'itching of eye', 'eye discharge', 'toothache',
                    'mouth ulcer', 'palpitations', 'high blood pressure', 'edema of foot',
                    'edema', 'urinary frequency', 'increased frequency of urination',
                    'flank pain', 'vaginal discharge', 'irregular periods', 'dysmenorrhea',
                    'anxiety', 'excessive sweating', 'night sweats', 'excessive thirst',
                    'polyuria', 'dehydration', 'paresthesia', 'numbness', 'ear discharge',
                    'bleeding from nose', 'hoarse', 'postnasal drip', 'productive cough',
                    'dry cough', 'shortness of breath', 'nausea vomiting', 'watery diarrhea',
                    'abdominal cramps', 'elevated blood pressure', 'chest discomfort'
                ) THEN 1
                ELSE 2
            END ASC,
            s.condition_count DESC,
            s.name ASC
        LIMIT :limit
        """
    )
    fun observeSymptoms(
        rawQuery: String,
        normalizedQuery: String,
        category: String?,
        limit: Int
    ): Flow<List<BodhiSymptomEntity>>

    /**
     * Stage 1 -> Stage 2:
     * Ranks differential diagnoses from BODHI-S using precomputed `symptom_count` and
     * `subtype_count` instead of joining `x_all` or running per-row correlated subqueries.
     */
    @Query(
        """
        SELECT
            c.id AS condition_id,
            c.name AS name,
            c.specialty AS specialty,
            c.clinical_summary AS clinical_summary,
            c.red_flags AS red_flags,
            COUNT(DISTINCT x.symptom_id) AS matched_symptom_count,
            CASE WHEN c.symptom_count > 0 THEN c.symptom_count ELSE COUNT(DISTINCT x.symptom_id) END AS total_symptom_count,
            COALESCE(SUM(x.weight), 0.0) AS relevance_score,
            GROUP_CONCAT(DISTINCT s.name) AS matched_symptom_names,
            c.triage_level AS triage_level,
            c.acuity_type AS acuity_type,
            c.secondary_specialties AS secondary_specialties,
            c.condition_synonyms AS condition_synonyms,
            c.parent_condition_norm AS parent_condition_norm,
            c.loinc_labs_csv AS loinc_labs_csv,
            c.subtype_count AS subtype_count
        FROM bodhi_conditions c
        INNER JOIN bodhi_symptom_condition_xref x
            ON x.condition_id = c.id AND x.symptom_id IN (:symptomIds)
        INNER JOIN bodhi_symptoms s
            ON s.id = x.symptom_id
        WHERE c.parent_condition_norm = ''
        GROUP BY c.id
        HAVING (:minMatchedCount <= 1 OR COUNT(DISTINCT x.symptom_id) >= :minMatchedCount)
        ORDER BY
            matched_symptom_count DESC,
            relevance_score DESC,
            c.name ASC
        LIMIT 30
        """
    )
    fun observeConditionsForSymptoms(
        symptomIds: List<Long>,
        minMatchedCount: Int
    ): Flow<List<ConditionMatchTuple>>

    /**
     * FTS4-powered Diagnosis-First search (`BODHI-M`) using precomputed count columns.
     */
    @Query(
        """
        SELECT
            c.id AS condition_id,
            c.name AS name,
            c.specialty AS specialty,
            c.clinical_summary AS clinical_summary,
            c.red_flags AS red_flags,
            c.generic_count AS matched_symptom_count,
            c.symptom_count AS total_symptom_count,
            10.0 AS relevance_score,
            NULL AS matched_symptom_names,
            c.triage_level AS triage_level,
            c.acuity_type AS acuity_type,
            c.secondary_specialties AS secondary_specialties,
            c.condition_synonyms AS condition_synonyms,
            c.parent_condition_norm AS parent_condition_norm,
            c.loinc_labs_csv AS loinc_labs_csv,
            c.subtype_count AS subtype_count
        FROM bodhi_conditions c
        INNER JOIN bodhi_conditions_fts f ON c.id = f.rowid
        WHERE bodhi_conditions_fts MATCH :ftsQuery
          AND (:specialty IS NULL OR :specialty = '' OR c.specialty = :specialty)
          AND (:triageLevel IS NULL OR :triageLevel = '' OR c.triage_level = :triageLevel)
        ORDER BY
            CASE
                WHEN c.normalized_name = :normalizedQuery THEN 0
                WHEN c.normalized_name LIKE :normalizedQuery || '%' THEN 1
                WHEN c.condition_synonyms LIKE '%' || :rawQuery || '%' THEN 2
                WHEN c.parent_condition_norm = '' THEN 3
                ELSE 4
            END,
            c.subtype_count DESC,
            c.name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeConditionsByDiagnosisFts(
        ftsQuery: String,
        rawQuery: String,
        normalizedQuery: String,
        specialty: String?,
        triageLevel: String?,
        limit: Int
    ): Flow<List<ConditionMatchTuple>>

    /**
     * Diagnosis-First browse / fallback query using denormalized counts (zero correlated subqueries).
     */
    @Query(
        """
        SELECT
            c.id AS condition_id,
            c.name AS name,
            c.specialty AS specialty,
            c.clinical_summary AS clinical_summary,
            c.red_flags AS red_flags,
            c.generic_count AS matched_symptom_count,
            c.symptom_count AS total_symptom_count,
            10.0 AS relevance_score,
            NULL AS matched_symptom_names,
            c.triage_level AS triage_level,
            c.acuity_type AS acuity_type,
            c.secondary_specialties AS secondary_specialties,
            c.condition_synonyms AS condition_synonyms,
            c.parent_condition_norm AS parent_condition_norm,
            c.loinc_labs_csv AS loinc_labs_csv,
            c.subtype_count AS subtype_count
        FROM bodhi_conditions c
        WHERE (:specialty IS NULL OR :specialty = '' OR c.specialty = :specialty)
          AND (:triageLevel IS NULL OR :triageLevel = '' OR c.triage_level = :triageLevel)
          AND (
              :rawQuery = ''
              OR c.name LIKE '%' || :rawQuery || '%'
              OR c.normalized_name LIKE '%' || :normalizedQuery || '%'
              OR c.condition_synonyms LIKE '%' || :rawQuery || '%'
              OR c.clinical_summary LIKE '%' || :rawQuery || '%'
              OR c.specialty LIKE '%' || :rawQuery || '%'
          )
        ORDER BY
            CASE
                WHEN :rawQuery = '' THEN 0
                WHEN :normalizedQuery != '' AND c.normalized_name = :normalizedQuery THEN 0
                WHEN :normalizedQuery != '' AND c.normalized_name LIKE :normalizedQuery || '%' THEN 1
                WHEN :rawQuery != '' AND c.condition_synonyms LIKE '%' || :rawQuery || '%' THEN 2
                WHEN c.parent_condition_norm = '' THEN 3
                ELSE 4
            END,
            CASE WHEN :rawQuery = '' THEN 0 ELSE c.subtype_count END DESC,
            c.name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeConditionsByDiagnosis(
        rawQuery: String,
        normalizedQuery: String,
        specialty: String?,
        triageLevel: String?,
        limit: Int
    ): Flow<List<ConditionMatchTuple>>

    @Query(
        """
        SELECT
            c.id AS condition_id,
            c.name AS name,
            c.specialty AS specialty,
            c.clinical_summary AS clinical_summary,
            c.red_flags AS red_flags,
            c.generic_count AS matched_symptom_count,
            c.symptom_count AS total_symptom_count,
            10.0 AS relevance_score,
            NULL AS matched_symptom_names,
            c.triage_level AS triage_level,
            c.acuity_type AS acuity_type,
            c.secondary_specialties AS secondary_specialties,
            c.condition_synonyms AS condition_synonyms,
            c.parent_condition_norm AS parent_condition_norm,
            c.loinc_labs_csv AS loinc_labs_csv,
            c.subtype_count AS subtype_count
        FROM bodhi_conditions c
        WHERE c.id = :conditionId
        LIMIT 1
        """
    )
    suspend fun getConditionMatchById(conditionId: Long): ConditionMatchTuple?

    @Query(
        """
        SELECT
            c.id AS condition_id,
            c.name AS name,
            c.specialty AS specialty,
            c.clinical_summary AS clinical_summary,
            c.red_flags AS red_flags,
            c.generic_count AS matched_symptom_count,
            c.symptom_count AS total_symptom_count,
            10.0 AS relevance_score,
            NULL AS matched_symptom_names,
            c.triage_level AS triage_level,
            c.acuity_type AS acuity_type,
            c.secondary_specialties AS secondary_specialties,
            c.condition_synonyms AS condition_synonyms,
            c.parent_condition_norm AS parent_condition_norm,
            c.loinc_labs_csv AS loinc_labs_csv,
            c.subtype_count AS subtype_count
        FROM bodhi_conditions c
        WHERE c.normalized_name = :normalizedQuery
           OR c.name LIKE '%' || :rawQuery || '%'
           OR c.condition_synonyms LIKE '%' || :rawQuery || '%'
        ORDER BY
            CASE
                WHEN c.normalized_name = :normalizedQuery THEN 0
                WHEN c.name = :rawQuery THEN 1
                WHEN c.normalized_name LIKE :normalizedQuery || '%' THEN 2
                WHEN c.parent_condition_norm = '' THEN 3
                ELSE 4
            END,
            LENGTH(c.name) ASC
        LIMIT 1
        """
    )
    suspend fun findBestConditionMatch(rawQuery: String, normalizedQuery: String): ConditionMatchTuple?

    @Query(
        """
        SELECT parent.id
        FROM bodhi_conditions child
        INNER JOIN bodhi_conditions parent ON parent.normalized_name = child.parent_condition_norm
        WHERE child.id = :conditionId AND child.parent_condition_norm != ''
        LIMIT 1
        """
    )
    suspend fun getParentConditionId(conditionId: Long): Long?

    @Query(
        """
        SELECT DISTINCT g.*
        FROM bodhi_condition_generics g
        WHERE g.condition_id = :conditionId
        """
    )
    suspend fun getGenericsSnapshotForCondition(conditionId: Long): List<BodhiConditionGenericEntity>

    @Query("SELECT indian_salt_term FROM synonym_bridge WHERE clinical_term = :clinicalTerm")
    suspend fun getBridgedIndianSalts(clinicalTerm: String): List<String>

    @Query(
        """
        SELECT
            c.id AS condition_id,
            c.name AS name,
            c.specialty AS specialty,
            c.clinical_summary AS clinical_summary,
            c.red_flags AS red_flags,
            c.generic_count AS matched_symptom_count,
            c.symptom_count AS total_symptom_count,
            10.0 AS relevance_score,
            NULL AS matched_symptom_names,
            c.triage_level AS triage_level,
            c.acuity_type AS acuity_type,
            c.secondary_specialties AS secondary_specialties,
            c.condition_synonyms AS condition_synonyms,
            c.parent_condition_norm AS parent_condition_norm,
            c.loinc_labs_csv AS loinc_labs_csv,
            c.subtype_count AS subtype_count
        FROM bodhi_conditions c
        INNER JOIN bodhi_conditions target ON target.id = :conditionId
        WHERE (
            (target.parent_condition_norm = '' AND (c.normalized_name = target.normalized_name OR c.parent_condition_norm = target.normalized_name))
            OR
            (target.parent_condition_norm != '' AND (c.normalized_name = target.parent_condition_norm OR c.parent_condition_norm = target.parent_condition_norm))
        )
        ORDER BY
            CASE WHEN c.parent_condition_norm = '' THEN 0 ELSE 1 END,
            c.name ASC
        """
    )
    fun observeConditionSubtypes(conditionId: Long): Flow<List<ConditionMatchTuple>>

    @Query(
        """
        SELECT DISTINCT
            c.id AS condition_id,
            c.name AS condition_name,
            c.specialty AS specialty,
            c.triage_level AS triage_level,
            g.generic_name AS generic_name,
            g.therapy_line AS therapy_line,
            g.therapeutic_class AS therapeutic_class,
            g.dosage_note AS dosage_note,
            c.loinc_labs_csv AS loinc_labs_csv
        FROM bodhi_condition_generics g
        INNER JOIN bodhi_conditions c ON c.id = g.condition_id
        LEFT JOIN synonym_bridge sb ON sb.clinical_term = g.normalized_generic
        WHERE g.normalized_generic IN (:saltTerms)
           OR sb.indian_salt_term IN (:saltTerms)
           OR (:primarySalt != '' AND g.normalized_generic LIKE '%' || :primarySalt || '%')
        ORDER BY
            CASE
                WHEN g.therapy_line LIKE 'First%' THEN 0
                WHEN g.therapy_line LIKE 'Alternative%' THEN 1
                WHEN g.therapy_line LIKE 'Second%' THEN 2
                ELSE 3
            END,
            c.name ASC
        LIMIT 24
        """
    )
    fun observeClinicalIndicationsForSalts(
        saltTerms: List<String>,
        primarySalt: String
    ): Flow<List<DrugIndicationTuple>>

    @Query(
        """
        SELECT
            x.condition_id AS condition_id,
            x.symptom_id AS symptom_id,
            s.name AS symptom_name,
            s.category AS symptom_category,
            x.weight AS weight,
            x.sensitivity_weight AS sensitivity_weight,
            x.specificity_weight AS specificity_weight,
            x.is_strong_predictor AS is_strong_predictor,
            x.variant_modifiers_csv AS variant_modifiers_csv
        FROM bodhi_symptom_condition_xref x
        INNER JOIN bodhi_symptoms s ON s.id = x.symptom_id
        WHERE x.condition_id IN (:conditionIds)
        ORDER BY x.condition_id ASC, x.specificity_weight DESC, x.weight DESC
        """
    )
    suspend fun getSymptomEvidenceForConditions(
        conditionIds: List<Long>
    ): List<ConditionSymptomEvidenceTuple>

    @Query(
        """
        SELECT
            g.id AS id,
            g.condition_id AS condition_id,
            g.generic_name AS generic_name,
            g.normalized_generic AS normalized_generic,
            g.therapy_line AS therapy_line,
            g.dosage_note AS dosage_note,
            g.therapeutic_class AS therapeutic_class,
            GROUP_CONCAT(sb.indian_salt_term, ',') AS bridged_terms_csv
        FROM bodhi_condition_generics g
        LEFT JOIN synonym_bridge sb
            ON sb.clinical_term = g.normalized_generic
        WHERE g.condition_id = :conditionId
        GROUP BY g.id
        ORDER BY
            CASE
                WHEN g.therapy_line LIKE 'First%' THEN 0
                WHEN g.therapy_line LIKE 'Alternative%' THEN 1
                WHEN g.therapy_line LIKE 'Second%' THEN 2
                WHEN g.therapy_line LIKE 'Adjunct%' THEN 3
                ELSE 4
            END,
            g.generic_name ASC
        """
    )
    fun observeGenericsForCondition(conditionId: Long): Flow<List<ConditionGenericWithSynonymRow>>

    /**
     * Indexed FTS4 single-salt brand resolution (replaces 246k-row `LIKE '%salt%'` full table scans).
     */
    @Query(
        """
        SELECT d.*
        FROM drugs d
        INNER JOIN drugs_fts f ON d.id = f.rowid
        WHERE drugs_fts MATCH :ftsQuery
          AND (:activeOnly = 0 OR d.is_discontinued = 0)
        ORDER BY
            d.is_discontinued ASC,
            CASE
                WHEN d.composition_norm = :normalizedSaltTerm THEN 0
                WHEN d.composition_norm LIKE :normalizedSaltTerm || ' %' THEN 1
                ELSE 2
            END,
            CASE WHEN d.price_inr IS NULL THEN 1 ELSE 0 END,
            d.price_inr ASC,
            d.name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun findBrandsByFtsSalt(
        ftsQuery: String,
        normalizedSaltTerm: String,
        activeOnly: Boolean,
        limit: Int
    ): List<DrugEntity>

    /**
     * Indexed FTS4 dual-salt combination brand resolution (replaces 246k-row dual `LIKE` scans).
     */
    @Query(
        """
        SELECT d.*
        FROM drugs d
        INNER JOIN drugs_fts f ON d.id = f.rowid
        WHERE drugs_fts MATCH :ftsQuery
          AND (:activeOnly = 0 OR d.is_discontinued = 0)
        ORDER BY
            d.is_discontinued ASC,
            CASE WHEN d.price_inr IS NULL THEN 1 ELSE 0 END,
            d.price_inr ASC,
            d.name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun findBrandsByFtsDualSalt(
        ftsQuery: String,
        activeOnly: Boolean,
        limit: Int
    ): List<DrugEntity>

    @Query(
        """
        SELECT * FROM drugs
        WHERE (:activeOnly = 0 OR is_discontinued = 0)
          AND composition_norm LIKE '%' || :normalizedSaltTerm || '%'
        ORDER BY
            is_discontinued ASC,
            CASE
                WHEN composition_norm = :normalizedSaltTerm THEN 0
                WHEN composition_norm LIKE :normalizedSaltTerm || ' %' THEN 1
                ELSE 2
            END,
            CASE WHEN price_inr IS NULL THEN 1 ELSE 0 END,
            price_inr ASC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun findBrandsBySaltSubstring(
        normalizedSaltTerm: String,
        activeOnly: Boolean,
        limit: Int
    ): List<DrugEntity>

    @Query(
        """
        SELECT * FROM drugs
        WHERE (:activeOnly = 0 OR is_discontinued = 0)
          AND composition_norm LIKE '%' || :firstSalt || '%'
          AND composition_norm LIKE '%' || :secondSalt || '%'
        ORDER BY
            is_discontinued ASC,
            CASE WHEN price_inr IS NULL THEN 1 ELSE 0 END,
            price_inr ASC,
            name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun findBrandsByDualSaltSubstring(
        firstSalt: String,
        secondSalt: String,
        activeOnly: Boolean,
        limit: Int
    ): List<DrugEntity>

    @Query("SELECT id FROM bodhi_symptoms WHERE normalized_name = :normalizedName LIMIT 1")
    suspend fun findSymptomIdByNormalizedName(normalizedName: String): Long?

    @Query("SELECT id, normalized_name FROM bodhi_symptoms")
    suspend fun getAllSymptomIdPairs(): List<NormIdTuple>

    @Query("SELECT id FROM bodhi_conditions WHERE normalized_name = :normalizedName LIMIT 1")
    suspend fun findConditionIdByNormalizedName(normalizedName: String): Long?

    @Query("SELECT id, normalized_name FROM bodhi_conditions")
    suspend fun getAllConditionIdPairs(): List<NormIdTuple>

    data class NormIdTuple(
        val id: Long,
        val normalized_name: String
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSymptomIgnore(entity: BodhiSymptomEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSymptomsIgnore(entities: List<BodhiSymptomEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConditionIgnore(entity: BodhiConditionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConditionsIgnore(entities: List<BodhiConditionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSymptomConditionCrossRefs(refs: List<BodhiSymptomConditionCrossRef>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConditionGenerics(generics: List<BodhiConditionGenericEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSynonymBridges(bridges: List<SynonymBridgeEntity>)

    @Query(
        """
        UPDATE bodhi_symptoms
        SET condition_count = (
            SELECT COUNT(*) FROM bodhi_symptom_condition_xref x WHERE x.symptom_id = bodhi_symptoms.id
        )
        """
    )
    suspend fun refreshSymptomConditionCounts()

    @Query(
        """
        UPDATE bodhi_conditions
        SET symptom_count = (
                SELECT COUNT(*) FROM bodhi_symptom_condition_xref x WHERE x.condition_id = bodhi_conditions.id
            ),
            generic_count = (
                SELECT COUNT(*) FROM bodhi_condition_generics g WHERE g.condition_id = bodhi_conditions.id
            ),
            subtype_count = (
                SELECT COUNT(*) FROM bodhi_conditions sub WHERE sub.parent_condition_norm = bodhi_conditions.normalized_name
            )
        """
    )
    suspend fun refreshConditionCounts()

    @Query("DELETE FROM bodhi_symptom_condition_xref")
    suspend fun clearSymptomConditionCrossRefs()

    @Query("DELETE FROM bodhi_condition_generics")
    suspend fun clearConditionGenerics()

    @Query("DELETE FROM bodhi_symptoms")
    suspend fun clearSymptoms()

    @Query("DELETE FROM bodhi_conditions")
    suspend fun clearConditions()

    @Query("DELETE FROM synonym_bridge")
    suspend fun clearSynonymBridge()

    @Transaction
    suspend fun clearAllClinicalTables() {
        clearSymptomConditionCrossRefs()
        clearConditionGenerics()
        clearSymptoms()
        clearConditions()
        clearSynonymBridge()
    }
}
