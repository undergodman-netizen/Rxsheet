package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.data.local.entity.AiChatMessageEntity
import com.example.data.local.entity.AiChatPromptEntity
import com.example.data.local.entity.AiChatSessionEntity
import kotlinx.coroutines.flow.Flow

data class AiChatSessionSummaryRow(
    val id: String,
    val title: String,
    val created_at: Long,
    val updated_at: Long,
    val last_preview: String,
    val message_count: Int
)

@Dao
interface AiChatDao {

    @Query(
        """
        SELECT s.id, s.title, s.created_at, s.updated_at, s.last_preview,
               (SELECT COUNT(*) FROM ai_chat_messages m WHERE m.session_id = s.id) AS message_count
        FROM ai_chat_sessions s
        ORDER BY s.updated_at DESC
        LIMIT :limit
        """
    )
    fun observeSessions(limit: Int): Flow<List<AiChatSessionSummaryRow>>

    @Query(
        """
        SELECT * FROM ai_chat_messages
        WHERE session_id = :sessionId
        ORDER BY created_at ASC, id ASC
        """
    )
    fun observeMessages(sessionId: String): Flow<List<AiChatMessageEntity>>

    @Upsert
    suspend fun upsertSession(session: AiChatSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AiChatMessageEntity): Long

    @Query(
        """
        UPDATE ai_chat_sessions
        SET title = COALESCE(:title, title),
            updated_at = :updatedAtMs,
            last_preview = :lastPreview
        WHERE id = :sessionId
        """
    )
    suspend fun updateSessionSummary(
        sessionId: String,
        title: String?,
        updatedAtMs: Long,
        lastPreview: String
    )

    @Query("DELETE FROM ai_chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("SELECT custom_prompt FROM ai_chat_prompt WHERE singleton_id = 1 LIMIT 1")
    fun observeCustomPrompt(): Flow<String?>

    @Upsert
    suspend fun upsertCustomPrompt(prompt: AiChatPromptEntity)

    @Query("DELETE FROM ai_chat_prompt WHERE singleton_id = 1")
    suspend fun clearCustomPrompt()
}
