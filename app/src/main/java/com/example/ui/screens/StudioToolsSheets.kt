package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.JobStatus
import com.example.domain.model.VoiceInfo
import com.example.ui.components.StudioSurfaceCard
import com.example.ui.components.VoxEmptyState
import com.example.ui.components.formatTimestamp
import com.example.ui.state.StudioViewModel
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioToolsHubSheet(
    viewModel: StudioViewModel,
    voices: List<VoiceInfo>,
    onExportTxt: () -> Unit,
    onOpenQueue: () -> Unit,
    onDismiss: () -> Unit,
    initialSubDialog: String? = null
) {
    var activeSubDialog by remember(initialSubDialog) { mutableStateOf(initialSubDialog) }

    if (initialSubDialog == null) {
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Studio Tools & Utilities", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close") }
            }

            ListItem(
                headlineContent = { Text("Multi-Speaker & Character Voices") },
                supportingContent = { Text("Assign unique voices to Speaker: lines") },
                leadingContent = { Icon(Icons.Outlined.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.testTag("tool_multi_speaker"),
                trailingContent = {
                    TextButton(onClick = { activeSubDialog = "multispeaker" }) { Text("Open") }
                }
            )
            ListItem(
                headlineContent = { Text("Find & Replace") },
                supportingContent = { Text("Search and replace words across active script") },
                leadingContent = { Icon(Icons.Outlined.FindReplace, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = { activeSubDialog = "findreplace" }) { Text("Open") }
                }
            )
            ListItem(
                headlineContent = { Text("Separate Paragraphs") },
                supportingContent = { Text("Format clean double-spaced paragraphs for chunking") },
                leadingContent = { Icon(Icons.Outlined.FormatListNumbered, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = {
                        viewModel.separateParagraphs()
                        onDismiss()
                    }) { Text("Run") }
                }
            )
            ListItem(
                headlineContent = { Text("AI Translation") },
                supportingContent = { Text("Translate script while keeping expression tags") },
                leadingContent = { Icon(Icons.Outlined.Translate, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = { activeSubDialog = "translate" }) { Text("Translate") }
                }
            )
            ListItem(
                headlineContent = { Text("AI Text Correction") },
                supportingContent = { Text("Fix spelling & punctuation for cleaner speech") },
                leadingContent = { Icon(Icons.Outlined.Spellcheck, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = {
                        viewModel.correctActiveScript()
                        onDismiss()
                    }) { Text("Fix") }
                }
            )
            ListItem(
                headlineContent = { Text("Pronunciation Dictionary") },
                supportingContent = { Text("Custom phonetic/word replacements before TTS") },
                leadingContent = { Icon(Icons.Outlined.Spellcheck, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = { activeSubDialog = "dictionary" }) { Text("Manage") }
                }
            )
            ListItem(
                headlineContent = { Text("Script Templates") },
                supportingContent = { Text("Load dialogue, podcast, or narration templates") },
                leadingContent = { Icon(Icons.Outlined.Description, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = { activeSubDialog = "templates" }) { Text("Browse") }
                }
            )
            ListItem(
                headlineContent = { Text("Generation Queue Manager") },
                supportingContent = { Text("Monitor, cancel, or retry queued TTS jobs") },
                leadingContent = { Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = onOpenQueue) { Text("Open") }
                }
            )
            ListItem(
                headlineContent = { Text("Export Script as TXT") },
                supportingContent = { Text("Save active script to device files") },
                leadingContent = { Icon(Icons.Outlined.SaveAlt, contentDescription = null) },
                trailingContent = {
                    TextButton(onClick = {
                        onExportTxt()
                        onDismiss()
                    }) { Text("Export") }
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }
    }

    val closeOrBack: () -> Unit = {
        if (initialSubDialog != null) onDismiss() else activeSubDialog = null
    }

    when (activeSubDialog) {
        "findreplace" -> FindReplaceDialog(
            onApply = { find, replace, ignoreCase ->
                viewModel.findAndReplace(find, replace, ignoreCase)
                closeOrBack()
            },
            onDismiss = closeOrBack
        )
        "translate" -> TranslateDialog(
            onTranslate = { lang ->
                viewModel.translateActiveScript(lang)
                activeSubDialog = null
                onDismiss()
            },
            onDismiss = closeOrBack
        )
        "dictionary" -> PronunciationDictionaryDialog(
            viewModel = viewModel,
            onDismiss = closeOrBack
        )
        "templates" -> ScriptTemplatesDialog(
            viewModel = viewModel,
            onDismiss = {
                activeSubDialog = null
                onDismiss()
            }
        )
        "multispeaker" -> MultiSpeakerDialog(
            viewModel = viewModel,
            voices = voices,
            onDismiss = closeOrBack
        )
    }
}

