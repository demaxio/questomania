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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatClear
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inventory2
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MediaStoreManager
import com.example.data.RICH_TEXT_COLORS
import com.example.data.RichTextVisualTransformation
import com.example.data.STAT_PALETTE_32_COLORS
import com.example.data.adjustSpansForTextEdit
import com.example.data.applyStyleToRange
import com.example.data.clearStylesInRange
import com.example.data.buildRichAnnotatedString
import com.example.data.computePredecessorStatHints
import com.example.data.getActiveStyleAtSelection
import com.example.data.matchesSceneQuery
import com.example.data.parseHyperlinksForDisplay
import com.example.model.AssetKind
import com.example.model.BackgroundAnimation
import com.example.model.BackgroundFitMode
import com.example.model.CharacterAnimation
import com.example.model.CharacterDef
import com.example.model.CharacterImageItem
import com.example.model.CharacterPosition
import com.example.model.ChoiceCondition
import com.example.model.ChoiceConditionType
import com.example.model.DialogueChoice
import com.example.model.MusicPlayMode
import com.example.model.SceneNode
import com.example.model.SlideEffect
import com.example.model.SlideInputMode
import com.example.model.SoundEffect
import com.example.model.SpeakerNameMode
import com.example.model.StageCharacter
import com.example.model.StageItem
import com.example.model.StatType
import com.example.model.StoryProject
import androidx.compose.material.icons.rounded.HideImage
import com.example.model.NO_BACKGROUND_ID
import com.example.model.SceneTextBlock
import com.example.model.formatBooleanStatValue
import com.example.model.parseBooleanStatValue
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
    onDuplicate: (String) -> Unit = {},
    onPreviewSfx: (SoundEffect) -> Unit = {},
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var sceneNumberInput by remember(initialScene.id) { mutableStateOf(initialScene.sceneNumber.toString()) }
    var title by remember(initialScene.id) { mutableStateOf(initialScene.title) }
    var textFieldValue by remember(initialScene.id) { mutableStateOf(TextFieldValue(initialScene.text)) }
    var textSpans by remember(initialScene.id) { mutableStateOf(initialScene.textSpans) }
    var extraTextBlocks by remember(initialScene.id) { mutableStateOf(initialScene.extraTextBlocks) }
    var slideFontId by remember(initialScene.id) { mutableStateOf(initialScene.slideFontId) }
    var speakerId by remember(initialScene.id) { mutableStateOf(initialScene.speakerId) }
    var speakerNameMode by remember(initialScene.id) { mutableStateOf(initialScene.speakerNameMode) }
    var customSpeakerName by remember(initialScene.id) { mutableStateOf(initialScene.customSpeakerName) }
    var speakerColorOverrideHex by remember(initialScene.id) { mutableStateOf(initialScene.speakerColorOverrideHex) }
    var backgroundId by remember(initialScene.id) { mutableStateOf(initialScene.backgroundId) }
    var bgAnim by remember(initialScene.id) { mutableStateOf(initialScene.backgroundAnim) }
    var bgFitMode by remember(initialScene.id) { mutableStateOf(initialScene.backgroundFitMode) }
    var slideEffect by remember(initialScene.id) { mutableStateOf(initialScene.slideEffect) }
    var soundEffect by remember(initialScene.id) { mutableStateOf(initialScene.soundEffect) }
    var musicId by remember(initialScene.id) { mutableStateOf(initialScene.musicId) }
    var onceMusicId by remember(initialScene.id) { mutableStateOf(initialScene.onceMusicId) }
    var showStats by remember(initialScene.id) { mutableStateOf(initialScene.showStats) }
    var stage by remember(initialScene.id) { mutableStateOf(initialScene.charactersOnStage) }
    var itemsStage by remember(initialScene.id) { mutableStateOf(initialScene.itemsOnStage) }
    var grantItemIds by remember(initialScene.id) { mutableStateOf(initialScene.grantItemIds) }
    var removeItemIds by remember(initialScene.id) { mutableStateOf(initialScene.removeItemIds) }
    var inputConfig by remember(initialScene.id) { mutableStateOf(initialScene.inputConfig) }
    var choices by remember(initialScene.id) { mutableStateOf(initialScene.choices) }
    var nextSceneId by remember(initialScene.id) { mutableStateOf(initialScene.nextSceneId) }
    var entryValues by remember(initialScene.id) { mutableStateOf(initialScene.entryStatValues) }
    var effectReplayTick by remember { mutableIntStateOf(0) }

    var galleryPickerStageIdx by remember { mutableStateOf<Int?>(null) }
    var showNextScenePicker by remember { mutableStateOf(false) }
    var showBackgroundPicker by remember { mutableStateOf(false) }
    var choicePickerIdx by remember { mutableStateOf<Int?>(null) }
    var inputScenePickerRole by remember { mutableStateOf<String?>(null) }
    var insertVarTarget by remember { mutableStateOf<String?>(null) } // "main" or block id
    var conditionVarTarget by remember { mutableStateOf<Pair<String, Int>?>(null) } // "choice"/"block" to index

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
            extraTextBlocks = extraTextBlocks.filter { it.text.isNotBlank() }.map { blk ->
                val raw = blk.text
                val tStart = raw.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                val tText = raw.trim()
                val tSpans = blk.textSpans.mapNotNull { sp ->
                    val s = (sp.start - tStart).coerceIn(0, tText.length)
                    val e = (sp.end - tStart).coerceIn(0, tText.length)
                    if (s < e) sp.copy(start = s, end = e) else null
                }
                blk.copy(text = tText, textSpans = tSpans)
            },
            slideFontId = slideFontId,
            speakerId = speakerId,
            speakerNameMode = speakerNameMode,
            customSpeakerName = customSpeakerName.trim().take(48),
            speakerColorOverrideHex = speakerColorOverrideHex,
            backgroundId = backgroundId,
            backgroundAnim = bgAnim,
            backgroundFitMode = bgFitMode,
            slideEffect = slideEffect,
            soundEffect = soundEffect,
            musicId = musicId,
            musicPlayMode = MusicPlayMode.LOOP,
            onceMusicId = onceMusicId,
            showStats = showStats,
            charactersOnStage = stage,
            itemsOnStage = itemsStage,
            grantItemIds = grantItemIds.distinct(),
            removeItemIds = removeItemIds.distinct(),
            inputConfig = inputConfig,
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("scene_editor_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                        }
                        Text(
                            text = "Редактор сцены",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                            .padding(end = 6.dp)
                            .testTag("scene_editor_save")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Готово", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "ID #$parsedNum",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = title.ifBlank { "Без заголовка" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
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
                        onClick = { onDuplicate(initialScene.id) },
                        modifier = Modifier.testTag("scene_editor_duplicate")
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Скопировать сцену",
                            tint = MaterialTheme.colorScheme.primary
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
            // 0. Quick Live Slide Preview Card
            item {
                val isNoBg = backgroundId == NO_BACKGROUND_ID
                val previewBgKey = if (isNoBg) "" else {
                    story.backgrounds.firstOrNull { it.id == backgroundId }?.assetKey ?: story.coverKey
                }
                val previewShake = remember { Animatable(0f) }
                val previewFlash = remember { Animatable(0f) }

                LaunchedEffect(effectReplayTick, slideEffect) {
                    if (effectReplayTick == 0) return@LaunchedEffect
                    when (slideEffect) {
                        SlideEffect.SHAKE -> {
                            listOf(-12f, 12f, -8f, 8f, -4f, 0f).forEach { target ->
                                previewShake.animateTo(target, tween(45))
                            }
                        }
                        SlideEffect.FLASH -> {
                            previewFlash.snapTo(0.85f)
                            previewFlash.animateTo(0f, tween(520))
                        }
                        else -> Unit
                    }
                }

                EditorCard(title = "Быстрый предпросмотр слайда") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0E0B1A))
                            .offset { IntOffset(previewShake.value.roundToInt(), 0) }
                    ) {
                        if (!isNoBg && previewBgKey.isNotBlank()) {
                            StoryImage(
                                assetKey = previewBgKey,
                                kind = AssetKind.BACKGROUND,
                                mediaStore = mediaStore,
                                contentDescription = "Предпросмотр фона",
                                contentScale = if (bgFitMode == BackgroundFitMode.FIT_WIDTH) ContentScale.FillWidth else ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.HideImage,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Без фона",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.5f)
                                )
                            }
                        }
                        // Mini characters
                        stage.forEach { placement ->
                            val ch = story.characters.firstOrNull { it.id == placement.characterId } ?: return@forEach
                            val img = ch.resolveImage(placement.imageId) ?: return@forEach
                            val align = when (placement.position) {
                                CharacterPosition.LEFT -> Alignment.BottomStart
                                CharacterPosition.CENTER -> Alignment.BottomCenter
                                CharacterPosition.RIGHT -> Alignment.BottomEnd
                            }
                            CharacterSpriteImage(
                                imageItem = img,
                                characterName = ch.name,
                                mediaStore = mediaStore,
                                modifier = Modifier
                                    .align(align)
                                    .fillMaxWidth(0.4f)
                                    .height(132.dp)
                                    .padding(horizontal = 4.dp)
                            )
                        }
                        // Mini items
                        itemsStage.forEach { placement ->
                            val item = story.items.firstOrNull { it.id == placement.itemId } ?: return@forEach
                            if (item.imageKey.isBlank()) return@forEach
                            val align = when (placement.position) {
                                CharacterPosition.LEFT -> Alignment.CenterStart
                                CharacterPosition.CENTER -> Alignment.Center
                                CharacterPosition.RIGHT -> Alignment.CenterEnd
                            }
                            StoryImage(
                                assetKey = item.imageKey,
                                kind = AssetKind.ITEM,
                                mediaStore = mediaStore,
                                contentDescription = item.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(align)
                                    .size(60.dp)
                                    .padding(4.dp)
                            )
                        }
                        // Effect overlay
                        val tintColor = when (slideEffect) {
                            SlideEffect.DIM -> Color.Black.copy(alpha = 0.42f)
                            SlideEffect.DAY_TINT -> Color(0x28FFE49B)
                            SlideEffect.NIGHT_TINT -> Color(0x5212224A)
                            else -> Color.Transparent
                        }
                        if (tintColor != Color.Transparent) {
                            Box(modifier = Modifier.fillMaxSize().background(tintColor))
                        }
                        if (previewFlash.value > 0.01f) {
                            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = previewFlash.value)))
                        }
                        // Mini dialogue box
                        val parsedPrev = remember(textFieldValue.text, textSpans) {
                            parseHyperlinksForDisplay(textFieldValue.text, textSpans)
                        }
                        val styledPrev = remember(parsedPrev) {
                            buildRichAnnotatedString(parsedPrev.plainText, parsedPrev.spans, links = parsedPrev.links)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(8.dp)
                        ) {
                            Text(
                                text = styledPrev.ifEmpty { androidx.compose.ui.text.AnnotatedString("Текст сцены…") },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                effectReplayTick++
                                onPreviewSfx(soundEffect)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_effect_sfx_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Тест эффекта и звука", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 1. Unique ID, Title & Dialogue Text + Variables
            item {
                EditorCard(title = "Параметры, текст и говорящий") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = sceneNumberInput,
                            onValueChange = { sceneNumberInput = it.filter { c -> c.isDigit() }.take(5) },
                            label = { Text("Номер ID сцены") },
                            prefix = { Text("#") },
                            singleLine = true,
                            isError = isDuplicateNumber || isInvalidNumber,
                            supportingText = when {
                                isDuplicateNumber -> ({ Text("Этот ID уже занят!") })
                                isInvalidNumber -> ({ Text("Должен быть больше 0") })
                                else -> null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scene_number_input")
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(120) },
                            label = { Text("Заголовок сцены") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scene_title_input")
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
                    val selectedSpeakerColorName = STAT_PALETTE_32_COLORS
                        .firstOrNull { it.hex.equals(speakerColorOverrideHex, ignoreCase = true) }
                        ?.nameRu
                    Text(
                        text = if (selectedSpeakerColorName != null) {
                            "Цвет имени на слайде (32): $selectedSpeakerColorName"
                        } else {
                            "Цвет имени на слайде (32):"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = speakerColorOverrideHex.isBlank(),
                            onClick = { speakerColorOverrideHex = "" },
                            label = { Text("Авто") }
                        )
                        STAT_PALETTE_32_COLORS.forEach { sw ->
                            val selected = speakerColorOverrideHex.equals(sw.hex, ignoreCase = true)
                            val swColor = parseHexColor(sw.hex)
                            val checkTint = if (swColor.luminance() > 0.55f) Color(0xFF111827) else Color.White
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swColor)
                                    .clickable { speakerColorOverrideHex = sw.hex }
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = sw.nameRu,
                                        tint = checkTint,
                                        modifier = Modifier.size(16.dp)
                                    )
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
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = {
                                    val cur = textFieldValue.text
                                    val insertPos = selStart.coerceIn(0, cur.length)
                                    val endPos = selEnd.coerceIn(insertPos, cur.length)
                                    val (updated, newCursor) = if (endPos > insertPos) {
                                        val selectedText = cur.substring(insertPos, endPos)
                                        val tpl = "[https://|$selectedText]"
                                        val next = cur.replaceRange(insertPos, endPos, tpl)
                                        next to (insertPos + "[https://".length)
                                    } else {
                                        val tpl = "[https://example.com|текст ссылки]"
                                        val next = cur.replaceRange(insertPos, insertPos, tpl)
                                        next to (insertPos + 1)
                                    }
                                    textSpans = adjustSpansForTextEdit(cur, updated, textSpans)
                                    textFieldValue = TextFieldValue(updated, TextRange(newCursor))
                                },
                                modifier = Modifier.testTag("rich_link_button")
                            ) {
                                Text(
                                    text = "🔗",
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                    Text(
                        text = "Ссылка: [https://адрес|отображаемый текст] — нажмите 🔗 для вставки шаблона.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

                    if (story.stats.isNotEmpty() || story.items.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { insertVarTarget = "main" },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("insert_variable_main_button")
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Вставить переменную (показатели / вещи)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Extra conditional text blocks
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Доп. текстовые блоки (${extraTextBlocks.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Можно показывать по условию показателя или вещи.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                extraTextBlocks = extraTextBlocks + SceneTextBlock(
                                    id = "blk_${System.currentTimeMillis() % 1000000}_${extraTextBlocks.size}"
                                )
                            },
                            modifier = Modifier.testTag("add_text_block_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Блок", maxLines = 1)
                        }
                    }

                    extraTextBlocks.forEachIndexed { bIdx, blk ->
                        ExtraTextBlockCard(
                            blockIndex = bIdx,
                            block = blk,
                            story = story,
                            onUpdate = { updated ->
                                extraTextBlocks = extraTextBlocks.toMutableList().also {
                                    it[bIdx] = updated
                                }
                            },
                            onDelete = {
                                extraTextBlocks = extraTextBlocks.filterNot { it.id == blk.id }
                            },
                            onInsertVariable = {
                                insertVarTarget = blk.id
                            },
                            onPickConditionVar = {
                                conditionVarTarget = "block" to bIdx
                            }
                        )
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
                    val selectedBg = story.backgrounds.firstOrNull { it.id == backgroundId }
                    val isNoBgSelected = backgroundId == NO_BACKGROUND_ID
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBackgroundPicker = true }
                            .testTag("scene_bg_picker_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isNoBgSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF0E0B1A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.HideImage,
                                        contentDescription = "Без фона",
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                StoryImage(
                                    assetKey = selectedBg?.assetKey ?: story.coverKey,
                                    kind = AssetKind.BACKGROUND,
                                    mediaStore = mediaStore,
                                    contentDescription = selectedBg?.name ?: "Обложка проекта",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isNoBgSelected -> "Без фона"
                                        selectedBg != null -> selectedBg.name
                                        else -> "Фон не выбран (обложка)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Нажмите для поиска по всем фонам (${story.backgrounds.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = "Выбрать фон",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showBackgroundPicker = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_bg_picker_button")
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Выбрать фон", maxLines = 1)
                        }
                        if (!isNoBgSelected) {
                            OutlinedButton(
                                onClick = { backgroundId = NO_BACKGROUND_ID },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("clear_bg_button")
                            ) {
                                Icon(Icons.Rounded.HideImage, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Без фона", maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Масштабирование фона:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackgroundFitMode.entries.forEach { mode ->
                            FilterChip(
                                selected = bgFitMode == mode,
                                onClick = { bgFitMode = mode },
                                label = { Text(mode.labelRu) },
                                modifier = Modifier.testTag("bg_fit_${mode.name.lowercase()}")
                            )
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
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Мини-эффект поверх слайда:", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SlideEffect.entries.forEach { eff ->
                            FilterChip(
                                selected = slideEffect == eff,
                                onClick = {
                                    slideEffect = eff
                                    effectReplayTick++
                                },
                                label = { Text(eff.labelRu) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Text("Короткий звуковой эффект (SFX):", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SoundEffect.entries.forEach { sfx ->
                            FilterChip(
                                selected = soundEffect == sfx,
                                onClick = {
                                    soundEffect = sfx
                                    onPreviewSfx(sfx)
                                },
                                label = { Text(sfx.labelRu) }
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

            // 4b. Items on Slide
            item {
                EditorCard(title = "Вещи на слайде") {
                    if (story.items.isEmpty()) {
                        Text(
                            text = "Сначала добавьте вещи во вкладке «Вещи».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Выберите вещи, которые должны появиться на этом слайде.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            story.items.forEach { item ->
                                val onSlide = itemsStage.any { it.itemId == item.id }
                                FilterChip(
                                    selected = onSlide,
                                    onClick = {
                                        itemsStage = if (onSlide) {
                                            itemsStage.filterNot { it.itemId == item.id }
                                        } else {
                                            itemsStage + StageItem(
                                                itemId = item.id,
                                                position = CharacterPosition.CENTER,
                                                animation = CharacterAnimation.FADE
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(item.name) }
                                )
                            }
                        }
                        itemsStage.forEachIndexed { index, placement ->
                            val item = story.items.firstOrNull { it.id == placement.itemId } ?: return@forEachIndexed
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.imageKey.isNotBlank()) {
                                            StoryImage(
                                                assetKey = item.imageKey,
                                                kind = AssetKind.ITEM,
                                                mediaStore = mediaStore,
                                                contentDescription = item.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                            Text(
                                                text = "\$${item.effectiveVarName()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        IconButton(onClick = { itemsStage = itemsStage.filterNot { it.itemId == item.id } }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Убрать вещь", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("Позиция:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CharacterPosition.entries.forEach { pos ->
                                            FilterChip(
                                                selected = placement.position == pos,
                                                onClick = {
                                                    itemsStage = itemsStage.toMutableList().also {
                                                        it[index] = placement.copy(position = pos)
                                                    }
                                                },
                                                label = { Text(pos.labelRu) }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("Анимация вещи:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CharacterAnimation.entries.forEach { anim ->
                                            FilterChip(
                                                selected = placement.animation == anim,
                                                onClick = {
                                                    itemsStage = itemsStage.toMutableList().also {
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
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Скрытно выдать вещи в инвентарь при входе в сцену:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            story.items.forEach { item ->
                                val granted = item.id in grantItemIds
                                FilterChip(
                                    selected = granted,
                                    onClick = {
                                        grantItemIds = if (granted) grantItemIds - item.id else grantItemIds + item.id
                                    },
                                    label = { Text("+ ${item.name}") }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Забрать вещи из инвентаря при входе в сцену:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            story.items.forEach { item ->
                                val removed = item.id in removeItemIds
                                FilterChip(
                                    selected = removed,
                                    onClick = {
                                        removeItemIds = if (removed) removeItemIds - item.id else removeItemIds + item.id
                                    },
                                    label = { Text("− ${item.name}") }
                                )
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
                                if (st.statType == StatType.BOOLEAN) {
                                    Text(
                                        text = "${st.name} (\$${st.effectiveVarName()}) • Переключатель",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = currentVal.isBlank(),
                                            onClick = { entryValues = entryValues - st.id },
                                            label = { Text("Без изменений") }
                                        )
                                        FilterChip(
                                            selected = currentVal.isNotBlank() && parseBooleanStatValue(currentVal),
                                            onClick = { entryValues = entryValues + (st.id to formatBooleanStatValue(true)) },
                                            label = { Text("Да") }
                                        )
                                        FilterChip(
                                            selected = currentVal.isNotBlank() && !parseBooleanStatValue(currentVal),
                                            onClick = { entryValues = entryValues + (st.id to formatBooleanStatValue(false)) },
                                            label = { Text("Нет") }
                                        )
                                    }
                                } else {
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
                                }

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

                                // Conditional visibility builder
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Условие показа кнопки:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ChoiceConditionType.entries.forEach { cType ->
                                        FilterChip(
                                            selected = ch.condition.type == cType,
                                            onClick = {
                                                choices = choices.toMutableList().also {
                                                    it[idx] = ch.copy(condition = ch.condition.copy(type = cType))
                                                }
                                            },
                                            label = { Text(cType.labelRu) }
                                        )
                                    }
                                }
                                if (ch.condition.type != ChoiceConditionType.NONE) {
                                    val needsItem = ch.condition.type == ChoiceConditionType.HAS_ITEM || ch.condition.type == ChoiceConditionType.NO_ITEM
                                    val matchedStat = story.stats.firstOrNull {
                                        it.id == ch.condition.targetVar ||
                                            it.effectiveVarName().equals(ch.condition.targetVar.removePrefix("$"), ignoreCase = true)
                                    }
                                    val matchedItem = story.items.firstOrNull {
                                        it.id == ch.condition.targetVar ||
                                            it.effectiveVarName().equals(ch.condition.targetVar.removePrefix("$"), ignoreCase = true)
                                    }
                                    val condVarLabel = when {
                                        matchedStat != null -> "${matchedStat.name} (\$${matchedStat.effectiveVarName()})"
                                        matchedItem != null -> "${matchedItem.name} (\$${matchedItem.effectiveVarName()})"
                                        ch.condition.targetVar.isNotBlank() -> "\$${ch.condition.targetVar.removePrefix("$")}"
                                        else -> if (needsItem) "Выбрать вещь (поиск)…" else "Выбрать показатель / вещь (поиск)…"
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = { conditionVarTarget = "choice" to idx },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = condVarLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (!needsItem) {
                                        Spacer(Modifier.height(6.dp))
                                        if (matchedStat?.statType == StatType.BOOLEAN) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                FilterChip(
                                                    selected = parseBooleanStatValue(ch.condition.value),
                                                    onClick = {
                                                        choices = choices.toMutableList().also {
                                                            it[idx] = ch.copy(condition = ch.condition.copy(value = "Да"))
                                                        }
                                                    },
                                                    label = { Text("Да") }
                                                )
                                                FilterChip(
                                                    selected = ch.condition.value.isNotBlank() && !parseBooleanStatValue(ch.condition.value),
                                                    onClick = {
                                                        choices = choices.toMutableList().also {
                                                            it[idx] = ch.copy(condition = ch.condition.copy(value = "Нет"))
                                                        }
                                                    },
                                                    label = { Text("Нет") }
                                                )
                                            }
                                        } else {
                                            OutlinedTextField(
                                                value = ch.condition.value,
                                                onValueChange = { valStr ->
                                                    choices = choices.toMutableList().also {
                                                        it[idx] = ch.copy(condition = ch.condition.copy(value = valStr.take(60)))
                                                    }
                                                },
                                                label = { Text("Значение для сравнения (напр. 50 или Алиса)") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                    val condBadge = ch.condition.formatLabel(story)
                                    if (condBadge.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Правило: $condBadge",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }

                                // Grant / remove items on choice tap
                                if (story.items.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "При нажатии выдать (+) / забрать (−) вещь:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        story.items.forEach { item ->
                                            val isGrant = item.id in ch.grantItemIds
                                            FilterChip(
                                                selected = isGrant,
                                                onClick = {
                                                    val next = if (isGrant) ch.grantItemIds - item.id else ch.grantItemIds + item.id
                                                    choices = choices.toMutableList().also {
                                                        it[idx] = ch.copy(grantItemIds = next)
                                                    }
                                                },
                                                label = { Text("+ ${item.name}") }
                                            )
                                        }
                                        story.items.forEach { item ->
                                            val isRem = item.id in ch.removeItemIds
                                            FilterChip(
                                                selected = isRem,
                                                onClick = {
                                                    val next = if (isRem) ch.removeItemIds - item.id else ch.removeItemIds + item.id
                                                    choices = choices.toMutableList().also {
                                                        it[idx] = ch.copy(removeItemIds = next)
                                                    }
                                                },
                                                label = { Text("− ${item.name}") }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Interactive User Text Input (Assign or Compare Variable)
            item {
                EditorCard(title = "Ввод текста пользователем") {
                    Text(
                        text = "Позволяет игроку ввести текст или число на слайде, записать его в переменную или сравнить и перейти на нужную ветку.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SlideInputMode.entries.forEach { mode ->
                            FilterChip(
                                selected = inputConfig.mode == mode,
                                onClick = { inputConfig = inputConfig.copy(mode = mode) },
                                label = { Text(mode.labelRu) },
                                modifier = Modifier.testTag("slide_input_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    if (inputConfig.mode != SlideInputMode.NONE) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = inputConfig.prompt,
                            onValueChange = { inputConfig = inputConfig.copy(prompt = it.take(120)) },
                            label = { Text("Подсказка в поле ввода") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = inputConfig.buttonText,
                            onValueChange = { inputConfig = inputConfig.copy(buttonText = it.take(40)) },
                            label = { Text("Текст кнопки подтверждения") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Только числа (цифровая клавиатура)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(
                                checked = inputConfig.numericOnly,
                                onCheckedChange = { inputConfig = inputConfig.copy(numericOnly = it) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Целевая переменная:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        if (story.stats.isEmpty()) {
                            Text(
                                text = "Добавьте показатели во вкладке «Интерфейс», чтобы привязать переменную.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                story.stats.forEach { st ->
                                    val varToken = st.effectiveVarName()
                                    val isSel = inputConfig.targetVarName == st.id || inputConfig.targetVarName.equals(varToken, ignoreCase = true)
                                    FilterChip(
                                        selected = isSel,
                                        onClick = { inputConfig = inputConfig.copy(targetVarName = st.id) },
                                        label = { Text("\$$varToken (${st.name})") }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val sceneLabel: (String) -> String = { id ->
                            story.scenes.firstOrNull { it.id == id }?.let { "#${it.sceneNumber} ${it.title}" } ?: "Не выбрана"
                        }
                        if (inputConfig.mode == SlideInputMode.ASSIGN_VARIABLE) {
                            Text("Сцена после ввода:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = { inputScenePickerRole = "next" },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(sceneLabel(inputConfig.nextSceneId), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            }
                        } else {
                            val branches = listOf(
                                "equal" to ("Если равно (==)" to inputConfig.onEqualSceneId),
                                "greater" to ("Если больше (>)" to inputConfig.onGreaterSceneId),
                                "less" to ("Если меньше (<)" to inputConfig.onLessSceneId),
                                "other" to ("Иначе / не совпало" to inputConfig.onOtherSceneId)
                            )
                            branches.forEach { (role, pair) ->
                                val (labelText, targetId) = pair
                                Text(labelText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(3.dp))
                                OutlinedButton(
                                    onClick = { inputScenePickerRole = role },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(sceneLabel(targetId), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(6.dp))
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

    inputScenePickerRole?.let { role ->
        val (dialogTitle, curId) = when (role) {
            "next" -> "Сцена после ввода" to inputConfig.nextSceneId
            "equal" -> "Если равно (==)" to inputConfig.onEqualSceneId
            "greater" -> "Если больше (>)" to inputConfig.onGreaterSceneId
            "less" -> "Если меньше (<)" to inputConfig.onLessSceneId
            else -> "Иначе / не совпало" to inputConfig.onOtherSceneId
        }
        ScenePickerDialog(
            title = dialogTitle,
            scenes = story.scenes.filterNot { it.id == initialScene.id },
            selectedSceneId = curId,
            allowNone = true,
            noneLabel = "Не выбрана",
            onSelect = { chosenId ->
                inputConfig = when (role) {
                    "next" -> inputConfig.copy(nextSceneId = chosenId)
                    "equal" -> inputConfig.copy(onEqualSceneId = chosenId)
                    "greater" -> inputConfig.copy(onGreaterSceneId = chosenId)
                    "less" -> inputConfig.copy(onLessSceneId = chosenId)
                    else -> inputConfig.copy(onOtherSceneId = chosenId)
                }
                inputScenePickerRole = null
            },
            onDismiss = { inputScenePickerRole = null }
        )
    }
    if (showBackgroundPicker) {
        BackgroundPickerDialog(
            backgrounds = story.backgrounds,
            selectedBackgroundId = backgroundId,
            mediaStore = mediaStore,
            onSelect = { chosenId ->
                backgroundId = chosenId
                showBackgroundPicker = false
            },
            onDismiss = { showBackgroundPicker = false }
        )
    }

    insertVarTarget?.let { targetKey ->
        VariablePickerDialog(
            title = "Вставить переменную",
            story = story,
            mediaStore = mediaStore,
            onSelect = { varToken, _ ->
                val token = "\$$varToken"
                if (targetKey == "main") {
                    val cur = textFieldValue.text
                    val s = minOf(textFieldValue.selection.start, textFieldValue.selection.end).coerceIn(0, cur.length)
                    val e = maxOf(textFieldValue.selection.start, textFieldValue.selection.end).coerceIn(s, cur.length)
                    val next = cur.replaceRange(s, e, token)
                    textSpans = adjustSpansForTextEdit(cur, next, textSpans)
                    textFieldValue = TextFieldValue(next, TextRange(s + token.length))
                } else {
                    extraTextBlocks = extraTextBlocks.map { blk ->
                        if (blk.id == targetKey) {
                            val cur = blk.text
                            val next = if (cur.isEmpty() || cur.endsWith(" ")) "$cur$token" else "$cur $token"
                            blk.copy(
                                text = next,
                                textSpans = adjustSpansForTextEdit(cur, next, blk.textSpans)
                            )
                        } else blk
                    }
                }
                insertVarTarget = null
            },
            onDismiss = { insertVarTarget = null }
        )
    }

    conditionVarTarget?.let { (role, idx) ->
        val isChoice = role == "choice"
        val curCondition = if (isChoice) choices.getOrNull(idx)?.condition else extraTextBlocks.getOrNull(idx)?.condition
        if (curCondition != null) {
            val needsItem = curCondition.type == ChoiceConditionType.HAS_ITEM || curCondition.type == ChoiceConditionType.NO_ITEM
            VariablePickerDialog(
                title = if (needsItem) "Выберите вещь" else "Переменная для условия",
                story = story,
                mediaStore = mediaStore,
                selectedVar = curCondition.targetVar,
                allowStats = !needsItem,
                allowItems = true,
                initialItemsTab = needsItem,
                onSelect = { varToken, _ ->
                    val matchedStat = story.stats.firstOrNull {
                        it.effectiveVarName().equals(varToken, ignoreCase = true)
                    }
                    val nextValue = if (matchedStat?.statType == StatType.BOOLEAN && curCondition.value.isBlank()) {
                        "Да"
                    } else curCondition.value
                    val updatedCond = curCondition.copy(targetVar = varToken, value = nextValue)
                    if (isChoice) {
                        choices = choices.toMutableList().also { list ->
                            list.getOrNull(idx)?.let { list[idx] = it.copy(condition = updatedCond) }
                        }
                    } else {
                        extraTextBlocks = extraTextBlocks.toMutableList().also { list ->
                            list.getOrNull(idx)?.let { list[idx] = it.copy(condition = updatedCond) }
                        }
                    }
                    conditionVarTarget = null
                },
                onDismiss = { conditionVarTarget = null }
            )
        } else {
            conditionVarTarget = null
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtraTextBlockCard(
    blockIndex: Int,
    block: SceneTextBlock,
    story: StoryProject,
    onUpdate: (SceneTextBlock) -> Unit,
    onDelete: () -> Unit,
    onInsertVariable: () -> Unit,
    onPickConditionVar: () -> Unit
) {
    var localTfv by remember(block.id) { mutableStateOf(TextFieldValue(block.text)) }
    LaunchedEffect(block.text) {
        if (block.text != localTfv.text) {
            localTfv = TextFieldValue(block.text, TextRange(block.text.length))
        }
    }

    val selStart = minOf(localTfv.selection.start, localTfv.selection.end)
    val selEnd = maxOf(localTfv.selection.start, localTfv.selection.end)
    val hasSelection = selEnd > selStart
    val activeStyle = remember(block.textSpans, selStart, selEnd, localTfv.text.length) {
        getActiveStyleAtSelection(localTfv.text.length, block.textSpans, selStart, selEnd)
    }
    val richVisual = remember(block.textSpans) { RichTextVisualTransformation(block.textSpans) }

    val needsItem = block.condition.type == ChoiceConditionType.HAS_ITEM || block.condition.type == ChoiceConditionType.NO_ITEM
    val matchedStat = story.stats.firstOrNull {
        it.id == block.condition.targetVar ||
            it.effectiveVarName().equals(block.condition.targetVar.removePrefix("$"), ignoreCase = true)
    }
    val matchedItem = story.items.firstOrNull {
        it.id == block.condition.targetVar ||
            it.effectiveVarName().equals(block.condition.targetVar.removePrefix("$"), ignoreCase = true)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Блок текста #${blockIndex + 2}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить блок",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormatToggleButton(activeStyle.bold, hasSelection, Icons.Rounded.FormatBold, "Жирный", "blk_bold_$blockIndex") {
                    onUpdate(block.copy(textSpans = applyStyleToRange(localTfv.text.length, block.textSpans, selStart, selEnd, toggleBold = true)))
                }
                FormatToggleButton(activeStyle.italic, hasSelection, Icons.Rounded.FormatItalic, "Курсив", "blk_italic_$blockIndex") {
                    onUpdate(block.copy(textSpans = applyStyleToRange(localTfv.text.length, block.textSpans, selStart, selEnd, toggleItalic = true)))
                }
                FormatToggleButton(activeStyle.underline, hasSelection, Icons.Rounded.FormatUnderlined, "Подчёркнутый", "blk_under_$blockIndex") {
                    onUpdate(block.copy(textSpans = applyStyleToRange(localTfv.text.length, block.textSpans, selStart, selEnd, toggleUnderline = true)))
                }
                FormatToggleButton(false, hasSelection, Icons.Rounded.FormatClear, "Сбросить стиль", "blk_clear_$blockIndex") {
                    onUpdate(block.copy(textSpans = clearStylesInRange(localTfv.text.length, block.textSpans, selStart, selEnd)))
                }
            }

            OutlinedTextField(
                value = localTfv,
                onValueChange = { next ->
                    val nextSpans = if (next.text != localTfv.text) {
                        adjustSpansForTextEdit(localTfv.text, next.text, block.textSpans)
                    } else block.textSpans
                    localTfv = next
                    onUpdate(block.copy(text = next.text, textSpans = nextSpans))
                },
                visualTransformation = richVisual,
                label = { Text("Текст дополнительного блока") },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            if (story.stats.isNotEmpty() || story.items.isNotEmpty()) {
                OutlinedButton(
                    onClick = onInsertVariable,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Вставить переменную (поиск)", maxLines = 1)
                }
            }

            Text(
                text = "Условие показа этого блока:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChoiceConditionType.entries.forEach { cType ->
                    FilterChip(
                        selected = block.condition.type == cType,
                        onClick = { onUpdate(block.copy(condition = block.condition.copy(type = cType))) },
                        label = { Text(cType.labelRu) }
                    )
                }
            }

            if (block.condition.type != ChoiceConditionType.NONE) {
                val targetLabel = when {
                    matchedStat != null -> "${matchedStat.name} (\$${matchedStat.effectiveVarName()})"
                    matchedItem != null -> "${matchedItem.name} (\$${matchedItem.effectiveVarName()})"
                    block.condition.targetVar.isNotBlank() -> "\$${block.condition.targetVar.removePrefix("$")}"
                    else -> if (needsItem) "Выбрать вещь (поиск)…" else "Выбрать показатель / вещь (поиск)…"
                }
                OutlinedButton(
                    onClick = onPickConditionVar,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(targetLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                if (!needsItem) {
                    if (matchedStat?.statType == StatType.BOOLEAN) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = parseBooleanStatValue(block.condition.value),
                                onClick = { onUpdate(block.copy(condition = block.condition.copy(value = "Да"))) },
                                label = { Text("Да") }
                            )
                            FilterChip(
                                selected = block.condition.value.isNotBlank() && !parseBooleanStatValue(block.condition.value),
                                onClick = { onUpdate(block.copy(condition = block.condition.copy(value = "Нет"))) },
                                label = { Text("Нет") }
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = block.condition.value,
                            onValueChange = { valStr ->
                                onUpdate(block.copy(condition = block.condition.copy(value = valStr.take(60))))
                            },
                            label = { Text("Значение для сравнения") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                val ruleText = block.condition.formatLabel(story)
                if (ruleText.isNotBlank()) {
                    Text(
                        text = "Правило: $ruleText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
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
