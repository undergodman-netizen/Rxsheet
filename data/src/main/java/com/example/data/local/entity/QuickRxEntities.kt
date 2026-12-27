package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "opd_templates",
    indices = [
        Index(value = ["diagnosis_name"]),
        Index(value = ["use_count"]),
        Index(value = ["is_built_in"])
    ]
)
data class OpdTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "diagnosis_name")
    val diagnosisName: String,

    @ColumnInfo(name = "condition_id")
    val conditionId: Long? = null,

    @ColumnInfo(name = "specialty")
    val specialty: String = "General OPD",

    @ColumnInfo(name = "aliases_csv")
    val aliasesCsv: String = "",

    @ColumnInfo(name = "follow_up_plan")
    val followUpPlan: String = "",

    @ColumnInfo(name = "investigations_csv")
    val investigationsCsv: String = "",

    @ColumnInfo(name = "advice_csv")
    val adviceCsv: String = "",

    @ColumnInfo(name = "use_count", defaultValue = "0")
    val useCount: Int = 0,

    @ColumnInfo(name = "last_used_at", defaultValue = "0")
    val lastUsedAt: Long = 0L,

    @ColumnInfo(name = "is_mine", defaultValue = "0")
    val isMine: Int = 0,

    @ColumnInfo(name = "is_built_in", defaultValue = "1")
    val isBuiltIn: Int = 1,

    @ColumnInfo(name = "case_category", defaultValue = "General OPD")
    val caseCategory: String = "General OPD"
)

@Entity(
    tableName = "template_drugs",
    indices = [
        Index(value = ["template_id"])
    ]
)
data class TemplateDrugEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "template_id")
    val templateId: Long,

    @ColumnInfo(name = "generic_name")
    val genericName: String,

    @ColumnInfo(name = "brand_name")
    val brandName: String,

    @ColumnInfo(name = "dose_strength")
    val doseStrength: String,

    @ColumnInfo(name = "route")
    val route: String = "PO (Oral)",

    @ColumnInfo(name = "frequency")
    val frequency: String,

    @ColumnInfo(name = "duration")
    val duration: String,

    @ColumnInfo(name = "instructions")
    val instructions: String,

    @ColumnInfo(name = "therapy_role")
    val therapyRole: String,

    @ColumnInfo(name = "preferred_brand_id")
    val preferredBrandId: Long? = null,

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0
)

@Entity(tableName = "quick_rx_draft")
data class QuickRxDraftEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,

    @ColumnInfo(name = "patient_name")
    val patientName: String = "",

    @ColumnInfo(name = "draft_json")
    val draftJson: String = "",

    @ColumnInfo(name = "patient_context_json")
    val patientContextJson: String = "",

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "template_edit_patterns",
    indices = [
        Index(value = ["template_id", "edit_signature"], unique = true)
    ]
)
data class TemplateEditPatternEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "template_id")
    val templateId: Long,

    @ColumnInfo(name = "edit_signature")
    val editSignature: String,

    @ColumnInfo(name = "hit_count", defaultValue = "1")
    val hitCount: Int = 1
)
