package com.example.data.repository

import android.os.SystemClock
import android.util.LruCache
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.DrugDao
import com.example.data.local.entity.CatalogMetaEntity
import com.example.data.local.entity.DrugDosageFormCode
import com.example.data.local.entity.toDomain
import com.example.data.seed.SeedDrugCatalog
import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.format.AlternativeEquivalence
import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.model.CatalogInitState
import com.example.domain.model.CatalogSummary
import com.example.domain.model.Drug
import com.example.domain.model.DrugSearchResult
import com.example.domain.model.ImportProgress
import com.example.domain.model.ImportStage
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.JanAushadhiRepository
import com.example.domain.repository.DrugSearchScope
import com.example.domain.search.CompositionFilterSpec
import com.example.domain.search.DosageFormFilterSpec
import com.example.domain.search.DrugFilterCriteria
import com.example.domain.search.DrugFilterPipeline
import com.example.domain.search.DrugSortSpec
import com.example.domain.search.SearchRankingEngine
import com.example.domain.text.DrugNormalizer
import java.io.File
import java.io.InputStream
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Room FTS4-backed [DrugRepository] handling bundled catalog initialization,
 * prefix/FTS/typo-tolerant search, SQL-pushdown filtering & sorting across 250k+ rows,
 * same-composition alternatives, and catalog telemetry.
 */
