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
import com.example.data.ensureUniqueSceneNumbers
import com.example.data.findDuplicateVarOwner
import com.example.data.nextUniqueSceneNumber
import com.example.data.normalizeVarToken
import com.example.data.renameVariableGlobally as renameVarInProject
import com.example.ui.screens.ImportUiState
import com.example.model.AssetKind
import com.example.model.CharacterDef
import com.example.model.CharacterFitMode
import com.example.model.CharacterImageItem
import com.example.model.CloudSaveSlot
import com.example.model.DialogueChoice
import com.example.model.FontConfig
import com.example.model.HudConfig
import com.example.model.MediaAsset
import com.example.model.MusicPlayMode
import com.example.model.SceneNode
import com.example.model.SlideInputMode
import com.example.model.SoundEffect
import com.example.model.StatDef
import com.example.model.StatType
import com.example.model.StoryItem
import com.example.model.StoryProject
import com.example.model.UiState
import com.example.model.ZeroScenesConfig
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
    ITEMS("Вещи"),
    STATS("Показатели"),
    MEDIA("Ресурсы"),
    HUD("Интерфейс")
}

enum class ZeroScreenMode {
    NONE,
    MENU,
    HELP,
    AUTHORS
}

data class PlaybackState(
    val active: Boolean = false,
    val storyId: String = "",
    val currentSceneId: String = "",
    val zeroScreen: ZeroScreenMode = ZeroScreenMode.NONE,
    val statValues: Map<String, Int> = emptyMap(),
    val statTextValues: Map<String, String> = emptyMap(),
    val collectedItemIds: Set<String> = emptySet(),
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

    private val _galleryCharacterId = MutableStateFlow<String?>(null)
    val galleryCharacterId: StateFlow<String?> = _galleryCharacterId.asStateFlow()

    private val _returnToMenuSaves = MutableStateFlow(false)
    val returnToMenuSaves: StateFlow<Boolean> = _returnToMenuSaves.asStateFlow()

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

    fun updateProjectMeta(storyId: String, title: String, author: String, synopsis: String, coverKey: String? = null) {
        val story = currentStories().firstOrNull { it.id == storyId } ?: return
        val updated = story.copy(
            title = title.trim().ifBlank { story.title }.take(120),
            author = author.trim().take(80),
            synopsis = synopsis.trim().take(600),
            coverKey = coverKey ?: story.coverKey
        )
        saveStory(updated, toast = "Проект обновлён")
    }

    fun uploadProjectCover(storyId: String, uri: Uri) {
        val story = currentStories().firstOrNull { it.id == storyId } ?: return
        viewModelScope.launch {
            runCatching {
                mediaStore.importMediaFromUri(uri, AssetKind.BACKGROUND)
            }.onSuccess { (_, assetKey) ->
                saveStory(story.copy(coverKey = assetKey), toast = "Обложка проекта обновлена")
            }.onFailure { err ->
                _messages.tryEmit("Ошибка загрузки обложки: ${err.localizedMessage}")
            }
        }
    }

    fun addSceneToActiveStory() {
        val story = activeStory() ?: return
        val nextNum = nextUniqueSceneNumber(story.scenes)
        val newId = "scene_${System.currentTimeMillis() % 1000000}_$nextNum"
        val defaultBg = story.backgrounds.firstOrNull()?.id.orEmpty()
        val newScene = SceneNode(
            id = newId,
            sceneNumber = nextNum,
            title = "Сцена $nextNum",
            speakerId = "",
            text = "Введите текст автора или реплику персонажа…",
            backgroundId = defaultBg,
            showStats = true,
            nextSceneId = ""
        )
        val updated = story.copy(
            startSceneId = story.startSceneId.ifBlank { newId },
            scenes = ensureUniqueSceneNumbers(story.scenes + newScene)
        )
        saveStory(updated)
        _editingSceneId.value = newId
    }

    fun duplicateScene(sceneId: String) {
        val story = activeStory() ?: return
        val sourceIdx = story.scenes.indexOfFirst { it.id == sceneId }
        if (sourceIdx < 0) return
        val source = story.scenes[sourceIdx]
        val nextNum = nextUniqueSceneNumber(story.scenes)
        val stamp = System.currentTimeMillis() % 1000000
        val newSceneId = "scene_${stamp}_$nextNum"
        val cloned = source.copy(
            id = newSceneId,
            sceneNumber = nextNum,
            title = "${source.title} (копия)".take(120),
            choices = source.choices.mapIndexed { idx, ch ->
                ch.copy(id = "ch_${stamp}_${nextNum}_$idx")
            }
        )
        val nextList = story.scenes.toMutableList().apply {
            add(sourceIdx + 1, cloned)
        }
        saveStory(story.copy(scenes = ensureUniqueSceneNumbers(nextList)), toast = "Создана копия сцены #$nextNum")
    }

    fun reorderScenes(fromIndex: Int, toIndex: Int) {
        val story = activeStory() ?: return
        if (fromIndex == toIndex || fromIndex !in story.scenes.indices || toIndex !in story.scenes.indices) return
        val mutable = story.scenes.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        saveStory(story.copy(scenes = ensureUniqueSceneNumbers(mutable)))
    }

    fun upsertScene(scene: SceneNode) {
        val story = activeStory() ?: return
        val duplicateNum = story.scenes.any { it.id != scene.id && it.sceneNumber == scene.sceneNumber && scene.sceneNumber > 0 }
        if (duplicateNum) {
            _messages.tryEmit("Номер сцены #${scene.sceneNumber} уже занят. Выберите другой.")
            return
        }
        val exists = story.scenes.any { it.id == scene.id }
        val rawScenes = if (exists) {
            story.scenes.map { if (it.id == scene.id) scene else it }
        } else {
            story.scenes + scene
        }
        saveStory(story.copy(scenes = ensureUniqueSceneNumbers(rawScenes)), toast = "Сцена сохранена")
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
                val cfg = sc.inputConfig
                sc.copy(
                    nextSceneId = if (sc.nextSceneId == sceneId) "" else sc.nextSceneId,
                    choices = sc.choices.map { ch ->
                        if (ch.targetSceneId == sceneId) ch.copy(targetSceneId = "") else ch
                    },
                    inputConfig = cfg.copy(
                        nextSceneId = if (cfg.nextSceneId == sceneId) "" else cfg.nextSceneId,
                        onEqualSceneId = if (cfg.onEqualSceneId == sceneId) "" else cfg.onEqualSceneId,
                        onGreaterSceneId = if (cfg.onGreaterSceneId == sceneId) "" else cfg.onGreaterSceneId,
                        onLessSceneId = if (cfg.onLessSceneId == sceneId) "" else cfg.onLessSceneId,
                        onOtherSceneId = if (cfg.onOtherSceneId == sceneId) "" else cfg.onOtherSceneId
                    )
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

    fun upsertItem(item: StoryItem) {
        val story = activeStory() ?: return
        val normalizedVar = normalizeVarToken(item.effectiveVarName())
        val collision = findDuplicateVarOwner(
            story = story,
            candidateVar = normalizedVar,
            excludeItemId = item.id
        )
        if (collision != null) {
            _messages.tryEmit("Переменная \$$normalizedVar уже используется ($collision)")
            return
        }
        val cleanItem = item.copy(
            name = item.name.trim().ifBlank { "Вещь" }.take(60),
            varName = normalizedVar
        )
        val exists = story.items.any { it.id == cleanItem.id }
        val updated = if (exists) {
            story.items.map { if (it.id == cleanItem.id) cleanItem else it }
        } else {
            story.items + cleanItem
        }
        saveStory(story.copy(items = updated), toast = "Вещь сохранена")
    }

    fun deleteItem(itemId: String) {
        val story = activeStory() ?: return
        val updatedItems = story.items.filterNot { it.id == itemId }
        val updatedScenes = story.scenes.map { sc ->
            sc.copy(
                itemsOnStage = sc.itemsOnStage.filterNot { it.itemId == itemId },
                grantItemIds = sc.grantItemIds.filterNot { it == itemId },
                removeItemIds = sc.removeItemIds.filterNot { it == itemId },
                choices = sc.choices.map { ch ->
                    ch.copy(
                        grantItemIds = ch.grantItemIds.filterNot { it == itemId },
                        removeItemIds = ch.removeItemIds.filterNot { it == itemId }
                    )
                }
            )
        }
        saveStory(story.copy(items = updatedItems, scenes = updatedScenes), toast = "Вещь удалена")
    }

    fun renameVariableGlobally(oldVar: String, newVar: String) {
        val story = activeStory() ?: return
        val cleanOld = normalizeVarToken(oldVar)
        val cleanNew = normalizeVarToken(newVar)
        if (cleanOld.isBlank() || cleanNew.isBlank() || cleanOld.equals(cleanNew, ignoreCase = true)) return
        val matchStat = story.stats.firstOrNull { it.effectiveVarName().equals(cleanOld, ignoreCase = true) }
        val matchItem = story.items.firstOrNull { it.effectiveVarName().equals(cleanOld, ignoreCase = true) }
        val collision = findDuplicateVarOwner(
            story = story,
            candidateVar = cleanNew,
            excludeStatId = matchStat?.id,
            excludeItemId = matchItem?.id
        )
        if (collision != null) {
            _messages.tryEmit("Имя \$$cleanNew уже занято ($collision)")
            return
        }
        val updated = renameVarInProject(story, cleanOld, cleanNew)
        saveStory(updated, toast = "Переменная \$$cleanOld переименована в \$$cleanNew")
    }

    fun upsertStat(stat: StatDef) {
        val story = activeStory() ?: return
        val normalizedVar = normalizeVarToken(stat.effectiveVarName())
        val collision = findDuplicateVarOwner(
            story = story,
            candidateVar = normalizedVar,
            excludeStatId = stat.id
        )
        if (collision != null) {
            _messages.tryEmit("Переменная \$$normalizedVar уже используется ($collision)")
            return
        }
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

    fun updateZeroScenes(config: ZeroScenesConfig) {
        val story = activeStory() ?: return
        saveStory(story.copy(zeroScenes = config))
    }

    fun updateFontConfig(config: FontConfig) {
        val story = activeStory() ?: return
        saveStory(story.copy(fontConfig = config))
    }

    fun openCharacterGallery(charId: String?) {
        _galleryCharacterId.value = charId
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
                            if (ch.id == targetCharacterId) {
                                val newImg = CharacterImageItem(
                                    id = "cimg_${System.currentTimeMillis() % 1000000}",
                                    name = label.ifBlank { "Образ ${ch.effectiveGallery().size + 1}" },
                                    imageKey = assetKey,
                                    fitMode = CharacterFitMode.FULL,
                                    fadeBottom = false
                                )
                                val nextGallery = ch.effectiveGallery() + newImg
                                ch.copy(
                                    portraitKey = ch.portraitKey.ifBlank { assetKey },
                                    images = nextGallery
                                )
                            } else ch
                        }
                        saveStory(story.copy(characters = updatedChars), toast = "Изображение «$label» добавлено в галерею")
                    }
                    kind == AssetKind.ITEM -> {
                        if (targetCharacterId != null) {
                            val updatedItems = story.items.map { item ->
                                if (item.id == targetCharacterId) item.copy(imageKey = assetKey) else item
                            }
                            saveStory(story.copy(items = updatedItems), toast = "Изображение вещи обновлено")
                        } else {
                            var idx = story.items.size + 1
                            var candidateVar = "item_$idx"
                            while (findDuplicateVarOwner(story, candidateVar) != null) {
                                idx++
                                candidateVar = "item_$idx"
                            }
                            val newItem = StoryItem(
                                id = "item_${System.currentTimeMillis() % 1000000}",
                                name = label.ifBlank { "Вещь $idx" }.take(60),
                                varName = candidateVar,
                                imageKey = assetKey
                            )
                            saveStory(story.copy(items = story.items + newItem), toast = "Вещь «${newItem.name}» добавлена (\$$candidateVar)")
                        }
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
                    kind == AssetKind.FONT -> {
                        val asset = MediaAsset(
                            id = "font_${System.currentTimeMillis() % 1000000}",
                            name = label,
                            assetKey = assetKey,
                            assetKind = AssetKind.FONT
                        )
                        saveStory(
                            story.copy(customFonts = story.customFonts + asset),
                            toast = "Шрифт «$label» добавлен"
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
                    scenes = story.scenes.map { sc ->
                        sc.copy(
                            musicId = if (sc.musicId == asset.id) "" else sc.musicId,
                            onceMusicId = if (sc.onceMusicId == asset.id) "" else sc.onceMusicId
                        )
                    }
                ),
                toast = "Трек удалён"
            )
            AssetKind.FONT -> {
                val fc = story.fontConfig
                saveStory(
                    story.copy(
                        customFonts = story.customFonts.filterNot { it.id == asset.id },
                        fontConfig = fc.copy(
                            menuTitleFontId = if (fc.menuTitleFontId == asset.id) "" else fc.menuTitleFontId,
                            menuDescFontId = if (fc.menuDescFontId == asset.id) "" else fc.menuDescFontId,
                            menuItemsFontId = if (fc.menuItemsFontId == asset.id) "" else fc.menuItemsFontId,
                            defaultSlideFontId = if (fc.defaultSlideFontId == asset.id) "" else fc.defaultSlideFontId
                        ),
                        scenes = story.scenes.map { sc ->
                            if (sc.slideFontId == asset.id) sc.copy(slideFontId = "") else sc
                        }
                    ),
                    toast = "Шрифт удалён"
                )
            }
            AssetKind.CHARACTER, AssetKind.ITEM -> Unit
        }
    }

    fun updateAsset(updated: MediaAsset) {
        val story = activeStory() ?: return
        val cleanName = updated.name.trim().ifBlank { updated.name }.take(48)
        val normalized = updated.copy(name = cleanName)
        when (normalized.assetKind) {
            AssetKind.BACKGROUND -> saveStory(
                story.copy(
                    backgrounds = story.backgrounds.map { if (it.id == normalized.id) normalized else it }
                ),
                toast = "Фон обновлён"
            )
            AssetKind.AUDIO -> saveStory(
                story.copy(
                    audioTracks = story.audioTracks.map { if (it.id == normalized.id) normalized else it }
                ),
                toast = "Название трека обновлено"
            )
            AssetKind.FONT -> saveStory(
                story.copy(
                    customFonts = story.customFonts.map { if (it.id == normalized.id) normalized else it }
                ),
                toast = "Название шрифта обновлено"
            )
            AssetKind.CHARACTER, AssetKind.ITEM -> Unit
        }
    }

    fun addBackgroundAsset(name: String, assetKey: String) {
        val story = activeStory() ?: return
        val asset = MediaAsset(
            id = "bg_${System.currentTimeMillis() % 1000000}",
            name = name.trim().ifBlank { "Фон" }.take(48),
            assetKey = assetKey,
            assetKind = AssetKind.BACKGROUND
        )
        saveStory(
            story.copy(backgrounds = story.backgrounds + asset),
            toast = "Сохранена копия фона «${asset.name}»"
        )
    }

    fun previewAudio(assetKey: String) {
        soundEngine.setMuted(false)
        soundEngine.playTrack(assetKey)
    }

    fun stopAudio() {
        soundEngine.stop()
    }

    fun previewSfx(effect: SoundEffect) {
        soundEngine.playSfx(effect, ignoreMute = true)
    }

    // --- Interactive Playback Engine ---
    fun startStory(
        story: StoryProject,
        fromSceneId: String? = null,
        initialStats: Map<String, Int>? = null,
        initialTextStats: Map<String, String>? = null,
        initialCollectedItems: Set<String>? = null,
        visited: List<String>? = null,
        bypassZeroMenu: Boolean = false
    ) {
        val hasMenuButtons = story.zeroScenes.newGameEnabled ||
            story.zeroScenes.continueEnabled ||
            story.zeroScenes.helpEnabled ||
            story.zeroScenes.authorsEnabled

        // Show optional zero-scene menu when launching from start and menu is enabled
        if (!bypassZeroMenu && fromSceneId == null && initialStats == null && story.zeroScenes.menuEnabled && hasMenuButtons) {
            _selectedStoryId.value = story.id
            _playback.value = PlaybackState(
                active = true,
                storyId = story.id,
                currentSceneId = story.startSceneId.ifBlank { story.scenes.firstOrNull()?.id.orEmpty() },
                zeroScreen = ZeroScreenMode.MENU,
                statValues = story.stats.filter { it.statType == StatType.NUMBER }.associate { it.id to it.initialValue },
                statTextValues = story.stats.filter { it.statType != StatType.NUMBER }.associate {
                    it.id to if (it.statType == StatType.BOOLEAN) {
                        com.example.model.formatBooleanStatValue(com.example.model.parseBooleanStatValue(it.initialTextValue))
                    } else it.initialTextValue
                },
                collectedItemIds = emptySet(),
                visitedSceneIds = emptyList(),
                isMuted = _playback.value.isMuted,
                lastDeltaBanner = null
            )
            soundEngine.stop()
            return
        }

        val startId = fromSceneId?.takeIf { id -> story.scenes.any { it.id == id } }
            ?: story.startSceneId.takeIf { id -> story.scenes.any { it.id == id } }
            ?: story.scenes.firstOrNull()?.id
            ?: return

        val numStats = initialStats ?: story.stats.filter { it.statType == StatType.NUMBER }.associate { it.id to it.initialValue }
        val txtStats = initialTextStats ?: story.stats.filter { it.statType != StatType.NUMBER }.associate {
            it.id to if (it.statType == StatType.BOOLEAN) {
                com.example.model.formatBooleanStatValue(com.example.model.parseBooleanStatValue(it.initialTextValue))
            } else it.initialTextValue
        }
        val scene = story.scenes.firstOrNull { it.id == startId }
        val applied = if (initialStats == null && scene != null) {
            applySceneValues(story, numStats, txtStats, scene.entryStatEffects, scene.entryStatValues)
        } else Triple(numStats, txtStats, null)

        val validItemIds = story.items.map { it.id }.toSet()
        val itemsAfterStart = if (initialCollectedItems != null) {
            initialCollectedItems.intersect(validItemIds)
        } else if (scene != null) {
            val base = mutableSetOf<String>()
            scene.itemsOnStage.forEach { if (it.itemId in validItemIds) base.add(it.itemId) }
            scene.grantItemIds.forEach { if (it in validItemIds) base.add(it) }
            scene.removeItemIds.forEach { base.remove(it) }
            base
        } else emptySet()

        _selectedStoryId.value = story.id
        _returnToMenuSaves.value = false
        _playback.value = PlaybackState(
            active = true,
            storyId = story.id,
            currentSceneId = startId,
            zeroScreen = ZeroScreenMode.NONE,
            statValues = applied.first,
            statTextValues = applied.second,
            collectedItemIds = itemsAfterStart,
            visitedSceneIds = visited ?: listOf(startId),
            isMuted = _playback.value.isMuted,
            lastDeltaBanner = null
        )
        syncMusicForScene(story, scene)
        if (scene != null) soundEngine.playSfx(scene.soundEffect)
        persistAutoSave(story, _playback.value)
    }

    fun setZeroScreenMode(mode: ZeroScreenMode) {
        _playback.update { it.copy(zeroScreen = mode) }
    }

    fun openSavesFromMenu() {
        _returnToMenuSaves.value = true
        _playback.update { it.copy(active = false) }
        soundEngine.stop()
        _selectedTab.value = MainTab.CLOUD
    }

    fun startNewGameFromMenu() {
        val story = currentStories().firstOrNull { it.id == _playback.value.storyId } ?: return
        startStory(story, bypassZeroMenu = true)
    }

    fun resumeFromSave(slot: CloudSaveSlot) {
        val story = currentStories().firstOrNull { it.id == slot.storyId } ?: run {
            _messages.tryEmit("Новелла для этого сохранения не найдена")
            return
        }
        startStory(
            story = story,
            fromSceneId = slot.sceneId,
            initialStats = slot.statValues.ifEmpty { story.stats.filter { it.statType == StatType.NUMBER }.associate { it.id to it.initialValue } },
            initialTextStats = slot.statTextValues.ifEmpty {
                story.stats.filter { it.statType != StatType.NUMBER }.associate {
                    it.id to if (it.statType == StatType.BOOLEAN) {
                        com.example.model.formatBooleanStatValue(com.example.model.parseBooleanStatValue(it.initialTextValue))
                    } else it.initialTextValue
                }
            },
            initialCollectedItems = slot.collectedItemIds.toSet(),
            visited = slot.visitedSceneIds.ifEmpty { listOf(slot.sceneId) },
            bypassZeroMenu = true
        )
        _messages.tryEmit("Загружено: ${slot.slotLabel}")
    }

    fun advanceNextScene() {
        val state = _playback.value
        val story = currentStories().firstOrNull { it.id == state.storyId } ?: return
        val scene = story.scenes.firstOrNull { it.id == state.currentSceneId } ?: return
        if (scene.nextSceneId.isBlank()) return
        goToScene(story, scene.nextSceneId, emptyMap(), emptyMap())
    }

    fun chooseOption(choice: DialogueChoice) {
        val state = _playback.value
        val story = currentStories().firstOrNull { it.id == state.storyId } ?: return
        if (choice.targetSceneId.isBlank()) return
        goToScene(
            story = story,
            targetId = choice.targetSceneId,
            choiceEffects = choice.statEffects,
            choiceSetValues = choice.statSetValues,
            choiceGrantItems = choice.grantItemIds,
            choiceRemoveItems = choice.removeItemIds
        )
    }

    fun submitSlideInput(rawInput: String) {
        val state = _playback.value
        val story = currentStories().firstOrNull { it.id == state.storyId } ?: return
        val scene = story.scenes.firstOrNull { it.id == state.currentSceneId } ?: return
        val cfg = scene.inputConfig
        if (cfg.mode == SlideInputMode.NONE) return
        val trimmed = rawInput.trim()
        val normalizedTarget = normalizeVarToken(cfg.targetVarName)
        val matchedStat = story.stats.firstOrNull {
            it.id == cfg.targetVarName || normalizeVarToken(it.effectiveVarName()) == normalizedTarget
        }

        when (cfg.mode) {
            SlideInputMode.NONE -> return
            SlideInputMode.ASSIGN_VARIABLE -> {
                val updatedNums = state.statValues.toMutableMap()
                val updatedTexts = state.statTextValues.toMutableMap()
                val banner = if (matchedStat != null) {
                    if (matchedStat.statType == StatType.NUMBER) {
                        val parsed = trimmed.toIntOrNull()
                        if (parsed != null) {
                            val bounded = parsed.coerceIn(matchedStat.minValue, matchedStat.maxValue.coerceAtLeast(parsed))
                            updatedNums[matchedStat.id] = bounded
                            "${matchedStat.name}: $bounded"
                        } else {
                            updatedTexts[matchedStat.id] = trimmed
                            "${matchedStat.name}: $trimmed"
                        }
                    } else if (matchedStat.statType == StatType.BOOLEAN) {
                        val normalized = com.example.model.formatBooleanStatValue(com.example.model.parseBooleanStatValue(trimmed))
                        updatedTexts[matchedStat.id] = normalized
                        "${matchedStat.name}: $normalized"
                    } else {
                        updatedTexts[matchedStat.id] = trimmed
                        "${matchedStat.name}: $trimmed"
                    }
                } else {
                    if (normalizedTarget.isNotBlank()) updatedTexts[normalizedTarget] = trimmed
                    null
                }
                val targetId = cfg.nextSceneId.ifBlank { scene.nextSceneId }
                if (targetId.isBlank()) {
                    val nextState = state.copy(
                        statValues = updatedNums,
                        statTextValues = updatedTexts,
                        lastDeltaBanner = banner
                    )
                    _playback.value = nextState
                    persistAutoSave(story, nextState)
                    return
                }
                _playback.value = state.copy(
                    statValues = updatedNums,
                    statTextValues = updatedTexts,
                    lastDeltaBanner = banner
                )
                goToScene(story, targetId, emptyMap(), emptyMap())
            }
            SlideInputMode.COMPARE_VARIABLE -> {
                val currentValueStr = when {
                    matchedStat != null && matchedStat.statType == StatType.NUMBER ->
                        (state.statValues[matchedStat.id] ?: matchedStat.initialValue).toString()
                    matchedStat != null ->
                        state.statTextValues[matchedStat.id] ?: matchedStat.initialTextValue
                    normalizedTarget.isNotBlank() -> {
                        val matchedItem = story.items.firstOrNull {
                            it.id == cfg.targetVarName || normalizeVarToken(it.effectiveVarName()) == normalizedTarget
                        }
                        state.statTextValues[normalizedTarget] ?: matchedItem?.name.orEmpty()
                    }
                    else -> ""
                }.trim()

                val inputNum = trimmed.toDoubleOrNull()
                val currentNum = currentValueStr.toDoubleOrNull()
                val targetId = if (inputNum != null && currentNum != null) {
                    when {
                        inputNum == currentNum -> cfg.onEqualSceneId
                        inputNum > currentNum -> cfg.onGreaterSceneId.ifBlank { cfg.onOtherSceneId }
                        else -> cfg.onLessSceneId.ifBlank { cfg.onOtherSceneId }
                    }
                } else {
                    if (trimmed.equals(currentValueStr, ignoreCase = true)) {
                        cfg.onEqualSceneId
                    } else {
                        cfg.onOtherSceneId
                    }
                }.ifBlank { scene.nextSceneId }

                if (targetId.isBlank()) {
                    _messages.tryEmit("Не задана целевая сцена для этого результата сравнения")
                    return
                }
                goToScene(story, targetId, emptyMap(), emptyMap())
            }
        }
    }

    private fun goToScene(
        story: StoryProject,
        targetId: String,
        choiceEffects: Map<String, Int>,
        choiceSetValues: Map<String, String>,
        choiceGrantItems: List<String> = emptyList(),
        choiceRemoveItems: List<String> = emptyList()
    ) {
        val nextScene = story.scenes.firstOrNull { it.id == targetId } ?: run {
            _messages.tryEmit("Целевая сцена не найдена")
            return
        }
        val state = _playback.value
        val afterChoice = applySceneValues(story, state.statValues, state.statTextValues, choiceEffects, choiceSetValues)
        val afterEntry = applySceneValues(story, afterChoice.first, afterChoice.second, nextScene.entryStatEffects, nextScene.entryStatValues)

        val validItemIds = story.items.map { it.id }.toSet()
        val nextInventory = state.collectedItemIds.toMutableSet()
        val itemNotes = mutableListOf<String>()

        fun grant(id: String) {
            if (id in validItemIds && nextInventory.add(id)) {
                story.items.firstOrNull { it.id == id }?.let { itemNotes += "+ ${it.name}" }
            }
        }
        fun remove(id: String) {
            if (nextInventory.remove(id)) {
                story.items.firstOrNull { it.id == id }?.let { itemNotes += "− ${it.name}" }
            }
        }

        choiceGrantItems.forEach(::grant)
        choiceRemoveItems.forEach(::remove)
        nextScene.itemsOnStage.forEach { grant(it.itemId) }
        nextScene.grantItemIds.forEach(::grant)
        nextScene.removeItemIds.forEach(::remove)

        val note = listOfNotNull(
            afterChoice.third,
            afterEntry.third,
            itemNotes.joinToString(", ").ifBlank { null }
        ).joinToString(" • ").ifBlank { null }

        val updatedPlayback = state.copy(
            currentSceneId = nextScene.id,
            zeroScreen = ZeroScreenMode.NONE,
            statValues = afterEntry.first,
            statTextValues = afterEntry.second,
            collectedItemIds = nextInventory,
            visitedSceneIds = (state.visitedSceneIds + nextScene.id).takeLast(500),
            lastDeltaBanner = note
        )
        _playback.value = updatedPlayback
        syncMusicForScene(story, nextScene)
        soundEngine.playSfx(nextScene.soundEffect)
        persistAutoSave(story, updatedPlayback)
    }

    private fun applySceneValues(
        story: StoryProject,
        currentNums: Map<String, Int>,
        currentTexts: Map<String, String>,
        deltas: Map<String, Int>,
        manualSetValues: Map<String, String>
    ): Triple<Map<String, Int>, Map<String, String>, String?> {
        val nums = currentNums.toMutableMap()
        val texts = currentTexts.toMutableMap()
        val notes = mutableListOf<String>()

        // Legacy deltas (only applied when no manual value overrides that stat)
        deltas.forEach { (statId, delta) ->
            if (delta == 0 || manualSetValues.containsKey(statId)) return@forEach
            val def = story.stats.firstOrNull { it.id == statId } ?: return@forEach
            if (def.statType != StatType.NUMBER) return@forEach
            val oldVal = nums[statId] ?: def.initialValue
            val newVal = (oldVal + delta).coerceIn(def.minValue, def.maxValue)
            nums[statId] = newVal
            val sign = if (delta > 0) "+$delta" else "$delta"
            notes += "${def.name} $sign"
        }

        // Manual absolute values (numeric, text, or boolean toggle)
        manualSetValues.forEach { (statId, rawValue) ->
            val def = story.stats.firstOrNull { it.id == statId } ?: return@forEach
            when (def.statType) {
                StatType.TEXT -> {
                    val oldVal = texts[statId] ?: def.initialTextValue
                    texts[statId] = rawValue
                    if (oldVal != rawValue) notes += "${def.name}: $rawValue"
                }
                StatType.BOOLEAN -> {
                    val normalized = com.example.model.formatBooleanStatValue(com.example.model.parseBooleanStatValue(rawValue))
                    val oldVal = texts[statId] ?: def.defaultDisplayValue()
                    texts[statId] = normalized
                    if (oldVal != normalized) notes += "${def.name}: $normalized"
                }
                StatType.NUMBER -> {
                    val parsed = rawValue.trim().toIntOrNull() ?: return@forEach
                    val oldVal = nums[statId] ?: def.initialValue
                    val bounded = parsed.coerceIn(def.minValue, def.maxValue.coerceAtLeast(parsed))
                    nums[statId] = bounded
                    if (oldVal != bounded) notes += "${def.name}: $bounded"
                }
            }
        }
        return Triple(nums, texts, notes.joinToString(", ").ifBlank { null })
    }

    fun toggleMute() {
        val newMuted = !_playback.value.isMuted
        _playback.update { it.copy(isMuted = newMuted) }
        soundEngine.setMuted(newMuted)
    }

    fun closePlayer() {
        _playback.update { it.copy(active = false, zeroScreen = ZeroScreenMode.NONE) }
        soundEngine.stop()
    }

    private fun syncMusicForScene(story: StoryProject, scene: SceneNode?) {
        if (scene == null) {
            soundEngine.stop()
            return
        }
        val legacyOnceId = if (scene.musicId.isNotBlank() && scene.musicPlayMode == MusicPlayMode.ONCE && scene.onceMusicId.isBlank()) {
            scene.musicId
        } else {
            scene.onceMusicId
        }
        val loopId = if (scene.musicId.isNotBlank() && scene.musicPlayMode == MusicPlayMode.ONCE && scene.onceMusicId.isBlank()) {
            ""
        } else {
            scene.musicId
        }
        val loopKey = story.audioTracks.firstOrNull { it.id == loopId }?.assetKey.orEmpty()
        val onceKey = story.audioTracks.firstOrNull { it.id == legacyOnceId }?.assetKey.orEmpty()
        soundEngine.setMuted(_playback.value.isMuted)
        soundEngine.playSceneAudio(
            loopAssetKey = loopKey,
            onceAssetKey = onceKey,
            sceneTag = "${scene.id}_${_playback.value.visitedSceneIds.size}",
            onceDelayMs = 1000L
        )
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
            statTextValues = state.statTextValues,
            collectedItemIds = state.collectedItemIds.toList(),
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
            statTextValues = state.statTextValues,
            collectedItemIds = state.collectedItemIds.toList(),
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
