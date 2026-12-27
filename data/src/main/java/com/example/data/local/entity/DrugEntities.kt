package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.csv.CsvRowDraft
import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.DosageFormCategory
import com.example.domain.model.Drug
import com.example.domain.text.DrugNormalizer

object DrugDosageFormCode {
    const val TABLET_CAPSULE = "TABLET_CAPSULE"
    const val SYRUP_LIQUID = "SYRUP_LIQUID"
    const val ORAL_DROPS = "ORAL_DROPS"
    const val INJECTION = "INJECTION"
    const val TOPICAL = "TOPICAL"
    const val DROPS = "DROPS"
    const val INHALER = "INHALER"
    const val OTHER = "OTHER"

    fun classify(name: String, packSizeLabel: String): String {
        val info = ClinicalDisplayFormatter.classifyDosageForm(name, packSizeLabel)
        return when (info.category) {
            DosageFormCategory.INJECTION -> INJECTION
            DosageFormCategory.INHALATION -> INHALER
            DosageFormCategory.OPHTHALMIC_OTIC, DosageFormCategory.NASAL -> DROPS
            DosageFormCategory.TOPICAL -> TOPICAL
            DosageFormCategory.ORAL_LIQUID -> if (info.shortLabel == "Drops") ORAL_DROPS else SYRUP_LIQUID
            DosageFormCategory.ORAL_TABLET, DosageFormCategory.ORAL_CAPSULE -> TABLET_CAPSULE
            DosageFormCategory.OTHER -> OTHER
        }
    }

    fun isCombinationFlag(composition: String): Int = if (composition.contains('+')) 1 else 0
}

@Entity(
    tableName = "drugs",
    indices = [
        Index(value = ["name_norm"]),
        Index(value = ["composition_norm"]),
        Index(value = ["external_id"]),
        Index(value = ["source_tag", "is_discontinued"]),
        Index(value = ["composition_key", "is_discontinued", "price_inr"]),
        Index(value = ["dosage_form_code", "is_discontinued"]),
        Index(value = ["is_combination", "is_discontinued"]),
        Index(value = ["is_discontinued", "price_inr"])
    ]
)
data class DrugEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "external_id")
    val externalId: String? = null,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "name_norm")
    val nameNorm: String,
    @ColumnInfo(name = "price_inr")
    val priceInr: Double?,
    @ColumnInfo(name = "is_discontinued")
    val isDiscontinued: Boolean,
    @ColumnInfo(name = "manufacturer_name")
    val manufacturerName: String,
    @ColumnInfo(name = "drug_type")
    val drugType: String,
    @ColumnInfo(name = "pack_size_label")
    val packSizeLabel: String,
    @ColumnInfo(name = "composition")
    val composition: String,
    @ColumnInfo(name = "composition_norm")
    val compositionNorm: String,
    @ColumnInfo(name = "composition_key")
    val compositionKey: String,
    @ColumnInfo(name = "source_tag")
    val sourceTag: String = Drug.SOURCE_SEED,
    @ColumnInfo(name = "dosage_form_code", defaultValue = "OTHER")
    val dosageFormCode: String = DrugDosageFormCode.classify(name, packSizeLabel),
    @ColumnInfo(name = "is_combination", defaultValue = "0")
    val isCombination: Int = DrugDosageFormCode.isCombinationFlag(composition)
)

@Fts4(
    contentEntity = DrugEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61
)
@Entity(tableName = "drugs_fts")
data class DrugFtsEntity(
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "composition")
    val composition: String,
    @ColumnInfo(name = "manufacturer_name")
    val manufacturerName: String
)

@Entity(
    tableName = "recent_drugs",
    indices = [Index(value = ["last_viewed_at"])]
)
data class RecentDrugEntity(
    @PrimaryKey
    @ColumnInfo(name = "drug_id")
    val drugId: Long,
    @ColumnInfo(name = "last_viewed_at")
    val lastViewedAt: Long,
    @ColumnInfo(name = "view_count")
    val viewCount: Int
)

@Entity(tableName = "catalog_meta")
data class CatalogMetaEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = 1,
    @ColumnInfo(name = "total_count")
    val totalCount: Int,
    @ColumnInfo(name = "active_count")
    val activeCount: Int,
    @ColumnInfo(name = "source_name")
    val sourceName: String,
    @ColumnInfo(name = "last_imported_at")
    val lastImportedAt: Long?,
    @ColumnInfo(name = "is_seeded")
    val isSeeded: Boolean,
    @ColumnInfo(name = "bundled_version", defaultValue = "0")
    val bundledVersion: Int = 0,
    @ColumnInfo(name = "is_ready", defaultValue = "1")
    val isReady: Boolean = true,
    @ColumnInfo(name = "is_custom_import", defaultValue = "0")
    val isCustomImport: Boolean = false,
    @ColumnInfo(name = "bodhi_pack_version", defaultValue = "0")
    val bodhiPackVersion: Int = 0
)

data class DrugWithRecentTuple(
    @Embedded val drug: DrugEntity,
    @ColumnInfo(name = "last_viewed_at") val lastViewedAt: Long?,
    @ColumnInfo(name = "view_count") val viewCount: Int?
)

fun DrugWithRecentTuple.toDomain(): Drug = drug.toDomain(
    lastViewedAt = lastViewedAt,
    viewCount = viewCount ?: 0
)

fun DrugEntity.toDomain(
    lastViewedAt: Long? = null,
    viewCount: Int = 0
): Drug = Drug(
    id = id,
    externalId = externalId,
    name = name,
    priceInr = priceInr,
    isDiscontinued = isDiscontinued,
    manufacturerName = manufacturerName,
    drugType = drugType,
    packSizeLabel = packSizeLabel,
    composition = composition,
    compositionParts = DrugNormalizer.parseCompositionParts(composition),
    compositionKey = compositionKey,
    sourceTag = sourceTag,
    lastViewedAt = lastViewedAt,
    viewCount = viewCount
)

fun CsvRowDraft.toEntity(): DrugEntity = DrugEntity(
    externalId = externalId,
    name = name,
    nameNorm = nameNorm,
    priceInr = priceInr,
    isDiscontinued = isDiscontinued,
    manufacturerName = manufacturerName,
    drugType = drugType,
    packSizeLabel = packSizeLabel,
    composition = composition,
    compositionNorm = compositionNorm,
    compositionKey = compositionKey,
    sourceTag = sourceTag,
    dosageFormCode = DrugDosageFormCode.classify(name, packSizeLabel),
    isCombination = DrugDosageFormCode.isCombinationFlag(composition)
)
