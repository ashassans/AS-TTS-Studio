package com.example.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cached_providers")
data class CachedProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    val status: String?,
    val metadataJson: String,
    val rawJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_models")
data class CachedModelEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val name: String,
    val type: String, // TTS, TEXT, UNKNOWN
    val description: String?,
    val supportedParamsJson: String,
    val outputFormatsJson: String,
    val metadataJson: String,
    val rawJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_voices")
data class CachedVoiceEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val modelId: String?,
    val name: String,
    val language: String?,
    val gender: String?,
    val previewUrl: String?,
    val description: String?,
    val tagsJson: String,
    val metadataJson: String,
    val rawJson: String,
    val isFavorite: Boolean = false,
    val lastUsedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val originalScript: String,
    val enhancedScript: String,
    val useEnhancedScript: Boolean = false,
    val speakerAssignmentsJson: String = "[]",
    val selectedProviderId: String = "",
    val selectedModelId: String = "",
    val selectedVoiceId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "generation_jobs")
data class GenerationJobEntity(
    @PrimaryKey val id: String,
    val projectId: String?,
    val title: String,
    val fullScript: String,
    val providerId: String,
    val modelId: String,
    val voiceId: String,
    val voiceName: String,
    val audioFormat: String,
    val status: String, // QUEUED, GENERATING, COMPLETED, FAILED, CANCELLED
    val totalChunks: Int,
    val completedChunks: Int,
    val errorMessage: String? = null,
    val ttsParamsJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audio_chunks",
    foreignKeys = [
        ForeignKey(
            entity = GenerationJobEntity::class,
            parentColumns = ["id"],
            childColumns = ["jobId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("jobId")]
)
data class AudioChunkEntity(
    @PrimaryKey val id: String,
    val jobId: String,
    val chunkIndex: Int,
    val chunkText: String,
    val speakerTag: String?,
    val voiceId: String,
    val status: String, // QUEUED, GENERATING, COMPLETED, FAILED, CANCELLED
    val localFilePath: String? = null,
    val audioFormat: String = "mp3",
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

@Entity(tableName = "saved_presets")
data class SavedPresetEntity(
    @PrimaryKey val id: String,
    val type: String, // ENHANCER_INSTRUCTION, SYSTEM_PROMPT, TTS_PARAMS, EXPRESSION_TAG
    val name: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pronunciation_rules")
data class PronunciationRuleEntity(
    @PrimaryKey val id: String,
    val word: String,
    val replacement: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "script_templates")
data class ScriptTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_voices")
data class CustomVoiceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val providerId: String = "default",
    val modelId: String? = null,
    val language: String? = null,
    val gender: String? = null,
    val description: String? = null,
    val referenceAudioPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
