package com.example.domain.clinical.engine

import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.ConfirmedDiagnosisEntry
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.TemplateDrug
import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.format.ClinicalFormatters
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.Drug
import com.example.domain.model.SuggestedGeneric
import java.util.Locale

/**
 * Pure domain composer for building, merging, and converting [OpdPrescriptionDraft] and
 * [PrescriptionItem] models from BODHI-M generics, Indian catalog brands, or OPD templates.
 */
object PrescriptionDraftComposer {

    private val DOSE_REGEX = Regex(
        "(\\d+(?:\\.\\d+)?(?:\\s*[-/–]\\s*\\d+(?:\\.\\d+)?)?\\s*(?:mg|mcg|g|ml|IU|%))",
        RegexOption.IGNORE_CASE
    )
    private val DURATION_REGEX = Regex(
        "(?:x|for)\\s*(\\d+(?:\\s*[-–]\\s*\\d+)?\\s*(?:days?|weeks?|months?))",
        RegexOption.IGNORE_CASE
    )

    private val EMPTY_STOMACH_AGENTS = listOf(
        "pantoprazole", "omeprazole", "rabeprazole", "esomeprazole", "domperidone", "levothyroxine"
    )
    private val AFTER_FOOD_WATER_AGENTS = listOf(
        "ibuprofen", "diclofenac", "aceclofenac", "naproxen", "amoxicillin",
        "metformin", "doxycycline", "prednisolone", "iron", "ferrous"
    )

    fun buildStructuredItem(
        generic: SuggestedGeneric,
        brand: Drug?,
        itemId: String
    ): PrescriptionItem {
        val rawNote = generic.dosageNote
        val compText = brand?.composition?.takeIf { it.isNotBlank() } ?: generic.genericName

        val doseFromBrand = DOSE_REGEX.find(compText)?.value?.trim()
        val doseFromNote = DOSE_REGEX.find(rawNote)?.value?.trim()
        val isPlaceholderDose = doseFromBrand == null && doseFromNote == null
        val doseStrength = doseFromBrand ?: doseFromNote ?: "[select dose]"

        val upperNote = rawNote.uppercase(Locale.ROOT)
        val route = when {
            Regex("\\b(IV|INTRAVENOUS)\\b").containsMatchIn(upperNote) -> "IV"
            Regex("\\b(IM|INTRAMUSCULAR)\\b").containsMatchIn(upperNote) -> "IM"
            Regex("\\b(SC|SUBCUTANEOUS)\\b").containsMatchIn(upperNote) -> "SC"
            Regex("\\b(TOPICAL|LA|CREAM|OINTMENT|GEL)\\b").containsMatchIn(upperNote) -> "Topical"
            Regex("\\b(INH|INHALATION|MDI|DPI|NEB)\\b").containsMatchIn(upperNote) -> "Inhalation"
            Regex("\\b(NASAL|DROPS)\\b").containsMatchIn(upperNote) -> "Local / Drops"
            else -> "PO (Oral)"
        }

        val formulation = when (route) {
            "IV", "IM", "SC" -> "Injection"
            "Topical" -> "Cream/Gel"
            "Inhalation" -> "Inhaler/Neb"
            "Local / Drops" -> "Drops"
            else -> "Tablet"
        }

        val frequency = when {
            Regex("\\b(QID|Q6H|4 TIMES)\\b").containsMatchIn(upperNote) -> "1-1-1-1 (QID)"
            Regex("\\b(TDS|TID|Q8H|3 TIMES)\\b").containsMatchIn(upperNote) -> "1-1-1 (TID)"
            Regex("\\b(BD|BID|Q12H|TWICE)\\b").containsMatchIn(upperNote) -> "1-0-1 (BID)"
            Regex("\\b(HS|BEDTIME|NIGHT)\\b").containsMatchIn(upperNote) -> "0-0-1 (HS)"
            Regex("\\b(SOS|PRN|AS NEEDED)\\b").containsMatchIn(upperNote) -> "SOS"
            Regex("\\b(STAT|SINGLE DOSE)\\b").containsMatchIn(upperNote) -> "STAT"
            else -> "1-0-0 (OD)"
        }

        val duration = DURATION_REGEX.find(rawNote)?.groupValues?.getOrNull(1)?.trim()
            ?: when {
                generic.therapyLine.contains("First", ignoreCase = true) -> "5 days"
                generic.therapyLine.contains("Supportive", ignoreCase = true) -> "3 days"
                else -> "5 days"
            }

        val lowerGen = generic.genericName.lowercase(Locale.ROOT)
        val isBeforeFood = EMPTY_STOMACH_AGENTS.any { it in lowerGen }
        val timingCode = if (isBeforeFood) "BF" else "AF"
        val instructions = when {
            isBeforeFood -> "Before breakfast (empty stomach, 30 min prior to food)"
            AFTER_FOOD_WATER_AGENTS.any { it in lowerGen } -> "After food with a full glass of water"
            "ors" in lowerGen || "rehydration" in lowerGen ->
                "Dissolve full sachet in 1 Litre drinking water; sip frequently"
            else -> "After food"
        }

        val shorthand = DosingQuantityCalculator.buildIndianShorthand(
            formulation = formulation,
            frequency = frequency,
            timingCode = timingCode,
            duration = duration
        )

        val mrpFormatted = brand?.mrp?.let { ClinicalFormatters.formatRupeeMrp(it) }
        val therapyRole = if (generic.therapeuticClass.isNotBlank()) {
            "${generic.therapyLine} · ${generic.therapeuticClass}"
        } else {
            generic.therapyLine
        }

        return PrescriptionItem(
            id = itemId,
            genericName = generic.genericName,
            brandName = brand?.medName ?: "${generic.genericName} (Generic Rx)",
            brandId = brand?.id,
            composition = compText,
            formulation = formulation,
            layer = generic.therapyLine.ifBlank { "First-Line" },
            doseStrength = doseStrength,
            route = route,
            frequency = frequency,
            duration = duration,
            instructions = instructions,
            therapyRole = therapyRole,
            mrpFormatted = mrpFormatted,
            isDoseVerifiedByClinician = !isPlaceholderDose,
            indianShorthand = shorthand,
            timingCode = timingCode,
            saltSearchKeys = listOf(generic.genericName)
        )
    }

