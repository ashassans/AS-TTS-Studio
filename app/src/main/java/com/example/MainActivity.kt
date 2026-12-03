package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.ViewSidebar
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.ThemeMode
import com.example.ui.components.AsStudioLogoMark
import com.example.ui.components.FullAudioPlayerSheet
import com.example.ui.components.StudioMiniPlayer
import com.example.ui.screens.GenerationQueueSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.StudioToolsHubSheet
import com.example.ui.screens.VoicesScreen
import com.example.ui.state.HistoryTab
import com.example.ui.state.HistoryViewModel
import com.example.ui.state.SettingsViewModel
import com.example.ui.state.StudioViewModel
import com.example.ui.state.VoicesViewModel
import com.example.ui.state.VoxMakerViewModelFactory
import com.example.ui.theme.VoxMakerTheme
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val TTS = "tts"
    const val VOICES = "voices"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

private enum class SideNavSection(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(Routes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TTS(Routes.TTS, "Text to Speech", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "nav_studio"),
    VOICES(Routes.VOICES, "Voices", Icons.Rounded.RecordVoiceOver, Icons.Outlined.RecordVoiceOver, "nav_voices"),
    HISTORY(Routes.HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    SETTINGS(Routes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as VoxMakerApp).container
        setContent {
            val themeMode by appContainer.repository.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.LIGHT
            )
            VoxMakerTheme(themeMode = themeMode) {
                AsTtsStudioRootApp(factory = VoxMakerViewModelFactory(appContainer.repository))
            }
        }
    }
}

