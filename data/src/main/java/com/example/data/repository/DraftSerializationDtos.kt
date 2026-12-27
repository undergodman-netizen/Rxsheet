package com.example.data.repository

import com.example.domain.clinical.AdultOpdDrug
import com.example.domain.clinical.BiologicalSex
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.ConfirmedDiagnosisEntry
import com.example.domain.clinical.DaycareDrip
import com.example.domain.clinical.EscalationStep
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.SafetyAlert
import com.example.domain.clinical.SafetySeverity
import com.example.domain.clinical.SafetySwaps
import com.example.domain.clinical.StatInjectable
import com.example.domain.clinical.TemplateDrug
import kotlinx.serialization.Serializable

@Serializable
internal data class ClinicalPatientContextDto(
    val ageYears: Int? = null,
    val sex: String = BiologicalSex.UNSPECIFIED.name,
    val weightKg: Double? = null,
    val isPregnant: Boolean = false,
    val isLactating: Boolean = false,
    val hasRenalImpairment: Boolean = false,
    val knownAllergies: List<String> = emptyList(),
    val chronicComorbidities: List<String> = emptyList(),
    val temperatureC: Double? = null,
    val spo2Percent: Int? = null,
    val heartRateBpm: Int? = null,
    val systolicBp: Int? = null,
    val diastolicBp: Int? = null
)

@Serializable
internal data class ConfirmedDiagnosisEntryDto(
    val conditionId: Long = 0L,
    val conditionName: String = "",
    val specialty: String = "",
    val isConfirmed: Boolean = true
)

@Serializable
internal data class PrescriptionItemDto(
    val id: String = "",
    val genericName: String = "",
    val brandName: String = "",
    val brandId: Long? = null,
    val composition: String = "",
    val doseStrength: String = "",
    val route: String = "",
    val frequency: String = "",
    val duration: String = "",
    val instructions: String = "",
    val therapyRole: String = "",
    val mrpFormatted: String? = null,
    val isDoseVerifiedByClinician: Boolean = true,
    val formulation: String = "",
    val layer: String = "Primary",
    val indianShorthand: String = "",
    val timingCode: String = "",
    val maxDailyCap: String? = null,
    val clinicalRationale: String = "",
    val conditionalTag: String? = null,
    val saltSearchKeys: List<String> = emptyList(),
    val isStatInjectable: Boolean = false,
    val dilutionAndRate: String = "",
    val contraindications: List<String> = emptyList(),
    val protocolSortOrder: Int = 0
)

@Serializable
internal data class TemplateDrugDto(
    val genericName: String = "",
    val brandName: String = "",
    val doseStrength: String = "",
    val route: String = "",
    val frequency: String = "",
    val duration: String = "",
    val instructions: String = "",
    val therapyRole: String = "",
    val preferredBrandId: Long? = null,
    val brandSampleFull: String = "",
    val formulation: String = "",
    val layer: String = "Primary",
    val timingCode: String = "",
    val indianShorthand: String = "",
    val maxDailyCap: String? = null,
    val clinicalRationale: String = "",
    val isDefaultSelected: Boolean = true,
    val conditionalTag: String? = null,
    val saltSearchKeys: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val canonicalSaltKey: String = "",
    val clinicalNote: String = ""
)

@Serializable
internal data class StatInjectableDto(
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
)

@Serializable
internal data class DaycareDripDto(
    val id: String = "",
    val tier: String = "Daycare Drip",
    val protocolName: String = "",
    val ivFluid: String = "",
    val additives: List<String> = emptyList(),
    val notes: String = "",
    val canonicalSaltKey: String = ""
)

@Serializable
internal data class AdultOpdDrugPayloadDto(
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
)

@Serializable
internal data class SafetySwapsDto(
    val pregnancy: String = "",
    val ckdElderly: String = "",
    val hepaticImpairment: String = "",
    val gastritisPud: String = "",
    val drugAllergy: String = ""
)

@Serializable
internal data class EscalationStepDto(
    val step: Int = 1,
    val scenario: String = "",
    val regimen: String = ""
)

@Serializable
internal data class SafetyAlertDto(
    val id: String = "",
    val severity: String = SafetySeverity.WARNING.name,
    val title: String = "",
    val detail: String = "",
    val offendingDrugs: List<String> = emptyList()
)

