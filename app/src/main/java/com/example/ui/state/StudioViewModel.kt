package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.db.AudioChunkEntity
import com.example.data.local.db.GenerationJobEntity
import com.example.data.local.db.ProjectEntity
import com.example.data.local.db.PronunciationRuleEntity
import com.example.data.local.db.SavedPresetEntity
import com.example.data.local.db.ScriptTemplateEntity
import com.example.data.local.PreferencesStore
import com.example.data.repository.VoxMakerRepository
import com.example.domain.model.AudioPlaybackState
import com.example.domain.model.EnhancerConfig
import com.example.domain.model.GatewayConfig
import com.example.domain.model.ModelInfo
import com.example.domain.model.ModelType
import com.example.domain.model.ProviderInfo
import com.example.domain.model.ScriptTools
import com.example.domain.model.SpeakerAssignment
import com.example.domain.model.TtsGenerationParams
import com.example.domain.model.VoiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class StudioUiState(
    val projectId: String? = null,
    val projectTitle: String = "Untitled Script",
    val originalScript: String = "",
    val enhancedScript: String = "",
    val useEnhancedScript: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val canUndoEnhancement: Boolean = false,
    val selectedProviderId: String = "",
    val selectedModelId: String = "",
    val selectedVoiceId: String = "",
    val ttsParams: TtsGenerationParams = TtsGenerationParams(),
    val enhancerConfig: EnhancerConfig = EnhancerConfig(),
    val multiSpeakerMode: Boolean = false,
    val speakerAssignments: List<SpeakerAssignment> = emptyList(),
    val isEnhancing: Boolean = false,
    val isGeneratingScript: Boolean = false,
    val isTextTransforming: Boolean = false,
    val showEnhancerCompare: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val activeScript: String
        get() = if (useEnhancedScript && enhancedScript.isNotBlank()) enhancedScript else originalScript

    val charCount: Int get() = ScriptTools.countCharacters(activeScript)
    val wordCount: Int get() = ScriptTools.countWords(activeScript)
    val estimatedDurationMs: Long
        get() = ScriptTools.estimateSpeechDurationMs(activeScript, ttsParams.speed ?: 1.0f)
}

