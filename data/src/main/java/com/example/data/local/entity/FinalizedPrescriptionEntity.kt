package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "finalized_prescriptions",
    indices = [
        Index(value = ["created_at"])
    ]
)
data class FinalizedPrescriptionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "patient_name")
    val patientName: String,
    @ColumnInfo(name = "diagnosis_label")
    val diagnosisLabel: String,
    @ColumnInfo(name = "specialty")
    val specialty: String,
    @ColumnInfo(name = "item_count")
    val itemCount: Int,
    @ColumnInfo(name = "draft_json")
    val draftJson: String,
    @ColumnInfo(name = "patient_context_json")
    val patientContextJson: String,
    @ColumnInfo(name = "formatted_text")
    val formattedText: String
)
