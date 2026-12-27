package com.example.data.repository

import android.content.Context
import android.util.LruCache
import androidx.room.withTransaction
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.AdultOpdProtocolDao
import com.example.data.local.dao.DrugDao
import com.example.data.local.dao.QuickTemplateDao
import com.example.data.local.entity.AdultOpdProtocolEntity
import com.example.data.local.entity.OpdTemplateEntity
import com.example.data.local.entity.QuickRxDraftEntity
import com.example.data.local.entity.TemplateDrugEntity
import com.example.data.local.entity.TemplateEditPatternEntity
import com.example.data.seed.AdultOpdJsonParser
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.EscalationStep
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.OpdTemplate
import com.example.domain.clinical.SafetySwaps
import com.example.domain.clinical.TemplateDrug
import com.example.domain.repository.QuickDraftContainer
import com.example.domain.repository.QuickRxRepository
import com.example.domain.text.DrugNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Room + FTS4 backed [QuickRxRepository] serving the 65-condition Indian Adult OPD Clinical Database
 * directly from indexed SQLite (`adult_opd_protocols` + `adult_opd_protocols_fts`) with an O(1)
 * decoded-protocol [LruCache], plus user-saved custom templates and active draft persistence.
 */
class RoomQuickRxRepository(
    private val context: Context,
    private val quickTemplateDao: QuickTemplateDao,
    private val drugDao: DrugDao,
    private val adultOpdProtocolDao: AdultOpdProtocolDao,
    private val database: RxSheetDatabase? = null,
    private val serializer: DraftJsonSerializer = DraftJsonSerializer()
) : QuickRxRepository {

    private val populateMutex = Mutex()
    @Volatile
    private var protocolsPopulated: Boolean = false

    private val decodedProtocolCache = LruCache<Long, OpdTemplate>(128)

    private suspend fun ensureAdultProtocolsPopulated() {
        if (protocolsPopulated) return
        populateMutex.withLock {
            if (protocolsPopulated) return@withLock
            if (adultOpdProtocolDao.countAll() > 0) {
                protocolsPopulated = true
                return@withLock
            }
            val parsedEntities = buildProtocolEntitiesFromAsset()
            if (parsedEntities.isNotEmpty()) {
                val db = database
                if (db != null) {
                    db.withTransaction {
                        adultOpdProtocolDao.insertAll(parsedEntities)
                    }
                    db.rebuildAdultOpdProtocolsFts()
                } else {
                    adultOpdProtocolDao.insertAll(parsedEntities)
                }
                protocolsPopulated = true
            }
        }
    }

    private fun decodeProtocol(entity: AdultOpdProtocolEntity): OpdTemplate {
        decodedProtocolCache.get(entity.id)?.let { return it }
        val payload = serializer.decodeProtocolPayload(entity.payloadJson)
        val aliases = entity.aliasesCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val resolved = OpdTemplate(
            id = entity.id,
            diagnosisName = entity.diagnosisName,
            conditionId = entity.conditionId,
            specialty = entity.specialty,
            icd10Code = entity.icd10Code,
            subCategory = entity.subCategory,
            opdFootfallTier = entity.opdFootfallTier,
            targetGroup = payload.targetGroup,
            bodhiMappingTags = payload.bodhiMappingTags,
            clinicalTags = payload.clinicalTags,
            aliases = aliases,
            items = payload.items.map { it.toDomain() },
            investigations = payload.investigations,
            advice = payload.advice,
            dietAndHydration = payload.dietAndHydration,
            followUpPlan = payload.followUpPlan.ifBlank {
                "Review in 48–72h or immediately if red-flag symptoms appear."
            },
            useCount = entity.useCount,
            lastUsedAt = entity.lastUsedAt,
            isMine = false,
            isBuiltIn = true,
            caseCategory = entity.caseCategory,
            conditionKey = entity.conditionKey,
            presentingSymptomsSummary = entity.presentingSymptoms,
            chiefComplaints = payload.chiefComplaints,
            associatedSymptoms = payload.associatedSymptoms,
            clinicalSummary = payload.clinicalSummary,
            triageVitals = payload.triageVitals,
            historyScreen = payload.historyScreen,
            differentialDiagnoses = payload.differentialDiagnoses,
            injectableNeed = payload.injectableNeed,
            statInjectables = payload.statInjectables.map { it.toDomain() },
            daycareDrips = payload.daycareDrips.map { it.toDomain() },
            clinicProcedures = payload.clinicProcedures,
            shortCourseParenteralSwitch = payload.shortCourseParenteralSwitch,
            patientExpectationSafeOption = payload.patientExpectationSafeOption,
            injectableTrapsToAvoid = payload.injectableTrapsToAvoid,
            adultOpdDrugs = payload.adultOpdDrugs.map { it.toDomain() },
            safetySwaps = payload.safetySwaps?.let {
                SafetySwaps(it.pregnancy, it.ckdElderly, it.hepaticImpairment, it.gastritisPud, it.drugAllergy)
            },
            irrationalFdcsToAvoid = payload.irrationalFdcsToAvoid,
            pointOfCareTests = payload.pointOfCareTests,
            immediateLabs = payload.immediateLabs,
            persistentLabs = payload.persistentLabs,
            redFlags = payload.redFlags,
            escalationLadder = payload.escalationLadder.map {
                EscalationStep(it.step, it.scenario, it.regimen)
            },
            guidelineRefs = payload.guidelineRefs,
            acuity = payload.acuity,
            triageNote = payload.triageNote,
            injectableSafetyTrap = payload.injectableSafetyTrap,
            escalationLadderSummary = payload.escalationLadderSummary
        )
        decodedProtocolCache.put(entity.id, resolved)
        return resolved
    }

    override fun observeTopTemplates(limit: Int): Flow<List<OpdTemplate>> {
        val effectiveLimit = limit.coerceAtLeast(100)
        val protocolsFlow = adultOpdProtocolDao.observeAll(effectiveLimit)
            .onStart { ensureAdultProtocolsPopulated() }
        return combine(protocolsFlow, quickTemplateDao.observeTopTemplates(limit)) { protocolEntities, templateEntities ->
            val adultTemplates = if (protocolEntities.isNotEmpty()) {
                protocolEntities.map(::decodeProtocol)
            } else {
                hydrateTemplates(templateEntities.filter { it.isBuiltIn != 0 })
            }
            val customTemplates = hydrateTemplates(templateEntities.filter { it.isBuiltIn == 0 })
            (adultTemplates + customTemplates).take(effectiveLimit)
        }.flowOn(Dispatchers.IO)
    }

    override suspend fun searchTemplates(query: String, limit: Int): List<OpdTemplate> =
        withContext(Dispatchers.IO) {
            ensureAdultProtocolsPopulated()
            val effectiveLimit = limit.coerceAtLeast(100)
            val clean = query.trim()
            if (clean.isEmpty()) {
                val allProtocols = adultOpdProtocolDao.getAllSnapshot(effectiveLimit).map(::decodeProtocol)
                return@withContext if (allProtocols.isNotEmpty()) {
                    allProtocols
                } else {
                    hydrateTemplates(quickTemplateDao.getBuiltInTemplatesSnapshot()).take(effectiveLimit)
                }
            }

            val tokens = DrugNormalizer.tokenizeQuery(clean)
            val ftsQuery = DrugNormalizer.buildFtsPrefixQuery(tokens)
            val matchedProtocolEntities = if (ftsQuery.isNotEmpty()) {
                adultOpdProtocolDao.searchFts(ftsQuery, clean, effectiveLimit).ifEmpty {
                    adultOpdProtocolDao.searchSubstringFallback(clean, effectiveLimit)
                }
            } else {
                adultOpdProtocolDao.searchSubstringFallback(clean, effectiveLimit)
            }

            val matchedAdult = matchedProtocolEntities.map(::decodeProtocol)
            val customEntities = quickTemplateDao.searchTemplates(clean, limit)
            val customTemplates = hydrateTemplates(customEntities.filter { it.isBuiltIn == 0 })
            (matchedAdult + customTemplates).distinctBy { it.id }.take(effectiveLimit)
        }

    private suspend fun hydrateTemplates(entities: List<OpdTemplateEntity>): List<OpdTemplate> {
        if (entities.isEmpty()) return emptyList()
        val ids = entities.map { it.id }
        val drugsByTemplateId = quickTemplateDao.getDrugsForTemplates(ids)
            .groupBy { it.templateId }
        return entities.map { entity ->
            entity.toDomain(drugsByTemplateId[entity.id].orEmpty())
        }
    }

    override suspend fun saveTemplate(template: OpdTemplate): Long {
        val entity = OpdTemplateEntity(
            id = if (template.id >= 1000L) 0L else template.id,
            diagnosisName = template.diagnosisName,
            conditionId = template.conditionId,
            specialty = template.specialty,
            aliasesCsv = template.aliases.joinToString(", "),
            followUpPlan = template.followUpPlan,
            investigationsCsv = template.investigations.joinToString(", "),
            adviceCsv = template.advice.joinToString(", "),
            useCount = template.useCount,
            lastUsedAt = template.lastUsedAt,
            isMine = 1,
            isBuiltIn = 0,
            caseCategory = template.caseCategory
        )
        val templateId = quickTemplateDao.insertTemplate(entity)
        quickTemplateDao.deleteDrugsForTemplate(templateId)

        val drugEntities = template.items.mapIndexed { idx, drug ->
            TemplateDrugEntity(
                templateId = templateId,
                genericName = drug.genericName,
                brandName = resolveBestBrandName(drug),
                doseStrength = drug.doseStrength,
                route = drug.route,
                frequency = drug.frequency,
                duration = drug.duration,
                instructions = drug.instructions,
                therapyRole = drug.therapyRole,
                preferredBrandId = drug.preferredBrandId,
                sortOrder = idx + 1
            )
        }
        quickTemplateDao.insertTemplateDrugs(drugEntities)
        return templateId
    }

    private suspend fun resolveBestBrandName(drug: TemplateDrug): String {
        val prefId = drug.preferredBrandId
        if (prefId != null) {
            val tuple = drugDao.getDrugById(prefId)
            if (tuple != null && !tuple.drug.isDiscontinued) {
                return tuple.drug.name
            }
        }
        val lowerGeneric = drug.genericName.lowercase()
        val matches = drugDao.fetchByCompositionPrefixRange(
            lowerBound = lowerGeneric,
            upperBound = lowerGeneric + "z",
            activeOnly = 1,
            recentsOnly = 0,
            limit = 5
        )
        val best = matches.minByOrNull { it.drug.priceInr ?: Double.MAX_VALUE }
        return best?.drug?.name ?: drug.brandName
    }

    override suspend fun incrementUseCount(templateId: Long) {
        if (templateId < 1000L) {
            quickTemplateDao.incrementUseCount(templateId)
        }
    }

    override suspend fun deleteTemplate(templateId: Long) {
        if (templateId >= 1000L) return
        quickTemplateDao.deleteDrugsForTemplate(templateId)
        quickTemplateDao.deleteTemplateById(templateId)
    }

    override fun observeActiveDraft(): Flow<QuickDraftContainer?> {
        return quickTemplateDao.observeActiveDraft().map { entity ->
            if (entity == null || entity.draftJson.isBlank()) return@map null
            val draft = serializer.decodeDraft(entity.draftJson) ?: return@map null
            QuickDraftContainer(
                patientName = entity.patientName,
                draft = draft,
                patientContext = serializer.decodePatientContext(entity.patientContextJson),
                updatedAt = entity.updatedAt
            )
        }
    }

    override suspend fun saveActiveDraft(
        patientName: String,
        draft: OpdPrescriptionDraft,
        patientContext: ClinicalPatientContext
    ) {
        val entity = QuickRxDraftEntity(
            id = 1,
            patientName = patientName,
            draftJson = serializer.encodeDraft(draft),
            patientContextJson = serializer.encodePatientContext(patientContext),
            updatedAt = System.currentTimeMillis()
        )
        quickTemplateDao.saveActiveDraft(entity)
    }

    override suspend fun clearActiveDraft() {
        quickTemplateDao.clearActiveDraft()
    }

    override suspend fun getEditPatternCount(templateId: Long, editSig: String): Int {
        return quickTemplateDao.getEditPattern(templateId, editSig)?.hitCount ?: 0
    }

    override suspend fun recordEditPattern(templateId: Long, editSig: String): Int {
        val existing = quickTemplateDao.getEditPattern(templateId, editSig)
        val newCount = (existing?.hitCount ?: 0) + 1
        quickTemplateDao.upsertEditPattern(
            TemplateEditPatternEntity(
                id = existing?.id ?: 0L,
                templateId = templateId,
                editSignature = editSig,
                hitCount = newCount
            )
        )
        return newCount
    }

    private fun OpdTemplateEntity.toDomain(drugEntities: List<TemplateDrugEntity>): OpdTemplate {
        return OpdTemplate(
            id = id,
            diagnosisName = diagnosisName,
            conditionId = conditionId,
            specialty = specialty,
            aliases = aliasesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            items = drugEntities.map { de ->
                TemplateDrug(
                    genericName = de.genericName,
                    brandName = de.brandName,
                    doseStrength = de.doseStrength,
                    route = de.route,
                    frequency = de.frequency,
                    duration = de.duration,
                    instructions = de.instructions,
                    therapyRole = de.therapyRole,
                    preferredBrandId = de.preferredBrandId
                )
            },
            investigations = investigationsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            advice = adviceCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            followUpPlan = followUpPlan,
            useCount = useCount,
            lastUsedAt = lastUsedAt,
            isMine = isMine == 1,
            isBuiltIn = isBuiltIn == 1,
            caseCategory = caseCategory
        )
    }

    /**
     * Fallback one-time seeder from `indian_adult_opd_clinical_db_v2.json` used only if
     * `adult_opd_protocols` was not hydrated from the prebuilt compressed database.
     */
    private fun buildProtocolEntitiesFromAsset(): List<AdultOpdProtocolEntity> {
        val adultConditions = AdultOpdJsonParser.parseAsset(context)
        if (adultConditions.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        return adultConditions.mapIndexed { idx, cond ->
            val resolvedDrugs = if (cond.oralLocalRegimen.isNotEmpty()) {
                cond.oralLocalRegimen.mapIndexed { dIdx, item -> item.toDomain(dIdx + 1) }
            } else {
                cond.drugs.sortedBy { it.sortOrder }.map { it.toDomain() }
            }
            val resolvedStatInjectables = if (cond.injectablesDaycare.isNotEmpty()) {
                cond.injectablesDaycare.map { it.toDomain() }
            } else {
                cond.injectablesAndDaycare.statInjectables.map { it.toDomain() }
            }
            val resolvedDrips = if (cond.injectablesDaycare.isNotEmpty()) {
                emptyList()
            } else {
                cond.injectablesAndDaycare.daycareDripProtocols.map { it.toDomain() }
            }
            val resolvedProcedures = if (cond.injectablesDaycare.isNotEmpty()) {
                emptyList()
            } else {
                cond.injectablesAndDaycare.clinicNebulizationOrProcedures
            }
            val resolvedSafetySwaps = if (cond.clinicalGuide.safetySwaps.toDomain().hasAnyContent) {
                cond.clinicalGuide.safetySwaps.toDomain()
            } else {
                cond.safetySwaps.toDomain()
            }
            val resolvedSymptoms = (cond.symptoms + cond.presentingSymptoms.chiefComplaints + cond.presentingSymptoms.associatedSymptoms)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val resolvedAliases = (cond.searchSynonyms + cond.aliases + cond.icd10Code + resolvedSymptoms + cond.clinicalTags + cond.bodhiMappingTags)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val resolvedAdvice = (cond.clinicalGuide.advice + cond.nonPharmacologicalAdvice)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val resolvedPersistentLabs = (cond.clinicalGuide.labsIfPersistent + cond.investigations.ifPersistent4872h)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val resolvedRedFlags = (cond.clinicalGuide.redFlags + cond.precautionsAndRedFlags)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val resolvedTraps = buildList {
                if (cond.injectableSafetyTrap.isNotBlank()) add(cond.injectableSafetyTrap.trim())
                addAll(cond.injectablesAndDaycare.injectableTrapsToAvoid.map { it.trim() }.filter { it.isNotEmpty() })
            }.distinct()
            val resolvedFollowUp = cond.clinicalGuide.followUp.ifBlank { cond.followUpTimeline }.trim()
            val formattedFollowUp = when {
                resolvedFollowUp.isBlank() -> "Review in 48–72h or immediately if red-flag symptoms appear."
                resolvedFollowUp.startsWith("Review", ignoreCase = true) -> resolvedFollowUp
                else -> "Review in $resolvedFollowUp or immediately if red-flag symptoms appear."
            }
            val escalationSummary = cond.clinicalGuide.escalationLadder.ifBlank {
                cond.escalationLadder.joinToString(" → ") { it.regimen }
            }
            val template = OpdTemplate(
                id = 1000L + idx,
                diagnosisName = cond.resolvedName,
                conditionId = (idx + 1).toLong(),
                specialty = cond.specialty,
                icd10Code = cond.icd10Code,
                subCategory = cond.subCategory,
                opdFootfallTier = cond.opdFootfallTier,
                bodhiMappingTags = cond.bodhiMappingTags,
                clinicalTags = cond.clinicalTags,
                aliases = resolvedAliases,
                items = resolvedDrugs.map { d ->
                    TemplateDrug(
                        genericName = d.genericName,
                        brandName = d.primaryBrandName,
                        brandSampleFull = d.brandNameSample.ifBlank { d.primaryBrandName },
                        formulation = d.formulation,
                        layer = d.layer,
                        doseStrength = d.adultDose,
                        route = d.route,
                        frequency = d.frequency,
                        duration = d.duration,
                        timingCode = d.timingCode,
                        instructions = d.instructions,
                        therapyRole = d.therapyRole.ifBlank { d.layer },
                        indianShorthand = d.indianShorthand,
                        maxDailyCap = d.maxDailyCap,
                        clinicalRationale = d.clinicalRationale.ifBlank { d.clinicalNote },
                        isDefaultSelected = d.isDefaultSelected,
                        conditionalTag = d.conditionalTag,
                        saltSearchKeys = d.saltSearchKeys,
                        sortOrder = d.sortOrder,
                        canonicalSaltKey = d.canonicalSaltKey,
                        clinicalNote = d.clinicalNote.ifBlank { d.clinicalRationale }
                    )
                },
                investigations = (cond.pointOfCareTests + cond.investigations.immediateIfSevere + resolvedPersistentLabs).distinct(),
                advice = resolvedAdvice,
                dietAndHydration = cond.dietAndHydration,
                followUpPlan = formattedFollowUp,
                useCount = when (cond.opdFootfallTier) {
                    "very_high" -> 80 - idx
                    "high" -> 50 - (idx % 20)
                    else -> 25
                },
                lastUsedAt = now - (idx * 600_000L),
                isMine = false,
                isBuiltIn = true,
                caseCategory = cond.category,
                conditionKey = cond.conditionId.ifBlank { "cond_${idx + 1}" },
                presentingSymptomsSummary = resolvedSymptoms.joinToString(", "),
                chiefComplaints = cond.presentingSymptoms.chiefComplaints.ifEmpty { resolvedSymptoms.take(3) },
                associatedSymptoms = cond.presentingSymptoms.associatedSymptoms.ifEmpty { resolvedSymptoms.drop(3) },
                clinicalSummary = cond.triageNote.ifBlank { cond.triageCheck.clinicalSummary },
                triageVitals = cond.triageCheck.vitalsToCheck,
                historyScreen = cond.triageCheck.historyScreen,
                differentialDiagnoses = cond.triageCheck.differentialDiagnoses,
                injectableNeed = cond.injectableIndication.ifBlank { cond.triageCheck.injectableNeed },
                statInjectables = resolvedStatInjectables,
                daycareDrips = resolvedDrips,
                clinicProcedures = resolvedProcedures,
                shortCourseParenteralSwitch = cond.injectablesAndDaycare.shortCourseParenteralSwitch,
                patientExpectationSafeOption = cond.injectablesAndDaycare.patientExpectationSafeOption,
                injectableTrapsToAvoid = resolvedTraps,
                adultOpdDrugs = resolvedDrugs,
                safetySwaps = resolvedSafetySwaps,
                irrationalFdcsToAvoid = cond.irrationalFdcsToAvoid,
                pointOfCareTests = cond.pointOfCareTests,
                immediateLabs = cond.investigations.immediateIfSevere,
                persistentLabs = resolvedPersistentLabs,
                redFlags = resolvedRedFlags,
                escalationLadder = cond.escalationLadder.map { it.toDomain() },
                guidelineRefs = cond.guidelineRefs,
                acuity = cond.acuity,
                triageNote = cond.triageNote.ifBlank { cond.triageCheck.clinicalSummary },
                injectableSafetyTrap = cond.injectableSafetyTrap.ifBlank {
                    cond.injectablesAndDaycare.injectableTrapsToAvoid.joinToString(" • ")
                },
                escalationLadderSummary = escalationSummary
            )
            AdultOpdProtocolEntity(
                id = template.id,
                conditionKey = template.conditionKey,
                conditionId = template.conditionId ?: (idx + 1).toLong(),
                diagnosisName = template.diagnosisName,
                icd10Code = template.icd10Code,
                specialty = template.specialty,
                caseCategory = template.caseCategory,
                subCategory = template.subCategory,
                opdFootfallTier = template.opdFootfallTier,
                useCount = template.useCount,
                lastUsedAt = template.lastUsedAt,
                aliasesCsv = template.aliases.joinToString(", "),
                presentingSymptoms = template.presentingSymptomsSummary,
                payloadJson = serializer.encodeProtocolPayload(template.toProtocolPayloadDto())
            )
        }
    }
}
