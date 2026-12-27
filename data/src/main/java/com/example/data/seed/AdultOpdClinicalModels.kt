package com.example.data.seed

import com.example.domain.clinical.AdultOpdDrug
import com.example.domain.clinical.DaycareDrip
import com.example.domain.clinical.EscalationStep
import com.example.domain.clinical.SafetySwaps
import com.example.domain.clinical.StatInjectable

data class AdultOpdDbDto(
    val schemaVersion: String = "",
    val databaseName: String = "",
    val alignedWith: List<String> = emptyList(),
    val totalConditions: Int = 0,
    val conditions: List<AdultOpdConditionDto> = emptyList()
)

data class AdultOpdConditionDto(
    val conditionId: String = "",
    val icd10Code: String = "",
    val name: String = "",
    val diagnosisName: String = "",
    val category: String = "",
    val subCategory: String = "",
    val specialty: String = "",
    val acuity: String = "",
    val triageNote: String = "",
    val injectableIndication: String = "",
    val targetGroup: String = "",
    val opdFootfallTier: String = "high",
    val bodhiMappingTags: List<String> = emptyList(),
    val aliases: List<String> = emptyList(),
    val searchSynonyms: List<String> = emptyList(),
    val symptoms: List<String> = emptyList(),
    val clinicalTags: List<String> = emptyList(),
    val presentingSymptoms: PresentingSymptomsDto = PresentingSymptomsDto(),
    val triageCheck: TriageCheckDto = TriageCheckDto(),
    val injectablesDaycare: List<InjectablesDaycareItemDto> = emptyList(),
    val injectableSafetyTrap: String = "",
    val injectablesAndDaycare: InjectablesAndDaycareDto = InjectablesAndDaycareDto(),
    val oralLocalRegimen: List<OralLocalRegimenItemDto> = emptyList(),
    val drugs: List<AdultOpdDrugDto> = emptyList(),
    val clinicalGuide: ClinicalGuideDto = ClinicalGuideDto(),
    val escalationLadder: List<EscalationStepDto> = emptyList(),
    val safetySwaps: SafetySwapsDto = SafetySwapsDto(),
    val irrationalFdcsToAvoid: List<String> = emptyList(),
    val pointOfCareTests: List<String> = emptyList(),
    val investigations: InvestigationsDto = InvestigationsDto(),
    val nonPharmacologicalAdvice: List<String> = emptyList(),
    val dietAndHydration: List<String> = emptyList(),
    val followUpTimeline: String = "",
    val precautionsAndRedFlags: List<String> = emptyList(),
    val guidelineRefs: List<String> = emptyList()
) {
    val resolvedName: String
        get() = name.ifBlank { diagnosisName }
}

data class PresentingSymptomsDto(
    val chiefComplaints: List<String> = emptyList(),
    val associatedSymptoms: List<String> = emptyList()
) {
    val summaryText: String
        get() = (chiefComplaints + associatedSymptoms).joinToString(", ")
}

data class TriageCheckDto(
    val vitalsToCheck: List<String> = emptyList(),
    val historyScreen: List<String> = emptyList(),
    val injectableNeed: String = "Not routinely needed",
    val differentialDiagnoses: List<String> = emptyList(),
    val clinicalSummary: String = ""
)

data class InjectablesDaycareItemDto(
    val tier: String = "STAT Relief",
    val genericName: String = "",
    val indianBrands: List<String> = emptyList(),
    val routeDilution: String = "",
    val indication: String = "",
    val canonicalSaltKey: String = "",
    val defaultSelected: Boolean = false
) {
    fun toDomain() = StatInjectable(
        id = "${tier}_${genericName}_${routeDilution}".lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_'),
        tier = tier.ifBlank { "STAT Relief" },
        genericName = genericName,
        saltSearchKeys = canonicalSaltKey.split('|').map { it.trim().lowercase() }.filter { it.isNotEmpty() },
        canonicalSaltKey = canonicalSaltKey,
        brandSamples = indianBrands,
        dose = routeDilution,
        route = tier.ifBlank { "STAT Relief" },
        dilutionAndRate = routeDilution,
        indication = indication,
        contraindications = emptyList(),
        isDefaultSelected = defaultSelected
    )
}

