package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.JanAushadhiItem

@Entity(
    tableName = "jan_aushadhi_items",
    indices = [
        Index(value = ["drug_code"], unique = true),
        Index(value = ["external_id"]),
        Index(value = ["canonical_salt_key"]),
        Index(value = ["is_consumable", "group_priority", "therapeutic_group"])
    ]
)
data class JanAushadhiEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "sr_no")
    val srNo: Int,

    @ColumnInfo(name = "drug_code")
    val drugCode: String,

    @ColumnInfo(name = "external_id")
    val externalId: String,

    @ColumnInfo(name = "generic_name")
    val genericName: String,

    @ColumnInfo(name = "unit_size")
    val unitSize: String,

    @ColumnInfo(name = "mrp")
    val mrp: Double,

    @ColumnInfo(name = "therapeutic_group")
    val therapeuticGroup: String,

    @ColumnInfo(name = "group_priority")
    val groupPriority: Int,

    @ColumnInfo(name = "is_consumable")
    val isConsumable: Int,

    @ColumnInfo(name = "composition")
    val composition: String,

    @ColumnInfo(name = "canonical_salt_key")
    val canonicalSaltKey: String,

    @ColumnInfo(name = "opd_diseases_csv")
    val opdDiseasesCsv: String,

    @ColumnInfo(name = "clinical_role")
    val clinicalRole: String,

    @ColumnInfo(name = "default_sig")
    val defaultSig: String
)

@Fts4(
    contentEntity = JanAushadhiEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61
)
@Entity(tableName = "jan_aushadhi_fts")
data class JanAushadhiFtsEntity(
    @ColumnInfo(name = "generic_name")
    val genericName: String,

    @ColumnInfo(name = "composition")
    val composition: String,

    @ColumnInfo(name = "therapeutic_group")
    val therapeuticGroup: String,

    @ColumnInfo(name = "opd_diseases_csv")
    val opdDiseasesCsv: String,

    @ColumnInfo(name = "drug_code")
    val drugCode: String
)

fun JanAushadhiEntity.toDomain(): JanAushadhiItem = JanAushadhiItem(
    srNo = srNo,
    drugCode = drugCode,
    genericName = genericName,
    unitSize = unitSize,
    mrp = mrp,
    therapeuticGroup = therapeuticGroup,
    groupPriority = groupPriority,
    isConsumable = isConsumable != 0,
    composition = composition,
    canonicalSaltKey = canonicalSaltKey,
    opdDiseases = if (opdDiseasesCsv.isBlank()) {
        emptyList()
    } else {
        opdDiseasesCsv.split('|').map { it.trim() }.filter { it.isNotEmpty() }
    },
    clinicalRole = clinicalRole,
    defaultSig = defaultSig
)

fun JanAushadhiItem.toEntity(): JanAushadhiEntity = JanAushadhiEntity(
    srNo = srNo,
    drugCode = drugCode,
    externalId = "PMBJP-$drugCode",
    genericName = genericName,
    unitSize = unitSize,
    mrp = mrp,
    therapeuticGroup = therapeuticGroup,
    groupPriority = groupPriority,
    isConsumable = if (isConsumable) 1 else 0,
    composition = composition,
    canonicalSaltKey = canonicalSaltKey,
    opdDiseasesCsv = opdDiseases.joinToString("|"),
    clinicalRole = clinicalRole,
    defaultSig = defaultSig
)
