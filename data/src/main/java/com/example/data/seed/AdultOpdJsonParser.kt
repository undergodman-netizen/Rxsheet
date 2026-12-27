package com.example.data.seed

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import com.example.data.local.entity.OpdTemplateEntity
import com.example.data.local.entity.TemplateDrugEntity
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Zero-reflection, zero-dependency streaming JSON parser for `indian_adult_opd_clinical_db_v2.json`
 * backed by Android's built-in [JsonReader]. Used as a deterministic fallback when hydrating
 * protocols from bundled JSON assets.
 */
object AdultOpdJsonParser {

    private const val TAG = "AdultOpdJsonParser"
    const val ASSET_FILE_NAME = "indian_adult_opd_clinical_db_v2.json"

    fun parseAsset(context: Context): List<AdultOpdConditionDto> {
        return runCatching {
            context.assets.open(ASSET_FILE_NAME).use { stream ->
                JsonReader(BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 16 * 1024)).use { reader ->
                    parseDatabase(reader).conditions
                }
            }
        }.onFailure { error ->
            Log.e(TAG, "Failed to parse $ASSET_FILE_NAME", error)
        }.getOrElse { emptyList() }
    }

    fun parseDatabase(reader: JsonReader): AdultOpdDbDto {
        var schemaVersion = ""
        var databaseName = ""
        var alignedWith = emptyList<String>()
        var totalConditions = 0
        var conditions = emptyList<AdultOpdConditionDto>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "schema_version" -> schemaVersion = reader.nextStringOrEmpty()
                "database_name" -> databaseName = reader.nextStringOrEmpty()
                "aligned_with" -> alignedWith = if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.nextStringList()
                } else {
                    listOfNotNull(reader.nextStringOrEmpty().takeIf { it.isNotBlank() })
                }
                "total_conditions" -> totalConditions = reader.nextIntOrDefault(0)
                "conditions" -> conditions = parseConditionList(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return AdultOpdDbDto(
            schemaVersion = schemaVersion,
            databaseName = databaseName,
            alignedWith = alignedWith,
            totalConditions = totalConditions,
            conditions = conditions
        )
    }

    private fun parseConditionList(reader: JsonReader): List<AdultOpdConditionDto> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<AdultOpdConditionDto>()
        reader.beginArray()
        while (reader.hasNext()) {
            list.add(parseCondition(reader))
        }
        reader.endArray()
        return list
    }

    private fun parseCondition(reader: JsonReader): AdultOpdConditionDto {
        var conditionId = ""
        var icd10Code = ""
        var name = ""
        var diagnosisName = ""
        var category = ""
        var subCategory = ""
        var specialty = ""
        var acuity = ""
        var triageNote = ""
        var injectableIndication = ""
        var targetGroup = ""
        var opdFootfallTier = "high"
        var bodhiMappingTags = emptyList<String>()
        var aliases = emptyList<String>()
        var searchSynonyms = emptyList<String>()
        var symptoms = emptyList<String>()
        var clinicalTags = emptyList<String>()
        var presentingSymptoms = PresentingSymptomsDto()
        var triageCheck = TriageCheckDto()
        var injectablesDaycare = emptyList<InjectablesDaycareItemDto>()
        var injectableSafetyTrap = ""
        var injectablesAndDaycare = InjectablesAndDaycareDto()
        var oralLocalRegimen = emptyList<OralLocalRegimenItemDto>()
        var drugs = emptyList<AdultOpdDrugDto>()
        var clinicalGuide = ClinicalGuideDto()
        var escalationLadder = emptyList<EscalationStepDto>()
        var safetySwaps = SafetySwapsDto()
        var irrationalFdcsToAvoid = emptyList<String>()
        var pointOfCareTests = emptyList<String>()
        var investigations = InvestigationsDto()
        var nonPharmacologicalAdvice = emptyList<String>()
        var dietAndHydration = emptyList<String>()
        var followUpTimeline = ""
        var precautionsAndRedFlags = emptyList<String>()
        var guidelineRefs = emptyList<String>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "condition_id" -> conditionId = reader.nextStringOrEmpty()
                "icd10_code" -> icd10Code = reader.nextStringOrEmpty()
                "name" -> name = reader.nextStringOrEmpty()
                "diagnosis_name" -> diagnosisName = reader.nextStringOrEmpty()
                "category" -> category = reader.nextStringOrEmpty()
                "sub_category" -> subCategory = reader.nextStringOrEmpty()
                "specialty" -> specialty = reader.nextStringOrEmpty()
                "acuity" -> acuity = reader.nextStringOrEmpty()
                "triage_note" -> triageNote = reader.nextStringOrEmpty()
                "injectable_indication" -> injectableIndication = reader.nextStringOrEmpty()
                "target_group" -> targetGroup = reader.nextStringOrEmpty()
                "opd_footfall_tier" -> opdFootfallTier = reader.nextStringOrEmpty().ifBlank { "high" }
                "bodhi_mapping_tags" -> bodhiMappingTags = reader.nextStringList()
                "aliases" -> aliases = reader.nextStringList()
                "search_synonyms" -> searchSynonyms = reader.nextStringList()
                "symptoms" -> symptoms = reader.nextStringList()
                "clinical_tags" -> clinicalTags = reader.nextStringList()
                "presenting_symptoms" -> presentingSymptoms = parsePresentingSymptoms(reader)
                "triage_check" -> triageCheck = parseTriageCheck(reader)
                "injectables_daycare" -> injectablesDaycare = parseInjectablesDaycareList(reader)
                "injectable_safety_trap" -> injectableSafetyTrap = reader.nextStringOrEmpty()
                "injectables_and_daycare" -> injectablesAndDaycare = parseInjectablesAndDaycare(reader)
                "oral_local_regimen" -> oralLocalRegimen = parseOralLocalRegimenList(reader)
                "drugs" -> drugs = parseDrugsList(reader)
                "clinical_guide" -> clinicalGuide = parseClinicalGuide(reader)
                "escalation_ladder" -> escalationLadder = parseEscalationList(reader)
                "safety_swaps" -> safetySwaps = parseSafetySwaps(reader)
                "irrational_fdcs_to_avoid" -> irrationalFdcsToAvoid = reader.nextStringList()
                "point_of_care_tests" -> pointOfCareTests = reader.nextStringList()
                "investigations" -> investigations = parseInvestigations(reader)
                "non_pharmacological_advice" -> nonPharmacologicalAdvice = reader.nextStringList()
                "diet_and_hydration" -> dietAndHydration = reader.nextStringList()
                "follow_up_timeline" -> followUpTimeline = reader.nextStringOrEmpty()
                "precautions_and_red_flags" -> precautionsAndRedFlags = reader.nextStringList()
                "guideline_refs" -> guidelineRefs = reader.nextStringList()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return AdultOpdConditionDto(
            conditionId = conditionId,
            icd10Code = icd10Code,
            name = name,
            diagnosisName = diagnosisName,
            category = category,
            subCategory = subCategory,
            specialty = specialty,
            acuity = acuity,
            triageNote = triageNote,
            injectableIndication = injectableIndication,
            targetGroup = targetGroup,
            opdFootfallTier = opdFootfallTier,
            bodhiMappingTags = bodhiMappingTags,
            aliases = aliases,
            searchSynonyms = searchSynonyms,
            symptoms = symptoms,
            clinicalTags = clinicalTags,
            presentingSymptoms = presentingSymptoms,
            triageCheck = triageCheck,
            injectablesDaycare = injectablesDaycare,
            injectableSafetyTrap = injectableSafetyTrap,
            injectablesAndDaycare = injectablesAndDaycare,
            oralLocalRegimen = oralLocalRegimen,
            drugs = drugs,
            clinicalGuide = clinicalGuide,
            escalationLadder = escalationLadder,
            safetySwaps = safetySwaps,
            irrationalFdcsToAvoid = irrationalFdcsToAvoid,
            pointOfCareTests = pointOfCareTests,
            investigations = investigations,
            nonPharmacologicalAdvice = nonPharmacologicalAdvice,
            dietAndHydration = dietAndHydration,
            followUpTimeline = followUpTimeline,
            precautionsAndRedFlags = precautionsAndRedFlags,
            guidelineRefs = guidelineRefs
        )
    }

    private fun parsePresentingSymptoms(reader: JsonReader): PresentingSymptomsDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return PresentingSymptomsDto()
        }
        var chief = emptyList<String>()
        var assoc = emptyList<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "chief_complaints" -> chief = reader.nextStringList()
                "associated_symptoms" -> assoc = reader.nextStringList()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return PresentingSymptomsDto(chiefComplaints = chief, associatedSymptoms = assoc)
    }

    private fun parseTriageCheck(reader: JsonReader): TriageCheckDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return TriageCheckDto()
        }
        var vitals = emptyList<String>()
        var history = emptyList<String>()
        var injectableNeed = "Not routinely needed"
        var differentials = emptyList<String>()
        var summary = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "vitals_to_check" -> vitals = reader.nextStringList()
                "history_screen" -> history = reader.nextStringList()
                "injectable_need" -> injectableNeed = reader.nextStringOrEmpty()
                "differential_diagnoses" -> differentials = reader.nextStringList()
                "clinical_summary" -> summary = reader.nextStringOrEmpty()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return TriageCheckDto(
            vitalsToCheck = vitals,
            historyScreen = history,
            injectableNeed = injectableNeed,
            differentialDiagnoses = differentials,
            clinicalSummary = summary
        )
    }

    private fun parseInjectablesAndDaycare(reader: JsonReader): InjectablesAndDaycareDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return InjectablesAndDaycareDto()
        }
        var statInjectables = emptyList<StatInjectableDto>()
        var drips = emptyList<DaycareDripDto>()
        var procedures = emptyList<String>()
        var shortCourseSwitch = emptyList<String>()
        var safeOption = ""
        var traps = emptyList<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "stat_injectables" -> {
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        val list = mutableListOf<StatInjectableDto>()
                        reader.beginArray()
                        while (reader.hasNext()) list.add(parseStatInjectable(reader))
                        reader.endArray()
                        statInjectables = list
                    } else reader.skipValue()
                }
                "daycare_drip_protocols" -> {
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        val list = mutableListOf<DaycareDripDto>()
                        reader.beginArray()
                        while (reader.hasNext()) list.add(parseDaycareDrip(reader))
                        reader.endArray()
                        drips = list
                    } else reader.skipValue()
                }
                "clinic_nebulization_or_procedures" -> procedures = reader.nextStringList()
                "short_course_parenteral_switch" -> shortCourseSwitch = reader.nextStringList()
                "patient_expectation_safe_option" -> safeOption = reader.nextStringOrEmpty()
                "injectable_traps_to_avoid" -> traps = reader.nextStringList()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return InjectablesAndDaycareDto(
            statInjectables = statInjectables,
            daycareDripProtocols = drips,
            clinicNebulizationOrProcedures = procedures,
            shortCourseParenteralSwitch = shortCourseSwitch,
            patientExpectationSafeOption = safeOption,
            injectableTrapsToAvoid = traps
        )
    }

    private fun parseStatInjectable(reader: JsonReader): StatInjectableDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return StatInjectableDto()
        }
        var genericName = ""
        var saltKeys = emptyList<String>()
        var canonicalSaltKey = ""
        var brands = emptyList<String>()
        var dose = ""
        var route = ""
        var dilution = ""
        var indication = ""
        var contraindications = emptyList<String>()
        var isDefault = false
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "generic_name" -> genericName = reader.nextStringOrEmpty()
                "salt_search_keys" -> saltKeys = reader.nextStringList()
                "canonical_salt_key" -> canonicalSaltKey = reader.nextStringOrEmpty()
                "brand_samples" -> brands = reader.nextStringList()
                "dose" -> dose = reader.nextStringOrEmpty()
                "route" -> route = reader.nextStringOrEmpty()
                "dilution_and_rate" -> dilution = reader.nextStringOrEmpty()
                "indication" -> indication = reader.nextStringOrEmpty()
                "contraindications" -> contraindications = reader.nextStringList()
                "is_default_selected" -> isDefault = reader.nextBooleanOrDefault(false)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return StatInjectableDto(
            genericName = genericName,
            saltSearchKeys = saltKeys,
            canonicalSaltKey = canonicalSaltKey,
            brandSamples = brands,
            dose = dose,
            route = route,
            dilutionAndRate = dilution,
            indication = indication,
            contraindications = contraindications,
            isDefaultSelected = isDefault
        )
    }

    private fun parseDaycareDrip(reader: JsonReader): DaycareDripDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return DaycareDripDto()
        }
        var protocolName = ""
        var ivFluid = ""
        var additives = emptyList<String>()
        var notes = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "protocol_name" -> protocolName = reader.nextStringOrEmpty()
                "iv_fluid" -> ivFluid = reader.nextStringOrEmpty()
                "additives" -> additives = reader.nextStringList()
                "notes" -> notes = reader.nextStringOrEmpty()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return DaycareDripDto(
            protocolName = protocolName,
            ivFluid = ivFluid,
            additives = additives,
            notes = notes
        )
    }

    private fun parseDrugsList(reader: JsonReader): List<AdultOpdDrugDto> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<AdultOpdDrugDto>()
        reader.beginArray()
        while (reader.hasNext()) {
            list.add(parseDrug(reader))
        }
        reader.endArray()
        return list
    }

    private fun parseDrug(reader: JsonReader): AdultOpdDrugDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return AdultOpdDrugDto()
        }
        var sortOrder = 1
        var layer = "First-Line"
        var isDefaultSelected = true
        var conditionalTag: String? = null
        var genericName = ""
        var saltSearchKeys = emptyList<String>()
        var canonicalSaltKey = ""
        var brandNameSample = ""
        var formulation = "Tablet"
        var adultDose = ""
        var maxDailyCap: String? = null
        var route = "PO (Oral)"
        var frequency = "1-0-1 (BID)"
        var indianShorthand = ""
        var duration = "5 days"
        var timingCode = "AF"
        var instructions = "After food"
        var therapyRole = ""
        var clinicalNote = ""
        var clinicalRationale = ""

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "sort_order" -> sortOrder = reader.nextIntOrDefault(1)
                "layer" -> layer = reader.nextStringOrEmpty().ifBlank { "First-Line" }
                "is_default_selected" -> isDefaultSelected = reader.nextBooleanOrDefault(true)
                "conditional_tag" -> conditionalTag = reader.nextNullableString()
                "generic_name" -> genericName = reader.nextStringOrEmpty()
                "salt_search_keys" -> saltSearchKeys = reader.nextStringList()
                "canonical_salt_key" -> canonicalSaltKey = reader.nextStringOrEmpty()
                "brand_name_sample" -> brandNameSample = reader.nextStringOrEmpty()
                "formulation" -> formulation = reader.nextStringOrEmpty().ifBlank { "Tablet" }
                "adult_dose" -> adultDose = reader.nextStringOrEmpty()
                "max_daily_cap" -> maxDailyCap = reader.nextNullableString()
                "route" -> route = reader.nextStringOrEmpty().ifBlank { "PO (Oral)" }
                "frequency" -> frequency = reader.nextStringOrEmpty()
                "indian_shorthand" -> indianShorthand = reader.nextStringOrEmpty()
                "duration" -> duration = reader.nextStringOrEmpty()
                "timing_code" -> timingCode = reader.nextStringOrEmpty().ifBlank { "AF" }
                "instructions" -> instructions = reader.nextStringOrEmpty()
                "therapy_role" -> therapyRole = reader.nextStringOrEmpty()
                "clinical_note" -> clinicalNote = reader.nextStringOrEmpty()
                "clinical_rationale" -> clinicalRationale = reader.nextStringOrEmpty()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return AdultOpdDrugDto(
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
    }

    private fun parseEscalationList(reader: JsonReader): List<EscalationStepDto> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<EscalationStepDto>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            var step = 1
            var scenario = ""
            var regimen = ""
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "step" -> step = reader.nextIntOrDefault(1)
                    "scenario" -> scenario = reader.nextStringOrEmpty()
                    "regimen" -> regimen = reader.nextStringOrEmpty()
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            list.add(EscalationStepDto(step = step, scenario = scenario, regimen = regimen))
        }
        reader.endArray()
        return list
    }

    private fun parseSafetySwaps(reader: JsonReader): SafetySwapsDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return SafetySwapsDto()
        }
        var pregnancy = ""
        var ckdElderly = ""
        var hepaticImpairment = ""
        var gastritisPud = ""
        var drugAllergy = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "pregnancy" -> pregnancy = reader.nextStringOrEmpty()
                "ckd_elderly" -> ckdElderly = reader.nextStringOrEmpty()
                "hepatic_impairment" -> hepaticImpairment = reader.nextStringOrEmpty()
                "gastritis_pud" -> gastritisPud = reader.nextStringOrEmpty()
                "drug_allergy" -> drugAllergy = reader.nextStringOrEmpty()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return SafetySwapsDto(
            pregnancy = pregnancy,
            ckdElderly = ckdElderly,
            hepaticImpairment = hepaticImpairment,
            gastritisPud = gastritisPud,
            drugAllergy = drugAllergy
        )
    }

    private fun parseInvestigations(reader: JsonReader): InvestigationsDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return InvestigationsDto()
        }
        var immediate = emptyList<String>()
        var persistent = emptyList<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "immediate_if_severe" -> immediate = reader.nextStringList()
                "if_persistent_48_72h" -> persistent = reader.nextStringList()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return InvestigationsDto(immediateIfSevere = immediate, ifPersistent4872h = persistent)
    }

    private fun JsonReader.nextStringOrEmpty(): String {
        return when (peek()) {
            JsonToken.NULL -> {
                nextNull()
                ""
            }
            JsonToken.STRING, JsonToken.NUMBER -> nextString()
            JsonToken.BOOLEAN -> nextBoolean().toString()
            else -> {
                skipValue()
                ""
            }
        }
    }

    private fun JsonReader.nextNullableString(): String? {
        return when (peek()) {
            JsonToken.NULL -> {
                nextNull()
                null
            }
            JsonToken.STRING, JsonToken.NUMBER -> nextString().takeIf { it.isNotBlank() }
            JsonToken.BOOLEAN -> nextBoolean().toString()
            else -> {
                skipValue()
                null
            }
        }
    }

    private fun JsonReader.nextIntOrDefault(default: Int): Int {
        return when (peek()) {
            JsonToken.NULL -> {
                nextNull()
                default
            }
            JsonToken.NUMBER -> runCatching { nextInt() }.getOrElse {
                runCatching { nextDouble().toInt() }.getOrElse { default }
            }
            JsonToken.STRING -> nextString().toIntOrNull() ?: default
            else -> {
                skipValue()
                default
            }
        }
    }

    private fun JsonReader.nextBooleanOrDefault(default: Boolean): Boolean {
        return when (peek()) {
            JsonToken.NULL -> {
                nextNull()
                default
            }
            JsonToken.BOOLEAN -> nextBoolean()
            JsonToken.STRING -> nextString().toBooleanStrictOrNull() ?: default
            else -> {
                skipValue()
                default
            }
        }
    }

    private fun parseInjectablesDaycareList(reader: JsonReader): List<InjectablesDaycareItemDto> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<InjectablesDaycareItemDto>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            var tier = "STAT Relief"
            var genericName = ""
            var indianBrands = emptyList<String>()
            var routeDilution = ""
            var indication = ""
            var canonicalSaltKey = ""
            var defaultSelected = false
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "tier" -> tier = reader.nextStringOrEmpty().ifBlank { "STAT Relief" }
                    "generic_name" -> genericName = reader.nextStringOrEmpty()
                    "indian_brands" -> indianBrands = reader.nextStringOrSplitList(separator = "/")
                    "route_dilution" -> routeDilution = reader.nextStringOrEmpty()
                    "indication" -> indication = reader.nextStringOrEmpty()
                    "canonical_salt_key" -> canonicalSaltKey = reader.nextStringOrEmpty()
                    "default_selected" -> defaultSelected = reader.nextBooleanOrDefault(false)
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            list.add(
                InjectablesDaycareItemDto(
                    tier = tier,
                    genericName = genericName,
                    indianBrands = indianBrands,
                    routeDilution = routeDilution,
                    indication = indication,
                    canonicalSaltKey = canonicalSaltKey,
                    defaultSelected = defaultSelected
                )
            )
        }
        reader.endArray()
        return list
    }

    private fun parseOralLocalRegimenList(reader: JsonReader): List<OralLocalRegimenItemDto> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<OralLocalRegimenItemDto>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            var layer = "Primary"
            var genericName = ""
            var indianBrands = emptyList<String>()
            var sig = ""
            var conditionTag: String? = null
            var clinicalNote = ""
            var canonicalSaltKey = ""
            var defaultSelected = true
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "layer" -> layer = reader.nextStringOrEmpty().ifBlank { "Primary" }
                    "generic_name" -> genericName = reader.nextStringOrEmpty()
                    "indian_brands" -> indianBrands = reader.nextStringOrSplitList(separator = "/")
                    "sig" -> sig = reader.nextStringOrEmpty()
                    "condition_tag" -> conditionTag = reader.nextNullableString()
                    "clinical_note" -> clinicalNote = reader.nextStringOrEmpty()
                    "canonical_salt_key" -> canonicalSaltKey = reader.nextStringOrEmpty()
                    "default_selected" -> defaultSelected = reader.nextBooleanOrDefault(true)
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            list.add(
                OralLocalRegimenItemDto(
                    layer = layer,
                    genericName = genericName,
                    indianBrands = indianBrands,
                    sig = sig,
                    conditionTag = conditionTag,
                    clinicalNote = clinicalNote,
                    canonicalSaltKey = canonicalSaltKey,
                    defaultSelected = defaultSelected
                )
            )
        }
        reader.endArray()
        return list
    }

    private fun parseClinicalGuide(reader: JsonReader): ClinicalGuideDto {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return ClinicalGuideDto()
        }
        var escalationLadder = ""
        var safetySwaps = SafetySwapsDto()
        var advice = emptyList<String>()
        var labsIfPersistent = emptyList<String>()
        var followUp = ""
        var redFlags = emptyList<String>()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "escalation_ladder" -> {
                    escalationLadder = if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        parseEscalationList(reader).joinToString(" → ") { it.regimen }
                    } else {
                        reader.nextStringOrEmpty()
                    }
                }
                "safety_swaps" -> safetySwaps = parseSafetySwaps(reader)
                "advice" -> advice = reader.nextStringOrSplitList(separator = ";")
                "labs_if_persistent" -> labsIfPersistent = reader.nextStringOrSplitList(separator = ",")
                "follow_up" -> followUp = reader.nextStringOrEmpty()
                "red_flags" -> redFlags = reader.nextStringOrSplitList(separator = ",")
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return ClinicalGuideDto(
            escalationLadder = escalationLadder,
            safetySwaps = safetySwaps,
            advice = advice,
            labsIfPersistent = labsIfPersistent,
            followUp = followUp,
            redFlags = redFlags
        )
    }

    private fun JsonReader.nextStringOrSplitList(separator: String): List<String> {
        return when (peek()) {
            JsonToken.BEGIN_ARRAY -> nextStringList()
            JsonToken.STRING -> nextStringOrEmpty()
                .split(separator)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            JsonToken.NULL -> {
                nextNull()
                emptyList()
            }
            else -> {
                skipValue()
                emptyList()
            }
        }
    }

    private fun JsonReader.nextStringList(): List<String> {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            skipValue()
            return emptyList()
        }
        val list = mutableListOf<String>()
        beginArray()
        while (hasNext()) {
            val v = nextStringOrEmpty().trim()
            if (v.isNotEmpty()) list.add(v)
        }
        endArray()
        return list
    }

    fun toSeedPackages(conditions: List<AdultOpdConditionDto>): List<SeedTemplatePackage> {
        return conditions.mapIndexed { index, cond ->
            val resolvedDrugs = if (cond.oralLocalRegimen.isNotEmpty()) {
                cond.oralLocalRegimen.mapIndexed { dIdx, item -> item.toDomain(dIdx + 1) }
            } else {
                cond.drugs.map { it.toDomain() }
            }
            val defaultDrugs = resolvedDrugs.filter { it.isDefaultSelected }.ifEmpty { resolvedDrugs.take(3) }
            val followUpRaw = cond.clinicalGuide.followUp.ifBlank { cond.followUpTimeline }
            val templateEntity = OpdTemplateEntity(
                diagnosisName = cond.resolvedName,
                conditionId = (index + 1).toLong(),
                specialty = cond.specialty,
                aliasesCsv = (cond.searchSynonyms + cond.aliases + cond.icd10Code + cond.symptoms + cond.presentingSymptoms.chiefComplaints).distinct().joinToString(", "),
                followUpPlan = if (followUpRaw.startsWith("Review", ignoreCase = true)) followUpRaw else "Review in $followUpRaw or immediately if red-flag symptoms appear.",
                investigationsCsv = (cond.clinicalGuide.labsIfPersistent + cond.investigations.immediateIfSevere + cond.pointOfCareTests).distinct().joinToString(", "),
                adviceCsv = (cond.clinicalGuide.advice + cond.nonPharmacologicalAdvice + cond.dietAndHydration).distinct().joinToString(" | "),
                useCount = when (cond.opdFootfallTier) {
                    "very_high" -> 25 - (index % 5)
                    "high" -> 15 - (index % 5)
                    else -> 8
                },
                lastUsedAt = System.currentTimeMillis() - (index * 3600000L),
                isMine = 0,
                isBuiltIn = 1,
                caseCategory = cond.category
            )

            val drugEntities = defaultDrugs.mapIndexed { dIdx, drug ->
                TemplateDrugEntity(
                    templateId = 0L,
                    genericName = drug.genericName,
                    brandName = drug.primaryBrandName,
                    doseStrength = drug.adultDose,
                    route = drug.route,
                    frequency = drug.frequency,
                    duration = drug.duration,
                    instructions = drug.instructions,
                    therapyRole = drug.therapyRole.ifBlank { drug.layer },
                    preferredBrandId = null,
                    sortOrder = dIdx + 1
                )
            }

            SeedTemplatePackage(template = templateEntity, drugs = drugEntities)
        }
    }
}
