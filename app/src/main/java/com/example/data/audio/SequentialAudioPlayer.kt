package com.example.data.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.example.data.local.db.AudioChunkEntity
import com.example.domain.model.AudioPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SequentialAudioPlayer(
    private val audioFileStore: AudioFileStore? = null
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressTickerJob: Job? = null
    private var waveformJob: Job? = null
    private var currentPlaylist: List<AudioChunkEntity> = emptyList()

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun playJobChunks(
        jobId: String,
        title: String,
        voiceName: String,
        chunks: List<AudioChunkEntity>,
        startIndex: Int = 0
    ) {
        val playable = chunks.filter { !it.localFilePath.isNullOrBlank() }.sortedBy { it.chunkIndex }
        if (playable.isEmpty()) {
            _state.update { it.copy(errorMessage = "No generated audio files available to play.") }
            return
        }
        currentPlaylist = playable
        val safeIdx = startIndex.coerceIn(0, playable.lastIndex)
        _state.update {
            it.copy(
                activeJobId = jobId,
                activeTitle = title,
                activeVoiceName = voiceName,
                totalChunks = playable.size,
                currentChunkIndex = safeIdx,
                isPreviewPlaying = false,
                previewVoiceId = null,
                errorMessage = null
            )
        }
        startChunkPlayback(safeIdx)
    }

    fun playVoicePreview(voiceId: String, voiceName: String, previewUrl: String) {
        stopInternal()
        currentPlaylist = emptyList()
        _state.update {
            it.copy(
                activeJobId = null,
                activeTitle = "Preview: $voiceName",
                activeVoiceName = voiceName,
                isBuffering = true,
                isPlaying = false,
                isPreviewPlaying = true,
                previewVoiceId = voiceId,
                currentChunkIndex = 0,
                totalChunks = 1,
                currentPositionMs = 0L,
                chunkDurationMs = 0L,
                errorMessage = null
            )
        }
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(previewUrl)
                setOnPreparedListener { player ->
                    applyPlayerSettings(player)
                    player.start()
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = true,
                            chunkDurationMs = player.duration.toLong().coerceAtLeast(0L)
                        )
                    }
                    startProgressTicker()
                }
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, what, extra ->
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            isPreviewPlaying = false,
                            previewVoiceId = null,
                            errorMessage = "Preview playback error ($what/$extra)"
                        )
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    isPreviewPlaying = false,
                    previewVoiceId = null,
                    errorMessage = e.message ?: "Unable to preview voice"
                )
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) {
            mp.pause()
            _state.update { it.copy(isPlaying = false) }
            progressTickerJob?.cancel()
        } else {
            applyPlayerSettings(mp)
            mp.start()
            _state.update { it.copy(isPlaying = true) }
            startProgressTicker()
        }
    }

    fun stop() {
        stopInternal()
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isPreviewPlaying = false,
                previewVoiceId = null,
                currentPositionMs = 0L
            )
        }
    }

    fun clearSession() {
        stopInternal()
        currentPlaylist = emptyList()
        _state.value = AudioPlaybackState()
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, mp.duration.toLong().coerceAtLeast(0L))
        mp.seekTo(clamped.toInt())
        _state.update { it.copy(currentPositionMs = clamped) }
    }

    fun jumpToChunk(index: Int) {
        if (index in currentPlaylist.indices) {
            startChunkPlayback(index)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = clamped) }
        mediaPlayer?.let { applyPlayerSettings(it) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        mediaPlayer?.setVolume(clamped, clamped)
    }

    fun setLoopPointA(posMs: Long? = null) {
        val cur = (posMs ?: _state.value.currentPositionMs).coerceAtLeast(0L)
        _state.update { s ->
            val end = s.loopEndMs?.takeIf { it > cur + 200L }
            s.copy(loopStartMs = cur, loopEndMs = end)
        }
    }

    fun setLoopPointB(posMs: Long? = null) {
        val cur = (posMs ?: _state.value.currentPositionMs).coerceAtLeast(0L)
        _state.update { s ->
            val start = s.loopStartMs ?: 0L
            if (cur <= start + 200L) {
                s.copy(loopStartMs = 0L, loopEndMs = cur.coerceAtLeast(250L))
            } else {
                s.copy(loopStartMs = start, loopEndMs = cur)
            }
        }
    }

    fun clearLoop() {
        _state.update { it.copy(loopStartMs = null, loopEndMs = null) }
    }

    private fun startChunkPlayback(index: Int) {
        stopInternal()
        val chunk = currentPlaylist.getOrNull(index) ?: return
        val path = chunk.localFilePath ?: return

        _state.update {
            it.copy(
                currentChunkIndex = index,
                isBuffering = true,
                isPlaying = false,
                currentPositionMs = 0L,
                chunkDurationMs = chunk.durationMs,
                waveformPeaks = emptyList(),
                loopStartMs = null,
                loopEndMs = null,
                errorMessage = null
            )
        }
        waveformJob?.cancel()
        if (audioFileStore != null) {
            waveformJob = scope.launch {
                val peaks = audioFileStore.extractWaveformPeaks(path, barCount = 56)
                if (_state.value.currentChunkIndex == index && peaks.isNotEmpty()) {
                    _state.update { it.copy(waveformPeaks = peaks) }
                }
            }
        }

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(path)
                setOnPreparedListener { player ->
                    applyPlayerSettings(player)
                    player.start()
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = true,
                            chunkDurationMs = player.duration.toLong().coerceAtLeast(0L)
                        )
                    }
                    startProgressTicker()
                }
                setOnCompletionListener {
                    val nextIdx = index + 1
                    if (nextIdx < currentPlaylist.size) {
                        startChunkPlayback(nextIdx)
                    } else {
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                currentPositionMs = it.chunkDurationMs
                            )
                        }
                        progressTickerJob?.cancel()
                    }
                }
                setOnErrorListener { _, what, extra ->
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            errorMessage = "Audio playback error ($what/$extra)"
                        )
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = e.message ?: "Audio playback failed"
                )
            }
        }
    }

    private fun applyPlayerSettings(player: MediaPlayer) {
        val vol = _state.value.volume
        player.setVolume(vol, vol)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = PlaybackParams().apply {
                    speed = _state.value.playbackSpeed
                }
                player.playbackParams = params
            }
        }
    }

    private fun startProgressTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && _state.value.isPlaying) {
                    runCatching {
                        val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                        val dur = mp.duration.toLong().coerceAtLeast(_state.value.chunkDurationMs)
                        val loopA = _state.value.loopStartMs
                        val loopB = _state.value.loopEndMs
                        if (loopA != null && loopB != null && loopB > loopA && pos >= loopB) {
                            mp.seekTo(loopA.toInt())
                            _state.update { it.copy(currentPositionMs = loopA, chunkDurationMs = dur) }
                        } else {
                            _state.update { it.copy(currentPositionMs = pos, chunkDurationMs = dur) }
                        }
                    }
                }
                delay(120L)
            }
        }
    }

    private fun stopInternal() {
        progressTickerJob?.cancel()
        progressTickerJob = null
        waveformJob?.cancel()
        waveformJob = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
    }
}