@Serializable
internal data class OpdPrescriptionDraftDto(
    val conditionId: Long = 0L,
    val conditionName: String = "",
    val specialty: String = "",
    val isDiagnosisConfirmed: Boolean = false,
    val additionalDiagnoses: List<ConfirmedDiagnosisEntryDto> = emptyList(),
    val items: List<PrescriptionItemDto> = emptyList(),
    val conditionalDrugs: List<TemplateDrugDto> = emptyList(),
    val statInjectables: List<StatInjectableDto> = emptyList(),
    val selectedStatInjectableIds: List<String> = emptyList(),
    val daycareDrips: List<DaycareDripDto> = emptyList(),
    val selectedDaycareDripIds: List<String> = emptyList(),
    val clinicProcedures: List<String> = emptyList(),
    val selectedClinicProcedures: List<String> = emptyList(),
    val shortCourseParenteralSwitch: List<String> = emptyList(),
    val patientExpectationSafeOption: String = "",
    val injectableTrapsToAvoid: List<String> = emptyList(),
    val safetySwaps: SafetySwapsDto? = null,
    val irrationalFdcsToAvoid: List<String> = emptyList(),
    val pointOfCareTests: List<String> = emptyList(),
    val immediateInvestigations: List<String> = emptyList(),
    val persistentInvestigations: List<String> = emptyList(),
    val escalationLadder: List<EscalationStepDto> = emptyList(),
    val triageVitals: List<String> = emptyList(),
    val historyScreen: List<String> = emptyList(),
    val differentialDiagnoses: List<String> = emptyList(),
    val clinicalSummary: String = "",
    val presentingSymptomsSummary: String = "",
    val icd10Code: String = "",
    val subCategory: String = "",
    val opdFootfallTier: String = "",
    val injectableNeed: String = "Not routinely needed",
    val guidelineRefs: List<String> = emptyList(),
    val investigations: List<String> = emptyList(),
    val nonPharmacologicalAdvice: List<String> = emptyList(),
    val dietAndHydration: List<String> = emptyList(),
    val precautionsAndRedFlags: List<String> = emptyList(),
    val followUpPlan: String = "Review in 3–5 days or earlier if red-flag symptoms appear.",
    val safetyAlerts: List<SafetyAlertDto> = emptyList(),
    val isClinicianApproved: Boolean = false,
    val clinicianNotes: String = ""
)

@Serializable
internal data class AdultOpdProtocolPayloadDto(
    val targetGroup: String = "Adult",
    val bodhiMappingTags: List<String> = emptyList(),
    val clinicalTags: List<String> = emptyList(),
    val chiefComplaints: List<String> = emptyList(),
    val associatedSymptoms: List<String> = emptyList(),
    val clinicalSummary: String = "",
    val triageVitals: List<String> = emptyList(),
    val historyScreen: List<String> = emptyList(),
    val differentialDiagnoses: List<String> = emptyList(),
    val injectableNeed: String = "Not routinely needed",
    val statInjectables: List<StatInjectableDto> = emptyList(),
    val daycareDrips: List<DaycareDripDto> = emptyList(),
    val clinicProcedures: List<String> = emptyList(),
    val shortCourseParenteralSwitch: List<String> = emptyList(),
    val patientExpectationSafeOption: String = "",
    val injectableTrapsToAvoid: List<String> = emptyList(),
    val adultOpdDrugs: List<AdultOpdDrugPayloadDto> = emptyList(),
    val items: List<TemplateDrugDto> = emptyList(),
    val safetySwaps: SafetySwapsDto? = null,
    val irrationalFdcsToAvoid: List<String> = emptyList(),
    val pointOfCareTests: List<String> = emptyList(),
    val immediateLabs: List<String> = emptyList(),
    val persistentLabs: List<String> = emptyList(),
    val investigations: List<String> = emptyList(),
    val advice: List<String> = emptyList(),
    val dietAndHydration: List<String> = emptyList(),
    val redFlags: List<String> = emptyList(),
    val followUpPlan: String = "",
    val escalationLadder: List<EscalationStepDto> = emptyList(),
    val guidelineRefs: List<String> = emptyList(),
    val acuity: String = "",
    val triageNote: String = "",
    val injectableSafetyTrap: String = "",
    val escalationLadderSummary: String = ""
)

