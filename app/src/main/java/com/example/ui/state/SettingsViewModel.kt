package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDefaults
import com.example.data.repository.VoxMakerRepository
import com.example.domain.model.ApiDebugLogEntry
import com.example.domain.model.GatewayConfig
import com.example.domain.model.GatewayConnectionResult
import com.example.domain.model.ModelInfo
import com.example.domain.model.ProviderInfo
import com.example.domain.model.ThemeMode
import com.example.domain.model.VoiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val apiKeyMaskedDisplay: String = "",
    val hasStoredApiKey: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionResult: GatewayConnectionResult? = null,
    val audioStorageBytes: Long = 0L,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(private val repository: VoxMakerRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = repository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)

    val gatewayConfig: StateFlow<GatewayConfig> = repository.gatewayConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GatewayConfig())

    val appDefaults: StateFlow<AppDefaults> = repository.appDefaults
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppDefaults())

    val providers: StateFlow<List<ProviderInfo>> = repository.providers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val models: StateFlow<List<ModelInfo>> = repository.models
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voices: StateFlow<List<VoiceInfo>> = repository.voices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debugLogs: StateFlow<List<ApiDebugLogEntry>> = repository.debugLogs

    init {
        refreshStorageInfo()
        refreshApiKeyStatus()
    }

    fun refreshApiKeyStatus() {
        viewModelScope.launch {
            val key = repository.getApiKey()
            _uiState.update {
                it.copy(
                    hasStoredApiKey = key.isNotBlank(),
                    apiKeyMaskedDisplay = if (key.length > 6) "${key.take(3)}••••••••${key.takeLast(3)}" else if (key.isNotBlank()) "••••••" else ""
                )
            }
        }
    }

    fun refreshStorageInfo() {
        viewModelScope.launch {
            val bytes = repository.getAudioStorageBytes()
            _uiState.update { it.copy(audioStorageBytes = bytes) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun saveGatewayConfig(config: GatewayConfig, newApiKey: String?) {
        viewModelScope.launch {
            repository.saveGatewayCredentialsAndConfig(config, newApiKey)
            refreshApiKeyStatus()
            _uiState.update { it.copy(feedbackMessage = "Gateway settings saved securely.") }
        }
    }

    fun testConnectionAndSync(config: GatewayConfig, newApiKey: String?) {
        _uiState.update { it.copy(isTestingConnection = true, errorMessage = null, connectionResult = null) }
        viewModelScope.launch {
            repository.saveGatewayCredentialsAndConfig(config, newApiKey)
            refreshApiKeyStatus()
            repository.testConnectionAndSyncAll().fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionResult = res,
                            feedbackMessage = res.message
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionResult = GatewayConnectionResult(
                                success = false,
                                message = err.message ?: "Connection failed"
                            ),
                            errorMessage = err.message ?: "Gateway connection failed."
                        )
                    }
                }
            )
        }
    }

    fun refreshProviders() {
        _uiState.update { it.copy(isTestingConnection = true, errorMessage = null) }
        viewModelScope.launch {
            repository.refreshProviders().fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(isTestingConnection = false, feedbackMessage = "Refreshed ${list.size} providers.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isTestingConnection = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun refreshModels() {
        _uiState.update { it.copy(isTestingConnection = true, errorMessage = null) }
        viewModelScope.launch {
            repository.refreshModels().fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(isTestingConnection = false, feedbackMessage = "Refreshed ${list.size} models.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isTestingConnection = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun refreshVoices() {
        _uiState.update { it.copy(isTestingConnection = true, errorMessage = null) }
        viewModelScope.launch {
            repository.refreshVoices().fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(isTestingConnection = false, feedbackMessage = "Refreshed ${list.size} voices.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isTestingConnection = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun saveDefaults(
        defaultProviderId: String? = null,
        defaultTtsModelId: String? = null,
        defaultVoiceId: String? = null,
        defaultEnhancerModelId: String? = null,
        defaultEnhancerInstruction: String? = null,
        defaultAudioFormat: String? = null
    ) {
        viewModelScope.launch {
            repository.saveAppDefaults(
                defaultProviderId,
                defaultTtsModelId,
                defaultVoiceId,
                defaultEnhancerModelId,
                defaultEnhancerInstruction,
                defaultAudioFormat
            )
            _uiState.update { it.copy(feedbackMessage = "Default preferences updated.") }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            refreshStorageInfo()
            _uiState.update { it.copy(feedbackMessage = "Cleared generated audio history and cache.") }
        }
    }

    fun generateBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            onReady(json)
        }
    }

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            repository.importBackupJson(json).fold(
                onSuccess = { summary ->
                    _uiState.update {
                        it.copy(
                            feedbackMessage = "Imported ${summary.projectsCount} projects, ${summary.presetsCount} presets, ${summary.dictionaryCount} dictionary rules."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Invalid backup file.") }
                }
            )
        }
    }

    fun clearDebugLogs() = repository.clearDebugLogs()

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }
}