class RoomDrugRepository(
    private val database: RxSheetDatabase,
    private val drugDao: DrugDao,
    private val janAushadhiRepository: JanAushadhiRepository,
    private val bundledCatalogStreamProvider: (() -> InputStream)? = null,
    private val internalFilesDirProvider: (() -> File)? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher)
) : DrugRepository {

    private val seedMutex = Mutex()
    private val initState = MutableStateFlow<CatalogInitState>(CatalogInitState.Idle)
    @Volatile
    private var activeInitJob: Job? = null

    private val drugByIdCache = LruCache<Long, Drug>(256)
    private val alternativesCache = LruCache<String, List<Drug>>(128)
    private val searchCache = LruCache<String, DrugSearchResult>(64)

    fun invalidateCaches() {
        drugByIdCache.evictAll()
        alternativesCache.evictAll()
        searchCache.evictAll()
    }

    override fun observeCatalogInitState(): StateFlow<CatalogInitState> = initState.asStateFlow()

    override suspend fun ensureSeeded() {
        startOrGetInitJob(forceRetry = false).join()
    }

    override suspend fun retryBundledCatalogInit() {
        startOrGetInitJob(forceRetry = true).join()
    }

    private suspend fun startOrGetInitJob(forceRetry: Boolean): Job = seedMutex.withLock {
        val current = activeInitJob
        if (current != null && current.isActive) return@withLock current
        if (!forceRetry && initState.value is CatalogInitState.Ready) {
            return@withLock Job().apply { complete() }
        }
        appScope.launch { runBundledCatalogInit() }.also { activeInitJob = it }
    }

    private suspend fun runBundledCatalogInit() {
        initState.value = CatalogInitState.Checking
        val meta = drugDao.getCatalogMetaSnapshot()
        val count = drugDao.countAllDrugs()

        val hasValidCustomCatalog = meta != null &&
            meta.isReady &&
            !meta.isSeeded &&
            (meta.isCustomImport || (meta.bundledVersion == 0 && count > 1_000)) &&
            count > 0

        val hasCurrentBundledCatalog = meta != null &&
            meta.isReady &&
            !meta.isSeeded &&
            meta.bundledVersion >= StreamingCsvParserCore.BUNDLED_CATALOG_VERSION &&
            count > 0

        if (hasValidCustomCatalog || hasCurrentBundledCatalog) {
            JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
            val updatedMeta = drugDao.getCatalogMetaSnapshot()
            initState.value = CatalogInitState.Ready(
                totalCount = updatedMeta?.totalCount ?: meta.totalCount,
                sourceName = meta.sourceName
            )
            return
        }

        val assetOpener = bundledCatalogStreamProvider
        if (assetOpener == null) {
            ensureFallbackSeedPresent()
            JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
            val updated = drugDao.getCatalogMetaSnapshot()
            initState.value = CatalogInitState.Ready(
                totalCount = updated?.totalCount ?: drugDao.countAllDrugs(),
                sourceName = updated?.sourceName ?: SEED_SOURCE_NAME
            )
            return
        }

        if (!StorageSpaceGuard.hasEnoughStorage(internalFilesDirProvider?.invoke())) {
            ensureFallbackSeedPresent()
            JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
            initState.value = CatalogInitState.Failed(
                message = "Insufficient internal storage (<140 MB free) to index full 246k+ medicine database. Using compact starter catalog.",
                usingFallbackSeed = true
            )
            return
        }

        val startMs = SystemClock.elapsedRealtime()
        initState.value = CatalogInitState.Indexing(
            rowsImported = 0,
            expectedRows = StreamingCsvParserCore.BUNDLED_EXPECTED_ROWS,
            stage = ImportStage.INSPECTING_HEADERS,
            elapsedMs = 0L
        )

        val result = CsvCatalogLoader.streamIntoRoom(
            database = database,
            drugDao = drugDao,
            openStream = { assetOpener() to -1L },
            fileName = BUNDLED_SOURCE_NAME,
            sourceTag = Drug.SOURCE_BUNDLED_CATALOG,
            bundledVersion = StreamingCsvParserCore.BUNDLED_CATALOG_VERSION,
            isCustomImport = false,
            skipDiscontinued = true,
            startMs = startMs,
            onProgress = { progress ->
                if (progress is ImportProgress.Running) {
                    initState.value = CatalogInitState.Indexing(
                        rowsImported = progress.rowsImported,
                        expectedRows = StreamingCsvParserCore.BUNDLED_EXPECTED_ROWS,
                        stage = progress.stage,
                        elapsedMs = progress.elapsedMs
                    )
                }
            }
        )

        when (result) {
            is ImportProgress.Completed -> {
                JanAushadhiCatalogMerger.ensureMergedIntoRoom(database, drugDao, janAushadhiRepository)
                invalidateCaches()
                val updated = drugDao.getCatalogMetaSnapshot()
                initState.value = CatalogInitState.Ready(
                    totalCount = updated?.totalCount ?: result.rowsImported,
                    sourceName = BUNDLED_SOURCE_NAME
                )
            }
            is ImportProgress.Failed -> {
                ensureFallbackSeedPresent()
                invalidateCaches()
                initState.value = CatalogInitState.Failed(
                    message = result.message,
                    usingFallbackSeed = true
                )
            }
            else -> Unit
        }
    }

    private suspend fun ensureFallbackSeedPresent() {
        if (drugDao.countAllDrugs() == 0) {
            val seedEntities = SeedDrugCatalog.createSeedEntities()
            database.withTransaction {
                drugDao.insertDrugs(seedEntities)
                drugDao.upsertCatalogMeta(
                    CatalogMetaEntity(
                        totalCount = seedEntities.size,
                        activeCount = seedEntities.count { !it.isDiscontinued },
                        sourceName = SEED_SOURCE_NAME,
                        lastImportedAt = null,
                        isSeeded = true,
                        bundledVersion = 0,
                        isReady = true,
                        isCustomImport = false
                    )
                )
            }
        }
    }

    override suspend fun search(
        query: String,
        activeOnly: Boolean,
        recentsOnly: Boolean,
        limit: Int,
        scope: DrugSearchScope
    ): DrugSearchResult {
        return queryCatalog(
            query = query,
            activeOnly = activeOnly,
            recentsOnly = recentsOnly,
            scope = scope,
            criteria = DrugFilterCriteria(),
            limit = limit,
            offset = 0
        )
    }

    override suspend fun queryCatalog(
        query: String,
        activeOnly: Boolean,
        recentsOnly: Boolean,
        scope: DrugSearchScope,
        criteria: DrugFilterCriteria,
        limit: Int,
        offset: Int
    ): DrugSearchResult {
        val startMs = SystemClock.elapsedRealtime()
        val cacheKey = if (!recentsOnly) {
            buildSearchCacheKey(query, activeOnly, scope, criteria, limit, offset)
        } else {
            null
        }
        if (cacheKey != null) {
            searchCache.get(cacheKey)?.let { cached ->
                return cached.copy(queryLatencyMs = 1L)
            }
        }

        val tokens = DrugNormalizer.tokenizeQuery(query)

        // Path 1: Empty search query -> SQL-pushdown browse across full 250k+ database
        if (tokens.isEmpty()) {
            return browseCatalogSql(
                activeOnly = activeOnly,
                recentsOnly = recentsOnly,
                criteria = criteria,
                limit = limit,
                offset = offset,
                startMs = startMs
            ).also { result ->
                if (cacheKey != null && result.items.isNotEmpty()) {
                    searchCache.put(cacheKey, result)
                }
            }
        }

        // Path 2: Non-empty search query -> FTS4 + Prefix range with SQL-pushed filter predicates
        val activeFlag = if (activeOnly) 1 else 0
        val recentsFlag = if (recentsOnly) 1 else 0
        val ftsColumnPrefix = when (scope) {
            DrugSearchScope.ALL -> ""
            DrugSearchScope.SALT -> "composition:"
            DrugSearchScope.BRAND -> "name:"
            DrugSearchScope.MANUFACTURER -> "manufacturer_name:"
        }
        val ftsQuery = if (ftsColumnPrefix.isEmpty()) {
            DrugNormalizer.buildFtsPrefixQuery(tokens)
        } else {
            tokens.joinToString(" ") { token -> "${ftsColumnPrefix}${token}*" }
        }
        val normalizedQuery = DrugNormalizer.normalizeSearchText(query)
        val isCompactQuery = !criteria.hasActiveFilters && offset == 0 && limit <= 40
        val candidateCap = if (isCompactQuery) {
            max(limit * 3, COMPACT_CANDIDATE_CAP)
        } else {
            max(PRIMARY_CANDIDATE_CAP, (offset + limit) * 2).coerceAtMost(800)
        }

        val primaryCandidates = withContext(ioDispatcher) {
            val merged = LinkedHashMap<Long, Drug>(candidateCap)
            val prefixLimit = if (isCompactQuery) 60 else 100

            if (normalizedQuery.isNotEmpty() && (scope == DrugSearchScope.ALL || scope == DrugSearchScope.BRAND)) {
                queryPrefixSql(
                    column = "d.name_norm",
                    lowerBound = normalizedQuery,
                    upperBound = prefixUpperBound(normalizedQuery),
                    activeOnly = activeOnly,
                    recentsOnly = recentsOnly,
                    criteria = criteria,
                    limit = prefixLimit
                ).forEach { merged[it.id] = it }
            }

            if (normalizedQuery.isNotEmpty() && (scope == DrugSearchScope.ALL || scope == DrugSearchScope.SALT)) {
                queryPrefixSql(
                    column = "d.composition_norm",
                    lowerBound = normalizedQuery,
                    upperBound = prefixUpperBound(normalizedQuery),
                    activeOnly = activeOnly,
                    recentsOnly = recentsOnly,
                    criteria = criteria,
                    limit = prefixLimit
                ).forEach { merged.putIfAbsent(it.id, it) }
            }

            // Avoid expensive FTS4 wildcard posting-list scans on 1-char queries or when 2-char B-tree prefix already fills the page
            val skipHeavyFts = (tokens.size == 1 && normalizedQuery.length == 1) ||
                (tokens.size == 1 && normalizedQuery.length == 2 && merged.size >= max(limit, 35))

            if (ftsQuery.isNotEmpty() && !skipHeavyFts) {
                val ftsCap = if (merged.size >= limit && isCompactQuery) {
                    max(limit, 50)
                } else {
                    candidateCap
                }
                queryFtsSql(
                    ftsQuery = ftsQuery,
                    activeOnly = activeOnly,
                    recentsOnly = recentsOnly,
                    criteria = criteria,
                    limit = ftsCap
                ).forEach { merged.putIfAbsent(it.id, it) }
            }

            merged.values.toList()
        }

        if (primaryCandidates.isNotEmpty()) {
            val (page, totalMatched, hasMore) = withContext(computeDispatcher) {
                val ranked = SearchRankingEngine.rankFtsResults(
                    candidates = primaryCandidates,
                    rawQuery = query,
                    tokens = tokens
                )
                val filtered = DrugFilterPipeline.apply(ranked, criteria).displayedDrugs
                val slice = filtered.drop(offset).take(limit)
                val more = (offset + slice.size < filtered.size) ||
                    (primaryCandidates.size >= candidateCap && slice.size == limit)
                Triple(slice, max(filtered.size, offset + slice.size), more)
            }
            return DrugSearchResult(
                items = page,
                usedTypoFallback = false,
                queryLatencyMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L),
                matchedQuery = query.trim(),
                totalMatchingCount = totalMatched,
                hasMore = hasMore
            ).also { result ->
                if (cacheKey != null) searchCache.put(cacheKey, result)
            }
        }

        if (normalizedQuery.length < 3 || scope == DrugSearchScope.MANUFACTURER || offset > 0) {
            return DrugSearchResult(
                items = emptyList(),
                usedTypoFallback = false,
                queryLatencyMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L),
                matchedQuery = query.trim(),
                totalMatchingCount = 0,
                hasMore = false
            )
        }

        val typoCandidates = withContext(ioDispatcher) {
            collectBoundedTypoCandidates(tokens, activeFlag, recentsFlag)
        }

        val fuzzyRanked = withContext(computeDispatcher) {
            val preFiltered = DrugFilterPipeline.apply(
                typoCandidates,
                criteria.copy(sortOrder = DrugSortSpec.RELEVANCE)
            ).displayedDrugs
            val ranked = SearchRankingEngine.rankTypoCandidates(
                candidates = preFiltered,
                rawQuery = query,
                tokens = tokens,
                limit = minOf(limit, 30)
            )
            DrugFilterPipeline.apply(ranked, criteria).displayedDrugs
        }

        return DrugSearchResult(
            items = fuzzyRanked,
            usedTypoFallback = fuzzyRanked.isNotEmpty(),
            queryLatencyMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L),
            matchedQuery = query.trim(),
            totalMatchingCount = fuzzyRanked.size,
            hasMore = false
        )
    }

    private suspend fun browseCatalogSql(
        activeOnly: Boolean,
        recentsOnly: Boolean,
        criteria: DrugFilterCriteria,
        limit: Int,
        offset: Int,
        startMs: Long
    ): DrugSearchResult = withContext(ioDispatcher) {
        val args = ArrayList<Any>()
        val whereClause = buildSqlWherePredicates(
            activeOnly = activeOnly,
            recentsOnly = recentsOnly,
            criteria = criteria,
            args = args
        )
        val orderByClause = if (recentsOnly && criteria.sortOrder == DrugSortSpec.RELEVANCE) {
            "ORDER BY r.last_viewed_at DESC, d.id ASC"
        } else {
            buildSqlOrderByClause(criteria.sortOrder)
        }
        val joinClause = if (recentsOnly) {
            "INNER JOIN recent_drugs r ON d.id = r.drug_id"
        } else {
            "LEFT JOIN recent_drugs r ON d.id = r.drug_id"
        }

        // Indexed dosage_form_code and is_combination match exactly in SQLite, so only fetch extra rows
        // when manufacturer alias shortening requires Kotlin post-verification.
        val sqlFetchLimit = if (criteria.manufacturer == null) limit + 1 else limit + 30
        val selectArgs = ArrayList<Any>(args).apply {
            add(sqlFetchLimit)
            add(offset)
        }
        val selectSql = """
            SELECT d.*, r.last_viewed_at, r.view_count
            FROM drugs d
            $joinClause
            WHERE $whereClause
            $orderByClause
            LIMIT ? OFFSET ?
        """.trimIndent()

        val rawRows = drugDao.rawQueryDrugs(SimpleSQLiteQuery(selectSql, selectArgs.toTypedArray()))
            .map { it.toDomain() }

        val verified = if (criteria.manufacturer == null) {
            rawRows
        } else {
            val maker = criteria.manufacturer!!
            rawRows.filter { drug ->
                ClinicalDisplayFormatter.shortenManufacturer(drug.manufacturerName)
                    .equals(maker, ignoreCase = true) ||
                    drug.manufacturerName.contains(maker, ignoreCase = true)
            }
        }

        val page = verified.take(limit)
        val hasMore = verified.size > limit || rawRows.size >= sqlFetchLimit
        val estimatedTotal = if (!hasMore) {
            offset + page.size
        } else {
            offset + page.size + 1
        }

        DrugSearchResult(
            items = page,
            usedTypoFallback = false,
            queryLatencyMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L),
            matchedQuery = "",
            totalMatchingCount = estimatedTotal,
            hasMore = hasMore
        )
    }

    private suspend fun queryPrefixSql(
        column: String,
        lowerBound: String,
        upperBound: String,
        activeOnly: Boolean,
        recentsOnly: Boolean,
        criteria: DrugFilterCriteria,
        limit: Int
    ): List<Drug> {
        val args = ArrayList<Any>().apply {
            add(lowerBound)
            add(upperBound)
        }
        val filterWhere = buildSqlWherePredicates(
            activeOnly = activeOnly,
            recentsOnly = recentsOnly,
            criteria = criteria,
            args = args
        )
        args.add(limit)
        val sql = """
            SELECT d.*, r.last_viewed_at, r.view_count
            FROM drugs d
            LEFT JOIN recent_drugs r ON d.id = r.drug_id
            WHERE $column >= ? AND $column < ?
              AND $filterWhere
            LIMIT ?
        """.trimIndent()
        return drugDao.rawQueryDrugs(SimpleSQLiteQuery(sql, args.toTypedArray()))
            .map { it.toDomain() }
    }

    private suspend fun queryFtsSql(
        ftsQuery: String,
        activeOnly: Boolean,
        recentsOnly: Boolean,
        criteria: DrugFilterCriteria,
        limit: Int
    ): List<Drug> {
        val args = ArrayList<Any>().apply {
            add(ftsQuery)
        }
        val filterWhere = buildSqlWherePredicates(
            activeOnly = activeOnly,
            recentsOnly = recentsOnly,
            criteria = criteria,
            args = args
        )
        val orderBy = if (criteria.sortOrder != DrugSortSpec.RELEVANCE) {
            buildSqlOrderByClause(criteria.sortOrder)
        } else {
            ""
        }
        args.add(limit)
        val fromClause = if (!recentsOnly && criteria.sortOrder == DrugSortSpec.RELEVANCE) {
            "FROM drugs_fts f CROSS JOIN drugs d ON d.id = f.rowid"
        } else {
            "FROM drugs d INNER JOIN drugs_fts f ON d.id = f.rowid"
        }
        val sql = """
            SELECT d.*, r.last_viewed_at, r.view_count
            $fromClause
            LEFT JOIN recent_drugs r ON d.id = r.drug_id
            WHERE drugs_fts MATCH ?
              AND $filterWhere
            $orderBy
            LIMIT ?
        """.trimIndent()
        return drugDao.rawQueryDrugs(SimpleSQLiteQuery(sql, args.toTypedArray()))
            .map { it.toDomain() }
    }

    private fun buildSqlWherePredicates(
        activeOnly: Boolean,
        recentsOnly: Boolean,
        criteria: DrugFilterCriteria,
        args: MutableList<Any>
    ): String {
        val clauses = ArrayList<String>(6)
        clauses.add("1=1")
        if (activeOnly) {
            clauses.add("d.is_discontinued = 0")
        }
        if (recentsOnly) {
            clauses.add("r.drug_id IS NOT NULL")
        }
        when (criteria.composition) {
            CompositionFilterSpec.ALL -> Unit
            CompositionFilterSpec.SINGLE_SALT -> {
                clauses.add("(d.is_combination = 0 AND d.composition != '')")
            }
            CompositionFilterSpec.COMBINATION -> {
                clauses.add("d.is_combination = 1")
            }
        }
        dosageFormSqlPredicate(criteria.dosageForm)?.let { clauses.add(it) }
        val maker = criteria.manufacturer?.trim()
        if (!maker.isNullOrEmpty()) {
            val needle = resolveManufacturerSqlNeedle(maker)
            clauses.add("d.manufacturer_name LIKE ?")
            args.add("%$needle%")
        }
        if (criteria.janAushadhiOnly) {
            clauses.add("d.source_tag = 'jan_aushadhi'")
        }
        return clauses.joinToString(" AND ")
    }

    private fun dosageFormSqlPredicate(form: DosageFormFilterSpec): String? {
        return when (form) {
            DosageFormFilterSpec.ALL -> null
            DosageFormFilterSpec.INJECTION -> "d.dosage_form_code = '${DrugDosageFormCode.INJECTION}'"
            DosageFormFilterSpec.INHALER -> "d.dosage_form_code = '${DrugDosageFormCode.INHALER}'"
            DosageFormFilterSpec.TOPICAL -> "d.dosage_form_code = '${DrugDosageFormCode.TOPICAL}'"
            DosageFormFilterSpec.TABLET_CAPSULE -> "d.dosage_form_code = '${DrugDosageFormCode.TABLET_CAPSULE}'"
            DosageFormFilterSpec.SYRUP_LIQUID ->
                "d.dosage_form_code IN ('${DrugDosageFormCode.SYRUP_LIQUID}', '${DrugDosageFormCode.ORAL_DROPS}')"
            DosageFormFilterSpec.DROPS ->
                "d.dosage_form_code IN ('${DrugDosageFormCode.DROPS}', '${DrugDosageFormCode.ORAL_DROPS}')"
        }
    }

    private fun buildSqlOrderByClause(sortOrder: DrugSortSpec): String {
        return when (sortOrder) {
            DrugSortSpec.RELEVANCE -> "ORDER BY d.is_discontinued ASC, d.id ASC"
            DrugSortSpec.PRICE_LOW_TO_HIGH -> """
                ORDER BY d.is_discontinued ASC,
                         CASE WHEN d.price_inr IS NULL OR d.price_inr <= 0 THEN 1 ELSE 0 END ASC,
                         d.price_inr ASC,
                         d.name_norm ASC
            """.trimIndent()
            DrugSortSpec.PRICE_HIGH_TO_LOW -> """
                ORDER BY d.is_discontinued ASC,
                         CASE WHEN d.price_inr IS NULL THEN 1 ELSE 0 END ASC,
                         d.price_inr DESC,
                         d.name_norm ASC
            """.trimIndent()
            DrugSortSpec.NAME_ASC -> "ORDER BY d.is_discontinued ASC, d.name_norm ASC"
        }
    }

    private fun resolveManufacturerSqlNeedle(shortMaker: String): String {
        return when (shortMaker.lowercase(Locale.ROOT)) {
            "gsk" -> "glaxo"
            "dr. reddy's", "dr reddy's", "dr reddy" -> "reddy"
            "sun pharma" -> "sun"
            "jb chemicals" -> "jb chemical"
            else -> shortMaker
        }
    }

    private suspend fun collectBoundedTypoCandidates(
        tokens: List<String>,
        activeFlag: Int,
        recentsFlag: Int
    ): List<Drug> {
        val primaryToken = tokens.first()
        val bucket = LinkedHashMap<Long, Drug>(TYPO_CANDIDATE_CAP)

        if (primaryToken.length >= 2) {
            val p2 = primaryToken.substring(0, 2)
            drugDao.fetchByNamePrefixRange(p2, prefixUpperBound(p2), activeFlag, recentsFlag, 200)
                .forEach { bucket[it.drug.id] = it.toDomain() }
            drugDao.fetchByCompositionPrefixRange(p2, prefixUpperBound(p2), activeFlag, recentsFlag, 200)
                .forEach { bucket.putIfAbsent(it.drug.id, it.toDomain()) }
        }

        if (tokens.size >= 2 && bucket.size < TYPO_CANDIDATE_CAP) {
            val second = tokens[1]
            if (second.length >= 2) {
                val p2 = second.substring(0, 2)
                drugDao.fetchByCompositionPrefixRange(p2, prefixUpperBound(p2), activeFlag, recentsFlag, 150)
                    .forEach { bucket.putIfAbsent(it.drug.id, it.toDomain()) }
            }
        }

        if (bucket.size < 150 && primaryToken.isNotEmpty()) {
            val p1 = primaryToken.substring(0, 1)
            drugDao.fetchByFirstCharAndLength(
                charLower = p1,
                charUpper = prefixUpperBound(p1),
                minLen = max(3, primaryToken.length - 3),
                maxLen = primaryToken.length + 12,
                activeOnly = activeFlag,
                recentsOnly = recentsFlag,
                limit = 150
            ).forEach { bucket.putIfAbsent(it.drug.id, it.toDomain()) }
        }

        return bucket.values.toList()
    }

    override suspend fun getDrugById(id: Long): Drug? = withContext(ioDispatcher) {
        drugByIdCache.get(id)?.let { return@withContext it }
        drugDao.getDrugById(id)?.toDomain()?.also { drugByIdCache.put(id, it) }
    }

    override suspend fun getDrugByExternalId(externalId: String): Drug? = withContext(ioDispatcher) {
        if (externalId.isBlank()) {
            null
        } else {
            drugDao.getDrugByExternalId(externalId)?.toDomain()?.also { drugByIdCache.put(it.id, it) }
        }
    }

    override suspend fun getSameCompositionAlternatives(
        drug: Drug,
        activeOnly: Boolean,
        limit: Int
    ): List<Drug> = withContext(ioDispatcher) {
        if (drug.compositionKey.isBlank()) return@withContext emptyList()
        val cacheKey = "${drug.id}|${drug.compositionKey}|$activeOnly|$limit"
        alternativesCache.get(cacheKey)?.let { return@withContext it }

        val rawCandidates = drugDao.getSameCompositionAlternatives(
            compositionKey = drug.compositionKey,
            excludeId = drug.id,
            activeOnly = if (activeOnly) 1 else 0,
            limit = max(limit * 2, 60)
        ).map { it.toDomain() }

        val ranked = rawCandidates.sortedWith(
            compareBy<Drug> { candidate ->
                when (ClinicalDisplayFormatter.classifyAlternativeEquivalence(drug, candidate).equivalence) {
                    AlternativeEquivalence.SAME_FORM_AND_RELEASE -> 0
                    AlternativeEquivalence.DIFFERENT_RELEASE -> 1
                    AlternativeEquivalence.DIFFERENT_FORM_OR_ROUTE -> 2
                    AlternativeEquivalence.DIFFERENT_STRENGTH -> 3
                }
            }
                .thenBy { it.isDiscontinued }
                .thenBy { it.priceInr ?: Double.MAX_VALUE }
                .thenBy { it.name }
        ).take(limit)
        alternativesCache.put(cacheKey, ranked)
        ranked
    }

    private fun buildSearchCacheKey(
        query: String,
        activeOnly: Boolean,
        scope: DrugSearchScope,
        criteria: DrugFilterCriteria,
        limit: Int,
        offset: Int
    ): String = buildString(96) {
        append(query.trim().lowercase(Locale.ROOT))
        append('|'); append(activeOnly)
        append('|'); append(scope.ordinal)
        append('|'); append(criteria.dosageForm.ordinal)
        append('|'); append(criteria.composition.ordinal)
        append('|'); append(criteria.manufacturer.orEmpty())
        append('|'); append(criteria.sortOrder.ordinal)
        append('|'); append(criteria.janAushadhiOnly)
        append('|'); append(limit)
        append('|'); append(offset)
    }

    override fun observeCatalogSummary(): Flow<CatalogSummary> {
        return drugDao.observeCatalogMeta().map { meta ->
            if (meta == null) {
                CatalogSummary()
            } else {
                CatalogSummary(
                    totalCount = meta.totalCount,
                    activeCount = meta.activeCount,
                    sourceName = meta.sourceName,
                    lastImportedAt = meta.lastImportedAt,
                    isSeeded = meta.isSeeded,
                    bundledVersion = meta.bundledVersion,
                    isCustomImport = meta.isCustomImport
                )
            }
        }
    }

    override fun observeQuickStaples(activeOnly: Boolean, limit: Int): Flow<List<Drug>> {
        return drugDao.observeQuickStaples(
            activeOnly = if (activeOnly) 1 else 0,
            limit = limit
        ).map { rows -> rows.map { it.toDomain() } }
    }

    companion object {
        const val SEED_SOURCE_NAME = "Pre-seeded OPD Sample"
        const val BUNDLED_SOURCE_NAME = "Indian Medicine DB (Bundled)"
        private const val COMPACT_CANDIDATE_CAP = 100
        private const val PRIMARY_CANDIDATE_CAP = 320
        private const val TYPO_CANDIDATE_CAP = 450

        internal fun prefixUpperBound(prefix: String): String {
            if (prefix.isEmpty()) return "\uFFFF"
            val lastChar = prefix.last()
            return prefix.dropLast(1) + (lastChar + 1)
        }
    }
}
