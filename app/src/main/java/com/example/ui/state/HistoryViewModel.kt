package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.db.AudioChunkEntity
import com.example.data.local.db.GenerationJobEntity
import com.example.data.local.db.ProjectEntity
import com.example.data.repository.VoxMakerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HistoryTab(val label: String) {
    AUDIO_HISTORY("Generated Audio"),
    PROJECTS("Saved Projects")
}

data class HistoryUiState(
    val activeTab: HistoryTab = HistoryTab.AUDIO_HISTORY,
    val searchQuery: String = "",
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

class HistoryViewModel(private val repository: VoxMakerRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    val jobs: StateFlow<List<GenerationJobEntity>> = repository.generationJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chunks: StateFlow<List<AudioChunkEntity>> = repository.allChunks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val models = repository.models
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState = repository.playbackState

    fun setTab(tab: HistoryTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun playJob(jobId: String, startChunkIndex: Int = 0) {
        viewModelScope.launch { repository.playJob(jobId, startChunkIndex) }
    }

    fun cancelJob(jobId: String) = repository.cancelJob(jobId)

    fun retryJob(job: GenerationJobEntity) {
        val model = models.value.firstOrNull { it.id == job.modelId }
        repository.retryJob(job.id, model)
    }

    fun regenerateChunk(chunk: AudioChunkEntity) {
        val job = jobs.value.firstOrNull { it.id == chunk.jobId }
        val model = models.value.firstOrNull { it.id == job?.modelId }
        repository.regenerateSingleChunk(chunk.id, model)
    }

    fun deleteJob(jobId: String) {
        viewModelScope.launch {
            repository.deleteJob(jobId)
            _uiState.update { it.copy(feedbackMessage = "Deleted audio item.") }
        }
    }

    fun renameProject(projectId: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.renameProject(projectId, newTitle.trim())
            _uiState.update { it.copy(feedbackMessage = "Renamed project.") }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            _uiState.update { it.copy(feedbackMessage = "Deleted project.") }
        }
    }

    fun exportJobAudio(jobId: String, uri: Uri) {
        viewModelScope.launch {
            repository.exportJobAudioToUri(jobId, uri).fold(
                onSuccess = {
                    _uiState.update { it.copy(feedbackMessage = "Audio exported successfully.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Export failed.") }
                }
            )
        }
    }

    fun exportJobSubtitles(jobId: String, asVtt: Boolean, uri: Uri) {
        viewModelScope.launch {
            repository.exportJobSubtitlesToUri(jobId, asVtt, uri).fold(
                onSuccess = {
                    val label = if (asVtt) "VTT" else "SRT"
                    _uiState.update { it.copy(feedbackMessage = "$label subtitles exported successfully.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Subtitle export failed.") }
                }
            )
        }
    }

    fun prepareShareUri(jobId: String, onReady: (Uri, String) -> Unit) {
        viewModelScope.launch {
            val job = jobs.value.firstOrNull { it.id == jobId }
            repository.createShareAudioUri(jobId).fold(
                onSuccess = { uri ->
                    val mime = when (job?.audioFormat?.lowercase()) {
                        "wav" -> "audio/wav"
                        "ogg" -> "audio/ogg"
                        else -> "audio/mpeg"
                    }
                    onReady(uri, mime)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Share failed.") }
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }
}
