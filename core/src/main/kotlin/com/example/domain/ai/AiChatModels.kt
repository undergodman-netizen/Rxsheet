package com.example.domain.ai

import kotlinx.coroutines.flow.Flow

enum class AiChatRole(val wireValue: String) {
    USER("user"),
    MODEL("model");

    companion object {
        fun fromWireValue(value: String): AiChatRole =
            if (value.equals("user", ignoreCase = true)) USER else MODEL
    }
}

data class AiChatSession(
    val id: String,
    val title: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val messageCount: Int = 0,
    val lastPreview: String = ""
)

data class AiChatMessage(
    val id: Long = 0L,
    val sessionId: String,
    val role: AiChatRole,
    val content: String,
    val createdAtMs: Long,
    val modelUsed: String? = null,
    val isError: Boolean = false
)

interface AiChatRepository {
    fun observeSessions(limit: Int = 50): Flow<List<AiChatSession>>
    fun observeMessages(sessionId: String): Flow<List<AiChatMessage>>
    fun observeCustomPrompt(): Flow<String?>
    suspend fun upsertSession(session: AiChatSession)
    suspend fun insertMessage(message: AiChatMessage): Long
    suspend fun updateSessionSummary(
        sessionId: String,
        title: String?,
        updatedAtMs: Long,
        lastPreview: String
    )
    suspend fun deleteSession(sessionId: String)
    suspend fun saveCustomPrompt(prompt: String?)
}
