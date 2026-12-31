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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatClear
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MediaStoreManager
import com.example.data.RICH_TEXT_COLORS
import com.example.data.RichTextVisualTransformation
import com.example.data.adjustSpansForTextEdit
import com.example.data.applyStyleToRange
import com.example.data.clearStylesInRange
import com.example.data.computePredecessorStatHints
import com.example.data.getActiveStyleAtSelection
import com.example.data.matchesSceneQuery
import com.example.model.AssetKind
import com.example.model.BackgroundAnimation
import com.example.model.CharacterAnimation
import com.example.model.CharacterDef
import com.example.model.CharacterImageItem
import com.example.model.CharacterPosition
import com.example.model.DialogueChoice
import com.example.model.MusicPlayMode
import com.example.model.SceneNode
import com.example.model.SpeakerNameMode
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
    var textFieldValue by remember(initialScene.id) { mutableStateOf(TextFieldValue(initialScene.text)) }
    var textSpans by remember(initialScene.id) { mutableStateOf(initialScene.textSpans) }
    var slideFontId by remember(initialScene.id) { mutableStateOf(initialScene.slideFontId) }
    var speakerId by remember(initialScene.id) { mutableStateOf(initialScene.speakerId) }
    var speakerNameMode by remember(initialScene.id) { mutableStateOf(initialScene.speakerNameMode) }
    var customSpeakerName by remember(initialScene.id) { mutableStateOf(initialScene.customSpeakerName) }
    var speakerColorOverrideHex by remember(initialScene.id) { mutableStateOf(initialScene.speakerColorOverrideHex) }
    var backgroundId by remember(initialScene.id) { mutableStateOf(initialScene.backgroundId) }
    var bgAnim by remember(initialScene.id) { mutableStateOf(initialScene.backgroundAnim) }
    var musicId by remember(initialScene.id) { mutableStateOf(initialScene.musicId) }
    var onceMusicId by remember(initialScene.id) { mutableStateOf(initialScene.onceMusicId) }
    var showStats by remember(initialScene.id) { mutableStateOf(initialScene.showStats) }
    var stage by remember(initialScene.id) { mutableStateOf(initialScene.charactersOnStage) }
    var choices by remember(initialScene.id) { mutableStateOf(initialScene.choices) }
    var nextSceneId by remember(initialScene.id) { mutableStateOf(initialScene.nextSceneId) }
    var entryValues by remember(initialScene.id) { mutableStateOf(initialScene.entryStatValues) }

    var galleryPickerStageIdx by remember { mutableStateOf<Int?>(null) }
    var showNextScenePicker by remember { mutableStateOf(false) }
    var choicePickerIdx by remember { mutableStateOf<Int?>(null) }

    val parsedNum = sceneNumberInput.trim().toIntOrNull() ?: initialScene.sceneNumber
    val isDuplicateNumber = parsedNum > 0 && story.scenes.any { it.id != initialScene.id && it.sceneNumber == parsedNum }
    val isInvalidNumber = parsedNum <= 0

    fun buildScene(): SceneNode {
        val rawText = textFieldValue.text
        val trimmedStart = rawText.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
        val trimmedText = rawText.trim()
        val shiftedSpans = if (trimmedText.isEmpty()) emptyList()
        else textSpans.mapNotNull { sp ->
            val s = (sp.start - trimmedStart).coerceIn(0, trimmedText.length)
            val e = (sp.end - trimmedStart).coerceIn(0, trimmedText.length)
            if (s < e) sp.copy(start = s, end = e) else null
        }
        return initialScene.copy(
            sceneNumber = if (!isDuplicateNumber && !isInvalidNumber) parsedNum else initialScene.sceneNumber,
            title = title.trim().ifBlank { "Сцена" }.take(120),
            text = trimmedText,
            textSpans = shiftedSpans,
            slideFontId = slideFontId,
            speakerId = speakerId,
            speakerNameMode = speakerNameMode,
            customSpeakerName = customSpeakerName.trim().take(48),
            speakerColorOverrideHex = speakerColorOverrideHex,
            backgroundId = backgroundId,
            backgroundAnim = bgAnim,
            musicId = musicId,
            musicPlayMode = MusicPlayMode.LOOP,
            onceMusicId = onceMusicId,
            showStats = showStats,
            charactersOnStage = stage,
            choices = choices,
            nextSceneId = nextSceneId,
            entryStatEffects = emptyMap(),
            entryStatValues = entryValues.filterValues { it.isNotBlank() }
        )
    }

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
                    Text(
                        text = "Отображение имени на слайде:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SpeakerNameMode.entries.forEach { mode ->
                            FilterChip(
                                selected = speakerNameMode == mode,
                                onClick = { speakerNameMode = mode },
                                label = { Text(mode.labelRu) }
                            )
                        }
                    }
                    if (speakerNameMode == SpeakerNameMode.CUSTOM) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customSpeakerName,
                            onValueChange = { customSpeakerName = it.take(48) },
                            label = { Text("Псевдо-имя для этого слайда") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Цвет имени на слайде:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = speakerColorOverrideHex.isBlank(),
                            onClick = { speakerColorOverrideHex = "" },
                            label = { Text("Авто") }
                        )
                        RICH_TEXT_COLORS.forEach { sw ->
                            val selected = speakerColorOverrideHex.equals(sw.hex, ignoreCase = true)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { speakerColorOverrideHex = sw.hex }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(sw.hex))
                                ) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (sw.hex.equals("#FFFFFF", true) || sw.hex.equals("#FACC15", true)) Color.Black else Color.White
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Rich-text formatting toolbar
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Форматирование (выделите текст в поле ниже):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    val selStart = minOf(textFieldValue.selection.start, textFieldValue.selection.end)
                    val selEnd = maxOf(textFieldValue.selection.start, textFieldValue.selection.end)
                    val hasSelection = selEnd > selStart
                    val activeStyle = remember(textSpans, selStart, selEnd, textFieldValue.text.length) {
                        getActiveStyleAtSelection(textFieldValue.text.length, textSpans, selStart, selEnd)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FormatToggleButton(
                            active = activeStyle.bold,
                            enabled = hasSelection,
                            icon = Icons.Rounded.FormatBold,
                            contentDescription = "Жирный",
                            testTag = "rich_bold_button",
                            onClick = {
                                textSpans = applyStyleToRange(
                                    textFieldValue.text.length, textSpans, selStart, selEnd, toggleBold = true
                                )
                            }
                        )
                        FormatToggleButton(
                            active = activeStyle.italic,
                            enabled = hasSelection,
                            icon = Icons.Rounded.FormatItalic,
                            contentDescription = "Курсив",
                            testTag = "rich_italic_button",
                            onClick = {
                                textSpans = applyStyleToRange(
                                    textFieldValue.text.length, textSpans, selStart, selEnd, toggleItalic = true
                                )
                            }
                        )
                        FormatToggleButton(
                            active = activeStyle.underline,
                            enabled = hasSelection,
                            icon = Icons.Rounded.FormatUnderlined,
                            contentDescription = "Подчёркнутый",
                            testTag = "rich_underline_button",
                            onClick = {
                                textSpans = applyStyleToRange(
                                    textFieldValue.text.length, textSpans, selStart, selEnd, toggleUnderline = true
                                )
                            }
                        )
                        FormatToggleButton(
                            active = false,
                            enabled = hasSelection,
                            icon = Icons.Rounded.FormatClear,
                            contentDescription = "Сбросить стиль",
                            testTag = "rich_clear_button",
                            onClick = {
                                textSpans = clearStylesInRange(
                                    textFieldValue.text.length, textSpans, selStart, selEnd
                                )
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RICH_TEXT_COLORS.forEach { sw ->
                            val isColorActive = activeStyle.colorHex.equals(sw.hex, ignoreCase = true)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = hasSelection) {
                                        textSpans = applyStyleToRange(
                                            textFieldValue.text.length, textSpans, selStart, selEnd, setColorHex = sw.hex
                                        )
                                    }
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = parseHexColor(sw.hex).copy(alpha = if (hasSelection || isColorActive) 1f else 0.42f),
                                    border = if (isColorActive) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface) else null,
                                    modifier = Modifier.size(if (isColorActive) 32.dp else 28.dp)
                                ) {
                                    if (isColorActive) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (sw.hex.equals("#FFFFFF", true) || sw.hex.equals("#FACC15", true) || sw.hex.equals("#CBD5E1", true)) Color.Black else Color.White
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    val richVisual = remember(textSpans) { RichTextVisualTransformation(textSpans) }
                    OutlinedTextField(
                        value = textFieldValue,
                        onValueChange = { next ->
                            if (next.text != textFieldValue.text) {
                                textSpans = adjustSpansForTextEdit(textFieldValue.text, next.text, textSpans)
                            }
                            textFieldValue = next
                        },
                        visualTransformation = richVisual,
                        label = { Text("Реплика или повествование") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scene_text_input")
                    )

                    if (story.customFonts.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Шрифт текста для этого слайда:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = slideFontId.isBlank(),
                                onClick = { slideFontId = "" },
                                label = { Text("По умолчанию") }
                            )
                            story.customFonts.forEach { f ->
                                FilterChip(
                                    selected = slideFontId == f.id,
                                    onClick = { slideFontId = f.id },
                                    label = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }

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
                                        val cur = textFieldValue.text
                                        val inserted = if (cur.isEmpty() || cur.endsWith(" ")) "$cur$token" else "$cur $token"
                                        textSpans = adjustSpansForTextEdit(cur, inserted, textSpans)
                                        textFieldValue = TextFieldValue(inserted, TextRange(inserted.length))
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

            // 3. Dual Music Channels (1 cyclic + 1 one-shot after 1s)
            item {
                EditorCard(title = "Музыка в сцене") {
                    Text(
                        text = "Можно включить одновременно 1 цикличный фон и 1 разовую мелодию (сработает через 1 секунду после запуска сцены).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Цикличная музыка (фон):", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(6.dp))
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

                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.RepeatOne, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Text("Разовая мелодия (через 1 сек.):", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = onceMusicId.isBlank(),
                            onClick = { onceMusicId = "" },
                            label = { Text("Нет") }
                        )
                        story.audioTracks.forEach { tr ->
                            FilterChip(
                                selected = onceMusicId == tr.id,
                                onClick = { onceMusicId = tr.id },
                                leadingIcon = {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(tr.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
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
                    val nextTargetScene = story.scenes.firstOrNull { it.id == nextSceneId }
                    OutlinedButton(
                        onClick = { showNextScenePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_next_scene_button")
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (nextTargetScene != null) "#${nextTargetScene.sceneNumber} ${nextTargetScene.title}" else "Финал (выбрать сцену…)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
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
                                Spacer(Modifier.height(4.dp))
                                val targetScene = story.scenes.firstOrNull { it.id == ch.targetSceneId }
                                OutlinedButton(
                                    onClick = { choicePickerIdx = idx },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (targetScene != null) "#${targetScene.sceneNumber} ${targetScene.title}" else "Найти и выбрать сцену…",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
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

    if (showNextScenePicker) {
        ScenePickerDialog(
            title = "Следующая сцена",
            scenes = story.scenes.filterNot { it.id == initialScene.id },
            selectedSceneId = nextSceneId,
            allowNone = true,
            noneLabel = "Финал (нет перехода)",
            onSelect = { chosenId ->
                nextSceneId = chosenId
                showNextScenePicker = false
            },
            onDismiss = { showNextScenePicker = false }
        )
    }

    choicePickerIdx?.let { idx ->
        val ch = choices.getOrNull(idx)
        if (ch != null) {
            ScenePickerDialog(
                title = "Куда ведёт выбор",
                scenes = story.scenes.filterNot { it.id == initialScene.id },
                selectedSceneId = ch.targetSceneId,
                allowNone = false,
                noneLabel = "",
                onSelect = { chosenId ->
                    choices = choices.toMutableList().also {
                        it[idx] = ch.copy(targetSceneId = chosenId)
                    }
                    choicePickerIdx = null
                },
                onDismiss = { choicePickerIdx = null }
            )
        } else {
            choicePickerIdx = null
        }
    }
}

@Composable
private fun ScenePickerDialog(
    title: String,
    scenes: List<SceneNode>,
    selectedSceneId: String,
    allowNone: Boolean,
    noneLabel: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(scenes, query) {
        if (query.isBlank()) scenes else scenes.filter { matchesSceneQuery(it, query) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("#ID, название, текст", maxLines = 1) },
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (allowNone && query.isBlank()) {
                        item(key = "__none__") {
                            val isSelected = selectedSceneId.isBlank()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (isSelected) 2.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect("") }
                            ) {
                                Text(
                                    text = noneLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    items(filtered, key = { it.id }) { sc ->
                        val isSelected = sc.id == selectedSceneId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(sc.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "#${sc.sceneNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sc.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2
                                    )
                                    if (sc.text.isNotBlank()) {
                                        Text(
                                            text = sc.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Выбрано", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "Сцены не найдены.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp)
                            )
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
                    placeholder = { Text("Поиск образа…", maxLines = 1) },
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

@Composable
private fun FormatToggleButton(
    active: Boolean,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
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
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        ) {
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
