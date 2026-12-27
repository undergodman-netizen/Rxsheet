package com.example.ui.state

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiChatRepository
import com.example.domain.ai.AiChatRole
import com.example.domain.ai.AiChatSession
import com.example.domain.ai.ClinicalAiPromptRegistry
import com.example.ui.ai.ClinicalGeminiService
import com.example.ui.platform.NetworkStatusMonitor
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class AiChatUiState(
    val sessions: List<AiChatSession> = emptyList(),
    val activeSessionId: String? = null,
    val activeSessionTitle: String = "New Consult",
    val messages: List<AiChatMessage> = emptyList(),
    val inputText: String = "",
    val isLoadingFirstToken: Boolean = false,
    val streamingText: String = "",
    val activeModelLabel: String = ClinicalGeminiService.PRIMARY_MODEL_LABEL,
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val attachPatientContext: Boolean = true,
    val hasPatientContext: Boolean = false,
    val patientContextBadge: String = "",
    val customPrompt: String? = null,
    val isOnline: Boolean = true,
    val showSessionsSheet: Boolean = false,
    val showPromptSheet: Boolean = false
) {
    val isGenerating: Boolean
        get() = isLoadingFirstToken || streamingText.isNotEmpty()

    val effectivePromptForEditor: String
        get() = customPrompt?.takeIf { it.isNotBlank() } ?: ClinicalAiPromptRegistry.DEFAULT_SYSTEM_PROMPT

    val isUsingCustomPrompt: Boolean
        get() = !customPrompt.isNullOrBlank() &&
            customPrompt.trim() != ClinicalAiPromptRegistry.DEFAULT_SYSTEM_PROMPT.trim()
}

sealed interface AiChatAction {
    data class UpdateInput(val text: String) : AiChatAction
    data class ApplyStarter(val prefix: String, val sendImmediately: Boolean = false) : AiChatAction
    data object SendMessage : AiChatAction
    data object StopGenerating : AiChatAction
    data object RetryLastMessage : AiChatAction
    data object DismissError : AiChatAction
    data object StartNewSession : AiChatAction
    data class SelectSession(val sessionId: String) : AiChatAction
    data class DeleteSession(val sessionId: String) : AiChatAction
    data object ToggleAttachPatientContext : AiChatAction
    data object OpenPatientContextEditor : AiChatAction
    data object OpenSessionsSheet : AiChatAction
    data object DismissSessionsSheet : AiChatAction
    data object OpenPromptSheet : AiChatAction
    data object DismissPromptSheet : AiChatAction
    data class SaveCustomPrompt(val promptText: String) : AiChatAction
    data object ResetDefaultPrompt : AiChatAction
}

