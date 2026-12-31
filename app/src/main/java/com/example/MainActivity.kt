package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.SoundEngine
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.FirestoreNovelRepository
import com.example.data.MediaStoreManager
import com.example.data.ProjectExporter
import com.example.data.ProjectImporter
import com.example.model.AssetKind
import com.example.model.UiState
import com.example.ui.screens.CharacterGalleryScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportProjectDialog
import com.example.ui.screens.ImportZipDialog
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MindmapScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PreloaderScreen
import com.example.ui.screens.SavesCloudScreen
import com.example.ui.screens.SceneEditorScreen
import com.example.ui.theme.KvestomaniaTheme
import com.example.ui.viewmodel.KvestomaniaViewModel
import com.example.ui.viewmodel.MainTab
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KvestomaniaTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var showPreloader by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Crossfade(
        targetState = showPreloader,
        animationSpec = tween(380),
        label = "app_preloader_transition"
    ) { loading ->
        if (loading) {
            PreloaderScreen(onFinished = { showPreloader = false })
        } else if (currentUser == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            val user = currentUser!!
            val uid = user.uid
            key(uid) {
                KvestomaniaApp(
                    currentUserId = uid,
                    userEmail = user.email.orEmpty(),
                    userName = user.displayName.orEmpty()
                )
            }
        }
    }
}