@Serializable
internal data class CustomTemplateBackupDto(
    val diagnosisName: String = "",
    val conditionId: Long? = null,
    val specialty: String = "",
    val aliases: List<String> = emptyList(),
    val items: List<TemplateDrugDto> = emptyList(),
    val investigations: List<String> = emptyList(),
    val advice: List<String> = emptyList(),
    val followUpPlan: String = "",
    val useCount: Int = 0,
    val lastUsedAt: Long = 0L,
    val caseCategory: String = "General OPD"
)

@Serializable
internal data class FinalizedPrescriptionBackupDto(
    val id: String = "",
    val createdAtMs: Long = 0L,
    val patientName: String = "",
    val diagnosisLabel: String = "",
    val specialty: String = "",
    val itemCount: Int = 0,
    val draft: OpdPrescriptionDraftDto = OpdPrescriptionDraftDto(),
    val patientContext: ClinicalPatientContextDto = ClinicalPatientContextDto(),
    val formattedText: String = ""
)

@Serializable
internal data class WorkspaceBackupEnvelopeDto(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = 0L,
    val customTemplates: List<CustomTemplateBackupDto> = emptyList(),
    val finalizedPrescriptions: List<FinalizedPrescriptionBackupDto> = emptyList()
)

internal fun ClinicalPatientContext.toDto(): ClinicalPatientContextDto = ClinicalPatientContextDto(
    ageYears = ageYears,
    sex = sex.name,
    weightKg = weightKg,
    isPregnant = isPregnant,
    isLactating = isLactating,
    hasRenalImpairment = hasRenalImpairment,
    knownAllergies = knownAllergies,
    chronicComorbidities = chronicComorbidities,
    temperatureC = temperatureC,
    spo2Percent = spo2Percent,
    heartRateBpm = heartRateBpm,
    systolicBp = systolicBp,
    diastolicBp = diastolicBp
)

internal fun ClinicalPatientContextDto.toDomain(): ClinicalPatientContext = ClinicalPatientContext(
    ageYears = ageYears,
    sex = BiologicalSex.entries.firstOrNull { it.name == sex } ?: BiologicalSex.UNSPECIFIED,
    weightKg = weightKg,
    isPregnant = isPregnant,
    isLactating = isLactating,
    hasRenalImpairment = hasRenalImpairment,
    knownAllergies = knownAllergies,
    chronicComorbidities = chronicComorbidities,
    temperatureC = temperatureC,
    spo2Percent = spo2Percent,
    heartRateBpm = heartRateBpm,
    systolicBp = systolicBp,
    diastolicBp = diastolicBp
)

internal fun OpdPrescriptionDraft.toDto(): OpdPrescriptionDraftDto = OpdPrescriptionDraftDto(
    conditionId = conditionId,
    conditionName = conditionName,
    specialty = specialty,
    isDiagnosisConfirmed = isDiagnosisConfirmed,
    additionalDiagnoses = additionalDiagnoses.map {
        ConfirmedDiagnosisEntryDto(it.conditionId, it.conditionName, it.specialty, it.isConfirmed)
    },
    items = items.map { it.toDto() },
    conditionalDrugs = conditionalDrugs.map { it.toDto() },
    statInjectables = statInjectables.map { it.toDto() },
    selectedStatInjectableIds = selectedStatInjectableIds,
    daycareDrips = daycareDrips.map { it.toDto() },
    selectedDaycareDripIds = selectedDaycareDripIds,
    clinicProcedures = clinicProcedures,
    selectedClinicProcedures = selectedClinicProcedures,
    shortCourseParenteralSwitch = shortCourseParenteralSwitch,
    patientExpectationSafeOption = patientExpectationSafeOption,
    injectableTrapsToAvoid = injectableTrapsToAvoid,
    safetySwaps = safetySwaps?.let {
        SafetySwapsDto(it.pregnancy, it.ckdElderly, it.hepaticImpairment, it.gastritisPud, it.drugAllergy)
    },
    irrationalFdcsToAvoid = irrationalFdcsToAvoid,
    pointOfCareTests = pointOfCareTests,
    immediateInvestigations = immediateInvestigations,
    persistentInvestigations = persistentInvestigations,
    escalationLadder = escalationLadder.map { EscalationStepDto(it.step, it.scenario, it.regimen) },
    triageVitals = triageVitals,
    historyScreen = historyScreen,
    differentialDiagnoses = differentialDiagnoses,
    clinicalSummary = clinicalSummary,
    presentingSymptomsSummary = presentingSymptomsSummary,
    icd10Code = icd10Code,
    subCategory = subCategory,
    opdFootfallTier = opdFootfallTier,
    injectableNeed = injectableNeed,
    guidelineRefs = guidelineRefs,
    investigations = investigations,
    nonPharmacologicalAdvice = nonPharmacologicalAdvice,
    dietAndHydration = dietAndHydration,
    precautionsAndRedFlags = precautionsAndRedFlags,
    followUpPlan = followUpPlan,
    safetyAlerts = safetyAlerts.map {
        SafetyAlertDto(it.id, it.severity.name, it.title, it.detail, it.offendingDrugs)
    },
    isClinicianApproved = isClinicianApproved,
    clinicianNotes = clinicianNotes
)

