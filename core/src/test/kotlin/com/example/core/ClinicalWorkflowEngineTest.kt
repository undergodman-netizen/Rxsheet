package com.example.core

import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.ConditionSymptomEvidence
import com.example.domain.clinical.DifferentialConfidenceTier
import com.example.domain.clinical.FollowUpQuestionKind
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.SafetySeverity
import com.example.domain.clinical.engine.DifferentialRankingEngine
import com.example.domain.clinical.engine.FollowUpQuestionEngine
import com.example.domain.clinical.engine.PrescriptionDraftComposer
import com.example.domain.clinical.engine.PrescriptionFormatter
import com.example.domain.clinical.engine.SmartDosingDefaultsEngine
import com.example.domain.clinical.engine.SymptomClusterEngine
import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.clinical.safety.PrescriptionValidationEngine
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.BodhiSymptom
import com.example.domain.model.Drug
import com.example.domain.model.SuggestedGeneric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClinicalWorkflowEngineTest {

    @Test
    fun `clusterSymptoms groups selected symptoms dynamically by clinical system affinity`() {
        val symptoms = listOf(
            BodhiSymptom(1L, "Fever", "fever", "General"),
            BodhiSymptom(2L, "Sore Throat", "sore throat", "ENT"),
            BodhiSymptom(3L, "Runny Nose", "runny nose", "ENT"),
            BodhiSymptom(4L, "Productive Cough", "productive cough", "Respiratory")
        )

        val clusters = SymptomClusterEngine.cluster(symptoms)
        assertEquals(3, clusters.size)
        assertEquals("ENT", clusters.first().systemCategory)
        assertEquals(2, clusters.first().symptoms.size)

        val grouped = SymptomClusterEngine.groupCommonSymptomsBySystem(symptoms)
        assertEquals(2, grouped.size)
        assertEquals("General & Fever", grouped.first().first)
    }

    @Test
    fun `rankDifferentials lowers rank for denied negative symptoms and labels decision support`() {
        val fever = BodhiSymptom(1L, "Fever", "fever", "General")
        val cough = BodhiSymptom(3L, "Productive Cough", "productive cough", "Respiratory")

        val pharyngitis = BodhiConditionMatch(
            conditionId = 10L,
            name = "Acute Bacterial Pharyngitis",
            specialty = "ENT",
            clinicalSummary = "Painful throat with fever.",
            redFlags = "",
            matchedSymptomCount = 1,
            totalSymptomCount = 2,
            relevanceScore = 1.0,
            matchedSymptomNames = listOf("Fever")
        )
        val bronchitis = BodhiConditionMatch(
            conditionId = 11L,
            name = "Acute Bronchitis",
            specialty = "Pulmonology",
            clinicalSummary = "Productive cough with low-grade fever.",
            redFlags = "",
            matchedSymptomCount = 1,
            totalSymptomCount = 2,
            relevanceScore = 1.0,
            matchedSymptomNames = listOf("Fever")
        )

        val evidence = mapOf(
            10L to listOf(
                ConditionSymptomEvidence(10L, 1L, "Fever", "General", 1.5),
                ConditionSymptomEvidence(10L, 2L, "Sore Throat", "ENT", 1.8)
            ),
            11L to listOf(
                ConditionSymptomEvidence(11L, 1L, "Fever", "General", 1.5),
                ConditionSymptomEvidence(11L, 3L, "Productive Cough", "Respiratory", 1.9)
            )
        )

        val ranked = DifferentialRankingEngine.rank(
            candidates = listOf(bronchitis, pharyngitis),
            selectedSymptoms = listOf(fever),
            negativeSymptoms = listOf(cough),
            evidenceByCondition = evidence,
            patientContext = ClinicalPatientContext()
        )

        assertEquals("Acute Bacterial Pharyngitis", ranked.first().condition.name)
        assertEquals(DifferentialConfidenceTier.HIGH, ranked.first().confidenceTier)
        assertTrue(ranked.last().ruledOutSymptoms.contains("Productive Cough"))
        assertTrue(ranked.first().missingKeySymptoms.contains("Sore Throat"))
        assertTrue(ranked.first().decisionSupportLabel.contains("Decision Support", ignoreCase = true))
    }

    @Test
    fun `generateFollowUpQuestions derives splitting discriminators and prioritizes red-flag symptoms`() {
        val fever = BodhiSymptom(1L, "Fever", "fever", "General")
        val condA = BodhiConditionMatch(
            conditionId = 10L,
            name = "Community-Acquired Pneumonia",
            specialty = "Pulmonology",
            clinicalSummary = "Worrisome triage · Acute · Lab: Chest X-Ray.",
            redFlags = "",
            matchedSymptomCount = 1,
            totalSymptomCount = 2,
            relevanceScore = 1.2,
            matchedSymptomNames = listOf("Fever")
        )
        val condB = BodhiConditionMatch(
            conditionId = 11L,
            name = "Viral Upper Respiratory Infection",
            specialty = "General OPD",
            clinicalSummary = "Self-limiting viral illness.",
            redFlags = "",
            matchedSymptomCount = 1,
            totalSymptomCount = 2,
            relevanceScore = 1.2,
            matchedSymptomNames = listOf("Fever")
        )
        val evidence = mapOf(
            10L to listOf(
                ConditionSymptomEvidence(10L, 1L, "Fever", "General", 1.2),
                ConditionSymptomEvidence(10L, 20L, "Shortness of Breath", "Respiratory", 1.9)
            ),
            11L to listOf(
                ConditionSymptomEvidence(11L, 1L, "Fever", "General", 1.2),
                ConditionSymptomEvidence(11L, 21L, "Runny Nose", "ENT", 1.3)
            )
        )

        val ranked = DifferentialRankingEngine.rank(
            candidates = listOf(condA, condB),
            selectedSymptoms = listOf(fever),
            negativeSymptoms = emptyList(),
            evidenceByCondition = evidence,
            patientContext = ClinicalPatientContext()
        )

        val questions = FollowUpQuestionEngine.generate(
            topDifferentials = ranked,
            selectedSymptoms = listOf(fever),
            negativeSymptoms = emptyList(),
            skippedQuestionIds = emptySet(),
            evidenceByCondition = evidence,
            symptomLookupById = mapOf(1L to fever),
            patientContext = ClinicalPatientContext(),
            maxQuestions = 3
        )

        assertTrue(questions.isNotEmpty())
        assertEquals(FollowUpQuestionKind.RED_FLAG_SYMPTOM, questions.first().kind)
        assertTrue(questions.first().prompt.contains("shortness of breath", ignoreCase = true))
        assertTrue(questions.any { it.kind == FollowUpQuestionKind.VITAL_CHECK })

        val sob = BodhiSymptom(20L, "Shortness of Breath", "shortness of breath", "Respiratory")
        val adapted = FollowUpQuestionEngine.generate(
            topDifferentials = ranked,
            selectedSymptoms = listOf(fever),
            negativeSymptoms = listOf(sob),
            skippedQuestionIds = setOf("vital_context_check"),
            evidenceByCondition = evidence,
            symptomLookupById = mapOf(1L to fever, 20L to sob),
            patientContext = ClinicalPatientContext(),
            maxQuestions = 3
        )
        assertTrue(adapted.none { it.targetSymptom?.id == 20L })
        assertTrue(adapted.none { it.id == "vital_context_check" })
        assertTrue(adapted.any { it.targetSymptom?.id == 21L })
    }

    @Test
    fun `buildStructuredPrescriptionItem infers route, frequency, duration, strength and exports clean Rx text`() {
        val generic = SuggestedGeneric(
            id = 100L,
            conditionId = 10L,
            genericName = "Amoxicillin + Clavulanic Acid",
            normalizedGeneric = "amoxicillin clavulanic acid",
            therapyLine = "First-Line",
            dosageNote = "625 mg PO BID for 5–7 days after meals",
            synonymSearchTerms = emptyList()
        )
        val brand = Drug(
            id = 2L,
            externalId = "2",
            name = "Moxikind-CV 625 Tablet",
            priceInr = 168.0,
            isDiscontinued = false,
            manufacturerName = "Mankind Pharma Ltd",
            drugType = "allopathy",
            packSizeLabel = "strip of 10 tablets",
            composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
            compositionParts = emptyList(),
            compositionKey = "amoxycillin+clavulanic acid"
        )

        val defaults = SmartDosingDefaultsEngine.buildDefaults(brand)
        assertEquals("PO (Oral)", defaults.route)
        assertEquals("1-0-1 (BID)", defaults.frequency)

        val item = PrescriptionDraftComposer.buildStructuredItem(generic, brand, "rx_1")
        assertEquals("PO (Oral)", item.route)
        assertEquals("1-0-1 (BID)", item.frequency)
        assertEquals("5–7 days", item.duration)
        assertTrue(item.instructions.contains("After food", ignoreCase = true))
        assertEquals("500mg", item.doseStrength)

        val draft = OpdPrescriptionDraft(
            conditionId = 10L,
            conditionName = "Acute Bacterial Pharyngitis",
            specialty = "ENT",
            isDiagnosisConfirmed = true,
            items = listOf(item),
            investigations = listOf("Throat Swab if recurrent"),
            followUpPlan = "OPD follow-up in 3–5 days",
            isClinicianApproved = true
        )
        val formatted = PrescriptionFormatter.format(
            draft = draft,
            patientContext = ClinicalPatientContext(ageYears = 32, temperatureC = 38.0)
        )
        assertTrue(formatted.contains("Acute Bacterial Pharyngitis"))
        assertTrue(formatted.contains("Moxikind-CV 625 Tablet"))
        assertTrue(formatted.contains("Age: 32y"))
        assertTrue(formatted.contains("Throat Swab if recurrent"))
        assertTrue(formatted.contains("Clinical Decision Support"))
    }

    @Test
    fun `safety and validation engines detect allergy cross-reactivity, duplicate salts, and missing placeholders`() {
        val amoxClav = PrescriptionItem(
            id = "1",
            genericName = "Amoxicillin + Clavulanic Acid",
            brandName = "Augmentin 625 Duo",
            composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
            doseStrength = "625 mg",
            route = "PO (Oral)",
            frequency = "1-0-1 (BID)",
            duration = "5 days",
            instructions = "After food",
            therapyRole = "First-Line"
        )
        val dolo = PrescriptionItem(
            id = "2",
            genericName = "Paracetamol",
            brandName = "Dolo 650",
            composition = "Paracetamol (650mg)",
            doseStrength = "650 mg",
            route = "PO (Oral)",
            frequency = "1-1-1-1 (QID)",
            duration = "3 days",
            instructions = "After food",
            therapyRole = "Symptomatic"
        )
        val zerodolP = PrescriptionItem(
            id = "3",
            genericName = "Aceclofenac + Paracetamol",
            brandName = "Zerodol-P",
            composition = "Aceclofenac (100mg) + Paracetamol (325mg)",
            doseStrength = "[select dose]",
            route = "PO (Oral)",
            frequency = "1-1-1 (TID)",
            duration = "3 days",
            instructions = "After food",
            therapyRole = "Symptomatic",
            isDoseVerifiedByClinician = false
        )

        val alerts = PrescriptionSafetyEngine.Default.evaluatePrescription(
            items = listOf(amoxClav, dolo, zerodolP),
            patientContext = ClinicalPatientContext(knownAllergies = listOf("Penicillin"))
        )

        assertTrue(alerts.any { it.severity == SafetySeverity.CONTRAINDICATION && it.title.contains("Penicillin", ignoreCase = true) })
        assertTrue(alerts.any { it.title.contains("Duplicate", ignoreCase = true) })

        val validation = PrescriptionValidationEngine.validateDraft(
            draft = OpdPrescriptionDraft(
                conditionId = 1L,
                conditionName = "Acute Fever",
                specialty = "General OPD",
                items = listOf(amoxClav, dolo, zerodolP)
            ),
            patientContext = ClinicalPatientContext(knownAllergies = listOf("Penicillin"))
        )
        assertFalse(validation.isValidForApproval)
        assertTrue(validation.blockingErrors.any { it.code == "UNVERIFIED_PLACEHOLDER" })
        assertTrue(validation.warnings.isNotEmpty())
    }
}
