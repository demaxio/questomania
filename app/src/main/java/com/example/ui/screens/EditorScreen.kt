package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatClear
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp
import com.example.data.MediaStoreManager
import com.example.data.RICH_TEXT_COLORS
import com.example.data.RichTextVisualTransformation
import com.example.data.STAT_PALETTE_32_COLORS
import com.example.data.adjustSpansForTextEdit
import com.example.data.applyStyleToRange
import com.example.data.clearStylesInRange
import com.example.data.findDuplicateVarOwner
import com.example.data.formatAspectRatioInfo
import com.example.data.getActiveStyleAtSelection
import com.example.data.matchesSceneQuery
import com.example.data.normalizeVarToken
import com.example.data.validateProject
import com.example.model.AssetKind
import com.example.model.CharacterDef
import com.example.model.CharacterImageItem
import com.example.model.FontConfig
import com.example.model.HudConfig
import com.example.model.MediaAsset
import com.example.model.MusicPlayMode
import com.example.model.NO_BACKGROUND_ID
import com.example.model.RichTextSpan
import com.example.model.StatDef
import com.example.model.StatType
import com.example.model.StoryItem
import com.example.model.StoryProject
import com.example.model.ZeroBgStyle
import com.example.model.ZeroScenesConfig
import com.example.model.formatBooleanStatValue
import com.example.model.parseBooleanStatValue
import com.example.ui.components.StoryImage
import com.example.ui.components.parseHexColor
import com.example.ui.viewmodel.EditorSection
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    story: StoryProject?,
    section: EditorSection,
    mediaStore: MediaStoreManager,
    onSelectSection: (EditorSection) -> Unit,
    onPlayStory: (StoryProject) -> Unit,
    onExportStory: (StoryProject) -> Unit,
    onAddScene: () -> Unit,
    onEditScene: (String) -> Unit,
    onDuplicateScene: (String) -> Unit = {},
    onReorderScenes: (Int, Int) -> Unit = { _, _ -> },
    onSetStartScene: (String) -> Unit,
    onOpenMindmap: () -> Unit,
    onUpsertCharacter: (CharacterDef) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onOpenCharacterGallery: (String) -> Unit = {},
    onUpsertItem: (StoryItem) -> Unit = {},
    onDeleteItem: (String) -> Unit = {},
    onUpsertStat: (StatDef) -> Unit,
    onDeleteStat: (String) -> Unit,
    onRenameVariable: (String, String) -> Unit = { _, _ -> },
    onUpdateHudConfig: (HudConfig) -> Unit,
    onUpdateZeroScenes: (ZeroScenesConfig) -> Unit = {},
    onUpdateFontConfig: (FontConfig) -> Unit = {},
    onImportAsset: (Uri, AssetKind, String?) -> Unit,
    onUpdateAsset: (MediaAsset) -> Unit = {},
    onAddBackgroundAsset: (name: String, assetKey: String) -> Unit = { _, _ -> },
    onDeleteAsset: (MediaAsset) -> Unit,
    onPreviewAudio: (String) -> Unit,
    onStopAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (story == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Выберите или создайте новеллу во вкладке «Новеллы»",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var targetCharIdForPhoto by remember { mutableStateOf<String?>(null) }
    var croppingBg by remember { mutableStateOf<MediaAsset?>(null) }
    var croppingItem by remember { mutableStateOf<StoryItem?>(null) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var usageSearchVar by remember { mutableStateOf<String?>(null) }

    croppingItem?.let { targetItem ->
        ImageCropEditorScreen(
            assetKey = targetItem.imageKey,
            imageName = targetItem.name,
            kind = AssetKind.ITEM,
            mediaStore = mediaStore,
            onSaved = { newKey, saveAsNew ->
                if (saveAsNew) {
                    var idx = story.items.size + 1
                    var candidate = "${normalizeVarToken(targetItem.effectiveVarName())}_$idx"
                    while (findDuplicateVarOwner(story, candidate) != null) {
                        idx++
                        candidate = "${normalizeVarToken(targetItem.effectiveVarName())}_$idx"
                    }
                    onUpsertItem(
                        targetItem.copy(
                            id = "item_${System.currentTimeMillis() % 1000000}",
                            name = "${targetItem.name} (обрезка)".take(60),
                            varName = candidate,
                            imageKey = newKey
                        )
                    )
                } else {
                    onUpsertItem(targetItem.copy(imageKey = newKey))
                }
                croppingItem = null
            },
            onBack = { croppingItem = null }
        )
        return
    }

    croppingBg?.let { targetBg ->
        ImageCropEditorScreen(
            assetKey = targetBg.assetKey,
            imageName = targetBg.name,
            kind = AssetKind.BACKGROUND,
            mediaStore = mediaStore,
            onSaved = { newKey, saveAsNew ->
                if (saveAsNew) {
                    onAddBackgroundAsset("${targetBg.name} (обрезка)".take(48), newKey)
                } else {
                    onUpdateAsset(targetBg.copy(assetKey = newKey))
                }
                croppingBg = null
            },
            onBack = { croppingBg = null }
        )
        return
    }

    val bgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportAsset(uri, AssetKind.BACKGROUND, null)
    }

    val bgExplorerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAsset(uri, AssetKind.BACKGROUND, null)
    }

    val charPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val cid = targetCharIdForPhoto
        if (uri != null && cid != null) onImportAsset(uri, AssetKind.CHARACTER, cid)
        targetCharIdForPhoto = null
    }

    val charExplorerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cid = targetCharIdForPhoto
        if (uri != null && cid != null) onImportAsset(uri, AssetKind.CHARACTER, cid)
        targetCharIdForPhoto = null
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAsset(uri, AssetKind.AUDIO, null)
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAsset(uri, AssetKind.FONT, null)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 3
                )
                Text(
                    text = "Редактор сценария и ресурсов",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showValidationDialog = true },
                    modifier = Modifier.testTag("editor_validate_button")
                ) {
                    Icon(
                        Icons.Rounded.FactCheck,
                        contentDescription = "Проверка проекта",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = {
                        usageSearchVar = story.stats.firstOrNull()?.effectiveVarName()
                            ?: story.items.firstOrNull()?.effectiveVarName()
                            ?: ""
                    },
                    modifier = Modifier.testTag("editor_find_var_button")
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "Поиск переменных",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = { onExportStory(story) },
                    modifier = Modifier.testTag("editor_export_button")
                ) {
                    Icon(
                        Icons.Rounded.FileUpload,
                        contentDescription = "Экспорт проекта",
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
                Button(
                    onClick = { onPlayStory(story) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("editor_play_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Тест", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EditorSection.entries.forEach { sec ->
                FilterChip(
                    selected = section == sec,
                    onClick = { onSelectSection(sec) },
                    label = { Text(sec.labelRu, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("editor_tab_${sec.name.lowercase()}")
                )
            }
        }

        when (section) {
            EditorSection.SCENES -> ScenesTab(
                story = story,
                mediaStore = mediaStore,
                onAddScene = onAddScene,
                onEditScene = onEditScene,
                onDuplicateScene = onDuplicateScene,
                onReorderScenes = onReorderScenes,
                onSetStartScene = onSetStartScene,
                onOpenMindmap = onOpenMindmap,
                onOpenMenuSettings = { onSelectSection(EditorSection.HUD) }
            )

            EditorSection.CHARACTERS -> CharactersTab(
                story = story,
                mediaStore = mediaStore,
                onUpsertCharacter = onUpsertCharacter,
                onDeleteCharacter = onDeleteCharacter,
                onOpenGallery = onOpenCharacterGallery,
                onPickPortrait = { charId ->
                    targetCharIdForPhoto = charId
                    charPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onPickPortraitExplorer = { charId ->
                    targetCharIdForPhoto = charId
                    charExplorerPicker.launch(arrayOf("image/*"))
                }
            )

            EditorSection.ITEMS -> ItemsTab(
                story = story,
                mediaStore = mediaStore,
                onUpsertItem = onUpsertItem,
                onDeleteItem = onDeleteItem,
                onAddItemFromUri = { uri -> onImportAsset(uri, AssetKind.ITEM, null) },
                onOpenCropEditor = { item -> croppingItem = item },
                onFindUsage = { token -> usageSearchVar = token }
            )

            EditorSection.STATS -> StatsTab(
                story = story,
                onUpsertStat = onUpsertStat,
                onDeleteStat = onDeleteStat,
                onFindUsage = { token -> usageSearchVar = token }
            )

            EditorSection.MEDIA -> MediaTab(
                story = story,
                mediaStore = mediaStore,
                onAddBackground = {
                    bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onAddBackgroundExplorer = {
                    bgExplorerPicker.launch(arrayOf("image/*"))
                },
                onAddAudio = {
                    audioPicker.launch(arrayOf("audio/*"))
                },
                onUpdateAsset = onUpdateAsset,
                onCropBackground = { bg -> croppingBg = bg },
                onDeleteAsset = onDeleteAsset,
                onPreviewAudio = onPreviewAudio,
                onStopAudio = onStopAudio
            )

            EditorSection.HUD -> HudTab(
                story = story,
                onUpdateHudConfig = onUpdateHudConfig,
                onUpdateZeroScenes = onUpdateZeroScenes,
                onUpdateFontConfig = onUpdateFontConfig,
                onImportFont = {
                    fontPicker.launch(
                        arrayOf("font/ttf", "application/x-font-ttf", "font/otf", "application/octet-stream", "*/*")
                    )
                },
                onDeleteFont = onDeleteAsset
            )
        }
    }

    if (showValidationDialog) {
        val issues = remember(story) { validateProject(story) }
        ProjectValidationDialog(
            issues = issues,
            onOpenScene = onEditScene,
            onDismiss = { showValidationDialog = false },
            onProceedExport = { onExportStory(story) }
        )
    }

    usageSearchVar?.let { initialToken ->
        VariableUsageDialog(
            story = story,
            initialVarToken = initialToken,
            onOpenScene = onEditScene,
            onRenameVariable = onRenameVariable,
            onDismiss = { usageSearchVar = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenesTab(
    story: StoryProject,
    mediaStore: MediaStoreManager,
    onAddScene: () -> Unit,
    onEditScene: (String) -> Unit,
    onDuplicateScene: (String) -> Unit,
    onReorderScenes: (Int, Int) -> Unit,
    onSetStartScene: (String) -> Unit,
    onOpenMindmap: () -> Unit,
    onOpenMenuSettings: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredScenes = remember(story.scenes, searchQuery) {
        if (searchQuery.isBlank()) story.scenes
        else story.scenes.filter { matchesSceneQuery(it, searchQuery) }
    }
    val canDragReorder = searchQuery.isBlank() && story.scenes.size > 1

    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(160f) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddScene,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("add_scene_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Новая сцена", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenMindmap,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("open_mindmap_button")
                ) {
                    Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Карта ветвлений", maxLines = 1)
                }
                FilterChip(
                    selected = story.zeroScenes.menuEnabled,
                    onClick = onOpenMenuSettings,
                    leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (story.zeroScenes.menuEnabled) "Меню: вкл" else "Без меню", maxLines = 1) }
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("#ID, название, текст", maxLines = 1) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scenes_search_input")
            )
            if (canDragReorder) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Потяните за значок ⋮⋮ справа, чтобы изменить порядок сцен (ID сохраняются).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        itemsIndexed(filteredScenes, key = { _, sc -> sc.id }) { idx, scene ->
            val hasNoBg = scene.backgroundId == NO_BACKGROUND_ID
            val bgKey = if (hasNoBg) "" else (story.backgrounds.firstOrNull { it.id == scene.backgroundId }?.assetKey ?: story.coverKey)
            val speaker = story.characters.firstOrNull { it.id == scene.speakerId }
            val isStart = story.startSceneId == scene.id
            val isEnding = scene.choices.isEmpty() && scene.nextSceneId.isBlank()
            val isDragged = draggedIndex == idx

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isDragged) 8.dp else 0.dp,
                border = BorderStroke(
                    width = if (isDragged || isStart) 1.8.dp else 1.dp,
                    color = when {
                        isDragged -> MaterialTheme.colorScheme.tertiary
                        isStart -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragged) 2f else 0f)
                    .graphicsLayer {
                        if (isDragged) translationY = dragAccumulatedY
                    }
                    .onSizeChanged { if (it.height > 0) rowHeightPx = it.height.toFloat() }
                    .clickable { onEditScene(scene.id) }
                    .testTag("scene_item_${scene.id}")
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasNoBg) {
                        Box(
                            modifier = Modifier
                                .size(width = 68.dp, height = 76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0E0B1A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HideImage,
                                contentDescription = "Без фона",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else {
                        StoryImage(
                            assetKey = bgKey,
                            kind = AssetKind.BACKGROUND,
                            mediaStore = mediaStore,
                            contentDescription = scene.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 68.dp, height = 76.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "#${scene.sceneNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = scene.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${speaker?.name ?: "Автор"}: ${scene.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (scene.choices.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.CallSplit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "${scene.choices.size} выбора",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            } else if (isEnding) {
                                Text(
                                    text = "Финал",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (scene.charactersOnStage.isNotEmpty()) {
                                Text(
                                    text = "Герои: ${scene.charactersOnStage.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (scene.showStats) {
                                Text(
                                    text = "Показатели",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (scene.musicId.isNotBlank() || scene.onceMusicId.isNotBlank()) {
                                val label = when {
                                    scene.musicId.isNotBlank() && scene.onceMusicId.isNotBlank() -> "♪ цикл + разово"
                                    scene.onceMusicId.isNotBlank() -> "♪ разово"
                                    scene.musicPlayMode == MusicPlayMode.ONCE -> "♪ разово"
                                    else -> "♪ цикл"
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { onSetStartScene(scene.id) }) {
                            Icon(
                                Icons.Rounded.Flag,
                                contentDescription = "Сделать стартовой",
                                tint = if (isStart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        }
                        IconButton(
                            onClick = { onDuplicateScene(scene.id) },
                            modifier = Modifier.testTag("scene_duplicate_${scene.id}")
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Копировать сцену",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        if (canDragReorder) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .pointerInput(scene.id, story.scenes.size) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                draggedIndex = idx
                                                dragAccumulatedY = 0f
                                            },
                                            onDragEnd = {
                                                draggedIndex = -1
                                                dragAccumulatedY = 0f
                                            },
                                            onDragCancel = {
                                                draggedIndex = -1
                                                dragAccumulatedY = 0f
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumulatedY += dragAmount
                                                val step = (rowHeightPx * 0.72f).coerceAtLeast(80f)
                                                if (dragAccumulatedY > step && draggedIndex in 0 until story.scenes.lastIndex) {
                                                    val next = draggedIndex + 1
                                                    onReorderScenes(draggedIndex, next)
                                                    draggedIndex = next
                                                    dragAccumulatedY -= step
                                                } else if (dragAccumulatedY < -step && draggedIndex > 0) {
                                                    val prev = draggedIndex - 1
                                                    onReorderScenes(draggedIndex, prev)
                                                    draggedIndex = prev
                                                    dragAccumulatedY += step
                                                }
                                            }
                                        )
                                    }
                                    .testTag("scene_drag_${scene.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.DragHandle,
                                    contentDescription = "Перетащить для изменения порядка",
                                    tint = if (isDragged) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharactersTab(
    story: StoryProject,
    mediaStore: MediaStoreManager,
    onUpsertCharacter: (CharacterDef) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onOpenGallery: (String) -> Unit,
    onPickPortrait: (String) -> Unit,
    onPickPortraitExplorer: (String) -> Unit
) {
    var editingChar by remember { mutableStateOf<CharacterDef?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Совет по образам героев: используйте вытянутый вертикальный PNG с прозрачностью (2:3 или 3:4). Нажмите на героя, чтобы открыть галерею образов, обрезку и плавное затухание низа.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item {
            Button(
                onClick = {
                    editingChar = CharacterDef(
                        id = "char_${System.currentTimeMillis() % 1000000}",
                        name = "",
                        accentColorHex = STAT_PALETTE_32_COLORS[story.characters.size % STAT_PALETTE_32_COLORS.size].hex,
                        portraitKey = "",
                        images = emptyList()
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_character_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Добавить персонажа", fontWeight = FontWeight.Bold)
            }
        }

        itemsIndexed(story.characters, key = { _, c -> c.id }) { _, ch ->
            val accent = parseHexColor(ch.accentColorHex)
            val galleryCount = ch.effectiveGallery().size
            val previewKey = ch.portraitKey.ifBlank { ch.images.firstOrNull()?.imageKey.orEmpty() }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenGallery(ch.id) }
                    .testTag("character_card_${ch.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (previewKey.isBlank()) {
                        Box(
                            modifier = Modifier
                                .size(width = 58.dp, height = 74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Нет изображения",
                                tint = accent.copy(alpha = 0.75f),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    } else {
                        StoryImage(
                            assetKey = previewKey,
                            kind = AssetKind.CHARACTER,
                            mediaStore = mediaStore,
                            contentDescription = ch.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 58.dp, height = 74.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ch.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (galleryCount == 0) "Образов пока нет" else "Галерея образов: $galleryCount",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (galleryCount == 0) "Нажмите, чтобы добавить образы" else "Нажмите для настройки и поиска",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { onOpenGallery(ch.id) },
                        modifier = Modifier.testTag("open_gallery_${ch.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Collections,
                            contentDescription = "Открыть галерею героя",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onPickPortrait(ch.id) }) {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Добавить фото в галерею",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    IconButton(onClick = { onPickPortraitExplorer(ch.id) }) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = "Добавить через проводник",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = { onDeleteCharacter(ch.id) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить героя",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    editingChar?.let { draft ->
        var name by remember(draft.id) { mutableStateOf(draft.name) }
        var colorHex by remember(draft.id) { mutableStateOf(draft.accentColorHex) }

        AlertDialog(
            onDismissRequest = { editingChar = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Новый персонаж", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Имя героя") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val selectedCharColorName = STAT_PALETTE_32_COLORS
                        .firstOrNull { it.hex.equals(colorHex, ignoreCase = true) }
                        ?.nameRu
                    Text(
                        text = if (selectedCharColorName != null) {
                            "Цвет плашки имени (32): $selectedCharColorName"
                        } else {
                            "Цвет плашки имени (32):"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        STAT_PALETTE_32_COLORS.forEach { swatch ->
                            val selected = colorHex.equals(swatch.hex, ignoreCase = true)
                            val swatchColor = parseHexColor(swatch.hex)
                            val checkTint = if (swatchColor.luminance() > 0.55f) Color(0xFF111827) else Color.White
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .clickable { colorHex = swatch.hex }
                                    .testTag("char_color_${swatch.hex.removePrefix("#")}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = swatch.nameRu,
                                        tint = checkTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Персонаж создаётся без шаблонных картинок. Изображения и образы можно добавить после создания в редакторе персонажа.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertCharacter(
                            draft.copy(
                                name = name.trim(),
                                accentColorHex = colorHex,
                                portraitKey = "",
                                images = emptyList()
                            )
                        )
                        editingChar = null
                    },
                    enabled = name.isNotBlank()
                ) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = { editingChar = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun MediaTab(
    story: StoryProject,
    mediaStore: MediaStoreManager,
    onAddBackground: () -> Unit,
    onAddBackgroundExplorer: () -> Unit,
    onAddAudio: () -> Unit,
    onUpdateAsset: (MediaAsset) -> Unit,
    onCropBackground: (MediaAsset) -> Unit,
    onDeleteAsset: (MediaAsset) -> Unit,
    onPreviewAudio: (String) -> Unit,
    onStopAudio: () -> Unit
) {
    var playingTrackId by remember { mutableStateOf<String?>(null) }
    var editingBackground by remember { mutableStateOf<MediaAsset?>(null) }
    var renamingAudio by remember { mutableStateOf<MediaAsset?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onAddBackground,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("upload_background_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Свой фон", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddBackgroundExplorer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("upload_background_explorer_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Проводник", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddAudio,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("upload_audio_button")
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Музыка", maxLines = 1)
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Фоны для телефона: вертикальный 9:16 (1080×1920), обложка — квадрат 1:1 (1024×1024). Нажмите на фон, чтобы переименовать или обрезать.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Форматы музыки: MP3, OGG, WAV, M4A (рекомендуем MP3 или OGG до 5 МБ).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        item {
            Text(
                text = "Фоновые изображения (${story.backgrounds.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        itemsIndexed(story.backgrounds, key = { _, bg -> bg.id }) { _, bg ->
            val dims = remember(bg.assetKey) {
                mediaStore.getImageDimensions(bg.assetKey, AssetKind.BACKGROUND)
            }
            val (sizeLabel, sizeTip) = remember(dims) {
                if (dims != null) formatAspectRatioInfo(dims.first, dims.second)
                else "Встроенный фон" to "Рекомендуется вертикальный 9:16 для мобильных сцен"
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editingBackground = bg }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryImage(
                        assetKey = bg.assetKey,
                        kind = AssetKind.BACKGROUND,
                        mediaStore = mediaStore,
                        contentDescription = bg.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 76.dp, height = 88.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = bg.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2
                        )
                        Text(
                            text = sizeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = sizeTip,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    IconButton(onClick = { editingBackground = bg }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Редактировать фон", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onDeleteAsset(bg) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить фон", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Музыка и эмбиент (${story.audioTracks.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        itemsIndexed(story.audioTracks, key = { _, tr -> tr.id }) { _, tr ->
            val isPlaying = playingTrackId == tr.id
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { renamingAudio = tr }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2
                        )
                        Text(
                            text = if (tr.assetKey.startsWith("local:")) "Аудиофайл пользователя" else "Встроенный эмбиент",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { renamingAudio = tr }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Переименовать трек", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                onStopAudio()
                                playingTrackId = null
                            } else {
                                onPreviewAudio(tr.assetKey)
                                playingTrackId = tr.id
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Остановить" else "Прослушать",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = {
                        if (isPlaying) {
                            onStopAudio()
                            playingTrackId = null
                        }
                        onDeleteAsset(tr)
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить трек", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    editingBackground?.let { bg ->
        var nameInput by remember(bg.id) { mutableStateOf(bg.name) }
        AlertDialog(
            onDismissRequest = { editingBackground = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Редактировать фон", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StoryImage(
                        assetKey = bg.assetKey,
                        kind = AssetKind.BACKGROUND,
                        mediaStore = mediaStore,
                        contentDescription = bg.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(48) },
                        label = { Text("Название фона") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val trimmed = nameInput.trim().ifBlank { bg.name }
                            val updated = bg.copy(name = trimmed)
                            if (trimmed != bg.name) onUpdateAsset(updated)
                            editingBackground = null
                            onCropBackground(updated)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Редактор обрезки и отражения")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateAsset(bg.copy(name = nameInput.trim().ifBlank { bg.name }))
                        editingBackground = null
                    },
                    enabled = nameInput.isNotBlank()
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBackground = null }) { Text("Отмена") }
            }
        )
    }

    renamingAudio?.let { tr ->
        var nameInput by remember(tr.id) { mutableStateOf(tr.name) }
        AlertDialog(
            onDismissRequest = { renamingAudio = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Переименовать музыку", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(48) },
                    label = { Text("Название трека") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateAsset(tr.copy(name = nameInput.trim().ifBlank { tr.name }))
                        renamingAudio = null
                    },
                    enabled = nameInput.isNotBlank()
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingAudio = null }) { Text("Отмена") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HudTab(
    story: StoryProject,
    onUpdateHudConfig: (HudConfig) -> Unit,
    onUpdateZeroScenes: (ZeroScenesConfig) -> Unit,
    onUpdateFontConfig: (FontConfig) -> Unit,
    onImportFont: () -> Unit,
    onDeleteFont: (MediaAsset) -> Unit
) {
    val cfg = story.hudConfig
    val zero = story.zeroScenes
    val fonts = story.fontConfig

    // Local editing state for zero-scene pages prevents Firestore snapshot echoes from jumping the cursor!
    var page1Title by remember(story.id) { mutableStateOf(zero.helpTitle) }
    var page1TextValue by remember(story.id) { mutableStateOf(TextFieldValue(zero.helpText)) }
    var page1Spans by remember(story.id) { mutableStateOf(zero.helpTextSpans) }
    var page2Title by remember(story.id) { mutableStateOf(zero.authorsTitle) }
    var page2TextValue by remember(story.id) { mutableStateOf(TextFieldValue(zero.authorsText)) }
    var page2Spans by remember(story.id) { mutableStateOf(zero.authorsTextSpans) }
    val zeroPagesDirty = page1Title != zero.helpTitle ||
        page1TextValue.text != zero.helpText ||
        page1Spans != zero.helpTextSpans ||
        page2Title != zero.authorsTitle ||
        page2TextValue.text != zero.authorsText ||
        page2Spans != zero.authorsTextSpans

    LaunchedEffect(page1Title, page1TextValue.text, page1Spans, page2Title, page2TextValue.text, page2Spans) {
        if (!zeroPagesDirty) return@LaunchedEffect
        delay(650L)
        onUpdateZeroScenes(
            zero.copy(
                helpTitle = page1Title.take(60),
                helpText = page1TextValue.text.take(3000),
                helpTextSpans = page1Spans,
                authorsTitle = page2Title.take(60),
                authorsText = page2TextValue.text.take(3000),
                authorsTextSpans = page2Spans
            )
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Player Interface Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Отображение интерфейса в плеере",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Видимость показателей теперь настраивается индивидуально внутри каждой сцены (чекбокс «Показывать показатели в этой сцене»).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HudSwitchRow("Показывать имя персонажа", cfg.showCharacterNames) {
                        onUpdateHudConfig(cfg.copy(showCharacterNames = it))
                    }
                    HudSwitchRow("Показывать номер сцены (#ID)", cfg.showSceneCounter) {
                        onUpdateHudConfig(cfg.copy(showSceneCounter = it))
                    }
                    if (cfg.showSceneCounter) {
                        HudSwitchRow("Показывать общее количество сцен", cfg.showSceneTotalCount) {
                            onUpdateHudConfig(cfg.copy(showSceneTotalCount = it))
                        }
                    }
                    HudSwitchRow("Показывать название сцены в окне", cfg.showSceneTitle) {
                        onUpdateHudConfig(cfg.copy(showSceneTitle = it))
                    }
                    Column {
                        Text(
                            text = "Скорость печати текста: ${if (cfg.typewriterSpeed == 0) "Мгновенно" else "${cfg.typewriterSpeed} мс"}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = cfg.typewriterSpeed.toFloat(),
                            onValueChange = { onUpdateHudConfig(cfg.copy(typewriterSpeed = it.roundToInt())) },
                            valueRange = 0f..70f
                        )
                    }
                    Column {
                        Text(
                            text = "Непрозрачность окна диалога: ${(cfg.dialogueBoxOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = cfg.dialogueBoxOpacity,
                            onValueChange = { onUpdateHudConfig(cfg.copy(dialogueBoxOpacity = it)) },
                            valueRange = 0.5f..1.0f
                        )
                    }
                }
            }
        }

        // 2. Zero Scenes (Menu & Info Sub-scenes)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Нулевые сцены (меню игры)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HudSwitchRow("Включить стартовое меню", zero.menuEnabled) {
                        onUpdateZeroScenes(zero.copy(menuEnabled = it))
                    }
                    if (!zero.menuEnabled) {
                        Text(
                            text = "Меню выключено: при запуске сразу откроется первая игровая сцена.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        HudSwitchRow("Показывать рамки в меню и подсценах", zero.showFrames) {
                            onUpdateZeroScenes(zero.copy(showFrames = it))
                        }
                        Text(
                            text = "Фон нулевых подкадров:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ZeroBgStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = zero.bgStyle == style,
                                    onClick = { onUpdateZeroScenes(zero.copy(bgStyle = style)) },
                                    label = { Text(style.labelRu) }
                                )
                            }
                        }
                        HudSwitchRow("Пункт «Новая игра» (старт с 1-й сцены)", zero.newGameEnabled) {
                            onUpdateZeroScenes(zero.copy(newGameEnabled = it))
                        }
                        HudSwitchRow("Пункт «Продолжить» (окно сохранений)", zero.continueEnabled) {
                            onUpdateZeroScenes(zero.copy(continueEnabled = it))
                        }
                        HudSwitchRow("Нулевая страница 1", zero.helpEnabled) {
                            onUpdateZeroScenes(zero.copy(helpEnabled = it))
                        }
                        if (zero.helpEnabled) {
                            OutlinedTextField(
                                value = page1Title,
                                onValueChange = { page1Title = it.take(60) },
                                label = { Text("Название страницы 1") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zero_page1_title_input")
                            )
                            ZeroPageRichEditor(
                                story = story,
                                label = "Текст страницы 1",
                                textFieldValue = page1TextValue,
                                spans = page1Spans,
                                testTag = "zero_page1_text_input",
                                onValueChange = { next ->
                                    if (next.text.length <= 3000) {
                                        if (next.text != page1TextValue.text) {
                                            page1Spans = adjustSpansForTextEdit(page1TextValue.text, next.text, page1Spans)
                                        }
                                        page1TextValue = next
                                    }
                                },
                                onSpansChange = { page1Spans = it }
                            )
                        }
                        HudSwitchRow("Нулевая страница 2", zero.authorsEnabled) {
                            onUpdateZeroScenes(zero.copy(authorsEnabled = it))
                        }
                        if (zero.authorsEnabled) {
                            OutlinedTextField(
                                value = page2Title,
                                onValueChange = { page2Title = it.take(60) },
                                label = { Text("Название страницы 2") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zero_page2_title_input")
                            )
                            ZeroPageRichEditor(
                                story = story,
                                label = "Текст страницы 2",
                                textFieldValue = page2TextValue,
                                spans = page2Spans,
                                testTag = "zero_page2_text_input",
                                onValueChange = { next ->
                                    if (next.text.length <= 3000) {
                                        if (next.text != page2TextValue.text) {
                                            page2Spans = adjustSpansForTextEdit(page2TextValue.text, next.text, page2Spans)
                                        }
                                        page2TextValue = next
                                    }
                                },
                                onSpansChange = { page2Spans = it }
                            )
                        }
                        if (zero.helpEnabled || zero.authorsEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        onUpdateZeroScenes(
                                            zero.copy(
                                                helpTitle = page1Title.take(60),
                                                helpText = page1TextValue.text.take(3000),
                                                helpTextSpans = page1Spans,
                                                authorsTitle = page2Title.take(60),
                                                authorsText = page2TextValue.text.take(3000),
                                                authorsTextSpans = page2Spans
                                            )
                                        )
                                    },
                                    enabled = zeroPagesDirty,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("save_zero_pages_button")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (zeroPagesDirty) "Сохранить страницы" else "Сохранено")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2b. Custom TTF Fonts Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Шрифты (.ttf) (${story.customFonts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = onImportFont,
                            modifier = Modifier.testTag("import_font_button")
                        ) {
                            Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Загрузить TTF", maxLines = 1, softWrap = false)
                        }
                    }
                    Text(
                        text = "Импортируйте свои шрифты в формате .ttf, чтобы выбрать их для меню и текста слайдов.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (story.customFonts.isNotEmpty()) {
                        story.customFonts.forEach { font ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.FontDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = font.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onDeleteFont(font) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Удалить шрифт",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                    FontRoleSelectorRow(
                        label = "Название проекта в меню:",
                        selectedFontId = fonts.menuTitleFontId,
                        fonts = story.customFonts,
                        onSelect = { onUpdateFontConfig(fonts.copy(menuTitleFontId = it)) }
                    )
                    FontRoleSelectorRow(
                        label = "Описание проекта в меню:",
                        selectedFontId = fonts.menuDescFontId,
                        fonts = story.customFonts,
                        onSelect = { onUpdateFontConfig(fonts.copy(menuDescFontId = it)) }
                    )
                    FontRoleSelectorRow(
                        label = "Пункты меню:",
                        selectedFontId = fonts.menuItemsFontId,
                        fonts = story.customFonts,
                        onSelect = { onUpdateFontConfig(fonts.copy(menuItemsFontId = it)) }
                    )
                    FontRoleSelectorRow(
                        label = "Текст слайдов по умолчанию:",
                        selectedFontId = fonts.defaultSlideFontId,
                        fonts = story.customFonts,
                        onSelect = { onUpdateFontConfig(fonts.copy(defaultSlideFontId = it)) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsTab(
    story: StoryProject,
    onUpsertStat: (StatDef) -> Unit,
    onDeleteStat: (String) -> Unit,
    onFindUsage: (String) -> Unit = {}
) {
    var editingStat by remember { mutableStateOf<StatDef?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Показатели (${story.stats.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = {
                        editingStat = StatDef(
                            id = "stat_${System.currentTimeMillis() % 1000000}",
                            name = "",
                            varName = "",
                            statType = StatType.NUMBER,
                            initialValue = 50,
                            initialTextValue = "",
                            minValue = 0,
                            maxValue = 100,
                            colorHex = STAT_PALETTE_32_COLORS[story.stats.size % STAT_PALETTE_32_COLORS.size].hex,
                            displayAsBar = true
                        )
                    },
                    modifier = Modifier.testTag("add_stat_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Добавить", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Переменные формата \$имя автоматически подставляются в текст диалогов и кнопок выбора.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (story.stats.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Показателей пока нет. Нажмите «Добавить», чтобы создать числовой, текстовый показатель или переключатель (Да/Нет).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        itemsIndexed(story.stats, key = { _, st -> st.id }) { _, st ->
            val color = parseHexColor(st.colorHex)
            val varLabel = "\$${st.effectiveVarName()}"
            val desc = when (st.statType) {
                StatType.TEXT -> "Текст • Старт: «${st.initialTextValue.ifBlank { "—" }}»"
                StatType.BOOLEAN -> "Переключатель • Старт: ${st.defaultDisplayValue()}"
                StatType.NUMBER -> "Число • Старт: ${st.initialValue} • ${st.minValue}..${st.maxValue} • ${if (st.displayAsBar) "Шкала" else "Значок"}"
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editingStat = st }
                    .testTag("stat_item_${st.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = st.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = color,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = varLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onFindUsage(st.effectiveVarName()) }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Где используется", tint = MaterialTheme.colorScheme.tertiary)
                        }
                        IconButton(onClick = { editingStat = st }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Редактировать показатель", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteStat(st.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить показатель", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    editingStat?.let { draft ->
        StatEditDialog(
            story = story,
            draft = draft,
            isNew = story.stats.none { it.id == draft.id },
            onDismiss = { editingStat = null },
            onSave = { updated ->
                onUpsertStat(updated)
                editingStat = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatEditDialog(
    story: StoryProject,
    draft: StatDef,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (StatDef) -> Unit
) {
    var name by remember(draft.id) { mutableStateOf(draft.name) }
    var varName by remember(draft.id) { mutableStateOf(draft.varName.ifBlank { "" }) }
    var statType by remember(draft.id) { mutableStateOf(draft.statType) }
    var initialNum by remember(draft.id) { mutableStateOf(draft.initialValue.toString()) }
    var minNum by remember(draft.id) { mutableStateOf(draft.minValue.toString()) }
    var maxNum by remember(draft.id) { mutableStateOf(draft.maxValue.toString()) }
    var initialText by remember(draft.id) { mutableStateOf(draft.initialTextValue) }
    var initialBool by remember(draft.id) { mutableStateOf(parseBooleanStatValue(draft.initialTextValue)) }
    var asBar by remember(draft.id) { mutableStateOf(draft.displayAsBar) }
    var colorHex by remember(draft.id) { mutableStateOf(draft.colorHex) }

    val sanitizedVar = normalizeVarToken(varName)
    val effectiveVar = sanitizedVar.ifBlank {
        normalizeVarToken(name.lowercase())
    }
    val duplicateOwner = remember(story.stats, story.items, effectiveVar, draft.id) {
        if (effectiveVar.isBlank()) null
        else findDuplicateVarOwner(story, effectiveVar, excludeStatId = draft.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = if (isNew) "Новый показатель" else "Редактировать показатель",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    label = { Text("Название (например: Статус)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = varName,
                    onValueChange = { varName = it.take(28) },
                    label = { Text("Переменная (без \$, напр. hp)") },
                    isError = duplicateOwner != null,
                    supportingText = {
                        if (duplicateOwner != null) {
                            Text(
                                text = "Имя \$$effectiveVar уже занято: $duplicateOwner",
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text("В тексте используйте: \$$effectiveVar")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Тип показателя:", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatType.entries.forEach { t ->
                        FilterChip(
                            selected = statType == t,
                            onClick = { statType = t },
                            label = { Text(t.labelRu) }
                        )
                    }
                }
                when (statType) {
                    StatType.NUMBER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = initialNum,
                                onValueChange = { initialNum = it.filter { c -> c.isDigit() || c == '-' }.take(6) },
                                label = { Text("Старт") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = minNum,
                                onValueChange = { minNum = it.filter { c -> c.isDigit() || c == '-' }.take(6) },
                                label = { Text("Мин.") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = maxNum,
                                onValueChange = { maxNum = it.filter { c -> c.isDigit() || c == '-' }.take(6) },
                                label = { Text("Макс.") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HudSwitchRow("Показывать как шкалу прогресса", asBar) { asBar = it }
                    }
                    StatType.BOOLEAN -> {
                        Text(
                            text = "Начальное состояние:",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = initialBool,
                                onClick = { initialBool = true },
                                label = { Text("Да") },
                                leadingIcon = if (initialBool) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                            FilterChip(
                                selected = !initialBool,
                                onClick = { initialBool = false },
                                label = { Text("Нет") },
                                leadingIcon = if (!initialBool) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }
                    StatType.TEXT -> {
                        OutlinedTextField(
                            value = initialText,
                            onValueChange = { initialText = it.take(80) },
                            label = { Text("Начальное текстовое значение") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                val selectedColorName = STAT_PALETTE_32_COLORS
                    .firstOrNull { it.hex.equals(colorHex, ignoreCase = true) }
                    ?.nameRu
                Text(
                    text = if (selectedColorName != null) "Цвет (32): $selectedColorName" else "Цвет (32):",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    STAT_PALETTE_32_COLORS.forEach { swatch ->
                        val selected = colorHex.equals(swatch.hex, ignoreCase = true)
                        val swatchColor = parseHexColor(swatch.hex)
                        val checkTint = if (swatchColor.luminance() > 0.55f) Color(0xFF111827) else Color.White
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .clickable { colorHex = swatch.hex }
                                .testTag("stat_color_${swatch.hex.removePrefix("#")}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.nameRu,
                                    tint = checkTint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minInt = minNum.toIntOrNull() ?: 0
                    val maxInt = (maxNum.toIntOrNull() ?: 100).coerceAtLeast(minInt + 1)
                    val initInt = (initialNum.toIntOrNull() ?: minInt).coerceIn(minInt, maxInt)
                    val finalInitialText = when (statType) {
                        StatType.BOOLEAN -> formatBooleanStatValue(initialBool)
                        StatType.TEXT -> initialText.trim()
                        StatType.NUMBER -> initialText.trim()
                    }
                    onSave(
                        draft.copy(
                            name = name.trim(),
                            varName = sanitizedVar,
                            statType = statType,
                            initialValue = initInt,
                            minValue = minInt,
                            maxValue = maxInt,
                            initialTextValue = finalInitialText,
                            displayAsBar = asBar && statType == StatType.NUMBER,
                            colorHex = colorHex
                        )
                    )
                },
                enabled = name.isNotBlank() && duplicateOwner == null
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun FontRoleSelectorRow(
    label: String,
    selectedFontId: String,
    fonts: List<MediaAsset>,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedFontId.isBlank(),
                onClick = { onSelect("") },
                label = { Text("Системный", maxLines = 1) }
            )
            fonts.forEach { f ->
                FilterChip(
                    selected = selectedFontId == f.id,
                    onClick = { onSelect(f.id) },
                    label = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
    }
}

@Composable
private fun HudSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZeroPageRichEditor(
    story: StoryProject,
    label: String,
    textFieldValue: TextFieldValue,
    spans: List<RichTextSpan>,
    testTag: String,
    onValueChange: (TextFieldValue) -> Unit,
    onSpansChange: (List<RichTextSpan>) -> Unit
) {
    val selStart = minOf(textFieldValue.selection.start, textFieldValue.selection.end)
    val selEnd = maxOf(textFieldValue.selection.start, textFieldValue.selection.end)
    val hasSelection = selEnd > selStart
    val activeStyle = remember(spans, selStart, selEnd, textFieldValue.text.length) {
        getActiveStyleAtSelection(textFieldValue.text.length, spans, selStart, selEnd)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZeroFormatBtn(activeStyle.bold, hasSelection, Icons.Rounded.FormatBold, "Жирный") {
                onSpansChange(applyStyleToRange(textFieldValue.text.length, spans, selStart, selEnd, toggleBold = true))
            }
            ZeroFormatBtn(activeStyle.italic, hasSelection, Icons.Rounded.FormatItalic, "Курсив") {
                onSpansChange(applyStyleToRange(textFieldValue.text.length, spans, selStart, selEnd, toggleItalic = true))
            }
            ZeroFormatBtn(activeStyle.underline, hasSelection, Icons.Rounded.FormatUnderlined, "Подчёркнутый") {
                onSpansChange(applyStyleToRange(textFieldValue.text.length, spans, selStart, selEnd, toggleUnderline = true))
            }
            ZeroFormatBtn(false, hasSelection, Icons.Rounded.FormatClear, "Сбросить стиль") {
                onSpansChange(clearStylesInRange(textFieldValue.text.length, spans, selStart, selEnd))
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(
                    onClick = {
                        val cur = textFieldValue.text
                        val s = selStart.coerceIn(0, cur.length)
                        val e = selEnd.coerceIn(s, cur.length)
                        val (next, cursor) = if (e > s) {
                            val selected = cur.substring(s, e)
                            val tpl = "[https://|$selected]"
                            cur.replaceRange(s, e, tpl) to (s + "[https://".length)
                        } else {
                            val tpl = "[https://example.com|текст ссылки]"
                            cur.replaceRange(s, s, tpl) to (s + 1)
                        }
                        onSpansChange(adjustSpansForTextEdit(cur, next, spans))
                        onValueChange(TextFieldValue(next, TextRange(cursor)))
                    }
                ) {
                    Text("🔗", fontSize = 18.sp)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RICH_TEXT_COLORS.forEach { sw ->
                val active = activeStyle.colorHex.equals(sw.hex, ignoreCase = true)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = hasSelection) {
                            onSpansChange(applyStyleToRange(textFieldValue.text.length, spans, selStart, selEnd, setColorHex = sw.hex))
                        }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = parseHexColor(sw.hex).copy(alpha = if (hasSelection || active) 1f else 0.4f),
                        border = if (active) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                        modifier = Modifier.size(if (active) 30.dp else 26.dp)
                    ) {}
                }
            }
        }
        val richVisual = remember(spans) { RichTextVisualTransformation(spans) }
        OutlinedTextField(
            value = textFieldValue,
            onValueChange = onValueChange,
            visualTransformation = richVisual,
            label = { Text(label) },
            minLines = 3,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
        if (story.stats.isNotEmpty() || story.items.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                story.stats.forEach { st ->
                    val token = "\$${st.effectiveVarName()}"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.clickable {
                            val cur = textFieldValue.text
                            val next = if (cur.isEmpty() || cur.endsWith(" ")) "$cur$token" else "$cur $token"
                            onSpansChange(adjustSpansForTextEdit(cur, next, spans))
                            onValueChange(TextFieldValue(next, TextRange(next.length)))
                        }
                    ) {
                        Text(
                            text = token,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
                story.items.forEach { item ->
                    val token = "\$${item.effectiveVarName()}"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.clickable {
                            val cur = textFieldValue.text
                            val next = if (cur.isEmpty() || cur.endsWith(" ")) "$cur$token" else "$cur $token"
                            onSpansChange(adjustSpansForTextEdit(cur, next, spans))
                            onValueChange(TextFieldValue(next, TextRange(next.length)))
                        }
                    ) {
                        Text(
                            text = token,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = "Поддерживаются жирный, курсив, подчёркивание, цвета, \$переменные и [https://адрес|текст].",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ZeroFormatBtn(
    active: Boolean,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    active -> MaterialTheme.colorScheme.primary
                    enabled -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                }
            )
        }
    }
}
