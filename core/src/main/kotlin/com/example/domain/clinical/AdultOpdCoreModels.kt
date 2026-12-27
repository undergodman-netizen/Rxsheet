package com.example.domain.clinical

data class StatInjectable(
    val id: String = "",
    val tier: String = "STAT Relief",
    val genericName: String = "",
    val saltSearchKeys: List<String> = emptyList(),
    val canonicalSaltKey: String = "",
    val brandSamples: List<String> = emptyList(),
    val dose: String = "",
    val route: String = "",
    val dilutionAndRate: String = "",
    val indication: String = "",
    val contraindications: List<String> = emptyList(),
    val isDefaultSelected: Boolean = false
) {
    val primaryBrandSample: String
        get() = brandSamples.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: genericName

    val resolvedSaltSearchKeys: List<String>
        get() = (saltSearchKeys + canonicalSaltKey.split('|'))
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun toTemplateDrug(): TemplateDrug {
        val routeText = dilutionAndRate.ifBlank {
            listOf(route, dose).filter { it.isNotBlank() }.joinToString(" · ")
        }
        return TemplateDrug(
            genericName = genericName,
            brandName = primaryBrandSample,
            brandSampleFull = brandSamples.joinToString(" / ").ifBlank { primaryBrandSample },
            formulation = "Injection / Daycare",
            layer = tier.ifBlank { "STAT Relief" },
            doseStrength = dose.ifBlank { routeText },
            route = route.ifBlank { tier },
            frequency = "STAT",
            duration = "1 dose",
            instructions = listOf(routeText, indication).filter { it.isNotBlank() }.joinToString(" — "),
            therapyRole = tier.ifBlank { "STAT Relief" },
            indianShorthand = routeText,
            clinicalNote = indication,
            clinicalRationale = indication,
            isDefaultSelected = isDefaultSelected,
            conditionalTag = indication.takeIf { it.isNotBlank() },
            saltSearchKeys = resolvedSaltSearchKeys,
            canonicalSaltKey = canonicalSaltKey
        )
    }
}

data class DaycareDrip(
    val id: String = "",
    val tier: String = "Daycare Drip",
    val protocolName: String = "",
    val ivFluid: String = "",
    val additives: List<String> = emptyList(),
    val notes: String = "",
    val canonicalSaltKey: String = ""
) {
    fun toTemplateDrug(): TemplateDrug {
        val brandDisplay = additives.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: protocolName
        val keys = canonicalSaltKey.split('|')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
        return TemplateDrug(
            genericName = protocolName,
            brandName = brandDisplay,
            brandSampleFull = additives.joinToString(" + ").ifBlank { protocolName },
            formulation = "IV Infusion",
            layer = tier,
            doseStrength = ivFluid,
            route = "IV Infusion",
            frequency = "STAT",
            duration = "Daycare",
            instructions = notes.ifBlank { ivFluid },
            therapyRole = tier,
            indianShorthand = ivFluid,
            clinicalNote = notes,
            clinicalRationale = notes,
            isDefaultSelected = false,
            saltSearchKeys = keys.ifEmpty { listOf(protocolName.lowercase()) },
            canonicalSaltKey = canonicalSaltKey
        )
    }
}

data class AdultOpdDrug(
    val sortOrder: Int = 0,
    val layer: String = "Primary",
    val isDefaultSelected: Boolean = true,
    val conditionalTag: String? = null,
    val genericName: String = "",
    val saltSearchKeys: List<String> = emptyList(),
    val canonicalSaltKey: String = "",
    val brandNameSample: String = "",
    val formulation: String = "",
    val adultDose: String = "",
    val maxDailyCap: String? = null,
    val route: String = "PO",
    val frequency: String = "OD",
    val indianShorthand: String = "",
    val duration: String = "5 days",
    val timingCode: String = "OD_AF",
    val instructions: String = "",
    val therapyRole: String = "",
    val clinicalNote: String = "",
    val clinicalRationale: String = ""
) {
    val primaryBrandName: String
        get() = brandNameSample.split("/").firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: genericName
}

data class EscalationStep(
    val step: Int = 1,
    val scenario: String = "",
    val regimen: String = ""
)

data class SafetySwaps(
    val pregnancy: String = "",
    val ckdElderly: String = "",
    val hepaticImpairment: String = "",
    val gastritisPud: String = "",
    val drugAllergy: String = ""
) {
    val hasAnyContent: Boolean
        get() = pregnancy.isNotBlank() ||
            ckdElderly.isNotBlank() ||
            hepaticImpairment.isNotBlank() ||
            gastritisPud.isNotBlank() ||
            drugAllergy.isNotBlank()
}
