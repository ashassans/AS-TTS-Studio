package com.example.domain.model

enum class ThemeMode {
    DARK, LIGHT, SYSTEM
}

enum class ModelType {
    TTS, TEXT, UNKNOWN
}

enum class ExpressionIntensity(val label: String, val guidance: String) {
    SUBTLE("Subtle", "Add light, natural emotional cues and gentle pauses only where clearly helpful."),
    BALANCED("Balanced", "Add natural emotional expressions and pauses for clear, engaging delivery."),
    EXPRESSIVE("Expressive", "Use vivid emotional tags, pacing cues, and expressive inflection markers across lines."),
    DRAMATIC("Dramatic", "Apply rich theatrical voice direction, intense emotional cues, and dramatic pauses.")
}

data class FieldMappingConfig(
    val listRootKeys: String = "data,items,providers,models,voices,results",
    val idKeys: String = "id,voice_id,model_id,provider_id,slug,key",
    val nameKeys: String = "name,display_name,title,label,id",
    val providerKeys: String = "provider,provider_id,vendor,engine,source",
    val modelKeys: String = "model,model_id,models",
    val languageKeys: String = "language,lang,locale,languages",
    val genderKeys: String = "gender,sex",
    val previewUrlKeys: String = "preview_url,sample_url,preview,audio_url",
    val modelTypeKeys: String = "type,modality,task,capabilities",
    val supportedParamsKeys: String = "supported_parameters,parameters,params,capabilities,settings",
    val textResponseKeys: String = "text,output,content,enhanced_script,result,response,choices.0.message.content,choices.0.text",
    val audioResponseKeys: String = "audio,audio_base64,audio_content,data,audio_url,url"
)

data class GatewayConfig(
    val baseUrl: String = "",
    val authHeaderName: String = "x-api-key",
    val authHeaderPrefix: String = "",
    val providersEndpoint: String = "/providers",
    val modelsEndpoint: String = "/models",
    val voicesEndpoint: String = "/voices",
    val ttsEndpoint: String = "/tts",
    val textEndpoint: String = "/text",
    val ttsTextField: String = "text",
    val ttsModelField: String = "model",
    val ttsProviderField: String = "provider",
    val ttsVoiceField: String = "voice",
    val textPromptField: String = "prompt",
    val textSystemField: String = "system_prompt",
    val textModelField: String = "model",
    val timeoutSeconds: Int = 60,
    val maxRetries: Int = 2,
    val autoChunkEnabled: Boolean = true,
    val maxChunkChars: Int = 450,
    val defaultAudioFormat: String = "mp3",
    val fieldMapping: FieldMappingConfig = FieldMappingConfig()
) {
    val isConfigured: Boolean
        get() = baseUrl.trim().startsWith("http://") || baseUrl.trim().startsWith("https://")
}

data class ProviderInfo(
    val id: String,
    val name: String,
    val description: String? = null,
    val status: String? = null,
    val metadata: Map<String, String> = emptyMap(),
    val rawJson: String = "{}"
)

enum class ParamControlType {
    SLIDER, NUMBER, TEXT, BOOLEAN, SELECT
}

data class ModelParamSpec(
    val key: String,
    val label: String,
    val controlType: ParamControlType,
    val min: Float = 0f,
    val max: Float = 1f,
    val step: Float = 0.05f,
    val defaultValue: String = "",
    val options: List<String> = emptyList(),
    val description: String? = null
)

data class ModelInfo(
    val id: String,
    val providerId: String,
    val name: String,
    val type: ModelType,
    val description: String? = null,
    val supportedParams: List<ModelParamSpec> = emptyList(),
    val outputFormats: List<String> = emptyList(),
    val metadata: Map<String, String> = emptyMap(),
    val rawJson: String = "{}"
)

data class VoiceInfo(
    val id: String,
    val providerId: String,
    val modelId: String? = null,
    val name: String,
    val language: String? = null,
    val gender: String? = null,
    val previewUrl: String? = null,
    val description: String? = null,
    val tags: List<String> = emptyList(),
    val metadata: Map<String, String> = emptyMap(),
    val isFavorite: Boolean = false,
    val lastUsedAt: Long? = null,
    val rawJson: String = "{}",
    val isCustomClone: Boolean = false,
    val referenceAudioPath: String? = null
)

data class TtsGenerationParams(
    val language: String = "",
    val speed: Float? = null,
    val pitch: Float? = null,
    val stability: Float? = null,
    val similarity: Float? = null,
    val style: Float? = null,
    val emotion: String = "",
    val speaker: String = "",
    val outputFormat: String = "mp3",
    val sampleRate: String = "",
    val streamingMode: Boolean = false,
    val ssmlEnabled: Boolean = false,
    val dynamicValues: Map<String, String> = emptyMap(),
    val customJson: String = ""
)

data class EnhancerConfig(
    val modelId: String = "",
    val customInstructions: String = DefaultStudioContent.DEFAULT_ENHANCER_INSTRUCTION,
    val systemPrompt: String = DefaultStudioContent.DEFAULT_SYSTEM_PROMPT,
    val intensity: ExpressionIntensity = ExpressionIntensity.BALANCED,
    val autoEmotionDetection: Boolean = true,
    val dialogueWise: Boolean = true,
    val characterWise: Boolean = false,
    val preserveOriginalMeaning: Boolean = true,
    val preserveOriginalLanguage: Boolean = true,
    val temperature: Float = 0.4f,
    val maxOutputTokens: Int = 2048
)

data class SpeakerAssignment(
    val speakerName: String,
    val voiceId: String,
    val voiceName: String,
    val providerId: String
)

data class ScriptChunk(
    val index: Int,
    val text: String,
    val speakerTag: String? = null
)

enum class JobStatus {
    QUEUED, GENERATING, COMPLETED, FAILED, CANCELLED
}

data class ApiDebugLogEntry(
    val id: Long,
    val timestamp: Long,
    val method: String,
    val url: String,
    val requestHeaders: Map<String, String>,
    val requestBody: String?,
    val statusCode: Int?,
    val responseHeaders: Map<String, String>,
    val responseBody: String?,
    val durationMs: Long,
    val errorMessage: String? = null
)

data class GatewayDiscoverySnapshot(
    val providers: List<ProviderInfo>,
    val models: List<ModelInfo>,
    val voices: List<VoiceInfo>
)

data class GatewayConnectionResult(
    val success: Boolean,
    val message: String,
    val providersCount: Int = 0,
    val modelsCount: Int = 0,
    val voicesCount: Int = 0,
    val latencyMs: Long = 0
)

data class AudioPlaybackState(
    val activeJobId: String? = null,
    val activeTitle: String = "",
    val activeVoiceName: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val currentPositionMs: Long = 0L,
    val chunkDurationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 1.0f,
    val waveformPeaks: List<Float> = emptyList(),
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val isPreviewPlaying: Boolean = false,
    val previewVoiceId: String? = null,
    val errorMessage: String? = null
)

data class BackupSummary(
    val exportedAt: Long,
    val projectsCount: Int,
    val presetsCount: Int,
    val dictionaryCount: Int,
    val templatesCount: Int
)
