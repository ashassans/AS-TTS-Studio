package com.example.data.repository

import android.net.Uri
import com.example.data.audio.AudioFileStore
import com.example.data.audio.SequentialAudioPlayer
import com.example.data.local.AppDefaults
import com.example.data.local.BackupManager
import com.example.data.local.KeystoreVault
import com.example.data.local.PreferencesStore
import com.example.data.local.db.AudioChunkEntity
import com.example.data.local.db.CachedModelEntity
import com.example.data.local.db.CachedProviderEntity
import com.example.data.local.db.CachedVoiceEntity
import com.example.data.local.db.CustomVoiceEntity
import com.example.data.local.db.GenerationJobEntity
import com.example.data.local.db.ProjectEntity
import com.example.data.local.db.PronunciationRuleEntity
import com.example.data.local.db.SavedPresetEntity
import com.example.data.local.db.ScriptTemplateEntity
import com.example.data.local.db.VoxMakerDao
import com.example.data.network.ApiDebugLogStore
import com.example.data.network.GatewayAdapter
import com.example.data.network.GatewayApiClient
import com.example.domain.model.ApiDebugLogEntry
import com.example.domain.model.AudioPlaybackState
import com.example.domain.model.BackupSummary
import com.example.domain.model.EnhancerConfig
import com.example.domain.model.GatewayConfig
import com.example.domain.model.GatewayConnectionResult
import com.example.domain.model.JobStatus
import com.example.domain.model.ModelInfo
import com.example.domain.model.ModelParamSpec
import com.example.domain.model.ModelType
import com.example.domain.model.ParamControlType
import com.example.domain.model.ProviderInfo
import com.example.domain.model.ScriptTools
import com.example.domain.model.SpeakerAssignment
import com.example.domain.model.ThemeMode
import com.example.domain.model.TtsGenerationParams
import com.example.domain.model.VoiceInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class VoxMakerRepository(
    private val dao: VoxMakerDao,
    private val preferencesStore: PreferencesStore,
    private val keystoreVault: KeystoreVault,
    private val gatewayClient: GatewayApiClient,
    private val audioFileStore: AudioFileStore,
    val audioPlayer: SequentialAudioPlayer,
    private val debugLogStore: ApiDebugLogStore,
    private val backupManager: BackupManager
) {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobCoroutines = ConcurrentHashMap<String, Job>()

    val themeMode: Flow<ThemeMode> = preferencesStore.themeMode
    val gatewayConfig: Flow<GatewayConfig> = preferencesStore.gatewayConfig
    val appDefaults: Flow<AppDefaults> = preferencesStore.defaultsFlow
    val playbackState: StateFlow<AudioPlaybackState> = audioPlayer.state
    val debugLogs: StateFlow<List<ApiDebugLogEntry>> = debugLogStore.logs

    val providers: Flow<List<ProviderInfo>> = dao.observeProviders().map { list ->
        list.map { entity -> entity.toDomain() }
    }

    val models: Flow<List<ModelInfo>> = dao.observeModels().map { list ->
        list.map { entity -> entity.toDomain() }
    }

    val voices: Flow<List<VoiceInfo>> = combine(
        dao.observeCustomVoices(),
        dao.observeVoices()
    ) { customList, cachedList ->
        val customMapped = customList.map { it.toDomain() }
        val cachedMapped = cachedList.map { it.toDomain() }
        customMapped + cachedMapped
    }

    val projects: Flow<List<ProjectEntity>> = dao.observeProjects()
    val generationJobs: Flow<List<GenerationJobEntity>> = dao.observeJobs()
    val allChunks: Flow<List<AudioChunkEntity>> = dao.observeAllChunks()
    val presets: Flow<List<SavedPresetEntity>> = dao.observePresets()
    val pronunciationRules: Flow<List<PronunciationRuleEntity>> = dao.observePronunciationRules()
    val templates: Flow<List<ScriptTemplateEntity>> = dao.observeTemplates()

    init {
        // Recover any interrupted jobs from an unexpected process death and auto-sync .env gateway
        backgroundScope.launch {
            val incomplete = dao.getIncompleteJobs()
            incomplete.forEach { job ->
                dao.updateJobProgress(
                    jobId = job.id,
                    status = JobStatus.FAILED.name,
                    completedChunks = job.completedChunks,
                    errorMessage = "Generation was interrupted when the app closed. Tap Retry to resume."
                )
            }
            val cfg = preferencesStore.getGatewayConfigSnapshot()
            if (cfg.isConfigured) {
                testConnectionAndSyncAll()
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferencesStore.setThemeMode(mode)

    suspend fun saveGatewayCredentialsAndConfig(config: GatewayConfig, apiKey: String?) {
        preferencesStore.saveGatewayConfig(config)
        if (apiKey != null) {
            keystoreVault.saveApiKey(apiKey)
        }
    }

    suspend fun getApiKey(): String = keystoreVault.getApiKey()
    suspend fun hasApiKey(): Boolean = keystoreVault.hasApiKey()

    suspend fun saveAppDefaults(
        defaultProviderId: String? = null,
        defaultTtsModelId: String? = null,
        defaultVoiceId: String? = null,
        defaultEnhancerModelId: String? = null,
        defaultEnhancerInstruction: String? = null,
        defaultAudioFormat: String? = null
    ) = preferencesStore.saveAppDefaults(
        defaultProviderId,
        defaultTtsModelId,
        defaultVoiceId,
        defaultEnhancerModelId,
        defaultEnhancerInstruction,
        defaultAudioFormat
    )

    suspend fun saveLastTtsParams(params: TtsGenerationParams) = preferencesStore.saveLastTtsParams(params)

    suspend fun testConnectionAndSyncAll(): Result<GatewayConnectionResult> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        val apiKey = keystoreVault.getApiKey()
        return gatewayClient.testConnectionAndDiscover(config, apiKey).map { (result, snapshot) ->
            dao.replaceProviders(snapshot.providers.map { it.toEntity() })
            dao.replaceModels(snapshot.models.map { it.toEntity() })
            dao.replaceVoicesPreservingUserState(snapshot.voices.map { it.toEntity() })
            preferencesStore.markSyncTimestamp()
            result
        }
    }

    suspend fun refreshProviders(): Result<List<ProviderInfo>> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        val apiKey = keystoreVault.getApiKey()
        return gatewayClient.fetchProviders(config, apiKey).onSuccess { list ->
            dao.replaceProviders(list.map { it.toEntity() })
            preferencesStore.markSyncTimestamp()
        }
    }

    suspend fun refreshModels(): Result<List<ModelInfo>> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        val apiKey = keystoreVault.getApiKey()
        return gatewayClient.fetchModels(config, apiKey).onSuccess { list ->
            dao.replaceModels(list.map { it.toEntity() })
            preferencesStore.markSyncTimestamp()
        }
    }

    suspend fun refreshVoices(): Result<List<VoiceInfo>> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        val apiKey = keystoreVault.getApiKey()
        return gatewayClient.fetchVoices(config, apiKey).onSuccess { list ->
            dao.replaceVoicesPreservingUserState(list.map { it.toEntity() })
            preferencesStore.markSyncTimestamp()
        }
    }

    suspend fun toggleFavoriteVoice(voiceId: String, favorite: Boolean) {
        dao.setVoiceFavorite(voiceId, favorite)
    }

    suspend fun createCustomVoice(
        name: String,
        providerId: String,
        language: String,
        gender: String,
        description: String,
        sampleUri: Uri?
    ): Result<VoiceInfo> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Voice name is required."))
        }
        val id = "clone_${UUID.randomUUID().toString().take(8)}"
        var savedPath: String? = null
        if (sampleUri != null) {
            val saveRes = audioFileStore.saveCustomVoiceSample(id, sampleUri)
            if (saveRes.isFailure) {
                return Result.failure(saveRes.exceptionOrNull() ?: IllegalStateException("Failed to import audio sample."))
            }
            savedPath = saveRes.getOrNull()
        }
        val entity = CustomVoiceEntity(
            id = id,
            name = cleanName,
            providerId = providerId.ifBlank { "default" },
            language = language.trim().ifBlank { null },
            gender = gender.trim().ifBlank { null },
            description = description.trim().ifBlank { "Custom voice clone" },
            referenceAudioPath = savedPath
        )
        dao.upsertCustomVoice(entity)
        return Result.success(entity.toDomain())
    }

    suspend fun deleteCustomVoice(voiceId: String) {
        val existing = dao.getCustomVoiceById(voiceId)
        audioFileStore.deleteFile(existing?.referenceAudioPath)
        dao.deleteCustomVoice(voiceId)
    }

    suspend fun previewVoice(voice: VoiceInfo, fallbackModel: ModelInfo?): Result<Unit> {
        val previewUrl = voice.previewUrl
        if (!previewUrl.isNullOrBlank()) {
            audioPlayer.playVoicePreview(voice.id, voice.name, previewUrl)
            return Result.success(Unit)
        }
        // Synthesize a short sample via TTS endpoint using real Gateway call
        val config = preferencesStore.getGatewayConfigSnapshot()
        if (!config.isConfigured) {
            return Result.failure(IllegalStateException("Gateway not configured and voice has no preview URL."))
        }
        val apiKey = keystoreVault.getApiKey()
        val sampleText = "Hello, this is a voice preview for ${voice.name}."
        val res = gatewayClient.synthesizeTts(
            config = config,
            apiKey = apiKey,
            text = sampleText,
            providerId = voice.providerId,
            modelInfo = fallbackModel,
            voiceId = voice.id,
            params = TtsGenerationParams(outputFormat = config.defaultAudioFormat),
            callTag = "preview_${voice.id}"
        )
        return res.map { payload ->
            val (path, _) = audioFileStore.saveChunkAudio(
                jobId = "preview_${voice.id}",
                chunkIndex = 0,
                bytes = payload.data,
                format = payload.format
            )
            audioPlayer.playVoicePreview(voice.id, voice.name, path)
        }
    }

    suspend fun enhanceScript(
        originalScript: String,
        enhancerConfig: EnhancerConfig,
        modelInfo: ModelInfo?
    ): Result<String> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        val apiKey = keystoreVault.getApiKey()

        val systemPrompt = buildString {
            append(enhancerConfig.systemPrompt.trim())
            append("\n\nEnhancement Guidelines:")
            append("\n- Intensity: ${enhancerConfig.intensity.label} (${enhancerConfig.intensity.guidance})")
            if (enhancerConfig.autoEmotionDetection) {
                append("\n- Automatically detect the emotional tone of each sentence/paragraph and prepend appropriate tags like [angry], [sad], [happy], [excited], [whispering], [calm], [serious], [curious], [nervous], [confident], [pause].")
            }
            if (enhancerConfig.dialogueWise) {
                append("\n- Apply expressions dialogue-wise so each spoken line matches its immediate emotional context.")
            }
            if (enhancerConfig.characterWise) {
                append("\n- Maintain consistent vocal personality and expression style per character/speaker.")
            }
            if (enhancerConfig.preserveOriginalMeaning) {
                append("\n- STRICTLY preserve the original meaning and wording. Do not rewrite, summarize, or drop lines.")
            }
            if (enhancerConfig.preserveOriginalLanguage) {
                append("\n- STRICTLY keep the exact original language and script (e.g., Bengali stays Bengali, English stays English).")
            }
        }

        val userPrompt = buildString {
            append("Custom Instructions:\n")
            append(enhancerConfig.customInstructions.trim())
            append("\n\nScript to Enhance:\n")
            append(originalScript)
        }

        return gatewayClient.generateTextEnhancement(
            config = config,
            apiKey = apiKey,
            enhancerConfig = enhancerConfig,
            userPrompt = userPrompt,
            systemPrompt = systemPrompt,
            modelInfo = modelInfo,
            callTag = "enhance_script"
        )
    }

    suspend fun translateScript(
        script: String,
        targetLanguage: String,
        modelId: String,
        modelInfo: ModelInfo?
    ): Result<String> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        val apiKey = keystoreVault.getApiKey()
        val systemPrompt = "You are a precise script translator. Translate the script naturally into $targetLanguage while preserving all bracketed expression tags (like [angry], [pause]) and speaker labels intact. Return ONLY the translated script."
        return gatewayClient.generateTextEnhancement(
            config = config,
            apiKey = apiKey,
            enhancerConfig = EnhancerConfig(modelId = modelId, temperature = 0.2f),
            userPrompt = script,
            systemPrompt = systemPrompt,
            modelInfo = modelInfo,
            callTag = "translate_script"
        )
    }

    suspend fun correctScript(
        script: String,
        modelId: String,
        modelInfo: ModelInfo?
    ): Result<String> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        val apiKey = keystoreVault.getApiKey()
        val systemPrompt = "Fix spelling, punctuation, and grammar errors in the script for smooth text-to-speech pronunciation. Preserve all bracketed expression tags, speaker labels, and original meaning. Return ONLY the corrected script."
        return gatewayClient.generateTextEnhancement(
            config = config,
            apiKey = apiKey,
            enhancerConfig = EnhancerConfig(modelId = modelId, temperature = 0.1f),
            userPrompt = script,
            systemPrompt = systemPrompt,
            modelInfo = modelInfo,
            callTag = "correct_script"
        )
    }

    suspend fun generateScriptFromTopic(
        topic: String,
        style: String,
        multiSpeaker: Boolean,
        modelId: String,
        modelInfo: ModelInfo?
    ): Result<String> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        if (!config.isConfigured) {
            return Result.failure(IllegalStateException("Unified Gateway is not configured."))
        }
        val apiKey = keystoreVault.getApiKey()
        val systemPrompt = buildString {
            append("You are an expert voiceover and audio drama scriptwriter for AI Text-to-Speech. ")
            append("Write a natural, ready-to-speak script based on the user's topic. ")
            append("Include expressive inline cues like [calm], [excited], [warmly], [laughing], or [pause 1.0s] where they genuinely elevate pacing. ")
            if (style.isNotBlank()) {
                append("Target style/format: $style. ")
            }
            if (multiSpeaker) {
                append("Format as a multi-speaker script using clear 'Speaker: dialogue' lines (e.g., Alex: ... and Maya: ...). ")
            }
            append("Match the language of the user's topic (e.g., Bengali if requested/written in Bengali, English if English). ")
            append("Return ONLY the speakable script with zero markdown fences or explanations.")
        }
        return gatewayClient.generateTextEnhancement(
            config = config,
            apiKey = apiKey,
            enhancerConfig = EnhancerConfig(modelId = modelId, temperature = 0.65f, maxOutputTokens = 2048),
            userPrompt = topic.trim(),
            systemPrompt = systemPrompt,
            modelInfo = modelInfo,
            callTag = "generate_script"
        )
    }

    suspend fun startTtsGenerationJob(
        title: String,
        script: String,
        providerId: String,
        modelInfo: ModelInfo?,
        primaryVoice: VoiceInfo,
        ttsParams: TtsGenerationParams,
        multiSpeakerMode: Boolean,
        speakerAssignments: List<SpeakerAssignment>,
        projectId: String? = null,
        autoPlayOnComplete: Boolean = true
    ): Result<String> {
        val config = preferencesStore.getGatewayConfigSnapshot()
        if (!config.isConfigured) {
            return Result.failure(IllegalStateException("Please configure your Unified Gateway URL in Settings first."))
        }
        val cleanScript = script.trim()
        if (cleanScript.isEmpty()) {
            return Result.failure(IllegalArgumentException("Script is empty."))
        }

        // Prevent accidental duplicate generation requests
        val incomplete = dao.getIncompleteJobs()
        val duplicate = incomplete.firstOrNull {
            it.fullScript == cleanScript && it.voiceId == primaryVoice.id && it.modelId == (modelInfo?.id ?: "")
        }
        if (duplicate != null && activeJobCoroutines.containsKey(duplicate.id)) {
            return Result.failure(IllegalStateException("This script is already being generated in the queue."))
        }

        // Apply pronunciation dictionary
        val enabledRules = dao.getEnabledPronunciationRules().map { it.word to it.replacement }
        val dictionaryApplied = ScriptTools.applyPronunciationDictionary(cleanScript, enabledRules)

        val chunks = if (config.autoChunkEnabled) {
            ScriptTools.chunkScript(dictionaryApplied, config.maxChunkChars, multiSpeakerMode)
        } else {
            listOf(com.example.domain.model.ScriptChunk(0, dictionaryApplied, null))
        }
        if (chunks.isEmpty()) {
            return Result.failure(IllegalArgumentException("No speakable text chunks found."))
        }

        val jobId = UUID.randomUUID().toString()
        val format = ttsParams.outputFormat.ifBlank { config.defaultAudioFormat }.ifBlank { "mp3" }
        val assignmentMap = speakerAssignments.associateBy { it.speakerName.lowercase() }

        val jobEntity = GenerationJobEntity(
            id = jobId,
            projectId = projectId,
            title = title.ifBlank { cleanScript.lineSequence().firstOrNull()?.take(36) ?: "Untitled Audio" },
            fullScript = cleanScript,
            providerId = providerId,
            modelId = modelInfo?.id ?: "",
            voiceId = primaryVoice.id,
            voiceName = primaryVoice.name,
            audioFormat = format,
            status = JobStatus.QUEUED.name,
            totalChunks = chunks.size,
            completedChunks = 0,
            ttsParamsJson = PreferencesStore.encodeTtsParams(ttsParams)
        )

        val chunkEntities = chunks.map { c ->
            val assignedVoiceId = c.speakerTag?.let { tag ->
                assignmentMap[tag.lowercase()]?.voiceId
            } ?: primaryVoice.id
            AudioChunkEntity(
                id = "${jobId}_chunk_${c.index}",
                jobId = jobId,
                chunkIndex = c.index,
                chunkText = c.text,
                speakerTag = c.speakerTag,
                voiceId = assignedVoiceId,
                status = JobStatus.QUEUED.name,
                audioFormat = format
            )
        }

        dao.upsertJob(jobEntity)
        dao.insertChunks(chunkEntities)
        dao.markVoiceUsed(primaryVoice.id, System.currentTimeMillis())
        preferencesStore.recordRecentProvider(providerId)
        if (modelInfo != null) preferencesStore.recordRecentModel(modelInfo.id)
        preferencesStore.saveLastTtsParams(ttsParams)

        launchJobWorker(jobEntity, modelInfo, ttsParams, speakerAssignments, autoPlayOnComplete)
        return Result.success(jobId)
    }

    fun retryJob(jobId: String, modelInfo: ModelInfo?, autoPlayOnComplete: Boolean = true) {
        if (activeJobCoroutines.containsKey(jobId)) return
        backgroundScope.launch {
            val job = dao.getJobById(jobId) ?: return@launch
            val params = PreferencesStore.decodeTtsParams(job.ttsParamsJson)
            launchJobWorker(job, modelInfo, params, emptyList(), autoPlayOnComplete)
        }
    }

    fun regenerateSingleChunk(chunkId: String, modelInfo: ModelInfo?) {
        backgroundScope.launch {
            val chunk = dao.getChunkById(chunkId) ?: return@launch
            val job = dao.getJobById(chunk.jobId) ?: return@launch
            val config = preferencesStore.getGatewayConfigSnapshot()
            val apiKey = keystoreVault.getApiKey()
            val params = PreferencesStore.decodeTtsParams(job.ttsParamsJson)

            dao.updateChunkResult(chunk.id, JobStatus.GENERATING.name, chunk.localFilePath, chunk.durationMs, null)
            val textToSend = ScriptTools.wrapWithSsmlIfRequested(chunk.chunkText, params.ssmlEnabled)
            val customClone = dao.getCustomVoiceById(chunk.voiceId)
            val refBase64 = audioFileStore.readFileAsBase64(customClone?.referenceAudioPath)
            val res = gatewayClient.synthesizeTts(
                config = config,
                apiKey = apiKey,
                text = textToSend,
                providerId = job.providerId,
                modelInfo = modelInfo,
                voiceId = chunk.voiceId,
                params = params,
                callTag = chunk.id,
                referenceAudioBase64 = refBase64
            )
            res.fold(
                onSuccess = { payload ->
                    val (path, durationMs) = audioFileStore.saveChunkAudio(job.id, chunk.chunkIndex, payload.data, payload.format)
                    dao.updateChunkResult(chunk.id, JobStatus.COMPLETED.name, path, durationMs, null)
                    val all = dao.getChunksForJob(job.id)
                    val doneCount = all.count { it.status == JobStatus.COMPLETED.name }
                    val newStatus = if (doneCount == all.size) JobStatus.COMPLETED.name else job.status
                    dao.updateJobProgress(job.id, newStatus, doneCount, null)
                },
                onFailure = { err ->
                    dao.updateChunkResult(chunk.id, JobStatus.FAILED.name, chunk.localFilePath, chunk.durationMs, err.message)
                }
            )
        }
    }

    fun cancelJob(jobId: String) {
        activeJobCoroutines[jobId]?.cancel()
        activeJobCoroutines.remove(jobId)
        backgroundScope.launch {
            val chunks = dao.getChunksForJob(jobId)
            chunks.forEach { c ->
                gatewayClient.cancelCall(c.id)
                if (c.status == JobStatus.QUEUED.name || c.status == JobStatus.GENERATING.name) {
                    dao.updateChunkResult(c.id, JobStatus.CANCELLED.name, c.localFilePath, c.durationMs, "Cancelled by user")
                }
            }
            val completed = chunks.count { it.status == JobStatus.COMPLETED.name }
            dao.updateJobProgress(jobId, JobStatus.CANCELLED.name, completed, "Cancelled by user")
        }
    }

    private fun launchJobWorker(
        job: GenerationJobEntity,
        modelInfo: ModelInfo?,
        params: TtsGenerationParams,
        speakerAssignments: List<SpeakerAssignment>,
        autoPlayOnComplete: Boolean
    ) {
        val assignmentProviderMap = speakerAssignments.associate { it.voiceId to it.providerId }
        val coroutine = backgroundScope.launch {
            val config = preferencesStore.getGatewayConfigSnapshot()
            val apiKey = keystoreVault.getApiKey()
            val chunks = dao.getChunksForJob(job.id)
            var completedCount = chunks.count { it.status == JobStatus.COMPLETED.name }
            dao.updateJobProgress(job.id, JobStatus.GENERATING.name, completedCount, null)

            var failedMessage: String? = null
            for (chunk in chunks) {
                if (chunk.status == JobStatus.COMPLETED.name && !chunk.localFilePath.isNullOrBlank() && File(chunk.localFilePath).exists()) {
                    continue
                }
                dao.updateChunkResult(chunk.id, JobStatus.GENERATING.name, null, 0L, null)
                val textToSend = ScriptTools.wrapWithSsmlIfRequested(chunk.chunkText, params.ssmlEnabled)
                val effectiveProvider = assignmentProviderMap[chunk.voiceId] ?: job.providerId
                val customClone = dao.getCustomVoiceById(chunk.voiceId)
                val refBase64 = audioFileStore.readFileAsBase64(customClone?.referenceAudioPath)

                val res = gatewayClient.synthesizeTts(
                    config = config,
                    apiKey = apiKey,
                    text = textToSend,
                    providerId = effectiveProvider,
                    modelInfo = modelInfo,
                    voiceId = chunk.voiceId,
                    params = params,
                    callTag = chunk.id,
                    referenceAudioBase64 = refBase64
                )

                res.fold(
                    onSuccess = { payload ->
                        val (path, duration) = audioFileStore.saveChunkAudio(
                            jobId = job.id,
                            chunkIndex = chunk.chunkIndex,
                            bytes = payload.data,
                            format = payload.format
                        )
                        dao.updateChunkResult(chunk.id, JobStatus.COMPLETED.name, path, duration, null)
                        completedCount++
                        dao.updateJobProgress(job.id, JobStatus.GENERATING.name, completedCount, null)
                    },
                    onFailure = { err ->
                        if (err is CancellationException) throw err
                        failedMessage = err.message ?: "Chunk ${chunk.chunkIndex + 1} failed"
                        dao.updateChunkResult(chunk.id, JobStatus.FAILED.name, null, 0L, failedMessage)
                    }
                )
            }

            val updatedChunks = dao.getChunksForJob(job.id)
            val finalDone = updatedChunks.count { it.status == JobStatus.COMPLETED.name }
            val finalStatus = when {
                finalDone == updatedChunks.size -> JobStatus.COMPLETED.name
                failedMessage != null -> JobStatus.FAILED.name
                else -> JobStatus.FAILED.name
            }
            dao.updateJobProgress(job.id, finalStatus, finalDone, failedMessage)

            if (autoPlayOnComplete && finalDone > 0 && finalStatus == JobStatus.COMPLETED.name) {
                audioPlayer.playJobChunks(
                    jobId = job.id,
                    title = job.title,
                    voiceName = job.voiceName,
                    chunks = updatedChunks
                )
            }
        }
        activeJobCoroutines[job.id] = coroutine
        coroutine.invokeOnCompletion { activeJobCoroutines.remove(job.id) }
    }

    suspend fun playJob(jobId: String, startChunkIndex: Int = 0) {
        val job = dao.getJobById(jobId) ?: return
        val chunks = dao.getChunksForJob(jobId)
        audioPlayer.playJobChunks(job.id, job.title, job.voiceName, chunks, startChunkIndex)
    }

    suspend fun exportJobAudioToUri(jobId: String, uri: Uri): Result<Unit> {
        val job = dao.getJobById(jobId) ?: return Result.failure(IllegalStateException("Job not found"))
        val files = dao.getChunksForJob(jobId)
            .sortedBy { it.chunkIndex }
            .mapNotNull { it.localFilePath?.let(::File) }
        return audioFileStore.exportCombinedToUri(files, job.audioFormat, uri)
    }

    suspend fun exportJobSubtitlesToUri(jobId: String, asVtt: Boolean, uri: Uri): Result<Unit> {
        val job = dao.getJobById(jobId) ?: return Result.failure(IllegalStateException("Job not found"))
        val chunks = dao.getChunksForJob(jobId).sortedBy { it.chunkIndex }
        val inputPairs = if (chunks.isNotEmpty()) {
            chunks.map { it.chunkText to it.durationMs }
        } else {
            listOf(job.fullScript to 0L)
        }
        val content = ScriptTools.generateSubtitles(inputPairs, asVtt = asVtt)
        return audioFileStore.exportTextToUri(content, uri)
    }

    suspend fun createShareAudioUri(jobId: String): Result<Uri> {
        val job = dao.getJobById(jobId) ?: return Result.failure(IllegalStateException("Job not found"))
        val files = dao.getChunksForJob(jobId)
            .sortedBy { it.chunkIndex }
            .mapNotNull { it.localFilePath?.let(::File) }
        return audioFileStore.createShareableAudioUri(job.title, files, job.audioFormat)
    }

    suspend fun deleteJob(jobId: String) {
        cancelJob(jobId)
        val chunks = dao.getChunksForJob(jobId)
        audioFileStore.deleteJobAudioFiles(chunks.mapNotNull { it.localFilePath })
        if (audioPlayer.state.value.activeJobId == jobId) {
            audioPlayer.clearSession()
        }
        dao.deleteJob(jobId)
    }

    suspend fun clearAllHistory() {
        activeJobCoroutines.keys.toList().forEach { cancelJob(it) }
        audioPlayer.clearSession()
        audioFileStore.clearAllAudioFiles()
        dao.clearAllJobs()
    }

    suspend fun getAudioStorageBytes(): Long = audioFileStore.getTotalStorageBytes()

    // --- Projects, Presets, Dictionary, Templates ---
    suspend fun saveProject(project: ProjectEntity) = dao.upsertProject(project)
    suspend fun renameProject(id: String, title: String) = dao.renameProject(id, title)
    suspend fun deleteProject(id: String) = dao.deleteProject(id)

    suspend fun savePreset(preset: SavedPresetEntity) = dao.upsertPreset(preset)
    suspend fun deletePreset(id: String) = dao.deletePreset(id)

    suspend fun upsertPronunciationRule(rule: PronunciationRuleEntity) = dao.upsertPronunciationRule(rule)
    suspend fun deletePronunciationRule(id: String) = dao.deletePronunciationRule(id)

    suspend fun upsertTemplate(template: ScriptTemplateEntity) = dao.upsertTemplate(template)
    suspend fun deleteTemplate(id: String) = dao.deleteTemplate(id)

    fun clearDebugLogs() = debugLogStore.clear()

    suspend fun exportBackupJson(): String = backupManager.exportBackupJson()
    suspend fun importBackupJson(json: String): Result<BackupSummary> = backupManager.importBackupJson(json)

    // --- Entity <-> Domain Mappers ---
    private fun ProviderInfo.toEntity() = CachedProviderEntity(
        id = id,
        name = name,
        description = description,
        status = status,
        metadataJson = JSONObject(metadata).toString(),
        rawJson = rawJson
    )

    private fun CachedProviderEntity.toDomain() = ProviderInfo(
        id = id,
        name = name,
        description = description,
        status = status,
        metadata = jsonToStringMap(metadataJson),
        rawJson = rawJson
    )

    private fun ModelInfo.toEntity() = CachedModelEntity(
        id = id,
        providerId = providerId,
        name = name,
        type = type.name,
        description = description,
        supportedParamsJson = encodeParamSpecs(supportedParams),
        outputFormatsJson = JSONArray(outputFormats).toString(),
        metadataJson = JSONObject(metadata).toString(),
        rawJson = rawJson
    )

    private fun CachedModelEntity.toDomain() = ModelInfo(
        id = id,
        providerId = providerId,
        name = name,
        type = runCatching { ModelType.valueOf(type) }.getOrDefault(ModelType.UNKNOWN),
        description = description,
        supportedParams = decodeParamSpecs(supportedParamsJson),
        outputFormats = jsonToStringList(outputFormatsJson),
        metadata = jsonToStringMap(metadataJson),
        rawJson = rawJson
    )

    private fun VoiceInfo.toEntity() = CachedVoiceEntity(
        id = id,
        providerId = providerId,
        modelId = modelId,
        name = name,
        language = language,
        gender = gender,
        previewUrl = previewUrl,
        description = description,
        tagsJson = JSONArray(tags).toString(),
        metadataJson = JSONObject(metadata).toString(),
        rawJson = rawJson,
        isFavorite = isFavorite,
        lastUsedAt = lastUsedAt
    )

    private fun CachedVoiceEntity.toDomain() = VoiceInfo(
        id = id,
        providerId = providerId,
        modelId = modelId,
        name = name,
        language = language,
        gender = gender,
        previewUrl = previewUrl,
        description = description,
        tags = jsonToStringList(tagsJson),
        metadata = jsonToStringMap(metadataJson),
        isFavorite = isFavorite,
        lastUsedAt = lastUsedAt,
        rawJson = rawJson
    )

    private fun CustomVoiceEntity.toDomain() = VoiceInfo(
        id = id,
        providerId = providerId,
        modelId = modelId,
        name = name,
        language = language,
        gender = gender,
        previewUrl = referenceAudioPath,
        description = description,
        tags = listOf("Cloned"),
        metadata = emptyMap(),
        isFavorite = true,
        lastUsedAt = createdAt,
        rawJson = "{}",
        isCustomClone = true,
        referenceAudioPath = referenceAudioPath
    )

    private fun jsonToStringMap(raw: String): Map<String, String> = runCatching {
        val obj = JSONObject(raw)
        val map = linkedMapOf<String, String>()
        obj.keys().forEach { k -> map[k] = obj.optString(k) }
        map
    }.getOrDefault(emptyMap())

    private fun jsonToStringList(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    private fun encodeParamSpecs(specs: List<ModelParamSpec>): String = JSONArray().apply {
        specs.forEach { s ->
            put(JSONObject().apply {
                put("key", s.key)
                put("label", s.label)
                put("controlType", s.controlType.name)
                put("min", s.min.toDouble())
                put("max", s.max.toDouble())
                put("step", s.step.toDouble())
                put("defaultValue", s.defaultValue)
                put("options", JSONArray(s.options))
                s.description?.let { put("description", it) }
            })
        }
    }.toString()

    private fun decodeParamSpecs(raw: String): List<ModelParamSpec> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            ModelParamSpec(
                key = obj.getString("key"),
                label = obj.optString("label", obj.getString("key")),
                controlType = runCatching { ParamControlType.valueOf(obj.optString("controlType")) }
                    .getOrDefault(ParamControlType.TEXT),
                min = obj.optDouble("min", 0.0).toFloat(),
                max = obj.optDouble("max", 1.0).toFloat(),
                step = obj.optDouble("step", 0.05).toFloat(),
                defaultValue = obj.optString("defaultValue", ""),
                options = jsonToStringList(obj.optJSONArray("options")?.toString() ?: "[]"),
                description = obj.optString("description").ifBlank { null }
            )
        }
    }.getOrDefault(emptyList())
}