data class OralLocalRegimenItemDto(
    val layer: String = "Primary",
    val genericName: String = "",
    val indianBrands: List<String> = emptyList(),
    val sig: String = "",
    val conditionTag: String? = null,
    val clinicalNote: String = "",
    val canonicalSaltKey: String = "",
    val defaultSelected: Boolean = true
) {
    fun toDomain(sortOrder: Int) = AdultOpdDrug(
        sortOrder = sortOrder,
        layer = layer.ifBlank { "Primary" },
        isDefaultSelected = defaultSelected,
        conditionalTag = conditionTag,
        genericName = genericName,
        saltSearchKeys = canonicalSaltKey.split('|').map { it.trim().lowercase() }.filter { it.isNotEmpty() },
        canonicalSaltKey = canonicalSaltKey,
        brandNameSample = indianBrands.joinToString(" / "),
        formulation = inferFormulationFromSig(sig),
        adultDose = extractDoseStrengthFromGeneric(genericName),
        route = inferRouteFromLayer(layer, sig),
        frequency = sig,
        indianShorthand = sig,
        duration = extractDurationFromSig(sig),
        timingCode = if (sig.contains(" BF", ignoreCase = true) || clinicalNote.contains("before", ignoreCase = true)) "BF" else "AF",
        instructions = clinicalNote,
        therapyRole = layer.ifBlank { "Primary" },
        clinicalNote = clinicalNote,
        clinicalRationale = clinicalNote
    )
}

private val STRENGTH_EXTRACTOR = Regex("(\\d+(?:\\.\\d+)?(?:\\s*[-–/]\\s*\\d+(?:\\.\\d+)?)?\\s*(?:mg|mcg|g|ml|IU|%)(?:/\\S+)?)", RegexOption.IGNORE_CASE)
private val SIG_DURATION_EXTRACTOR = Regex("[×x]\\s*(\\d+(?:\\s*[-–]\\s*\\d+)?\\s*[dwm](?:ays?|eeks?|onths?)?)", RegexOption.IGNORE_CASE)

private fun extractDoseStrengthFromGeneric(genericName: String): String {
    val matches = STRENGTH_EXTRACTOR.findAll(genericName).map { it.value.trim() }.toList()
    return if (matches.isNotEmpty()) matches.joinToString(" + ") else genericName
}

private fun extractDurationFromSig(sig: String): String {
    return SIG_DURATION_EXTRACTOR.find(sig)?.groupValues?.getOrNull(1)?.trim() ?: ""
}

private fun inferFormulationFromSig(sig: String): String {
    val s = sig.trim().lowercase()
    return when {
        s.startsWith("cap.") -> "Capsule"
        s.startsWith("syp.") -> "Syrup"
        s.startsWith("drops") -> "Drops"
        s.startsWith("neb.") -> "Nebulizer Respule"
        s.startsWith("gel") || s.startsWith("cream") || s.startsWith("oint") -> "Topical"
        s.startsWith("spray") || s.startsWith("puff") || s.startsWith("mdi") -> "Inhaler / Spray"
        s.startsWith("gargle") || s.startsWith("mw") -> "Solution / Gargle"
        s.startsWith("sachet") || s.startsWith("ors") -> "Powder / Sachet"
        else -> "Tablet"
    }
}

private fun inferRouteFromLayer(layer: String, sig: String): String {
    val l = layer.lowercase()
    val s = sig.lowercase()
    return when {
        s.contains("eye") -> "Ophthalmic"
        s.contains("ear") -> "Otic"
        s.contains("nostril") || s.contains("nasal") -> "Nasal"
        s.contains("neb") -> "Inhalation / Neb"
        s.contains("puff") || s.contains("inhal") -> "Inhalation"
        l.contains("local") || s.contains("gel") || s.contains("cream") || s.contains("apply") -> "Topical"
        else -> "PO (Oral)"
    }
}

data class ClinicalGuideDto(
    val escalationLadder: String = "",
    val safetySwaps: SafetySwapsDto = SafetySwapsDto(),
    val advice: List<String> = emptyList(),
    val labsIfPersistent: List<String> = emptyList(),
    val followUp: String = "",
    val redFlags: List<String> = emptyList()
)

