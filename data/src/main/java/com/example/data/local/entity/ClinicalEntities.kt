package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.clinical.ConditionSymptomEvidence
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.BodhiSymptom
import com.example.domain.model.DrugClinicalIndication
import com.example.domain.model.SuggestedGeneric

/**
 * BODHI-S symptom node stored in Room (`bodhi_symptoms`).
 */
@Entity(
    tableName = "bodhi_symptoms",
    indices = [
        Index(value = ["normalized_name"], unique = true),
        Index(value = ["category"])
    ]
)
data class BodhiSymptomEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "variants_csv", defaultValue = "")
    val variantsCsv: String = "",

    @ColumnInfo(name = "condition_count", defaultValue = "0")
    val conditionCount: Int = 0
)

/**
 * BODHI-S & BODHI-M condition node stored in Room (`bodhi_conditions`).
 * Schema v9 adds precomputed [symptomCount], [genericCount], and [subtypeCount]
 * to eliminate correlated COUNT(*) subqueries on every diagnosis query.
 */
@Entity(
    tableName = "bodhi_conditions",
    indices = [
        Index(value = ["normalized_name"], unique = true),
        Index(value = ["specialty"]),
        Index(value = ["parent_condition_norm"])
    ]
)
data class BodhiConditionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,

    @ColumnInfo(name = "specialty")
    val specialty: String,

    @ColumnInfo(name = "clinical_summary")
    val clinicalSummary: String,

    @ColumnInfo(name = "red_flags")
    val redFlags: String,

    @ColumnInfo(name = "triage_level", defaultValue = "")
    val triageLevel: String = "",

    @ColumnInfo(name = "acuity_type", defaultValue = "")
    val acuityType: String = "",

    @ColumnInfo(name = "secondary_specialties", defaultValue = "")
    val secondarySpecialtiesCsv: String = "",

    @ColumnInfo(name = "condition_synonyms", defaultValue = "")
    val conditionSynonymsCsv: String = "",

    @ColumnInfo(name = "parent_condition_norm", defaultValue = "")
    val parentConditionNorm: String = "",

    @ColumnInfo(name = "loinc_labs_csv", defaultValue = "")
    val loincLabsCsv: String = "",

    @ColumnInfo(name = "symptom_count", defaultValue = "0")
    val symptomCount: Int = 0,

    @ColumnInfo(name = "generic_count", defaultValue = "0")
    val genericCount: Int = 0,

    @ColumnInfo(name = "subtype_count", defaultValue = "0")
    val subtypeCount: Int = 0
)

@Fts4(
    contentEntity = BodhiConditionEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61
)
@Entity(tableName = "bodhi_conditions_fts")
data class BodhiConditionFtsEntity(
    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "condition_synonyms")
    val conditionSynonymsCsv: String,

    @ColumnInfo(name = "clinical_summary")
    val clinicalSummary: String,

    @ColumnInfo(name = "specialty")
    val specialty: String
)

/**
 * Weighted symptom-to-condition relationship from BODHI-S (`bodhi_symptom_condition_xref`).
 */
@Entity(
    tableName = "bodhi_symptom_condition_xref",
    primaryKeys = ["symptom_id", "condition_id"],
    indices = [
        Index(value = ["condition_id"]),
        Index(value = ["symptom_id"])
    ]
)
data class BodhiSymptomConditionCrossRef(
    @ColumnInfo(name = "symptom_id")
    val symptomId: Long,

    @ColumnInfo(name = "condition_id")
    val conditionId: Long,

    @ColumnInfo(name = "weight")
    val weight: Double = 1.0,

    @ColumnInfo(name = "sensitivity_weight", defaultValue = "1.0")
    val sensitivityWeight: Double = weight,

    @ColumnInfo(name = "specificity_weight", defaultValue = "1.0")
    val specificityWeight: Double = weight,

    @ColumnInfo(name = "is_strong_predictor", defaultValue = "0")
    val isStrongPredictor: Int = 0,

    @ColumnInfo(name = "variant_modifiers_csv", defaultValue = "")
    val variantModifiersCsv: String = ""
)

