package com.example.data.repository

import android.content.Context
import android.os.SystemClock
import androidx.room.withTransaction
import com.example.data.local.PrebuiltDatabaseBootstrapper
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.ClinicalLookupDao
import com.example.data.local.dao.DrugDao
import com.example.data.local.entity.BodhiConditionEntity
import com.example.data.local.entity.BodhiConditionGenericEntity
import com.example.data.local.entity.BodhiSymptomConditionCrossRef
import com.example.data.local.entity.BodhiSymptomEntity
import com.example.data.local.entity.CatalogMetaEntity
import com.example.data.local.entity.SynonymBridgeEntity
import com.example.data.seed.BodhiSeedCatalog
import com.example.domain.bodhi.BodhiPackParser
import com.example.domain.csv.BodhiCsvParserCore
import com.example.domain.csv.BodhiMRowDraft
import com.example.domain.csv.BodhiSRowDraft
import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.model.BodhiDatasetType
import com.example.domain.model.BodhiImportProgress
import com.example.domain.text.DrugNormalizer
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Handles seeding, pack reloading, fallback catalog restoration, and streaming CSV imports
 * for the BODHI-S / BODHI-M clinical knowledge graph tables.
 */
internal class BodhiGraphSeeder(
    private val database: RxSheetDatabase,
    private val clinicalDao: ClinicalLookupDao,
    private val drugDao: DrugDao,
    private val bundledPackStreamProvider: () -> InputStream,
    private val context: Context? = null
) {
    private val seedMutex = Mutex()

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            val currentCount = clinicalDao.getSymptomCount()
            val installedVersion = drugDao.getBodhiPackVersion() ?: 0
            if (currentCount == 0 || installedVersion < BodhiPackParser.CURRENT_PACK_VERSION) {
                if (currentCount > 0) {
                    clinicalDao.clearAllClinicalTables()
                }
                seedFromBundledPackOrFallback()
            }
        }
    }

    suspend fun resetToSeed() {
        seedMutex.withLock {
            clinicalDao.clearAllClinicalTables()
            seedFromBundledPackOrFallback()
        }
    }

    fun reloadBundledPack(): Flow<BodhiImportProgress> = flow {
        val startMs = SystemClock.elapsedRealtime()
        val datasetType = BodhiDatasetType.SYMPTOM_CONDITION_LINKS
        emit(BodhiImportProgress.Running(datasetType, 0, 0, 0))

        try {
            val fastRestored = if (context != null) {
                seedMutex.withLock {
                    val restored = PrebuiltDatabaseBootstrapper.restoreBundledBodhiGraphFromPrebuilt(context, database)
                    if (restored) {
                        persistInstalledPackVersion(BodhiPackParser.CURRENT_PACK_VERSION)
                    }
                    restored
                }
            } else {
                false
            }
            if (fastRestored) {
                val symptomCount = clinicalDao.getSymptomCount()
                emit(
                    BodhiImportProgress.Completed(
                        datasetType = datasetType,
                        totalProcessedRows = symptomCount,
                        importedRecords = symptomCount,
                        skippedRows = 0,
                        durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                    )
                )
                return@flow
            }

            val pack = bundledPackStreamProvider().use { BodhiPackParser.parse(it) }
            val totalRecords = pack.symptoms.size + pack.conditions.size + pack.links.size +
                pack.generics.size + pack.synonyms.size

            emit(
                BodhiImportProgress.Running(
                    datasetType = datasetType,
                    processedRows = pack.symptoms.size + pack.conditions.size,
                    importedRecords = pack.symptoms.size + pack.conditions.size,
                    skippedRows = 0
                )
            )

            seedMutex.withLock {
                clinicalDao.clearAllClinicalTables()
                persistBundledPack(pack)
                persistInstalledPackVersion(BodhiPackParser.CURRENT_PACK_VERSION)
            }

            emit(
                BodhiImportProgress.Completed(
                    datasetType = datasetType,
                    totalProcessedRows = totalRecords,
                    importedRecords = totalRecords,
                    skippedRows = 0,
                    durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            seedMutex.withLock {
                clinicalDao.clearAllClinicalTables()
                seedFallbackCatalogInternal()
            }
            val fallbackTotal = BodhiSeedCatalog.conditionSpecs.size +
                BodhiSeedCatalog.conditionSpecs.sumOf { it.symptoms.size + it.generics.size }
            emit(
                BodhiImportProgress.Completed(
                    datasetType = datasetType,
                    totalProcessedRows = fallbackTotal,
                    importedRecords = fallbackTotal,
                    skippedRows = 0,
                    durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    fun importCsv(
        datasetType: BodhiDatasetType,
        inputStreamProvider: () -> InputStream,
        fileName: String
    ): Flow<BodhiImportProgress> = flow {
        val startMs = SystemClock.elapsedRealtime()
        emit(BodhiImportProgress.Running(datasetType, 0, 0, 0))

        try {
            var processed = 0
            var imported = 0
            var skipped = 0

            inputStreamProvider().use { stream ->
                val reader = BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 32 * 1024)
                val headers = StreamingCsvParserCore.readNextRecord(reader) ?: emptyList()

                when (datasetType) {
                    BodhiDatasetType.SYMPTOM_CONDITION_LINKS -> {
                        val mapping = BodhiCsvParserCore.detectBodhiSHeaders(headers)
                        require(mapping.isValid) {
                            "Invalid BODHI-S headers in '$fileName'. Expected: ${datasetType.expectedHeadersHint}"
                        }
                        val stats = streamBatched(reader, 250, { BodhiCsvParserCore.parseBodhiSRow(it, mapping) }, ::persistSymptomConditionBatch) { p, i, s ->
                            emit(BodhiImportProgress.Running(datasetType, p, i, s))
                        }
                        processed = stats.processed; imported = stats.imported; skipped = stats.skipped
                    }

                    BodhiDatasetType.CONDITION_GENERIC_LINKS -> {
                        val mapping = BodhiCsvParserCore.detectBodhiMHeaders(headers)
                        require(mapping.isValid) {
                            "Invalid BODHI-M headers in '$fileName'. Expected: ${datasetType.expectedHeadersHint}"
                        }
                        val stats = streamBatched(reader, 250, { BodhiCsvParserCore.parseBodhiMRow(it, mapping) }, ::persistConditionGenericBatch) { p, i, s ->
                            emit(BodhiImportProgress.Running(datasetType, p, i, s))
                        }
                        processed = stats.processed; imported = stats.imported; skipped = stats.skipped
                    }

                    BodhiDatasetType.SYNONYM_BRIDGE -> {
                        val mapping = BodhiCsvParserCore.detectSynonymHeaders(headers)
                        require(mapping.isValid) {
                            "Invalid Synonym Bridge headers in '$fileName'. Expected: ${datasetType.expectedHeadersHint}"
                        }
                        val stats = streamBatched(
                            reader = reader,
                            batchSize = 400,
                            parser = { fields ->
                                BodhiCsvParserCore.parseSynonymRow(fields, mapping)?.let {
                                    SynonymBridgeEntity(it.internationalNorm, it.indianNorm)
                                }
                            },
                            persister = { clinicalDao.upsertSynonymBridges(it) }
                        ) { p, i, s ->
                            emit(BodhiImportProgress.Running(datasetType, p, i, s))
                        }
                        processed = stats.processed; imported = stats.imported; skipped = stats.skipped
                    }
                }
            }

            if (imported > 0 && datasetType != BodhiDatasetType.SYNONYM_BRIDGE) {
                refreshClinicalDenormalizedState()
            }

            val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
            if (imported == 0) {
                emit(BodhiImportProgress.Failed("No valid ${datasetType.displayTitle} rows found in '$fileName'. Expected headers: ${datasetType.expectedHeadersHint}"))
            } else {
                emit(BodhiImportProgress.Completed(datasetType, processed, imported, skipped, elapsed))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            emit(BodhiImportProgress.Failed(t.localizedMessage ?: "Failed to import '$fileName'."))
        }
    }.flowOn(Dispatchers.IO)

    private data class ImportStats(val processed: Int, val imported: Int, val skipped: Int)

    private suspend fun <T> streamBatched(
        reader: BufferedReader,
        batchSize: Int,
        parser: (List<String>) -> T?,
        persister: suspend (List<T>) -> Unit,
        onBatchFlushed: suspend (processed: Int, imported: Int, skipped: Int) -> Unit
    ): ImportStats {
        var processed = 0
        var imported = 0
        var skipped = 0
        val batch = ArrayList<T>(batchSize)
        var fields = StreamingCsvParserCore.readNextRecord(reader)
        while (fields != null) {
            processed++
            val row = parser(fields)
            if (row != null) {
                batch.add(row)
                imported++
                if (batch.size >= batchSize) {
                    persister(batch)
                    batch.clear()
                    onBatchFlushed(processed, imported, skipped)
                }
            } else {
                skipped++
            }
            fields = StreamingCsvParserCore.readNextRecord(reader)
        }
        if (batch.isNotEmpty()) {
            persister(batch)
            batch.clear()
        }
        return ImportStats(processed, imported, skipped)
    }

    private suspend fun seedFromBundledPackOrFallback() {
        val loadedFromAsset = try {
            val pack = bundledPackStreamProvider().use { BodhiPackParser.parse(it) }
            if (pack.symptoms.isNotEmpty() && pack.conditions.isNotEmpty()) {
                persistBundledPack(pack)
                persistInstalledPackVersion(BodhiPackParser.CURRENT_PACK_VERSION)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
        if (!loadedFromAsset) {
            seedFallbackCatalogInternal()
        }
    }

    private suspend fun persistBundledPack(pack: BodhiPackParser.BundledBodhiPack) {
        database.withTransaction {
            clinicalDao.insertSymptomsIgnore(
                pack.symptoms.map { BodhiSymptomEntity(name = it.name, normalizedName = it.normalizedName, category = it.category, variantsCsv = it.variantsCsv) }
            )
            clinicalDao.insertConditionsIgnore(
                pack.conditions.map {
                    BodhiConditionEntity(
                        name = it.name,
                        normalizedName = it.normalizedName,
                        specialty = it.specialty,
                        clinicalSummary = it.clinicalSummary,
                        redFlags = it.redFlags,
                        triageLevel = it.triageLevel,
                        acuityType = it.acuityType,
                        secondarySpecialtiesCsv = it.secondarySpecialtiesCsv,
                        conditionSynonymsCsv = it.conditionSynonymsCsv,
                        parentConditionNorm = it.parentConditionNorm,
                        loincLabsCsv = it.loincLabsCsv
                    )
                }
            )

            val symptomIdByNorm = clinicalDao.getAllSymptomIdPairs().associate { it.normalized_name to it.id }
            val conditionIdByNorm = clinicalDao.getAllConditionIdPairs().associate { it.normalized_name to it.id }

            pack.links.mapNotNull { link ->
                val sId = symptomIdByNorm[link.symptomNormalized] ?: return@mapNotNull null
                val cId = conditionIdByNorm[link.conditionNormalized] ?: return@mapNotNull null
                BodhiSymptomConditionCrossRef(
                    symptomId = sId,
                    conditionId = cId,
                    weight = link.weight,
                    sensitivityWeight = link.sensitivityWeight,
                    specificityWeight = link.specificityWeight,
                    isStrongPredictor = if (link.isStrongPredictor) 1 else 0,
                    variantModifiersCsv = link.variantModifiersCsv
                )
            }.chunked(800).forEach { clinicalDao.upsertSymptomConditionCrossRefs(it) }

            pack.generics.mapNotNull { g ->
                val cId = conditionIdByNorm[g.conditionNormalized] ?: return@mapNotNull null
                BodhiConditionGenericEntity(
                    conditionId = cId,
                    genericName = g.genericName,
                    normalizedGeneric = g.normalizedGeneric,
                    therapyLine = g.therapyLine,
                    dosageNote = g.dosageNote,
                    therapeuticClass = g.therapeuticClass
                )
            }.chunked(500).forEach { clinicalDao.upsertConditionGenerics(it) }

            val mergedSynonyms = (pack.synonyms.map { SynonymBridgeEntity(it.clinicalTerm, it.indianSaltTerm) } +
                BodhiSeedCatalog.synonymBridgePairs.map { (cTerm, sTerm) ->
                    SynonymBridgeEntity(DrugNormalizer.normalize(cTerm), DrugNormalizer.normalize(sTerm))
                }).distinctBy { "${it.clinicalTerm}->${it.indianSaltTerm}" }

            clinicalDao.upsertSynonymBridges(mergedSynonyms)
            clinicalDao.refreshSymptomConditionCounts()
            clinicalDao.refreshConditionCounts()
        }
        database.rebuildBodhiConditionsFts()
    }

    private suspend fun refreshClinicalDenormalizedState() {
        database.withTransaction {
            clinicalDao.refreshSymptomConditionCounts()
            clinicalDao.refreshConditionCounts()
        }
        database.rebuildBodhiConditionsFts()
    }

    private suspend fun persistSymptomConditionBatch(rows: List<BodhiSRowDraft>) {
        database.withTransaction {
            val crossRefs = rows.map { row ->
                val symptomId = getOrCreateSymptomId(row.symptomName, row.symptomNorm, row.symptomCategory)
                val conditionId = getOrCreateConditionId(row.conditionName, row.conditionNorm, row.specialty, row.clinicalSummary, row.redFlags.orEmpty())
                BodhiSymptomConditionCrossRef(symptomId, conditionId, row.weight, row.weight, row.weight)
            }
            clinicalDao.upsertSymptomConditionCrossRefs(crossRefs)
        }
    }

    private suspend fun persistConditionGenericBatch(rows: List<BodhiMRowDraft>) {
        database.withTransaction {
            val generics = rows.map { row ->
                val conditionId = getOrCreateConditionId(row.conditionName, row.conditionNorm, "General Medicine", "", "")
                BodhiConditionGenericEntity(
                    conditionId = conditionId,
                    genericName = row.genericName,
                    normalizedGeneric = row.genericNorm,
                    therapyLine = row.therapyLine,
                    dosageNote = row.dosageNote
                )
            }
            clinicalDao.upsertConditionGenerics(generics)
        }
    }

    private suspend fun getOrCreateSymptomId(name: String, normalizedName: String, category: String): Long {
        clinicalDao.findSymptomIdByNormalizedName(normalizedName)?.let { return it }
        val inserted = clinicalDao.insertSymptomIgnore(BodhiSymptomEntity(name = name, normalizedName = normalizedName, category = category))
        if (inserted != -1L) return inserted
        return clinicalDao.findSymptomIdByNormalizedName(normalizedName)
            ?: error("Unable to resolve symptom id for $normalizedName")
    }

    private suspend fun getOrCreateConditionId(
        name: String,
        normalizedName: String,
        specialty: String,
        clinicalSummary: String,
        redFlags: String
    ): Long {
        clinicalDao.findConditionIdByNormalizedName(normalizedName)?.let { return it }
        val inserted = clinicalDao.insertConditionIgnore(
            BodhiConditionEntity(
                name = name,
                normalizedName = normalizedName,
                specialty = specialty,
                clinicalSummary = clinicalSummary.ifEmpty { "Clinical presentation managed under $specialty." },
                redFlags = redFlags.ifEmpty { "Refer urgently if hemodynamic instability or severe systemic signs develop." }
            )
        )
        if (inserted != -1L) return inserted
        return clinicalDao.findConditionIdByNormalizedName(normalizedName)
            ?: error("Unable to resolve condition id for $normalizedName")
    }

    private suspend fun seedFallbackCatalogInternal() {
        database.withTransaction {
            val symptomIdMap = HashMap<String, Long>()
            for ((symptomName, category) in BodhiSeedCatalog.symptomCategories) {
                val norm = DrugNormalizer.normalize(symptomName)
                symptomIdMap[norm] = getOrCreateSymptomId(symptomName, norm, category)
            }

            val crossRefs = ArrayList<BodhiSymptomConditionCrossRef>()
            val generics = ArrayList<BodhiConditionGenericEntity>()

            for (spec in BodhiSeedCatalog.conditionSpecs) {
                val condId = getOrCreateConditionId(
                    name = spec.name,
                    normalizedName = DrugNormalizer.normalize(spec.name),
                    specialty = spec.specialty,
                    clinicalSummary = spec.summary,
                    redFlags = spec.redFlags.orEmpty()
                )
                for ((symptomName, weight) in spec.symptoms) {
                    val sNorm = DrugNormalizer.normalize(symptomName)
                    val sId = symptomIdMap.getOrPut(sNorm) {
                        getOrCreateSymptomId(symptomName, sNorm, BodhiSeedCatalog.symptomCategories[symptomName] ?: "General Clinical")
                    }
                    crossRefs.add(BodhiSymptomConditionCrossRef(sId, condId, weight, weight, weight))
                }
                for (g in spec.generics) {
                    generics.add(
                        BodhiConditionGenericEntity(
                            conditionId = condId,
                            genericName = g.genericName,
                            normalizedGeneric = DrugNormalizer.normalize(g.genericName),
                            therapyLine = g.therapyLine,
                            dosageNote = g.dosageNote
                        )
                    )
                }
            }

            clinicalDao.upsertSymptomConditionCrossRefs(crossRefs)
            clinicalDao.upsertConditionGenerics(generics)
            clinicalDao.upsertSynonymBridges(
                BodhiSeedCatalog.synonymBridgePairs.map { (cTerm, sTerm) ->
                    SynonymBridgeEntity(DrugNormalizer.normalize(cTerm), DrugNormalizer.normalize(sTerm))
                }
            )
            clinicalDao.refreshSymptomConditionCounts()
            clinicalDao.refreshConditionCounts()
        }
        database.rebuildBodhiConditionsFts()
    }

    private suspend fun persistInstalledPackVersion(version: Int) {
        val existingMeta = drugDao.getCatalogMetaSnapshot()
        if (existingMeta != null) {
            drugDao.updateBodhiPackVersion(version)
        } else {
            drugDao.upsertCatalogMeta(
                CatalogMetaEntity(
                    totalCount = 0,
                    activeCount = 0,
                    sourceName = RoomDrugRepository.SEED_SOURCE_NAME,
                    lastImportedAt = null,
                    isSeeded = true,
                    bundledVersion = 0,
                    isReady = false,
                    isCustomImport = false,
                    bodhiPackVersion = version
                )
            )
        }
    }
}
