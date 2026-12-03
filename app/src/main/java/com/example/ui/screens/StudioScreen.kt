package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.DefaultStudioContent
import com.example.domain.model.JobStatus
import com.example.domain.model.ScriptTools
import com.example.ui.components.formatDurationMs
import com.example.ui.state.StudioViewModel
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    initialOpenAiPanel: Boolean = false,
    onConsumeInitialAiPanel: () -> Unit = {},
    onOpenVoiceLibrary: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val ttsModels by viewModel.ttsModels.collectAsStateWithLifecycle()
    val textModels by viewModel.textModels.collectAsStateWithLifecycle()
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val jobs by viewModel.generationJobs.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val pronunciationRules by viewModel.pronunciationRules.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val ext = LocalVoxMakerColors.current

    var showAutoTagPopup by remember { mutableStateOf(false) }
    var showAiInlineBar by remember { mutableStateOf(false) }
    var aiModeWriteScript by remember { mutableStateOf(false) }
    var aiSelectedStyle by remember { mutableStateOf("Product Ad") }
    var showEnhancerAdvancedSheet by remember { mutableStateOf(false) }
    var showTtsSettingsSheet by remember { mutableStateOf(false) }
    var showVoicePickerSheet by remember { mutableStateOf(false) }
    var showModelPickerSheet by remember { mutableStateOf(false) }
    var showProviderPickerSheet by remember { mutableStateOf(false) }
    var toolsSheetInitialDialog by remember { mutableStateOf<String?>(null) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSaveProjectDialog by remember { mutableStateOf(false) }
    var showAddExpressionDialog by remember { mutableStateOf(false) }
    var showEditorMoreMenu by remember { mutableStateOf(false) }

    var tagSearchQuery by remember { mutableStateOf("") }
    var customPauseSec by remember { mutableStateOf("1.5") }
    var aiPromptText by remember { mutableStateOf("") }

    val enabledPronunciationPairs = remember(pronunciationRules) {
        pronunciationRules.filter { it.isEnabled }.map { it.word to it.replacement }
    }
    val pronunciationMatchRanges = remember(state.activeScript, enabledPronunciationPairs) {
        ScriptTools.findPronunciationMatches(state.activeScript, enabledPronunciationPairs)
    }

    LaunchedEffect(initialOpenAiPanel) {
        if (initialOpenAiPanel) {
            showAiInlineBar = true
            showAutoTagPopup = false
            onConsumeInitialAiPanel()
        }
    }

    val txtImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { imported ->
                viewModel.updateActiveScript(imported)
            }
        }
    }

    val txtExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(state.activeScript)
                }
            }
        }
    }

    val selectedProvider = providers.firstOrNull { it.id == state.selectedProviderId }
    val selectedModel = ttsModels.firstOrNull { it.id == state.selectedModelId }
    val selectedVoice = voices.firstOrNull { it.id == state.selectedVoiceId }
    val activeJobs = jobs.filter { it.status == JobStatus.QUEUED.name || it.status == JobStatus.GENERATING.name }
    val customExpressionTags = presets.filter { it.type == "EXPRESSION_TAG" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .align(Alignment.TopCenter)
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // 1. Clean Top Selector Pills (Voice, Model, Provider + Minimal Icon Actions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Voice Pill (ElevenLabs style)
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier
                            .testTag("studio_voice_pill")
                            .clip(CircleShape)
                            .clickable { showVoicePickerSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF334155), Color(0xFF94A3B8))
                                        )
                                    )
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = selectedVoice?.name ?: "Select voice",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(3.dp))
                            Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }

                    // Model Pill
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier
                            .testTag("studio_model_pill")
                            .clip(CircleShape)
                            .clickable { showModelPickerSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedModel?.name ?: "Model",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(3.dp))
                            Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // Provider Pill (if multiple)
                    if (providers.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier
                                .testTag("studio_provider_pill")
                                .clip(CircleShape)
                                .clickable { showProviderPickerSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedProvider?.name ?: "Provider",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { showSaveProjectDialog = true },
                    modifier = Modifier.testTag("studio_save_project_button")
                ) {
                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save Project", modifier = Modifier.size(19.dp))
                }
                Box {
                    IconButton(
                        onClick = { showEditorMoreMenu = true },
                        modifier = Modifier.testTag("studio_tools_button")
                    ) {
                        Icon(Icons.Outlined.MoreHoriz, contentDescription = "Script Actions & Tools", modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(
                        expanded = showEditorMoreMenu,
                        onDismissRequest = { showEditorMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Undo") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Undo, null, modifier = Modifier.size(18.dp)) },
                            enabled = state.canUndo,
                            onClick = {
                                showEditorMoreMenu = false
                                viewModel.undo()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Redo") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Redo, null, modifier = Modifier.size(18.dp)) },
                            enabled = state.canRedo,
                            onClick = {
                                showEditorMoreMenu = false
                                viewModel.redo()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Paste") },
                            leadingIcon = { Icon(Icons.Outlined.ContentPaste, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showEditorMoreMenu = false
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (clip.isNotBlank()) viewModel.pasteScript(clip)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import TXT") },
                            leadingIcon = { Icon(Icons.Outlined.FileOpen, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showEditorMoreMenu = false
                                txtImportLauncher.launch(arrayOf("text/plain", "text/*"))
                            }
                        )
                        if (state.activeScript.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("Copy Script") },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showEditorMoreMenu = false
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Script", state.activeScript))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Script") },
                                leadingIcon = { Icon(Icons.Outlined.Clear, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showEditorMoreMenu = false
                                    viewModel.clearScript()
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Multi-Speaker") },
                            leadingIcon = { Icon(Icons.Outlined.Groups, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showEditorMoreMenu = false
                                toolsSheetInitialDialog = "multispeaker"
                                showToolsSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Pronunciation") },
                            leadingIcon = { Icon(Icons.Outlined.Spellcheck, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showEditorMoreMenu = false
                                toolsSheetInitialDialog = "dictionary"
                                showToolsSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Templates") },
                            leadingIcon = { Icon(Icons.Outlined.Description, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showEditorMoreMenu = false
                                toolsSheetInitialDialog = "templates"
                                showToolsSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("All Studio Tools") },
                            leadingIcon = { Icon(Icons.Outlined.Tune, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showEditorMoreMenu = false
                                toolsSheetInitialDialog = null
                                showToolsSheet = true
                            }
                        )
                    }
                }
            }

            // Feedback / Error Pill
            AnimatedVisibility(visible = state.errorMessage != null || state.feedbackMessage != null) {
                val isError = state.errorMessage != null
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isError) ext.dangerContainer else ext.successContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.errorMessage ?: state.feedbackMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) ext.danger else ext.success,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearMessages() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Active Generation Progress
            activeJobs.firstOrNull()?.let { job ->
                val progress = if (job.totalChunks > 0) job.completedChunks.toFloat() / job.totalChunks.toFloat() else 0f
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clickable { showQueueSheet = true }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${job.completedChunks}/${job.totalChunks}",
                                style = MonoCodeStyle,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.cancelJob(job.id) }) { Text("Cancel") }
                        }
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Original / Enhanced Switcher when enhanced script exists
            AnimatedVisibility(visible = state.enhancedScript.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !state.useEnhancedScript,
                        onClick = { viewModel.switchScriptMode(false) },
                        label = { Text("Original") },
                        modifier = Modifier.testTag("script_mode_original")
                    )
                    FilterChip(
                        selected = state.useEnhancedScript,
                        onClick = { viewModel.switchScriptMode(true) },
                        label = { Text("Enhanced") },
                        modifier = Modifier.testTag("script_mode_enhanced")
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showEnhancerAdvancedSheet = true }) {
                        Text("Compare")
                    }
                }
            }

            // 2. Clean Borderless Writing Canvas (100% ElevenLabs Screenshot 2 style)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    val dictHighlightBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    val dictHighlightFg = MaterialTheme.colorScheme.primary
                    val pronunciationTransformation = remember(pronunciationMatchRanges, dictHighlightBg, dictHighlightFg) {
                        PronunciationHighlightTransformation(
                            ranges = pronunciationMatchRanges,
                            highlightBg = dictHighlightBg,
                            highlightColor = dictHighlightFg
                        )
                    }
                    TextField(
                        value = state.activeScript,
                        onValueChange = { viewModel.updateActiveScript(it) },
                        visualTransformation = pronunciationTransformation,
                        placeholder = {
                            Text(
                                text = "Type your text with audio tags like [laughing] or [pause 1.0s] to turn into expressive speech...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp)
                            .testTag("studio_script_editor")
                    )

                    // Centered "+ Add speaker" trigger (exact match to Screenshot 2)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(
                            onClick = {
                                viewModel.setMultiSpeakerMode(true)
                                toolsSheetInitialDialog = "multispeaker"
                                showToolsSheet = true
                            },
                            modifier = Modifier.testTag("studio_add_speaker_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.multiSpeakerMode && state.speakerAssignments.isNotEmpty())
                                    "Speakers (${state.speakerAssignments.size})"
                                else "Add speaker",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Floating Auto-tag Expression Picker Card (Screenshot 2 style!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showAutoTagPopup,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .heightIn(max = 320.dp)
                            .testTag("auto_tag_popup_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = tagSearchQuery,
                                    onValueChange = { tagSearchQuery = it },
                                    placeholder = { Text("Search tags") },
                                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { showAddExpressionDialog = true }) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Add custom tag")
                                }
                                IconButton(onClick = { showAutoTagPopup = false }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Close tags")
                                }
                            }
                            Spacer(Modifier.height(10.dp))

                            val q = tagSearchQuery.trim()
                            // Pause & Timing Control
                            val matchingPauses = DefaultStudioContent.PAUSE_TAGS.filter { q.isEmpty() || it.contains(q, true) }
                            if (matchingPauses.isNotEmpty() || q.isEmpty()) {
                                TagCategoryBlock("Pause & Timing", matchingPauses) {
                                    viewModel.insertExpressionTag(it)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = customPauseSec,
                                        onValueChange = { v -> customPauseSec = v.filter { c -> c.isDigit() || c == '.' }.take(4) },
                                        label = { Text("Seconds") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.width(108.dp)
                                    )
                                    AssistChip(
                                        onClick = {
                                            val secs = customPauseSec.toDoubleOrNull()?.coerceIn(0.1, 10.0) ?: 1.0
                                            viewModel.insertExpressionTag("[pause ${secs}s]")
                                        },
                                        label = { Text("+ Insert Pause") },
                                        modifier = Modifier.testTag("auto_tag_insert_custom_pause")
                                    )
                                }
                            }
                            TagCategoryBlock("Emotion", DefaultStudioContent.EMOTION_TAGS.filter { q.isEmpty() || it.contains(q, true) }) {
                                viewModel.insertExpressionTag(it)
                            }
                            TagCategoryBlock("Vocalizations", DefaultStudioContent.VOCALIZATION_TAGS.filter { q.isEmpty() || it.contains(q, true) }) {
                                viewModel.insertExpressionTag(it)
                            }
                            TagCategoryBlock("Delivery", DefaultStudioContent.DELIVERY_TAGS.filter { q.isEmpty() || it.contains(q, true) }) {
                                viewModel.insertExpressionTag(it)
                            }
                            if (customExpressionTags.isNotEmpty()) {
                                TagCategoryBlock("Custom", customExpressionTags.map { it.payloadJson }.filter { q.isEmpty() || it.contains(q, true) }) {
                                    viewModel.insertExpressionTag(it)
                                }
                            }
                        }
                    }
                }

                // Floating AI Expression Assistant Card right next to Auto-tag!
                androidx.compose.animation.AnimatedVisibility(
                    visible = showAiInlineBar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.45f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_expression_popover")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, tint = ext.aiAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (aiModeWriteScript) "AI Script Writer" else "AI Expressions",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!aiModeWriteScript) {
                                    TextButton(onClick = {
                                        showAiInlineBar = false
                                        showEnhancerAdvancedSheet = true
                                    }) {
                                        Text("Options")
                                    }
                                }
                                IconButton(onClick = { showAiInlineBar = false }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Close AI", modifier = Modifier.size(16.dp))
                                }
                            }

                            // Mode Switch: Add Tags vs Write Script from Topic
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !aiModeWriteScript,
                                    onClick = { aiModeWriteScript = false },
                                    label = { Text("Add Tags") },
                                    modifier = Modifier.testTag("ai_mode_tags_chip")
                                )
                                FilterChip(
                                    selected = aiModeWriteScript,
                                    onClick = { aiModeWriteScript = true },
                                    label = { Text("Write Script") },
                                    modifier = Modifier.testTag("ai_mode_writer_chip")
                                )
                            }

                            if (aiModeWriteScript) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("Product Ad", "Story", "Podcast", "2-Speaker Dialogue", "Documentary").forEach { styleLabel ->
                                        FilterChip(
                                            selected = aiSelectedStyle == styleLabel,
                                            onClick = { aiSelectedStyle = styleLabel },
                                            label = { Text(styleLabel) }
                                        )
                                    }
                                }
                            } else {
                                // Quick 1-tap AI style chips
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "Natural" to "Add natural breathing pauses and subtle vocal emotion",
                                        "Dramatic" to "Add intense dramatic emotion, pauses, and expressive cues",
                                        "Conversational" to "Make it sound casual, warm, and conversational",
                                        "Storyteller" to "Format with vivid storytelling pacing and expressive tags",
                                        "Soft" to "Add gentle, calm, and soft delivery tags"
                                    ).forEach { (chipLabel, instruction) ->
                                        AssistChip(
                                            onClick = { aiPromptText = instruction },
                                            label = { Text(chipLabel) }
                                        )
                                    }
                                }
                            }

                            // Compact Text Model chip selector
                            if (textModels.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    textModels.take(8).forEach { m ->
                                        FilterChip(
                                            selected = state.enhancerConfig.modelId == m.id,
                                            onClick = { viewModel.updateEnhancerConfig { it.copy(modelId = m.id) } },
                                            label = { Text(m.name, maxLines = 1) }
                                        )
                                    }
                                }
                            }

                            val isAiBusy = state.isEnhancing || state.isGeneratingScript
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = aiPromptText,
                                    onValueChange = { aiPromptText = it },
                                    placeholder = {
                                        Text(
                                            if (aiModeWriteScript) "Topic (e.g. 30s coffee shop story)..."
                                            else "Tell AI how to add expressions..."
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_expression_prompt_input")
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = ext.aiAccent,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (aiModeWriteScript) {
                                                val multi = aiSelectedStyle.contains("Dialogue", ignoreCase = true)
                                                viewModel.generateScriptFromTopic(
                                                    topic = aiPromptText,
                                                    style = aiSelectedStyle,
                                                    multiSpeaker = multi
                                                ) {
                                                    showAiInlineBar = false
                                                }
                                            } else {
                                                if (aiPromptText.isNotBlank()) {
                                                    viewModel.updateEnhancerConfig { it.copy(customInstructions = aiPromptText.trim()) }
                                                }
                                                viewModel.runAiEnhancer()
                                            }
                                        },
                                        enabled = !isAiBusy,
                                        modifier = Modifier.testTag("ai_expression_send_button")
                                    ) {
                                        if (isAiBusy) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        } else {
                                            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Run AI", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. ElevenLabs Screenshot 2 Bottom Dock: [Auto-tag v] [AI] ... [Tune] [History] + [Generate speech]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Auto-tag Pill
                    Surface(
                        shape = CircleShape,
                        color = if (showAutoTagPopup) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier
                            .testTag("studio_auto_tag_button")
                            .clip(CircleShape)
                            .clickable {
                                showAutoTagPopup = !showAutoTagPopup
                                if (showAutoTagPopup) showAiInlineBar = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.SentimentSatisfied, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Auto-tag", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(3.dp))
                            Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // AI Expression Button right next to Auto-tag
                    Surface(
                        shape = CircleShape,
                        color = if (showAiInlineBar) ext.aiAccent else ext.aiContainer,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .testTag("studio_ai_enhance_button")
                            .clip(CircleShape)
                            .clickable {
                                showAiInlineBar = !showAiInlineBar
                                if (showAiInlineBar) showAutoTagPopup = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = "AI Expression Assistant",
                                tint = if (showAiInlineBar) Color.White else ext.aiAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.isEnhancing) "..." else "AI",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (showAiInlineBar) Color.White else ext.aiAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // Tune Settings & History icons (ElevenLabs style)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier.size(42.dp)
                    ) {
                        IconButton(
                            onClick = { showTtsSettingsSheet = true },
                            modifier = Modifier.testTag("studio_tts_settings_button")
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Model & TTS Settings", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier.size(42.dp)
                    ) {
                        IconButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("studio_history_quick_button")
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = "History", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Full-width Generate Speech Pill Button
                Button(
                    onClick = { viewModel.generateTts() },
                    enabled = state.activeScript.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("studio_generate_tts_button")
                ) {
                    Text(
                        text = if (activeJobs.isNotEmpty()) "Generating..." else "Generate speech",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Single ElevenLabs-style Counters Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 2.dp, end = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val leftLabel = buildList {
                        if (state.multiSpeakerMode) add("Multi-speaker")
                        if (pronunciationMatchRanges.isNotEmpty()) {
                            add("${pronunciationMatchRanges.size} dict")
                        }
                    }.joinToString(" • ")
                    Text(
                        text = leftLabel.ifBlank { "~${formatDurationMs(state.estimatedDurationMs)}" },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pronunciationMatchRanges.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("studio_duration_estimate")
                    )
                    Text(
                        text = "${state.charCount} chars • ~${formatDurationMs(state.estimatedDurationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("studio_counters_text")
                    )
                }
            }
        }
    }

    // Quick Voice Picker Sheet with Provider Toggle & Audio Preview
    if (showVoicePickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var voiceQuery by remember { mutableStateOf("") }
        var filterByCurrentProvider by remember { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = { showVoicePickerSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Select Voice", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        showVoicePickerSheet = false
                        onOpenVoiceLibrary()
                    }) { Text("Library") }
                }
                OutlinedTextField(
                    value = voiceQuery,
                    onValueChange = { voiceQuery = it },
                    placeholder = { Text("Search voices...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.selectedProviderId.isNotBlank() && providers.size > 1) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !filterByCurrentProvider,
                            onClick = { filterByCurrentProvider = false },
                            label = { Text("All") }
                        )
                        FilterChip(
                            selected = filterByCurrentProvider,
                            onClick = { filterByCurrentProvider = true },
                            label = { Text(selectedProvider?.name ?: state.selectedProviderId) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val filtered = voices.filter { v ->
                        val matchesQuery = voiceQuery.isBlank() ||
                            v.name.contains(voiceQuery, true) ||
                            v.providerId.contains(voiceQuery, true) ||
                            (v.language?.contains(voiceQuery, true) == true)
                        val matchesProvider = !filterByCurrentProvider ||
                            v.providerId == state.selectedProviderId ||
                            v.providerId == "default"
                        matchesQuery && matchesProvider
                    }
                    if (filtered.isEmpty()) {
                        Text("No voices available.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        filtered.forEach { v ->
                            val isSel = v.id == state.selectedVoiceId
                            val isPreviewing = playbackState.previewVoiceId == v.id && playbackState.isPlaying
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectVoice(v)
                                        showVoicePickerSheet = false
                                    }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { viewModel.previewVoice(v) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPreviewing) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                            contentDescription = "Preview ${v.name}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(v.name, style = MaterialTheme.typography.titleSmall)
                                        val meta = listOfNotNull(v.providerId.takeIf { it.isNotBlank() }, v.language, v.gender).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (isSel) Icon(Icons.Outlined.Check, null)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Quick Model Picker Sheet
    if (showModelPickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showModelPickerSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Select TTS Model", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (ttsModels.isEmpty()) {
                        Text("No TTS models synced yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        ttsModels.forEach { m ->
                            val isSel = m.id == state.selectedModelId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectModel(m.id)
                                        showModelPickerSheet = false
                                    }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.name, style = MaterialTheme.typography.titleSmall)
                                        Text(m.providerId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSel) Icon(Icons.Outlined.Check, null)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Quick Provider Picker Sheet
    if (showProviderPickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showProviderPickerSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Select Provider", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (providers.isEmpty()) {
                        Text("No providers synced yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        providers.forEach { p ->
                            val isSel = p.id == state.selectedProviderId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectProvider(p.id)
                                        showProviderPickerSheet = false
                                    }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    if (isSel) Icon(Icons.Outlined.Check, null)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showEnhancerAdvancedSheet) {
        EnhancerSheet(
            viewModel = viewModel,
            textModels = textModels,
            presets = presets.filter { it.type == "ENHANCER_INSTRUCTION" || it.type == "SYSTEM_PROMPT" },
            onDismiss = { showEnhancerAdvancedSheet = false }
        )
    }

    if (showTtsSettingsSheet) {
        TtsSettingsSheet(
            viewModel = viewModel,
            providers = providers,
            ttsModels = ttsModels,
            voices = voices,
            presets = presets.filter { it.type == "TTS_PARAMS" },
            onDismiss = { showTtsSettingsSheet = false }
        )
    }

    if (showToolsSheet) {
        StudioToolsHubSheet(
            viewModel = viewModel,
            voices = voices,
            onExportTxt = { txtExportLauncher.launch("${state.projectTitle.replace(" ", "_")}.txt") },
            onOpenQueue = {
                showToolsSheet = false
                showQueueSheet = true
            },
            onDismiss = {
                showToolsSheet = false
                toolsSheetInitialDialog = null
            },
            initialSubDialog = toolsSheetInitialDialog
        )
    }

    if (showQueueSheet) {
        GenerationQueueSheet(
            viewModel = viewModel,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showSaveProjectDialog) {
        SaveProjectDialog(
            initialTitle = state.projectTitle,
            onSave = { title ->
                viewModel.saveCurrentProject(title)
                showSaveProjectDialog = false
            },
            onDismiss = { showSaveProjectDialog = false }
        )
    }

    if (showAddExpressionDialog) {
        AddCustomExpressionDialog(
            onSave = { name, tag ->
                viewModel.saveCustomExpressionPreset(name, tag)
                showAddExpressionDialog = false
            },
            onDismiss = { showAddExpressionDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagCategoryBlock(
    title: String,
    tags: List<String>,
    onSelect: (String) -> Unit
) {
    if (tags.isEmpty()) return
    val ext = LocalVoxMakerColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(tag) }
            ) {
                Text(
                    text = tag,
                    style = MonoCodeStyle,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

private class PronunciationHighlightTransformation(
    private val ranges: List<IntRange>,
    private val highlightBg: Color,
    private val highlightColor: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (ranges.isEmpty() || text.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val annotated = buildAnnotatedString {
            append(text.text)
            ranges.forEach { range ->
                val start = range.first.coerceIn(0, text.length)
                val end = (range.last + 1).coerceIn(start, text.length)
                if (start < end) {
                    addStyle(
                        style = SpanStyle(
                            background = highlightBg,
                            color = highlightColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        ),
                        start = start,
                        end = end
                    )
                }
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

