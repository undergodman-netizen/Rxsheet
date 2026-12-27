package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "adult_opd_protocols",
    indices = [
        Index(value = ["condition_key"], unique = true),
        Index(value = ["specialty"]),
        Index(value = ["case_category"]),
        Index(value = ["use_count"])
    ]
)
data class AdultOpdProtocolEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Long,

    @ColumnInfo(name = "condition_key")
    val conditionKey: String,

    @ColumnInfo(name = "condition_id")
    val conditionId: Long,

    @ColumnInfo(name = "diagnosis_name")
    val diagnosisName: String,

    @ColumnInfo(name = "icd10_code")
    val icd10Code: String,

    @ColumnInfo(name = "specialty")
    val specialty: String,

    @ColumnInfo(name = "case_category")
    val caseCategory: String,

    @ColumnInfo(name = "sub_category")
    val subCategory: String,

    @ColumnInfo(name = "opd_footfall_tier")
    val opdFootfallTier: String,

    @ColumnInfo(name = "use_count")
    val useCount: Int,

    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long,

    @ColumnInfo(name = "aliases_csv")
    val aliasesCsv: String,

    @ColumnInfo(name = "presenting_symptoms")
    val presentingSymptoms: String,

    @ColumnInfo(name = "payload_json")
    val payloadJson: String
)

@Fts4(
    contentEntity = AdultOpdProtocolEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61
)
@Entity(tableName = "adult_opd_protocols_fts")
data class AdultOpdProtocolFtsEntity(
    @ColumnInfo(name = "diagnosis_name")
    val diagnosisName: String,

    @ColumnInfo(name = "icd10_code")
    val icd10Code: String,

    @ColumnInfo(name = "aliases_csv")
    val aliasesCsv: String,

    @ColumnInfo(name = "presenting_symptoms")
    val presentingSymptoms: String,

    @ColumnInfo(name = "specialty")
    val specialty: String,

    @ColumnInfo(name = "case_category")
    val caseCategory: String
)