internal fun OpdPrescriptionDraftDto.toDomain(): OpdPrescriptionDraft = OpdPrescriptionDraft(
    conditionId = conditionId,
    conditionName = conditionName,
    specialty = specialty,
    isDiagnosisConfirmed = isDiagnosisConfirmed,
    additionalDiagnoses = additionalDiagnoses.map {
        ConfirmedDiagnosisEntry(it.conditionId, it.conditionName, it.specialty, it.isConfirmed)
    },
    items = items.map { it.toDomain() },
    conditionalDrugs = conditionalDrugs.map { it.toDomain() },
    statInjectables = statInjectables.map { it.toDomain() },
    selectedStatInjectableIds = selectedStatInjectableIds,
    daycareDrips = daycareDrips.map { it.toDomain() },
    selectedDaycareDripIds = selectedDaycareDripIds,
    clinicProcedures = clinicProcedures,
    selectedClinicProcedures = selectedClinicProcedures,
    shortCourseParenteralSwitch = shortCourseParenteralSwitch,
    patientExpectationSafeOption = patientExpectationSafeOption,
    injectableTrapsToAvoid = injectableTrapsToAvoid,
    safetySwaps = safetySwaps?.let {
        SafetySwaps(it.pregnancy, it.ckdElderly, it.hepaticImpairment, it.gastritisPud, it.drugAllergy)
    },
    irrationalFdcsToAvoid = irrationalFdcsToAvoid,
    pointOfCareTests = pointOfCareTests,
    immediateInvestigations = immediateInvestigations,
    persistentInvestigations = persistentInvestigations,
    escalationLadder = escalationLadder.map { EscalationStep(it.step, it.scenario, it.regimen) },
    triageVitals = triageVitals,
    historyScreen = historyScreen,
    differentialDiagnoses = differentialDiagnoses,
    clinicalSummary = clinicalSummary,
    presentingSymptomsSummary = presentingSymptomsSummary,
    icd10Code = icd10Code,
    subCategory = subCategory,
    opdFootfallTier = opdFootfallTier,
    injectableNeed = injectableNeed,
    guidelineRefs = guidelineRefs,
    investigations = investigations,
    nonPharmacologicalAdvice = nonPharmacologicalAdvice,
    dietAndHydration = dietAndHydration,
    precautionsAndRedFlags = precautionsAndRedFlags,
    followUpPlan = followUpPlan,
    safetyAlerts = safetyAlerts.map {
        val sev = SafetySeverity.entries.firstOrNull { s -> s.name == it.severity } ?: SafetySeverity.WARNING
        SafetyAlert(it.id, sev, it.title, it.detail, it.offendingDrugs)
    },
    isClinicianApproved = isClinicianApproved,
    clinicianNotes = clinicianNotes
)

internal fun StatInjectable.toDto(): StatInjectableDto = StatInjectableDto(
    id = id,
    tier = tier,
    genericName = genericName,
    saltSearchKeys = saltSearchKeys,
    canonicalSaltKey = canonicalSaltKey,
    brandSamples = brandSamples,
    dose = dose,
    route = route,
    dilutionAndRate = dilutionAndRate,
    indication = indication,
    contraindications = contraindications,
    isDefaultSelected = isDefaultSelected
)

