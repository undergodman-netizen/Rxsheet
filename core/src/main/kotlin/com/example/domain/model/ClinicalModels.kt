package com.example.domain.model

/**
 * Stage 1 of the BODHI Clinical Funnel: Symptom node in the BODHI-S graph.
 */
data class BodhiSymptom(
    val id: Long,
    val name: String,
    val normalizedName: String,
    val category: String,
    val variants: List<String> = emptyList(),
    val selectedVariant: String? = null
) {
    /**
     * Human-readable chip label including the selected clinical variant when present.
     */
    val displayLabel: String
        get() = if (selectedVariant.isNullOrBlank()) name else "$name · $selectedVariant"
}

/**
 * Stage 2 of the BODHI Clinical Funnel: Ranked Condition/Differential match
 * returned when one or more symptoms are selected or when searched directly in Diagnosis mode.
 *
 * Enriched with full BODHI-S & BODHI-M node metadata:
 * - [triageLevel]: Structured BODHI-S triage tier (`EMERGENCY`, `WORRISOME`, `OPD_MANAGED`)
 * - [acuityType]: Clinical presentation acuity (`Acute`, `Chronic`, `Recurrent / Episodic`)
 * - [secondarySpecialties]: Referral / co-managing specialties from `edges_treated_by`
 * - [conditionSynonyms]: Alternative clinical / ICD / vernacular names from `nodes_concept`
 * - [parentConditionNorm]: Normalized parent condition name from `edges_child_of` (`null` if root)
 * - [loincLabs]: Structured LOINC investigation panel from `edges_monitored_by`
 * - [subtypeCount]: Number of SNOMED `CHILD_OF` subtypes available for refinement in Stage 3
 */
data class BodhiConditionMatch(
    val conditionId: Long,
    val name: String,
    val specialty: String,
    val clinicalSummary: String,
    val redFlags: String,
    val matchedSymptomCount: Int,
    val totalSymptomCount: Int,
    val relevanceScore: Double,
    val matchedSymptomNames: List<String> = emptyList(),
    val triageLevel: String = "",
    val acuityType: String = "",
    val secondarySpecialties: List<String> = emptyList(),
    val conditionSynonyms: List<String> = emptyList(),
    val parentConditionNorm: String? = null,
    val loincLabs: List<String> = emptyList(),
    val subtypeCount: Int = 0
)

/**
 * Stage 3 of the BODHI Clinical Funnel: Recommended Generic Molecule from BODHI-M
 * for a selected condition, paired with any mapped `synonym_bridge` terms and
 * structured `therapeuticClass` for shift-left safety & 1-tap safe class substitution.
 */
data class SuggestedGeneric(
    val id: Long,
    val conditionId: Long,
    val genericName: String,
    val normalizedGeneric: String,
    val therapyLine: String,
    val dosageNote: String,
    val synonymSearchTerms: List<String>,
    val therapeuticClass: String = ""
)

/**
 * Reverse Drug-to-BODHI-M clinical indication & LOINC monitoring record
 * resolved from a drug's active generic composition via `synonym_bridge`.
 */
data class DrugClinicalIndication(
    val conditionId: Long,
    val conditionName: String,
    val specialty: String,
    val triageLevel: String,
    val genericName: String,
    val therapyLine: String,
    val therapeuticClass: String,
    val dosageNote: String,
    val loincLabs: List<String> = emptyList(),
    val opdTemplateId: Long? = null
)

/**
 * Bidirectional clinical cross-link target connecting Indian OPD Protocols,
 * BODHI-S/M conditions, Drug Formulary monographs, and Jan Aushadhi generics.
 */
sealed interface CrossLinkTarget {
    val label: String

    data class OpdProtocol(
        val templateId: Long,
        override val label: String
    ) : CrossLinkTarget

    data class BodhiCondition(
        val conditionId: Long,
        override val label: String
    ) : CrossLinkTarget
}

/**
 * Explains how a BODHI-M generic term resolved to Indian market brand records
 * inside `RxSheet` (`drugs` table).
 */