data class InjectablesAndDaycareDto(
    val statInjectables: List<StatInjectableDto> = emptyList(),
    val daycareDripProtocols: List<DaycareDripDto> = emptyList(),
    val clinicNebulizationOrProcedures: List<String> = emptyList(),
    val shortCourseParenteralSwitch: List<String> = emptyList(),
    val patientExpectationSafeOption: String = "",
    val injectableTrapsToAvoid: List<String> = emptyList()
)

data class StatInjectableDto(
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
    fun toDomain() = StatInjectable(
        id = "${genericName}_${route}_${dose}".lowercase().replace(" ", "_"),
        tier = route.ifBlank { "STAT Relief" },
        genericName = genericName,
        saltSearchKeys = (saltSearchKeys + canonicalSaltKey.split('|'))
            .map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct(),
        canonicalSaltKey = canonicalSaltKey,
        brandSamples = brandSamples,
        dose = dose,
        route = route,
        dilutionAndRate = dilutionAndRate,
        indication = indication,
        contraindications = contraindications,
        isDefaultSelected = isDefaultSelected
    )
}

data class DaycareDripDto(
    val protocolName: String = "",
    val ivFluid: String = "",
    val additives: List<String> = emptyList(),
    val notes: String = ""
) {
    fun toDomain() = DaycareDrip(
        id = "${protocolName}_${ivFluid}".lowercase().replace(" ", "_"),
        protocolName = protocolName,
        ivFluid = ivFluid,
        additives = additives,
        notes = notes
    )
}

data class AdultOpdDrugDto(
    val sortOrder: Int = 1,
    val layer: String = "First-Line",
    val isDefaultSelected: Boolean = true,
    val conditionalTag: String? = null,
    val genericName: String = "",
    val saltSearchKeys: List<String> = emptyList(),
    val canonicalSaltKey: String = "",
    val brandNameSample: String = "",
    val formulation: String = "Tablet",
    val adultDose: String = "",
    val maxDailyCap: String? = null,
    val route: String = "PO (Oral)",
    val frequency: String = "1-0-1 (BID)",
    val indianShorthand: String = "",
    val duration: String = "5 days",
    val timingCode: String = "AF",
    val instructions: String = "After food",
    val therapyRole: String = "",
    val clinicalNote: String = "",
    val clinicalRationale: String = ""
) {
    fun toDomain() = AdultOpdDrug(
        sortOrder = sortOrder,
        layer = layer,
        isDefaultSelected = isDefaultSelected,
        conditionalTag = conditionalTag,
        genericName = genericName,
        saltSearchKeys = (saltSearchKeys + canonicalSaltKey.split('|'))
            .map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct(),
        canonicalSaltKey = canonicalSaltKey,
        brandNameSample = brandNameSample,
        formulation = formulation,
        adultDose = adultDose,
        maxDailyCap = maxDailyCap,
        route = route,
        frequency = frequency,
        indianShorthand = indianShorthand,
        duration = duration,
        timingCode = timingCode,
        instructions = instructions,
        therapyRole = therapyRole,
        clinicalNote = clinicalNote,
        clinicalRationale = clinicalRationale
    )
}

data class EscalationStepDto(
    val step: Int = 1,
    val scenario: String = "",
    val regimen: String = ""
) {
    fun toDomain() = EscalationStep(step = step, scenario = scenario, regimen = regimen)
}

data class SafetySwapsDto(
    val pregnancy: String = "",
    val ckdElderly: String = "",
    val hepaticImpairment: String = "",
    val gastritisPud: String = "",
    val drugAllergy: String = ""
) {
    fun toDomain() = SafetySwaps(
        pregnancy = pregnancy,
        ckdElderly = ckdElderly,
        hepaticImpairment = hepaticImpairment,
        gastritisPud = gastritisPud,
        drugAllergy = drugAllergy
    )
}

data class InvestigationsDto(
    val immediateIfSevere: List<String> = emptyList(),
    val ifPersistent4872h: List<String> = emptyList()
)
