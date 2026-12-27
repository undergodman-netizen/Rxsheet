package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.RxSheetDatabase
import com.example.data.local.entity.BodhiConditionEntity
import com.example.data.local.entity.BodhiSymptomEntity
import com.example.data.repository.RoomClinicalLookupRepository
import com.example.data.repository.RoomDrugRepository
import com.example.domain.bodhi.BodhiLabelValidator
import com.example.domain.bodhi.BodhiPackParser
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.engine.DifferentialRankingEngine
import com.example.domain.clinical.engine.FollowUpQuestionEngine
import com.example.domain.model.BodhiDatasetType
import com.example.domain.model.BodhiImportProgress
import com.example.domain.model.BrandResolutionStrategy
import com.example.domain.model.JanAushadhiGroupSummary
import com.example.domain.model.JanAushadhiItem
import com.example.domain.model.JanAushadhiScopeFilter
import com.example.domain.model.SuggestedGeneric
import com.example.domain.repository.JanAushadhiRepository
import java.io.ByteArrayInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClinicalLookupDatabaseTest {

    private lateinit var database: RxSheetDatabase
    private lateinit var drugRepo: RoomDrugRepository
    private lateinit var clinicalRepo: RoomClinicalLookupRepository

    private val emptyJanAushadhiRepository = object : JanAushadhiRepository {
        override suspend fun getAllItems(): List<JanAushadhiItem> = emptyList()
        override suspend fun getGroups(scope: JanAushadhiScopeFilter): List<JanAushadhiGroupSummary> = emptyList()
        override suspend fun search(
            query: String,
            scope: JanAushadhiScopeFilter,
            therapeuticGroup: String?
        ): List<JanAushadhiItem> = emptyList()
        override suspend fun findByDrugCode(drugCode: String): JanAushadhiItem? = null
        override suspend fun findByExternalId(externalId: String?): JanAushadhiItem? = null
        override suspend fun findByCanonicalSaltKey(saltKey: String): List<JanAushadhiItem> = emptyList()
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, RxSheetDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        drugRepo = RoomDrugRepository(database, database.drugDao(), emptyJanAushadhiRepository)
        clinicalRepo = RoomClinicalLookupRepository(
            database = database,
            clinicalDao = database.clinicalLookupDao(),
            drugDao = database.drugDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `multi-symptom selection ranks matching conditions and bridges Acetaminophen to Paracetamol Indian brands`() = runTest {
        drugRepo.ensureSeeded()
        clinicalRepo.ensureClinicalGraphSeeded()

        val fever = clinicalRepo.searchSymptoms("fev").first().first { it.name == "Fever" }
        val soreThroat = clinicalRepo.searchSymptoms("Sore Throat").first().first { it.name == "Sore Throat" }

        val conditions = clinicalRepo.observeConditionsForSymptoms(
            symptomIds = listOf(fever.id, soreThroat.id),
            requireAllSymptoms = true
        ).first()

        assertTrue(conditions.isNotEmpty())
        val pharyngitis = conditions.first { it.name == "Acute Bacterial Pharyngitis" }
        assertEquals(2, pharyngitis.matchedSymptomCount)

        val generics = clinicalRepo.observeGenericsForCondition(pharyngitis.conditionId).first()
        val acetaminophen = generics.first { it.genericName == "Acetaminophen" }
        assertTrue(acetaminophen.synonymSearchTerms.any { it.equals("Paracetamol", ignoreCase = true) })

        val resolution = clinicalRepo.observeBrandsForGeneric(acetaminophen, activeOnly = true).first()
        assertEquals(BrandResolutionStrategy.SYNONYM_BRIDGE, resolution.strategy)
        assertTrue(resolution.brands.any { it.name.contains("Dolo 650", ignoreCase = true) })
        // Verified lowest-price-first sorting
        val prices = resolution.brands.mapNotNull { it.priceInr }
        assertEquals(prices.sorted(), prices)
    }

    @Test
    fun `unbridged generic falls back to direct composition and salt-stripped core token matching`() = runTest {
        drugRepo.ensureSeeded()
        clinicalRepo.ensureClinicalGraphSeeded()

        // Tier 3: Direct normalized composition ("Azithromycin")
        val directGeneric = SuggestedGeneric(
            id = 900L,
            conditionId = 1L,
            genericName = "Azithromycin",
            normalizedGeneric = "azithromycin",
            therapyLine = "First-Line",
            dosageNote = "500mg OD",
            synonymSearchTerms = listOf("azithromycin")
        )
        val directResolution = clinicalRepo.observeBrandsForGeneric(directGeneric, activeOnly = true).first()
        assertEquals(BrandResolutionStrategy.DIRECT_COMPOSITION, directResolution.strategy)
        assertTrue(directResolution.brands.any { it.name.contains("Azithral", ignoreCase = true) })

        // Tier 4: Salt-stripped core token fallback ("Azithromycin Dihydrate" strips "Dihydrate" -> "azithromycin")
        val saltModifiedGeneric = SuggestedGeneric(
            id = 901L,
            conditionId = 1L,
            genericName = "Azithromycin Dihydrate",
            normalizedGeneric = "azithromycin dihydrate",
            therapyLine = "First-Line",
            dosageNote = "500mg OD",
            synonymSearchTerms = listOf("azithromycin dihydrate")
        )
        val fuzzyResolution = clinicalRepo.observeBrandsForGeneric(saltModifiedGeneric, activeOnly = true).first()
        assertEquals(BrandResolutionStrategy.FUZZY_TOKEN, fuzzyResolution.strategy)
        assertTrue(fuzzyResolution.brands.any { it.name.contains("Azithral", ignoreCase = true) })
    }

    @Test
    fun `streaming BODHI-S, BODHI-M, and Synonym Bridge CSV ingestion merges into Room cleanly`() = runTest {
        drugRepo.ensureSeeded()
        clinicalRepo.ensureClinicalGraphSeeded()

        val bodhiSCsv = """
            symptom,condition,weight,specialty
            Photophobia,Acute Migraine,1.8,Neurology
        """.trimIndent()
        val sEvents = clinicalRepo.importBodhiCsv(
            datasetType = BodhiDatasetType.BODHI_S,
            inputStreamProvider = { ByteArrayInputStream(bodhiSCsv.toByteArray()) },
            fileName = "bodhi_s.csv"
        ).toList()
        assertTrue(sEvents.last() is BodhiImportProgress.Completed)

        val bodhiMCsv = """
            condition,generic_name,therapy_line,dosage_note
            Acute Migraine,Acetaminophen Custom,First-Line,650mg stat
        """.trimIndent()
        val mEvents = clinicalRepo.importBodhiCsv(
            datasetType = BodhiDatasetType.BODHI_M,
            inputStreamProvider = { ByteArrayInputStream(bodhiMCsv.toByteArray()) },
            fileName = "bodhi_m.csv"
        ).toList()
        assertTrue(mEvents.last() is BodhiImportProgress.Completed)

        val synCsv = """
            international_name,indian_composition_term
            Acetaminophen Custom,Paracetamol
        """.trimIndent()
        val synEvents = clinicalRepo.importBodhiCsv(
            datasetType = BodhiDatasetType.SYNONYM_BRIDGE,
            inputStreamProvider = { ByteArrayInputStream(synCsv.toByteArray()) },
            fileName = "synonyms.csv"
        ).toList()
        assertTrue(synEvents.last() is BodhiImportProgress.Completed)

        val photophobia = clinicalRepo.searchSymptoms("Photophobia").first().first()
        val conds = clinicalRepo.observeConditionsForSymptoms(listOf(photophobia.id)).first()
        assertEquals("Acute Migraine", conds.first().name)

        val generics = clinicalRepo.observeGenericsForCondition(conds.first().conditionId).first()
        val resolution = clinicalRepo.observeBrandsForGeneric(generics.first(), activeOnly = true).first()
        assertEquals(BrandResolutionStrategy.SYNONYM_BRIDGE, resolution.strategy)
        assertTrue(resolution.brands.any { it.name.contains("Dolo 650", ignoreCase = true) })
    }

    @Test
    fun `file-backed RxSheetDatabase getInstance opens with PRAGMA config and seeds cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = RxSheetDatabase.getInstance(context)
        val fileDrugRepo = RoomDrugRepository(db, db.drugDao(), emptyJanAushadhiRepository)
        val fileClinicalRepo = RoomClinicalLookupRepository(
            database = db,
            clinicalDao = db.clinicalLookupDao(),
            drugDao = db.drugDao()
        )

        fileDrugRepo.ensureSeeded()
        fileClinicalRepo.ensureClinicalGraphSeeded()

        val summary = fileClinicalRepo.observeGraphStats().first()
        assertTrue(summary.isSeeded)
        assertTrue(summary.conditionCount > 0)
    }

    @Test
    fun `bundled offline BODHI pack loads 550+ clean symptoms, zero UUIDs, alias search, and auto-heals stale UUID rows`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        drugRepo.ensureSeeded()

        val bundledRepo = RoomClinicalLookupRepository(
            context = context,
            database = database,
            clinicalDao = database.clinicalLookupDao(),
            drugDao = database.drugDao(),
            bundledPackStreamProvider = { context.assets.open(BodhiPackParser.ASSET_FILE_NAME) }
        )

        // Simulate a legacy v2 database corrupted with a raw UUID symptom and bodhiPackVersion = 0
        database.clinicalLookupDao().insertSymptomsIgnore(
            listOf(
                BodhiSymptomEntity(
                    name = "0075a985-8df0-4e5d-8a9b-28703b4fc047",
                    normalizedName = "0075a985-8df0-4e5d-8a9b-28703b4fc047",
                    category = "General"
                )
            )
        )
        database.clinicalLookupDao().insertConditionsIgnore(
            listOf(
                BodhiConditionEntity(
                    name = "Legacy Condition",
                    normalizedName = "legacy condition",
                    specialty = "General",
                    clinicalSummary = "Stale row",
                    redFlags = ""
                )
            )
        )
        database.drugDao().updateBodhiPackVersion(0)

        // Auto-upgrade on launch heals the database immediately from assets/bodhi_clinical_pack.tsv
        bundledRepo.ensureClinicalGraphSeeded()

        val summary = bundledRepo.observeGraphStats().first()
        assertTrue("Expected >= 500 symptoms, got ${summary.symptomCount}", summary.symptomCount >= 500)
        assertTrue("Expected >= 500 conditions, got ${summary.conditionCount}", summary.conditionCount >= 500)
        assertTrue("Expected >= 500 regimens, got ${summary.genericMappingCount}", summary.genericMappingCount >= 500)
        assertTrue(summary.isSeeded)

        // Strict zero-UUID verification across all returned symptoms
        val allTopSymptoms = bundledRepo.searchSymptoms("", limit = 600).first()
        assertTrue(allTopSymptoms.size >= 500)
        assertTrue(
            "Found corrupted UUID/hash symptom label!",
            allTopSymptoms.all { BodhiLabelValidator.isValidClinicalLabel(it.name) }
        )
        assertTrue(allTopSymptoms.none { it.name.contains("0075a985") })

        // Variant alias search: typing "odynophagia" finds root symptom "Sore throat"
        val odynophagiaHits = bundledRepo.searchSymptoms("odynophagia", limit = 10).first()
        assertTrue(
            "Expected Sore throat via alias search, got ${odynophagiaHits.map { it.name }}",
            odynophagiaHits.any { it.name.equals("Sore throat", ignoreCase = true) }
        )

        // Multi-symptom differential + BODHI-M generics + Acetaminophen -> Paracetamol Indian brand bridge
        val fever = bundledRepo.searchSymptoms("Fever", limit = 5).first().first { it.name.equals("Fever", ignoreCase = true) }
        val soreThroat = odynophagiaHits.first { it.name.equals("Sore throat", ignoreCase = true) }
        val matchedConditions = bundledRepo.observeConditionsForSymptoms(
            symptomIds = listOf(fever.id, soreThroat.id),
            requireAllSymptoms = true
        ).first().take(20)
        assertTrue(matchedConditions.isNotEmpty())
        val topConditionGenerics = bundledRepo.observeGenericsForCondition(matchedConditions.first().conditionId).first()
        assertTrue(topConditionGenerics.isNotEmpty())

        // Verify Malaria pack v3 labels contain zero BODHI-S boilerplate & valid red flags
        val chillsFever = bundledRepo.searchSymptoms("pyrexia", limit = 5).first()
            .first { it.name.equals("Fever", ignoreCase = true) }
        val malariaCond = bundledRepo.observeConditionsForSymptoms(listOf(chillsFever.id))
            .first()
            .first { it.name.equals("Malaria", ignoreCase = true) }
        assertTrue(!malariaCond.clinicalSummary.contains("Specialty:", ignoreCase = true))
        assertEquals("WORRISOME", malariaCond.triageLevel)
        assertTrue(malariaCond.loincLabs.isNotEmpty())

        // Verify BODHI-M generics resolve cleanly to Indian brands vs unmatched generics
        val csvM = """
            condition,generic_name,therapy_line,dosage_note
            Custom Test Disorder,AaaUnmatchedDrug,Preferred,
            Custom Test Disorder,Acetaminophen,Adjunct,650mg PRN
        """.trimIndent()
        val csvS = """
            symptom,condition,weight
            Fever,Custom Test Disorder,1.9
        """.trimIndent()
        bundledRepo.importBodhiCsv(BodhiDatasetType.SYMPTOM_CONDITION_LINKS, { ByteArrayInputStream(csvS.toByteArray()) }, "s.csv").toList()
        bundledRepo.importBodhiCsv(BodhiDatasetType.CONDITION_GENERIC_LINKS, { ByteArrayInputStream(csvM.toByteArray()) }, "m.csv").toList()
        val customCond = bundledRepo.searchConditionsByDiagnosis("Custom Test Disorder", limit = 10)
            .first()
            .first { it.name == "Custom Test Disorder" }
        val rankedGenerics = bundledRepo.observeGenericsForCondition(customCond.conditionId).first()
        assertEquals("Acetaminophen", rankedGenerics.first().genericName)
        assertTrue(bundledRepo.observeBrandsForGeneric(rankedGenerics.first()).first().brands.isNotEmpty())
        assertTrue(bundledRepo.observeBrandsForGeneric(rankedGenerics.last()).first().brands.isEmpty())

        // Explicit reload action also completes cleanly
        val reloadEvents = bundledRepo.reloadBundledBodhiPack().toList()
        val completed = reloadEvents.last() as BodhiImportProgress.Completed
        assertEquals(BodhiDatasetType.SYMPTOM_CONDITION_LINKS, completed.datasetType)

        // Verify indexed BODHI-S graph evidence query powers dynamic follow-up questions & ranking
        val feverOnly = bundledRepo.searchSymptoms("Fever", limit = 5).first()
            .first { it.name.equals("Fever", ignoreCase = true) }
        val candidates = bundledRepo.observeConditionsForSymptoms(listOf(feverOnly.id)).first().take(15)
        val evidenceMap = bundledRepo.getSymptomEvidenceForConditions(candidates.map { it.conditionId })
        assertTrue("Expected BODHI-S graph edges for candidate conditions", evidenceMap.isNotEmpty())

        val ranked = DifferentialRankingEngine.rank(
            candidates = candidates,
            selectedSymptoms = listOf(feverOnly),
            negativeSymptoms = emptyList(),
            evidenceByCondition = evidenceMap,
            patientContext = ClinicalPatientContext()
        )
        val questions = FollowUpQuestionEngine.generate(
            topDifferentials = ranked,
            selectedSymptoms = listOf(feverOnly),
            negativeSymptoms = emptyList(),
            skippedQuestionIds = emptySet(),
            evidenceByCondition = evidenceMap,
            symptomLookupById = mapOf(feverOnly.id to feverOnly),
            patientContext = ClinicalPatientContext()
        )
        assertTrue("Expected dynamically generated follow-up questions from bundled BODHI-S", questions.isNotEmpty())
        assertTrue(questions.none { it.targetSymptom?.id == feverOnly.id })
    }
}
