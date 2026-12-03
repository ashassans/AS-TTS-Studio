package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AsStudioLogoMark
import com.example.ui.state.StudioViewModel
import com.example.ui.theme.LocalVoxMakerColors

@Composable
fun HomeScreen(
    viewModel: StudioViewModel,
    onOpenTts: () -> Unit,
    onOpenTtsWithAi: () -> Unit,
    onOpenVoices: () -> Unit,
    onOpenVoiceClone: () -> Unit,
    onOpenSpeakers: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTemplates: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    val ext = LocalVoxMakerColors.current

    var quickPrompt by remember { mutableStateOf("") }
    val activeVoice = voices.firstOrNull { it.id == state.selectedVoiceId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(14.dp))

            AsStudioLogoMark(compact = false)

            Spacer(Modifier.height(22.dp))

            if (state.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.dangerContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.danger,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.danger,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { viewModel.clearMessages() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // ElevenLabs-style Centered Composer Box
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_composer_card"),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    TextField(
                        value = quickPrompt,
                        onValueChange = { quickPrompt = it },
                        placeholder = {
                            Text(
                                "Type a script or topic for AI...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_quick_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Voice Chip
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenVoices)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFFF97316), Color(0xFF7C3AED))
                                            )
                                        )
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = activeVoice?.name ?: "Select voice",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        // AI Topic-to-Script Writer
                        Surface(
                            shape = CircleShape,
                            color = ext.aiContainer,
                            border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !state.isGeneratingScript) {
                                    if (quickPrompt.isNotBlank()) {
                                        viewModel.generateScriptFromTopic(
                                            topic = quickPrompt,
                                            onComplete = onOpenTts
                                        )
                                    } else {
                                        onOpenTtsWithAi()
                                    }
                                }
                                .testTag("home_composer_ai_write_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (state.isGeneratingScript) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.8.dp,
                                        color = ext.aiAccent
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoFixHigh,
                                        contentDescription = "AI Write Script",
                                        tint = ext.aiAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (quickPrompt.isNotBlank()) "AI Write" else "AI",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.aiAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        // Circular Send -> Studio
                        Surface(
                            shape = CircleShape,
                            color = if (quickPrompt.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(36.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (quickPrompt.isNotBlank()) {
                                        viewModel.updateActiveScript(quickPrompt.trim())
                                    }
                                    onOpenTts()
                                },
                                modifier = Modifier.testTag("home_composer_go_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = "Open in Text to Speech",
                                    tint = if (quickPrompt.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            // 2x4 Clean ElevenLabs Shortcut Grid
            val shortcuts = listOf(
                HomeShortcut("Speech", Icons.Outlined.GraphicEq, "home_tile_speech", onOpenTts),
                HomeShortcut("AI Tag", Icons.Outlined.AutoFixHigh, "home_tile_ai_tag", onOpenTtsWithAi),
                HomeShortcut("Voices", Icons.Outlined.RecordVoiceOver, "home_tile_voices", onOpenVoices),
                HomeShortcut("Voice Clone", Icons.Outlined.PersonAdd, "home_tile_voice_clone", onOpenVoiceClone),
                HomeShortcut("Speakers", Icons.Outlined.Groups, "home_tile_speakers", onOpenSpeakers),
                HomeShortcut("Projects", Icons.Outlined.FolderOpen, "home_tile_projects", onOpenProjects),
                HomeShortcut("History", Icons.Outlined.History, "home_tile_history", onOpenHistory),
                HomeShortcut("Templates", Icons.Outlined.Description, "home_tile_templates", onOpenTemplates)
            )

            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                shortcuts.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        rowItems.forEach { item ->
                            HomeTileItem(
                                item = item,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // ElevenLabs-style Featured Studio Slides Carousel
            val slides = remember(onOpenTts, onOpenVoiceClone, onOpenTtsWithAi, onOpenSpeakers) {
                listOf(
                    HomePromoSlide(
                        title = "As Studio",
                        ctaLabel = "Open Studio",
                        gradient = listOf(Color(0xFF1F2937), Color(0xFF7C2D12), Color(0xFF065F46)),
                        testTag = "home_open_studio_button",
                        onClick = onOpenTts
                    ),
                    HomePromoSlide(
                        title = "Voice Clone",
                        ctaLabel = "Clone Voice",
                        gradient = listOf(Color(0xFF0F172A), Color(0xFF1D4ED8), Color(0xFF0E7490)),
                        testTag = "home_slide_clone_button",
                        onClick = onOpenVoiceClone
                    ),
                    HomePromoSlide(
                        title = "AI Script & Tags",
                        ctaLabel = "Try AI",
                        gradient = listOf(Color(0xFF18181B), Color(0xFF4338CA), Color(0xFF6D28D9)),
                        testTag = "home_slide_ai_button",
                        onClick = onOpenTtsWithAi
                    ),
                    HomePromoSlide(
                        title = "Multi-Speaker",
                        ctaLabel = "Open Speakers",
                        gradient = listOf(Color(0xFF271710), Color(0xFF9A3412), Color(0xFFB45309)),
                        testTag = "home_slide_speakers_button",
                        onClick = onOpenSpeakers
                    )
                )
            }
            val pagerState = rememberPagerState(pageCount = { slides.size })
            val scope = rememberCoroutineScope()

            LaunchedEffect(pagerState.settledPage, pagerState.isScrollInProgress) {
                if (!pagerState.isScrollInProgress) {
                    delay(5000)
                    val nextPage = (pagerState.settledPage + 1) % slides.size
                    pagerState.animateScrollToPage(nextPage)
                }
            }

            HorizontalPager(
                state = pagerState,
                pageSpacing = 12.dp,
                contentPadding = PaddingValues(horizontal = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_promo_pager")
            ) { page ->
                val slide = slides[page]
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(slide.gradient))
                        .clickable(onClick = slide.onClick)
                        .padding(horizontal = 22.dp, vertical = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        Button(
                            onClick = slide.onClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF111827)
                            ),
                            modifier = Modifier.testTag(slide.testTag)
                        ) {
                            Text(
                                text = slide.ctaLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(slides.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (isSelected) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                )
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

private data class HomePromoSlide(
    val title: String,
    val ctaLabel: String,
    val gradient: List<Color>,
    val testTag: String,
    val onClick: () -> Unit
)

private data class HomeShortcut(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun HomeTileItem(
    item: HomeShortcut,
    modifier: Modifier = Modifier
) {
    val ext = LocalVoxMakerColors.current
    Column(
        modifier = modifier
            .testTag(item.testTag)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = item.onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