@OptIn(ExperimentalCoroutinesApi::class)
class AiChatViewModel(
    private val aiChatRepository: AiChatRepository,
    private val geminiService: ClinicalGeminiService,
    private val sessionStore: ActiveConsultationStore,
    private val networkStatusMonitor: NetworkStatusMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    private val selectedSessionId = MutableStateFlow<String?>(null)
    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            aiChatRepository.observeSessions(limit = 50).collect { sessions ->
                _uiState.update { current ->
                    val activeTitle = sessions
                        .firstOrNull { it.id == current.activeSessionId }
                        ?.title
                        ?: if (current.activeSessionId == null) "New Consult" else current.activeSessionTitle
                    current.copy(
                        sessions = sessions,
                        activeSessionTitle = activeTitle
                    )
                }
            }
        }

        viewModelScope.launch {
            selectedSessionId.flatMapLatest { sessionId ->
                if (sessionId == null) {
                    flowOf(emptyList())
                } else {
                    aiChatRepository.observeMessages(sessionId)
                }
            }.collect { messages ->
                _uiState.update { it.copy(messages = messages) }
            }
        }

        viewModelScope.launch {
            aiChatRepository.observeCustomPrompt().collect { savedPrompt ->
                _uiState.update { it.copy(customPrompt = savedPrompt) }
            }
        }

        viewModelScope.launch {
            sessionStore.state.collect { consultation ->
                val badge = ClinicalAiPromptRegistry.buildCompactBadgeLabel(
                    patientContext = consultation.patientContext,
                    activeDraft = consultation.prescriptionDraft
                )
                _uiState.update {
                    it.copy(
                        hasPatientContext = badge.isNotBlank(),
                        patientContextBadge = badge
                    )
                }
            }
        }

        viewModelScope.launch {
            networkStatusMonitor.observeIsOnline().collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
    }

    fun onAction(action: AiChatAction) {
        when (action) {
            is AiChatAction.UpdateInput -> {
                _uiState.update { it.copy(inputText = action.text) }
            }

            is AiChatAction.ApplyStarter -> {
                if (action.sendImmediately) {
                    _uiState.update { it.copy(inputText = action.prefix) }
                    sendPrompt(action.prefix, reuseExistingUserTurn = false)
                } else {
                    _uiState.update { current ->
                        val existing = current.inputText.trim()
                        val next = if (existing.isEmpty()) {
                            action.prefix
                        } else {
                            "${action.prefix}$existing"
                        }
                        current.copy(inputText = next)
                    }
                }
            }

            AiChatAction.SendMessage -> {
                val prompt = _uiState.value.inputText.trim()
                if (prompt.isNotEmpty()) {
                    sendPrompt(prompt, reuseExistingUserTurn = false)
                }
            }

            AiChatAction.StopGenerating -> {
                stopActiveGeneration()
            }

            AiChatAction.RetryLastMessage -> {
                val failed = _uiState.value.lastFailedPrompt
                    ?: _uiState.value.messages.lastOrNull { it.role == AiChatRole.USER }?.content
                if (!failed.isNullOrBlank()) {
                    sendPrompt(failed, reuseExistingUserTurn = true)
                }
            }

            AiChatAction.DismissError -> {
                _uiState.update { it.copy(errorMessage = null) }
            }

            AiChatAction.StartNewSession -> {
                generationJob?.cancel()
                generationJob = null
                selectedSessionId.value = null
                _uiState.update {
                    it.copy(
                        activeSessionId = null,
                        activeSessionTitle = "New Consult",
                        messages = emptyList(),
                        isLoadingFirstToken = false,
                        streamingText = "",
                        errorMessage = null,
                        lastFailedPrompt = null,
                        showSessionsSheet = false
                    )
                }
            }

            is AiChatAction.SelectSession -> {
                generationJob?.cancel()
                generationJob = null
                selectedSessionId.value = action.sessionId
                val title = _uiState.value.sessions
                    .firstOrNull { it.id == action.sessionId }
                    ?.title
                    ?: "Consult"
                _uiState.update {
                    it.copy(
                        activeSessionId = action.sessionId,
                        activeSessionTitle = title,
                        isLoadingFirstToken = false,
                        streamingText = "",
                        errorMessage = null,
                        lastFailedPrompt = null,
                        showSessionsSheet = false
                    )
                }
            }

            is AiChatAction.DeleteSession -> {
                val deletingActive = _uiState.value.activeSessionId == action.sessionId
                if (deletingActive) {
                    generationJob?.cancel()
                    generationJob = null
                    selectedSessionId.value = null
                    _uiState.update {
                        it.copy(
                            activeSessionId = null,
                            activeSessionTitle = "New Consult",
                            messages = emptyList(),
                            isLoadingFirstToken = false,
                            streamingText = "",
                            errorMessage = null,
                            lastFailedPrompt = null
                        )
                    }
                }
                viewModelScope.launch(Dispatchers.IO) {
                    aiChatRepository.deleteSession(action.sessionId)
                }
            }

            AiChatAction.ToggleAttachPatientContext -> {
                _uiState.update { it.copy(attachPatientContext = !it.attachPatientContext) }
            }

            AiChatAction.OpenPatientContextEditor -> {
                sessionStore.openPatientContextSheet()
            }

            AiChatAction.OpenSessionsSheet -> {
                _uiState.update { it.copy(showSessionsSheet = true) }
            }

            AiChatAction.DismissSessionsSheet -> {
                _uiState.update { it.copy(showSessionsSheet = false) }
            }

            AiChatAction.OpenPromptSheet -> {
                _uiState.update { it.copy(showPromptSheet = true) }
            }

            AiChatAction.DismissPromptSheet -> {
                _uiState.update { it.copy(showPromptSheet = false) }
            }

            is AiChatAction.SaveCustomPrompt -> {
                val trimmed = action.promptText.trim()
                val toStore = if (
                    trimmed.isEmpty() ||
                    trimmed == ClinicalAiPromptRegistry.DEFAULT_SYSTEM_PROMPT.trim()
                ) {
                    null
                } else {
                    trimmed
                }
                _uiState.update { it.copy(showPromptSheet = false) }
                viewModelScope.launch(Dispatchers.IO) {
                    aiChatRepository.saveCustomPrompt(toStore)
                }
            }

            AiChatAction.ResetDefaultPrompt -> {
                _uiState.update { it.copy(showPromptSheet = false) }
                viewModelScope.launch(Dispatchers.IO) {
                    aiChatRepository.saveCustomPrompt(null)
                }
            }
        }
    }

    private fun stopActiveGeneration() {
        val partial = _uiState.value.streamingText.trim()
        val sessionId = _uiState.value.activeSessionId
        val modelLabel = _uiState.value.activeModelLabel
        generationJob?.cancel()
        generationJob = null
        _uiState.update {
            it.copy(
                isLoadingFirstToken = false,
                streamingText = ""
            )
        }
        if (partial.isNotEmpty() && sessionId != null) {
            val now = System.currentTimeMillis()
            viewModelScope.launch(Dispatchers.IO) {
                aiChatRepository.insertMessage(
                    AiChatMessage(
                        sessionId = sessionId,
                        role = AiChatRole.MODEL,
                        content = "$partial\n\n_(Stopped)_",
                        createdAtMs = now,
                        modelUsed = modelLabel
                    )
                )
                aiChatRepository.updateSessionSummary(
                    sessionId = sessionId,
                    title = null,
                    updatedAtMs = now,
                    lastPreview = partial.take(110)
                )
            }
        }
    }

    private fun sendPrompt(prompt: String, reuseExistingUserTurn: Boolean) {
        val currentState = _uiState.value
        if (currentState.isGenerating) return
        if (!currentState.isOnline) {
            _uiState.update {
                it.copy(
                    errorMessage = "Device is offline. Connect to the internet to query Gemini, or browse past consults locally.",
                    lastFailedPrompt = prompt
                )
            }
            return
        }

        val historySnapshot = if (reuseExistingUserTurn) {
            currentState.messages.dropLastWhile { it.role == AiChatRole.USER && it.content == prompt }
        } else {
            currentState.messages
        }

        val consultation = sessionStore.state.value
        val systemInstruction = ClinicalAiPromptRegistry.buildEffectiveSystemInstruction(
            customPrompt = currentState.customPrompt,
            includePatientContext = currentState.attachPatientContext,
            patientContext = consultation.patientContext,
            activeDraft = consultation.prescriptionDraft
        )

        generationJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val existingSessionId = _uiState.value.activeSessionId
            val sessionId = existingSessionId ?: "chat_${UUID.randomUUID()}"
            val derivedTitle = deriveSessionTitle(prompt)

            if (existingSessionId == null) {
                selectedSessionId.value = sessionId
                _uiState.update {
                    it.copy(
                        activeSessionId = sessionId,
                        activeSessionTitle = derivedTitle
                    )
                }
            }

            _uiState.update {
                it.copy(
                    inputText = if (reuseExistingUserTurn) it.inputText else "",
                    isLoadingFirstToken = true,
                    streamingText = "",
                    errorMessage = null,
                    lastFailedPrompt = null
                )
            }

            try {
                withContext(Dispatchers.IO) {
                    if (existingSessionId == null) {
                        aiChatRepository.upsertSession(
                            AiChatSession(
                                id = sessionId,
                                title = derivedTitle,
                                createdAtMs = now,
                                updatedAtMs = now,
                                lastPreview = prompt.take(110)
                            )
                        )
                    }
                    if (!reuseExistingUserTurn) {
                        aiChatRepository.insertMessage(
                            AiChatMessage(
                                sessionId = sessionId,
                                role = AiChatRole.USER,
                                content = prompt,
                                createdAtMs = now
                            )
                        )
                        aiChatRepository.updateSessionSummary(
                            sessionId = sessionId,
                            title = if (historySnapshot.isEmpty()) derivedTitle else null,
                            updatedAtMs = now,
                            lastPreview = prompt.take(110)
                        )
                    }
                }

                val result = geminiService.streamReply(
                    historyMessages = historySnapshot,
                    userMessage = prompt,
                    systemInstructionText = systemInstruction,
                    onAttemptStart = { modelLabel ->
                        _uiState.update {
                            it.copy(
                                isLoadingFirstToken = true,
                                streamingText = "",
                                activeModelLabel = modelLabel
                            )
                        }
                    },
                    onTextDelta = { accumulated ->
                        _uiState.update {
                            it.copy(
                                isLoadingFirstToken = false,
                                streamingText = accumulated
                            )
                        }
                    }
                )

                if (result.text.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isLoadingFirstToken = false,
                            streamingText = "",
                            errorMessage = "Gemini returned an empty response. Tap Retry to try again.",
                            lastFailedPrompt = prompt
                        )
                    }
                    return@launch
                }

                val replyTime = System.currentTimeMillis()
                withContext(Dispatchers.IO) {
                    aiChatRepository.insertMessage(
                        AiChatMessage(
                            sessionId = sessionId,
                            role = AiChatRole.MODEL,
                            content = result.text,
                            createdAtMs = replyTime,
                            modelUsed = result.modelUsed
                        )
                    )
                    aiChatRepository.updateSessionSummary(
                        sessionId = sessionId,
                        title = null,
                        updatedAtMs = replyTime,
                        lastPreview = result.text.replace(Regex("[*#`\\n]+"), " ").trim().take(110)
                    )
                }

                _uiState.update {
                    it.copy(
                        isLoadingFirstToken = false,
                        streamingText = "",
                        errorMessage = null,
                        lastFailedPrompt = null
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat generation timed out after fallback attempt", e)
                _uiState.update {
                    it.copy(
                        isLoadingFirstToken = false,
                        streamingText = "",
                        errorMessage = "Request timed out. Check connection and tap Retry.",
                        lastFailedPrompt = prompt
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat generation failed", e)
                _uiState.update {
                    it.copy(
                        isLoadingFirstToken = false,
                        streamingText = "",
                        errorMessage = e.localizedMessage ?: "Unable to reach Gemini right now.",
                        lastFailedPrompt = prompt
                    )
                }
            } finally {
                generationJob = null
            }
        }
    }

    private fun deriveSessionTitle(prompt: String): String {
        val cleaned = prompt
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length <= 42) cleaned else "${cleaned.take(39).trimEnd()}…"
    }

    companion object {
        private const val TAG = "AiChatViewModel"
    }
}

class AiChatViewModelFactory(
    private val aiChatRepository: AiChatRepository,
    private val geminiService: ClinicalGeminiService,
    private val sessionStore: ActiveConsultationStore,
    private val networkStatusMonitor: NetworkStatusMonitor
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AiChatViewModel::class.java)) {
            return AiChatViewModel(
                aiChatRepository = aiChatRepository,
                geminiService = geminiService,
                sessionStore = sessionStore,
                networkStatusMonitor = networkStatusMonitor
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
