package com.example.data.network

import com.example.domain.model.EnhancerConfig
import com.example.domain.model.GatewayConfig
import com.example.domain.model.GatewayConnectionResult
import com.example.domain.model.GatewayDiscoverySnapshot
import com.example.domain.model.ModelInfo
import com.example.domain.model.ProviderInfo
import com.example.domain.model.TtsGenerationParams
import com.example.domain.model.VoiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class GatewayApiClient(
    private val debugLogStore: ApiDebugLogStore
) {
    private val activeCalls = ConcurrentHashMap<String, Call>()

    private fun buildClient(timeoutSeconds: Int): OkHttpClient {
        val sec = timeoutSeconds.coerceIn(10, 300).toLong()
        return OkHttpClient.Builder()
            .connectTimeout(sec, TimeUnit.SECONDS)
            .readTimeout(sec, TimeUnit.SECONDS)
            .writeTimeout(sec, TimeUnit.SECONDS)
            .build()
    }

    fun cancelCall(tag: String) {
        activeCalls[tag]?.cancel()
        activeCalls.remove(tag)
    }

    suspend fun testConnectionAndDiscover(
        config: GatewayConfig,
        apiKey: String
    ): Result<Pair<GatewayConnectionResult, GatewayDiscoverySnapshot>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Gateway Base URL must start with http:// or https://"))
        }
        val start = System.currentTimeMillis()
        runCatching {
            val providersRaw = executeGet(config, apiKey, config.providersEndpoint, "discover_providers")
            val modelsRaw = executeGet(config, apiKey, config.modelsEndpoint, "discover_models")
            val voicesRaw = executeGet(config, apiKey, config.voicesEndpoint, "discover_voices")

            val providers = GatewayAdapter.parseProviders(providersRaw, config.fieldMapping)
            val models = GatewayAdapter.parseModels(modelsRaw, config.fieldMapping)
            val voices = GatewayAdapter.parseVoices(voicesRaw, config.fieldMapping)
            val latency = System.currentTimeMillis() - start

            val connResult = GatewayConnectionResult(
                success = true,
                message = "Connected in ${latency}ms • ${providers.size} providers, ${models.size} models, ${voices.size} voices",
                providersCount = providers.size,
                modelsCount = models.size,
                voicesCount = voices.size,
                latencyMs = latency
            )
            connResult to GatewayDiscoverySnapshot(providers, models, voices)
        }
    }

    suspend fun fetchProviders(config: GatewayConfig, apiKey: String): Result<List<ProviderInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = executeGet(config, apiKey, config.providersEndpoint, "fetch_providers")
                GatewayAdapter.parseProviders(body, config.fieldMapping)
            }
        }

    suspend fun fetchModels(config: GatewayConfig, apiKey: String): Result<List<ModelInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = executeGet(config, apiKey, config.modelsEndpoint, "fetch_models")
                GatewayAdapter.parseModels(body, config.fieldMapping)
            }
        }

    suspend fun fetchVoices(config: GatewayConfig, apiKey: String): Result<List<VoiceInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = executeGet(config, apiKey, config.voicesEndpoint, "fetch_voices")
                GatewayAdapter.parseVoices(body, config.fieldMapping)
            }
        }

    suspend fun generateTextEnhancement(
        config: GatewayConfig,
        apiKey: String,
        enhancerConfig: EnhancerConfig,
        userPrompt: String,
        systemPrompt: String,
        modelInfo: ModelInfo?,
        callTag: String = "text_enhance"
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Unified Gateway is not configured."))
        }
        val payload = GatewayAdapter.buildTextEnhancerPayload(
            config = config,
            enhancerConfig = enhancerConfig,
            userPrompt = userPrompt,
            systemPrompt = systemPrompt,
            modelInfo = modelInfo
        ).toString()

        runCatching {
            val rawResponse = executePostJson(
                config = config,
                apiKey = apiKey,
                endpoint = config.textEndpoint,
                jsonBody = payload,
                callTag = callTag
            )
            GatewayAdapter.parseTextResponse(rawResponse, config.fieldMapping)
                ?: throw IOException("Gateway returned empty or unrecognized text response.")
        }
    }

    suspend fun synthesizeTts(
        config: GatewayConfig,
        apiKey: String,
        text: String,
        providerId: String,
        modelInfo: ModelInfo?,
        voiceId: String,
        params: TtsGenerationParams,
        callTag: String,
        referenceAudioBase64: String? = null
    ): Result<TtsAudioPayload.Bytes> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Unified Gateway is not configured."))
        }
        val payload = GatewayAdapter.buildTtsPayload(
            config = config,
            text = text,
            providerId = providerId,
            modelInfo = modelInfo,
            voiceId = voiceId,
            params = params,
            referenceAudioBase64 = referenceAudioBase64
        ).toString()

        var lastError: Throwable? = null
        val maxAttempts = (config.maxRetries.coerceIn(0, 4)) + 1
        for (attempt in 1..maxAttempts) {
            try {
                val result = executeTtsPost(config, apiKey, payload, params.outputFormat, callTag)
                return@withContext Result.success(result)
            } catch (t: Throwable) {
                lastError = t
                if (activeCalls[callTag]?.isCanceled() == true || t is InterruptedException) {
                    break
                }
            }
        }
        Result.failure(lastError ?: IOException("TTS generation failed"))
    }

    private fun executeGet(
        config: GatewayConfig,
        apiKey: String,
        endpoint: String,
        callTag: String
    ): String {
        val url = buildUrl(config.baseUrl, endpoint)
        val reqBuilder = Request.Builder().url(url).get()
        val reqHeaders = applyAuthHeader(reqBuilder, config, apiKey)
        val request = reqBuilder.build()

        val client = buildClient(config.timeoutSeconds)
        val call = client.newCall(request)
        activeCalls[callTag] = call
        val start = System.currentTimeMillis()
        try {
            call.execute().use { resp ->
                val bodyText = resp.body?.string().orEmpty()
                val respHeaders = resp.headers.toMultimap().mapValues { it.value.joinToString(", ") }
                debugLogStore.record(
                    method = "GET",
                    url = url,
                    requestHeaders = reqHeaders,
                    requestBody = null,
                    statusCode = resp.code,
                    responseHeaders = respHeaders,
                    responseBody = bodyText,
                    durationMs = System.currentTimeMillis() - start,
                    errorMessage = if (!resp.isSuccessful) "HTTP ${resp.code}: ${resp.message}" else null,
                    secretHeaderName = config.authHeaderName,
                    secretValue = apiKey
                )
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} (${resp.message}): ${bodyText.take(300)}")
                }
                return bodyText
            }
        } catch (e: Exception) {
            if (e !is IOException || e.message?.startsWith("HTTP ") != true) {
                debugLogStore.record(
                    method = "GET",
                    url = url,
                    requestHeaders = reqHeaders,
                    requestBody = null,
                    statusCode = null,
                    responseHeaders = emptyMap(),
                    responseBody = null,
                    durationMs = System.currentTimeMillis() - start,
                    errorMessage = e.message ?: "Network error",
                    secretHeaderName = config.authHeaderName,
                    secretValue = apiKey
                )
            }
            throw e
        } finally {
            activeCalls.remove(callTag)
        }
    }

    private fun executePostJson(
        config: GatewayConfig,
        apiKey: String,
        endpoint: String,
        jsonBody: String,
        callTag: String
    ): String {
        val url = buildUrl(config.baseUrl, endpoint)
        val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
        val reqBuilder = Request.Builder().url(url).post(body)
        val reqHeaders = applyAuthHeader(reqBuilder, config, apiKey)
        val request = reqBuilder.build()

        val client = buildClient(config.timeoutSeconds)
        val call = client.newCall(request)
        activeCalls[callTag] = call
        val start = System.currentTimeMillis()
        try {
            call.execute().use { resp ->
                val bodyText = resp.body?.string().orEmpty()
                val respHeaders = resp.headers.toMultimap().mapValues { it.value.joinToString(", ") }
                debugLogStore.record(
                    method = "POST",
                    url = url,
                    requestHeaders = reqHeaders,
                    requestBody = jsonBody,
                    statusCode = resp.code,
                    responseHeaders = respHeaders,
                    responseBody = bodyText,
                    durationMs = System.currentTimeMillis() - start,
                    errorMessage = if (!resp.isSuccessful) "HTTP ${resp.code}: ${resp.message}" else null,
                    secretHeaderName = config.authHeaderName,
                    secretValue = apiKey
                )
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} (${resp.message}): ${bodyText.take(300)}")
                }
                return bodyText
            }
        } catch (e: Exception) {
            if (e !is IOException || e.message?.startsWith("HTTP ") != true) {
                debugLogStore.record(
                    method = "POST",
                    url = url,
                    requestHeaders = reqHeaders,
                    requestBody = jsonBody,
                    statusCode = null,
                    responseHeaders = emptyMap(),
                    responseBody = null,
                    durationMs = System.currentTimeMillis() - start,
                    errorMessage = e.message ?: "Network error",
                    secretHeaderName = config.authHeaderName,
                    secretValue = apiKey
                )
            }
            throw e
        } finally {
            activeCalls.remove(callTag)
        }
    }

    private fun executeTtsPost(
        config: GatewayConfig,
        apiKey: String,
        jsonBody: String,
        requestedFormat: String,
        callTag: String
    ): TtsAudioPayload.Bytes {
        val url = buildUrl(config.baseUrl, config.ttsEndpoint)
        val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
        val reqBuilder = Request.Builder().url(url).post(body)
        val reqHeaders = applyAuthHeader(reqBuilder, config, apiKey)
        val request = reqBuilder.build()

        val client = buildClient(config.timeoutSeconds)
        val call = client.newCall(request)
        activeCalls[callTag] = call
        val start = System.currentTimeMillis()
        try {
            call.execute().use { resp ->
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val respHeaders = resp.headers.toMultimap().mapValues { it.value.joinToString(", ") }
                val rawBytes = resp.body?.bytes() ?: ByteArray(0)

                if (!resp.isSuccessful) {
                    val errText = String(rawBytes, Charsets.UTF_8)
                    debugLogStore.record(
                        method = "POST",
                        url = url,
                        requestHeaders = reqHeaders,
                        requestBody = jsonBody,
                        statusCode = resp.code,
                        responseHeaders = respHeaders,
                        responseBody = errText,
                        durationMs = System.currentTimeMillis() - start,
                        errorMessage = "HTTP ${resp.code}: ${resp.message}",
                        secretHeaderName = config.authHeaderName,
                        secretValue = apiKey
                    )
                    throw IOException("HTTP ${resp.code} (${resp.message}): ${errText.take(300)}")
                }

                if (contentType.contains("application/json") || rawBytes.firstOrNull() == '{'.code.toByte()) {
                    val jsonStr = String(rawBytes, Charsets.UTF_8)
                    debugLogStore.record(
                        method = "POST",
                        url = url,
                        requestHeaders = reqHeaders,
                        requestBody = jsonBody,
                        statusCode = resp.code,
                        responseHeaders = respHeaders,
                        responseBody = jsonStr.take(4000),
                        durationMs = System.currentTimeMillis() - start,
                        secretHeaderName = config.authHeaderName,
                        secretValue = apiKey
                    )
                    val parsed = GatewayAdapter.parseTtsJsonResponse(
                        jsonStr,
                        config.fieldMapping,
                        requestedFormat.ifBlank { config.defaultAudioFormat }
                    ) ?: throw IOException("Gateway returned JSON without recognizable audio data or URL.")
                    return when (parsed) {
                        is TtsAudioPayload.Bytes -> parsed
                        is TtsAudioPayload.RemoteUrl -> downloadAudioFromUrl(config, apiKey, parsed.url, parsed.format)
                    }
                } else {
                    val detectedFormat = inferAudioFormatFromContentType(contentType, requestedFormat.ifBlank { config.defaultAudioFormat })
                    debugLogStore.record(
                        method = "POST",
                        url = url,
                        requestHeaders = reqHeaders,
                        requestBody = jsonBody,
                        statusCode = resp.code,
                        responseHeaders = respHeaders,
                        responseBody = "<binary audio: ${rawBytes.size} bytes, $contentType>",
                        durationMs = System.currentTimeMillis() - start,
                        secretHeaderName = config.authHeaderName,
                        secretValue = apiKey
                    )
                    if (rawBytes.isEmpty()) throw IOException("Gateway returned empty audio stream.")
                    return TtsAudioPayload.Bytes(rawBytes, detectedFormat)
                }
            }
        } finally {
            activeCalls.remove(callTag)
        }
    }

    private fun downloadAudioFromUrl(
        config: GatewayConfig,
        apiKey: String,
        url: String,
        format: String
    ): TtsAudioPayload.Bytes {
        val reqBuilder = Request.Builder().url(url).get()
        applyAuthHeader(reqBuilder, config, apiKey)
        buildClient(config.timeoutSeconds).newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Failed to fetch audio URL (HTTP ${resp.code})")
            val bytes = resp.body?.bytes() ?: throw IOException("Empty audio file at URL")
            val fmt = inferAudioFormatFromContentType(resp.header("Content-Type").orEmpty(), format)
            return TtsAudioPayload.Bytes(bytes, fmt)
        }
    }

    private fun applyAuthHeader(
        builder: Request.Builder,
        config: GatewayConfig,
        apiKey: String
    ): Map<String, String> {
        val headers = linkedMapOf("Accept" to "application/json, audio/*")
        builder.addHeader("Accept", "application/json, audio/*")
        if (apiKey.isNotBlank()) {
            val headerName = config.authHeaderName.trim().ifBlank { "x-api-key" }
            val value = if (config.authHeaderPrefix.isNotBlank()) {
                "${config.authHeaderPrefix.trim()} $apiKey"
            } else {
                apiKey
            }
            builder.addHeader(headerName, value)
            headers[headerName] = value
        }
        return headers
    }

    private fun buildUrl(baseUrl: String, endpoint: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanPath = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
        return "$cleanBase$cleanPath"
    }

    private fun inferAudioFormatFromContentType(contentType: String, fallback: String): String {
        val ct = contentType.lowercase()
        return when {
            ct.contains("wav") -> "wav"
            ct.contains("mpeg") || ct.contains("mp3") -> "mp3"
            ct.contains("ogg") -> "ogg"
            ct.contains("aac") -> "aac"
            else -> fallback.ifBlank { "mp3" }
        }
    }
}