@Composable
fun AsTtsStudioRootApp(factory: VoxMakerViewModelFactory) {
    val studioViewModel: StudioViewModel = viewModel(factory = factory)
    val voicesViewModel: VoicesViewModel = viewModel(factory = factory)
    val historyViewModel: HistoryViewModel = viewModel(factory = factory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val playbackState by studioViewModel.playbackState.collectAsStateWithLifecycle()
    val jobs by historyViewModel.jobs.collectAsStateWithLifecycle()
    val voices by studioViewModel.voices.collectAsStateWithLifecycle()
    val gatewayConfig by studioViewModel.gatewayConfig.collectAsStateWithLifecycle()
    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    var showFullPlayer by remember { mutableStateOf(false) }
    var openAiOnTtsEnter by remember { mutableStateOf(false) }
    var openCloneOnVoicesEnter by remember { mutableStateOf(false) }
    var drawerInitialTool by remember { mutableStateOf<String?>(null) }
    var showDrawerQueueSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val playerDownloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/*")
    ) { uri: Uri? ->
        val jobId = playbackState.activeJobId
        if (uri != null && jobId != null) {
            historyViewModel.exportJobAudio(jobId, uri)
        }
    }

    val playerSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri: Uri? ->
        val jobId = playbackState.activeJobId
        if (uri != null && jobId != null) {
            historyViewModel.exportJobSubtitles(jobId, asVtt = false, uri = uri)
        }
    }

    val playerVttLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri: Uri? ->
        val jobId = playbackState.activeJobId
        if (uri != null && jobId != null) {
            historyViewModel.exportJobSubtitles(jobId, asVtt = true, uri = uri)
        }
    }

    val txtExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(studioViewModel.uiState.value.activeScript)
                }
            }
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        scope.launch { drawerState.close() }
    }

    val currentSectionTitle = SideNavSection.entries.firstOrNull { it.route == currentRoute }?.title ?: "As Studio"

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(244.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    // ElevenLabs-style Compact Drawer Header with white As Studio Logo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsStudioLogoMark(compact = true)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "As Studio",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { scope.launch { drawerState.close() } },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ViewSidebar,
                                contentDescription = "Close sidebar",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Primary Sections
                    listOf(SideNavSection.HOME, SideNavSection.VOICES, SideNavSection.TTS, SideNavSection.HISTORY).forEach { section ->
                        val selected = currentRoute == section.route
                        CompactSidebarItem(
                            label = section.title,
                            icon = if (selected) section.selectedIcon else section.unselectedIcon,
                            selected = selected,
                            onClick = { navigateTo(section.route) },
                            testTag = section.testTag
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Studio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )

                    CompactSidebarItem(
                        label = "Voice Clone",
                        icon = Icons.Outlined.PersonAdd,
                        selected = false,
                        onClick = {
                            openCloneOnVoicesEnter = true
                            navigateTo(Routes.VOICES)
                        }
                    )
                    CompactSidebarItem(
                        label = "Multi-Speaker",
                        icon = Icons.Outlined.Groups,
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            drawerInitialTool = "multispeaker"
                        }
                    )
                    CompactSidebarItem(
                        label = "Pronunciation",
                        icon = Icons.Outlined.Spellcheck,
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            drawerInitialTool = "dictionary"
                        }
                    )
                    CompactSidebarItem(
                        label = "Templates",
                        icon = Icons.Outlined.Description,
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            drawerInitialTool = "templates"
                        }
                    )
                    CompactSidebarItem(
                        label = "Projects",
                        icon = Icons.Outlined.FolderOpen,
                        selected = false,
                        onClick = {
                            historyViewModel.setTab(HistoryTab.PROJECTS)
                            navigateTo(Routes.HISTORY)
                        }
                    )
                    CompactSidebarItem(
                        label = "Queue",
                        icon = Icons.AutoMirrored.Outlined.QueueMusic,
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showDrawerQueueSheet = true
                        }
                    )

                    Spacer(Modifier.weight(1f))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(6.dp))

                    val settingsSelected = currentRoute == Routes.SETTINGS
                    CompactSidebarItem(
                        label = "Settings",
                        icon = if (settingsSelected) SideNavSection.SETTINGS.selectedIcon else SideNavSection.SETTINGS.unselectedIcon,
                        selected = settingsSelected,
                        onClick = { navigateTo(Routes.SETTINGS) },
                        testTag = SideNavSection.SETTINGS.testTag
                    )
                }
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.navigationBars,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                StudioMiniPlayer(
                    state = playbackState,
                    onTogglePlayPause = { studioViewModel.togglePlayPause() },
                    onStop = { studioViewModel.stopPlayback() },
                    onExpand = {
                        if (playbackState.activeJobId != null) showFullPlayer = true
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                // Clean ElevenLabs Top Bar: [Sidebar Button] [Section Title] ... [Right Actions]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("open_sidebar_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ViewSidebar,
                            contentDescription = "Open menu",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = currentSectionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (gatewayConfig.isConfigured) {
                        IconButton(
                            onClick = { settingsViewModel.testConnectionAndSync(gatewayConfig, null) },
                            enabled = !settingsUiState.isTestingConnection,
                            modifier = Modifier.testTag("topbar_sync_button")
                        ) {
                            if (settingsUiState.isTestingConnection) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Sync Gateway", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    IconButton(
                        onClick = { showDrawerQueueSheet = true },
                        modifier = Modifier.testTag("topbar_queue_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "Queue", modifier = Modifier.size(18.dp))
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() }
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                viewModel = studioViewModel,
                                onOpenTts = { navigateTo(Routes.TTS) },
                                onOpenTtsWithAi = {
                                    openAiOnTtsEnter = true
                                    navigateTo(Routes.TTS)
                                },
                                onOpenVoices = { navigateTo(Routes.VOICES) },
                                onOpenVoiceClone = {
                                    openCloneOnVoicesEnter = true
                                    navigateTo(Routes.VOICES)
                                },
                                onOpenSpeakers = {
                                    studioViewModel.setMultiSpeakerMode(true)
                                    navigateTo(Routes.TTS)
                                },
                                onOpenProjects = {
                                    historyViewModel.setTab(HistoryTab.PROJECTS)
                                    navigateTo(Routes.HISTORY)
                                },
                                onOpenHistory = {
                                    historyViewModel.setTab(HistoryTab.AUDIO_HISTORY)
                                    navigateTo(Routes.HISTORY)
                                },
                                onOpenTemplates = { drawerInitialTool = "templates" }
                            )
                        }
                        composable(Routes.TTS) {
                            StudioScreen(
                                viewModel = studioViewModel,
                                initialOpenAiPanel = openAiOnTtsEnter,
                                onConsumeInitialAiPanel = { openAiOnTtsEnter = false },
                                onOpenVoiceLibrary = { navigateTo(Routes.VOICES) },
                                onOpenHistory = {
                                    historyViewModel.setTab(HistoryTab.AUDIO_HISTORY)
                                    navigateTo(Routes.HISTORY)
                                }
                            )
                        }
                        composable(Routes.VOICES) {
                            VoicesScreen(
                                viewModel = voicesViewModel,
                                initialOpenCloneSheet = openCloneOnVoicesEnter,
                                onConsumeInitialCloneSheet = { openCloneOnVoicesEnter = false },
                                onSelectVoiceForStudio = { voice ->
                                    studioViewModel.selectVoice(voice)
                                    navigateTo(Routes.TTS)
                                }
                            )
                        }
                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                viewModel = historyViewModel,
                                onReopenProject = { proj ->
                                    studioViewModel.openProject(proj)
                                    navigateTo(Routes.TTS)
                                },
                                onRegenerateScriptToStudio = { _, script ->
                                    studioViewModel.updateActiveScript(script)
                                    navigateTo(Routes.TTS)
                                }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(viewModel = settingsViewModel)
                        }
                    }
                }
            }
        }
    }

    drawerInitialTool?.let { initialTool ->
        StudioToolsHubSheet(
            viewModel = studioViewModel,
            voices = voices,
            onExportTxt = {
                txtExportLauncher.launch("${studioViewModel.uiState.value.projectTitle.replace(" ", "_")}.txt")
            },
            onOpenQueue = {
                drawerInitialTool = null
                showDrawerQueueSheet = true
            },
            onDismiss = { drawerInitialTool = null },
            initialSubDialog = initialTool
        )
    }

    if (showDrawerQueueSheet) {
        GenerationQueueSheet(
            viewModel = studioViewModel,
            onDismiss = { showDrawerQueueSheet = false }
        )
    }

    if (showFullPlayer && playbackState.activeJobId != null) {
        val activeJob = jobs.firstOrNull { it.id == playbackState.activeJobId }
        FullAudioPlayerSheet(
            state = playbackState,
            onDismiss = { showFullPlayer = false },
            onTogglePlayPause = { studioViewModel.togglePlayPause() },
            onStop = { studioViewModel.stopPlayback() },
            onSeekTo = { studioViewModel.seekTo(it) },
            onJumpToChunk = { studioViewModel.jumpToChunk(it) },
            onSetSpeed = { studioViewModel.setPlaybackSpeed(it) },
            onSetVolume = { studioViewModel.setVolume(it) },
            onSetLoopA = { studioViewModel.setLoopPointA() },
            onSetLoopB = { studioViewModel.setLoopPointB() },
            onClearLoop = { studioViewModel.clearLoop() },
            onExportSubtitles = { asVtt ->
                val safeTitle = (activeJob?.title ?: playbackState.activeTitle)
                    .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                    .ifBlank { "as_studio_subtitles" }
                if (asVtt) {
                    playerVttLauncher.launch("$safeTitle.vtt")
                } else {
                    playerSrtLauncher.launch("$safeTitle.srt")
                }
            },
            onDownload = {
                val safeTitle = (activeJob?.title ?: playbackState.activeTitle)
                    .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                    .ifBlank { "as_studio_audio" }
                val ext = activeJob?.audioFormat ?: "mp3"
                playerDownloadLauncher.launch("$safeTitle.$ext")
            },
            onShare = {
                val jId = playbackState.activeJobId ?: return@FullAudioPlayerSheet
                historyViewModel.prepareShareUri(jId) { uri, mime ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Audio"))
                }
            },
            onRegenerate = {
                val jId = playbackState.activeJobId ?: return@FullAudioPlayerSheet
                studioViewModel.retryJob(jId)
                showFullPlayer = false
            }
        )
    }
}

@Composable
private fun CompactSidebarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val bgColor = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
    val contentColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