/**
 * BODHI-M condition-to-generic molecule treatment regimen row (`bodhi_condition_generics`).
 */
@Entity(
    tableName = "bodhi_condition_generics",
    indices = [
        Index(value = ["condition_id", "normalized_generic"], unique = true),
        Index(value = ["normalized_generic"])
    ]
)
data class BodhiConditionGenericEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "condition_id")
    val conditionId: Long,

    @ColumnInfo(name = "generic_name")
    val genericName: String,

    @ColumnInfo(name = "normalized_generic")
    val normalizedGeneric: String,

    @ColumnInfo(name = "therapy_line")
    val therapyLine: String,

    @ColumnInfo(name = "dosage_note")
    val dosageNote: String,

    @ColumnInfo(name = "therapeutic_class", defaultValue = "")
    val therapeuticClass: String = ""
)

/**
 * Dedicated Synonym Bridge table (`synonym_bridge`) mapping BODHI-M clinical/international
 * generic nomenclature to Indian market salt nomenclature in `drugs`.
 */
@Entity(
    tableName = "synonym_bridge",
    primaryKeys = ["clinical_term", "indian_salt_term"],
    indices = [
        Index(value = ["clinical_term"]),
        Index(value = ["indian_salt_term"])
    ]
)
data class SynonymBridgeEntity(
    @ColumnInfo(name = "clinical_term")
    val clinicalTerm: String,

    @ColumnInfo(name = "indian_salt_term")
    val indianSaltTerm: String
)

data class ConditionMatchTuple(
    @ColumnInfo(name = "condition_id")
    val conditionId: Long,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "specialty")
    val specialty: String,

    @ColumnInfo(name = "clinical_summary")
    val clinicalSummary: String,

    @ColumnInfo(name = "red_flags")
    val redFlags: String,

    @ColumnInfo(name = "matched_symptom_count")
    val matchedSymptomCount: Int,

    @ColumnInfo(name = "total_symptom_count")
    val totalSymptomCount: Int,

    @ColumnInfo(name = "relevance_score")
    val relevanceScore: Double,

    @ColumnInfo(name = "matched_symptom_names")
    val matchedSymptomNamesCsv: String?,

    @ColumnInfo(name = "triage_level")
    val triageLevel: String = "",

    @ColumnInfo(name = "acuity_type")
    val acuityType: String = "",

    @ColumnInfo(name = "secondary_specialties")
    val secondarySpecialtiesCsv: String = "",

    @ColumnInfo(name = "condition_synonyms")
    val conditionSynonymsCsv: String = "",

    @ColumnInfo(name = "parent_condition_norm")
    val parentConditionNorm: String = "",

    @ColumnInfo(name = "loinc_labs_csv")
    val loincLabsCsv: String = "",

    @ColumnInfo(name = "subtype_count")
    val subtypeCount: Int = 0
)

data class ConditionGenericWithSynonymRow(
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "condition_id")
    val conditionId: Long,

    @ColumnInfo(name = "generic_name")
    val genericName: String,

    @ColumnInfo(name = "normalized_generic")
    val normalizedGeneric: String,

    @ColumnInfo(name = "therapy_line")
    val therapyLine: String,

    @ColumnInfo(name = "dosage_note")
    val dosageNote: String,

    @ColumnInfo(name = "therapeutic_class")
    val therapeuticClass: String = "",

    @ColumnInfo(name = "bridged_terms_csv")
    val bridgedTermsCsv: String?
)

