package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.db.AudioChunkEntity
import com.example.data.local.db.GenerationJobEntity
import com.example.data.local.db.ProjectEntity
import com.example.domain.model.JobStatus
import com.example.ui.components.StudioSurfaceCard
import com.example.ui.components.VoxEmptyState
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatTimestamp
import com.example.ui.state.HistoryTab
import com.example.ui.state.HistoryViewModel
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onReopenProject: (ProjectEntity) -> Unit,
    onRegenerateScriptToStudio: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val chunks by viewModel.chunks.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val ext = LocalVoxMakerColors.current

    var pendingExportJobId by remember { mutableStateOf<String?>(null) }
    var pendingSubtitleJobId by remember { mutableStateOf<String?>(null) }
    var renameProjectTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val exportAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/*")
    ) { uri: Uri? ->
        val jId = pendingExportJobId
        if (uri != null && jId != null) {
            viewModel.exportJobAudio(jId, uri)
        }
        pendingExportJobId = null
    }

    val exportSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri: Uri? ->
        val jId = pendingSubtitleJobId
        if (uri != null && jId != null) {
            viewModel.exportJobSubtitles(jId, asVtt = false, uri = uri)
        }
        pendingSubtitleJobId = null
    }

    val exportVttLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri: Uri? ->
        val jId = pendingSubtitleJobId
        if (uri != null && jId != null) {
            viewModel.exportJobSubtitles(jId, asVtt = true, uri = uri)
        }
        pendingSubtitleJobId = null
    }

    val filteredJobs = remember(jobs, uiState.searchQuery) {
        val q = uiState.searchQuery.trim()
        if (q.isEmpty()) jobs
        else jobs.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.voiceName.contains(q, ignoreCase = true) ||
                it.fullScript.contains(q, ignoreCase = true)
        }
    }

    val filteredProjects = remember(projects, uiState.searchQuery) {
        val q = uiState.searchQuery.trim()
        if (q.isEmpty()) projects
        else projects.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.originalScript.contains(q, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            AnimatedVisibility(visible = uiState.errorMessage != null || uiState.feedbackMessage != null) {
                val isErr = uiState.errorMessage != null
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isErr) ext.dangerContainer else ext.successContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.errorMessage ?: uiState.feedbackMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isErr) ext.danger else ext.success,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearMessages() }) { Text("OK") }
                    }
                }
            }

            SecondaryTabRow(selectedTabIndex = uiState.activeTab.ordinal) {
                HistoryTab.entries.forEach { tab ->
                    Tab(
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.setTab(tab) },
                        text = { Text(tab.label) },
                        modifier = Modifier.testTag("history_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Search history or saved projects...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            Spacer(Modifier.height(10.dp))

            when (uiState.activeTab) {
                HistoryTab.AUDIO_HISTORY -> {
                    if (filteredJobs.isEmpty()) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            VoxEmptyState(
                                icon = Icons.Outlined.History,
                                title = "No Generated Audio Yet",
                                subtitle = "Audio you synthesize in Studio will be saved locally here for sequential playback, sharing, and download."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(filteredJobs, key = { it.id }) { job ->
                                val jobChunks = chunks.filter { it.jobId == job.id }.sortedBy { it.chunkIndex }
                                AudioJobHistoryCard(
                                    job = job,
                                    chunks = jobChunks,
                                    onPlayJob = { idx -> viewModel.playJob(job.id, idx) },
                                    onRetryJob = { viewModel.retryJob(job) },
                                    onCancelJob = { viewModel.cancelJob(job.id) },
                                    onRegenerateChunk = { chunk -> viewModel.regenerateChunk(chunk) },
                                    onLoadInStudio = { onRegenerateScriptToStudio(job.title, job.fullScript) },
                                    onDownload = {
                                        pendingExportJobId = job.id
                                        val safeName = job.title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "as_studio_audio" }
                                        exportAudioLauncher.launch("$safeName.${job.audioFormat}")
                                    },
                                    onExportSrt = {
                                        pendingSubtitleJobId = job.id
                                        val safeName = job.title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "as_studio_subtitles" }
                                        exportSrtLauncher.launch("$safeName.srt")
                                    },
                                    onExportVtt = {
                                        pendingSubtitleJobId = job.id
                                        val safeName = job.title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "as_studio_subtitles" }
                                        exportVttLauncher.launch("$safeName.vtt")
                                    },
                                    onShare = {
                                        viewModel.prepareShareUri(job.id) { uri, mime ->
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = mime
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Audio"))
                                        }
                                    },
                                    onDelete = { viewModel.deleteJob(job.id) }
                                )
                            }
                        }
                    }
                }
                HistoryTab.PROJECTS -> {
                    if (filteredProjects.isEmpty()) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            VoxEmptyState(
                                icon = Icons.Outlined.FolderOpen,
                                title = "No Saved Projects",
                                subtitle = "Tap the bookmark icon in Studio to save scripts, speaker mappings, and enhanced versions locally."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(filteredProjects, key = { it.id }) { proj ->
                                ProjectCard(
                                    project = proj,
                                    onOpen = { onReopenProject(proj) },
                                    onRename = { renameProjectTarget = proj },
                                    onDelete = { viewModel.deleteProject(proj.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renameProjectTarget?.let { proj ->
        var newTitle by remember(proj.id) { mutableStateOf(proj.title) }
        AlertDialog(
            onDismissRequest = { renameProjectTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Project Title") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameProject(proj.id, newTitle)
                    renameProjectTarget = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameProjectTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AudioJobHistoryCard(
    job: GenerationJobEntity,
    chunks: List<AudioChunkEntity>,
    onPlayJob: (Int) -> Unit,
    onRetryJob: () -> Unit,
    onCancelJob: () -> Unit,
    onRegenerateChunk: (AudioChunkEntity) -> Unit,
    onLoadInStudio: () -> Unit,
    onDownload: () -> Unit,
    onExportSrt: () -> Unit,
    onExportVtt: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val ext = LocalVoxMakerColors.current
    val statusColor = when (job.status) {
        JobStatus.COMPLETED.name -> ext.success
        JobStatus.FAILED.name, JobStatus.CANCELLED.name -> ext.danger
        else -> MaterialTheme.colorScheme.primary
    }

    StudioSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_job_card_${job.id}"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(job.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${job.voiceName} • ${job.audioFormat.uppercase()} • ${formatTimestamp(job.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                val (statusLabel, statusBg) = when (job.status) {
                    JobStatus.COMPLETED.name -> "Ready • ${job.totalChunks} part${if (job.totalChunks > 1) "s" else ""}" to ext.successContainer
                    JobStatus.FAILED.name -> "Failed" to ext.dangerContainer
                    JobStatus.CANCELLED.name -> "Cancelled" to ext.dangerContainer
                    JobStatus.GENERATING.name -> "Generating ${job.completedChunks}/${job.totalChunks}" to MaterialTheme.colorScheme.surfaceVariant
                    else -> "Queued" to MaterialTheme.colorScheme.surfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (job.completedChunks > 0) {
                IconButton(onClick = { onPlayJob(0) }) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Play audio", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
            if (job.status == JobStatus.GENERATING.name || job.status == JobStatus.QUEUED.name) {
                IconButton(onClick = onCancelJob) {
                    Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = ext.danger, modifier = Modifier.size(18.dp))
                }
            } else if (job.status == JobStatus.FAILED.name || job.status == JobStatus.CANCELLED.name) {
                IconButton(onClick = onRetryJob) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Retry", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = "Toggle chunks & actions",
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (job.status == JobStatus.GENERATING.name && job.totalChunks > 0) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { job.completedChunks.toFloat() / job.totalChunks.toFloat() },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!job.errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(job.errorMessage, style = MaterialTheme.typography.bodySmall, color = ext.danger)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (job.completedChunks > 0) {
                IconButton(onClick = onDownload) {
                    Icon(Icons.Outlined.Download, contentDescription = "Download audio", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share audio", modifier = Modifier.size(18.dp))
                }
                TextButton(
                    onClick = onExportSrt,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text("SRT", style = MonoCodeStyle)
                }
                TextButton(
                    onClick = onExportVtt,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text("VTT", style = MonoCodeStyle)
                }
            }
            TextButton(
                onClick = onLoadInStudio,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text("Reopen")
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = ext.danger, modifier = Modifier.size(18.dp))
            }
        }

        AnimatedVisibility(visible = expanded && chunks.isNotEmpty()) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                chunks.forEach { chunk ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chunk ${chunk.chunkIndex + 1} • ${chunk.status} • ${formatDurationMs(chunk.durationMs)}",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = chunk.chunkText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!chunk.localFilePath.isNullOrBlank()) {
                            IconButton(onClick = { onPlayJob(chunk.chunkIndex) }) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = "Play chunk", modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { onRegenerateChunk(chunk) }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate chunk", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectEntity,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalVoxMakerColors.current
    StudioSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(project.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Updated ${formatTimestamp(project.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Outlined.Edit, contentDescription = "Rename project")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete project", tint = ext.danger)
            }
        }
        Spacer(Modifier.height(6.dp))
        val preview = (if (project.useEnhancedScript && project.enhancedScript.isNotBlank()) project.enhancedScript else project.originalScript)
        Text(
            text = preview.ifBlank { "Empty script" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpen,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Open in Studio")
        }
    }
}
