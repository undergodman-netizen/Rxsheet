package com.example.data.repository

import com.example.data.local.dao.AiChatDao
import com.example.data.local.entity.AiChatMessageEntity
import com.example.data.local.entity.AiChatPromptEntity
import com.example.data.local.entity.AiChatSessionEntity
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiChatRepository
import com.example.domain.ai.AiChatRole
import com.example.domain.ai.AiChatSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAiChatRepository(
    private val dao: AiChatDao
) : AiChatRepository {

    override fun observeSessions(limit: Int): Flow<List<AiChatSession>> =
        dao.observeSessions(limit).map { rows ->
            rows.map { row ->
                AiChatSession(
                    id = row.id,
                    title = row.title,
                    createdAtMs = row.created_at,
                    updatedAtMs = row.updated_at,
                    messageCount = row.message_count,
                    lastPreview = row.last_preview
                )
            }
        }

    override fun observeMessages(sessionId: String): Flow<List<AiChatMessage>> =
        dao.observeMessages(sessionId).map { entities ->
            entities.map { entity ->
                AiChatMessage(
                    id = entity.id,
                    sessionId = entity.sessionId,
                    role = AiChatRole.fromWireValue(entity.role),
                    content = entity.content,
                    createdAtMs = entity.createdAtMs,
                    modelUsed = entity.modelUsed,
                    isError = entity.isError
                )
            }
        }

    override fun observeCustomPrompt(): Flow<String?> = dao.observeCustomPrompt()

    override suspend fun upsertSession(session: AiChatSession) {
        dao.upsertSession(
            AiChatSessionEntity(
                id = session.id,
                title = session.title,
                createdAtMs = session.createdAtMs,
                updatedAtMs = session.updatedAtMs,
                lastPreview = session.lastPreview
            )
        )
    }

    override suspend fun insertMessage(message: AiChatMessage): Long =
        dao.insertMessage(
            AiChatMessageEntity(
                id = message.id,
                sessionId = message.sessionId,
                role = message.role.wireValue,
                content = message.content,
                createdAtMs = message.createdAtMs,
                modelUsed = message.modelUsed,
                isError = message.isError
            )
        )

    override suspend fun updateSessionSummary(
        sessionId: String,
        title: String?,
        updatedAtMs: Long,
        lastPreview: String
    ) {
        dao.updateSessionSummary(
            sessionId = sessionId,
            title = title,
            updatedAtMs = updatedAtMs,
            lastPreview = lastPreview
        )
    }

    override suspend fun deleteSession(sessionId: String) {
        dao.deleteSession(sessionId)
    }

    override suspend fun saveCustomPrompt(prompt: String?) {
        val clean = prompt?.trim()
        if (clean.isNullOrEmpty()) {
            dao.clearCustomPrompt()
        } else {
            dao.upsertCustomPrompt(
                AiChatPromptEntity(
                    singletonId = 1,
                    customPrompt = clean,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }
}