class StudioViewModel(private val repository: VoxMakerRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private var previousEnhancedBackup: String? = null

    val gatewayConfig: StateFlow<GatewayConfig> = repository.gatewayConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GatewayConfig())

    val providers: StateFlow<List<ProviderInfo>> = repository.providers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val models: StateFlow<List<ModelInfo>> = repository.models
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ttsModels: StateFlow<List<ModelInfo>> = models.combine(MutableStateFlow(Unit)) { list, _ ->
        list.filter { it.type == ModelType.TTS || it.type == ModelType.UNKNOWN }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val textModels: StateFlow<List<ModelInfo>> = models.combine(MutableStateFlow(Unit)) { list, _ ->
        list.filter { it.type == ModelType.TEXT || it.type == ModelType.UNKNOWN }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voices: StateFlow<List<VoiceInfo>> = repository.voices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presets: StateFlow<List<SavedPresetEntity>> = repository.presets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pronunciationRules: StateFlow<List<PronunciationRuleEntity>> = repository.pronunciationRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<ScriptTemplateEntity>> = repository.templates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val generationJobs: StateFlow<List<GenerationJobEntity>> = repository.generationJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allChunks: StateFlow<List<AudioChunkEntity>> = repository.allChunks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState: StateFlow<AudioPlaybackState> = repository.playbackState

    init {
        viewModelScope.launch {
            val defaults = repository.appDefaults.first()
            _uiState.update { state ->
                state.copy(
                    selectedProviderId = state.selectedProviderId.ifBlank { defaults.defaultProviderId },
                    selectedModelId = state.selectedModelId.ifBlank { defaults.defaultTtsModelId },
                    selectedVoiceId = state.selectedVoiceId.ifBlank { defaults.defaultVoiceId },
                    ttsParams = defaults.lastTtsParams.copy(
                        outputFormat = defaults.lastTtsParams.outputFormat.ifBlank { defaults.defaultAudioFormat }
                    ),
                    enhancerConfig = state.enhancerConfig.copy(
                        modelId = defaults.defaultEnhancerModelId,
                        customInstructions = defaults.defaultEnhancerInstruction
                    )
                )
            }
        }
        // Auto-select valid first provider/model/voice if discovered and none selected yet
        viewModelScope.launch {
            combine(providers, ttsModels, textModels, voices) { pList, mList, tList, vList ->
                Tuple4(pList, mList, tList, vList)
            }.collect { (pList, mList, tList, vList) ->
                _uiState.update { s ->
                    val validProvider = s.selectedProviderId.takeIf { id -> pList.any { it.id == id } }
                        ?: pList.firstOrNull()?.id.orEmpty()
                    val matchingModels = mList.filter { validProvider.isBlank() || it.providerId == validProvider || it.providerId == "default" }
                    val validModel = s.selectedModelId.takeIf { id -> matchingModels.any { it.id == id } }
                        ?: matchingModels.firstOrNull()?.id
                        ?: mList.firstOrNull()?.id.orEmpty()
                    val matchingVoices = vList.filter { validProvider.isBlank() || it.providerId == validProvider || it.providerId == "default" }
                    val validVoice = s.selectedVoiceId.takeIf { id -> vList.any { it.id == id } }
                        ?: matchingVoices.firstOrNull()?.id
                        ?: vList.firstOrNull()?.id.orEmpty()
                    val validTextModel = s.enhancerConfig.modelId.takeIf { id -> tList.any { it.id == id } }
                        ?: tList.firstOrNull()?.id.orEmpty()

                    s.copy(
                        selectedProviderId = validProvider,
                        selectedModelId = validModel,
                        selectedVoiceId = validVoice,
                        enhancerConfig = s.enhancerConfig.copy(modelId = validTextModel)
                    )
                }
            }
        }
    }

    fun updateActiveScript(newText: String, pushHistory: Boolean = true) {
        val current = _uiState.value.activeScript
        if (newText == current) return
        if (pushHistory) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        _uiState.update { state ->
            if (state.useEnhancedScript) {
                state.copy(
                    enhancedScript = newText,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            } else {
                state.copy(
                    originalScript = newText,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            }
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.activeScript)
        applyDirectScriptChange(prev)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.activeScript)
        applyDirectScriptChange(next)
    }

    private fun applyDirectScriptChange(text: String) {
        _uiState.update { state ->
            if (state.useEnhancedScript) {
                state.copy(enhancedScript = text, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
            } else {
                state.copy(originalScript = text, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
            }
        }
    }

    fun clearScript() {
        updateActiveScript("")
    }

    fun pasteScript(text: String) {
        updateActiveScript(text)
    }

    fun autoFormatScript() {
        updateActiveScript(ScriptTools.autoFormatParagraphs(_uiState.value.activeScript))
        showFeedback("Formatted script paragraphs.")
    }

    fun separateParagraphs() {
        updateActiveScript(ScriptTools.separateParagraphs(_uiState.value.activeScript))
        showFeedback("Separated paragraphs cleanly.")
    }

    fun insertExpressionTag(tag: String, cursorPosition: Int? = null) {
        val current = _uiState.value.activeScript
        val pos = (cursorPosition ?: current.length).coerceIn(0, current.length)
        val prefix = if (pos > 0 && !current[pos - 1].isWhitespace()) " " else ""
        val suffix = if (pos < current.length && !current[pos].isWhitespace()) " " else " "
        val updated = current.substring(0, pos) + prefix + tag + suffix + current.substring(pos)
        updateActiveScript(updated)
    }

    fun findAndReplace(find: String, replace: String, ignoreCase: Boolean) {
        if (find.isEmpty()) return
        val updated = ScriptTools.findAndReplace(_uiState.value.activeScript, find, replace, ignoreCase)
        updateActiveScript(updated)
        showFeedback("Replaced occurrences of \"$find\".")
    }

    fun switchScriptMode(useEnhanced: Boolean) {
        undoStack.clear()
        redoStack.clear()
        _uiState.update {
            it.copy(
                useEnhancedScript = useEnhanced,
                canUndo = false,
                canRedo = false
            )
        }
    }

    fun replaceOriginalWithEnhanced() {
        val enh = _uiState.value.enhancedScript
        if (enh.isBlank()) return
        undoStack.addLast(_uiState.value.originalScript)
        redoStack.clear()
        _uiState.update {
            it.copy(
                originalScript = enh,
                useEnhancedScript = false,
                showEnhancerCompare = false,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                feedbackMessage = "Original script replaced with enhanced version."
            )
        }
    }

    fun undoEnhancement() {
        val backup = previousEnhancedBackup ?: ""
        _uiState.update {
            it.copy(
                enhancedScript = backup,
                useEnhancedScript = backup.isNotBlank(),
                canUndoEnhancement = false,
                showEnhancerCompare = false,
                feedbackMessage = "Reverted last AI enhancement."
            )
        }
        previousEnhancedBackup = null
    }

    fun dismissEnhancerCompare() {
        _uiState.update { it.copy(showEnhancerCompare = false) }
    }

    fun updateEnhancerConfig(transform: (EnhancerConfig) -> EnhancerConfig) {
        _uiState.update { it.copy(enhancerConfig = transform(it.enhancerConfig)) }
    }

    fun runAiEnhancer() {
        val source = _uiState.value.originalScript.ifBlank { _uiState.value.activeScript }
        if (source.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter or paste a script before running AI Enhance.") }
            return
        }
        val cfg = _uiState.value.enhancerConfig
        if (cfg.modelId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Select a Text AI model (sync models in Settings first).") }
            return
        }
        val modelObj = textModels.value.firstOrNull { it.id == cfg.modelId }
        _uiState.update { it.copy(isEnhancing = true, errorMessage = null) }
        viewModelScope.launch {
            val result = repository.enhanceScript(source, cfg, modelObj)
            result.fold(
                onSuccess = { enhanced ->
                    previousEnhancedBackup = _uiState.value.enhancedScript
                    _uiState.update {
                        it.copy(
                            isEnhancing = false,
                            enhancedScript = enhanced.trim(),
                            useEnhancedScript = true,
                            canUndoEnhancement = true,
                            showEnhancerCompare = true,
                            feedbackMessage = "Script enhanced with expressive cues."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isEnhancing = false,
                            errorMessage = err.message ?: "AI enhancement failed."
                        )
                    }
                }
            )
        }
    }

    fun translateActiveScript(targetLanguage: String) {
        val source = _uiState.value.activeScript
        val modelId = _uiState.value.enhancerConfig.modelId
        if (source.isBlank() || modelId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Ensure a script and Text AI model are selected.") }
            return
        }
        val modelObj = textModels.value.firstOrNull { it.id == modelId }
        _uiState.update { it.copy(isTextTransforming = true, errorMessage = null) }
        viewModelScope.launch {
            repository.translateScript(source, targetLanguage, modelId, modelObj).fold(
                onSuccess = { translated ->
                    updateActiveScript(translated.trim())
                    _uiState.update { it.copy(isTextTransforming = false, feedbackMessage = "Translated script to $targetLanguage.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isTextTransforming = false, errorMessage = err.message ?: "Translation failed.") }
                }
            )
        }
    }

    fun correctActiveScript() {
        val source = _uiState.value.activeScript
        val modelId = _uiState.value.enhancerConfig.modelId
        if (source.isBlank() || modelId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Ensure a script and Text AI model are selected.") }
            return
        }
        val modelObj = textModels.value.firstOrNull { it.id == modelId }
        _uiState.update { it.copy(isTextTransforming = true, errorMessage = null) }
        viewModelScope.launch {
            repository.correctScript(source, modelId, modelObj).fold(
                onSuccess = { corrected ->
                    updateActiveScript(corrected.trim())
                    _uiState.update { it.copy(isTextTransforming = false, feedbackMessage = "Text correction applied.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isTextTransforming = false, errorMessage = err.message ?: "Text correction failed.") }
                }
            )
        }
    }

    fun generateScriptFromTopic(
        topic: String,
        style: String = "",
        multiSpeaker: Boolean = false,
        onComplete: () -> Unit = {}
    ) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter a topic or prompt for AI to write.") }
            return
        }
        val modelId = _uiState.value.enhancerConfig.modelId
        if (modelId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Select a Text AI model first.") }
            return
        }
        val modelObj = textModels.value.firstOrNull { it.id == modelId }
        _uiState.update { it.copy(isGeneratingScript = true, errorMessage = null) }
        viewModelScope.launch {
            repository.generateScriptFromTopic(cleanTopic, style, multiSpeaker, modelId, modelObj).fold(
                onSuccess = { generated ->
                    val cleanScript = generated.trim()
                    updateActiveScript(cleanScript)
                    val detected = if (multiSpeaker) ScriptTools.extractSpeakers(cleanScript) else emptyList()
                    _uiState.update {
                        it.copy(
                            isGeneratingScript = false,
                            useEnhancedScript = false,
                            multiSpeakerMode = multiSpeaker || detected.isNotEmpty(),
                            projectTitle = cleanTopic.take(36),
                            feedbackMessage = "AI script generated."
                        )
                    }
                    if (detected.isNotEmpty()) detectSpeakersFromScript()
                    onComplete()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingScript = false,
                            errorMessage = err.message ?: "AI script generation failed."
                        )
                    }
                }
            )
        }
    }

    fun selectProvider(providerId: String) {
        val firstModel = ttsModels.value.firstOrNull { it.providerId == providerId || it.providerId == "default" }
        val firstVoice = voices.value.firstOrNull { it.providerId == providerId || it.providerId == "default" }
        _uiState.update {
            it.copy(
                selectedProviderId = providerId,
                selectedModelId = firstModel?.id ?: it.selectedModelId,
                selectedVoiceId = firstVoice?.id ?: it.selectedVoiceId
            )
        }
    }

    fun selectModel(modelId: String) {
        _uiState.update { it.copy(selectedModelId = modelId) }
    }

    fun selectVoice(voice: VoiceInfo) {
        _uiState.update {
            it.copy(
                selectedVoiceId = voice.id,
                selectedProviderId = voice.providerId.ifBlank { it.selectedProviderId },
                selectedModelId = voice.modelId?.takeIf { m -> m.isNotBlank() } ?: it.selectedModelId
            )
        }
    }

    fun updateTtsParams(transform: (TtsGenerationParams) -> TtsGenerationParams) {
        _uiState.update { it.copy(ttsParams = transform(it.ttsParams)) }
    }

    fun saveTtsPreset(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.savePreset(
                SavedPresetEntity(
                    id = UUID.randomUUID().toString(),
                    type = "TTS_PARAMS",
                    name = name.trim(),
                    payloadJson = PreferencesStore.encodeTtsParams(_uiState.value.ttsParams)
                )
            )
            showFeedback("Saved TTS preset \"$name\".")
        }
    }

    fun applyTtsPreset(preset: SavedPresetEntity) {
        val params = PreferencesStore.decodeTtsParams(preset.payloadJson)
        _uiState.update { it.copy(ttsParams = params, feedbackMessage = "Loaded preset \"${preset.name}\".") }
    }

    fun saveEnhancerInstructionPreset(name: String, instruction: String) {
        if (name.isBlank() || instruction.isBlank()) return
        viewModelScope.launch {
            repository.savePreset(
                SavedPresetEntity(
                    id = UUID.randomUUID().toString(),
                    type = "ENHANCER_INSTRUCTION",
                    name = name.trim(),
                    payloadJson = instruction.trim()
                )
            )
            showFeedback("Saved instruction preset \"$name\".")
        }
    }

    fun saveCustomExpressionPreset(name: String, tag: String) {
        if (tag.isBlank()) return
        val formattedTag = if (tag.startsWith("[") && tag.endsWith("]")) tag else "[$tag]"
        viewModelScope.launch {
            repository.savePreset(
                SavedPresetEntity(
                    id = UUID.randomUUID().toString(),
                    type = "EXPRESSION_TAG",
                    name = name.ifBlank { formattedTag },
                    payloadJson = formattedTag
                )
            )
            showFeedback("Saved custom expression $formattedTag.")
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch { repository.deletePreset(id) }
    }

    fun setMultiSpeakerMode(enabled: Boolean) {
        _uiState.update { it.copy(multiSpeakerMode = enabled) }
        if (enabled) detectSpeakersFromScript()
    }

    fun detectSpeakersFromScript() {
        val detected = ScriptTools.extractSpeakers(_uiState.value.activeScript)
        val existing = _uiState.value.speakerAssignments.associateBy { it.speakerName }
        val fallbackVoice = voices.value.firstOrNull { it.id == _uiState.value.selectedVoiceId } ?: voices.value.firstOrNull()
        val updated = detected.map { speaker ->
            existing[speaker] ?: SpeakerAssignment(
                speakerName = speaker,
                voiceId = fallbackVoice?.id.orEmpty(),
                voiceName = fallbackVoice?.name ?: "Default Voice",
                providerId = fallbackVoice?.providerId ?: _uiState.value.selectedProviderId
            )
        }
        _uiState.update { it.copy(speakerAssignments = updated) }
    }

    fun assignSpeakerVoice(speakerName: String, voice: VoiceInfo) {
        _uiState.update { state ->
            val updated = state.speakerAssignments.map {
                if (it.speakerName == speakerName) {
                    it.copy(voiceId = voice.id, voiceName = voice.name, providerId = voice.providerId)
                } else it
            }
            state.copy(speakerAssignments = updated)
        }
    }

    fun saveCurrentProject(title: String) {
        val state = _uiState.value
        val id = state.projectId ?: UUID.randomUUID().toString()
        val cleanTitle = title.trim().ifBlank { "Untitled Script" }
        val speakersArr = JSONArray().apply {
            state.speakerAssignments.forEach { a ->
                put(JSONObject().apply {
                    put("speakerName", a.speakerName)
                    put("voiceId", a.voiceId)
                    put("voiceName", a.voiceName)
                    put("providerId", a.providerId)
                })
            }
        }.toString()
        viewModelScope.launch {
            repository.saveProject(
                ProjectEntity(
                    id = id,
                    title = cleanTitle,
                    originalScript = state.originalScript,
                    enhancedScript = state.enhancedScript,
                    useEnhancedScript = state.useEnhancedScript,
                    speakerAssignmentsJson = speakersArr,
                    selectedProviderId = state.selectedProviderId,
                    selectedModelId = state.selectedModelId,
                    selectedVoiceId = state.selectedVoiceId
                )
            )
            _uiState.update {
                it.copy(
                    projectId = id,
                    projectTitle = cleanTitle,
                    feedbackMessage = "Project \"$cleanTitle\" saved locally."
                )
            }
        }
    }

    fun openProject(project: ProjectEntity) {
        undoStack.clear()
        redoStack.clear()
        val speakers = runCatching {
            val arr = JSONArray(project.speakerAssignmentsJson)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                SpeakerAssignment(
                    speakerName = obj.getString("speakerName"),
                    voiceId = obj.optString("voiceId"),
                    voiceName = obj.optString("voiceName"),
                    providerId = obj.optString("providerId")
                )
            }
        }.getOrDefault(emptyList())

        _uiState.update {
            it.copy(
                projectId = project.id,
                projectTitle = project.title,
                originalScript = project.originalScript,
                enhancedScript = project.enhancedScript,
                useEnhancedScript = project.useEnhancedScript,
                speakerAssignments = speakers,
                multiSpeakerMode = speakers.isNotEmpty(),
                selectedProviderId = project.selectedProviderId.ifBlank { it.selectedProviderId },
                selectedModelId = project.selectedModelId.ifBlank { it.selectedModelId },
                selectedVoiceId = project.selectedVoiceId.ifBlank { it.selectedVoiceId },
                canUndo = false,
                canRedo = false,
                feedbackMessage = "Loaded project \"${project.title}\"."
            )
        }
    }

    fun applyTemplate(template: ScriptTemplateEntity) {
        updateActiveScript(template.content)
        _uiState.update { it.copy(projectTitle = template.title, feedbackMessage = "Applied template \"${template.title}\".") }
    }

    fun upsertPronunciationRule(word: String, replacement: String) {
        if (word.isBlank()) return
        viewModelScope.launch {
            repository.upsertPronunciationRule(
                PronunciationRuleEntity(
                    id = UUID.randomUUID().toString(),
                    word = word.trim(),
                    replacement = replacement.trim()
                )
            )
        }
    }

    fun togglePronunciationRule(rule: PronunciationRuleEntity) {
        viewModelScope.launch {
            repository.upsertPronunciationRule(rule.copy(isEnabled = !rule.isEnabled))
        }
    }

    fun deletePronunciationRule(id: String) {
        viewModelScope.launch { repository.deletePronunciationRule(id) }
    }

    fun generateTts() {
        val state = _uiState.value
        val script = state.activeScript
        if (script.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter or paste a script first.") }
            return
        }
        val voice = voices.value.firstOrNull { it.id == state.selectedVoiceId }
        if (voice == null) {
            _uiState.update { it.copy(errorMessage = "Select a voice first (sync voices in Settings).") }
            return
        }
        val model = ttsModels.value.firstOrNull { it.id == state.selectedModelId }
        viewModelScope.launch {
            repository.startTtsGenerationJob(
                title = state.projectTitle,
                script = script,
                providerId = state.selectedProviderId.ifBlank { voice.providerId },
                modelInfo = model,
                primaryVoice = voice,
                ttsParams = state.ttsParams,
                multiSpeakerMode = state.multiSpeakerMode,
                speakerAssignments = state.speakerAssignments,
                projectId = state.projectId,
                autoPlayOnComplete = true
            ).fold(
                onSuccess = {
                    showFeedback("TTS generation queued & started.")
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Unable to start TTS generation.") }
                }
            )
        }
    }

    fun cancelJob(jobId: String) = repository.cancelJob(jobId)
    fun retryJob(jobId: String) {
        val job = generationJobs.value.firstOrNull { it.id == jobId }
        val model = ttsModels.value.firstOrNull { it.id == job?.modelId }
        repository.retryJob(jobId, model)
    }

    fun regenerateChunk(chunkId: String) {
        val chunk = allChunks.value.firstOrNull { it.id == chunkId }
        val job = generationJobs.value.firstOrNull { it.id == chunk?.jobId }
        val model = ttsModels.value.firstOrNull { it.id == job?.modelId }
        repository.regenerateSingleChunk(chunkId, model)
    }

    fun playJob(jobId: String, startChunkIndex: Int = 0) {
        viewModelScope.launch { repository.playJob(jobId, startChunkIndex) }
    }

    fun previewVoice(voice: VoiceInfo) {
        if (playbackState.value.previewVoiceId == voice.id && playbackState.value.isPlaying) {
            repository.audioPlayer.stop()
            return
        }
        val fallbackModel = ttsModels.value.firstOrNull {
            it.id == voice.modelId || it.providerId == voice.providerId
        }
        viewModelScope.launch {
            repository.previewVoice(voice, fallbackModel).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Preview failed") }
            }
        }
    }

    fun togglePlayPause() = repository.audioPlayer.togglePlayPause()
    fun stopPlayback() = repository.audioPlayer.stop()
    fun seekTo(posMs: Long) = repository.audioPlayer.seekTo(posMs)
    fun jumpToChunk(index: Int) = repository.audioPlayer.jumpToChunk(index)
    fun setPlaybackSpeed(speed: Float) = repository.audioPlayer.setPlaybackSpeed(speed)
    fun setVolume(volume: Float) = repository.audioPlayer.setVolume(volume)
    fun setLoopPointA() = repository.audioPlayer.setLoopPointA()
    fun setLoopPointB() = repository.audioPlayer.setLoopPointB()
    fun clearLoop() = repository.audioPlayer.clearLoop()

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    private fun showFeedback(msg: String) {
        _uiState.update { it.copy(feedbackMessage = msg, errorMessage = null) }
    }
}

private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