    fun templateDrugToPrescriptionItem(
        td: TemplateDrug,
        itemId: String
    ): PrescriptionItem {
        val timingCode = td.timingCode.ifBlank {
            if (td.instructions.contains("before", ignoreCase = true) ||
                td.instructions.contains("empty stomach", ignoreCase = true) ||
                td.indianShorthand.contains("BF")
            ) "BF" else "AF"
        }
        val shorthand = td.indianShorthand.ifBlank {
            DosingQuantityCalculator.buildIndianShorthand(
                formulation = td.formulation,
                frequency = td.frequency,
                timingCode = timingCode,
                duration = td.duration
            )
        }
        val resolvedComposition = when {
            td.doseStrength.isBlank() ||
                td.doseStrength.equals(td.genericName, ignoreCase = true) ||
                td.genericName.contains(td.doseStrength, ignoreCase = true) -> td.genericName
            else -> "${td.genericName} (${td.doseStrength})"
        }
        val resolvedSaltKeys = (td.saltSearchKeys + td.canonicalSaltKey.split('|'))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf(td.genericName) }
        return PrescriptionItem(
            id = itemId,
            genericName = td.genericName,
            brandName = td.brandName,
            brandId = td.preferredBrandId,
            composition = resolvedComposition,
            formulation = td.formulation.ifBlank { "Tablet" },
            layer = td.layer.ifBlank { "First-Line" },
            doseStrength = td.doseStrength,
            route = td.route,
            frequency = td.frequency,
            duration = td.duration,
            instructions = td.instructions,
            therapyRole = td.therapyRole,
            isDoseVerifiedByClinician = true,
            indianShorthand = shorthand,
            timingCode = timingCode,
            maxDailyCap = td.maxDailyCap,
            clinicalRationale = td.clinicalRationale.ifBlank { td.clinicalNote },
            conditionalTag = td.conditionalTag,
            saltSearchKeys = resolvedSaltKeys,
            protocolSortOrder = td.sortOrder
        )
    }

    fun prescriptionItemToTemplateDrug(item: PrescriptionItem): TemplateDrug {
        return TemplateDrug(
            genericName = item.genericName,
            brandName = item.brandName,
            formulation = item.formulation,
            layer = item.layer,
            doseStrength = item.doseStrength,
            route = item.route,
            frequency = item.frequency,
            duration = item.duration,
            timingCode = item.timingCode,
            instructions = item.instructions,
            therapyRole = item.therapyRole,
            preferredBrandId = item.brandId,
            indianShorthand = item.indianShorthand,
            maxDailyCap = item.maxDailyCap,
            clinicalRationale = item.clinicalRationale,
            isDefaultSelected = false,
            conditionalTag = item.conditionalTag ?: item.layer.ifBlank { "Optional Protocol Drug" },
            saltSearchKeys = item.saltSearchKeys,
            sortOrder = item.protocolSortOrder
        )
    }

    fun createInitialDraft(
        condition: BodhiConditionMatch,
        patientContext: ClinicalPatientContext
    ): OpdPrescriptionDraft {
        val guidance = ManagementGuidanceEngine.generate(condition, patientContext)
        return OpdPrescriptionDraft(
            conditionId = condition.conditionId,
            conditionName = condition.name,
            specialty = condition.specialty,
            isDiagnosisConfirmed = false,
            additionalDiagnoses = emptyList(),
            items = emptyList(),
            investigations = guidance.recommendedInvestigations,
            nonPharmacologicalAdvice = guidance.nonPharmacologicalAdvice,
            dietAndHydration = guidance.dietAndHydration,
            precautionsAndRedFlags = guidance.precautionsAndRedFlags,
            followUpPlan = guidance.followUpPlan,
            safetyAlerts = emptyList(),
            isClinicianApproved = false,
            clinicianNotes = ""
        )
    }

    fun createCustomDraft(
        diagnosisName: String,
        specialty: String = "General OPD",
        items: List<PrescriptionItem> = emptyList(),
        patientContext: ClinicalPatientContext = ClinicalPatientContext()
    ): OpdPrescriptionDraft = OpdPrescriptionDraft(
        conditionId = 0L,
        conditionName = diagnosisName.trim().ifEmpty { "General OPD" },
        specialty = specialty,
        isDiagnosisConfirmed = true,
        additionalDiagnoses = emptyList(),
        items = items,
        investigations = listOf("CBC", "Routine Urine"),
        nonPharmacologicalAdvice = listOf("Adequate rest and hydration"),
        followUpPlan = "Review in 3–5 days or earlier if symptoms worsen.",
        safetyAlerts = PrescriptionSafetyEngine.Default.evaluatePrescription(items, patientContext),
        isClinicianApproved = false
    )

    fun mergeConditionIntoDraft(
        existing: OpdPrescriptionDraft,
        newCondition: BodhiConditionMatch,
        patientContext: ClinicalPatientContext
    ): OpdPrescriptionDraft {
        if (existing.conditionId == newCondition.conditionId ||
            existing.additionalDiagnoses.any { it.conditionId == newCondition.conditionId }
        ) {
            return existing
        }
        val guidance = ManagementGuidanceEngine.generate(newCondition, patientContext)
        val updatedAdditional = existing.additionalDiagnoses + ConfirmedDiagnosisEntry(
            conditionId = newCondition.conditionId,
            conditionName = newCondition.name,
            specialty = newCondition.specialty,
            isConfirmed = true
        )
        return existing.copy(
            additionalDiagnoses = updatedAdditional,
            investigations = (existing.investigations + guidance.recommendedInvestigations).distinct().take(10),
            nonPharmacologicalAdvice = (existing.nonPharmacologicalAdvice + guidance.nonPharmacologicalAdvice).distinct().take(6),
            dietAndHydration = (existing.dietAndHydration + guidance.dietAndHydration).distinct().take(5),
            precautionsAndRedFlags = (existing.precautionsAndRedFlags + guidance.precautionsAndRedFlags).distinct().take(8),
            isClinicianApproved = false
        )
    }

    fun fromTemplate(
        template: OpdTemplate,
        patientContext: ClinicalPatientContext,
        timestampMs: Long = System.currentTimeMillis()
    ): OpdPrescriptionDraft {
        val defaultTemplateDrugs = template.items
            .filter { it.isDefaultSelected }
            .ifEmpty { template.items }
        val conditionalTemplateDrugs = template.items
            .filter { !it.isDefaultSelected }

        val items = defaultTemplateDrugs.mapIndexed { idx, td ->
            templateDrugToPrescriptionItem(
                td = td,
                itemId = "quick_${timestampMs}_$idx"
            )
        }

        val defaultSelectedStatInjectableIds = template.statInjectables
            .filter { it.isDefaultSelected }
            .map { it.id }

        val initialInvestigations = (template.pointOfCareTests + template.immediateLabs)
            .ifEmpty { template.investigations }
            .distinct()

        return OpdPrescriptionDraft(
            conditionId = template.conditionId ?: 0L,
            conditionName = template.diagnosisName,
            specialty = template.specialty,
            isDiagnosisConfirmed = true,
            additionalDiagnoses = emptyList(),
            items = items,
            conditionalDrugs = conditionalTemplateDrugs,
            statInjectables = template.statInjectables,
            selectedStatInjectableIds = defaultSelectedStatInjectableIds,
            daycareDrips = template.daycareDrips,
            selectedDaycareDripIds = emptyList(),
            clinicProcedures = template.clinicProcedures,
            selectedClinicProcedures = emptyList(),
            shortCourseParenteralSwitch = template.shortCourseParenteralSwitch,
            patientExpectationSafeOption = template.patientExpectationSafeOption,
            injectableTrapsToAvoid = template.injectableTrapsToAvoid,
            safetySwaps = template.safetySwaps,
            irrationalFdcsToAvoid = template.irrationalFdcsToAvoid,
            pointOfCareTests = template.pointOfCareTests,
            immediateInvestigations = template.immediateLabs,
            persistentInvestigations = template.persistentLabs,
            escalationLadder = template.escalationLadder,
            triageVitals = template.triageVitals,
            historyScreen = template.historyScreen,
            differentialDiagnoses = template.differentialDiagnoses,
            clinicalSummary = template.clinicalSummary,
            presentingSymptomsSummary = template.presentingSymptomsSummary,
            icd10Code = template.icd10Code,
            subCategory = template.subCategory,
            opdFootfallTier = template.opdFootfallTier,
            injectableNeed = template.injectableNeed,
            guidelineRefs = template.guidelineRefs,
            investigations = initialInvestigations,
            nonPharmacologicalAdvice = template.advice,
            dietAndHydration = template.dietAndHydration,
            precautionsAndRedFlags = template.redFlags,
            followUpPlan = template.followUpPlan,
            safetyAlerts = PrescriptionSafetyEngine.Default.evaluatePrescription(items, patientContext),
            isClinicianApproved = false,
            clinicianNotes = ""
        )
    }

    fun toTemplate(
        draft: OpdPrescriptionDraft,
        templateName: String,
        nowMs: Long = System.currentTimeMillis()
    ): OpdTemplate = OpdTemplate(
        id = 0L,
        diagnosisName = templateName.trim(),
        conditionId = if (draft.conditionId > 0L) draft.conditionId else null,
        specialty = draft.specialty,
        icd10Code = draft.icd10Code,
        subCategory = draft.subCategory,
        aliases = listOf(templateName.trim().lowercase(Locale.ROOT)),
        items = draft.items.mapIndexed { idx, item ->
            TemplateDrug(
                genericName = item.genericName,
                brandName = item.brandName,
                formulation = item.formulation,
                layer = item.layer,
                doseStrength = item.doseStrength,
                route = item.route,
                frequency = item.frequency,
                duration = item.duration,
                timingCode = item.timingCode,
                instructions = item.instructions,
                therapyRole = item.therapyRole,
                preferredBrandId = item.brandId,
                indianShorthand = item.indianShorthand,
                maxDailyCap = item.maxDailyCap,
                clinicalRationale = item.clinicalRationale,
                isDefaultSelected = true,
                conditionalTag = item.conditionalTag,
                saltSearchKeys = item.saltSearchKeys,
                sortOrder = idx + 1
            )
        } + draft.conditionalDrugs,
        investigations = draft.investigations,
        advice = draft.nonPharmacologicalAdvice,
        dietAndHydration = draft.dietAndHydration,
        followUpPlan = draft.followUpPlan,
        useCount = 1,
        lastUsedAt = nowMs,
        isMine = true,
        isBuiltIn = false,
        caseCategory = draft.specialty,
        presentingSymptomsSummary = draft.presentingSymptomsSummary,
        clinicalSummary = draft.clinicalSummary,
        triageVitals = draft.triageVitals,
        historyScreen = draft.historyScreen,
        differentialDiagnoses = draft.differentialDiagnoses,
        injectableNeed = draft.injectableNeed,
        statInjectables = draft.statInjectables,
        daycareDrips = draft.daycareDrips,
        clinicProcedures = draft.clinicProcedures,
        shortCourseParenteralSwitch = draft.shortCourseParenteralSwitch,
        patientExpectationSafeOption = draft.patientExpectationSafeOption,
        injectableTrapsToAvoid = draft.injectableTrapsToAvoid,
        safetySwaps = draft.safetySwaps,
        irrationalFdcsToAvoid = draft.irrationalFdcsToAvoid,
        pointOfCareTests = draft.pointOfCareTests,
        immediateLabs = draft.immediateInvestigations,
        persistentLabs = draft.persistentInvestigations,
        redFlags = draft.precautionsAndRedFlags,
        escalationLadder = draft.escalationLadder,
        guidelineRefs = draft.guidelineRefs
    )
}
