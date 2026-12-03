package com.example.data.local

import com.example.data.local.db.ProjectEntity
import com.example.data.local.db.PronunciationRuleEntity
import com.example.data.local.db.SavedPresetEntity
import com.example.data.local.db.ScriptTemplateEntity
import com.example.data.local.db.VoxMakerDao
import com.example.domain.model.BackupSummary
import com.example.domain.model.GatewayConfig
import com.example.domain.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Exports and imports local projects, presets, pronunciation rules, templates, and non-secret gateway/app settings.
 * Strictly NEVER exports or includes API keys.
 */
class BackupManager(
    private val dao: VoxMakerDao,
    private val preferencesStore: PreferencesStore
) {

    suspend fun exportBackupJson(): String {
        val theme = preferencesStore.getThemeModeSnapshot()
        val gateway = preferencesStore.getGatewayConfigSnapshot()
        val defaults = preferencesStore.getDefaultsSnapshot()
        val projects = dao.getAllProjectsSnapshot()
        val presets = dao.getAllPresetsSnapshot()
        val rules = dao.getAllPronunciationRulesSnapshot()
        val templates = dao.getAllTemplatesSnapshot()

        val root = JSONObject().apply {
            put("app", "As Studio")
            put("backupVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("themeMode", theme.name)

            // Non-secret gateway config (API key intentionally omitted)
            put("gatewayConfig", JSONObject().apply {
                put("baseUrl", gateway.baseUrl)
                put("authHeaderName", gateway.authHeaderName)
                put("authHeaderPrefix", gateway.authHeaderPrefix)
                put("providersEndpoint", gateway.providersEndpoint)
                put("modelsEndpoint", gateway.modelsEndpoint)
                put("voicesEndpoint", gateway.voicesEndpoint)
                put("ttsEndpoint", gateway.ttsEndpoint)
                put("textEndpoint", gateway.textEndpoint)
                put("ttsTextField", gateway.ttsTextField)
                put("ttsModelField", gateway.ttsModelField)
                put("ttsProviderField", gateway.ttsProviderField)
                put("ttsVoiceField", gateway.ttsVoiceField)
                put("textPromptField", gateway.textPromptField)
                put("textSystemField", gateway.textSystemField)
                put("textModelField", gateway.textModelField)
                put("timeoutSeconds", gateway.timeoutSeconds)
                put("maxRetries", gateway.maxRetries)
                put("autoChunkEnabled", gateway.autoChunkEnabled)
                put("maxChunkChars", gateway.maxChunkChars)
                put("defaultAudioFormat", gateway.defaultAudioFormat)
                put("fieldMapping", JSONObject(PreferencesStore.encodeFieldMapping(gateway.fieldMapping)))
            })

            put("defaults", JSONObject().apply {
                put("defaultProviderId", defaults.defaultProviderId)
                put("defaultTtsModelId", defaults.defaultTtsModelId)
                put("defaultVoiceId", defaults.defaultVoiceId)
                put("defaultEnhancerModelId", defaults.defaultEnhancerModelId)
                put("defaultEnhancerInstruction", defaults.defaultEnhancerInstruction)
                put("defaultAudioFormat", defaults.defaultAudioFormat)
            })

            put("projects", JSONArray().apply {
                projects.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("title", p.title)
                        put("originalScript", p.originalScript)
                        put("enhancedScript", p.enhancedScript)
                        put("useEnhancedScript", p.useEnhancedScript)
                        put("speakerAssignmentsJson", p.speakerAssignmentsJson)
                        put("selectedProviderId", p.selectedProviderId)
                        put("selectedModelId", p.selectedModelId)
                        put("selectedVoiceId", p.selectedVoiceId)
                        put("createdAt", p.createdAt)
                        put("updatedAt", p.updatedAt)
                    })
                }
            })

            put("presets", JSONArray().apply {
                presets.forEach { pr ->
                    put(JSONObject().apply {
                        put("id", pr.id)
                        put("type", pr.type)
                        put("name", pr.name)
                        put("payloadJson", pr.payloadJson)
                        put("createdAt", pr.createdAt)
                    })
                }
            })

            put("pronunciationRules", JSONArray().apply {
                rules.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("word", r.word)
                        put("replacement", r.replacement)
                        put("isEnabled", r.isEnabled)
                    })
                }
            })

            put("templates", JSONArray().apply {
                templates.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("category", t.category)
                        put("content", t.content)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Result<BackupSummary> = runCatching {
        val root = JSONObject(jsonText)
        val themeStr = root.optString("themeMode", "")
        if (themeStr.isNotBlank()) {
            runCatching { ThemeMode.valueOf(themeStr) }.getOrNull()?.let {
                preferencesStore.setThemeMode(it)
            }
        }

        root.optJSONObject("gatewayConfig")?.let { g ->
            val current = preferencesStore.getGatewayConfigSnapshot()
            val mappingObj = g.optJSONObject("fieldMapping")
            val updated = GatewayConfig(
                baseUrl = g.optString("baseUrl", current.baseUrl),
                authHeaderName = g.optString("authHeaderName", current.authHeaderName),
                authHeaderPrefix = g.optString("authHeaderPrefix", current.authHeaderPrefix),
                providersEndpoint = g.optString("providersEndpoint", current.providersEndpoint),
                modelsEndpoint = g.optString("modelsEndpoint", current.modelsEndpoint),
                voicesEndpoint = g.optString("voicesEndpoint", current.voicesEndpoint),
                ttsEndpoint = g.optString("ttsEndpoint", current.ttsEndpoint),
                textEndpoint = g.optString("textEndpoint", current.textEndpoint),
                ttsTextField = g.optString("ttsTextField", current.ttsTextField),
                ttsModelField = g.optString("ttsModelField", current.ttsModelField),
                ttsProviderField = g.optString("ttsProviderField", current.ttsProviderField),
                ttsVoiceField = g.optString("ttsVoiceField", current.ttsVoiceField),
                textPromptField = g.optString("textPromptField", current.textPromptField),
                textSystemField = g.optString("textSystemField", current.textSystemField),
                textModelField = g.optString("textModelField", current.textModelField),
                timeoutSeconds = g.optInt("timeoutSeconds", current.timeoutSeconds),
                maxRetries = g.optInt("maxRetries", current.maxRetries),
                autoChunkEnabled = g.optBoolean("autoChunkEnabled", current.autoChunkEnabled),
                maxChunkChars = g.optInt("maxChunkChars", current.maxChunkChars),
                defaultAudioFormat = g.optString("defaultAudioFormat", current.defaultAudioFormat),
                fieldMapping = if (mappingObj != null) {
                    PreferencesStore.decodeFieldMapping(mappingObj.toString())
                } else {
                    current.fieldMapping
                }
            )
            preferencesStore.saveGatewayConfig(updated)
        }

        root.optJSONObject("defaults")?.let { d ->
            preferencesStore.saveAppDefaults(
                defaultProviderId = d.optString("defaultProviderId", ""),
                defaultTtsModelId = d.optString("defaultTtsModelId", ""),
                defaultVoiceId = d.optString("defaultVoiceId", ""),
                defaultEnhancerModelId = d.optString("defaultEnhancerModelId", ""),
                defaultEnhancerInstruction = d.optString("defaultEnhancerInstruction", ""),
                defaultAudioFormat = d.optString("defaultAudioFormat", "mp3")
            )
        }

        var projectsCount = 0
        root.optJSONArray("projects")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                dao.upsertProject(
                    ProjectEntity(
                        id = p.optString("id").ifBlank { UUID.randomUUID().toString() },
                        title = p.optString("title", "Imported Project"),
                        originalScript = p.optString("originalScript", ""),
                        enhancedScript = p.optString("enhancedScript", ""),
                        useEnhancedScript = p.optBoolean("useEnhancedScript", false),
                        speakerAssignmentsJson = p.optString("speakerAssignmentsJson", "[]"),
                        selectedProviderId = p.optString("selectedProviderId", ""),
                        selectedModelId = p.optString("selectedModelId", ""),
                        selectedVoiceId = p.optString("selectedVoiceId", ""),
                        createdAt = p.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = p.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                projectsCount++
            }
        }

        var presetsCount = 0
        root.optJSONArray("presets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val pr = arr.optJSONObject(i) ?: continue
                dao.upsertPreset(
                    SavedPresetEntity(
                        id = pr.optString("id").ifBlank { UUID.randomUUID().toString() },
                        type = pr.optString("type", "ENHANCER_INSTRUCTION"),
                        name = pr.optString("name", "Imported Preset"),
                        payloadJson = pr.optString("payloadJson", ""),
                        createdAt = pr.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                presetsCount++
            }
        }

        var dictionaryCount = 0
        root.optJSONArray("pronunciationRules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                dao.upsertPronunciationRule(
                    PronunciationRuleEntity(
                        id = r.optString("id").ifBlank { UUID.randomUUID().toString() },
                        word = r.optString("word", ""),
                        replacement = r.optString("replacement", ""),
                        isEnabled = r.optBoolean("isEnabled", true)
                    )
                )
                dictionaryCount++
            }
        }

        var templatesCount = 0
        root.optJSONArray("templates")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                dao.upsertTemplate(
                    ScriptTemplateEntity(
                        id = t.optString("id").ifBlank { UUID.randomUUID().toString() },
                        title = t.optString("title", "Imported Template"),
                        category = t.optString("category", "General"),
                        content = t.optString("content", "")
                    )
                )
                templatesCount++
            }
        }

        BackupSummary(
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            projectsCount = projectsCount,
            presetsCount = presetsCount,
            dictionaryCount = dictionaryCount,
            templatesCount = templatesCount
        )
    }
}
