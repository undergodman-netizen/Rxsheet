package com.example.domain.model

data class JanAushadhiItem(
    val srNo: Int,
    val drugCode: String,
    val genericName: String,
    val unitSize: String,
    val mrp: Double,
    val therapeuticGroup: String,
    val groupPriority: Int,
    val isConsumable: Boolean,
    val composition: String,
    val canonicalSaltKey: String,
    val opdDiseases: List<String>,
    val clinicalRole: String,
    val defaultSig: String
) {
    fun toPreviewDrug(syntheticId: Long = -(srNo.toLong() + 100_000L)): Drug = Drug(
        id = syntheticId,
        externalId = "PMBJP-$drugCode",
        name = genericName,
        priceInr = mrp,
        isDiscontinued = false,
        manufacturerName = Drug.JAN_AUSHADHI_MANUFACTURER,
        drugType = therapeuticGroup,
        packSizeLabel = unitSize,
        composition = composition.ifBlank { genericName },
        compositionParts = com.example.domain.text.DrugNormalizer.parseCompositionParts(
            composition.ifBlank { genericName }
        ),
        compositionKey = canonicalSaltKey,
        sourceTag = Drug.SOURCE_JAN_AUSHADHI
    )
}

data class JanAushadhiGroupSummary(
    val name: String,
    val priority: Int,
    val isConsumable: Boolean,
    val count: Int
)

enum class JanAushadhiScopeFilter(val label: String) {
    MEDICINES_ONLY("Medicines"),
    ALL("All"),
    CONSUMABLES_ONLY("Consumables")
}