@Composable
private fun KvestomaniaApp(
    currentUserId: String,
    userEmail: String,
    userName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KvestomaniaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                val mediaStore = MediaStoreManager(appCtx)
                KvestomaniaViewModel(
                    userId = currentUserId,
                    repository = FirestoreNovelRepository(appCtx),
                    mediaStore = mediaStore,
                    exporter = ProjectExporter(appCtx, mediaStore),
                    importer = ProjectImporter(appCtx, mediaStore),
                    soundEngine = SoundEngine(mediaStore)
                )
            }
        }
    )

    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val savesState by viewModel.savesState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val editorSection by viewModel.editorSection.collectAsStateWithLifecycle()
    val selectedStoryId by viewModel.selectedStoryId.collectAsStateWithLifecycle()
    val editingSceneId by viewModel.editingSceneId.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val mindmapOpen by viewModel.mindmapOpen.collectAsStateWithLifecycle()
    val galleryCharacterId by viewModel.galleryCharacterId.collectAsStateWithLifecycle()

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.startZipImport(uri)
    }
    val launchZipPicker: () -> Unit = {
        zipPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val stories = (storiesState as? UiState.Success)?.data ?: emptyList()
    val saves = (savesState as? UiState.Success)?.data ?: emptyList()
    val activeStory = stories.firstOrNull { it.id == selectedStoryId } ?: stories.firstOrNull()

    // Full-screen immersive Visual Novel Player
    if (playback.active) {
        val playStory = stories.firstOrNull { it.id == playback.storyId }
        if (playStory != null) {
            PlayerScreen(
                story = playStory,
                playback = playback,
                saves = saves,
                mediaStore = viewModel.mediaStore,
                onAdvanceNext = { viewModel.advanceNextScene() },
                onChoose = { viewModel.chooseOption(it) },
                onSubmitInput = { viewModel.submitSlideInput(it) },
                onToggleMute = { viewModel.toggleMute() },
                onSaveSlot = { viewModel.saveManualSlot(it) },
                onLoadSave = { viewModel.resumeFromSave(it) },
                onRestart = { viewModel.startStory(playStory) },
                onStartNewGameFromMenu = { viewModel.startNewGameFromMenu() },
                onOpenSavesFromMenu = { viewModel.openSavesFromMenu() },
                onSetZeroScreen = { viewModel.setZeroScreenMode(it) },
                onEditCurrentScene = { scId ->
                    viewModel.closePlayer()
                    viewModel.selectStoryForEditing(playStory.id, openEditor = true)
                    viewModel.openSceneEditor(scId)
                },
                onClose = { viewModel.closePlayer() }
            )
            return
        }
    }

    // Full-screen Scene Editor
    if (editingSceneId != null && activeStory != null) {
        val targetScene = activeStory.scenes.firstOrNull { it.id == editingSceneId }
        if (targetScene != null) {
            SceneEditorScreen(
                story = activeStory,
                initialScene = targetScene,
                mediaStore = viewModel.mediaStore,
                onSave = { viewModel.upsertScene(it) },
                onPreviewPlay = { sc ->
                    viewModel.openSceneEditor(null)
                    viewModel.startStory(activeStory.copy(
                        scenes = activeStory.scenes.map { if (it.id == sc.id) sc else it }
                    ), fromSceneId = sc.id)
                },
                onDuplicate = { scId ->
                    viewModel.duplicateScene(scId)
                    viewModel.openSceneEditor(null)
                },
                onPreviewSfx = { viewModel.previewSfx(it) },
                onDelete = { viewModel.deleteScene(it) },
                onBack = { viewModel.openSceneEditor(null) }
            )
            return
        }
    }

    // Full-screen Visual Mindmap of Scenes
    if (mindmapOpen && activeStory != null && editingSceneId == null) {
        MindmapScreen(
            story = activeStory,
            onOpenSceneEditor = { scId ->
                viewModel.openSceneEditor(scId)
            },
            onPreviewFromScene = { scId ->
                viewModel.openMindmap(false)
                viewModel.startStory(activeStory, fromSceneId = scId)
            },
            onAddScene = {
                viewModel.addSceneToActiveStory()
            },
            onBack = { viewModel.openMindmap(false) }
        )
        return
    }

    // Full-screen Character Image Gallery
    if (galleryCharacterId != null && activeStory != null) {
        val targetChar = activeStory.characters.firstOrNull { it.id == galleryCharacterId }
        if (targetChar != null) {
            CharacterGalleryScreen(
                character = targetChar,
                mediaStore = viewModel.mediaStore,
                onAddImageFromUri = { uri ->
                    viewModel.importAsset(uri, AssetKind.CHARACTER, targetChar.id)
                },
                onUpdateCharacter = { viewModel.upsertCharacter(it) },
                onBack = { viewModel.openCharacterGallery(null) }
            )
            return
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    viewModel.stopAudio()
                                    viewModel.selectTab(tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelRu
                                    )
                                },
                                label = { Text(tab.labelRu) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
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
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    viewModel.stopAudio()
                                    viewModel.selectTab(tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelRu
                                    )
                                },
                                label = { Text(tab.labelRu) }
                            )
                        }
                    }
                }

                when (selectedTab) {
                    MainTab.LIBRARY -> LibraryScreen(
                        storiesState = storiesState,
                        saves = saves,
                        mediaStore = viewModel.mediaStore,
                        onPlayStory = { viewModel.startStory(it) },
                        onResumeSave = { viewModel.resumeFromSave(it) },
                        onEditStory = { viewModel.selectStoryForEditing(it.id, openEditor = true) },
                        onCreateStory = { title, author, synopsis ->
                            viewModel.createStory(title, author, synopsis)
                        },
                        onUpdateProjectMeta = { storyId, title, author, synopsis ->
                            viewModel.updateProjectMeta(storyId, title, author, synopsis)
                        },
                        onUploadProjectCover = { storyId, uri ->
                            viewModel.uploadProjectCover(storyId, uri)
                        },
                        onDeleteStory = { viewModel.deleteStory(it) },
                        onExportStory = { viewModel.openExportDialog(it) },
                        onImportZip = launchZipPicker
                    )

                    MainTab.EDITOR -> EditorScreen(
                        story = activeStory,
                        section = editorSection,
                        mediaStore = viewModel.mediaStore,
                        onSelectSection = { viewModel.selectEditorSection(it) },
                        onPlayStory = { viewModel.startStory(it) },
                        onExportStory = { viewModel.openExportDialog(it) },
                        onAddScene = { viewModel.addSceneToActiveStory() },
                        onEditScene = { viewModel.openSceneEditor(it) },
                        onDuplicateScene = { viewModel.duplicateScene(it) },
                        onReorderScenes = { from, to -> viewModel.reorderScenes(from, to) },
                        onSetStartScene = { viewModel.setStartScene(it) },
                        onOpenMindmap = { viewModel.openMindmap(true) },
                        onUpsertCharacter = { viewModel.upsertCharacter(it) },
                        onDeleteCharacter = { viewModel.deleteCharacter(it) },
                        onOpenCharacterGallery = { viewModel.openCharacterGallery(it) },
                        onUpsertItem = { viewModel.upsertItem(it) },
                        onDeleteItem = { viewModel.deleteItem(it) },
                        onUpsertStat = { viewModel.upsertStat(it) },
                        onDeleteStat = { viewModel.deleteStat(it) },
                        onRenameVariable = { oldV, newV -> viewModel.renameVariableGlobally(oldV, newV) },
                        onUpdateHudConfig = { viewModel.updateHudConfig(it) },
                        onUpdateZeroScenes = { viewModel.updateZeroScenes(it) },
                        onUpdateFontConfig = { viewModel.updateFontConfig(it) },
                        onImportAsset = { uri, kind, charId ->
                            viewModel.importAsset(uri, kind, charId)
                        },
                        onUpdateAsset = { viewModel.updateAsset(it) },
                        onAddBackgroundAsset = { name, key -> viewModel.addBackgroundAsset(name, key) },
                        onDeleteAsset = { viewModel.deleteAsset(it) },
                        onPreviewAudio = { viewModel.previewAudio(it) },
                        onStopAudio = { viewModel.stopAudio() }
                    )

                    MainTab.CLOUD -> SavesCloudScreen(
                        userEmail = userEmail,
                        userName = userName,
                        savesState = savesState,
                        stories = stories,
                        activeStory = activeStory,
                        onResumeSave = { viewModel.resumeFromSave(it) },
                        onDeleteSave = { viewModel.deleteSaveSlot(it) },
                        onExportActive = { viewModel.openExportDialog(it) },
                        onImportZip = launchZipPicker,
                        onSignOut = {
                            viewModel.stopAudio()
                            signOut(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }

    if (exportState.story != null) {
        ExportProjectDialog(
            state = exportState,
            onSaveToUri = { viewModel.saveExportToUri(it) },
            onUploadToDrive = { viewModel.uploadExportToGoogleDrive(context) },
            onShare = { viewModel.shareExportedZip(context) },
            onOpenScene = { scId ->
                viewModel.dismissExportDialog()
                exportState.story?.let { st ->
                    viewModel.selectStoryForEditing(st.id, openEditor = true)
                    viewModel.openSceneEditor(scId)
                }
            },
            onDismiss = { viewModel.dismissExportDialog() }
        )
    }

    if (importState.visible) {
        ImportZipDialog(
            state = importState,
            activeStory = activeStory,
            onCreateNew = { viewModel.createProjectFromImport(it) },
            onRestoreActive = { preview, target -> viewModel.restoreProjectFromImport(preview, target) },
            onDismiss = { viewModel.dismissImportDialog() }
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.LIBRARY -> if (selected) Icons.Rounded.AutoStories else Icons.Outlined.AutoStories
    MainTab.EDITOR -> if (selected) Icons.Rounded.EditNote else Icons.Outlined.EditNote
    MainTab.CLOUD -> if (selected) Icons.Rounded.Cloud else Icons.Outlined.Cloud
}
