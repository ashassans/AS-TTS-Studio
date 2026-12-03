package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ModelType
import com.example.domain.model.ThemeMode
import com.example.ui.components.AsStudioLogoMark
import com.example.ui.components.StudioSurfaceCard
import com.example.ui.components.formatFileSize
import com.example.ui.state.SettingsViewModel
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val gatewayConfig by viewModel.gatewayConfig.collectAsStateWithLifecycle()
    val defaults by viewModel.appDefaults.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    val debugLogs by viewModel.debugLogs.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val ext = LocalVoxMakerColors.current

    LaunchedEffect(Unit) {
        viewModel.refreshStorageInfo()
        viewModel.refreshApiKeyStatus()
    }

    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showRawApiViewer by remember { mutableStateOf(false) }
    var defaultInstrDraft by remember(defaults.defaultEnhancerInstruction) {
        mutableStateOf(defaults.defaultEnhancerInstruction)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.generateBackupJson { json ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { json ->
                viewModel.importBackupJson(json)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(visible = uiState.errorMessage != null || uiState.feedbackMessage != null) {
                val isErr = uiState.errorMessage != null
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isErr) ext.dangerContainer else ext.successContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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

            // 1. Theme Selection
            StudioSurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // 2. Default Studio Preferences
            StudioSurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Defaults", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (gatewayConfig.isConfigured) {
                        IconButton(
                            onClick = { viewModel.testConnectionAndSync(gatewayConfig, null) },
                            enabled = !uiState.isTestingConnection,
                            modifier = Modifier.testTag("settings_sync_gateway_button")
                        ) {
                            if (uiState.isTestingConnection) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh catalog", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                DefaultDropdownSelector(
                    label = "Default Provider",
                    selectedLabel = providers.firstOrNull { it.id == defaults.defaultProviderId }?.name
                        ?: defaults.defaultProviderId.ifBlank { "Auto" },
                    options = providers.map { it.id to it.name },
                    onSelect = { id -> viewModel.saveDefaults(defaultProviderId = id) }
                )
                Spacer(Modifier.height(8.dp))

                val ttsModels = models.filter { it.type == ModelType.TTS || it.type == ModelType.UNKNOWN }
                DefaultDropdownSelector(
                    label = "Default TTS Model",
                    selectedLabel = ttsModels.firstOrNull { it.id == defaults.defaultTtsModelId }?.name
                        ?: defaults.defaultTtsModelId.ifBlank { "Auto" },
                    options = ttsModels.map { it.id to "${it.name} (${it.providerId})" },
                    onSelect = { id -> viewModel.saveDefaults(defaultTtsModelId = id) }
                )
                Spacer(Modifier.height(8.dp))

                DefaultDropdownSelector(
                    label = "Default Voice",
                    selectedLabel = voices.firstOrNull { it.id == defaults.defaultVoiceId }?.name
                        ?: defaults.defaultVoiceId.ifBlank { "Auto" },
                    options = voices.take(80).map { it.id to "${it.name} (${it.providerId})" },
                    onSelect = { id -> viewModel.saveDefaults(defaultVoiceId = id) }
                )
                Spacer(Modifier.height(8.dp))

                val textModels = models.filter { it.type == ModelType.TEXT || it.type == ModelType.UNKNOWN }
                DefaultDropdownSelector(
                    label = "Default AI Model",
                    selectedLabel = textModels.firstOrNull { it.id == defaults.defaultEnhancerModelId }?.name
                        ?: defaults.defaultEnhancerModelId.ifBlank { "Auto" },
                    options = textModels.map { it.id to "${it.name} (${it.providerId})" },
                    onSelect = { id -> viewModel.saveDefaults(defaultEnhancerModelId = id) }
                )
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("mp3", "wav", "ogg").forEach { fmt ->
                        FilterChip(
                            selected = defaults.defaultAudioFormat.equals(fmt, ignoreCase = true),
                            onClick = { viewModel.saveDefaults(defaultAudioFormat = fmt) },
                            label = { Text(fmt.uppercase(), style = MonoCodeStyle) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = defaultInstrDraft,
                    onValueChange = { defaultInstrDraft = it },
                    label = { Text("Default AI Instruction") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { viewModel.saveDefaults(defaultEnhancerInstruction = defaultInstrDraft) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Save")
                }
            }

            // 3. Local Storage, Backups & Diagnostics
            StudioSurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Storage & Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Audio cache: ${formatFileSize(uiState.audioStorageBytes)}",
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { exportBackupLauncher.launch("as_studio_backup.json") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_export_backup_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                    OutlinedButton(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_import_backup_button")
                    ) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import")
                    }
                }
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showRawApiViewer = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_raw_api_button")
                    ) {
                        Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Logs (${debugLogs.size})")
                    }
                    OutlinedButton(
                        onClick = { showClearHistoryConfirm = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_clear_history_button")
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = ext.danger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Cache", color = ext.danger)
                    }
                }
            }

            // 4. About
            StudioSurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsStudioLogoMark(compact = true)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("As Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Voice & Speech Studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showRawApiViewer) {
        RawApiViewerSheet(
            logs = debugLogs,
            onClear = { viewModel.clearDebugLogs() },
            onDismiss = { showRawApiViewer = false }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Clear Audio History?") },
            text = { Text("Removes locally generated audio files and history.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    showClearHistoryConfirm = false
                }) { Text("Clear", color = ext.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DefaultDropdownSelector(
    label: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (options.isEmpty()) {
                DropdownMenuItem(text = { Text("No items") }, onClick = { expanded = false })
            } else {
                options.forEach { (id, display) ->
                    DropdownMenuItem(
                        text = { Text(display) },
                        onClick = {
                            onSelect(id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
