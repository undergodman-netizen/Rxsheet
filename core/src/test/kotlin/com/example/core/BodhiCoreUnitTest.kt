package com.example.core

import com.example.domain.csv.BodhiCsvParserCore
import com.example.domain.csv.StreamingCsvParserCore
import com.example.domain.text.GenericSaltNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodhiCoreUnitTest {

    @Test
    fun `stripSaltModifiers removes pharmaceutical salt suffixes`() {
        assertEquals("cetirizine", GenericSaltNormalizer.stripSaltModifiers("Cetirizine Hydrochloride"))
        assertEquals("pantoprazole", GenericSaltNormalizer.stripSaltModifiers("Pantoprazole Sodium"))
        assertEquals("amlodipine", GenericSaltNormalizer.stripSaltModifiers("Amlodipine Besylate"))
    }

    @Test
    fun `buildCompositionFtsQuery splits combination generics cleanly`() {
        val fts = GenericSaltNormalizer.buildCompositionFtsQuery("Amoxycillin + Clavulanic Acid")
        assertTrue(fts.contains("composition:amoxycillin*"))
        assertTrue(fts.contains("composition:clavulanic*"))
    }

    @Test
    fun `fuzzyLabelSimilarity recovers misspelled symptoms`() {
        val sim = GenericSaltNormalizer.fuzzyLabelSimilarity("fevr", "Fever")
        assertTrue("Expected similarity >= 0.50, got $sim", sim >= 0.50)

        val soreThroatSim = GenericSaltNormalizer.fuzzyLabelSimilarity("sor throt", "Sore Throat")
        assertTrue("Expected similarity >= 0.50, got $soreThroatSim", soreThroatSim >= 0.50)
    }

    @Test
    fun `BodhiCsvParserCore auto-detects and parses BODHI-S, BODHI-M, and Synonym CSVs`() {
        val sHeaders = StreamingCsvParserCore.parseRecordLine("Symptom,Disease,Weight,Specialty,Red_Flags")
        val sMapping = BodhiCsvParserCore.detectBodhiSHeaders(sHeaders)
        assertTrue(sMapping.isValid)
        val sDraft = BodhiCsvParserCore.parseBodhiSRow(
            StreamingCsvParserCore.parseRecordLine("\"Sore Throat\",\"Acute Pharyngitis\",1.5,ENT,\"Stridor, drooling\""),
            sMapping
        )
        assertNotNull(sDraft)
        assertEquals("Sore Throat", sDraft!!.symptomName)
        assertEquals("Acute Pharyngitis", sDraft.conditionName)
        assertEquals(1.5, sDraft.weight, 0.001)
        assertEquals("Stridor, drooling", sDraft.redFlags)

        val mHeaders = StreamingCsvParserCore.parseRecordLine("Condition,Generic_Name,Line,Dosage")
        val mMapping = BodhiCsvParserCore.detectBodhiMHeaders(mHeaders)
        assertTrue(mMapping.isValid)
        val mDraft = BodhiCsvParserCore.parseBodhiMRow(
            StreamingCsvParserCore.parseRecordLine("Acute Pharyngitis,Acetaminophen,Symptomatic,650mg PO PRN"),
            mMapping
        )
        assertNotNull(mDraft)
        assertEquals("acetaminophen", mDraft!!.genericNorm)

        val synHeaders = StreamingCsvParserCore.parseRecordLine("International_Name,Indian_Composition_Term")
        val synMapping = BodhiCsvParserCore.detectSynonymHeaders(synHeaders)
        assertTrue(synMapping.isValid)
        val synDraft = BodhiCsvParserCore.parseSynonymRow(
            StreamingCsvParserCore.parseRecordLine("Acetaminophen,Paracetamol"),
            synMapping
        )
        assertNotNull(synDraft)
        assertEquals("acetaminophen", synDraft!!.internationalNorm)
        assertEquals("paracetamol", synDraft.indianNorm)
    }

    @Test
    fun `BodhiLabelValidator rejects UUIDs, hex hashes, and numeric IDs while keeping valid clinical labels`() {
        assertTrue(com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("Fever"))
        assertTrue(com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("Sore throat"))
        assertTrue(com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("Vitamin B12 deficiency"))

        assertTrue(!com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("0075a985-8df0-4e5d-8a9b-28703b4fc047"))
        assertTrue(!com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("00fc66ab-7063-46d1-b7ad-1c1aa33c26dc"))
        assertTrue(!com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("9f86d081884c7d659a2feaa0c55ad015"))
        assertTrue(!com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("363746003"))
        assertTrue(!com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("a"))
        assertTrue(!com.example.domain.bodhi.BodhiLabelValidator.isValidClinicalLabel("   "))
    }

    @Test
    fun `BodhiCsvParserCore rejects symptom_uuid columns and UUID cell values`() {
        // Real Eka Care edges_present_in.csv headers must NOT map symptom_uuid as symptom label
        val uuidHeaders = StreamingCsvParserCore.parseRecordLine("symptom_uuid,condition_snomed_id,likelihood_present")
        val uuidMapping = BodhiCsvParserCore.detectBodhiSHeaders(uuidHeaders)
        assertTrue(!uuidMapping.isValid)

        // Even if valid header names are used, UUID values inside rows are rejected
        val normalHeaders = StreamingCsvParserCore.parseRecordLine("symptom,condition,weight")
        val normalMapping = BodhiCsvParserCore.detectBodhiSHeaders(normalHeaders)
        assertTrue(normalMapping.isValid)
        val rejected = BodhiCsvParserCore.parseBodhiSRow(
            StreamingCsvParserCore.parseRecordLine("0075a985-8df0-4e5d-8a9b-28703b4fc047,Acute Pharyngitis,1.5"),
            normalMapping
        )
        assertEquals(null, rejected)
    }

    @Test
    fun `BodhiPackParser parses gzipped clinical pack and drops invalid UUID rows`() {
        val tsv = """
            # BODHI_PACK_V1
            S	fever	Fever	General	chills|febrile|high temperature
            S	sore throat	Sore throat	ENT	odynophagia|painful swallowing
            S	bad_uuid	0075a985-8df0-4e5d-8a9b-28703b4fc047	General	
            C	acute bacterial pharyngitis	Acute Bacterial Pharyngitis	ENT	Bacterial throat infection	Stridor, drooling
            L	fever	acute bacterial pharyngitis	1.4
            L	sore throat	acute bacterial pharyngitis	1.8
            G	acute bacterial pharyngitis	Acetaminophen	Symptomatic	650mg PO PRN
            G	acute bacterial pharyngitis	Amoxycillin + Clavulanic Acid	First-Line	625mg BD x 5d
            Y	Acetaminophen	Paracetamol
        """.trimIndent()

        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPOutputStream(baos).use { gz ->
            gz.write(tsv.toByteArray(Charsets.UTF_8))
        }

        val pack = com.example.domain.bodhi.BodhiPackParser.parseGzip(
            java.io.ByteArrayInputStream(baos.toByteArray())
        )
        assertEquals(2, pack.symptoms.size)
        assertEquals("chills|febrile|high temperature", pack.symptoms.first().variantsCsv)
        assertEquals(1, pack.conditions.size)
        assertEquals("Stridor, drooling", pack.conditions.first().redFlags)
        assertEquals(2, pack.links.size)
        assertEquals(2, pack.generics.size)
        assertEquals(1, pack.synonyms.size)
    }
}
