package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VoxMakerDao {

    // --- Providers ---
    @Query("SELECT * FROM cached_providers ORDER BY name ASC")
    fun observeProviders(): Flow<List<CachedProviderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProviders(items: List<CachedProviderEntity>)

    @Query("DELETE FROM cached_providers")
    suspend fun clearProviders()

    @Transaction
    suspend fun replaceProviders(items: List<CachedProviderEntity>) {
        clearProviders()
        if (items.isNotEmpty()) insertProviders(items)
    }

    // --- Models ---
    @Query("SELECT * FROM cached_models ORDER BY name ASC")
    fun observeModels(): Flow<List<CachedModelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModels(items: List<CachedModelEntity>)

    @Query("DELETE FROM cached_models")
    suspend fun clearModels()

    @Transaction
    suspend fun replaceModels(items: List<CachedModelEntity>) {
        clearModels()
        if (items.isNotEmpty()) insertModels(items)
    }

    // --- Voices (preserve isFavorite & lastUsedAt across refreshes) ---
    @Query("SELECT * FROM cached_voices ORDER BY isFavorite DESC, name ASC")
    fun observeVoices(): Flow<List<CachedVoiceEntity>>

    @Query("SELECT * FROM cached_voices WHERE isFavorite = 1")
    suspend fun getFavoriteVoiceIds(): List<CachedVoiceEntity>

    @Query("SELECT * FROM cached_voices WHERE lastUsedAt IS NOT NULL")
    suspend fun getRecentlyUsedVoices(): List<CachedVoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoices(items: List<CachedVoiceEntity>)

    @Query("DELETE FROM cached_voices")
    suspend fun clearVoices()

    @Transaction
    suspend fun replaceVoicesPreservingUserState(items: List<CachedVoiceEntity>) {
        val favIds = getFavoriteVoiceIds().map { it.id }.toSet()
        val recentMap = getRecentlyUsedVoices().associate { it.id to it.lastUsedAt }
        clearVoices()
        val merged = items.map { v ->
            v.copy(
                isFavorite = favIds.contains(v.id),
                lastUsedAt = recentMap[v.id]
            )
        }
        if (merged.isNotEmpty()) insertVoices(merged)
    }

    @Query("UPDATE cached_voices SET isFavorite = :isFavorite WHERE id = :voiceId")
    suspend fun setVoiceFavorite(voiceId: String, isFavorite: Boolean)

    @Query("UPDATE cached_voices SET lastUsedAt = :timestamp WHERE id = :voiceId")
    suspend fun markVoiceUsed(voiceId: String, timestamp: Long)

    // --- Projects ---
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsSnapshot(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("UPDATE projects SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameProject(id: String, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    // --- Generation Jobs & Chunks ---
    @Query("SELECT * FROM generation_jobs ORDER BY createdAt DESC")
    fun observeJobs(): Flow<List<GenerationJobEntity>>

    @Query("SELECT * FROM generation_jobs WHERE id = :jobId LIMIT 1")
    suspend fun getJobById(jobId: String): GenerationJobEntity?

    @Query("SELECT * FROM generation_jobs WHERE status IN ('QUEUED', 'GENERATING')")
    suspend fun getIncompleteJobs(): List<GenerationJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(job: GenerationJobEntity)

    @Query("UPDATE generation_jobs SET status = :status, completedChunks = :completedChunks, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :jobId")
    suspend fun updateJobProgress(
        jobId: String,
        status: String,
        completedChunks: Int,
        errorMessage: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM generation_jobs WHERE id = :jobId")
    suspend fun deleteJob(jobId: String)

    @Query("DELETE FROM generation_jobs")
    suspend fun clearAllJobs()

    @Query("SELECT * FROM audio_chunks ORDER BY chunkIndex ASC")
    fun observeAllChunks(): Flow<List<AudioChunkEntity>>

    @Query("SELECT * FROM audio_chunks WHERE jobId = :jobId ORDER BY chunkIndex ASC")
    fun observeChunksForJob(jobId: String): Flow<List<AudioChunkEntity>>

    @Query("SELECT * FROM audio_chunks WHERE jobId = :jobId ORDER BY chunkIndex ASC")
    suspend fun getChunksForJob(jobId: String): List<AudioChunkEntity>

    @Query("SELECT * FROM audio_chunks WHERE id = :chunkId LIMIT 1")
    suspend fun getChunkById(chunkId: String): AudioChunkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<AudioChunkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunk(chunk: AudioChunkEntity)

    @Query("UPDATE audio_chunks SET status = :status, localFilePath = :localFilePath, durationMs = :durationMs, errorMessage = :errorMessage WHERE id = :chunkId")
    suspend fun updateChunkResult(
        chunkId: String,
        status: String,
        localFilePath: String?,
        durationMs: Long,
        errorMessage: String?
    )

    // --- Presets ---
    @Query("SELECT * FROM saved_presets ORDER BY createdAt DESC")
    fun observePresets(): Flow<List<SavedPresetEntity>>

    @Query("SELECT * FROM saved_presets ORDER BY createdAt DESC")
    suspend fun getAllPresetsSnapshot(): List<SavedPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: SavedPresetEntity)

    @Query("DELETE FROM saved_presets WHERE id = :id")
    suspend fun deletePreset(id: String)

    // --- Pronunciation Dictionary ---
    @Query("SELECT * FROM pronunciation_rules ORDER BY word ASC")
    fun observePronunciationRules(): Flow<List<PronunciationRuleEntity>>

    @Query("SELECT * FROM pronunciation_rules WHERE isEnabled = 1")
    suspend fun getEnabledPronunciationRules(): List<PronunciationRuleEntity>

    @Query("SELECT * FROM pronunciation_rules ORDER BY word ASC")
    suspend fun getAllPronunciationRulesSnapshot(): List<PronunciationRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPronunciationRule(rule: PronunciationRuleEntity)

    @Query("DELETE FROM pronunciation_rules WHERE id = :id")
    suspend fun deletePronunciationRule(id: String)

    // --- Script Templates ---
    @Query("SELECT * FROM script_templates ORDER BY category ASC, title ASC")
    fun observeTemplates(): Flow<List<ScriptTemplateEntity>>

    @Query("SELECT COUNT(*) FROM script_templates")
    suspend fun getTemplateCount(): Int

    @Query("SELECT * FROM script_templates ORDER BY category ASC, title ASC")
    suspend fun getAllTemplatesSnapshot(): List<ScriptTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<ScriptTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: ScriptTemplateEntity)

    @Query("DELETE FROM script_templates WHERE id = :id")
    suspend fun deleteTemplate(id: String)

    // --- Custom Cloned Voices ---
    @Query("SELECT * FROM custom_voices ORDER BY createdAt DESC")
    fun observeCustomVoices(): Flow<List<CustomVoiceEntity>>

    @Query("SELECT * FROM custom_voices WHERE id = :id LIMIT 1")
    suspend fun getCustomVoiceById(id: String): CustomVoiceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomVoice(voice: CustomVoiceEntity)

    @Query("DELETE FROM custom_voices WHERE id = :id")
    suspend fun deleteCustomVoice(id: String)
}