@Composable
private fun FindReplaceDialog(
    onApply: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    var ignoreCase by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find & Replace") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = find, onValueChange = { find = it }, label = { Text("Find") }, singleLine = true)
                OutlinedTextField(value = replace, onValueChange = { replace = it }, label = { Text("Replace with") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ignoreCase, onCheckedChange = { ignoreCase = it })
                    Text("Ignore case")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(find, replace, ignoreCase) }) { Text("Replace All") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TranslateDialog(
    onTranslate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var targetLang by remember { mutableStateOf("English") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Translate Script with AI") },
        text = {
            OutlinedTextField(
                value = targetLang,
                onValueChange = { targetLang = it },
                label = { Text("Target Language (e.g. Bengali, English, Spanish)") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onTranslate(targetLang.ifBlank { "English" }) }) { Text("Translate") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PronunciationDictionaryDialog(
    viewModel: StudioViewModel,
    onDismiss: () -> Unit
) {
    val rules by viewModel.pronunciationRules.collectAsStateWithLifecycle()
    var word by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pronunciation Dictionary") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = word,
                        onValueChange = { word = it },
                        label = { Text("Word") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = replacement,
                        onValueChange = { replacement = it },
                        label = { Text("Spoken As") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        viewModel.upsertPronunciationRule(word, replacement)
                        word = ""
                        replacement = ""
                    }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add rule")
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (rules.isEmpty()) {
                    Text("No custom pronunciation rules yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    rules.forEach { rule ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = rule.isEnabled,
                                onCheckedChange = { viewModel.togglePronunciationRule(rule) }
                            )
                            Text(
                                text = "${rule.word} → ${rule.replacement}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.deletePronunciationRule(rule.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete rule", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun ScriptTemplatesDialog(
    viewModel: StudioViewModel,
    onDismiss: () -> Unit
) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Script Templates") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                templates.forEach { tpl ->
                    StudioSurfaceCard(
                        onClick = {
                            viewModel.applyTemplate(tpl)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Text(tpl.title, style = MaterialTheme.typography.titleSmall)
                        Text(tpl.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(tpl.content.take(90), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultiSpeakerDialog(
    viewModel: StudioViewModel,
    voices: List<VoiceInfo>,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Multi-Speaker Dialogue") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Enable Multi-Speaker Mode", modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.multiSpeakerMode,
                        onCheckedChange = { viewModel.setMultiSpeakerMode(it) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.detectSpeakersFromScript() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Detect Speakers (Speaker: line)")
                }
                Spacer(Modifier.height(10.dp))
                if (state.speakerAssignments.isEmpty()) {
                    Text(
                        "No speakers detected. Format lines as 'Name: dialogue' in your script.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.speakerAssignments.forEach { assign ->
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            OutlinedTextField(
                                value = assign.voiceName.ifBlank { "Default Voice" },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Speaker: ${assign.speakerName}") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                voices.take(60).forEach { v ->
                                    DropdownMenuItem(
                                        text = { Text("${v.name} (${v.providerId})") },
                                        onClick = {
                                            viewModel.assignSpeakerVoice(assign.speakerName, v)
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerationQueueSheet(
    viewModel: StudioViewModel,
    onDismiss: () -> Unit
) {
    val jobs by viewModel.generationJobs.collectAsStateWithLifecycle()
    val ext = LocalVoxMakerColors.current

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Generation Queue Manager", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close") }
            }
            Spacer(Modifier.height(10.dp))

            if (jobs.isEmpty()) {
                VoxEmptyState(
                    icon = Icons.AutoMirrored.Outlined.QueueMusic,
                    title = "Queue is Empty",
                    subtitle = "Generated TTS jobs and multi-chunk progress will appear here."
                )
            } else {
                jobs.take(25).forEach { job ->
                    val statusColor = when (job.status) {
                        JobStatus.COMPLETED.name -> ext.success
                        JobStatus.FAILED.name, JobStatus.CANCELLED.name -> ext.danger
                        else -> MaterialTheme.colorScheme.primary
                    }
                    StudioSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(job.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${job.voiceName} • ${job.completedChunks}/${job.totalChunks} chunks • ${formatTimestamp(job.createdAt)}",
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = job.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }
                            if (job.status == JobStatus.GENERATING.name || job.status == JobStatus.QUEUED.name) {
                                IconButton(onClick = { viewModel.cancelJob(job.id) }) {
                                    Icon(Icons.Outlined.Cancel, contentDescription = "Cancel job", tint = ext.danger)
                                }
                            } else if (job.status == JobStatus.FAILED.name || job.status == JobStatus.CANCELLED.name) {
                                IconButton(onClick = { viewModel.retryJob(job.id) }) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Retry job", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (job.completedChunks > 0) {
                                IconButton(onClick = {
                                    viewModel.playJob(job.id)
                                    onDismiss()
                                }) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Play audio", tint = MaterialTheme.colorScheme.primary)
                                }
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
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun SaveProjectDialog(
    initialTitle: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Local Project") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Project Title") },
                singleLine = true,
                modifier = Modifier.testTag("save_project_title_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title) },
                modifier = Modifier.testTag("save_project_confirm_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddCustomExpressionDialog(
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("[dramatic]") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Expression Tag") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset Label") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Expression Tag (e.g. [dramatic])") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, tag) }) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
