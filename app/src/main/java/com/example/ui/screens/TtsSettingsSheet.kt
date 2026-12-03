package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import com.example.data.local.db.SavedPresetEntity
import com.example.domain.model.ModelInfo
import com.example.domain.model.ModelParamSpec
import com.example.domain.model.ParamControlType
import com.example.domain.model.ProviderInfo
import com.example.domain.model.VoiceInfo
import com.example.ui.state.StudioViewModel
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TtsSettingsSheet(
    viewModel: StudioViewModel,
    providers: List<ProviderInfo>,
    ttsModels: List<ModelInfo>,
    voices: List<VoiceInfo>,
    presets: List<SavedPresetEntity>,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val params = state.ttsParams

    var providerMenuOpen by remember { mutableStateOf(false) }
    var modelMenuOpen by remember { mutableStateOf(false) }
    var voiceMenuOpen by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var customModelIdInput by remember(state.selectedModelId) { mutableStateOf(state.selectedModelId) }

    val filteredModels = remember(ttsModels, state.selectedProviderId) {
        if (state.selectedProviderId.isBlank()) ttsModels
        else ttsModels.filter { it.providerId == state.selectedProviderId || it.providerId == "default" }
            .ifEmpty { ttsModels }
    }
    val filteredVoices = remember(voices, state.selectedProviderId) {
        if (state.selectedProviderId.isBlank()) voices
        else voices.filter { it.providerId == state.selectedProviderId || it.providerId == "default" }
            .ifEmpty { voices }
    }

    val selectedProvider = providers.firstOrNull { it.id == state.selectedProviderId }
    val selectedModel = ttsModels.firstOrNull { it.id == state.selectedModelId }
    val selectedVoice = voices.firstOrNull { it.id == state.selectedVoiceId }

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
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("TTS Engine & Parameters", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { showSavePresetDialog = true }) {
                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save TTS preset")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            // Saved Parameter Presets
            if (presets.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Parameter Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        InputChip(
                            selected = false,
                            onClick = { viewModel.applyTtsPreset(preset) },
                            label = { Text(preset.name) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Delete preset",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { viewModel.deletePreset(preset.id) }
                                )
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Provider Dropdown
            ExposedDropdownMenuBox(
                expanded = providerMenuOpen,
                onExpandedChange = { providerMenuOpen = !providerMenuOpen }
            ) {
                OutlinedTextField(
                    value = selectedProvider?.name ?: state.selectedProviderId.ifBlank { "No providers synced" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Provider") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuOpen) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("tts_provider_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = providerMenuOpen,
                    onDismissRequest = { providerMenuOpen = false }
                ) {
                    providers.forEach { p ->
                        DropdownMenuItem(
                            text = { Text(p.name) },
                            onClick = {
                                viewModel.selectProvider(p.id)
                                providerMenuOpen = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // TTS Model Dropdown + Custom Model Selection
            ExposedDropdownMenuBox(
                expanded = modelMenuOpen,
                onExpandedChange = { modelMenuOpen = !modelMenuOpen }
            ) {
                OutlinedTextField(
                    value = selectedModel?.name ?: state.selectedModelId.ifBlank { "Select or enter TTS model" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("TTS Model") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuOpen) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("tts_model_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = modelMenuOpen,
                    onDismissRequest = { modelMenuOpen = false }
                ) {
                    filteredModels.forEach { m ->
                        DropdownMenuItem(
                            text = { Text("${m.name} (${m.providerId})") },
                            onClick = {
                                viewModel.selectModel(m.id)
                                customModelIdInput = m.id
                                modelMenuOpen = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customModelIdInput,
                    onValueChange = { customModelIdInput = it },
                    label = { Text("Custom Model ID (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { viewModel.selectModel(customModelIdInput.trim()) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Apply")
                }
            }

            Spacer(Modifier.height(10.dp))

            // Voice Dropdown
            ExposedDropdownMenuBox(
                expanded = voiceMenuOpen,
                onExpandedChange = { voiceMenuOpen = !voiceMenuOpen }
            ) {
                OutlinedTextField(
                    value = selectedVoice?.name ?: state.selectedVoiceId.ifBlank { "No voices synced" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Voice") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceMenuOpen) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("tts_voice_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = voiceMenuOpen,
                    onDismissRequest = { voiceMenuOpen = false }
                ) {
                    filteredVoices.take(80).forEach { v ->
                        val meta = listOfNotNull(v.language, v.gender).joinToString(" • ")
                        DropdownMenuItem(
                            text = {
                                Text(if (meta.isNotBlank()) "${v.name} ($meta)" else v.name)
                            },
                            onClick = {
                                viewModel.selectVoice(v)
                                voiceMenuOpen = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Dynamic Model-Aware Parameters
            val supportedSpecs = selectedModel?.supportedParams.orEmpty()
            val hasExplicitSchema = supportedSpecs.isNotEmpty()

            Text(
                text = if (hasExplicitSchema) "Model-Supported Parameters" else "TTS Parameters",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (!hasExplicitSchema) {
                Text(
                    text = "Adjust parameters or provide custom JSON below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))

            if (hasExplicitSchema) {
                supportedSpecs.forEach { spec ->
                    DynamicParamControl(
                        spec = spec,
                        params = params,
                        onUpdate = { viewModel.updateTtsParams(it) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            } else {
                // Standard controls when schema wasn't explicitly constrained
                SliderParamRow("Speed", params.speed ?: 1.0f, 0.5f..2.0f) { v ->
                    viewModel.updateTtsParams { it.copy(speed = v) }
                }
                SliderParamRow("Pitch", params.pitch ?: 0.0f, -12f..12f) { v ->
                    viewModel.updateTtsParams { it.copy(pitch = v) }
                }
                SliderParamRow("Stability", params.stability ?: 0.5f, 0f..1f) { v ->
                    viewModel.updateTtsParams { it.copy(stability = v) }
                }
                SliderParamRow("Similarity", params.similarity ?: 0.75f, 0f..1f) { v ->
                    viewModel.updateTtsParams { it.copy(similarity = v) }
                }
                SliderParamRow("Style", params.style ?: 0.0f, 0f..1f) { v ->
                    viewModel.updateTtsParams { it.copy(style = v) }
                }
                OutlinedTextField(
                    value = params.language,
                    onValueChange = { v -> viewModel.updateTtsParams { it.copy(language = v) } },
                    label = { Text("Language Code (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = params.emotion,
                    onValueChange = { v -> viewModel.updateTtsParams { it.copy(emotion = v) } },
                    label = { Text("Emotion Override (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
            }

            // Output Format Selector (uses model's advertised formats if available)
            val availableFormats = selectedModel?.outputFormats?.takeIf { it.isNotEmpty() }
                ?: listOf("mp3", "wav", "ogg", "aac")
            Text("Output Format", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableFormats.forEach { fmt ->
                    FilterChip(
                        selected = params.outputFormat.equals(fmt, ignoreCase = true),
                        onClick = { viewModel.updateTtsParams { it.copy(outputFormat = fmt.lowercase()) } },
                        label = { Text(fmt.uppercase(), style = MonoCodeStyle) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // SSML Support Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wrap Script as SSML", style = MaterialTheme.typography.bodyMedium)
                    Text("Wraps text in <speak> tags when compatible", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = params.ssmlEnabled,
                    onCheckedChange = { enabled -> viewModel.updateTtsParams { it.copy(ssmlEnabled = enabled) } }
                )
            }

            Spacer(Modifier.height(8.dp))

            // Custom JSON Parameters
            OutlinedTextField(
                value = params.customJson,
                onValueChange = { v -> viewModel.updateTtsParams { it.copy(customJson = v) } },
                label = { Text("Custom JSON Parameters (Optional)") },
                placeholder = { Text("{\"sample_rate\": 24000}") },
                textStyle = MonoCodeStyle,
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tts_custom_json_input")
            )

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showSavePresetDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save TTS Parameter Preset") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveTtsPreset(name)
                    showSavePresetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DynamicParamControl(
    spec: ModelParamSpec,
    params: com.example.domain.model.TtsGenerationParams,
    onUpdate: ((com.example.domain.model.TtsGenerationParams) -> com.example.domain.model.TtsGenerationParams) -> Unit
) {
    val keyLower = spec.key.lowercase()
    when (spec.controlType) {
        ParamControlType.SLIDER -> {
            val currentVal = when (keyLower) {
                "speed", "rate" -> params.speed
                "pitch" -> params.pitch
                "stability" -> params.stability
                "similarity", "similarity_boost" -> params.similarity
                "style" -> params.style
                else -> params.dynamicValues[spec.key]?.toFloatOrNull()
            } ?: spec.defaultValue.toFloatOrNull() ?: ((spec.min + spec.max) / 2f)

            SliderParamRow(spec.label, currentVal, spec.min..spec.max) { newVal ->
                onUpdate { p ->
                    when (keyLower) {
                        "speed", "rate" -> p.copy(speed = newVal)
                        "pitch" -> p.copy(pitch = newVal)
                        "stability" -> p.copy(stability = newVal)
                        "similarity", "similarity_boost" -> p.copy(similarity = newVal)
                        "style" -> p.copy(style = newVal)
                        else -> p.copy(dynamicValues = p.dynamicValues + (spec.key to String.format("%.2f", newVal)))
                    }
                }
            }
        }
        ParamControlType.BOOLEAN -> {
            val checked = when (keyLower) {
                "stream", "streaming" -> params.streamingMode
                else -> params.dynamicValues[spec.key]?.toBooleanStrictOrNull() ?: false
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(spec.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = checked,
                    onCheckedChange = { b ->
                        onUpdate { p ->
                            if (keyLower == "stream" || keyLower == "streaming") {
                                p.copy(streamingMode = b)
                            } else {
                                p.copy(dynamicValues = p.dynamicValues + (spec.key to b.toString()))
                            }
                        }
                    }
                )
            }
        }
        ParamControlType.SELECT -> {
            val selected = when (keyLower) {
                "sample_rate" -> params.sampleRate
                "output_format", "response_format", "format" -> params.outputFormat
                else -> params.dynamicValues[spec.key].orEmpty()
            }
            Column {
                Text(spec.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    spec.options.forEach { opt ->
                        FilterChip(
                            selected = selected.equals(opt, ignoreCase = true),
                            onClick = {
                                onUpdate { p ->
                                    when (keyLower) {
                                        "sample_rate" -> p.copy(sampleRate = opt)
                                        "output_format", "response_format", "format" -> p.copy(outputFormat = opt)
                                        else -> p.copy(dynamicValues = p.dynamicValues + (spec.key to opt))
                                    }
                                }
                            },
                            label = { Text(opt) }
                        )
                    }
                }
            }
        }
        ParamControlType.TEXT, ParamControlType.NUMBER -> {
            val value = when (keyLower) {
                "language", "lang" -> params.language
                "emotion" -> params.emotion
                "speaker" -> params.speaker
                "sample_rate" -> params.sampleRate
                else -> params.dynamicValues[spec.key].orEmpty()
            }
            OutlinedTextField(
                value = value,
                onValueChange = { txt ->
                    onUpdate { p ->
                        when (keyLower) {
                            "language", "lang" -> p.copy(language = txt)
                            "emotion" -> p.copy(emotion = txt)
                            "speaker" -> p.copy(speaker = txt)
                            "sample_rate" -> p.copy(sampleRate = txt)
                            else -> p.copy(dynamicValues = p.dynamicValues + (spec.key to txt))
                        }
                    }
                },
                label = { Text(spec.label) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SliderParamRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(String.format("%.2f", value), style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
