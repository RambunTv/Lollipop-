package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiTranslationService
import com.example.data.LinguaVidRepository
import com.example.data.ThemePreferences
import com.example.data.TranslationMode
import com.example.firebase.configureAppCheck
import com.example.ui.DataUiState
import com.example.ui.LinguaVidViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HomeStudioScreen
import com.example.ui.screens.NewProjectSheet
import com.example.ui.screens.VoicesAndAccountScreen
import com.example.ui.theme.LinguaVidTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

enum class CapCusTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Beranda", Icons.Filled.Home, Icons.Outlined.Home),
    EDITOR("Editor", Icons.Filled.AutoAwesomeMosaic, Icons.Outlined.AutoAwesomeMosaic),
    EXPORT("Hasil", Icons.Filled.FileDownload, Icons.Outlined.FileDownload),
    ACCOUNT("Suara", Icons.Filled.RecordVoiceOver, Icons.Outlined.RecordVoiceOver)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context) }
            val darkMode by themePrefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = true)
            val scope = rememberCoroutineScope()

            LinguaVidTheme(darkTheme = darkMode) {
                CapCusRoot(
                    darkMode = darkMode,
                    onToggleTheme = {
                        scope.launch { themePrefs.setDarkMode(!darkMode) }
                    }
                )
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun CapCusRoot(
    darkMode: Boolean,
    onToggleTheme: () -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            CapCusAuthenticatedApp(
                currentUser = user,
                darkMode = darkMode,
                onToggleTheme = onToggleTheme
            )
        }
    }
}

@Composable
private fun CapCusAuthenticatedApp(
    currentUser: FirebaseUser,
    darkMode: Boolean,
    onToggleTheme: () -> Unit
) {
    val uid = currentUser.uid
    val viewModel: LinguaVidViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LinguaVidViewModel(
                    repository = LinguaVidRepository(db),
                    aiService = AiTranslationService(),
                    currentUserId = uid
                )
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val voicesState by viewModel.voicesState.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val aiProgress by viewModel.aiProgress.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(CapCusTab.HOME) }
    var showNewProjectSheet by remember { mutableStateOf(false) }
    var initialSheetMode by remember { mutableStateOf<TranslationMode?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    LaunchedEffect(errorMessage) {
        val err = errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.clearError()
    }

    // Back navigation for sub-tabs
    BackHandler(enabled = currentTab != CapCusTab.HOME) {
        currentTab = CapCusTab.HOME
    }

    val activeProject = remember(projectsState, selectedProjectId) {
        val list = (projectsState as? DataUiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedProjectId } ?: list.firstOrNull()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentTab == CapCusTab.HOME) {
                    FloatingActionButton(
                        onClick = {
                            initialSheetMode = null
                            showNewProjectSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_upload_video")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Upload & buat proyek baru")
                    }
                }
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar {
                        CapCusTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail {
                        CapCusTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        CapCusTab.HOME -> HomeStudioScreen(
                            projectsState = projectsState,
                            darkMode = darkMode,
                            onToggleTheme = onToggleTheme,
                            onNewProjectClick = { mode ->
                                initialSheetMode = mode
                                showNewProjectSheet = true
                            },
                            onOpenProjectEditor = { projectId ->
                                viewModel.selectProject(projectId)
                                currentTab = CapCusTab.EDITOR
                            },
                            onOpenProjectExport = { projectId ->
                                viewModel.selectProject(projectId)
                                currentTab = CapCusTab.EXPORT
                            },
                            onDeleteProject = { viewModel.deleteProject(it) },
                            onLoadTemplate = { templateKey ->
                                viewModel.loadTemplateProject(templateKey) {
                                    currentTab = CapCusTab.EDITOR
                                }
                            }
                        )

                        CapCusTab.EDITOR -> EditorScreen(
                            project = activeProject,
                            aiProgress = aiProgress,
                            onBack = { currentTab = CapCusTab.HOME },
                            onOpenExport = { currentTab = CapCusTab.EXPORT },
                            onSaveProject = { p, msg -> viewModel.saveProject(p, msg) },
                            onRunTranslate = { p, raw -> viewModel.runAiTranslation(p, raw) },
                            onRunImproveScript = { p -> viewModel.runAiScriptImprover(p) },
                            onRunAutoChapters = { p -> viewModel.runAutoChapters(p) }
                        )

                        CapCusTab.EXPORT -> ExportScreen(
                            project = activeProject,
                            onGoHome = { currentTab = CapCusTab.HOME },
                            onSaveProject = { p, msg -> viewModel.saveProject(p, msg) },
                            onShowMessage = { msg ->
                                snackbarScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )

                        CapCusTab.ACCOUNT -> VoicesAndAccountScreen(
                            currentUser = currentUser,
                            voicesState = voicesState,
                            darkMode = darkMode,
                            onToggleTheme = onToggleTheme,
                            onAddVoice = { viewModel.addCustomVoice(it) },
                            onDeleteVoice = { viewModel.deleteCustomVoice(it) }
                        )
                    }
                }
            }
        }
    }

    if (showNewProjectSheet) {
        NewProjectSheet(
            initialMode = initialSheetMode,
            onDismiss = { showNewProjectSheet = false },
            onCreate = { title, sourceLang, targetLang, mode, durationSec, sourceUri, sourceUrl,
                         thumbnailKey, rawScript, voiceClone, lipSync, emotionPreserve,
                         speakerDiarization, noiseRemoval ->
                showNewProjectSheet = false
                viewModel.createProjectAndMaybeTranslate(
                    title = title,
                    sourceLang = sourceLang,
                    targetLang = targetLang,
                    mode = mode,
                    durationSec = durationSec,
                    sourceUri = sourceUri,
                    sourceUrl = sourceUrl,
                    thumbnailKey = thumbnailKey,
                    rawScript = rawScript,
                    voiceClone = voiceClone,
                    lipSync = lipSync,
                    emotionPreserve = emotionPreserve,
                    speakerDiarization = speakerDiarization,
                    noiseRemoval = noiseRemoval
                ) {
                    currentTab = CapCusTab.EDITOR
                }
            }
        )
    }
}