enum class BrandResolutionStrategy {
    /** Matched via explicit `synonym_bridge` entry (e.g. Paracetamol -> Acetaminophen). */
    SYNONYM_BRIDGE,

    /** Matched directly against normalized `composition` in `drugs`. */
    DIRECT_COMPOSITION,

    /** Matched via token prefix / multi-salt partial token fallback. */
    FUZZY_TOKEN,

    /** No matching brand found in the currently loaded drug catalogue. */
    NONE
}

/**
 * Stage 4 of the BODHI Clinical Funnel: Concrete Indian market brands resolved
 * from the local 250k+ `drugs` database for a selected [SuggestedGeneric].
 */
data class GenericBrandResolution(
    val generic: SuggestedGeneric,
    val matchedSearchTerm: String,
    val strategy: BrandResolutionStrategy,
    val brands: List<Drug>
)

/**
 * Supported external BODHI CSV dataset types for user-supplied knowledge graph imports.
 */
enum class BodhiDatasetType(
    val displayTitle: String,
    val subtitle: String,
    val expectedHeadersHint: String
) {
    SYMPTOM_CONDITION_LINKS(
        displayTitle = "BODHI-S (Symptom → Condition)",
        subtitle = "Maps clinical symptoms to differential conditions with weights & red flags",
        expectedHeadersHint = "symptom, condition, specialty, weight, category, summary, red_flags"
    ),
    CONDITION_GENERIC_LINKS(
        displayTitle = "BODHI-M (Condition → Generic Regimen)",
        subtitle = "Maps diagnosed conditions to first-line/adjunct generic molecules & dosing notes",
        expectedHeadersHint = "condition, generic, therapy_line, dosage_note, specialty"
    ),
    SYNONYM_BRIDGE(
        displayTitle = "Synonym Bridge (Clinical → Indian Salt)",
        subtitle = "Maps international/clinical generic names to Indian market salt nomenclature",
        expectedHeadersHint = "clinical_term, indian_salt_term"
    );

    val label: String get() = displayTitle

    companion object {
        val BODHI_S: BodhiDatasetType get() = SYMPTOM_CONDITION_LINKS
        val BODHI_M: BodhiDatasetType get() = CONDITION_GENERIC_LINKS
    }
}

/**
 * Live count of conditions indexed per clinical specialty in BODHI-M.
 */
data class SpecialtyConditionCount(
    val specialty: String,
    val count: Int
)

/**
 * Summary counts for the local BODHI clinical graph and synonym bridge.
 */
data class ClinicalGraphStats(
    val symptomCount: Int = 0,
    val conditionCount: Int = 0,
    val genericMappingCount: Int = 0,
    val synonymBridgeCount: Int = 0,
    val sourceName: String = "Bundled BODHI V4 + Indian OPD Pack",
    val isSeeded: Boolean = true
) {
    val synonymCount: Int get() = synonymBridgeCount
}

typealias BodhiGraphSummary = ClinicalGraphStats

/**
 * Progress states emitted when importing a BODHI CSV dataset.
 */
sealed interface BodhiImportProgress {
    data object Idle : BodhiImportProgress

    data class Running(
        val datasetType: BodhiDatasetType = BodhiDatasetType.SYMPTOM_CONDITION_LINKS,
        val processedRows: Int = 0,
        val importedRecords: Int = 0,
        val skippedRows: Int = 0,
        val stageLabel: String = "Merging ${datasetType.displayTitle} rows…",
        val progressFraction: Float? = null
    ) : BodhiImportProgress {
        val rowsProcessed: Int get() = processedRows
        val rowsSkipped: Int get() = skippedRows
    }

    data class Completed(
        val datasetType: BodhiDatasetType = BodhiDatasetType.SYMPTOM_CONDITION_LINKS,
        val totalProcessedRows: Int = 0,
        val importedRecords: Int = 0,
        val skippedRows: Int = 0,
        val durationMs: Long = 0L,
        val fileName: String = datasetType.displayTitle
    ) : BodhiImportProgress {
        val rowsImported: Int get() = importedRecords
        val rowsSkipped: Int get() = skippedRows
    }

    data class Failed(
        val message: String
    ) : BodhiImportProgress
}

