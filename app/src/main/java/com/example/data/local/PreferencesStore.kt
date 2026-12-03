package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.domain.model.DefaultStudioContent
import com.example.domain.model.FieldMappingConfig
import com.example.domain.model.GatewayConfig
import com.example.domain.model.ThemeMode
import com.example.domain.model.TtsGenerationParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.voxDataStore: DataStore<Preferences> by preferencesDataStore(name = "voxmaker_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GATEWAY_BASE_URL = stringPreferencesKey("gateway_base_url")
        val AUTH_HEADER_NAME = stringPreferencesKey("auth_header_name")
        val AUTH_HEADER_PREFIX = stringPreferencesKey("auth_header_prefix")
        val PROVIDERS_ENDPOINT = stringPreferencesKey("providers_endpoint")
        val MODELS_ENDPOINT = stringPreferencesKey("models_endpoint")
        val VOICES_ENDPOINT = stringPreferencesKey("voices_endpoint")
        val TTS_ENDPOINT = stringPreferencesKey("tts_endpoint")
        val TEXT_ENDPOINT = stringPreferencesKey("text_endpoint")
        val TTS_TEXT_FIELD = stringPreferencesKey("tts_text_field")
        val TTS_MODEL_FIELD = stringPreferencesKey("tts_model_field")
        val TTS_PROVIDER_FIELD = stringPreferencesKey("tts_provider_field")
        val TTS_VOICE_FIELD = stringPreferencesKey("tts_voice_field")
        val TEXT_PROMPT_FIELD = stringPreferencesKey("text_prompt_field")
        val TEXT_SYSTEM_FIELD = stringPreferencesKey("text_system_field")
        val TEXT_MODEL_FIELD = stringPreferencesKey("text_model_field")
        val TIMEOUT_SECONDS = intPreferencesKey("timeout_seconds")
        val MAX_RETRIES = intPreferencesKey("max_retries")
        val AUTO_CHUNK_ENABLED = booleanPreferencesKey("auto_chunk_enabled")
        val MAX_CHUNK_CHARS = intPreferencesKey("max_chunk_chars")
        val DEFAULT_AUDIO_FORMAT = stringPreferencesKey("default_audio_format")
        val FIELD_MAPPING_JSON = stringPreferencesKey("field_mapping_json")

        val DEFAULT_PROVIDER_ID = stringPreferencesKey("default_provider_id")
        val DEFAULT_TTS_MODEL_ID = stringPreferencesKey("default_tts_model_id")
        val DEFAULT_VOICE_ID = stringPreferencesKey("default_voice_id")
        val DEFAULT_ENHANCER_MODEL_ID = stringPreferencesKey("default_enhancer_model_id")
        val DEFAULT_ENHANCER_INSTRUCTION = stringPreferencesKey("default_enhancer_instruction")
        val LAST_TTS_PARAMS_JSON = stringPreferencesKey("last_tts_params_json")
        val RECENT_PROVIDERS_JSON = stringPreferencesKey("recent_providers_json")
        val RECENT_MODELS_JSON = stringPreferencesKey("recent_models_json")
        val LAST_SYNC_TIMESTAMP = stringPreferencesKey("last_sync_timestamp")
    }

    val themeMode: Flow<ThemeMode> = context.voxDataStore.data.map { prefs ->
        runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name)
        }.getOrDefault(ThemeMode.LIGHT)
    }

    private fun envGatewayDefaults(): GatewayConfig {
        val rawUrl = BuildConfig.GATEWAY_BASE_URL.trim().trimEnd('/')
        val resolvedUrl = if (rawUrl.equals("MY_GATEWAY_BASE_URL", ignoreCase = true)) "" else rawUrl
        val rawPrefix = BuildConfig.GATEWAY_AUTH_PREFIX.trim()
        val resolvedPrefix = if (rawPrefix.equals("NONE", ignoreCase = true)) "" else rawPrefix
        return GatewayConfig(
            baseUrl = resolvedUrl,
            authHeaderName = BuildConfig.GATEWAY_AUTH_HEADER.ifBlank { "x-api-key" },
            authHeaderPrefix = resolvedPrefix,
        providersEndpoint = BuildConfig.GATEWAY_PROVIDERS_ENDPOINT.ifBlank { "/providers" },
        modelsEndpoint = BuildConfig.GATEWAY_MODELS_ENDPOINT.ifBlank { "/models" },
        voicesEndpoint = BuildConfig.GATEWAY_VOICES_ENDPOINT.ifBlank { "/voices" },
        ttsEndpoint = BuildConfig.GATEWAY_TTS_ENDPOINT.ifBlank { "/tts" },
        textEndpoint = BuildConfig.GATEWAY_TEXT_ENDPOINT.ifBlank { "/text" },
        ttsTextField = BuildConfig.GATEWAY_TTS_TEXT_FIELD.ifBlank { "text" },
        ttsModelField = BuildConfig.GATEWAY_TTS_MODEL_FIELD.ifBlank { "model" },
        ttsProviderField = BuildConfig.GATEWAY_TTS_PROVIDER_FIELD.ifBlank { "provider" },
        ttsVoiceField = BuildConfig.GATEWAY_TTS_VOICE_FIELD.ifBlank { "voice" },
        textPromptField = BuildConfig.GATEWAY_TEXT_PROMPT_FIELD.ifBlank { "prompt" },
        textSystemField = BuildConfig.GATEWAY_TEXT_SYSTEM_FIELD.ifBlank { "system_prompt" },
        textModelField = BuildConfig.GATEWAY_TEXT_MODEL_FIELD.ifBlank { "model" }
        )
    }

    val gatewayConfig: Flow<GatewayConfig> = context.voxDataStore.data.map { prefs ->
        val defaultCfg = envGatewayDefaults()
        GatewayConfig(
            baseUrl = (prefs[Keys.GATEWAY_BASE_URL]?.takeIf { it.isNotBlank() } ?: defaultCfg.baseUrl),
            authHeaderName = prefs[Keys.AUTH_HEADER_NAME]?.takeIf { it.isNotBlank() } ?: defaultCfg.authHeaderName,
            authHeaderPrefix = prefs[Keys.AUTH_HEADER_PREFIX] ?: defaultCfg.authHeaderPrefix,
            providersEndpoint = prefs[Keys.PROVIDERS_ENDPOINT]?.takeIf { it.isNotBlank() } ?: defaultCfg.providersEndpoint,
            modelsEndpoint = prefs[Keys.MODELS_ENDPOINT]?.takeIf { it.isNotBlank() } ?: defaultCfg.modelsEndpoint,
            voicesEndpoint = prefs[Keys.VOICES_ENDPOINT]?.takeIf { it.isNotBlank() } ?: defaultCfg.voicesEndpoint,
            ttsEndpoint = prefs[Keys.TTS_ENDPOINT]?.takeIf { it.isNotBlank() } ?: defaultCfg.ttsEndpoint,
            textEndpoint = prefs[Keys.TEXT_ENDPOINT]?.takeIf { it.isNotBlank() } ?: defaultCfg.textEndpoint,
            ttsTextField = prefs[Keys.TTS_TEXT_FIELD]?.takeIf { it.isNotBlank() } ?: defaultCfg.ttsTextField,
            ttsModelField = prefs[Keys.TTS_MODEL_FIELD]?.takeIf { it.isNotBlank() } ?: defaultCfg.ttsModelField,
            ttsProviderField = prefs[Keys.TTS_PROVIDER_FIELD]?.takeIf { it.isNotBlank() } ?: defaultCfg.ttsProviderField,
            ttsVoiceField = prefs[Keys.TTS_VOICE_FIELD]?.takeIf { it.isNotBlank() } ?: defaultCfg.ttsVoiceField,
            textPromptField = prefs[Keys.TEXT_PROMPT_FIELD]?.takeIf { it.isNotBlank() } ?: defaultCfg.textPromptField,
            textSystemField = prefs[Keys.TEXT_SYSTEM_FIELD]?.takeIf { it.isNotBlank() } ?: defaultCfg.textSystemField,
            textModelField = prefs[Keys.TEXT_MODEL_FIELD]?.takeIf { it.isNotBlank() } ?: defaultCfg.textModelField,
            timeoutSeconds = prefs[Keys.TIMEOUT_SECONDS] ?: defaultCfg.timeoutSeconds,
            maxRetries = prefs[Keys.MAX_RETRIES] ?: defaultCfg.maxRetries,
            autoChunkEnabled = prefs[Keys.AUTO_CHUNK_ENABLED] ?: defaultCfg.autoChunkEnabled,
            maxChunkChars = prefs[Keys.MAX_CHUNK_CHARS] ?: defaultCfg.maxChunkChars,
            defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO_FORMAT] ?: defaultCfg.defaultAudioFormat,
            fieldMapping = decodeFieldMapping(prefs[Keys.FIELD_MAPPING_JSON])
        )
    }

    val defaultsFlow: Flow<AppDefaults> = context.voxDataStore.data.map { prefs ->
        AppDefaults(
            defaultProviderId = prefs[Keys.DEFAULT_PROVIDER_ID] ?: "",
            defaultTtsModelId = prefs[Keys.DEFAULT_TTS_MODEL_ID] ?: "",
            defaultVoiceId = prefs[Keys.DEFAULT_VOICE_ID] ?: "",
            defaultEnhancerModelId = prefs[Keys.DEFAULT_ENHANCER_MODEL_ID] ?: "",
            defaultEnhancerInstruction = prefs[Keys.DEFAULT_ENHANCER_INSTRUCTION]
                ?: DefaultStudioContent.DEFAULT_ENHANCER_INSTRUCTION,
            defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO_FORMAT] ?: "mp3",
            lastTtsParams = decodeTtsParams(prefs[Keys.LAST_TTS_PARAMS_JSON]),
            recentProviderIds = decodeStringList(prefs[Keys.RECENT_PROVIDERS_JSON]),
            recentModelIds = decodeStringList(prefs[Keys.RECENT_MODELS_JSON]),
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIMESTAMP]?.toLongOrNull() ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.voxDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun saveGatewayConfig(config: GatewayConfig) {
        context.voxDataStore.edit { prefs ->
            prefs[Keys.GATEWAY_BASE_URL] = config.baseUrl.trim().trimEnd('/')
            prefs[Keys.AUTH_HEADER_NAME] = config.authHeaderName.trim().ifBlank { "x-api-key" }
            prefs[Keys.AUTH_HEADER_PREFIX] = config.authHeaderPrefix
            prefs[Keys.PROVIDERS_ENDPOINT] = ensureLeadingSlash(config.providersEndpoint)
            prefs[Keys.MODELS_ENDPOINT] = ensureLeadingSlash(config.modelsEndpoint)
            prefs[Keys.VOICES_ENDPOINT] = ensureLeadingSlash(config.voicesEndpoint)
            prefs[Keys.TTS_ENDPOINT] = ensureLeadingSlash(config.ttsEndpoint)
            prefs[Keys.TEXT_ENDPOINT] = ensureLeadingSlash(config.textEndpoint)
            prefs[Keys.TTS_TEXT_FIELD] = config.ttsTextField.ifBlank { "text" }
            prefs[Keys.TTS_MODEL_FIELD] = config.ttsModelField.ifBlank { "model" }
            prefs[Keys.TTS_PROVIDER_FIELD] = config.ttsProviderField.ifBlank { "provider" }
            prefs[Keys.TTS_VOICE_FIELD] = config.ttsVoiceField.ifBlank { "voice" }
            prefs[Keys.TEXT_PROMPT_FIELD] = config.textPromptField.ifBlank { "prompt" }
            prefs[Keys.TEXT_SYSTEM_FIELD] = config.textSystemField.ifBlank { "system_prompt" }
            prefs[Keys.TEXT_MODEL_FIELD] = config.textModelField.ifBlank { "model" }
            prefs[Keys.TIMEOUT_SECONDS] = config.timeoutSeconds.coerceIn(10, 300)
            prefs[Keys.MAX_RETRIES] = config.maxRetries.coerceIn(0, 5)
            prefs[Keys.AUTO_CHUNK_ENABLED] = config.autoChunkEnabled
            prefs[Keys.MAX_CHUNK_CHARS] = config.maxChunkChars.coerceIn(120, 4000)
            prefs[Keys.DEFAULT_AUDIO_FORMAT] = config.defaultAudioFormat.ifBlank { "mp3" }
            prefs[Keys.FIELD_MAPPING_JSON] = encodeFieldMapping(config.fieldMapping)
        }
    }

    suspend fun saveAppDefaults(
        defaultProviderId: String? = null,
        defaultTtsModelId: String? = null,
        defaultVoiceId: String? = null,
        defaultEnhancerModelId: String? = null,
        defaultEnhancerInstruction: String? = null,
        defaultAudioFormat: String? = null
    ) {
        context.voxDataStore.edit { prefs ->
            defaultProviderId?.let { prefs[Keys.DEFAULT_PROVIDER_ID] = it }
            defaultTtsModelId?.let { prefs[Keys.DEFAULT_TTS_MODEL_ID] = it }
            defaultVoiceId?.let { prefs[Keys.DEFAULT_VOICE_ID] = it }
            defaultEnhancerModelId?.let { prefs[Keys.DEFAULT_ENHANCER_MODEL_ID] = it }
            defaultEnhancerInstruction?.let { prefs[Keys.DEFAULT_ENHANCER_INSTRUCTION] = it }
            defaultAudioFormat?.let { prefs[Keys.DEFAULT_AUDIO_FORMAT] = it }
        }
    }

    suspend fun saveLastTtsParams(params: TtsGenerationParams) {
        context.voxDataStore.edit { prefs ->
            prefs[Keys.LAST_TTS_PARAMS_JSON] = encodeTtsParams(params)
        }
    }

    suspend fun recordRecentProvider(providerId: String) {
        if (providerId.isBlank()) return
        context.voxDataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.RECENT_PROVIDERS_JSON]).toMutableList()
            current.remove(providerId)
            current.add(0, providerId)
            prefs[Keys.RECENT_PROVIDERS_JSON] = encodeStringList(current.take(10))
        }
    }

    suspend fun recordRecentModel(modelId: String) {
        if (modelId.isBlank()) return
        context.voxDataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.RECENT_MODELS_JSON]).toMutableList()
            current.remove(modelId)
            current.add(0, modelId)
            prefs[Keys.RECENT_MODELS_JSON] = encodeStringList(current.take(15))
        }
    }

    suspend fun markSyncTimestamp(timestamp: Long = System.currentTimeMillis()) {
        context.voxDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIMESTAMP] = timestamp.toString()
        }
    }

    suspend fun getGatewayConfigSnapshot(): GatewayConfig = gatewayConfig.first()
    suspend fun getDefaultsSnapshot(): AppDefaults = defaultsFlow.first()
    suspend fun getThemeModeSnapshot(): ThemeMode = themeMode.first()

    private fun ensureLeadingSlash(path: String): String {
        val clean = path.trim()
        if (clean.isEmpty()) return "/"
        return if (clean.startsWith("/")) clean else "/$clean"
    }

    companion object {
        fun encodeFieldMapping(cfg: FieldMappingConfig): String = JSONObject().apply {
            put("listRootKeys", cfg.listRootKeys)
            put("idKeys", cfg.idKeys)
            put("nameKeys", cfg.nameKeys)
            put("providerKeys", cfg.providerKeys)
            put("modelKeys", cfg.modelKeys)
            put("languageKeys", cfg.languageKeys)
            put("genderKeys", cfg.genderKeys)
            put("previewUrlKeys", cfg.previewUrlKeys)
            put("modelTypeKeys", cfg.modelTypeKeys)
            put("supportedParamsKeys", cfg.supportedParamsKeys)
            put("textResponseKeys", cfg.textResponseKeys)
            put("audioResponseKeys", cfg.audioResponseKeys)
        }.toString()

        fun decodeFieldMapping(raw: String?): FieldMappingConfig {
            val d = FieldMappingConfig()
            if (raw.isNullOrBlank()) return d
            return runCatching {
                val obj = JSONObject(raw)
                FieldMappingConfig(
                    listRootKeys = obj.optString("listRootKeys", d.listRootKeys),
                    idKeys = obj.optString("idKeys", d.idKeys),
                    nameKeys = obj.optString("nameKeys", d.nameKeys),
                    providerKeys = obj.optString("providerKeys", d.providerKeys),
                    modelKeys = obj.optString("modelKeys", d.modelKeys),
                    languageKeys = obj.optString("languageKeys", d.languageKeys),
                    genderKeys = obj.optString("genderKeys", d.genderKeys),
                    previewUrlKeys = obj.optString("previewUrlKeys", d.previewUrlKeys),
                    modelTypeKeys = obj.optString("modelTypeKeys", d.modelTypeKeys),
                    supportedParamsKeys = obj.optString("supportedParamsKeys", d.supportedParamsKeys),
                    textResponseKeys = obj.optString("textResponseKeys", d.textResponseKeys),
                    audioResponseKeys = obj.optString("audioResponseKeys", d.audioResponseKeys)
                )
            }.getOrDefault(d)
        }

        fun encodeTtsParams(params: TtsGenerationParams): String = JSONObject().apply {
            put("language", params.language)
            params.speed?.let { put("speed", it.toDouble()) }
            params.pitch?.let { put("pitch", it.toDouble()) }
            params.stability?.let { put("stability", it.toDouble()) }
            params.similarity?.let { put("similarity", it.toDouble()) }
            params.style?.let { put("style", it.toDouble()) }
            put("emotion", params.emotion)
            put("speaker", params.speaker)
            put("outputFormat", params.outputFormat)
            put("sampleRate", params.sampleRate)
            put("streamingMode", params.streamingMode)
            put("ssmlEnabled", params.ssmlEnabled)
            put("dynamicValues", JSONObject(params.dynamicValues))
            put("customJson", params.customJson)
        }.toString()

        fun decodeTtsParams(raw: String?): TtsGenerationParams {
            if (raw.isNullOrBlank()) return TtsGenerationParams()
            return runCatching {
                val obj = JSONObject(raw)
                val dynMap = mutableMapOf<String, String>()
                val dynObj = obj.optJSONObject("dynamicValues")
                if (dynObj != null) {
                    dynObj.keys().forEach { k -> dynMap[k] = dynObj.optString(k) }
                }
                TtsGenerationParams(
                    language = obj.optString("language", ""),
                    speed = if (obj.has("speed") && !obj.isNull("speed")) obj.optDouble("speed").toFloat() else null,
                    pitch = if (obj.has("pitch") && !obj.isNull("pitch")) obj.optDouble("pitch").toFloat() else null,
                    stability = if (obj.has("stability") && !obj.isNull("stability")) obj.optDouble("stability").toFloat() else null,
                    similarity = if (obj.has("similarity") && !obj.isNull("similarity")) obj.optDouble("similarity").toFloat() else null,
                    style = if (obj.has("style") && !obj.isNull("style")) obj.optDouble("style").toFloat() else null,
                    emotion = obj.optString("emotion", ""),
                    speaker = obj.optString("speaker", ""),
                    outputFormat = obj.optString("outputFormat", "mp3"),
                    sampleRate = obj.optString("sampleRate", ""),
                    streamingMode = obj.optBoolean("streamingMode", false),
                    ssmlEnabled = obj.optBoolean("ssmlEnabled", false),
                    dynamicValues = dynMap,
                    customJson = obj.optString("customJson", "")
                )
            }.getOrDefault(TtsGenerationParams())
        }

        private fun encodeStringList(list: List<String>): String {
            val arr = org.json.JSONArray()
            list.forEach { arr.put(it) }
            return arr.toString()
        }

        private fun decodeStringList(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = org.json.JSONArray(raw)
                List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
            }.getOrDefault(emptyList())
        }
    }
}

data class AppDefaults(
    val defaultProviderId: String = "",
    val defaultTtsModelId: String = "",
    val defaultVoiceId: String = "",
    val defaultEnhancerModelId: String = "",
    val defaultEnhancerInstruction: String = DefaultStudioContent.DEFAULT_ENHANCER_INSTRUCTION,
    val defaultAudioFormat: String = "mp3",
    val lastTtsParams: TtsGenerationParams = TtsGenerationParams(),
    val recentProviderIds: List<String> = emptyList(),
    val recentModelIds: List<String> = emptyList(),
    val lastSyncTimestamp: Long = 0L
)
