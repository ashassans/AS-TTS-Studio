package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ModelInfo
import com.example.domain.model.ProviderInfo
import com.example.domain.model.VoiceInfo
import com.example.ui.components.StudioSurfaceCard
import com.example.ui.components.VoxEmptyState
import com.example.ui.state.VoiceLibraryTab
import com.example.ui.state.VoicesViewModel
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoicesScreen(
    viewModel: VoicesViewModel,
    initialOpenCloneSheet: Boolean = false,
    onConsumeInitialCloneSheet: () -> Unit = {},
    onSelectVoiceForStudio: (VoiceInfo) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val allVoices by viewModel.allVoices.collectAsStateWithLifecycle()
    val filteredVoices by viewModel.filteredVoices.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var detailVoice by remember { mutableStateOf<VoiceInfo?>(null) }
    var showCompareSheet by remember { mutableStateOf(false) }
    var showCloneSheet by remember { mutableStateOf(false) }

    LaunchedEffect(initialOpenCloneSheet) {
        if (initialOpenCloneSheet) {
            showCloneSheet = true
            onConsumeInitialCloneSheet()
        }
    }

    val availableLanguages = remember(allVoices) {
        allVoices.mapNotNull { it.language?.takeIf { l -> l.isNotBlank() } }.distinct().sorted()
    }
    val availableGenders = remember(allVoices) {
        allVoices.mapNotNull { it.gender?.takeIf { g -> g.isNotBlank() } }.distinct().sorted()
    }

    val ext = LocalVoxMakerColors.current

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            // Compact Count + Clone + Refresh Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${allVoices.size} voices • ${providers.size} providers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.borderSubtle),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showCloneSheet = true }
                        .testTag("voices_clone_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Clone",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = { viewModel.refreshVoices() },
                    enabled = !uiState.isSyncing,
                    modifier = Modifier.testTag("voices_refresh_button")
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh voices", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Feedback / Error Banner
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

            // Tabs: All / Favorites / Recent
            SecondaryTabRow(selectedTabIndex = uiState.activeTab.ordinal) {
                VoiceLibraryTab.entries.forEach { tab ->
                    Tab(
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.setActiveTab(tab) },
                        text = { Text(tab.label) },
                        modifier = Modifier.testTag("voices_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Search Bar
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Search voices, languages, providers...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voices_search_input")
            )

            // Filter Chips (Provider, Language, Gender - only shown if present in API response)
            if (providers.isNotEmpty() || availableLanguages.isNotEmpty() || availableGenders.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { p ->
                        FilterChip(
                            selected = uiState.selectedProviderFilter.equals(p.id, ignoreCase = true),
                            onClick = { viewModel.setProviderFilter(p.id) },
                            label = { Text(p.name) }
                        )
                    }
                    availableGenders.forEach { g ->
                        FilterChip(
                            selected = uiState.selectedGenderFilter.equals(g, ignoreCase = true),
                            onClick = { viewModel.setGenderFilter(g) },
                            label = { Text(g) }
                        )
                    }
                    availableLanguages.forEach { lang ->
                        FilterChip(
                            selected = uiState.selectedLanguageFilter.equals(lang, ignoreCase = true),
                            onClick = { viewModel.setLanguageFilter(lang) },
                            label = { Text(lang) }
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }

            // Comparison Bar when 1 or 2 voices selected for comparison
            AnimatedVisibility(visible = uiState.compareVoiceA != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        val label = if (uiState.compareVoiceB == null) {
                            "Comparing: ${uiState.compareVoiceA?.name} — select a 2nd voice"
                        } else {
                            "${uiState.compareVoiceA?.name} vs ${uiState.compareVoiceB?.name}"
                        }
                        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        if (uiState.compareVoiceB != null) {
                            TextButton(onClick = { showCompareSheet = true }) { Text("Compare") }
                        }
                        IconButton(onClick = { viewModel.clearCompare() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear compare", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Voice List or Empty State
            if (filteredVoices.isEmpty()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (allVoices.isEmpty()) {
                        VoxEmptyState(
                            icon = Icons.Outlined.RecordVoiceOver,
                            title = "No Voices Synced",
                            subtitle = "Tap refresh to load available voices.",
                            actionLabel = "Refresh",
                            onAction = { viewModel.refreshVoices() }
                        )
                    } else {
                        VoxEmptyState(
                            icon = Icons.Outlined.Search,
                            title = "No Matching Voices",
                            subtitle = "Try clearing your search or filter selections."
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredVoices, key = { "${it.providerId}:${it.id}" }) { voice ->
                        val isPreviewing = playbackState.previewVoiceId == voice.id && playbackState.isPlaying
                        val isInCompare = uiState.compareVoiceA?.id == voice.id || uiState.compareVoiceB?.id == voice.id
                        VoiceCard(
                            voice = voice,
                            isPreviewPlaying = isPreviewing,
                            isInCompare = isInCompare,
                            onToggleFavorite = { viewModel.toggleFavorite(voice) },
                            onPreview = { viewModel.previewVoice(voice) },
                            onCompareToggle = { viewModel.setCompareVoice(voice) },
                            onDetails = { detailVoice = voice },
                            onDeleteClone = if (voice.isCustomClone) {
                                { viewModel.deleteCustomVoice(voice.id) }
                            } else null,
                            onUseInStudio = { onSelectVoiceForStudio(voice) }
                        )
                    }
                }
            }
        }
    }

    detailVoice?.let { voice ->
        val relatedModel = models.firstOrNull { it.id == voice.modelId || it.providerId == voice.providerId }
        VoiceDetailsSheet(
            voice = voice,
            model = relatedModel,
            onUseVoice = {
                onSelectVoiceForStudio(voice)
                detailVoice = null
            },
            onDismiss = { detailVoice = null }
        )
    }

    if (showCompareSheet && uiState.compareVoiceA != null && uiState.compareVoiceB != null) {
        VoiceComparisonSheet(
            voiceA = uiState.compareVoiceA!!,
            voiceB = uiState.compareVoiceB!!,
            onPreview = { viewModel.previewVoice(it) },
            onSelect = {
                onSelectVoiceForStudio(it)
                showCompareSheet = false
            },
            onDismiss = { showCompareSheet = false }
        )
    }

    if (showCloneSheet) {
        VoiceCloneSheet(
            providers = providers,
            onCreateVoice = { name, providerId, language, gender, description, uri ->
                viewModel.createCustomVoice(
                    name = name,
                    providerId = providerId,
                    language = language,
                    gender = gender,
                    description = description,
                    sampleUri = uri
                ) {
                    showCloneSheet = false
                }
            },
            onDismiss = { showCloneSheet = false }
        )
    }
}

@Composable
private fun VoiceCard(
    voice: VoiceInfo,
    isPreviewPlaying: Boolean,
    isInCompare: Boolean,
    onToggleFavorite: () -> Unit,
    onPreview: () -> Unit,
    onCompareToggle: () -> Unit,
    onDetails: () -> Unit,
    onDeleteClone: (() -> Unit)? = null,
    onUseInStudio: () -> Unit
) {
    val ext = LocalVoxMakerColors.current
    StudioSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_card_${voice.id}"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val avatarColors = remember(voice.id) {
                val hash = voice.id.hashCode()
                val palettes = listOf(
                    listOf(Color(0xFF0F172A), Color(0xFF475569)),
                    listOf(Color(0xFF6D28D9), Color(0xFFEC4899)),
                    listOf(Color(0xFF0369A1), Color(0xFF14B8A6)),
                    listOf(Color(0xFFB45309), Color(0xFFF97316))
                )
                palettes[(hash and 0x7FFFFFFF) % palettes.size]
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(avatarColors)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = voice.name.take(1).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = voice.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (voice.isCustomClone) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ext.aiContainer
                        ) {
                            Text(
                                text = "Cloned",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.aiAccent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                val metaParts = listOfNotNull(
                    voice.providerId.takeIf { it.isNotBlank() },
                    voice.language?.takeIf { it.isNotBlank() },
                    voice.gender?.takeIf { it.isNotBlank() }
                )
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!voice.description.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = voice.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (voice.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite voice",
                    tint = if (voice.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (voice.tags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                voice.tags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = tag,
                            style = MonoCodeStyle,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPreview,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = if (isPreviewPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = "Preview",
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isPreviewPlaying) "Stop" else "Preview", style = MaterialTheme.typography.labelMedium)
            }

            IconButton(onClick = onCompareToggle) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                    contentDescription = "Compare voice",
                    tint = if (isInCompare) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDetails) {
                Icon(Icons.Outlined.Info, contentDescription = "Voice details")
            }
            if (onDeleteClone != null) {
                IconButton(onClick = onDeleteClone) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete cloned voice", tint = ext.danger)
                }
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = onUseInStudio,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Use", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceDetailsSheet(
    voice: VoiceInfo,
    model: ModelInfo?,
    onUseVoice: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(voice.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("ID: ${voice.id}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))

            // Only show metadata returned by API
            MetadataRow("Provider", voice.providerId)
            voice.modelId?.let { MetadataRow("Model ID", it) }
            voice.language?.let { MetadataRow("Language", it) }
            voice.gender?.let { MetadataRow("Gender", it) }
            voice.description?.let { MetadataRow("Description", it) }
            voice.metadata.forEach { (k, v) ->
                MetadataRow(k, v)
            }

            if (model != null) {
                Spacer(Modifier.height(14.dp))
                Text("Associated Model Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                MetadataRow("Model Name", model.name)
                MetadataRow("Model Type", model.type.name)
                if (model.outputFormats.isNotEmpty()) {
                    MetadataRow("Formats", model.outputFormats.joinToString(", "))
                }
                if (model.supportedParams.isNotEmpty()) {
                    MetadataRow("Parameters", model.supportedParams.joinToString(", ") { it.key })
                }
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onUseVoice,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use in Studio")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MetadataRow(key: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(key, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceComparisonSheet(
    voiceA: VoiceInfo,
    voiceB: VoiceInfo,
    onPreview: (VoiceInfo) -> Unit,
    onSelect: (VoiceInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text("Voice Comparison", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(voiceA, voiceB).forEach { v ->
                    StudioSurfaceCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Text(v.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(v.providerId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        v.language?.let { Text("Lang: $it", style = MaterialTheme.typography.bodySmall) }
                        v.gender?.let { Text("Gender: $it", style = MaterialTheme.typography.bodySmall) }
                        Spacer(Modifier.height(10.dp))
                        AssistChip(
                            onClick = { onPreview(v) },
                            label = { Text("Preview") },
                            leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { onSelect(v) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Select")
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceCloneSheet(
    providers: List<ProviderInfo>,
    onCreateVoice: (
        name: String,
        providerId: String,
        language: String,
        gender: String,
        description: String,
        sampleUri: Uri?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var selectedProviderId by remember(providers) {
        mutableStateOf(providers.firstOrNull()?.id ?: "default")
    }
    var language by remember { mutableStateOf("en") }
    var gender by remember { mutableStateOf("Neutral") }
    var description by remember { mutableStateOf("") }
    var sampleUri by remember { mutableStateOf<Uri?>(null) }
    var sampleFileName by remember { mutableStateOf<String?>(null) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            sampleUri = uri
            val resolvedName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment ?: "reference_audio"
            sampleFileName = resolvedName
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Voice Clone", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                text = "Import a clean audio reference sample to create a reusable cloned voice profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Voice Name") },
                placeholder = { Text("e.g. Studio Narrator") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clone_voice_name_input")
            )

            if (providers.isNotEmpty()) {
                Text("Gateway Provider", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { p ->
                        FilterChip(
                            selected = selectedProviderId == p.id,
                            onClick = { selectedProviderId = p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = language,
                    onValueChange = { language = it },
                    label = { Text("Language") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Tone / Notes") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.4f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Neutral", "Female", "Male").forEach { g ->
                    FilterChip(
                        selected = gender == g,
                        onClick = { gender = g },
                        label = { Text(g) }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sampleFileName ?: "Reference Audio (WAV / MP3 / M4A)",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (sampleUri != null) {
                        IconButton(onClick = {
                            sampleUri = null
                            sampleFileName = null
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear audio")
                        }
                    }
                    OutlinedButton(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("clone_pick_audio_button")
                    ) {
                        Text(if (sampleUri == null) "Pick Audio" else "Change")
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onCreateVoice(
                        name.trim(),
                        selectedProviderId,
                        language.trim(),
                        gender,
                        description.trim(),
                        sampleUri
                    )
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("clone_voice_save_button")
            ) {
                Text("Save Cloned Voice")
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

