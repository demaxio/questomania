package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.model.BackgroundAnimation
import com.example.model.CharacterAnimation
import com.example.model.CharacterPosition
import com.example.model.DialogueChoice
import com.example.model.SceneNode
import com.example.model.StageCharacter
import com.example.model.StoryProject
import com.example.ui.components.StoryImage
import com.example.ui.components.parseHexColor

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

    var title by remember(initialScene.id) { mutableStateOf(initialScene.title) }
    var text by remember(initialScene.id) { mutableStateOf(initialScene.text) }
    var speakerId by remember(initialScene.id) { mutableStateOf(initialScene.speakerId) }
    var backgroundId by remember(initialScene.id) { mutableStateOf(initialScene.backgroundId) }
    var bgAnim by remember(initialScene.id) { mutableStateOf(initialScene.backgroundAnim) }
    var musicId by remember(initialScene.id) { mutableStateOf(initialScene.musicId) }
    var stage by remember(initialScene.id) { mutableStateOf(initialScene.charactersOnStage) }
    var choices by remember(initialScene.id) { mutableStateOf(initialScene.choices) }
    var nextSceneId by remember(initialScene.id) { mutableStateOf(initialScene.nextSceneId) }
    var entryEffects by remember(initialScene.id) { mutableStateOf(initialScene.entryStatEffects) }

    fun buildScene() = initialScene.copy(
        title = title.trim().ifBlank { "Сцена" }.take(120),
        text = text.trim(),
        speakerId = speakerId,
        backgroundId = backgroundId,
        backgroundAnim = bgAnim,
        musicId = musicId,
        charactersOnStage = stage,
        choices = choices,
        nextSceneId = nextSceneId,
        entryStatEffects = entryEffects.filterValues { it != 0 }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("scene_editor_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                    Text(
                        text = "Редактор сцены",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("scene_editor_save")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Готово", fontWeight = FontWeight.Bold)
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
            // 1. Title & Dialogue Text
            item {
                EditorCard(title = "Текст и говорящий") {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(120) },
                        label = { Text("Заголовок сцены") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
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
                }
            }

            // 2. Background & Animation
            item {
                EditorCard(title = "Фон и анимация сцены") {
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
                                    .width(126.dp)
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
                                            .height(72.dp)
                                    )
                                    Text(
                                        text = bg.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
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

            // 3. Music Track Assignment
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
                                label = { Text(tr.name) }
                            )
                        }
                    }
                }
            }

            // 4. Characters on Stage (Position Left/Center/Right, Animation, Active Spotlight)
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
                            text = "Добавьте одного или нескольких героев. Активный персонаж подсвечивается, остальные затеняются.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))

                        // Active toggle chips for cast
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
                                            stage + StageCharacter(
                                                characterId = ch.id,
                                                position = defaultPos,
                                                animation = CharacterAnimation.FADE,
                                                activeSpeaker = speakerId == ch.id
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
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            StoryImage(
                                                assetKey = ch.portraitKey,
                                                kind = AssetKind.CHARACTER,
                                                mediaStore = mediaStore,
                                                contentDescription = ch.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(ch.name, style = MaterialTheme.typography.titleSmall, color = accent)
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

            // 5. Stat Effects on Scene Entry
            if (story.stats.isNotEmpty()) {
                item {
                    EditorCard(title = "Изменение показателей при входе") {
                        story.stats.forEach { st ->
                            val currentDelta = entryEffects[st.id] ?: 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(st.name, style = MaterialTheme.typography.bodyMedium)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { entryEffects = entryEffects + (st.id to (currentDelta - 10)) }
                                    ) { Text("-10") }
                                    Text(
                                        text = if (currentDelta > 0) "+$currentDelta" else "$currentDelta",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = when {
                                            currentDelta > 0 -> MaterialTheme.colorScheme.tertiary
                                            currentDelta < 0 -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    OutlinedButton(
                                        onClick = { entryEffects = entryEffects + (st.id to (currentDelta + 10)) }
                                    ) { Text("+10") }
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
                                label = { Text(other.title) }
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
                            Text("Выбор")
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
                                            label = { Text(target.title) }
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
