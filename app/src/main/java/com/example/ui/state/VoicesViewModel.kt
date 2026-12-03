package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.VoxMakerRepository
import com.example.domain.model.ModelInfo
import com.example.domain.model.ModelType
import com.example.domain.model.ProviderInfo
import com.example.domain.model.VoiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VoiceLibraryTab(val label: String) {
    ALL("All Voices"),
    FAVORITES("Favorites"),
    RECENT("Recent"),
    CLONED("Cloned")
}

data class VoicesUiState(
    val searchQuery: String = "",
    val selectedProviderFilter: String = "",
    val selectedLanguageFilter: String = "",
    val selectedGenderFilter: String = "",
    val activeTab: VoiceLibraryTab = VoiceLibraryTab.ALL,
    val compareVoiceA: VoiceInfo? = null,
    val compareVoiceB: VoiceInfo? = null,
    val isSyncing: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

class VoicesViewModel(private val repository: VoxMakerRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(VoicesUiState())
    val uiState: StateFlow<VoicesUiState> = _uiState.asStateFlow()

    val providers: StateFlow<List<ProviderInfo>> = repository.providers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val models: StateFlow<List<ModelInfo>> = repository.models
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVoices: StateFlow<List<VoiceInfo>> = repository.voices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredVoices: StateFlow<List<VoiceInfo>> = combine(allVoices, _uiState) { list, state ->
        val base = when (state.activeTab) {
            VoiceLibraryTab.ALL -> list
            VoiceLibraryTab.FAVORITES -> list.filter { it.isFavorite }
            VoiceLibraryTab.RECENT -> list.filter { it.lastUsedAt != null }.sortedByDescending { it.lastUsedAt }
            VoiceLibraryTab.CLONED -> list.filter { it.isCustomClone }
        }
        base.filter { v ->
            val q = state.searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                v.name.contains(q, ignoreCase = true) ||
                v.id.contains(q, ignoreCase = true) ||
                (v.language?.contains(q, ignoreCase = true) == true) ||
                v.providerId.contains(q, ignoreCase = true) ||
                v.tags.any { it.contains(q, ignoreCase = true) }

            val matchesProvider = state.selectedProviderFilter.isEmpty() ||
                v.providerId.equals(state.selectedProviderFilter, ignoreCase = true)

            val matchesLanguage = state.selectedLanguageFilter.isEmpty() ||
                (v.language?.contains(state.selectedLanguageFilter, ignoreCase = true) == true)

            val matchesGender = state.selectedGenderFilter.isEmpty() ||
                (v.gender?.equals(state.selectedGenderFilter, ignoreCase = true) == true)

            matchesQuery && matchesProvider && matchesLanguage && matchesGender
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState = repository.playbackState

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setProviderFilter(providerId: String) {
        _uiState.update { it.copy(selectedProviderFilter = if (it.selectedProviderFilter == providerId) "" else providerId) }
    }

    fun setLanguageFilter(language: String) {
        _uiState.update { it.copy(selectedLanguageFilter = if (it.selectedLanguageFilter == language) "" else language) }
    }

    fun setGenderFilter(gender: String) {
        _uiState.update { it.copy(selectedGenderFilter = if (it.selectedGenderFilter == gender) "" else gender) }
    }

    fun setActiveTab(tab: VoiceLibraryTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleFavorite(voice: VoiceInfo) {
        viewModelScope.launch {
            repository.toggleFavoriteVoice(voice.id, !voice.isFavorite)
        }
    }

    fun previewVoice(voice: VoiceInfo) {
        if (playbackState.value.previewVoiceId == voice.id && playbackState.value.isPlaying) {
            repository.audioPlayer.stop()
            return
        }
        val fallbackModel = models.value.firstOrNull {
            (it.id == voice.modelId || it.providerId == voice.providerId) &&
                (it.type == ModelType.TTS || it.type == ModelType.UNKNOWN)
        }
        viewModelScope.launch {
            repository.previewVoice(voice, fallbackModel).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Preview failed") }
            }
        }
    }

    fun setCompareVoice(voice: VoiceInfo) {
        _uiState.update { s ->
            when {
                s.compareVoiceA?.id == voice.id -> s.copy(compareVoiceA = null)
                s.compareVoiceB?.id == voice.id -> s.copy(compareVoiceB = null)
                s.compareVoiceA == null -> s.copy(compareVoiceA = voice)
                else -> s.copy(compareVoiceB = voice)
            }
        }
    }

    fun clearCompare() {
        _uiState.update { it.copy(compareVoiceA = null, compareVoiceB = null) }
    }

    fun refreshVoices() {
        _uiState.update { it.copy(isSyncing = true, errorMessage = null) }
        viewModelScope.launch {
            repository.refreshVoices().fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(isSyncing = false, feedbackMessage = "Synced ${list.size} voices from Gateway.")
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isSyncing = false, errorMessage = err.message ?: "Failed to refresh voices.")
                    }
                }
            )
        }
    }

    fun createCustomVoice(
        name: String,
        providerId: String,
        language: String,
        gender: String,
        description: String,
        sampleUri: Uri?,
        onCreated: (VoiceInfo) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createCustomVoice(name, providerId, language, gender, description, sampleUri).fold(
                onSuccess = { voice ->
                    _uiState.update { it.copy(feedbackMessage = "Created cloned voice \"${voice.name}\".") }
                    onCreated(voice)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to create custom voice.") }
                }
            )
        }
    }

    fun deleteCustomVoice(voiceId: String) {
        viewModelScope.launch {
            repository.deleteCustomVoice(voiceId)
            _uiState.update { it.copy(feedbackMessage = "Removed cloned voice.") }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }
}
