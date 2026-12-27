package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.RxSheetDatabase
import com.example.data.repository.RoomDrugImportRepository
import com.example.data.repository.RoomDrugRepository
import com.example.data.repository.RoomRecentDrugRepository
import com.example.domain.model.ImportProgress
import com.example.domain.model.JanAushadhiGroupSummary
import com.example.domain.model.JanAushadhiItem
import com.example.domain.model.JanAushadhiScopeFilter
import com.example.domain.repository.JanAushadhiRepository
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RxSheetDatabaseTest {

    private lateinit var database: RxSheetDatabase
    private lateinit var drugRepository: RoomDrugRepository
    private lateinit var recentRepository: RoomRecentDrugRepository
    private lateinit var importRepository: RoomDrugImportRepository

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
        val dao = database.drugDao()
        drugRepository = RoomDrugRepository(database, dao, emptyJanAushadhiRepository)
        recentRepository = RoomRecentDrugRepository(dao)
        importRepository = RoomDrugImportRepository(database, dao, emptyJanAushadhiRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun ftsMultiSaltUnorderedSearch_andAlternativesLowestPriceFirst() = runTest {
        drugRepository.ensureSeeded()

        val multiSalt = drugRepository.search("para aceclo", activeOnly = true, recentsOnly = false)
        assertFalse(multiSalt.usedTypoFallback)
        assertTrue(multiSalt.items.any { it.name.contains("Zerodol-P") })

        val augmentin = drugRepository.search("Augmentin", activeOnly = false, recentsOnly = false)
            .items.first()
        val alts = drugRepository.getSameCompositionAlternatives(augmentin, activeOnly = false)
        assertTrue(alts.size >= 3)
        val activeAlts = alts.filter { !it.isDiscontinued }
        assertEquals(activeAlts.sortedBy { it.priceInr }, activeAlts)
        assertEquals("Moxikind-CV 625 Tablet", activeAlts.first().name)
        assertTrue(alts.last().isDiscontinued)
    }

    @Test
    fun typoFallback_triggersWhenFtsHasZeroHits() = runTest {
        drugRepository.ensureSeeded()

        val result = drugRepository.search("augmntin", activeOnly = true, recentsOnly = false)
        assertTrue(result.usedTypoFallback)
        assertTrue(result.items.isNotEmpty())
        assertTrue(result.items.first().name.contains("Augmentin"))
    }

    @Test
    fun streamingCsvImport_replacesCatalogAndIndexesFts4() = runTest {
        drugRepository.ensureSeeded()
        val sampleCsv = """
            id,name,price(₹),Is_discontinued,manufacturer_name,type,pack_size_label,short_composition1,short_composition2
            101,Cefdox 200 Tablet,125.00,FALSE,Cipla Ltd,allopathy,strip of 10 tablets,Cefpodoxime Proxetil (200mg),
            102,Cefdox Old Tablet,110.00,TRUE,Cipla Ltd,allopathy,strip of 10 tablets,Cefpodoxime Proxetil (200mg),
            103,Clavsafe 625 Tablet,149.50,FALSE,Alkem Labs,allopathy,strip of 10 tablets,Amoxycillin (500mg),Clavulanic Acid (125mg)
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val emissions = importRepository.importCsvStream(
            inputStreamProvider = { ByteArrayInputStream(sampleCsv) },
            totalBytes = sampleCsv.size.toLong(),
            fileName = "test_formulary.csv"
        ).toList()

        val completed = emissions.last()
        assertTrue("Expected Completed, got $completed", completed is ImportProgress.Completed)
        assertEquals(2, (completed as ImportProgress.Completed).rowsImported)
        assertEquals(1, completed.rowsSkipped)

        val ftsHit = drugRepository.search("amox clav", activeOnly = true, recentsOnly = false)
        assertEquals(1, ftsHit.items.size)
        assertEquals("Clavsafe 625 Tablet", ftsHit.items.first().name)

        val activeCefdox = drugRepository.search("cefdox", activeOnly = true, recentsOnly = false)
        assertEquals(1, activeCefdox.items.size)
        assertEquals("Cefdox 200 Tablet", activeCefdox.items.first().name)
    }
}
