package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AudioPlaybackState
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@Composable
fun StudioMiniPlayer(
    state: AudioPlaybackState,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = state.activeJobId != null || state.isPreviewPlaying
    AnimatedVisibility(visible = visible, modifier = modifier) {
        val ext = LocalVoxMakerColors.current
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("studio_mini_player")
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onExpand),
            shape = RoundedCornerShape(16.dp),
            color = ext.surfaceElevated,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            tonalElevation = 6.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedEqualizerBars(isPlaying = state.isPlaying)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeTitle.ifBlank { "As Studio Audio" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val chunkBadge = if (state.totalChunks > 1) {
                            "Chunk ${state.currentChunkIndex + 1}/${state.totalChunks} • "
                        } else ""
                        Text(
                            text = "$chunkBadge${state.activeVoiceName} • ${formatDurationMs(state.currentPositionMs)} / ${formatDurationMs(state.chunkDurationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("mini_player_play_pause")
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (state.activeJobId != null) {
                        IconButton(
                            onClick = onExpand,
                            modifier = Modifier.testTag("mini_player_expand")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ExpandLess,
                                contentDescription = "Open full player"
                            )
                        }
                    } else {
                        IconButton(onClick = onStop) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Stop preview"
                            )
                        }
                    }
                }
                val progress = if (state.chunkDurationMs > 0) {
                    (state.currentPositionMs.toFloat() / state.chunkDurationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullAudioPlayerSheet(
    state: AudioPlaybackState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onJumpToChunk: (Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetVolume: (Float) -> Unit,
    onSetLoopA: () -> Unit = {},
    onSetLoopB: () -> Unit = {},
    onClearLoop: () -> Unit = {},
    onExportSubtitles: (Boolean) -> Unit = {},
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedEqualizerBars(isPlaying = state.isPlaying)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.activeTitle.ifBlank { "Audio Player" },
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.activeVoiceName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close player")
                }
            }

            if (state.totalChunks > 1) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Sequential Chunks (${state.currentChunkIndex + 1} of ${state.totalChunks})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (idx in 0 until state.totalChunks) {
                        FilterChip(
                            selected = idx == state.currentChunkIndex,
                            onClick = { onJumpToChunk(idx) },
                            label = { Text("Part ${idx + 1}", style = MonoCodeStyle) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Real Interactive Waveform Scrubber
            val duration = state.chunkDurationMs.coerceAtLeast(1L)
            val progressFraction = (state.currentPositionMs.coerceIn(0L, duration).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            val loopStartFrac = state.loopStartMs?.let { (it.toFloat() / duration.toFloat()).coerceIn(0f, 1f) }
            val loopEndFrac = state.loopEndMs?.let { (it.toFloat() / duration.toFloat()).coerceIn(0f, 1f) }
            WaveformSeekBar(
                peaks = state.waveformPeaks,
                progressFraction = progressFraction,
                loopStartFraction = loopStartFrac,
                loopEndFraction = loopEndFrac,
                onSeekFraction = { frac -> onSeekTo((frac * duration).toLong()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("player_seek_bar")
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDurationMs(state.currentPositionMs), style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatDurationMs(state.chunkDurationMs), style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))

            // A-B Loop Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Repeat, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(
                    selected = state.loopStartMs != null,
                    onClick = onSetLoopA,
                    label = {
                        Text(
                            text = state.loopStartMs?.let { "A ${formatDurationMs(it)}" } ?: "Set A",
                            style = MonoCodeStyle
                        )
                    },
                    modifier = Modifier.testTag("player_loop_a_chip")
                )
                FilterChip(
                    selected = state.loopEndMs != null,
                    onClick = onSetLoopB,
                    label = {
                        Text(
                            text = state.loopEndMs?.let { "B ${formatDurationMs(it)}" } ?: "Set B",
                            style = MonoCodeStyle
                        )
                    },
                    modifier = Modifier.testTag("player_loop_b_chip")
                )
                if (state.loopStartMs != null || state.loopEndMs != null) {
                    AssistChip(
                        onClick = onClearLoop,
                        label = { Text("Clear Loop") },
                        modifier = Modifier.testTag("player_loop_clear_chip")
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Transport Controls: Stop, Play/Pause, Regenerate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onStop,
                    shape = CircleShape,
                    modifier = Modifier.testTag("player_stop_button")
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = "Stop")
                    Spacer(Modifier.width(6.dp))
                    Text("Stop")
                }
                Spacer(Modifier.width(18.dp))
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("player_play_pause_button"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.width(18.dp))
                OutlinedButton(
                    onClick = onRegenerate,
                    shape = CircleShape,
                    modifier = Modifier.testTag("player_regenerate_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate")
                    Spacer(Modifier.width(6.dp))
                    Text("Redo")
                }
            }

            Spacer(Modifier.height(20.dp))

            // Playback Speed
            Text(
                text = "Playback Speed (${String.format("%.2fx", state.playbackSpeed)})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                    FilterChip(
                        selected = kotlin.math.abs(state.playbackSpeed - spd) < 0.01f,
                        onClick = { onSetSpeed(spd) },
                        label = { Text("${spd}x", style = MonoCodeStyle) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = "Volume",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(10.dp))
                Slider(
                    value = state.volume,
                    onValueChange = onSetVolume,
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_volume_slider")
                )
                Spacer(Modifier.width(8.dp))
                Text("${(state.volume * 100).toInt()}%", style = MonoCodeStyle)
            }

            Spacer(Modifier.height(16.dp))

            // Download, Subtitles & Share Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = { onExportSubtitles(false) },
                    leadingIcon = { Icon(Icons.Outlined.ClosedCaption, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Export .SRT") },
                    modifier = Modifier.testTag("player_export_srt_button")
                )
                AssistChip(
                    onClick = { onExportSubtitles(true) },
                    leadingIcon = { Icon(Icons.Outlined.ClosedCaption, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Export .VTT") },
                    modifier = Modifier.testTag("player_export_vtt_button")
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("player_share_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Share")
                }
                GradientPrimaryButton(
                    text = "Download",
                    icon = Icons.Outlined.Download,
                    onClick = onDownload,
                    modifier = Modifier.weight(1f),
                    testTag = "player_download_button"
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun WaveformSeekBar(
    peaks: List<Float>,
    progressFraction: Float,
    loopStartFraction: Float? = null,
    loopEndFraction: Float? = null,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.surfaceVariant
    val loopHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val loopMarkerColor = LocalVoxMakerColors.current.aiAccent
    val displayPeaks = if (peaks.isNotEmpty()) {
        peaks
    } else {
        List(48) { idx -> 0.25f + 0.45f * kotlin.math.abs(kotlin.math.sin(idx * 0.45f)) }
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            if (loopStartFraction != null && loopEndFraction != null && loopEndFraction > loopStartFraction) {
                val lx = loopStartFraction * w
                val rx = loopEndFraction * w
                drawRoundRect(
                    color = loopHighlightColor,
                    topLeft = Offset(lx, 2f),
                    size = Size(rx - lx, h - 4f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }

            val count = displayPeaks.size.coerceAtLeast(1)
            val slotW = w / count
            val barW = (slotW * 0.56f).coerceIn(2f, 10f)
            val maxBarH = h * 0.84f

            displayPeaks.forEachIndexed { index, rawAmp ->
                val amp = rawAmp.coerceIn(0.12f, 1f)
                val barH = maxBarH * amp
                val x = index * slotW + (slotW - barW) / 2f
                val y = (h - barH) / 2f
                val barFrac = (index + 0.5f) / count.toFloat()
                val color = if (barFrac <= progressFraction) activeColor else inactiveColor
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }

            loopStartFraction?.let { frac ->
                val ax = (frac * w).coerceIn(2f, w - 2f)
                drawLine(loopMarkerColor, Offset(ax, 0f), Offset(ax, h), strokeWidth = 3f)
            }
            loopEndFraction?.let { frac ->
                val bx = (frac * w).coerceIn(2f, w - 2f)
                drawLine(loopMarkerColor, Offset(bx, 0f), Offset(bx, h), strokeWidth = 3f)
            }
        }
    }
}
