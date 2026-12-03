package com.example.data.network

import android.util.Base64
import com.example.domain.model.EnhancerConfig
import com.example.domain.model.FieldMappingConfig
import com.example.domain.model.GatewayConfig
import com.example.domain.model.ModelInfo
import com.example.domain.model.ModelParamSpec
import com.example.domain.model.ModelType
import com.example.domain.model.ParamControlType
import com.example.domain.model.ProviderInfo
import com.example.domain.model.TtsGenerationParams
import com.example.domain.model.VoiceInfo
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

sealed class TtsAudioPayload {
    data class Bytes(val data: ByteArray, val format: String) : TtsAudioPayload()
    data class RemoteUrl(val url: String, val format: String) : TtsAudioPayload()
}

/**
 * Schema-flexible REST/JSON adapter for the Unified AI Gateway.
 * Uses user-configurable FieldMappingConfig + standard multi-shape fallbacks
 * without hardcoding provider names, model IDs, or voice IDs.
 */
object GatewayAdapter {

    fun parseProviders(rawJson: String, mapping: FieldMappingConfig): List<ProviderInfo> {
        val array = extractArray(rawJson, mapping.listRootKeys) ?: return emptyList()
        val result = mutableListOf<ProviderInfo>()
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            when (item) {
                is String -> if (item.isNotBlank()) {
                    result.add(ProviderInfo(id = item, name = item, rawJson = "\"$item\""))
                }
                is JSONObject -> {
                    val id = firstString(item, mapping.idKeys) ?: firstString(item, mapping.nameKeys) ?: continue
                    val name = firstString(item, mapping.nameKeys) ?: id
                    val desc = item.optString("description").ifBlank { null }
                    val status = item.optString("status").ifBlank { null }
                    val meta = extractSimpleMetadata(item, setOf("id", "name", "description", "status"))
                    result.add(
                        ProviderInfo(
                            id = id,
                            name = name,
                            description = desc,
                            status = status,
                            metadata = meta,
                            rawJson = item.toString()
                        )
                    )
                }
            }
        }
        return result.distinctBy { it.id }
    }

    fun parseModels(rawJson: String, mapping: FieldMappingConfig): List<ModelInfo> {
        val array = extractArray(rawJson, mapping.listRootKeys) ?: return emptyList()
        val result = mutableListOf<ModelInfo>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = firstString(obj, mapping.idKeys) ?: continue
            val name = firstString(obj, mapping.nameKeys) ?: id
            val providerId = firstString(obj, mapping.providerKeys) ?: "default"
            val modelType = inferModelType(obj, mapping.modelTypeKeys, id)
            val desc = obj.optString("description").ifBlank { null }
            val supportedParams = extractSupportedParams(obj, mapping.supportedParamsKeys)
            val formats = extractStringArray(obj, "output_formats,formats,audio_formats,supported_formats")
            val meta = extractSimpleMetadata(obj, setOf("id", "name", "description", "supported_parameters", "parameters"))
            result.add(
                ModelInfo(
                    id = id,
                    providerId = providerId,
                    name = name,
                    type = modelType,
                    description = desc,
                    supportedParams = supportedParams,
                    outputFormats = formats,
                    metadata = meta,
                    rawJson = obj.toString()
                )
            )
        }
        return result.distinctBy { "${it.providerId}:${it.id}" }
    }

    fun parseVoices(rawJson: String, mapping: FieldMappingConfig): List<VoiceInfo> {
        val array = extractArray(rawJson, mapping.listRootKeys) ?: return emptyList()
        val result = mutableListOf<VoiceInfo>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = firstString(obj, mapping.idKeys) ?: continue
            val name = firstString(obj, mapping.nameKeys) ?: id
            val providerId = firstString(obj, mapping.providerKeys) ?: "default"
            val modelId = firstString(obj, mapping.modelKeys)
            val language = extractLanguageValue(obj, mapping.languageKeys)
            val gender = firstString(obj, mapping.genderKeys)
            val previewUrl = firstString(obj, mapping.previewUrlKeys)
            val desc = obj.optString("description").ifBlank { null }
            val tags = extractStringArray(obj, "tags,labels,styles,categories")
            val meta = extractSimpleMetadata(obj, setOf("id", "voice_id", "name", "preview_url", "rawJson"))
            result.add(
                VoiceInfo(
                    id = id,
                    providerId = providerId,
                    modelId = modelId,
                    name = name,
                    language = language,
                    gender = gender,
                    previewUrl = previewUrl,
                    description = desc,
                    tags = tags,
                    metadata = meta,
                    rawJson = obj.toString()
                )
            )
        }
        return result.distinctBy { "${it.providerId}:${it.id}" }
    }

    fun buildTextEnhancerPayload(
        config: GatewayConfig,
        enhancerConfig: EnhancerConfig,
        userPrompt: String,
        systemPrompt: String,
        modelInfo: ModelInfo?
    ): JSONObject {
        val payload = JSONObject()
        payload.put(config.textModelField, enhancerConfig.modelId)
        if (modelInfo != null && modelInfo.providerId.isNotBlank() && modelInfo.providerId != "default") {
            payload.put("provider", modelInfo.providerId)
        }
        payload.put(config.textPromptField, userPrompt)
        if (systemPrompt.isNotBlank()) {
            payload.put(config.textSystemField, systemPrompt)
        }
        // Also support OpenAI-style messages array if gateway expects chat format
        if (config.textPromptField.equals("messages", ignoreCase = true)) {
            val messages = JSONArray()
            if (systemPrompt.isNotBlank()) {
                messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            messages.put(JSONObject().put("role", "user").put("content", userPrompt))
            payload.put("messages", messages)
        }
        val supportedKeys = modelInfo?.supportedParams?.map { it.key.lowercase() }?.toSet() ?: emptySet()
        if (supportedKeys.isEmpty() || supportedKeys.contains("temperature")) {
            payload.put("temperature", enhancerConfig.temperature.toDouble())
        }
        if (supportedKeys.isEmpty() || supportedKeys.contains("max_tokens") || supportedKeys.contains("max_output_tokens")) {
            val tokenKey = if (supportedKeys.contains("max_output_tokens")) "max_output_tokens" else "max_tokens"
            payload.put(tokenKey, enhancerConfig.maxOutputTokens)
        }
        return payload
    }

    fun parseTextResponse(rawJson: String, mapping: FieldMappingConfig): String? {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { JSONTokener(trimmed).nextValue() }.getOrNull() ?: return trimmed
        if (parsed is String) return parsed
        if (parsed is JSONObject) {
            val paths = mapping.textResponseKeys.split(",").map { it.trim() }.filter { it.isNotBlank() }
            for (path in paths) {
                val value = resolveDotPath(parsed, path)
                if (value is String && value.isNotBlank()) return value
            }
            // Fallback: check nested "data" object
            parsed.optJSONObject("data")?.let { dataObj ->
                for (path in paths) {
                    val value = resolveDotPath(dataObj, path)
                    if (value is String && value.isNotBlank()) return value
                }
            }
        }
        return null
    }

    fun buildTtsPayload(
        config: GatewayConfig,
        text: String,
        providerId: String,
        modelInfo: ModelInfo?,
        voiceId: String,
        params: TtsGenerationParams,
        referenceAudioBase64: String? = null
    ): JSONObject {
        val payload = JSONObject()
        payload.put(config.ttsTextField, text)
        if (providerId.isNotBlank() && providerId != "default") {
            payload.put(config.ttsProviderField, providerId)
        }
        if (modelInfo != null && modelInfo.id.isNotBlank()) {
            payload.put(config.ttsModelField, modelInfo.id)
        }
        if (voiceId.isNotBlank()) {
            payload.put(config.ttsVoiceField, voiceId)
        }
        if (!referenceAudioBase64.isNullOrBlank()) {
            payload.put("reference_audio", referenceAudioBase64)
            payload.put("voice_clone", true)
        }

        val supportedKeys = modelInfo?.supportedParams?.map { it.key.lowercase() }?.toSet() ?: emptySet()
        val hasModelSchema = supportedKeys.isNotEmpty()

        fun shouldInclude(key: String): Boolean = !hasModelSchema || supportedKeys.contains(key.lowercase())

        if (params.language.isNotBlank() && shouldInclude("language")) payload.put("language", params.language)
        if (params.speed != null && shouldInclude("speed")) payload.put("speed", params.speed.toDouble())
        if (params.pitch != null && shouldInclude("pitch")) payload.put("pitch", params.pitch.toDouble())
        if (params.stability != null && shouldInclude("stability")) payload.put("stability", params.stability.toDouble())
        if (params.similarity != null && (shouldInclude("similarity") || shouldInclude("similarity_boost"))) {
            val key = if (supportedKeys.contains("similarity_boost")) "similarity_boost" else "similarity"
            payload.put(key, params.similarity.toDouble())
        }
        if (params.style != null && shouldInclude("style")) payload.put("style", params.style.toDouble())
        if (params.emotion.isNotBlank() && shouldInclude("emotion")) payload.put("emotion", params.emotion)
        if (params.speaker.isNotBlank() && shouldInclude("speaker")) payload.put("speaker", params.speaker)
        if (params.outputFormat.isNotBlank()) {
            val fmtKey = when {
                supportedKeys.contains("response_format") -> "response_format"
                supportedKeys.contains("format") -> "format"
                else -> "output_format"
            }
            payload.put(fmtKey, params.outputFormat)
        }
        if (params.sampleRate.isNotBlank() && shouldInclude("sample_rate")) {
            params.sampleRate.toIntOrNull()?.let { payload.put("sample_rate", it) }
                ?: payload.put("sample_rate", params.sampleRate)
        }
        if (params.streamingMode && shouldInclude("stream")) {
            payload.put("stream", true)
        }

        // Dynamic provider/model-specific params
        params.dynamicValues.forEach { (k, v) ->
            if (v.isNotBlank()) {
                val asBool = v.toBooleanStrictOrNull()
                val asDouble = v.toDoubleOrNull()
                when {
                    asBool != null -> payload.put(k, asBool)
                    asDouble != null -> payload.put(k, asDouble)
                    else -> payload.put(k, v)
                }
            }
        }

        // Custom JSON override
        if (params.customJson.isNotBlank()) {
            runCatching {
                val extra = JSONObject(params.customJson)
                extra.keys().forEach { key ->
                    payload.put(key, extra.get(key))
                }
            }
        }
        return payload
    }

    fun parseTtsJsonResponse(
        rawJson: String,
        mapping: FieldMappingConfig,
        defaultFormat: String
    ): TtsAudioPayload? {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val format = obj.optString("format")
            .ifBlank { obj.optString("output_format") }
            .ifBlank { defaultFormat }

        val keys = mapping.audioResponseKeys.split(",").map { it.trim() }.filter { it.isNotBlank() }
        for (key in keys) {
            val value = resolveDotPath(obj, key)
            if (value is String && value.isNotBlank()) {
                if (value.startsWith("http://") || value.startsWith("https://")) {
                    return TtsAudioPayload.RemoteUrl(url = value, format = format)
                }
                val cleanB64 = value.substringAfter("base64,", value)
                val decoded = runCatching { Base64.decode(cleanB64, Base64.DEFAULT) }.getOrNull()
                if (decoded != null && decoded.isNotEmpty()) {
                    return TtsAudioPayload.Bytes(data = decoded, format = format)
                }
            }
        }
        return null
    }

    private fun extractArray(rawJson: String, listRootKeys: String): JSONArray? {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { JSONTokener(trimmed).nextValue() }.getOrNull() ?: return null
        if (parsed is JSONArray) return parsed
        if (parsed is JSONObject) {
            val candidateKeys = listRootKeys.split(",").map { it.trim() }.filter { it.isNotBlank() }
            for (key in candidateKeys) {
                val value = resolveDotPath(parsed, key)
                if (value is JSONArray) return value
            }
            // Fallback: pick first JSONArray property found
            val keys = parsed.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = parsed.optJSONArray(k)
                if (arr != null) return arr
            }
        }
        return null
    }

    private fun firstString(obj: JSONObject, keysCsv: String): String? {
        val keys = keysCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        for (key in keys) {
            val resolved = resolveDotPath(obj, key)
            if (resolved is String && resolved.isNotBlank()) return resolved
            if (resolved is Number) return resolved.toString()
        }
        return null
    }

    private fun extractLanguageValue(obj: JSONObject, keysCsv: String): String? {
        val keys = keysCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        for (key in keys) {
            val resolved = resolveDotPath(obj, key)
            when (resolved) {
                is String -> if (resolved.isNotBlank()) return resolved
                is JSONArray -> {
                    val langs = List(resolved.length()) { idx -> resolved.optString(idx) }.filter { it.isNotBlank() }
                    if (langs.isNotEmpty()) return langs.joinToString(", ")
                }
            }
        }
        return null
    }

    private fun extractStringArray(obj: JSONObject, keysCsv: String): List<String> {
        val keys = keysCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        for (key in keys) {
            val value = obj.opt(key)
            if (value is JSONArray) {
                return List(value.length()) { idx -> value.optString(idx) }.filter { it.isNotBlank() }
            }
            if (value is String && value.isNotBlank()) {
                return value.split(",").map { it.trim() }.filter { it.isNotBlank() }
            }
        }
        return emptyList()
    }

    private fun inferModelType(obj: JSONObject, typeKeysCsv: String, modelId: String): ModelType {
        val rawType = firstString(obj, typeKeysCsv)?.lowercase() ?: ""
        if (rawType.contains("tts") || rawType.contains("speech") || rawType.contains("audio") || rawType.contains("voice")) {
            return ModelType.TTS
        }
        if (rawType.contains("text") || rawType.contains("chat") || rawType.contains("llm") || rawType.contains("completion")) {
            return ModelType.TEXT
        }
        val capArr = obj.optJSONArray("capabilities")
        if (capArr != null) {
            val caps = List(capArr.length()) { capArr.optString(it).lowercase() }.joinToString(",")
            if (caps.contains("tts") || caps.contains("speech")) return ModelType.TTS
            if (caps.contains("text") || caps.contains("chat")) return ModelType.TEXT
        }
        val idLower = modelId.lowercase()
        return when {
            idLower.contains("tts") || idLower.contains("speech") || idLower.contains("voice") -> ModelType.TTS
            idLower.contains("gpt") || idLower.contains("gemini") || idLower.contains("claude") ||
                idLower.contains("llama") || idLower.contains("qwen") || idLower.contains("chat") -> ModelType.TEXT
            else -> ModelType.UNKNOWN
        }
    }

    private fun extractSupportedParams(obj: JSONObject, keysCsv: String): List<ModelParamSpec> {
        val keys = keysCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        for (key in keys) {
            val raw = obj.opt(key) ?: continue
            when (raw) {
                is JSONArray -> {
                    val specs = mutableListOf<ModelParamSpec>()
                    for (i in 0 until raw.length()) {
                        val item = raw.opt(i)
                        when (item) {
                            is String -> if (item.isNotBlank()) specs.add(defaultSpecForKey(item))
                            is JSONObject -> parseParamSpecObject(item.optString("name", item.optString("key")), item)?.let { specs.add(it) }
                        }
                    }
                    if (specs.isNotEmpty()) return specs
                }
                is JSONObject -> {
                    val specs = mutableListOf<ModelParamSpec>()
                    raw.keys().forEach { paramName ->
                        val pVal = raw.opt(paramName)
                        if (pVal is JSONObject) {
                            parseParamSpecObject(paramName, pVal)?.let { specs.add(it) }
                        } else if (pVal == true) {
                            specs.add(defaultSpecForKey(paramName))
                        }
                    }
                    if (specs.isNotEmpty()) return specs
                }
            }
        }
        return emptyList()
    }

    private fun parseParamSpecObject(key: String, obj: JSONObject): ModelParamSpec? {
        if (key.isBlank()) return null
        val typeStr = obj.optString("type", "").lowercase()
        val options = extractStringArray(obj, "options,enum,values,choices")
        val controlType = when {
            options.isNotEmpty() -> ParamControlType.SELECT
            typeStr == "boolean" || typeStr == "bool" -> ParamControlType.BOOLEAN
            typeStr == "integer" || typeStr == "int" -> ParamControlType.NUMBER
            typeStr == "number" || typeStr == "float" -> ParamControlType.SLIDER
            typeStr == "string" -> ParamControlType.TEXT
            else -> defaultSpecForKey(key).controlType
        }
        val fallback = defaultSpecForKey(key)
        return ModelParamSpec(
            key = key,
            label = obj.optString("label").ifBlank { fallback.label },
            controlType = controlType,
            min = if (obj.has("min")) obj.optDouble("min", fallback.min.toDouble()).toFloat() else fallback.min,
            max = if (obj.has("max")) obj.optDouble("max", fallback.max.toDouble()).toFloat() else fallback.max,
            step = if (obj.has("step")) obj.optDouble("step", fallback.step.toDouble()).toFloat() else fallback.step,
            defaultValue = obj.optString("default", fallback.defaultValue),
            options = options.ifEmpty { fallback.options },
            description = obj.optString("description").ifBlank { null }
        )
    }

    fun defaultSpecForKey(rawKey: String): ModelParamSpec {
        val key = rawKey.trim()
        val lower = key.lowercase()
        return when (lower) {
            "speed", "rate" -> ModelParamSpec(key, "Speed", ParamControlType.SLIDER, 0.25f, 2.0f, 0.05f, "1.0")
            "pitch" -> ModelParamSpec(key, "Pitch", ParamControlType.SLIDER, -12f, 12f, 0.5f, "0.0")
            "stability" -> ModelParamSpec(key, "Stability", ParamControlType.SLIDER, 0f, 1f, 0.05f, "0.5")
            "similarity", "similarity_boost" -> ModelParamSpec(key, "Similarity", ParamControlType.SLIDER, 0f, 1f, 0.05f, "0.75")
            "style" -> ModelParamSpec(key, "Style Exaggeration", ParamControlType.SLIDER, 0f, 1f, 0.05f, "0.0")
            "stream", "streaming" -> ModelParamSpec(key, "Streaming Mode", ParamControlType.BOOLEAN, defaultValue = "false")
            "language", "lang" -> ModelParamSpec(key, "Language", ParamControlType.TEXT)
            "emotion" -> ModelParamSpec(key, "Emotion", ParamControlType.TEXT)
            "speaker" -> ModelParamSpec(key, "Speaker", ParamControlType.TEXT)
            "sample_rate" -> ModelParamSpec(key, "Sample Rate", ParamControlType.SELECT, options = listOf("16000", "22050", "24000", "44100", "48000"))
            "output_format", "response_format", "format" -> ModelParamSpec(key, "Output Format", ParamControlType.SELECT, options = listOf("mp3", "wav", "ogg", "aac"))
            else -> ModelParamSpec(
                key = key,
                label = key.replace("_", " ").replaceFirstChar { it.uppercase() },
                controlType = ParamControlType.TEXT
            )
        }
    }

    private fun extractSimpleMetadata(obj: JSONObject, excludeKeys: Set<String>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (excludeKeys.contains(k)) continue
            val v = obj.opt(k)
            when (v) {
                is String -> if (v.isNotBlank()) map[k] = v
                is Number, is Boolean -> map[k] = v.toString()
                is JSONArray -> if (v.length() in 1..8) {
                    val items = List(v.length()) { idx -> v.optString(idx) }.filter { it.isNotBlank() }
                    if (items.isNotEmpty()) map[k] = items.joinToString(", ")
                }
            }
        }
        return map
    }

    private fun resolveDotPath(root: JSONObject, path: String): Any? {
        val segments = path.split(".")
        var current: Any? = root
        for (segment in segments) {
            current = when (current) {
                is JSONObject -> if (current.has(segment)) current.opt(segment) else return null
                is JSONArray -> {
                    val idx = segment.toIntOrNull() ?: return null
                    if (idx in 0 until current.length()) current.opt(idx) else return null
                }
                else -> return null
            }
        }
        return current
    }
}
