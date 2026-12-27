package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.clinical.ClinicalHomeSearchMode
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.ConditionSymptomEvidence
import com.example.domain.clinical.FollowUpAnswer
import com.example.domain.clinical.FollowUpQuestion
import com.example.domain.clinical.FollowUpQuestionKind
import com.example.domain.clinical.GenericSafetyEvaluation
import com.example.domain.clinical.engine.ClinicalCrossLinkMatcher
import com.example.domain.clinical.engine.DifferentialRankingEngine
import com.example.domain.clinical.engine.FollowUpQuestionEngine
import com.example.domain.clinical.engine.ManagementGuidanceEngine
import com.example.domain.clinical.engine.PrescriptionDraftComposer
import com.example.domain.clinical.engine.SymptomClusterEngine
import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.model.BodhiConditionMatch
import com.example.domain.model.BodhiSymptom
import com.example.domain.model.Drug
import com.example.domain.model.SuggestedGeneric
import com.example.domain.repository.ClinicalLookupRepository
import com.example.domain.repository.DrugRepository
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.RecentDrugRepository
import com.example.domain.usecase.SearchDrugsUseCase
import com.example.ui.shared.DrugPickerDelegate
import com.example.ui.shared.PrescriptionEditorAction
import com.example.ui.shared.PrescriptionEditorDelegate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Feature ViewModel for the BODHI-S / BODHI-M Clinical Assessment, Disease Profile,
 * Treatment Selection, and Wizard OPD Prescription flow.
 *
 * All UI interactions flow through [onAction], while shared patient context and
 * active prescription draft state live in [ActiveConsultationStore].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ClinicalAssessmentViewModel(
    private val clinicalLookupRepository: ClinicalLookupRepository,
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository,
    private val sessionStore: ActiveConsultationStore,
    private val safetyEngine: PrescriptionSafetyEngine = PrescriptionSafetyEngine.Default,
    private val searchDrugsUseCase: SearchDrugsUseCase = SearchDrugsUseCase(drugRepository, recentDrugRepository),
    private val quickRxRepository: QuickRxRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ClinicalAssessmentUiState(
            patientContext = sessionStore.state.value.patientContext,
            prescriptionDraft = sessionStore.state.value.prescriptionDraft,
            validationResult = sessionStore.state.value.validationResult
        )
    )
    val uiState: StateFlow<ClinicalAssessmentUiState> = _uiState.asStateFlow()

    private val drugPickerDelegate = DrugPickerDelegate(
        searchDrugsUseCase = searchDrugsUseCase,
        scope = viewModelScope,
        activeOnlyProvider = { true }
    )
    private val editorDelegate = PrescriptionEditorDelegate(
        sessionStore = sessionStore,
        searchDrugsUseCase = searchDrugsUseCase,
        scope = viewModelScope
    )

    private val symptomQueryFlow = MutableStateFlow("")
    private val selectedCategoryFlow = MutableStateFlow<String?>(null)
    private val selectedSymptomsFlow = MutableStateFlow<List<BodhiSymptom>>(emptyList())
    private val negativeSymptomsFlow = MutableStateFlow<List<BodhiSymptom>>(emptyList())
    private val skippedQuestionIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val patientContextFlow = MutableStateFlow(sessionStore.state.value.patientContext)
    private val requireAllFlow = MutableStateFlow(false)
    private val matchingConditionsFlow = MutableStateFlow<List<BodhiConditionMatch>>(emptyList())
    private val selectedConditionFlow = MutableStateFlow<BodhiConditionMatch?>(null)
    private val inspectedConditionFlow = MutableStateFlow<BodhiConditionMatch?>(null)
    private val selectedGenericFlow = MutableStateFlow<SuggestedGeneric?>(null)

    private val diagnosisQueryFlow = MutableStateFlow("")
    private val diagnosisSpecialtyFlow = MutableStateFlow<String?>(null)
    private val diagnosisTriageFlow = MutableStateFlow<String?>(null)

    private var symptomCatalogById: Map<Long, BodhiSymptom> = emptyMap()
    private var evidenceCacheIds: List<Long> = emptyList()
    private var evidenceCache: Map<Long, List<ConditionSymptomEvidence>> = emptyMap()

    private var alternativesJob: Job? = null
    private var brandIndicationsJob: Job? = null

    init {
        viewModelScope.launch {
            clinicalLookupRepository.ensureClinicalGraphSeeded()
        }

        viewModelScope.launch {
            drugRepository.ensureSeeded()
        }

        viewModelScope.launch {
            drugPickerDelegate.state.collect { picker ->
                _uiState.update {
                    it.copy(
                        rxDrugPickerQuery = picker.query,
                        rxDrugPickerResults = picker.results,
                        rxDrugPickerRecents = picker.recents,
                        rxDrugPickerStaples = picker.staples,
                        isSearchingRxDrugs = picker.isSearching,
                        catalogInitState = picker.catalogInitState
                    )
                }
            }
        }

        // Sync shared session store (patientContext, prescriptionDraft, validationResult)
        viewModelScope.launch {
            sessionStore.state.collect { session ->
                patientContextFlow.value = session.patientContext
                _uiState.update { current ->
                    val evaluatedGenerics = if (current.suggestedGenerics.isNotEmpty()) {
                        evaluateAllGenericsSafety(current.suggestedGenerics, session.patientContext)
                    } else {
                        current.genericSafetyEvaluations
                    }
                    val evaluatedInspectedGenerics = if (current.inspectedConditionGenerics.isNotEmpty()) {
                        evaluateAllGenericsSafety(current.inspectedConditionGenerics, session.patientContext)
                    } else {
                        current.inspectedConditionGenericSafety
                    }
                    current.copy(
                        patientContext = session.patientContext,
                        prescriptionDraft = session.prescriptionDraft,
                        validationResult = session.validationResult,
                        diagnosisState = current.diagnosisState.copy(
                            inspectedConditionGenericSafety = evaluatedInspectedGenerics
                        ),
                        conditionDetailState = current.conditionDetailState.copy(
                            genericSafetyEvaluations = evaluatedGenerics
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            clinicalLookupRepository.observeGraphStats().collect { stats ->
                _uiState.update { it.copy(graphStats = stats) }
            }
        }

        viewModelScope.launch {
            clinicalLookupRepository.observeSymptomCategories().collect { categories ->
                _uiState.update { current ->
                    current.copy(symptomState = current.symptomState.copy(categories = categories))
                }
            }
        }

        // Reactive symptom search
        viewModelScope.launch {
            combine(symptomQueryFlow, selectedCategoryFlow) { query, category ->
                query to category
            }
                .distinctUntilChanged()
                .flatMapLatest { (query, category) ->
                    clinicalLookupRepository.searchSymptoms(
                        query = query,
                        category = category,
                        limit = 200
                    )
                }
                .collect { symptoms ->
                    if (symptomQueryFlow.value.isBlank() && selectedCategoryFlow.value == null) {
                        symptomCatalogById = symptoms.associateBy { it.id }
                    } else {
                        val mutable = symptomCatalogById.toMutableMap()
                        symptoms.forEach { mutable[it.id] = it }
                        symptomCatalogById = mutable
                    }
                    _uiState.update { current ->
                        current.copy(symptomState = current.symptomState.copy(availableSymptoms = symptoms))
                    }
                }
        }

        // Specialty condition counts (BODHI-M)
        viewModelScope.launch {
            diagnosisTriageFlow
                .flatMapLatest { triage ->
                    clinicalLookupRepository.observeConditionSpecialtyCounts(triage)
                }
                .collect { specialtyCounts ->
                    _uiState.update { current ->
                        current.copy(
                            diagnosisState = current.diagnosisState.copy(diagnosisSpecialties = specialtyCounts)
                        )
                    }
                }
        }

        // Diagnosis-first catalog search (BODHI-M)
        viewModelScope.launch {
            combine(
                diagnosisQueryFlow,
                diagnosisSpecialtyFlow,
                diagnosisTriageFlow
            ) { query, specialty, triage ->
                Triple(query, specialty, triage)
            }
                .distinctUntilChanged()
                .flatMapLatest { (query, specialty, triage) ->
                    _uiState.update { current ->
                        current.copy(
                            diagnosisState = current.diagnosisState.copy(isLoadingDiagnosisResults = true)
                        )
                    }
                    clinicalLookupRepository.searchConditionsByDiagnosis(
                        query = query,
                        specialty = specialty,
                        triageLevel = triage,
                        limit = 1000
                    )
                }
                .collect { conditions ->
                    _uiState.update { current ->
                        current.copy(
                            diagnosisState = current.diagnosisState.copy(
                                diagnosisSearchResults = conditions,
                                isLoadingDiagnosisResults = false
                            )
                        )
                    }
                }
        }

        // Selected symptoms -> matching conditions
        viewModelScope.launch {
            combine(selectedSymptomsFlow, requireAllFlow) { symptoms, requireAll ->
                symptoms.map { it.id } to requireAll
            }
                .distinctUntilChanged()
                .flatMapLatest { (ids, requireAll) ->
                    if (ids.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        _uiState.update { current ->
                            current.copy(
                                symptomState = current.symptomState.copy(isLoadingConditions = true)
                            )
                        }
                        clinicalLookupRepository.observeConditionsForSymptoms(
                            symptomIds = ids,
                            requireAllSymptoms = requireAll
                        )
                    }
                }
                .collect { conditions ->
                    matchingConditionsFlow.value = conditions
                    val currentSelectedId = selectedConditionFlow.value?.conditionId
                    val refreshedSelection = conditions.firstOrNull { it.conditionId == currentSelectedId }
                    _uiState.update { current ->
                        current.copy(
                            symptomState = current.symptomState.copy(
                                matchingConditions = conditions,
                                isLoadingConditions = false
                            ),
                            conditionDetailState = current.conditionDetailState.copy(
                                selectedCondition = refreshedSelection ?: current.selectedCondition
                            )
                        )
                    }
                }
        }

        // Adaptive reasoning: symptom clusters, differential ranking & follow-up questions
        viewModelScope.launch {
            combine(
                matchingConditionsFlow,
                selectedSymptomsFlow,
                negativeSymptomsFlow,
                skippedQuestionIdsFlow,
                patientContextFlow
            ) { conditions, positive, negative, skipped, context ->
                ReasoningInputs(conditions, positive, negative, skipped, context)
            }.collect { inputs ->
                val clusters = SymptomClusterEngine.cluster(inputs.positiveSymptoms)
                if (inputs.conditions.isEmpty()) {
                    _uiState.update { current ->
                        current.copy(
                            symptomState = current.symptomState.copy(
                                symptomClusters = clusters,
                                rankedDifferentials = emptyList(),
                                followUpQuestions = emptyList()
                            )
                        )
                    }
                    return@collect
                }

                val conditionIds = inputs.conditions.map { it.conditionId }
                if (conditionIds != evidenceCacheIds) {
                    evidenceCache = clinicalLookupRepository.getSymptomEvidenceForConditions(conditionIds)
                    evidenceCacheIds = conditionIds
                }

                val ranked = DifferentialRankingEngine.rank(
                    candidates = inputs.conditions,
                    selectedSymptoms = inputs.positiveSymptoms,
                    negativeSymptoms = inputs.negativeSymptoms,
                    evidenceByCondition = evidenceCache,
                    patientContext = inputs.patientContext
                )

                val questions = FollowUpQuestionEngine.generate(
                    topDifferentials = ranked,
                    selectedSymptoms = inputs.positiveSymptoms,
                    negativeSymptoms = inputs.negativeSymptoms,
                    skippedQuestionIds = inputs.skippedQuestionIds,
                    evidenceByCondition = evidenceCache,
                    symptomLookupById = symptomCatalogById,
                    patientContext = inputs.patientContext,
                    maxQuestions = 4
                )

                _uiState.update { current ->
                    current.copy(
                        symptomState = current.symptomState.copy(
                            symptomClusters = clusters,
                            rankedDifferentials = ranked,
                            followUpQuestions = questions
                        )
                    )
                }
            }
        }

        // Selected condition + patient context -> management guidance
        viewModelScope.launch {
            combine(selectedConditionFlow, patientContextFlow) { condition, context ->
                condition to context
            }.collect { (condition, context) ->
                val guidance = condition?.let { ManagementGuidanceEngine.generate(it, context) }
                _uiState.update { current ->
                    current.copy(
                        conditionDetailState = current.conditionDetailState.copy(managementGuidance = guidance)
                    )
                }
            }
        }

        // Selected condition -> SNOMED subtypes
        viewModelScope.launch {
            selectedConditionFlow
                .distinctUntilChanged { old, new -> old?.conditionId == new?.conditionId }
                .flatMapLatest { condition ->
                    if (condition == null) flowOf(emptyList())
                    else clinicalLookupRepository.observeSubtypesForCondition(condition.conditionId)
                }
                .collect { subtypes ->
                    _uiState.update { current ->
                        current.copy(
                            conditionDetailState = current.conditionDetailState.copy(conditionSubtypes = subtypes)
                        )
                    }
                }
        }

        // Selected condition -> suggested generics + safety evaluation
        viewModelScope.launch {
            selectedConditionFlow
                .distinctUntilChanged { old, new -> old?.conditionId == new?.conditionId }
                .flatMapLatest { condition ->
                    if (condition == null) flowOf(emptyList())
                    else clinicalLookupRepository.observeGenericsForCondition(condition.conditionId)
                }
                .collect { generics ->
                    val currentSelectedId = selectedGenericFlow.value?.id
                    val nextSelected = currentSelectedId?.let { id -> generics.firstOrNull { it.id == id } }
                    val evaluations = evaluateAllGenericsSafety(generics, patientContextFlow.value)
                    _uiState.update { current ->
                        current.copy(
                            conditionDetailState = current.conditionDetailState.copy(
                                suggestedGenerics = generics,
                                genericSafetyEvaluations = evaluations,
                                isLoadingGenerics = false,
                                selectedGeneric = nextSelected,
                                isLoadingBrands = nextSelected != null
                            )
                        )
                    }
                    selectedGenericFlow.value = nextSelected
                }
        }

        // Inspected disease -> management guidance
        viewModelScope.launch {
            combine(inspectedConditionFlow, patientContextFlow) { condition, context ->
                condition to context
            }.collect { (condition, context) ->
                val guidance = condition?.let { ManagementGuidanceEngine.generate(it, context) }
                _uiState.update { current ->
                    current.copy(
                        diagnosisState = current.diagnosisState.copy(inspectedConditionManagement = guidance)
                    )
                }
            }
        }

        // Inspected disease -> SNOMED subtypes
        viewModelScope.launch {
            inspectedConditionFlow
                .distinctUntilChanged { old, new -> old?.conditionId == new?.conditionId }
                .flatMapLatest { condition ->
                    if (condition == null) flowOf(emptyList())
                    else clinicalLookupRepository.observeSubtypesForCondition(condition.conditionId)
                }
                .collect { subtypes ->
                    _uiState.update { current ->
                        current.copy(
                            diagnosisState = current.diagnosisState.copy(inspectedConditionSubtypes = subtypes)
                        )
                    }
                }
        }

        // Inspected disease -> symptom evidence
        viewModelScope.launch {
            inspectedConditionFlow
                .distinctUntilChanged { old, new -> old?.conditionId == new?.conditionId }
                .collect { condition ->
                    if (condition == null) {
                        _uiState.update { current ->
                            current.copy(
                                diagnosisState = current.diagnosisState.copy(
                                    inspectedConditionEvidence = emptyList(),
                                    isLoadingDiseaseDetail = false
                                )
                            )
                        }
                    } else {
                        _uiState.update { current ->
                            current.copy(
                                diagnosisState = current.diagnosisState.copy(isLoadingDiseaseDetail = true)
                            )
                        }
                        val evidenceMap = clinicalLookupRepository.getSymptomEvidenceForConditions(
                            listOf(condition.conditionId)
                        )
                        val sortedEvidence = evidenceMap[condition.conditionId].orEmpty()
                            .sortedWith(
                                compareByDescending<ConditionSymptomEvidence> { it.isStrongPredictor }
                                    .thenByDescending { it.weight }
                                    .thenByDescending { it.specificityWeight }
                                    .thenBy { it.symptomName }
                            )
                        if (inspectedConditionFlow.value?.conditionId == condition.conditionId) {
                            _uiState.update { current ->
                                current.copy(
                                    diagnosisState = current.diagnosisState.copy(
                                        inspectedConditionEvidence = sortedEvidence,
                                        isLoadingDiseaseDetail = false
                                    )
                                )
                            }
                        }
                    }
                }
        }

        // Inspected disease -> generics + safety
        viewModelScope.launch {
            inspectedConditionFlow
                .distinctUntilChanged { old, new -> old?.conditionId == new?.conditionId }
                .flatMapLatest { condition ->
                    if (condition == null) flowOf(emptyList())
                    else clinicalLookupRepository.observeGenericsForCondition(condition.conditionId)
                }
                .collect { generics ->
                    val evaluations = evaluateAllGenericsSafety(generics, patientContextFlow.value)
                    _uiState.update { current ->
                        current.copy(
                            diagnosisState = current.diagnosisState.copy(
                                inspectedConditionGenerics = generics,
                                inspectedConditionGenericSafety = evaluations
                            )
                        )
                    }
                }
        }

        // Generic -> 3-tier Indian brand resolution (active brands only)
        viewModelScope.launch {
            selectedGenericFlow
                .flatMapLatest { generic ->
                    if (generic == null) {
                        flowOf(null)
                    } else {
                        _uiState.update { current ->
                            current.copy(
                                conditionDetailState = current.conditionDetailState.copy(isLoadingBrands = true)
                            )
                        }
                        clinicalLookupRepository.observeBrandsForGeneric(
                            generic = generic,
                            activeOnly = true,
                            limit = 40
                        )
                    }
                }
                .collect { resolution ->
                    _uiState.update { current ->
                        current.copy(
                            conditionDetailState = current.conditionDetailState.copy(
                                brandResolution = resolution,
                                isLoadingBrands = false
                            )
                        )
                    }
                }
        }

        // Bidirectional BODHI <-> Indian OPD Protocol cross-linking
        val opdTemplatesFlow = quickRxRepository?.observeTopTemplates(200) ?: flowOf(emptyList())
        viewModelScope.launch {
            combine(inspectedConditionFlow, opdTemplatesFlow) { condition, templates ->
                condition?.let {
                    ClinicalCrossLinkMatcher.findMatchingOpdTemplate(
                        label = it.name,
                        templates = templates,
                        conditionId = it.conditionId,
                        aliases = it.conditionSynonyms
                    )
                }
            }.collect { matchedTemplate ->
                _uiState.update { current ->
                    current.copy(
                        diagnosisState = current.diagnosisState.copy(
                            matchedOpdTemplateId = matchedTemplate?.id,
                            matchedOpdTemplateLabel = matchedTemplate?.diagnosisName
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(selectedConditionFlow, opdTemplatesFlow) { condition, templates ->
                condition?.let {
                    ClinicalCrossLinkMatcher.findMatchingOpdTemplate(
                        label = it.name,
                        templates = templates,
                        conditionId = it.conditionId,
                        aliases = it.conditionSynonyms
                    )
                }
            }.collect { matchedTemplate ->
                _uiState.update { current ->
                    current.copy(
                        conditionDetailState = current.conditionDetailState.copy(
                            matchedOpdTemplateId = matchedTemplate?.id,
                            matchedOpdTemplateLabel = matchedTemplate?.diagnosisName
                        )
                    )
                }
            }
        }
    }

    fun initializeRoute(initialMode: String, conditionId: Long? = null, openBuilder: Boolean = false) {
        val targetMode = if (initialMode.equals("diagnosis", ignoreCase = true)) {
            ClinicalHomeSearchMode.DIAGNOSIS
        } else {
            ClinicalHomeSearchMode.SYMPTOMS
        }
        setHomeSearchMode(targetMode)
        if (conditionId != null) {
            viewModelScope.launch {
                val condition = clinicalLookupRepository.getConditionById(conditionId) ?: return@launch
                selectCondition(condition)
                if (openBuilder) {
                    openPrescriptionBuilder()
                }
            }
        } else if (openBuilder) {
            if (sessionStore.state.value.prescriptionDraft != null) {
                openPrescriptionBuilder()
            }
        }
    }

    fun loadDiseaseDetailById(conditionId: Long) {
        if (_uiState.value.inspectedCondition?.conditionId == conditionId) return
        viewModelScope.launch {
            val condition = clinicalLookupRepository.getConditionById(conditionId) ?: return@launch
            openDiseaseDetail(condition)
        }
    }

    fun onAction(action: ClinicalAssessmentAction) {
        when (action) {
            is ClinicalAssessmentAction.SelectWizardStep -> selectWizardStep(action.step)
            is ClinicalAssessmentAction.SetSearchMode -> setHomeSearchMode(action.mode)
            is ClinicalAssessmentAction.SymptomQueryChanged -> updateSymptomQuery(action.query)
            ClinicalAssessmentAction.ClearSymptomQuery -> updateSymptomQuery("")
            is ClinicalAssessmentAction.SelectCategory -> selectCategory(action.category)
            ClinicalAssessmentAction.TogglePickerExpanded ->
                _uiState.update { current ->
                    current.copy(
                        symptomState = current.symptomState.copy(
                            isPickerExpanded = !current.symptomState.isPickerExpanded
                        )
                    )
                }
            is ClinicalAssessmentAction.ToggleSymptom -> toggleSymptom(action.symptom)
            is ClinicalAssessmentAction.SelectSymptomVariant ->
                selectSymptomVariant(action.symptom, action.variant)
            is ClinicalAssessmentAction.ApplySymptomCombo -> applySymptomCombo(action.symptomNames)
            ClinicalAssessmentAction.ClearSelectedSymptoms -> clearSelectedSymptoms()
            is ClinicalAssessmentAction.SetRequireAllSymptoms -> {
                _uiState.update { current ->
                    current.copy(
                        symptomState = current.symptomState.copy(requireAllSymptoms = action.requireAll)
                    )
                }
                requireAllFlow.value = action.requireAll
            }
            is ClinicalAssessmentAction.AnswerFollowUp ->
                answerFollowUpQuestion(action.question, action.answer)
            is ClinicalAssessmentAction.RemoveNegativeSymptom -> {
                val updated = negativeSymptomsFlow.value.filterNot { it.id == action.symptomId }
                _uiState.update { current ->
                    current.copy(symptomState = current.symptomState.copy(negativeSymptoms = updated))
                }
                negativeSymptomsFlow.value = updated
            }
            ClinicalAssessmentAction.OpenPatientContext -> sessionStore.openPatientContextSheet()
            is ClinicalAssessmentAction.UpdatePatientContext ->
                sessionStore.updatePatientContext(action.context)
            is ClinicalAssessmentAction.DiagnosisQueryChanged -> {
                _uiState.update { current ->
                    current.copy(
                        diagnosisState = current.diagnosisState.copy(diagnosisQuery = action.query),
                        homeSearchMode = ClinicalHomeSearchMode.DIAGNOSIS
                    )
                }
                diagnosisQueryFlow.value = action.query
            }
            ClinicalAssessmentAction.ClearDiagnosisQuery -> {
                _uiState.update { current ->
                    current.copy(diagnosisState = current.diagnosisState.copy(diagnosisQuery = ""))
                }
                diagnosisQueryFlow.value = ""
            }
            is ClinicalAssessmentAction.SelectSpecialtyFilter -> {
                val next = if (_uiState.value.diagnosisSpecialtyFilter == action.specialty) null else action.specialty
                _uiState.update { current ->
                    current.copy(diagnosisState = current.diagnosisState.copy(diagnosisSpecialtyFilter = next))
                }
                diagnosisSpecialtyFlow.value = next
            }
            is ClinicalAssessmentAction.SelectTriageFilter -> {
                val next = if (_uiState.value.diagnosisTriageFilter == action.triage) null else action.triage
                _uiState.update { current ->
                    current.copy(diagnosisState = current.diagnosisState.copy(diagnosisTriageFilter = next))
                }
                diagnosisTriageFlow.value = next
            }
            is ClinicalAssessmentAction.OpenDiseaseDetail -> openDiseaseDetail(action.condition)
            is ClinicalAssessmentAction.OpenQuickDisease -> openQuickDisease(action.preset)
            ClinicalAssessmentAction.CloseDiseaseDetail -> closeDiseaseDetail()
            is ClinicalAssessmentAction.SelectInspectedSubtype -> selectInspectedSubtype(action.subtype)
            ClinicalAssessmentAction.ProceedToTreatmentFromDiseaseDetail -> proceedToTreatmentFromDiseaseDetail()
            is ClinicalAssessmentAction.AddSymptomFromDiseaseDetail -> addSymptomFromDiseaseDetail(action.symptomName)
            is ClinicalAssessmentAction.SelectCondition -> selectCondition(action.condition)
            is ClinicalAssessmentAction.SelectConditionSubtype -> selectConditionSubtype(action.subtype)
            ClinicalAssessmentAction.BackToConditions -> backToConditions()
            is ClinicalAssessmentAction.SelectGeneric -> selectGeneric(action.generic)
            ClinicalAssessmentAction.ClearSelectedGeneric -> clearSelectedGeneric()
            is ClinicalAssessmentAction.SwapToSafeGeneric -> {
                selectGeneric(action.safeAlternative)
                sessionStore.swapGenericInDraft(action.conflicting, action.safeAlternative)
            }
            is ClinicalAssessmentAction.ToggleInvestigationInDraft -> toggleInvestigationInDraft(action.labName)
            ClinicalAssessmentAction.AddAllRecommendedLabsToDraft -> addAllRecommendedLabsToDraft()
            ClinicalAssessmentAction.StartAddAnotherDiagnosis -> {
                _uiState.update {
                    it.copy(
                        isAddingAdditionalDiagnosis = true,
                        homeSearchMode = ClinicalHomeSearchMode.DIAGNOSIS,
                        wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS
                    )
                }
            }
            ClinicalAssessmentAction.CancelAddAnotherDiagnosis ->
                _uiState.update { it.copy(isAddingAdditionalDiagnosis = false) }
            is ClinicalAssessmentAction.RemoveAdditionalDiagnosis ->
                sessionStore.removeAdditionalDiagnosis(action.conditionId)
            is ClinicalAssessmentAction.SelectBrandDrug -> selectBrandDrug(action.drug)
            ClinicalAssessmentAction.DismissBrandDetail -> dismissBrandDetail()
            is ClinicalAssessmentAction.AddBrandToPrescription -> {
                val condition = activeOrInspectedCondition() ?: return
                ensureSelectedCondition(condition)
                sessionStore.addBrandItem(condition, action.generic, action.brand)
            }
            is ClinicalAssessmentAction.AddGenericToPrescription -> {
                val condition = activeOrInspectedCondition() ?: return
                ensureSelectedCondition(condition)
                sessionStore.addGenericItem(condition, action.generic)
            }
            ClinicalAssessmentAction.OpenPrescriptionBuilder -> openPrescriptionBuilder()
            ClinicalAssessmentAction.BackToManagement ->
                _uiState.update { it.copy(wizardStep = ClinicalWizardStep.GENERICS_AND_BRANDS) }
            ClinicalAssessmentAction.ToggleDiagnosisConfirmed ->
                editorDelegate.dispatch(
                    PrescriptionEditorAction.ToggleDiagnosisConfirmed(_uiState.value.selectedCondition)
                )
            is ClinicalAssessmentAction.UpdatePrescriptionItem ->
                editorDelegate.dispatch(PrescriptionEditorAction.UpdateItem(action.item))
            is ClinicalAssessmentAction.VerifyPrescriptionItem ->
                editorDelegate.dispatch(PrescriptionEditorAction.VerifyItem(action.itemId))
            is ClinicalAssessmentAction.RemovePrescriptionItem ->
                editorDelegate.dispatch(PrescriptionEditorAction.RemoveItem(action.itemId))
            is ClinicalAssessmentAction.AddCustomPrescriptionItem ->
                editorDelegate.dispatch(
                    PrescriptionEditorAction.AddCustomItem(
                        medicineName = action.medicineName,
                        composition = action.composition,
                        doseStrength = action.doseStrength,
                        route = action.route,
                        frequency = action.frequency,
                        duration = action.duration,
                        instructions = action.instructions,
                        therapyRole = action.therapyRole,
                        fallbackCondition = _uiState.value.selectedCondition
                    )
                )
            is ClinicalAssessmentAction.AddInvestigation ->
                editorDelegate.dispatch(PrescriptionEditorAction.AddInvestigation(action.labName))
            is ClinicalAssessmentAction.RemoveInvestigation ->
                editorDelegate.dispatch(PrescriptionEditorAction.RemoveInvestigation(action.labName))
            is ClinicalAssessmentAction.UpdateFollowUpPlan ->
                editorDelegate.dispatch(PrescriptionEditorAction.UpdateFollowUp(action.plan))
            is ClinicalAssessmentAction.UpdateClinicianNotes ->
                editorDelegate.dispatch(PrescriptionEditorAction.UpdateNotes(action.notes))
            ClinicalAssessmentAction.ApprovePrescription ->
                editorDelegate.dispatch(PrescriptionEditorAction.Approve)
            ClinicalAssessmentAction.DismissValidationResult ->
                sessionStore.clearValidationResult()
            is ClinicalAssessmentAction.DrugPickerQueryChanged ->
                drugPickerDelegate.onQueryChanged(action.query)
            is ClinicalAssessmentAction.AddCatalogDrugItem ->
                editorDelegate.dispatch(
                    PrescriptionEditorAction.AddCatalogDrug(
                        drug = action.drug,
                        doseStrength = action.doseStrength,
                        route = action.route,
                        frequency = action.frequency,
                        duration = action.duration,
                        instructions = action.instructions,
                        therapyRole = action.therapyRole,
                        fallbackCondition = _uiState.value.selectedCondition
                    )
                )
        }
    }

    fun openConditionFromDrugIndication(conditionId: Long, onNavigated: (() -> Unit)? = null) {
        viewModelScope.launch {
            val condition = clinicalLookupRepository.getConditionById(conditionId) ?: return@launch
            dismissBrandDetail()
            selectCondition(condition)
            onNavigated?.invoke()
        }
    }

    fun formatCurrentPrescriptionText(): String = sessionStore.formatCurrentPrescriptionText()

    private fun evaluateAllGenericsSafety(
        generics: List<SuggestedGeneric>,
        patientContext: ClinicalPatientContext
    ): Map<Long, GenericSafetyEvaluation> =
        safetyEngine.evaluateAllGenericsSafety(generics, patientContext)

    private fun setHomeSearchMode(mode: ClinicalHomeSearchMode) {
        _uiState.update {
            it.copy(
                homeSearchMode = mode,
                wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS
            )
        }
    }

    private fun updateSymptomQuery(query: String) {
        _uiState.update { current ->
            current.copy(
                symptomState = current.symptomState.copy(
                    symptomQuery = query,
                    isPickerExpanded = if (query.isNotBlank()) true else current.symptomState.isPickerExpanded
                )
            )
        }
        symptomQueryFlow.value = query
    }

    private fun selectCategory(category: String?) {
        val next = if (_uiState.value.selectedCategory == category) null else category
        _uiState.update { current ->
            current.copy(
                symptomState = current.symptomState.copy(
                    selectedCategory = next,
                    isPickerExpanded = true
                )
            )
        }
        selectedCategoryFlow.value = next
    }

    private fun toggleSymptom(symptom: BodhiSymptom) {
        val currentSymptoms = selectedSymptomsFlow.value
        val alreadySelected = currentSymptoms.any { it.id == symptom.id }
        val updated = if (alreadySelected) {
            currentSymptoms.filterNot { it.id == symptom.id }
        } else {
            currentSymptoms + symptom
        }
        val cleanedNegatives = if (!alreadySelected) {
            negativeSymptomsFlow.value.filterNot { it.id == symptom.id }
        } else {
            negativeSymptomsFlow.value
        }

        _uiState.update { current ->
            val shouldExpandPicker = when {
                updated.isEmpty() -> true
                !alreadySelected && updated.size >= 3 -> false
                else -> current.symptomState.isPickerExpanded
            }
            current.copy(
                symptomState = current.symptomState.copy(
                    selectedSymptoms = updated,
                    negativeSymptoms = cleanedNegatives,
                    symptomQuery = "",
                    isPickerExpanded = shouldExpandPicker
                ),
                wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS,
                conditionDetailState = current.conditionDetailState.copy(
                    selectedCondition = if (updated.isEmpty() && !current.isAddingAdditionalDiagnosis) {
                        null
                    } else {
                        current.conditionDetailState.selectedCondition
                    }
                )
            )
        }
        if (updated.isEmpty() && !_uiState.value.isAddingAdditionalDiagnosis) {
            selectedGenericFlow.value = null
            selectedConditionFlow.value = null
            negativeSymptomsFlow.value = emptyList()
            skippedQuestionIdsFlow.value = emptySet()
        } else {
            negativeSymptomsFlow.value = cleanedNegatives
        }
        selectedSymptomsFlow.value = updated
        symptomQueryFlow.value = ""
    }

    private fun selectSymptomVariant(symptom: BodhiSymptom, variant: String?) {
        val cleanVariant = variant?.trim()?.takeIf { it.isNotEmpty() }
        val tagged = symptom.copy(selectedVariant = cleanVariant)
        val currentSymptoms = selectedSymptomsFlow.value
        val alreadySelected = currentSymptoms.any { it.id == symptom.id }
        val updated = if (alreadySelected) {
            currentSymptoms.map { if (it.id == symptom.id) tagged else it }
        } else {
            currentSymptoms + tagged
        }
        val cleanedNegatives = negativeSymptomsFlow.value.filterNot { it.id == symptom.id }

        _uiState.update { current ->
            current.copy(
                symptomState = current.symptomState.copy(
                    selectedSymptoms = updated,
                    negativeSymptoms = cleanedNegatives,
                    symptomQuery = "",
                    isPickerExpanded = if (!alreadySelected && updated.size >= 3) false else current.symptomState.isPickerExpanded
                ),
                wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS
            )
        }
        negativeSymptomsFlow.value = cleanedNegatives
        selectedSymptomsFlow.value = updated
        symptomQueryFlow.value = ""
    }

    private fun answerFollowUpQuestion(question: FollowUpQuestion, answer: FollowUpAnswer) {
        when (question.kind) {
            FollowUpQuestionKind.VITAL_CHECK -> {
                if (answer == FollowUpAnswer.YES) {
                    sessionStore.openPatientContextSheet()
                } else {
                    skippedQuestionIdsFlow.value = skippedQuestionIdsFlow.value + question.id
                }
            }
            FollowUpQuestionKind.DISCRIMINATOR_SYMPTOM,
            FollowUpQuestionKind.RED_FLAG_SYMPTOM -> {
                val target = question.targetSymptom ?: return
                when (answer) {
                    FollowUpAnswer.YES -> {
                        val currentSymptoms = selectedSymptomsFlow.value
                        if (currentSymptoms.none { it.id == target.id }) {
                            val updated = currentSymptoms + target
                            val cleanedNeg = negativeSymptomsFlow.value.filterNot { it.id == target.id }
                            _uiState.update { current ->
                                current.copy(
                                    symptomState = current.symptomState.copy(
                                        selectedSymptoms = updated,
                                        negativeSymptoms = cleanedNeg,
                                        isPickerExpanded = if (updated.size >= 3) false else current.symptomState.isPickerExpanded
                                    )
                                )
                            }
                            negativeSymptomsFlow.value = cleanedNeg
                            selectedSymptomsFlow.value = updated
                        }
                    }
                    FollowUpAnswer.NO -> {
                        val currentNeg = negativeSymptomsFlow.value
                        if (currentNeg.none { it.id == target.id }) {
                            val updatedNeg = currentNeg + target
                            _uiState.update { current ->
                                current.copy(
                                    symptomState = current.symptomState.copy(negativeSymptoms = updatedNeg)
                                )
                            }
                            negativeSymptomsFlow.value = updatedNeg
                        }
                    }
                    FollowUpAnswer.SKIP -> {
                        skippedQuestionIdsFlow.value = skippedQuestionIdsFlow.value + question.id
                    }
                }
            }
        }
    }

    private fun applySymptomCombo(symptomNames: List<String>) {
        viewModelScope.launch {
            val resolved = ArrayList<BodhiSymptom>(symptomNames.size)
            for (name in symptomNames) {
                val results = clinicalLookupRepository.searchSymptoms(name, limit = 5).first()
                val match = results.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: results.firstOrNull()
                if (match != null && resolved.none { it.id == match.id }) {
                    resolved.add(match)
                }
            }
            if (resolved.isNotEmpty()) {
                _uiState.update { current ->
                    current.copy(
                        homeSearchMode = ClinicalHomeSearchMode.SYMPTOMS,
                        symptomState = current.symptomState.copy(
                            selectedSymptoms = resolved,
                            negativeSymptoms = emptyList(),
                            symptomQuery = "",
                            isPickerExpanded = false,
                            requireAllSymptoms = false
                        ),
                        wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS,
                        conditionDetailState = current.conditionDetailState.copy(
                            selectedCondition = if (current.isAddingAdditionalDiagnosis) {
                                current.conditionDetailState.selectedCondition
                            } else {
                                null
                            }
                        )
                    )
                }
                if (!_uiState.value.isAddingAdditionalDiagnosis) {
                    selectedGenericFlow.value = null
                    selectedConditionFlow.value = null
                }
                negativeSymptomsFlow.value = emptyList()
                skippedQuestionIdsFlow.value = emptySet()
                requireAllFlow.value = false
                selectedSymptomsFlow.value = resolved
                symptomQueryFlow.value = ""
            }
        }
    }

    fun clearSelectedSymptoms() {
        alternativesJob?.cancel()
        brandIndicationsJob?.cancel()
        evidenceCacheIds = emptyList()
        evidenceCache = emptyMap()
        sessionStore.clearDraft(clearPatientName = false)
        _uiState.update { current ->
            current.copy(
                symptomState = current.symptomState.copy(
                    selectedSymptoms = emptyList(),
                    symptomClusters = emptyList(),
                    negativeSymptoms = emptyList(),
                    followUpQuestions = emptyList(),
                    matchingConditions = emptyList(),
                    rankedDifferentials = emptyList(),
                    isPickerExpanded = true
                ),
                diagnosisState = current.diagnosisState.copy(
                    inspectedCondition = null,
                    inspectedConditionEvidence = emptyList(),
                    inspectedConditionSubtypes = emptyList(),
                    inspectedConditionGenerics = emptyList(),
                    inspectedConditionGenericSafety = emptyMap(),
                    inspectedConditionManagement = null,
                    isLoadingDiseaseDetail = false
                ),
                conditionDetailState = current.conditionDetailState.copy(
                    selectedCondition = null,
                    conditionSubtypes = emptyList(),
                    suggestedGenerics = emptyList(),
                    genericSafetyEvaluations = emptyMap(),
                    isLoadingGenerics = false,
                    selectedGeneric = null,
                    brandResolution = null,
                    selectedBrandDrug = null,
                    selectedBrandAlternatives = emptyList(),
                    selectedBrandIndications = emptyList()
                ),
                isAddingAdditionalDiagnosis = false,
                wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS
            )
        }
        selectedGenericFlow.value = null
        selectedConditionFlow.value = null
        inspectedConditionFlow.value = null
        negativeSymptomsFlow.value = emptyList()
        skippedQuestionIdsFlow.value = emptySet()
        matchingConditionsFlow.value = emptyList()
        selectedSymptomsFlow.value = emptyList()
    }

    private fun openDiseaseDetail(condition: BodhiConditionMatch) {
        _uiState.update { state ->
            val updatedRecents = (listOf(condition) + state.recentDiagnoses.filterNot {
                it.conditionId == condition.conditionId
            }).take(8)
            state.copy(
                diagnosisState = state.diagnosisState.copy(
                    inspectedCondition = condition,
                    inspectedConditionEvidence = emptyList(),
                    inspectedConditionSubtypes = emptyList(),
                    inspectedConditionGenerics = emptyList(),
                    inspectedConditionGenericSafety = emptyMap(),
                    inspectedConditionManagement = ManagementGuidanceEngine.generate(condition, state.patientContext),
                    isLoadingDiseaseDetail = true,
                    recentDiagnoses = updatedRecents
                ),
                conditionDetailState = state.conditionDetailState.copy(
                    selectedGeneric = null,
                    brandResolution = null,
                    isLoadingBrands = false
                ),
                wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS
            )
        }
        selectedGenericFlow.value = null
        inspectedConditionFlow.value = condition
    }

    private fun openQuickDisease(preset: QuickDiseasePreset) {
        viewModelScope.launch {
            val candidates = clinicalLookupRepository.searchConditionsByDiagnosis(
                query = preset.searchTerm,
                limit = 8
            ).first()
            val match = candidates.firstOrNull { it.name.equals(preset.searchTerm, ignoreCase = true) }
                ?: candidates.firstOrNull { it.parentConditionNorm == null }
                ?: candidates.firstOrNull()
            if (match != null) {
                openDiseaseDetail(match)
            }
        }
    }

    private fun selectInspectedSubtype(subtype: BodhiConditionMatch) {
        _uiState.update { current ->
            current.copy(
                diagnosisState = current.diagnosisState.copy(
                    inspectedCondition = subtype,
                    inspectedConditionManagement = ManagementGuidanceEngine.generate(subtype, current.patientContext),
                    isLoadingDiseaseDetail = true
                ),
                conditionDetailState = current.conditionDetailState.copy(
                    selectedGeneric = null,
                    brandResolution = null,
                    isLoadingBrands = false
                )
            )
        }
        selectedGenericFlow.value = null
        inspectedConditionFlow.value = subtype
    }

    private fun closeDiseaseDetail() {
        _uiState.update { current ->
            val resetBrands = current.wizardStep == ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS
            current.copy(
                diagnosisState = current.diagnosisState.copy(
                    inspectedCondition = null,
                    inspectedConditionEvidence = emptyList(),
                    inspectedConditionSubtypes = emptyList(),
                    inspectedConditionGenerics = emptyList(),
                    inspectedConditionGenericSafety = emptyMap(),
                    inspectedConditionManagement = null,
                    isLoadingDiseaseDetail = false
                ),
                conditionDetailState = current.conditionDetailState.copy(
                    selectedGeneric = if (resetBrands) null else current.selectedGeneric,
                    brandResolution = if (resetBrands) null else current.brandResolution,
                    isLoadingBrands = if (resetBrands) false else current.isLoadingBrands
                )
            )
        }
        if (_uiState.value.wizardStep == ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS) {
            selectedGenericFlow.value = null
        }
        inspectedConditionFlow.value = null
    }

    private fun proceedToTreatmentFromDiseaseDetail() {
        val condition = _uiState.value.inspectedCondition ?: return
        inspectedConditionFlow.value = null
        _uiState.update { current ->
            current.copy(
                diagnosisState = current.diagnosisState.copy(
                    inspectedCondition = null,
                    inspectedConditionEvidence = emptyList(),
                    inspectedConditionSubtypes = emptyList(),
                    inspectedConditionGenerics = emptyList(),
                    inspectedConditionGenericSafety = emptyMap(),
                    inspectedConditionManagement = null,
                    isLoadingDiseaseDetail = false
                )
            )
        }
        selectCondition(condition)
    }

    private fun addSymptomFromDiseaseDetail(symptomName: String) {
        viewModelScope.launch {
            val results = clinicalLookupRepository.searchSymptoms(symptomName, limit = 5).first()
            val match = results.firstOrNull { it.name.equals(symptomName, ignoreCase = true) }
                ?: results.firstOrNull()
            if (match != null) {
                val current = selectedSymptomsFlow.value
                val updated = if (current.any { it.id == match.id }) {
                    current.filterNot { it.id == match.id }
                } else {
                    current + match
                }
                val cleanedNegatives = negativeSymptomsFlow.value.filterNot { it.id == match.id }
                _uiState.update { state ->
                    state.copy(
                        symptomState = state.symptomState.copy(
                            selectedSymptoms = updated,
                            negativeSymptoms = cleanedNegatives
                        )
                    )
                }
                negativeSymptomsFlow.value = cleanedNegatives
                selectedSymptomsFlow.value = updated
            }
        }
    }

    private fun selectCondition(condition: BodhiConditionMatch) {
        val forceMerge = _uiState.value.isAddingAdditionalDiagnosis
        sessionStore.selectOrMergeConditionDraft(condition, forceMerge = forceMerge)
        _uiState.update { state ->
            val updatedRecents = (listOf(condition) + state.recentDiagnoses.filterNot {
                it.conditionId == condition.conditionId
            }).take(8)
            state.copy(
                diagnosisState = state.diagnosisState.copy(recentDiagnoses = updatedRecents),
                conditionDetailState = state.conditionDetailState.copy(
                    selectedCondition = condition,
                    suggestedGenerics = emptyList(),
                    genericSafetyEvaluations = emptyMap(),
                    isLoadingGenerics = true,
                    selectedGeneric = null,
                    brandResolution = null,
                    isLoadingBrands = true
                ),
                wizardStep = ClinicalWizardStep.GENERICS_AND_BRANDS,
                isAddingAdditionalDiagnosis = false
            )
        }
        selectedGenericFlow.value = null
        selectedConditionFlow.value = condition
    }

    private fun selectConditionSubtype(subtype: BodhiConditionMatch) {
        val currentCondition = _uiState.value.selectedCondition
        sessionStore.refineDraftSubtype(currentCondition, subtype)
        _uiState.update { current ->
            current.copy(
                conditionDetailState = current.conditionDetailState.copy(
                    selectedCondition = subtype,
                    suggestedGenerics = emptyList(),
                    genericSafetyEvaluations = emptyMap(),
                    isLoadingGenerics = true,
                    selectedGeneric = null,
                    brandResolution = null,
                    isLoadingBrands = true
                )
            )
        }
        selectedGenericFlow.value = null
        selectedConditionFlow.value = subtype
    }

    private fun selectWizardStep(step: ClinicalWizardStep) {
        when (step) {
            ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS -> backToConditions()
            ClinicalWizardStep.GENERICS_AND_BRANDS -> {
                if (_uiState.value.selectedCondition != null) {
                    inspectedConditionFlow.value = null
                    _uiState.update { current ->
                        current.copy(
                            wizardStep = ClinicalWizardStep.GENERICS_AND_BRANDS,
                            diagnosisState = current.diagnosisState.copy(inspectedCondition = null),
                            isAddingAdditionalDiagnosis = false
                        )
                    }
                } else if (_uiState.value.inspectedCondition != null) {
                    proceedToTreatmentFromDiseaseDetail()
                }
            }
            ClinicalWizardStep.OPD_PRESCRIPTION -> openPrescriptionBuilder()
        }
    }

    private fun backToConditions() {
        _uiState.update { current ->
            current.copy(
                wizardStep = ClinicalWizardStep.SYMPTOMS_AND_CONDITIONS,
                conditionDetailState = current.conditionDetailState.copy(
                    selectedGeneric = null,
                    brandResolution = null,
                    isLoadingBrands = false
                )
            )
        }
        selectedGenericFlow.value = null
    }

    private fun selectGeneric(generic: SuggestedGeneric) {
        _uiState.update { current ->
            current.copy(
                conditionDetailState = current.conditionDetailState.copy(
                    selectedGeneric = generic,
                    isLoadingBrands = true
                )
            )
        }
        selectedGenericFlow.value = generic
    }

    private fun clearSelectedGeneric() {
        _uiState.update { current ->
            current.copy(
                conditionDetailState = current.conditionDetailState.copy(
                    selectedGeneric = null,
                    brandResolution = null,
                    isLoadingBrands = false
                )
            )
        }
        selectedGenericFlow.value = null
    }

    private fun toggleInvestigationInDraft(labName: String) {
        val condition = activeOrInspectedCondition() ?: return
        ensureSelectedCondition(condition)
        sessionStore.toggleInvestigation(condition, labName)
    }

    private fun addAllRecommendedLabsToDraft() {
        val state = _uiState.value
        val condition = activeOrInspectedCondition() ?: return
        ensureSelectedCondition(condition)
        val extra = state.managementGuidance?.recommendedInvestigations.orEmpty() +
            state.inspectedConditionManagement?.recommendedInvestigations.orEmpty()
        sessionStore.addAllRecommendedLabs(condition, extra)
    }

    private fun openPrescriptionBuilder() {
        val state = _uiState.value
        val condition = state.selectedCondition ?: state.inspectedCondition
        if (sessionStore.state.value.prescriptionDraft == null) {
            val target = condition ?: return
            sessionStore.setDraft(
                PrescriptionDraftComposer.createInitialDraft(target, sessionStore.state.value.patientContext)
            )
        }
        inspectedConditionFlow.value = null
        _uiState.update { current ->
            current.copy(
                conditionDetailState = current.conditionDetailState.copy(
                    selectedCondition = current.selectedCondition ?: condition
                ),
                diagnosisState = current.diagnosisState.copy(inspectedCondition = null),
                isAddingAdditionalDiagnosis = false,
                wizardStep = ClinicalWizardStep.OPD_PRESCRIPTION
            )
        }
        if (selectedConditionFlow.value == null && _uiState.value.selectedCondition != null) {
            selectedConditionFlow.value = _uiState.value.selectedCondition
        }
    }

    private fun selectBrandDrug(drug: Drug) {
        _uiState.update { current ->
            current.copy(
                conditionDetailState = current.conditionDetailState.copy(
                    selectedBrandDrug = drug,
                    selectedBrandIndications = emptyList(),
                    isLoadingBrandAlternatives = true
                )
            )
        }
        drugPickerDelegate.recordView(drug.id)

        alternativesJob?.cancel()
        alternativesJob = viewModelScope.launch {
            val alternatives = drugRepository.getSameCompositionAlternatives(
                drug = drug,
                activeOnly = true,
                limit = 40
            )
            _uiState.update { state ->
                if (state.selectedBrandDrug?.id == drug.id) {
                    state.copy(
                        conditionDetailState = state.conditionDetailState.copy(
                            selectedBrandAlternatives = alternatives,
                            isLoadingBrandAlternatives = false
                        )
                    )
                } else state
            }
        }

        brandIndicationsJob?.cancel()
        brandIndicationsJob = viewModelScope.launch {
            clinicalLookupRepository.observeClinicalIndicationsForDrug(drug).collect { indications ->
                _uiState.update { state ->
                    if (state.selectedBrandDrug?.id == drug.id) {
                        state.copy(
                            conditionDetailState = state.conditionDetailState.copy(
                                selectedBrandIndications = indications
                            )
                        )
                    } else state
                }
            }
        }
    }

    private fun dismissBrandDetail() {
        alternativesJob?.cancel()
        brandIndicationsJob?.cancel()
        _uiState.update { current ->
            current.copy(
                conditionDetailState = current.conditionDetailState.copy(
                    selectedBrandDrug = null,
                    selectedBrandAlternatives = emptyList(),
                    selectedBrandIndications = emptyList(),
                    isLoadingBrandAlternatives = false
                )
            )
        }
    }

    private fun activeOrInspectedCondition(): BodhiConditionMatch? =
        _uiState.value.selectedCondition ?: _uiState.value.inspectedCondition

    private fun ensureSelectedCondition(condition: BodhiConditionMatch) {
        if (_uiState.value.selectedCondition == null) {
            _uiState.update { current ->
                current.copy(
                    conditionDetailState = current.conditionDetailState.copy(selectedCondition = condition)
                )
            }
        }
        if (selectedConditionFlow.value == null) {
            selectedConditionFlow.value = condition
        }
    }

    private data class ReasoningInputs(
        val conditions: List<BodhiConditionMatch>,
        val positiveSymptoms: List<BodhiSymptom>,
        val negativeSymptoms: List<BodhiSymptom>,
        val skippedQuestionIds: Set<String>,
        val patientContext: ClinicalPatientContext
    )
}

class ClinicalAssessmentViewModelFactory(
    private val clinicalLookupRepository: ClinicalLookupRepository,
    private val drugRepository: DrugRepository,
    private val recentDrugRepository: RecentDrugRepository,
    private val sessionStore: ActiveConsultationStore,
    private val safetyEngine: PrescriptionSafetyEngine = PrescriptionSafetyEngine.Default,
    private val searchDrugsUseCase: SearchDrugsUseCase = SearchDrugsUseCase(drugRepository, recentDrugRepository),
    private val quickRxRepository: QuickRxRepository? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ClinicalAssessmentViewModel::class.java)) {
            return ClinicalAssessmentViewModel(
                clinicalLookupRepository = clinicalLookupRepository,
                drugRepository = drugRepository,
                recentDrugRepository = recentDrugRepository,
                sessionStore = sessionStore,
                safetyEngine = safetyEngine,
                searchDrugsUseCase = searchDrugsUseCase,
                quickRxRepository = quickRxRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
