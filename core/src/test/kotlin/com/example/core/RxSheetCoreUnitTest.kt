package com.example.core

import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.PriceFormatter
import com.example.domain.model.Drug
import com.example.domain.search.SearchRankingEngine
import com.example.domain.text.DrugNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader

class RxSheetCoreUnitTest {

    @Test
    fun compositionKey_isOrderAndSpacingIndependent() {
        val keyA = DrugNormalizer.buildCompositionKey("Aceclofenac (100mg) + Paracetamol (325mg)")
        val keyB = DrugNormalizer.buildCompositionKey("Paracetamol 325 mg + Aceclofenac 100 mg")
        val keyC = DrugNormalizer.buildCompositionKey("Amoxicillin (500 mg) + Clavulanic Acid (125 mg)")
        val keyD = DrugNormalizer.buildCompositionKey("Clavulanic Acid (125mg) + Amoxycillin (500mg)")

        assertEquals(keyA, keyB)
        assertEquals(keyC, keyD)
    }

    @Test
    fun ftsPrefixQuery_stripsDangerousPunctuation() {
        val tokens = DrugNormalizer.tokenizeQuery("amox-clav (625) \"duo\"*")
        val fts = DrugNormalizer.buildFtsPrefixQuery(tokens)
        assertEquals("amox* clav* 625* duo*", fts)
    }

    @Test
    fun streamingCsvParser_autoDetectsKaggle250kSchemaWithQuotedCommas() {
        val csv = """
            id,name,price(₹),Is_discontinued,manufacturer_name,type,pack_size_label,short_composition1,short_composition2
            1,"Augmentin 625 Duo Tablet",223.42,FALSE,"Glaxo SmithKline, India Ltd",allopathy,"strip of 10 tablets","Amoxycillin (500mg)","Clavulanic Acid (125mg)"
            2,"Rantac 150 Tablet",42.10,TRUE,"JB Chemicals",allopathy,"strip of 30 tablets","Ranitidine (150mg)",
        """.trimIndent()

        val reader = BufferedReader(StringReader(csv))
        val headers = StreamingCsvParserCore.readNextRecord(reader)!!
        val mapping = StreamingCsvParserCore.detectHeaderMapping(headers)
        assertTrue(mapping.isValid)

        val row1 = StreamingCsvParserCore.rowToDraft(StreamingCsvParserCore.readNextRecord(reader)!!, mapping)
        val row2 = StreamingCsvParserCore.rowToDraft(StreamingCsvParserCore.readNextRecord(reader)!!, mapping)

        assertNotNull(row1)
        assertEquals("Augmentin 625 Duo Tablet", row1!!.name)
        assertEquals(223.42, row1.priceInr!!, 0.001)
        assertFalse(row1.isDiscontinued)
        assertEquals("Glaxo SmithKline, India Ltd", row1.manufacturerName)
        assertEquals("Amoxycillin (500mg) + Clavulanic Acid (125mg)", row1.composition)

        assertNotNull(row2)
        assertTrue(row2!!.isDiscontinued)
        assertEquals("Ranitidine (150mg)", row2.composition)
    }

    @Test
    fun streamingCsvParser_autoDetectsGenericSingleCompositionHeaders() {
        val csv = "\uFEFFbrand_name,mrp,discontinued,company,packaging,salt_composition\n" +
            "\"Moxikind-CV 625\",\"₹142\",0,\"Mankind Pharma\",\"10 tabs\",\"Amoxycillin (500mg) + Clavulanic Acid (125mg)\""

        val reader = BufferedReader(StringReader(csv))
        val headers = StreamingCsvParserCore.readNextRecord(reader)!!
        val mapping = StreamingCsvParserCore.detectHeaderMapping(headers)
        assertTrue(mapping.isValid)

        val draft = StreamingCsvParserCore.rowToDraft(StreamingCsvParserCore.readNextRecord(reader)!!, mapping)
        assertNotNull(draft)
        assertEquals("Moxikind-CV 625", draft!!.name)
        assertEquals(142.0, draft.priceInr!!, 0.001)
        assertFalse(draft.isDiscontinued)
        assertEquals("Amoxycillin (500mg) + Clavulanic Acid (125mg)", draft.composition)
    }

    @Test
    fun ranking_demotesDiscontinuedBelowActiveAndBoostsRecents() {
        val amoxClavDrugs = testCatalog.filter {
            it.compositionKey.contains("clavulanic")
        }
        val tokens = DrugNormalizer.tokenizeQuery("amox clav")
        val ranked = SearchRankingEngine.rankFtsResults(amoxClavDrugs, "amox clav", tokens)

        assertTrue(ranked.last().isDiscontinued)
        assertFalse(ranked.first().isDiscontinued)

        val now = 1_700_000_000_000L
        val withRecent = amoxClavDrugs.map { drug ->
            if (drug.name.startsWith("Moxikind")) {
                drug.copy(lastViewedAt = now - 10_000L, viewCount = 4)
            } else {
                drug
            }
        }
        val rankedWithRecent = SearchRankingEngine.rankFtsResults(withRecent, "amox clav", tokens, nowMillis = now)
        assertTrue(rankedWithRecent.first().name.startsWith("Moxikind"))
    }

