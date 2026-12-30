package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MediaStoreManager
import com.example.model.AssetKind
import com.example.model.CharacterDef
import com.example.model.HudConfig
import com.example.model.MediaAsset
import com.example.model.StatDef
import com.example.model.StoryProject
import com.example.ui.components.StoryImage
import com.example.ui.components.parseHexColor
import com.example.ui.viewmodel.EditorSection
import kotlin.math.roundToInt

private val ACCENT_SWATCHES = listOf("#F4B860", "#E07A70", "#5CC8C2", "#A78BFA", "#66D19E")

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
    onSetStartScene: (String) -> Unit,
    onOpenMindmap: () -> Unit,
    onUpsertCharacter: (CharacterDef) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onUpsertStat: (StatDef) -> Unit,
    onDeleteStat: (String) -> Unit,
    onUpdateHudConfig: (HudConfig) -> Unit,
    onImportAsset: (Uri, AssetKind, String?) -> Unit,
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

    // Zero-permission Android Photo Picker for Backgrounds
    val bgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportAsset(uri, AssetKind.BACKGROUND, null)
    }

    // Zero-permission Android Photo Picker for Character Portraits
    val charPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val cid = targetCharIdForPhoto
        if (uri != null && cid != null) onImportAsset(uri, AssetKind.CHARACTER, cid)
        targetCharIdForPhoto = null
    }

    // Zero-permission SAF Audio Picker for Music
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAsset(uri, AssetKind.AUDIO, null)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
    ) {
        // Header with Story Title, Play, Export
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Редактор сценария и ресурсов",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Text("Тест", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Sub-navigation chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorSection.entries.forEach { sec ->
                FilterChip(
                    selected = section == sec,
                    onClick = { onSelectSection(sec) },
                    label = { Text(sec.labelRu) },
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
                onSetStartScene = onSetStartScene,
                onOpenMindmap = onOpenMindmap
            )

            EditorSection.CHARACTERS -> CharactersTab(
                story = story,
                mediaStore = mediaStore,
                onUpsertCharacter = onUpsertCharacter,
                onDeleteCharacter = onDeleteCharacter,
                onPickPortrait = { charId ->
                    targetCharIdForPhoto = charId
                    charPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )

            EditorSection.MEDIA -> MediaTab(
                story = story,
                mediaStore = mediaStore,
                onAddBackground = {
                    bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onAddAudio = {
                    audioPicker.launch(arrayOf("audio/*"))
                },
                onDeleteAsset = onDeleteAsset,
                onPreviewAudio = onPreviewAudio,
                onStopAudio = onStopAudio
            )

            EditorSection.HUD -> HudAndStatsTab(
                story = story,
                onUpdateHudConfig = onUpdateHudConfig,
                onUpsertStat = onUpsertStat,
                onDeleteStat = onDeleteStat
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenesTab(
    story: StoryProject,
    mediaStore: MediaStoreManager,
    onAddScene: () -> Unit,
    onEditScene: (String) -> Unit,
    onSetStartScene: (String) -> Unit,
    onOpenMindmap: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                    Text("Карта ветвлений", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        itemsIndexed(story.scenes, key = { _, sc -> sc.id }) { idx, scene ->
            val bgKey = story.backgrounds.firstOrNull { it.id == scene.backgroundId }?.assetKey
                ?: story.coverKey
            val speaker = story.characters.firstOrNull { it.id == scene.speakerId }
            val isStart = story.startSceneId == scene.id
            val isEnding = scene.choices.isEmpty() && scene.nextSceneId.isBlank()

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (isStart) 1.5.dp else 1.dp,
                    color = if (isStart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditScene(scene.id) }
                    .testTag("scene_item_${scene.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryImage(
                        assetKey = bgKey,
                        kind = AssetKind.BACKGROUND,
                        mediaStore = mediaStore,
                        contentDescription = scene.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 74.dp, height = 74.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = scene.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onSetStartScene(scene.id) }) {
                                Icon(
                                    Icons.Rounded.Flag,
                                    contentDescription = "Сделать стартовой",
                                    tint = if (isStart) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                        Text(
                            text = "${speaker?.name ?: "Автор"}: ${scene.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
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
                            if (scene.musicId.isNotBlank()) {
                                Icon(
                                    Icons.Rounded.MusicNote,
                                    contentDescription = "Есть музыка",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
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
    onPickPortrait: (String) -> Unit
) {
    var editingChar by remember { mutableStateOf<CharacterDef?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = {
                    editingChar = CharacterDef(
                        id = "char_${System.currentTimeMillis() % 1000000}",
                        name = "",
                        accentColorHex = ACCENT_SWATCHES[story.characters.size % ACCENT_SWATCHES.size],
                        portraitKey = "builtin:char_alisa"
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
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryImage(
                        assetKey = ch.portraitKey,
                        kind = AssetKind.CHARACTER,
                        mediaStore = mediaStore,
                        contentDescription = ch.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPickPortrait(ch.id) }
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.name, style = MaterialTheme.typography.titleMedium, color = accent)
                        Text(
                            text = if (ch.portraitKey.startsWith("local:")) "Своё изображение" else "Встроенный портрет",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onPickPortrait(ch.id) }) {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Загрузить фото героя",
                            tint = MaterialTheme.colorScheme.primary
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
        var portrait by remember(draft.id) { mutableStateOf(draft.portraitKey) }

        AlertDialog(
            onDismissRequest = { editingChar = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Новый персонаж", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Имя героя") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Цвет плашки имени:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ACCENT_SWATCHES.forEach { hex ->
                            val selected = colorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .clickable { colorHex = hex }
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.background)
                                    )
                                }
                            }
                        }
                    }
                    Text("Стартовый портрет (потом можно загрузить свой):", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = portrait == "builtin:char_alisa",
                            onClick = { portrait = "builtin:char_alisa" },
                            label = { Text("Образ 1") }
                        )
                        FilterChip(
                            selected = portrait == "builtin:char_marcus",
                            onClick = { portrait = "builtin:char_marcus" },
                            label = { Text("Образ 2") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertCharacter(
                            draft.copy(name = name.trim(), accentColorHex = colorHex, portraitKey = portrait)
                        )
                        editingChar = null
                    },
                    enabled = name.isNotBlank()
                ) { Text("Сохранить") }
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
    onAddAudio: () -> Unit,
    onDeleteAsset: (MediaAsset) -> Unit,
    onPreviewAudio: (String) -> Unit,
    onStopAudio: () -> Unit
) {
    var playingTrackId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onAddBackground,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_background_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Свой фон", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onAddAudio,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_audio_button")
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Музыка", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryImage(
                        assetKey = bg.assetKey,
                        kind = AssetKind.BACKGROUND,
                        mediaStore = mediaStore,
                        contentDescription = bg.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 96.dp, height = 56.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bg.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (bg.assetKey.startsWith("local:")) "Загружен с устройства" else "Встроенный арт",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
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
                        Text(tr.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (tr.assetKey.startsWith("local:")) "Аудиофайл пользователя" else "Встроенный эмбиент",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
}

@Composable
private fun HudAndStatsTab(
    story: StoryProject,
    onUpdateHudConfig: (HudConfig) -> Unit,
    onUpsertStat: (StatDef) -> Unit,
    onDeleteStat: (String) -> Unit
) {
    val cfg = story.hudConfig
    var showAddStatDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                    HudSwitchRow("Показывать шкалу здоровья", cfg.showHealthBar) {
                        onUpdateHudConfig(cfg.copy(showHealthBar = it))
                    }
                    HudSwitchRow("Показывать другие показатели", cfg.showStatsBar) {
                        onUpdateHudConfig(cfg.copy(showStatsBar = it))
                    }
                    HudSwitchRow("Показывать имя персонажа", cfg.showCharacterNames) {
                        onUpdateHudConfig(cfg.copy(showCharacterNames = it))
                    }
                    HudSwitchRow("Показывать номер сцены", cfg.showSceneCounter) {
                        onUpdateHudConfig(cfg.copy(showSceneCounter = it))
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

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Показатели и здоровье (${story.stats.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = { showAddStatDialog = true },
                    modifier = Modifier.testTag("add_stat_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Показатель")
                }
            }
        }

        itemsIndexed(story.stats, key = { _, st -> st.id }) { _, st ->
            val color = parseHexColor(st.colorHex)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(st.name, style = MaterialTheme.typography.titleSmall, color = color)
                        Text(
                            text = "Старт: ${st.initialValue} • Диапазон: ${st.minValue}..${st.maxValue} • ${if (st.displayAsBar) "Шкала" else "Значок"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteStat(st.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить показатель", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showAddStatDialog) {
        var name by remember { mutableStateOf("") }
        var initial by remember { mutableStateOf("50") }
        var maxVal by remember { mutableStateOf("100") }
        var asBar by remember { mutableStateOf(true) }
        var hex by remember { mutableStateOf(ACCENT_SWATCHES[story.stats.size % ACCENT_SWATCHES.size]) }

        AlertDialog(
            onDismissRequest = { showAddStatDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Новый показатель", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(32) },
                        label = { Text("Название (например: Репутация)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = initial,
                            onValueChange = { initial = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Старт") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxVal,
                            onValueChange = { maxVal = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Макс.") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HudSwitchRow("Показывать как шкалу прогресса", asBar) { asBar = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val maxInt = (maxVal.toIntOrNull() ?: 100).coerceAtLeast(1)
                        val initInt = (initial.toIntOrNull() ?: 0).coerceIn(0, maxInt)
                        onUpsertStat(
                            StatDef(
                                id = "stat_${System.currentTimeMillis() % 1000000}",
                                name = name.trim(),
                                initialValue = initInt,
                                minValue = 0,
                                maxValue = maxInt,
                                colorHex = hex,
                                displayAsBar = asBar
                            )
                        )
                        showAddStatDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Добавить") }
            },
            dismissButton = {
                TextButton(onClick = { showAddStatDialog = false }) { Text("Отмена") }
            }
        )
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
