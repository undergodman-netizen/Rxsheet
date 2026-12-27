package com.example.domain.repository

import com.example.domain.clinical.ConditionSymptomEvidence
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.BodhiDatasetType
import com.example.domain.model.BodhiImportProgress
import com.example.domain.model.BodhiSymptom
import com.example.domain.model.ClinicalGraphStats
import com.example.domain.model.Drug
import com.example.domain.model.DrugClinicalIndication
import com.example.domain.model.GenericBrandResolution
import com.example.domain.model.SpecialtyConditionCount
import com.example.domain.model.SuggestedGeneric
import java.io.InputStream
import kotlinx.coroutines.flow.Flow

/**
 * Contract for the BODHI-S -> BODHI-M -> Synonym Bridge -> Indian Market Brands
 * bidirectional clinical knowledge engine.
 */
interface ClinicalLookupRepository {

    /**
     * Ensures the curated BODHI clinical knowledge graph & synonym bridge are seeded
     * on first app launch or upgraded when the bundled pack version increases.
     */
    suspend fun ensureClinicalGraphSeeded()

    /**
     * Observes live counts for symptoms, conditions, generic mappings, and synonym bridges.
     */
    fun observeGraphStats(): Flow<ClinicalGraphStats>

    /**
     * Observes distinct symptom categories for quick filtering pills.
     */
    fun observeSymptomCategories(): Flow<List<String>>

    /**
     * Observes distinct diagnosis specialties paired with their live condition counts,
     * optionally scoped to a [triageLevel] filter.
     */
    fun observeConditionSpecialtyCounts(
        triageLevel: String? = null
    ): Flow<List<SpecialtyConditionCount>>

    /**
     * Searches or lists BODHI-S symptoms filtered by [query] and optional [category].
     */
    fun searchSymptoms(
        query: String,
        category: String? = null,
        limit: Int = 60
    ): Flow<List<BodhiSymptom>>

    /**
     * Stage 1 -> Stage 2:
     * Observes ranked differential conditions matching the selected [symptomIds].
     *
     * @param requireAllSymptoms If true, only conditions linked to ALL selected symptoms are returned.
     */
    fun observeConditionsForSymptoms(
        symptomIds: List<Long>,
        requireAllSymptoms: Boolean = false
    ): Flow<List<BodhiConditionMatch>>

    /**
     * Diagnosis-First Mode (`BODHI-M`):
     * Searches or lists BODHI conditions by diagnosis name, condition synonyms (`nodes_concept`),
     * clinical summary, or specialty, with optional [specialty] and [triageLevel] filtering.
     */
    fun searchConditionsByDiagnosis(
        query: String,
        specialty: String? = null,
        triageLevel: String? = null,
        limit: Int = 1000
    ): Flow<List<BodhiConditionMatch>>

    /**
     * Looks up a single [BodhiConditionMatch] by its [conditionId] (used when jumping from
     * a Drug Monograph's BODHI Clinical Indication card straight into Stage 3 Treatment Selection).
     */
    suspend fun getConditionById(conditionId: Long): BodhiConditionMatch?

    /**
     * SNOMED `CHILD_OF` Subtype Hierarchy:
     * Observes the parent condition + all sibling/child SNOMED subtypes for [conditionId]
     * so clinicians can refine a broad diagnosis into a specific clinical subtype inside Stage 3.
     */
    fun observeSubtypesForCondition(conditionId: Long): Flow<List<BodhiConditionMatch>>

    /**
     * Reverse Drug-First Lookup (`250k Indian Brands -> BODHI-M`):
     * Resolves a drug's active generic composition through `synonym_bridge` into `BODHI-M`
     * to return all linked clinical indications, therapy lines, dosage notes, and LOINC labs.
     */
    fun observeClinicalIndicationsForDrug(drug: Drug): Flow<List<DrugClinicalIndication>>

    /**
     * Fetches the full symptom-to-condition evidence map (including bilateral sensitivity/specificity
     * weights, strong predictors, and variant modifiers) for the given [conditionIds].
     */
    suspend fun getSymptomEvidenceForConditions(
        conditionIds: List<Long>
    ): Map<Long, List<ConditionSymptomEvidence>>

    /**
     * Stage 2 -> Stage 3:
     * Observes recommended generic molecules from BODHI-M for [conditionId], enriched
     * with their mapped `synonym_bridge` terms and `therapeuticClass`.
     */
    fun observeGenericsForCondition(conditionId: Long): Flow<List<SuggestedGeneric>>

    /**
     * Stage 3 -> Stage 4:
     * Resolves a BODHI-M [SuggestedGeneric] to actual Indian market brand records in `drugs`
     * using a 3-tier resolution strategy:
     * 1. `synonym_bridge` match
     * 2. Direct normalized composition match
     * 3. Token prefix / fuzzy salt fallback
     */
    fun observeBrandsForGeneric(
        generic: SuggestedGeneric,
        activeOnly: Boolean = true,
        limit: Int = 40
    ): Flow<GenericBrandResolution>

    /**
     * Resolves an arbitrary salt/generic name + search keys directly to Indian market brands
     * using the 4-tier [BodhiBrandResolver] cascade (for OPD protocol drugs & Jan Aushadhi cross-links).
     */
    suspend fun resolveBrandsForSalt(
        genericName: String,
        saltSearchKeys: List<String> = emptyList(),
        activeOnly: Boolean = true,
        limit: Int = 35
    ): GenericBrandResolution

    /**
     * Finds the closest matching [BodhiConditionMatch] for a diagnosis label, alias list,
     * or Jan Aushadhi indication string using exact normalized match first, then synonym/prefix match.
     */
    suspend fun findBestConditionMatch(
        diagnosisName: String,
        aliases: List<String> = emptyList()
    ): BodhiConditionMatch?

    /**
     * Streams and imports a user-selected BODHI CSV file into the local clinical knowledge graph.
     */
    fun importBodhiCsv(
        datasetType: BodhiDatasetType,
        inputStreamProvider: () -> InputStream,
        fileName: String
    ): Flow<BodhiImportProgress>

    /**
     * Reloads the full bundled offline BODHI-S & BODHI-M knowledge graph (`bodhi_clinical_pack.tsv`)
     * on demand, streaming progress states so the UI can show live import feedback.
     */
    fun reloadBundledBodhiPack(): Flow<BodhiImportProgress>

    /**
     * Resets the clinical knowledge graph back to the built-in curated BODHI pack.
     */
    suspend fun resetClinicalGraphToSeed()
}