    @Test
    fun typoFallback_recoversMisspelledBrandAndSaltQueries() {
        val augResults = SearchRankingEngine.rankTypoCandidates(
            candidates = testCatalog,
            rawQuery = "augmntin",
            tokens = DrugNormalizer.tokenizeQuery("augmntin")
        )
        assertTrue("Expected Augmentin for 'augmntin'", augResults.first().name.contains("Augmentin"))
    }

    @Test
    fun githubBlobUrl_normalizesToRawContentUrl() {
        val raw = StreamingCsvParserCore.normalizeGitHubRawUrl(
            "https://github.com/junioralive/Indian-Medicine-Dataset/blob/main/DATA/indian_medicine_data.csv"
        )
        assertEquals(
            "https://raw.githubusercontent.com/junioralive/Indian-Medicine-Dataset/main/DATA/indian_medicine_data.csv",
            raw
        )
    }

    @Test
    fun clinicalDisplayFormatter_shortensPharmaPackAndComputesPerUnitSafely() {
        assertEquals("GSK", ClinicalDisplayFormatter.shortenManufacturer("Glaxo SmithKline Pharmaceuticals Ltd"))
        assertEquals("Sun Pharma", ClinicalDisplayFormatter.shortenManufacturer("Sun Pharmaceutical Industries Ltd"))
        assertEquals("Apex", ClinicalDisplayFormatter.shortenManufacturer("Apex Laboratories Pvt Ltd"))
        assertEquals("X", ClinicalDisplayFormatter.shortenManufacturer("X"))

        assertEquals("10 tabs", ClinicalDisplayFormatter.shortenPackLabel("strip of 10 tablets"))
        assertEquals("100 ml", ClinicalDisplayFormatter.shortenPackLabel("bottle of 100 ml syrup"))
        assertEquals("15 caps", ClinicalDisplayFormatter.shortenPackLabel("strip of 15 capsules"))

        assertEquals("₹22.34 / tab", ClinicalDisplayFormatter.formatPerUnitPrice(223.42, "strip of 10 tablets"))
        assertEquals("₹1.36 / ml", ClinicalDisplayFormatter.formatPerUnitPrice(136.0, "bottle of 100 ml syrup"))
        assertEquals(null, ClinicalDisplayFormatter.formatPerUnitPrice(120.0, "1 injection vial"))
        assertEquals(null, ClinicalDisplayFormatter.formatPerUnitPrice(null, "strip of 10 tablets"))

        assertEquals("16.5 / 33.0 MB", PriceFormatter.formatTransferProgress(17_301_504L, 34_603_008L))
        assertEquals("15,000 rows/s", PriceFormatter.formatRowsPerSecond(30_000, 2_000L))
    }

    private val testCatalog: List<Drug> = listOf(
        Drug(
            id = 1L,
            externalId = "1",
            name = "Augmentin 625 Duo Tablet",
            priceInr = 223.42,
            isDiscontinued = false,
            manufacturerName = "Glaxo SmithKline Pharmaceuticals Ltd",
            drugType = "allopathy",
            packSizeLabel = "strip of 10 tablets",
            composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
            compositionParts = DrugNormalizer.parseCompositionParts("Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
            compositionKey = DrugNormalizer.buildCompositionKey("Amoxycillin (500mg) + Clavulanic Acid (125mg)")
        ),
        Drug(
            id = 2L,
            externalId = "2",
            name = "Moxikind-CV 625 Tablet",
            priceInr = 148.50,
            isDiscontinued = false,
            manufacturerName = "Mankind Pharma Ltd",
            drugType = "allopathy",
            packSizeLabel = "strip of 10 tablets",
            composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
            compositionParts = DrugNormalizer.parseCompositionParts("Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
            compositionKey = DrugNormalizer.buildCompositionKey("Amoxycillin (500mg) + Clavulanic Acid (125mg)")
        ),
        Drug(
            id = 3L,
            externalId = "3",
            name = "Clavum Legacy 625 Tablet",
            priceInr = 180.00,
            isDiscontinued = true,
            manufacturerName = "Legacy Pharma",
            drugType = "allopathy",
            packSizeLabel = "strip of 10 tablets",
            composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
            compositionParts = DrugNormalizer.parseCompositionParts("Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
            compositionKey = DrugNormalizer.buildCompositionKey("Amoxycillin (500mg) + Clavulanic Acid (125mg)")
        )
    )
}