data class ConditionSymptomEvidenceTuple(
    @ColumnInfo(name = "condition_id")
    val conditionId: Long,

    @ColumnInfo(name = "symptom_id")
    val symptomId: Long,

    @ColumnInfo(name = "symptom_name")
    val symptomName: String,

    @ColumnInfo(name = "symptom_category")
    val symptomCategory: String,

    @ColumnInfo(name = "weight")
    val weight: Double,

    @ColumnInfo(name = "sensitivity_weight")
    val sensitivityWeight: Double = weight,

    @ColumnInfo(name = "specificity_weight")
    val specificityWeight: Double = weight,

    @ColumnInfo(name = "is_strong_predictor")
    val isStrongPredictor: Int = 0,

    @ColumnInfo(name = "variant_modifiers_csv")
    val variantModifiersCsv: String = ""
)

data class DrugIndicationTuple(
    @ColumnInfo(name = "condition_id")
    val conditionId: Long,

    @ColumnInfo(name = "condition_name")
    val conditionName: String,

    @ColumnInfo(name = "specialty")
    val specialty: String,

    @ColumnInfo(name = "triage_level")
    val triageLevel: String,

    @ColumnInfo(name = "generic_name")
    val genericName: String,

    @ColumnInfo(name = "therapy_line")
    val therapyLine: String,

    @ColumnInfo(name = "therapeutic_class")
    val therapeuticClass: String,

    @ColumnInfo(name = "dosage_note")
    val dosageNote: String,

    @ColumnInfo(name = "loinc_labs_csv")
    val loincLabsCsv: String
)

private fun parsePipeCsv(csv: String?): List<String> {
    if (csv.isNullOrBlank()) return emptyList()
    return csv.split('|').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}

fun BodhiSymptomEntity.toDomain(): BodhiSymptom = BodhiSymptom(
    id = id,
    name = name,
    normalizedName = normalizedName,
    category = category,
    variants = parsePipeCsv(variantsCsv)
)

fun ConditionMatchTuple.toDomain(): BodhiConditionMatch = BodhiConditionMatch(
    conditionId = conditionId,
    name = name,
    specialty = specialty,
    clinicalSummary = clinicalSummary,
    redFlags = redFlags,
    matchedSymptomCount = matchedSymptomCount,
    totalSymptomCount = totalSymptomCount,
    relevanceScore = relevanceScore,
    matchedSymptomNames = matchedSymptomNamesCsv
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.distinct()
        .orEmpty(),
    triageLevel = triageLevel,
    acuityType = acuityType,
    secondarySpecialties = parsePipeCsv(secondarySpecialtiesCsv),
    conditionSynonyms = parsePipeCsv(conditionSynonymsCsv),
    parentConditionNorm = parentConditionNorm.takeIf { it.isNotBlank() },
    loincLabs = parsePipeCsv(loincLabsCsv),
    subtypeCount = subtypeCount
)

fun ConditionGenericWithSynonymRow.toDomain(): SuggestedGeneric {
    val bridged = bridgedTermsCsv
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()
    val allTerms = (bridged + normalizedGeneric).distinct()
    return SuggestedGeneric(
        id = id,
        conditionId = conditionId,
        genericName = genericName,
        normalizedGeneric = normalizedGeneric,
        therapyLine = therapyLine,
        dosageNote = dosageNote,
        synonymSearchTerms = allTerms,
        therapeuticClass = therapeuticClass
    )
}

fun ConditionSymptomEvidenceTuple.toDomain(): ConditionSymptomEvidence =
    ConditionSymptomEvidence(
        conditionId = conditionId,
        symptomId = symptomId,
        symptomName = symptomName,
        symptomCategory = symptomCategory,
        weight = weight,
        sensitivityWeight = sensitivityWeight,
        specificityWeight = specificityWeight,
        isStrongPredictor = isStrongPredictor != 0,
        variantModifiers = parsePipeCsv(variantModifiersCsv)
    )

fun DrugIndicationTuple.toDomain(): DrugClinicalIndication =
    DrugClinicalIndication(
        conditionId = conditionId,
        conditionName = conditionName,
        specialty = specialty,
        triageLevel = triageLevel,
        genericName = genericName,
        therapyLine = therapyLine,
        therapeuticClass = therapeuticClass,
        dosageNote = dosageNote,
        loincLabs = parsePipeCsv(loincLabsCsv)
    )
