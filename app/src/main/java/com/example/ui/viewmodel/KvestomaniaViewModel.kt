package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.ExportSummary
import com.example.data.FirestoreNovelRepository
import com.example.data.ImportedZipPreview
import com.example.data.MediaStoreManager
import com.example.data.ProjectExporter
import com.example.data.ProjectImporter
import com.example.data.StarterStory
import com.example.ui.screens.ImportUiState
import com.example.model.AssetKind
import com.example.model.CharacterDef
import com.example.model.CloudSaveSlot
import com.example.model.DialogueChoice
import com.example.model.HudConfig
import com.example.model.MediaAsset
import com.example.model.SceneNode
import com.example.model.StatDef
import com.example.model.StoryProject
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val labelRu: String) {
    LIBRARY("Новеллы"),
    EDITOR("Редактор"),
    CLOUD("Облако")
}

enum class EditorSection(val labelRu: String) {
    SCENES("Сцены"),
    CHARACTERS("Герои"),
    MEDIA("Ресурсы"),
    HUD("Интерфейс")
}

data class PlaybackState(
    val active: Boolean = false,
    val storyId: String = "",
    val currentSceneId: String = "",
    val statValues: Map<String, Int> = emptyMap(),
    val visitedSceneIds: List<String> = emptyList(),
    val isMuted: Boolean = false,
    val lastDeltaBanner: String? = null
)

data class ExportUiState(
    val story: StoryProject? = null,
    val isExporting: Boolean = false,
    val summary: ExportSummary? = null,
    val error: String? = null
)