internal fun StatInjectableDto.toDomain(): StatInjectable = StatInjectable(
    id = id,
    tier = tier,
    genericName = genericName,
    saltSearchKeys = saltSearchKeys,
    canonicalSaltKey = canonicalSaltKey,
    brandSamples = brandSamples,
    dose = dose,
    route = route,
    dilutionAndRate = dilutionAndRate,
    indication = indication,
    contraindications = contraindications,
    isDefaultSelected = isDefaultSelected
)

internal fun DaycareDrip.toDto(): DaycareDripDto = DaycareDripDto(
    id = id,
    tier = tier,
    protocolName = protocolName,
    ivFluid = ivFluid,
    additives = additives,
    notes = notes,
    canonicalSaltKey = canonicalSaltKey
)

internal fun DaycareDripDto.toDomain(): DaycareDrip = DaycareDrip(
    id = id,
    tier = tier,
    protocolName = protocolName,
    ivFluid = ivFluid,
    additives = additives,
    notes = notes,
    canonicalSaltKey = canonicalSaltKey
)

internal fun AdultOpdDrug.toPayloadDto(): AdultOpdDrugPayloadDto = AdultOpdDrugPayloadDto(
    sortOrder = sortOrder,
    layer = layer,
    isDefaultSelected = isDefaultSelected,
    conditionalTag = conditionalTag,
    genericName = genericName,
    saltSearchKeys = saltSearchKeys,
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

internal fun AdultOpdDrugPayloadDto.toDomain(): AdultOpdDrug = AdultOpdDrug(
    sortOrder = sortOrder,
    layer = layer,
    isDefaultSelected = isDefaultSelected,
    conditionalTag = conditionalTag,
    genericName = genericName,
    saltSearchKeys = saltSearchKeys,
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

internal fun PrescriptionItem.toDto(): PrescriptionItemDto = PrescriptionItemDto(
    id = id,
    genericName = genericName,
    brandName = brandName,
    brandId = brandId,
    composition = composition,
    doseStrength = doseStrength,
    route = route,
    frequency = frequency,
    duration = duration,
    instructions = instructions,
    therapyRole = therapyRole,
    mrpFormatted = mrpFormatted,
    isDoseVerifiedByClinician = isDoseVerifiedByClinician,
    formulation = formulation,
    layer = layer,
    indianShorthand = indianShorthand,
    timingCode = timingCode,
    maxDailyCap = maxDailyCap,
    clinicalRationale = clinicalRationale,
    conditionalTag = conditionalTag,
    saltSearchKeys = saltSearchKeys,
    isStatInjectable = isStatInjectable,
    dilutionAndRate = dilutionAndRate,
    contraindications = contraindications,
    protocolSortOrder = protocolSortOrder
)

internal fun PrescriptionItemDto.toDomain(): PrescriptionItem = PrescriptionItem(
    id = id,
    genericName = genericName,
    brandName = brandName,
    brandId = brandId,
    composition = composition,
    doseStrength = doseStrength,
    route = route,
    frequency = frequency,
    duration = duration,
    instructions = instructions,
    therapyRole = therapyRole,
    mrpFormatted = mrpFormatted,
    isDoseVerifiedByClinician = isDoseVerifiedByClinician,
    formulation = formulation,
    layer = layer,
    indianShorthand = indianShorthand,
    timingCode = timingCode,
    maxDailyCap = maxDailyCap,
    clinicalRationale = clinicalRationale,
    conditionalTag = conditionalTag,
    saltSearchKeys = saltSearchKeys,
    isStatInjectable = isStatInjectable,
    dilutionAndRate = dilutionAndRate,
    contraindications = contraindications,
    protocolSortOrder = protocolSortOrder
)

internal fun TemplateDrug.toDto(): TemplateDrugDto = TemplateDrugDto(
    genericName = genericName,
    brandName = brandName,
    doseStrength = doseStrength,
    route = route,
    frequency = frequency,
    duration = duration,
    instructions = instructions,
    therapyRole = therapyRole,
    preferredBrandId = preferredBrandId,
    brandSampleFull = brandSampleFull,
    formulation = formulation,
    layer = layer,
    timingCode = timingCode,
    indianShorthand = indianShorthand,
    maxDailyCap = maxDailyCap,
    clinicalRationale = clinicalRationale,
    isDefaultSelected = isDefaultSelected,
    conditionalTag = conditionalTag,
    saltSearchKeys = saltSearchKeys,
    sortOrder = sortOrder,
    canonicalSaltKey = canonicalSaltKey,
    clinicalNote = clinicalNote
)

internal fun TemplateDrugDto.toDomain(): TemplateDrug = TemplateDrug(
    genericName = genericName,
    brandName = brandName,
    doseStrength = doseStrength,
    route = route,
    frequency = frequency,
    duration = duration,
    instructions = instructions,
    therapyRole = therapyRole,
    preferredBrandId = preferredBrandId,
    brandSampleFull = brandSampleFull.ifBlank { brandName },
    formulation = formulation,
    layer = layer,
    timingCode = timingCode,
    indianShorthand = indianShorthand,
    maxDailyCap = maxDailyCap,
    clinicalRationale = clinicalRationale,
    isDefaultSelected = isDefaultSelected,
    conditionalTag = conditionalTag,
    saltSearchKeys = saltSearchKeys,
    sortOrder = sortOrder,
    canonicalSaltKey = canonicalSaltKey,
    clinicalNote = clinicalNote
)

internal fun OpdTemplate.toProtocolPayloadDto(): AdultOpdProtocolPayloadDto = AdultOpdProtocolPayloadDto(
    targetGroup = targetGroup,
    bodhiMappingTags = bodhiMappingTags,
    clinicalTags = clinicalTags,
    chiefComplaints = chiefComplaints,
    associatedSymptoms = associatedSymptoms,
    clinicalSummary = clinicalSummary,
    triageVitals = triageVitals,
    historyScreen = historyScreen,
    differentialDiagnoses = differentialDiagnoses,
    injectableNeed = injectableNeed,
    statInjectables = statInjectables.map { it.toDto() },
    daycareDrips = daycareDrips.map { it.toDto() },
    clinicProcedures = clinicProcedures,
    shortCourseParenteralSwitch = shortCourseParenteralSwitch,
    patientExpectationSafeOption = patientExpectationSafeOption,
    injectableTrapsToAvoid = injectableTrapsToAvoid,
    adultOpdDrugs = adultOpdDrugs.map { it.toPayloadDto() },
    items = items.map { it.toDto() },
    safetySwaps = safetySwaps?.let {
        SafetySwapsDto(it.pregnancy, it.ckdElderly, it.hepaticImpairment, it.gastritisPud, it.drugAllergy)
    },
    irrationalFdcsToAvoid = irrationalFdcsToAvoid,
    pointOfCareTests = pointOfCareTests,
    immediateLabs = immediateLabs,
    persistentLabs = persistentLabs,
    investigations = investigations,
    advice = advice,
    dietAndHydration = dietAndHydration,
    redFlags = redFlags,
    followUpPlan = followUpPlan,
    escalationLadder = escalationLadder.map { EscalationStepDto(it.step, it.scenario, it.regimen) },
    guidelineRefs = guidelineRefs,
    acuity = acuity,
    triageNote = triageNote,
    injectableSafetyTrap = injectableSafetyTrap,
    escalationLadderSummary = escalationLadderSummary
)

internal fun OpdTemplate.toBackupDto(): CustomTemplateBackupDto = CustomTemplateBackupDto(
    diagnosisName = diagnosisName,
    conditionId = conditionId,
    specialty = specialty,
    aliases = aliases,
    items = items.map { it.toDto() },
    investigations = investigations,
    advice = advice,
    followUpPlan = followUpPlan,
    useCount = useCount,
    lastUsedAt = lastUsedAt,
    caseCategory = caseCategory
)

internal fun CustomTemplateBackupDto.toDomain(): OpdTemplate = OpdTemplate(
    id = 0L,
    diagnosisName = diagnosisName,
    conditionId = conditionId,
    specialty = specialty,
    aliases = aliases,
    items = items.map { it.toDomain() },
    investigations = investigations,
    advice = advice,
    followUpPlan = followUpPlan,
    useCount = useCount,
    lastUsedAt = lastUsedAt,
    isMine = true,
    isBuiltIn = false,
    caseCategory = caseCategory
)
