package com.example.domain.search

import com.example.domain.format.ClinicalDisplayFormatter
import com.example.domain.format.DosageFormCategory
import com.example.domain.model.Drug

enum class DosageFormFilterSpec(val label: String) {
    ALL("Form"),
    TABLET_CAPSULE("Tab / Cap"),
    SYRUP_LIQUID("Syrup / Liquid"),
    INJECTION("Injection"),
    TOPICAL("Topical"),
    DROPS("Drops"),
    INHALER("Inhaler");

    fun matches(drug: Drug): Boolean {
        if (this == ALL) return true
        val info = ClinicalDisplayFormatter.classifyDosageForm(drug.name, drug.packSizeLabel)
        return when (this) {
            ALL -> true
            TABLET_CAPSULE -> info.category == DosageFormCategory.ORAL_TABLET ||
                info.category == DosageFormCategory.ORAL_CAPSULE
            SYRUP_LIQUID -> info.category == DosageFormCategory.ORAL_LIQUID
            INJECTION -> info.category == DosageFormCategory.INJECTION
            TOPICAL -> info.category == DosageFormCategory.TOPICAL
            DROPS -> info.category == DosageFormCategory.OPHTHALMIC_OTIC ||
                info.category == DosageFormCategory.NASAL ||
                info.shortLabel == "Drops"
            INHALER -> info.category == DosageFormCategory.INHALATION
        }
    }
}

enum class CompositionFilterSpec(val label: String) {
    ALL("Salt Type"),
    SINGLE_SALT("Single Salt"),
    COMBINATION("Combination");

    fun matches(drug: Drug): Boolean {
        val isCombination = drug.composition.contains("+")
        return when (this) {
            ALL -> true
            SINGLE_SALT -> !isCombination
            COMBINATION -> isCombination
        }
    }
}

enum class DrugSortSpec(val label: String) {
    RELEVANCE("Best Match"),
    PRICE_LOW_TO_HIGH("Lowest MRP"),
    PRICE_HIGH_TO_LOW("Highest MRP"),
    NAME_ASC("Name A–Z")
}

data class DrugFilterCriteria(
    val dosageForm: DosageFormFilterSpec = DosageFormFilterSpec.ALL,
    val composition: CompositionFilterSpec = CompositionFilterSpec.ALL,
    val manufacturer: String? = null,
    val sortOrder: DrugSortSpec = DrugSortSpec.RELEVANCE,
    val janAushadhiOnly: Boolean = false
) {
    val hasActiveFilters: Boolean
        get() = dosageForm != DosageFormFilterSpec.ALL ||
            composition != CompositionFilterSpec.ALL ||
            manufacturer != null ||
            sortOrder != DrugSortSpec.RELEVANCE ||
            janAushadhiOnly
}

data class DrugFilterOutcome(
    val displayedDrugs: List<Drug>,
    val availableManufacturers: List<String>
)

/**
 * Pure domain pipeline for extracting manufacturer facets, applying secondary formulary
 * filters, and sorting drug catalogue results off the UI thread.
 */
object DrugFilterPipeline {

    fun apply(
        baseList: List<Drug>,
        criteria: DrugFilterCriteria
    ): DrugFilterOutcome {
        val manufacturers = baseList
            .map { ClinicalDisplayFormatter.shortenManufacturer(it.manufacturerName) }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }

        val filtered = baseList.filter { drug ->
            (!criteria.janAushadhiOnly || drug.isJanAushadhi) &&
                criteria.dosageForm.matches(drug) &&
                criteria.composition.matches(drug) &&
                (criteria.manufacturer == null ||
                    ClinicalDisplayFormatter.shortenManufacturer(drug.manufacturerName)
                        .equals(criteria.manufacturer, ignoreCase = true))
        }

        val sorted = when (criteria.sortOrder) {
            DrugSortSpec.RELEVANCE -> filtered
            DrugSortSpec.PRICE_LOW_TO_HIGH -> filtered.sortedWith(
                compareBy<Drug> { it.priceInr ?: Double.MAX_VALUE }.thenBy { it.name }
            )
            DrugSortSpec.PRICE_HIGH_TO_LOW -> filtered.sortedWith(
                compareByDescending<Drug> { it.priceInr ?: -1.0 }.thenBy { it.name }
            )
            DrugSortSpec.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
        }

        return DrugFilterOutcome(
            displayedDrugs = sorted,
            availableManufacturers = manufacturers
        )
    }
}
