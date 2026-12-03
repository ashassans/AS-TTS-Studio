package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.db.SavedPresetEntity
import com.example.domain.model.ExpressionIntensity
import com.example.domain.model.ModelInfo
import com.example.domain.model.ScriptTools
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.state.StudioViewModel
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancerSheet(
    viewModel: StudioViewModel,
    textModels: List<ModelInfo>,
    presets: List<SavedPresetEntity>,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cfg = state.enhancerConfig
    val context = LocalContext.current
    val ext = LocalVoxMakerColors.current

    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var showSystemPrompt by remember { mutableStateOf(false) }
    var showSaveInstructionDialog by remember { mutableStateOf(false) }
    var compareTab by remember { mutableStateOf(state.enhancedScript.isNotBlank()) }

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
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoFixHigh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "AI Script Expression Enhancer",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close Enhancer")
                }
            }

            Spacer(Modifier.height(10.dp))

            // Text AI Model Selector
            ExposedDropdownMenuBox(
                expanded = modelDropdownExpanded,
                onExpandedChange = { modelDropdownExpanded = !modelDropdownExpanded }
            ) {
                val selectedModel = textModels.firstOrNull { it.id == cfg.modelId }
                OutlinedTextField(
                    value = selectedModel?.let { "${it.name} (${it.providerId})" }
                        ?: cfg.modelId.ifBlank { "No Text AI model discovered" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Text AI Model") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelDropdownExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("enhancer_model_selector"),
                    shape = RoundedCornerShape(14.dp)
                )
                ExposedDropdownMenu(
                    expanded = modelDropdownExpanded,
                    onDismissRequest = { modelDropdownExpanded = false }
                ) {
                    if (textModels.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Sync models in Settings first") },
                            onClick = { modelDropdownExpanded = false }
                        )
                    } else {
                        textModels.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("${m.name} (${m.providerId})") },
                                onClick = {
                                    viewModel.updateEnhancerConfig { it.copy(modelId = m.id) }
                                    modelDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Instruction Presets Row
            if (presets.isNotEmpty()) {
                Text(
                    text = "Saved Instruction Presets",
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
                    presets.forEach { preset ->
                        AssistChip(
                            onClick = {
                                viewModel.updateEnhancerConfig { it.copy(customInstructions = preset.payloadJson) }
                            },
                            label = { Text(preset.name) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Custom Instructions
            OutlinedTextField(
                value = cfg.customInstructions,
                onValueChange = { text -> viewModel.updateEnhancerConfig { it.copy(customInstructions = text) } },
                label = { Text("Custom Enhancement Instructions") },
                trailingIcon = {
                    IconButton(onClick = { showSaveInstructionDialog = true }) {
                        Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save instruction preset")
                    }
                },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("enhancer_custom_instructions")
            )

            Spacer(Modifier.height(10.dp))

            // System Prompt Toggle & Editor
            TextButton(
                onClick = { showSystemPrompt = !showSystemPrompt },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "System Prompt Editor",
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showSystemPrompt) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null
                )
            }
            AnimatedVisibility(visible = showSystemPrompt) {
                OutlinedTextField(
                    value = cfg.systemPrompt,
                    onValueChange = { text -> viewModel.updateEnhancerConfig { it.copy(systemPrompt = text) } },
                    label = { Text("System Prompt") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                )
            }

            // Expression Intensity
            Text(
                text = "Expression Intensity",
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
                ExpressionIntensity.entries.forEach { level ->
                    FilterChip(
                        selected = cfg.intensity == level,
                        onClick = { viewModel.updateEnhancerConfig { it.copy(intensity = level) } },
                        label = { Text(level.label) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Behavior Toggles
            EnhancerToggleRow("Automatic Emotion Detection", cfg.autoEmotionDetection) { v ->
                viewModel.updateEnhancerConfig { it.copy(autoEmotionDetection = v) }
            }
            EnhancerToggleRow("Dialogue-wise Expression", cfg.dialogueWise) { v ->
                viewModel.updateEnhancerConfig { it.copy(dialogueWise = v) }
            }
            EnhancerToggleRow("Character-wise Expression", cfg.characterWise) { v ->
                viewModel.updateEnhancerConfig { it.copy(characterWise = v) }
            }
            EnhancerToggleRow("Preserve Original Meaning", cfg.preserveOriginalMeaning) { v ->
                viewModel.updateEnhancerConfig { it.copy(preserveOriginalMeaning = v) }
            }
            EnhancerToggleRow("Preserve Original Language", cfg.preserveOriginalLanguage) { v ->
                viewModel.updateEnhancerConfig { it.copy(preserveOriginalLanguage = v) }
            }

            Spacer(Modifier.height(8.dp))

            // Temperature & Max Tokens
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.2f)) {
                    Text(
                        text = "Temperature (${String.format("%.2f", cfg.temperature)})",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = cfg.temperature,
                        onValueChange = { v -> viewModel.updateEnhancerConfig { it.copy(temperature = v) } },
                        valueRange = 0f..1.2f
                    )
                }
                OutlinedTextField(
                    value = cfg.maxOutputTokens.toString(),
                    onValueChange = { v ->
                        v.toIntOrNull()?.let { tokens ->
                            viewModel.updateEnhancerConfig { it.copy(maxOutputTokens = tokens.coerceIn(128, 16384)) }
                        }
                    },
                    label = { Text("Max Tokens") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.8f)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Primary Enhance / Enhance Again Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GradientPrimaryButton(
                    text = if (state.enhancedScript.isBlank()) "Enhance Script" else "Enhance Again",
                    icon = if (state.enhancedScript.isBlank()) Icons.Outlined.AutoFixHigh else Icons.Outlined.Refresh,
                    isLoading = state.isEnhancing,
                    onClick = {
                        compareTab = true
                        viewModel.runAiEnhancer()
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "enhancer_run_button"
                )
                if (state.canUndoEnhancement) {
                    OutlinedButton(
                        onClick = { viewModel.undoEnhancement() },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo enhancement")
                    }
                }
            }

            // Original vs Enhanced Comparison Section
            AnimatedVisibility(visible = state.enhancedScript.isNotBlank() && compareTab) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = "Original vs. Enhanced Comparison",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    val diffLines = remember(state.originalScript, state.enhancedScript) {
                        ScriptTools.computeLineDiff(state.originalScript, state.enhancedScript)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            diffLines.take(40).forEach { line ->
                                Column {
                                    if (line.original.isNotBlank() && line.isChanged) {
                                        Text(
                                            text = "- ${line.original}",
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (line.enhanced.isNotBlank()) {
                                        Text(
                                            text = if (line.isChanged) "+ ${line.enhanced}" else line.enhanced,
                                            style = MonoCodeStyle,
                                            color = if (line.isChanged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Enhanced Script", state.enhancedScript))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("enhancer_copy_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        GradientPrimaryButton(
                            text = "Replace Original",
                            icon = Icons.Outlined.Check,
                            onClick = {
                                viewModel.replaceOriginalWithEnhanced()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1.2f),
                            testTag = "enhancer_replace_original_button"
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    if (showSaveInstructionDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveInstructionDialog = false },
            title = { Text("Save Instruction Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveEnhancerInstructionPreset(presetName, cfg.customInstructions)
                    showSaveInstructionDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveInstructionDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EnhancerToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
