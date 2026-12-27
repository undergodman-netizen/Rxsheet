package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ai_chat_sessions",
    indices = [
        Index(value = ["updated_at"])
    ]
)
data class AiChatSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "created_at")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAtMs: Long,
    @ColumnInfo(name = "last_preview")
    val lastPreview: String = ""
)

@Entity(
    tableName = "ai_chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = AiChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["session_id", "created_at"])
    ]
)
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "role")
    val role: String,
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "created_at")
    val createdAtMs: Long,
    @ColumnInfo(name = "model_used")
    val modelUsed: String? = null,
    @ColumnInfo(name = "is_error")
    val isError: Boolean = false
)

@Entity(tableName = "ai_chat_prompt")
data class AiChatPromptEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = 1,
    @ColumnInfo(name = "custom_prompt")
    val customPrompt: String,
    @ColumnInfo(name = "updated_at")
    val updatedAtMs: Long
)
