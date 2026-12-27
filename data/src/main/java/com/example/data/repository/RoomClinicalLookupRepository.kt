package com.example.data.repository

import android.content.Context
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.ClinicalLookupDao
import com.example.data.local.dao.DrugDao
import com.example.data.local.entity.toDomain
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
import com.example.domain.repository.ClinicalLookupRepository
import com.example.domain.text.DrugNormalizer
import com.example.domain.text.GenericSaltNormalizer
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Lean, focused Room-backed [ClinicalLookupRepository] delegating 4-tier Indian brand resolution
 * to [BodhiBrandResolver] and dataset seeding/importing to [BodhiGraphSeeder].
 */
class RoomClinicalLookupRepository(
    private val context: Context? = null,
    private val database: RxSheetDatabase,
    private val clinicalDao: ClinicalLookupDao,
    private val drugDao: DrugDao = database.drugDao(),
    private val bundledPackStreamProvider: () -> InputStream = {
        requireNotNull(context) { "Context or bundledPackStreamProvider is required" }
            .assets.open(BUNDLED_BODHI_ASSET_NAME)
    }
) : ClinicalLookupRepository {

    companion object {
        const val BUNDLED_BODHI_ASSET_NAME = "bodhi_clinical_pack.tsv"
    }

    private val brandResolver = BodhiBrandResolver(clinicalDao)
    @Volatile
    private var lastBrandCacheKey: String? = null
    private val seeder by lazy {
        BodhiGraphSeeder(
            database = database,
            clinicalDao = clinicalDao,
            drugDao = drugDao,
            bundledPackStreamProvider = bundledPackStreamProvider,
            context = context
        )
    }

    override suspend fun ensureClinicalGraphSeeded() = withContext(Dispatchers.IO) {
        seeder.ensureSeeded()
    }

    override fun observeGraphStats(): Flow<ClinicalGraphStats> = combine(
        clinicalDao.observeSymptomCount(),
        clinicalDao.observeConditionCount(),
        clinicalDao.observeGenericMappingCount(),
        clinicalDao.observeSynonymBridgeCount()
    ) { symptoms, conditions, generics, synonyms ->
        ClinicalGraphStats(symptoms, conditions, generics, synonyms)
    }.distinctUntilChanged()

    override fun observeSymptomCategories(): Flow<List<String>> =
        clinicalDao.observeSymptomCategories().distinctUntilChanged()

    override fun observeConditionSpecialtyCounts(triageLevel: String?): Flow<List<SpecialtyConditionCount>> =
        clinicalDao.observeConditionSpecialtyCounts(triageLevel)
            .map { rows -> rows.map { SpecialtyConditionCount(it.specialty, it.count) } }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    override fun searchSymptoms(query: String, category: String?, limit: Int): Flow<List<BodhiSymptom>> {
        val raw = query.trim()
        return clinicalDao.observeSymptoms(raw, DrugNormalizer.normalize(raw), category, limit)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override fun observeConditionsForSymptoms(
        symptomIds: List<Long>,
        requireAllSymptoms: Boolean
    ): Flow<List<BodhiConditionMatch>> {
        if (symptomIds.isEmpty()) return flowOf(emptyList())
        val minMatched = if (requireAllSymptoms) symptomIds.size else 1
        return clinicalDao.observeConditionsForSymptoms(symptomIds, minMatched)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override fun searchConditionsByDiagnosis(
        query: String,
        specialty: String?,
        triageLevel: String?,
        limit: Int
    ): Flow<List<BodhiConditionMatch>> {
        val raw = query.trim()
        val normalized = DrugNormalizer.normalize(raw)
        if (raw.isNotEmpty()) {
            val tokens = DrugNormalizer.tokenizeQuery(raw)
            val ftsQuery = DrugNormalizer.buildFtsPrefixQuery(tokens)
            if (ftsQuery.isNotEmpty()) {
                return clinicalDao.observeConditionsByDiagnosisFts(
                    ftsQuery = ftsQuery,
                    rawQuery = raw,
                    normalizedQuery = normalized,
                    specialty = specialty,
                    triageLevel = triageLevel,
                    limit = limit
                )
                    .map { list -> list.map { it.toDomain() } }
                    .flowOn(Dispatchers.IO)
            }
        }
        return clinicalDao.observeConditionsByDiagnosis(raw, normalized, specialty, triageLevel, limit)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun getConditionById(conditionId: Long): BodhiConditionMatch? =
        withContext(Dispatchers.IO) {
            clinicalDao.getConditionMatchById(conditionId)?.toDomain()
        }

    override fun observeSubtypesForCondition(conditionId: Long): Flow<List<BodhiConditionMatch>> =
        clinicalDao.observeConditionSubtypes(conditionId)
            .map { list -> if (list.size > 1) list.map { it.toDomain() } else emptyList() }
            .flowOn(Dispatchers.IO)

    override fun observeClinicalIndicationsForDrug(drug: Drug): Flow<List<DrugClinicalIndication>> {
        val normalizedSalts = GenericSaltNormalizer.extractNormalizedSalts(drug.composition)
            .map { DrugNormalizer.normalize(it) }
            .filter { it.length >= 3 }
            .distinct()
        if (normalizedSalts.isEmpty()) return flowOf(emptyList())
        return clinicalDao.observeClinicalIndicationsForSalts(normalizedSalts, normalizedSalts.first())
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun getSymptomEvidenceForConditions(
        conditionIds: List<Long>
    ): Map<Long, List<ConditionSymptomEvidence>> = withContext(Dispatchers.IO) {
        if (conditionIds.isEmpty()) return@withContext emptyMap()
        clinicalDao.getSymptomEvidenceForConditions(conditionIds)
            .map { it.toDomain() }
            .groupBy { it.conditionId }
    }

    override fun observeGenericsForCondition(conditionId: Long): Flow<List<SuggestedGeneric>> =
        clinicalDao.observeGenericsForCondition(conditionId)
            .map { rows ->
                if (rows.isNotEmpty()) {
                    rows.map { it.toDomain() }
                } else {
                    val parentId = clinicalDao.getParentConditionId(conditionId)
                    if (parentId != null) {
                        clinicalDao.getGenericsSnapshotForCondition(parentId).map { entity ->
                            SuggestedGeneric(
                                id = entity.id,
                                conditionId = entity.conditionId,
                                genericName = entity.genericName,
                                normalizedGeneric = entity.normalizedGeneric,
                                therapyLine = entity.therapyLine,
                                dosageNote = entity.dosageNote,
                                synonymSearchTerms = (
                                    listOf(entity.normalizedGeneric) +
                                        clinicalDao.getBridgedIndianSalts(entity.normalizedGeneric)
                                    ).distinct(),
                                therapeuticClass = entity.therapeuticClass
                            )
                        }
                    } else {
                        emptyList()
                    }
                }
            }
            .flowOn(Dispatchers.IO)

    override fun observeBrandsForGeneric(
        generic: SuggestedGeneric,
        activeOnly: Boolean,
        limit: Int
    ): Flow<GenericBrandResolution> = combine(
        drugDao.observeCatalogMeta(),
        clinicalDao.observeSynonymBridgeCount()
    ) { meta, synonymCount ->
        val cacheKey = "${meta?.totalCount}:${meta?.lastImportedAt}:$synonymCount"
        if (lastBrandCacheKey != cacheKey) {
            lastBrandCacheKey = cacheKey
            brandResolver.clearCache()
        }
        brandResolver.resolve(generic, activeOnly, limit)
    }.flowOn(Dispatchers.IO)

    override suspend fun resolveBrandsForSalt(
        genericName: String,
        saltSearchKeys: List<String>,
        activeOnly: Boolean,
        limit: Int
    ): GenericBrandResolution = withContext(Dispatchers.IO) {
        val normGeneric = DrugNormalizer.normalize(genericName)
        val normalizedKeys = (listOf(normGeneric) + saltSearchKeys.map { DrugNormalizer.normalize(it) })
            .filter { it.isNotEmpty() }
            .distinct()
        val bridged = buildList {
            addAll(normalizedKeys)
            for (k in normalizedKeys) {
                addAll(clinicalDao.getBridgedIndianSalts(k))
            }
        }.distinct()

        val syntheticGeneric = SuggestedGeneric(
            id = -1L,
            conditionId = -1L,
            genericName = genericName,
            normalizedGeneric = normGeneric,
            therapyLine = "Protocol",
            dosageNote = "",
            synonymSearchTerms = bridged,
            therapeuticClass = ""
        )
        brandResolver.resolve(syntheticGeneric, activeOnly, limit)
    }

    override suspend fun findBestConditionMatch(
        diagnosisName: String,
        aliases: List<String>
    ): BodhiConditionMatch? = withContext(Dispatchers.IO) {
        val candidates = buildList {
            val primary = diagnosisName.trim()
            if (primary.isNotEmpty()) {
                add(primary)
                val stripped = primary.replace(Regex("\\s*\\([^)]*\\)"), "").trim()
                if (stripped.isNotEmpty() && !stripped.equals(primary, ignoreCase = true)) {
                    add(stripped)
                }
            }
            aliases.map { it.trim() }.filter { it.length >= 3 }.forEach { add(it) }
        }.distinct()

        for (candidate in candidates) {
            val norm = DrugNormalizer.normalize(candidate)
            if (norm.isNotEmpty()) {
                val exactId = clinicalDao.findConditionIdByNormalizedName(norm)
                if (exactId != null) {
                    clinicalDao.getConditionMatchById(exactId)?.let { return@withContext it.toDomain() }
                }
            }
        }

        for (candidate in candidates) {
            if (candidate.length < 3) continue
            val norm = DrugNormalizer.normalize(candidate)
            clinicalDao.findBestConditionMatch(candidate, norm)?.let { return@withContext it.toDomain() }
        }
        null
    }

    override fun importBodhiCsv(
        datasetType: BodhiDatasetType,
        inputStreamProvider: () -> InputStream,
        fileName: String
    ): Flow<BodhiImportProgress> = seeder.importCsv(datasetType, inputStreamProvider, fileName)

    override fun reloadBundledBodhiPack(): Flow<BodhiImportProgress> = seeder.reloadBundledPack()

    override suspend fun resetClinicalGraphToSeed() = withContext(Dispatchers.IO) {
        seeder.resetToSeed()
    }
}
