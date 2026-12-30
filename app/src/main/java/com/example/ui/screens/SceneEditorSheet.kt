package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.computePredecessorStatHints
import com.example.model.AssetKind
import com.example.model.BackgroundAnimation
import com.example.model.CharacterAnimation
import com.example.model.CharacterDef
import com.example.model.CharacterImageItem
import com.example.model.CharacterPosition
import com.example.model.DialogueChoice
import com.example.model.MusicPlayMode
import com.example.model.SceneNode
import com.example.model.StageCharacter
import com.example.model.StatType
import com.example.model.StoryProject
import com.example.ui.components.CharacterSpriteImage
import com.example.ui.components.StoryImage
import com.example.ui.components.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SceneEditorScreen(
    story: StoryProject,
    initialScene: SceneNode,
    mediaStore: MediaStoreManager,
    onSave: (SceneNode) -> Unit,
    onPreviewPlay: (SceneNode) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var sceneNumberInput by remember(initialScene.id) { mutableStateOf(initialScene.sceneNumber.toString()) }
    var title by remember(initialScene.id) { mutableStateOf(initialScene.title) }
    var text by remember(initialScene.id) { mutableStateOf(initialScene.text) }
    var speakerId by remember(initialScene.id) { mutableStateOf(initialScene.speakerId) }
    var backgroundId by remember(initialScene.id) { mutableStateOf(initialScene.backgroundId) }
    var bgAnim by remember(initialScene.id) { mutableStateOf(initialScene.backgroundAnim) }
    var musicId by remember(initialScene.id) { mutableStateOf(initialScene.musicId) }
    var musicPlayMode by remember(initialScene.id) { mutableStateOf(initialScene.musicPlayMode) }
    var showStats by remember(initialScene.id) { mutableStateOf(initialScene.showStats) }
    var stage by remember(initialScene.id) { mutableStateOf(initialScene.charactersOnStage) }
    var choices by remember(initialScene.id) { mutableStateOf(initialScene.choices) }
    var nextSceneId by remember(initialScene.id) { mutableStateOf(initialScene.nextSceneId) }
    var entryValues by remember(initialScene.id) { mutableStateOf(initialScene.entryStatValues) }

    var galleryPickerStageIdx by remember { mutableStateOf<Int?>(null) }

    val parsedNum = sceneNumberInput.trim().toIntOrNull() ?: initialScene.sceneNumber
    val isDuplicateNumber = parsedNum > 0 && story.scenes.any { it.id != initialScene.id && it.sceneNumber == parsedNum }
    val isInvalidNumber = parsedNum <= 0

    fun buildScene() = initialScene.copy(
        sceneNumber = if (!isDuplicateNumber && !isInvalidNumber) parsedNum else initialScene.sceneNumber,
        title = title.trim().ifBlank { "Сцена" }.take(120),
        text = text.trim(),
        speakerId = speakerId,
        backgroundId = backgroundId,
        backgroundAnim = bgAnim,
        musicId = musicId,
        musicPlayMode = musicPlayMode,
        showStats = showStats,
        charactersOnStage = stage,
        choices = choices,
        nextSceneId = nextSceneId,
        entryStatEffects = emptyMap(),
        entryStatValues = entryValues.filterValues { it.isNotBlank() }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("scene_editor_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                    Text(
                        text = "Сцена #$parsedNum",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val built = buildScene()
                            onSave(built)
                            onPreviewPlay(built)
                        },
                        modifier = Modifier.testTag("scene_editor_preview")
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "Запустить с этой сцены",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    IconButton(
                        onClick = { onDelete(initialScene.id) },
                        modifier = Modifier.testTag("scene_editor_delete")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить сцену",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            onSave(buildScene())
                            onBack()
                        },
                        enabled = !isDuplicateNumber && !isInvalidNumber,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("scene_editor_save")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Готово", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Unique ID, Title & Dialogue Text + Variables
            item {
                EditorCard(title = "Текст, номер сцены и говорящий") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = sceneNumberInput,
                            onValueChange = { sceneNumberInput = it.filter { c -> c.isDigit() }.take(5) },
                            label = { Text("№ ID") },
                            singleLine = true,
                            isError = isDuplicateNumber || isInvalidNumber,
                            supportingText = when {
                                isDuplicateNumber -> ({ Text("Занят!") })
                                isInvalidNumber -> ({ Text("> 0") })
                                else -> null
                            },
                            modifier = Modifier
                                .width(92.dp)
                                .testTag("scene_number_input")
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(120) },
                            label = { Text("Заголовок сцены") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showStats = !showStats }
                            .padding(vertical = 2.dp)
                    ) {
                        Checkbox(
                            checked = showStats,
                            onCheckedChange = { showStats = it },
                            modifier = Modifier.testTag("scene_show_stats_checkbox")
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Показывать показатели в этой сцене",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Кто говорит (выберите «Автор» для текста без имени):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = speakerId.isBlank(),
                            onClick = { speakerId = "" },
                            label = { Text("Автор (без имени)") }
                        )
                        story.characters.forEach { ch ->
                            FilterChip(
                                selected = speakerId == ch.id,
                                onClick = { speakerId = ch.id },
                                label = { Text(ch.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Реплика или повествование") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scene_text_input")
                    )

                    if (story.stats.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Вставить переменную показателя в текст:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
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
                                        text = if (text.isEmpty() || text.endsWith(" ")) "$text$token" else "$text $token"
                                    }
                                ) {
                                    Text(
                                        text = "$token (${st.name})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Background & Animation
            item {
                EditorCard(title = "Фон и анимация сцены") {
                    Text(
                        text = "Для полного экрана на телефоне лучше всего подходит вертикальный фон 9:16.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        story.backgrounds.forEach { bg ->
                            val selected = bg.id == backgroundId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .width(134.dp)
                                    .clickable { backgroundId = bg.id }
                            ) {
                                Column {
                                    StoryImage(
                                        assetKey = bg.assetKey,
                                        kind = AssetKind.BACKGROUND,
                                        mediaStore = mediaStore,
                                        contentDescription = bg.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(76.dp)
                                    )
                                    Text(
                                        text = bg.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Анимация показа фона:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BackgroundAnimation.entries.forEach { anim ->
                            FilterChip(
                                selected = bgAnim == anim,
                                onClick = { bgAnim = anim },
                                label = { Text(anim.labelRu) }
                            )
                        }
                    }
                }
            }

            // 3. Music Track & Play Mode (Once / Loop)
            item {
                EditorCard(title = "Музыка в сцене") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = musicId.isBlank(),
                            onClick = { musicId = "" },
                            label = { Text("Тишина") }
                        )
                        story.audioTracks.forEach { tr ->
                            FilterChip(
                                selected = musicId == tr.id,
                                onClick = { musicId = tr.id },
                                leadingIcon = {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(tr.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                    if (musicId.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Режим воспроизведения:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MusicPlayMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = musicPlayMode == mode,
                                    onClick = { musicPlayMode = mode },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (mode == MusicPlayMode.LOOP) Icons.Rounded.Repeat else Icons.Rounded.RepeatOne,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(mode.labelRu) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Characters on Stage + Searchable Gallery Image Picker
            item {
                EditorCard(title = "Персонажи в кадре") {
                    if (story.characters.isEmpty()) {
                        Text(
                            text = "Сначала добавьте персонажей во вкладке «Герои».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Выберите героев и нужный образ из их галереи (поиск по названию изображения).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            story.characters.forEach { ch ->
                                val onStage = stage.any { it.characterId == ch.id }
                                FilterChip(
                                    selected = onStage,
                                    onClick = {
                                        stage = if (onStage) {
                                            stage.filterNot { it.characterId == ch.id }
                                        } else {
                                            val defaultPos = when (stage.size) {
                                                0 -> CharacterPosition.CENTER
                                                1 -> CharacterPosition.RIGHT
                                                else -> CharacterPosition.LEFT
                                            }
                                            val firstImgId = ch.effectiveGallery().firstOrNull()?.id.orEmpty()
                                            stage + StageCharacter(
                                                characterId = ch.id,
                                                position = defaultPos,
                                                animation = CharacterAnimation.FADE,
                                                activeSpeaker = speakerId == ch.id,
                                                imageId = firstImgId
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(ch.name) }
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        stage.forEachIndexed { index, placement ->
                            val ch = story.characters.firstOrNull { it.id == placement.characterId } ?: return@forEachIndexed
                            val resolvedImg = ch.resolveImage(placement.imageId)
                                ?: CharacterImageItem(id = "fallback", name = "Основной", imageKey = ch.portraitKey)
                            val accent = parseHexColor(ch.accentColorHex)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 42.dp, height = 54.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                            ) {
                                                CharacterSpriteImage(
                                                    imageItem = resolvedImg,
                                                    characterName = ch.name,
                                                    mediaStore = mediaStore,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ch.name, style = MaterialTheme.typography.titleSmall, color = accent, maxLines = 1)
                                                Text(
                                                    text = "Образ: ${resolvedImg.name}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Rounded.LightMode,
                                                contentDescription = "Подсветка активного",
                                                tint = if (placement.activeSpeaker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Switch(
                                                checked = placement.activeSpeaker,
                                                onCheckedChange = { checked ->
                                                    stage = stage.toMutableList().also {
                                                        it[index] = placement.copy(activeSpeaker = checked)
                                                    }
                                                }
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { galleryPickerStageIdx = index },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("choose_gallery_image_${ch.id}")
                                    ) {
                                        Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Выбрать образ из галереи (${ch.effectiveGallery().size})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    Text("Позиция:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CharacterPosition.entries.forEach { pos ->
                                            FilterChip(
                                                selected = placement.position == pos,
                                                onClick = {
                                                    stage = stage.toMutableList().also {
                                                        it[index] = placement.copy(position = pos)
                                                    }
                                                },
                                                label = { Text(pos.labelRu) }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("Анимация героя:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CharacterAnimation.entries.forEach { anim ->
                                            FilterChip(
                                                selected = placement.animation == anim,
                                                onClick = {
                                                    stage = stage.toMutableList().also {
                                                        it[index] = placement.copy(animation = anim)
                                                    }
                                                },
                                                label = { Text(anim.labelRu) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Manual Indicator Values + Predecessor Hints
            if (story.stats.isNotEmpty()) {
                item {
                    EditorCard(title = "Значения показателей в этой сцене") {
                        Text(
                            text = "Оставьте поле пустым, чтобы сохранить предыдущее значение. Введите новое значение вручную, чтобы перезаписать его при входе в сцену.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))

                        story.stats.forEach { st ->
                            val currentVal = entryValues[st.id].orEmpty()
                            val hints = remember(story.scenes, story.startSceneId, initialScene.id, st.id) {
                                computePredecessorStatHints(story, initialScene.id, st)
                            }
                            val accent = parseHexColor(st.colorHex)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedTextField(
                                    value = currentVal,
                                    onValueChange = { raw ->
                                        val cleaned = if (st.statType == StatType.NUMBER) {
                                            raw.filter { c -> c.isDigit() || c == '-' }.take(8)
                                        } else {
                                            raw.take(80)
                                        }
                                        entryValues = if (cleaned.isBlank()) {
                                            entryValues - st.id
                                        } else {
                                            entryValues + (st.id to cleaned)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = "${st.name} (\$${st.effectiveVarName()}) • ${st.statType.labelRu}",
                                            color = accent
                                        )
                                    },
                                    placeholder = { Text("Без изменений") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (hints.isNotEmpty()) {
                                    hints.forEach { hint ->
                                        Text(
                                            text = "Из сцены #${hint.sceneNumber} (${hint.sceneTitle}): ${hint.valueText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(start = 6.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Начальное значение проекта: ${st.defaultDisplayValue()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Branching Choices or Next Scene
            item {
                EditorCard(title = "Переход и ветвления сюжета") {
                    Text(
                        text = "Следующая сцена (если нет кнопок выбора):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = nextSceneId.isBlank(),
                            onClick = { nextSceneId = "" },
                            label = { Text("Финал") }
                        )
                        story.scenes.filterNot { it.id == initialScene.id }.forEach { other ->
                            FilterChip(
                                selected = nextSceneId == other.id,
                                onClick = { nextSceneId = other.id },
                                label = { Text("#${other.sceneNumber} ${other.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Кнопки выбора (${choices.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = {
                                val target = story.scenes.firstOrNull { it.id != initialScene.id }?.id.orEmpty()
                                choices = choices + DialogueChoice(
                                    id = "ch_${System.currentTimeMillis() % 1000000}",
                                    text = "Новый вариант выбора",
                                    targetSceneId = target
                                )
                            },
                            modifier = Modifier.testTag("add_choice_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Выбор", maxLines = 1)
                        }
                    }

                    choices.forEachIndexed { idx, ch ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = ch.text,
                                        onValueChange = { updatedText ->
                                            choices = choices.toMutableList().also {
                                                it[idx] = ch.copy(text = updatedText.take(120))
                                            }
                                        },
                                        label = { Text("Текст выбора") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { choices = choices.filterNot { it.id == ch.id } }
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Удалить выбор",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = ch.badgeText,
                                    onValueChange = { b ->
                                        choices = choices.toMutableList().also {
                                            it[idx] = ch.copy(badgeText = b.take(40))
                                        }
                                    },
                                    label = { Text("Подсказка эффекта (необязательно)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Куда ведёт выбор:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    story.scenes.filterNot { it.id == initialScene.id }.forEach { target ->
                                        FilterChip(
                                            selected = ch.targetSceneId == target.id,
                                            onClick = {
                                                choices = choices.toMutableList().also {
                                                    it[idx] = ch.copy(targetSceneId = target.id)
                                                }
                                            },
                                            label = { Text("#${target.sceneNumber} ${target.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    galleryPickerStageIdx?.let { stageIdx ->
        val placement = stage.getOrNull(stageIdx)
        val character = placement?.let { p -> story.characters.firstOrNull { it.id == p.characterId } }
        if (placement != null && character != null) {
            GalleryImagePickerDialog(
                character = character,
                selectedImageId = placement.imageId,
                mediaStore = mediaStore,
                onDismiss = { galleryPickerStageIdx = null },
                onSelect = { chosen ->
                    stage = stage.toMutableList().also {
                        it[stageIdx] = placement.copy(imageId = chosen.id)
                    }
                    galleryPickerStageIdx = null
                }
            )
        } else {
            galleryPickerStageIdx = null
        }
    }
}

@Composable
private fun GalleryImagePickerDialog(
    character: CharacterDef,
    selectedImageId: String,
    mediaStore: MediaStoreManager,
    onDismiss: () -> Unit,
    onSelect: (CharacterImageItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val gallery = character.effectiveGallery()
    val filtered = remember(gallery, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) gallery else gallery.filter { it.name.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Образ: ${character.name}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Поиск по названию образа…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "Образы не найдены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { img ->
                            val isSelected = img.id == selectedImageId ||
                                (selectedImageId.isBlank() && img.id == gallery.firstOrNull()?.id)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(img) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 48.dp, height = 64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        CharacterSpriteImage(
                                            imageItem = img,
                                            characterName = character.name,
                                            mediaStore = mediaStore,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = img.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${img.fitMode.labelRu}${if (img.fadeBottom) " • плавный низ" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "Выбрано",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun EditorCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
