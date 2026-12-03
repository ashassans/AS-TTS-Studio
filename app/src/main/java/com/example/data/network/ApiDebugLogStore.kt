package com.example.data.network

import com.example.domain.model.ApiDebugLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

class ApiDebugLogStore {

    private val idCounter = AtomicLong(1L)
    private val _logs = MutableStateFlow<List<ApiDebugLogEntry>>(emptyList())
    val logs: StateFlow<List<ApiDebugLogEntry>> = _logs.asStateFlow()

    fun record(
        method: String,
        url: String,
        requestHeaders: Map<String, String>,
        requestBody: String?,
        statusCode: Int?,
        responseHeaders: Map<String, String>,
        responseBody: String?,
        durationMs: Long,
        errorMessage: String? = null,
        secretHeaderName: String = "x-api-key",
        secretValue: String = ""
    ) {
        val sanitizedReqHeaders = requestHeaders.mapValues { (k, v) ->
            if (isSensitiveHeader(k, secretHeaderName)) "***REDACTED***" else redactSecret(v, secretValue)
        }
        val sanitizedRespHeaders = responseHeaders.mapValues { (k, v) ->
            if (isSensitiveHeader(k, secretHeaderName)) "***REDACTED***" else redactSecret(v, secretValue)
        }
        val entry = ApiDebugLogEntry(
            id = idCounter.getAndIncrement(),
            timestamp = System.currentTimeMillis(),
            method = method,
            url = redactSecret(url, secretValue),
            requestHeaders = sanitizedReqHeaders,
            requestBody = requestBody?.take(8000)?.let { redactSecret(it, secretValue) },
            statusCode = statusCode,
            responseHeaders = sanitizedRespHeaders,
            responseBody = responseBody?.take(12000)?.let { redactSecret(it, secretValue) },
            durationMs = durationMs,
            errorMessage = errorMessage?.let { redactSecret(it, secretValue) }
        )
        _logs.value = (listOf(entry) + _logs.value).take(80)
    }

    fun clear() {
        _logs.value = emptyList()
    }

    private fun isSensitiveHeader(headerName: String, customHeader: String): Boolean {
        val lower = headerName.lowercase()
        return lower == customHeader.lowercase() ||
            lower == "authorization" ||
            lower == "x-api-key" ||
            lower.contains("api-key") ||
            lower.contains("token") ||
            lower.contains("secret")
    }

    private fun redactSecret(input: String, secret: String): String {
        if (secret.isBlank()) return input
        return input.replace(secret, "***REDACTED***")
    }
}