class KvestomaniaViewModel(
    private val userId: String,
    private val repository: FirestoreNovelRepository,
    val mediaStore: MediaStoreManager,
    private val exporter: ProjectExporter,
    private val importer: ProjectImporter,
    private val soundEngine: SoundEngine
) : ViewModel() {

    private var starterSeedAttempted = false

    val storiesState: StateFlow<UiState<List<StoryProject>>> = repository.observeStories()
        .map<List<StoryProject>, UiState<List<StoryProject>>> { list ->
            if (list.isEmpty() && !starterSeedAttempted) {
                starterSeedAttempted = true
                seedStarterStory()
            } else if (list.isNotEmpty() && _selectedStoryId.value.isBlank()) {
                _selectedStoryId.value = list.first().id
            }
            UiState.Success(list)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.localizedMessage ?: "Не удалось загрузить новеллы"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val savesState: StateFlow<UiState<List<CloudSaveSlot>>> = repository.observeSaves()
        .map<List<CloudSaveSlot>, UiState<List<CloudSaveSlot>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.localizedMessage ?: "Не удалось загрузить сохранения"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _selectedTab = MutableStateFlow(MainTab.LIBRARY)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _editorSection = MutableStateFlow(EditorSection.SCENES)
    val editorSection: StateFlow<EditorSection> = _editorSection.asStateFlow()

    private val _selectedStoryId = MutableStateFlow("")
    val selectedStoryId: StateFlow<String> = _selectedStoryId.asStateFlow()

    private val _editingSceneId = MutableStateFlow<String?>(null)
    val editingSceneId: StateFlow<String?> = _editingSceneId.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackState())
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()

    private val _exportState = MutableStateFlow(ExportUiState())
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _mindmapOpen = MutableStateFlow(false)
    val mindmapOpen: StateFlow<Boolean> = _mindmapOpen.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun seedStarterStory() {
        viewModelScope.launch {
            val starter = StarterStory.createDefaultStory(userId)
            val res = repository.upsertStory(starter)
            if (res.isSuccess) {
                _selectedStoryId.value = starter.id
            } else {
                _messages.tryEmit("Не удалось создать демо-новеллу: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun selectEditorSection(section: EditorSection) {
        _editorSection.value = section
    }

    fun selectStoryForEditing(storyId: String, openEditor: Boolean = true) {
        _selectedStoryId.value = storyId
        _editingSceneId.value = null
        if (openEditor) {
            _selectedTab.value = MainTab.EDITOR
        }
    }

    fun openSceneEditor(sceneId: String?) {
        _editingSceneId.value = sceneId
    }

    fun currentStories(): List<StoryProject> =
        (storiesState.value as? UiState.Success)?.data ?: emptyList()

    fun activeStory(): StoryProject? {
        val list = currentStories()
        return list.firstOrNull { it.id == _selectedStoryId.value } ?: list.firstOrNull()
    }

    // --- Story CRUD ---
    fun createStory(title: String, author: String, synopsis: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val newStory = StarterStory.createBlankStory(userId, title, synopsis, author)
            val res = repository.upsertStory(newStory)
            _isSaving.value = false
            res.onSuccess {
                _selectedStoryId.value = it.id
                _selectedTab.value = MainTab.EDITOR
                _messages.tryEmit("Создана новелла «${it.title}»")
            }.onFailure { err ->
                _messages.tryEmit("Ошибка создания: ${err.localizedMessage}")
            }
        }
    }

    fun saveStory(updated: StoryProject, toast: String? = null) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.upsertStory(updated)
            _isSaving.value = false
            res.onSuccess {
                if (!toast.isNullOrBlank()) _messages.tryEmit(toast)
            }.onFailure { err ->
                _messages.tryEmit("Не удалось сохранить в облако: ${err.localizedMessage}")
            }
        }
    }

    fun deleteStory(story: StoryProject) {
        viewModelScope.launch {
            val res = repository.deleteStory(story.id)
            res.onSuccess {
                if (_selectedStoryId.value == story.id) {
                    _selectedStoryId.value = currentStories().firstOrNull { it.id != story.id }?.id.orEmpty()
                }
                _messages.tryEmit("Удалена новелла «${story.title}»")
            }.onFailure { err ->
                _messages.tryEmit("Ошибка удаления: ${err.localizedMessage}")
            }
        }
    }

    fun addSceneToActiveStory() {
        val story = activeStory() ?: return
        val nextNum = story.scenes.size + 1
        val newId = "scene_${System.currentTimeMillis() % 1000000}_$nextNum"
        val defaultBg = story.backgrounds.firstOrNull()?.id.orEmpty()
        val newScene = SceneNode(
            id = newId,
            title = "Сцена $nextNum",
            speakerId = "",
            text = "Введите текст автора или реплику персонажа…",
            backgroundId = defaultBg,
            nextSceneId = ""
        )
        val updated = story.copy(
            startSceneId = story.startSceneId.ifBlank { newId },
            scenes = story.scenes + newScene
        )
        saveStory(updated)
        _editingSceneId.value = newId
    }

    fun upsertScene(scene: SceneNode) {
        val story = activeStory() ?: return
        val exists = story.scenes.any { it.id == scene.id }
        val newScenes = if (exists) {
            story.scenes.map { if (it.id == scene.id) scene else it }
        } else {
            story.scenes + scene
        }
        saveStory(story.copy(scenes = newScenes), toast = "Сцена сохранена")
    }

    fun deleteScene(sceneId: String) {
        val story = activeStory() ?: return
        if (story.scenes.size <= 1) {
            _messages.tryEmit("В новелле должна оставаться хотя бы одна сцена")
            return
        }
        val filtered = story.scenes
            .filterNot { it.id == sceneId }
            .map { sc ->
                sc.copy(
                    nextSceneId = if (sc.nextSceneId == sceneId) "" else sc.nextSceneId,
                    choices = sc.choices.map { ch ->
                        if (ch.targetSceneId == sceneId) ch.copy(targetSceneId = "") else ch
                    }
                )
            }
        val newStart = if (story.startSceneId == sceneId) filtered.first().id else story.startSceneId
        if (_editingSceneId.value == sceneId) _editingSceneId.value = null
        saveStory(story.copy(startSceneId = newStart, scenes = filtered), toast = "Сцена удалена")
    }

    fun setStartScene(sceneId: String) {
        val story = activeStory() ?: return
        saveStory(story.copy(startSceneId = sceneId), toast = "Назначена стартовая сцена")
    }

    fun upsertCharacter(character: CharacterDef) {
        val story = activeStory() ?: return
        val exists = story.characters.any { it.id == character.id }
        val updatedList = if (exists) {
            story.characters.map { if (it.id == character.id) character else it }
        } else {
            story.characters + character
        }
        saveStory(story.copy(characters = updatedList), toast = "Персонаж сохранён")
    }

    fun deleteCharacter(characterId: String) {
        val story = activeStory() ?: return
        val updatedChars = story.characters.filterNot { it.id == characterId }
        val updatedScenes = story.scenes.map { sc ->
            sc.copy(
                speakerId = if (sc.speakerId == characterId) "" else sc.speakerId,
                charactersOnStage = sc.charactersOnStage.filterNot { it.characterId == characterId }
            )
        }
        saveStory(story.copy(characters = updatedChars, scenes = updatedScenes), toast = "Персонаж удалён")
    }

    fun upsertStat(stat: StatDef) {
        val story = activeStory() ?: return
        val exists = story.stats.any { it.id == stat.id }
        val updated = if (exists) {
            story.stats.map { if (it.id == stat.id) stat else it }
        } else {
            story.stats + stat
        }
        saveStory(story.copy(stats = updated), toast = "Показатель сохранён")
    }

    fun deleteStat(statId: String) {
        val story = activeStory() ?: return
        saveStory(story.copy(stats = story.stats.filterNot { it.id == statId }), toast = "Показатель удалён")
    }

    fun updateHudConfig(config: HudConfig) {
        val story = activeStory() ?: return
        saveStory(story.copy(hudConfig = config))
    }

    fun importAsset(uri: Uri, kind: AssetKind, targetCharacterId: String? = null) {
        val story = activeStory() ?: return
        viewModelScope.launch {
            runCatching {
                mediaStore.importMediaFromUri(uri, kind)
            }.onSuccess { (label, assetKey) ->
                when {
                    kind == AssetKind.CHARACTER && targetCharacterId != null -> {
                        val updatedChars = story.characters.map { ch ->
                            if (ch.id == targetCharacterId) ch.copy(portraitKey = assetKey) else ch
                        }
                        saveStory(story.copy(characters = updatedChars), toast = "Портрет обновлён")
                    }
                    kind == AssetKind.BACKGROUND -> {
                        val asset = MediaAsset(
                            id = "bg_${System.currentTimeMillis() % 1000000}",
                            name = label,
                            assetKey = assetKey,
                            assetKind = AssetKind.BACKGROUND
                        )
                        saveStory(
                            story.copy(backgrounds = story.backgrounds + asset),
                            toast = "Фон «$label» добавлен"
                        )
                    }
                    kind == AssetKind.AUDIO -> {
                        val asset = MediaAsset(
                            id = "audio_${System.currentTimeMillis() % 1000000}",
                            name = label,
                            assetKey = assetKey,
                            assetKind = AssetKind.AUDIO
                        )
                        saveStory(
                            story.copy(audioTracks = story.audioTracks + asset),
                            toast = "Трек «$label» добавлен"
                        )
                    }
                    else -> {
                        _messages.tryEmit("Создайте персонажа, чтобы загрузить ему портрет")
                    }
                }
            }.onFailure { err ->
                _messages.tryEmit("Ошибка загрузки файла: ${err.localizedMessage}")
            }
        }
    }

    fun deleteAsset(asset: MediaAsset) {
        val story = activeStory() ?: return
        when (asset.assetKind) {
            AssetKind.BACKGROUND -> saveStory(
                story.copy(
                    backgrounds = story.backgrounds.filterNot { it.id == asset.id },
                    scenes = story.scenes.map { if (it.backgroundId == asset.id) it.copy(backgroundId = "") else it }
                ),
                toast = "Фон удалён"
            )
            AssetKind.AUDIO -> saveStory(
                story.copy(
                    audioTracks = story.audioTracks.filterNot { it.id == asset.id },
                    scenes = story.scenes.map { if (it.musicId == asset.id) it.copy(musicId = "") else it }
                ),
                toast = "Трек удалён"
            )
            AssetKind.CHARACTER -> Unit
        }
    }

    fun previewAudio(assetKey: String) {
        soundEngine.setMuted(false)
        soundEngine.playTrack(assetKey)
    }

    fun stopAudio() {
        soundEngine.stop()
    }

    // --- Interactive Playback Engine ---
    fun startStory(story: StoryProject, fromSceneId: String? = null, initialStats: Map<String, Int>? = null, visited: List<String>? = null) {
        val startId = fromSceneId?.takeIf { id -> story.scenes.any { it.id == id } }
            ?: story.startSceneId.takeIf { id -> story.scenes.any { it.id == id } }
            ?: story.scenes.firstOrNull()?.id
            ?: return

        val stats = initialStats ?: story.stats.associate { it.id to it.initialValue }
        val scene = story.scenes.firstOrNull { it.id == startId }
        val appliedStats = if (initialStats == null && scene != null) {
            applyEffects(story, stats, scene.entryStatEffects).first
        } else stats

        _selectedStoryId.value = story.id
        _playback.value = PlaybackState(
            active = true,
            storyId = story.id,
            currentSceneId = startId,
            statValues = appliedStats,
            visitedSceneIds = visited ?: listOf(startId),
            isMuted = _playback.value.isMuted,
            lastDeltaBanner = null
        )
        syncMusicForScene(story, scene)
        persistAutoSave(story, _playback.value)
    }

    fun resumeFromSave(slot: CloudSaveSlot) {
        val story = currentStories().firstOrNull { it.id == slot.storyId } ?: run {
            _messages.tryEmit("Новелла для этого сохранения не найдена")
            return
        }
        startStory(
            story = story,
            fromSceneId = slot.sceneId,
            initialStats = slot.statValues.ifEmpty { story.stats.associate { it.id to it.initialValue } },
            visited = slot.visitedSceneIds.ifEmpty { listOf(slot.sceneId) }
        )
        _messages.tryEmit("Загружено: ${slot.slotLabel}")
    }

    fun advanceNextScene() {
        val state = _playback.value
        val story = currentStories().firstOrNull { it.id == state.storyId } ?: return
        val scene = story.scenes.firstOrNull { it.id == state.currentSceneId } ?: return
        if (scene.nextSceneId.isBlank()) return
        goToScene(story, scene.nextSceneId, emptyMap())
    }

    fun chooseOption(choice: DialogueChoice) {
        val state = _playback.value
        val story = currentStories().firstOrNull { it.id == state.storyId } ?: return
        if (choice.targetSceneId.isBlank()) return
        goToScene(story, choice.targetSceneId, choice.statEffects)
    }

    private fun goToScene(story: StoryProject, targetId: String, choiceEffects: Map<String, Int>) {
        val nextScene = story.scenes.firstOrNull { it.id == targetId } ?: run {
            _messages.tryEmit("Целевая сцена не найдена")
            return
        }
        val state = _playback.value
        val (afterChoice, choiceNote) = applyEffects(story, state.statValues, choiceEffects)
        val (afterEntry, entryNote) = applyEffects(story, afterChoice, nextScene.entryStatEffects)
        val note = listOfNotNull(choiceNote, entryNote).joinToString(" • ").ifBlank { null }

        val updatedPlayback = state.copy(
            currentSceneId = nextScene.id,
            statValues = afterEntry,
            visitedSceneIds = (state.visitedSceneIds + nextScene.id).takeLast(500),
            lastDeltaBanner = note
        )
        _playback.value = updatedPlayback
        syncMusicForScene(story, nextScene)
        persistAutoSave(story, updatedPlayback)
    }

    private fun applyEffects(
        story: StoryProject,
        current: Map<String, Int>,
        effects: Map<String, Int>
    ): Pair<Map<String, Int>, String?> {
        if (effects.isEmpty()) return current to null
        val mutable = current.toMutableMap()
        val notes = mutableListOf<String>()
        effects.forEach { (statId, delta) ->
            if (delta == 0) return@forEach
            val def = story.stats.firstOrNull { it.id == statId }
            val oldVal = mutable[statId] ?: def?.initialValue ?: 0
            val min = def?.minValue ?: 0
            val max = def?.maxValue ?: 999
            val newVal = (oldVal + delta).coerceIn(min, max)
            mutable[statId] = newVal
            val label = def?.name ?: statId
            val sign = if (delta > 0) "+$delta" else "$delta"
            notes += "$label $sign"
        }
        return mutable to notes.joinToString(", ").ifBlank { null }
    }

    fun toggleMute() {
        val newMuted = !_playback.value.isMuted
        _playback.update { it.copy(isMuted = newMuted) }
        soundEngine.setMuted(newMuted)
    }

    fun closePlayer() {
        _playback.update { it.copy(active = false) }
        soundEngine.stop()
    }

    private fun syncMusicForScene(story: StoryProject, scene: SceneNode?) {
        if (scene == null || scene.musicId.isBlank()) {
            soundEngine.stop()
            return
        }
        val track = story.audioTracks.firstOrNull { it.id == scene.musicId }
        if (track != null) {
            soundEngine.setMuted(_playback.value.isMuted)
            soundEngine.playTrack(track.assetKey)
        } else {
            soundEngine.stop()
        }
    }

    // --- Cloud Save Slots ---
    private fun persistAutoSave(story: StoryProject, state: PlaybackState) {
        val scene = story.scenes.firstOrNull { it.id == state.currentSceneId } ?: return
        val slot = CloudSaveSlot(
            id = "auto_${story.id}".take(120),
            userId = userId,
            storyId = story.id,
            storyTitle = story.title,
            slotLabel = "Автосохранение",
            sceneId = scene.id,
            sceneTitle = scene.title,
            scenePreview = scene.text.take(140),
            statValues = state.statValues,
            visitedSceneIds = state.visitedSceneIds,
            autoSave = true
        )
        viewModelScope.launch { repository.upsertSave(slot) }
    }

    fun saveManualSlot(label: String) {
        val state = _playback.value
        val story = currentStories().firstOrNull { it.id == state.storyId } ?: return
        val scene = story.scenes.firstOrNull { it.id == state.currentSceneId } ?: return
        val slot = CloudSaveSlot(
            id = "slot_${System.currentTimeMillis()}",
            userId = userId,
            storyId = story.id,
            storyTitle = story.title,
            slotLabel = label.trim().ifBlank { "Слот: ${scene.title.take(24)}" },
            sceneId = scene.id,
            sceneTitle = scene.title,
            scenePreview = scene.text.take(140),
            statValues = state.statValues,
            visitedSceneIds = state.visitedSceneIds,
            autoSave = false
        )
        viewModelScope.launch {
            val res = repository.upsertSave(slot)
            res.onSuccess {
                _messages.tryEmit("Сохранено в облако: ${slot.slotLabel}")
            }.onFailure { err ->
                _messages.tryEmit("Ошибка сохранения: ${err.localizedMessage}")
            }
        }
    }

    fun deleteSaveSlot(saveId: String) {
        viewModelScope.launch {
            val res = repository.deleteSave(saveId)
            res.onSuccess { _messages.tryEmit("Сохранение удалено") }
                .onFailure { _messages.tryEmit("Ошибка удаления сохранения") }
        }
    }

    // --- Export Project (.qmania.zip for APK build) ---
    fun openExportDialog(story: StoryProject) {
        _exportState.value = ExportUiState(story = story, isExporting = true)
        viewModelScope.launch {
            runCatching { exporter.exportProjectToZip(story) }
                .onSuccess { summary ->
                    _exportState.value = ExportUiState(story = story, isExporting = false, summary = summary)
                }
                .onFailure { err ->
                    _exportState.value = ExportUiState(story = story, isExporting = false, error = err.localizedMessage)
                }
        }
    }

    fun dismissExportDialog() {
        _exportState.value = ExportUiState()
    }

    fun saveExportToUri(uri: Uri) {
        val story = _exportState.value.story ?: return
        viewModelScope.launch {
            runCatching { exporter.writeProjectToUri(story, uri) }
                .onSuccess { count ->
                    _messages.tryEmit("Архив проекта сохранён ($count медиа-файлов)")
                }
                .onFailure { err ->
                    _messages.tryEmit("Не удалось записать архив: ${err.localizedMessage}")
                }
        }
    }

    fun shareExportedZip(context: Context) {
        val st = _exportState.value
        val story = st.story ?: return
        val summary = st.summary ?: return
        runCatching {
            val intent = exporter.buildShareIntent(summary.zipFile, story.title)
            context.startActivity(android.content.Intent.createChooser(intent, "Отправить проект"))
        }.onFailure { err ->
            _messages.tryEmit("Не удалось поделиться: ${err.localizedMessage}")
        }
    }

    fun uploadExportToGoogleDrive(context: Context) {
        val st = _exportState.value
        val story = st.story ?: return
        val summary = st.summary ?: return
        runCatching {
            val intent = exporter.buildGoogleDriveIntent(summary.zipFile, story.title)
            context.startActivity(intent)
        }.onFailure { err ->
            _messages.tryEmit("Не удалось открыть Google Диск: ${err.localizedMessage}")
        }
    }

    // --- Mindmap Navigation ---
    fun openMindmap(open: Boolean) {
        _mindmapOpen.value = open
    }

    // --- Import / Restore Project from ZIP ---
    fun startZipImport(uri: Uri) {
        _importState.value = ImportUiState(visible = true, isLoading = true)
        viewModelScope.launch {
            runCatching { importer.inspectAndExtractZip(uri, userId) }
                .onSuccess { preview ->
                    _importState.value = ImportUiState(visible = true, isLoading = false, preview = preview)
                }
                .onFailure { err ->
                    _importState.value = ImportUiState(
                        visible = true,
                        isLoading = false,
                        error = err.localizedMessage ?: "Не удалось прочитать ZIP-архив"
                    )
                }
        }
    }

    fun dismissImportDialog() {
        _importState.value = ImportUiState()
    }

    fun createProjectFromImport(preview: ImportedZipPreview) {
        val newId = "story_${System.currentTimeMillis()}"
        val imported = preview.story.copy(id = newId, userId = userId)
        _importState.value = ImportUiState()
        viewModelScope.launch {
            val res = repository.upsertStory(imported)
            res.onSuccess {
                _selectedStoryId.value = it.id
                _selectedTab.value = MainTab.EDITOR
                _messages.tryEmit("Создан проект «${it.title}» из ZIP")
            }.onFailure { err ->
                _messages.tryEmit("Ошибка импорта: ${err.localizedMessage}")
            }
        }
    }

    fun restoreProjectFromImport(preview: ImportedZipPreview, targetStory: StoryProject) {
        val restored = preview.story.copy(id = targetStory.id, userId = userId)
        _importState.value = ImportUiState()
        viewModelScope.launch {
            val res = repository.upsertStory(restored)
            res.onSuccess {
                _selectedStoryId.value = it.id
                _selectedTab.value = MainTab.EDITOR
                _messages.tryEmit("Проект «${it.title}» восстановлен из ZIP")
            }.onFailure { err ->
                _messages.tryEmit("Ошибка восстановления: ${err.localizedMessage}")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.stop()
    }
}
