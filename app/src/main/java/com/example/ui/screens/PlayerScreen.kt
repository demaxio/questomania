package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import com.example.data.MediaStoreManager
import com.example.data.ParsedRichDisplay
import com.example.data.ResolvedLinkSpan
import com.example.data.buildRichAnnotatedString
import com.example.data.evaluateChoiceCondition
import com.example.data.interpolateTextWithSpans
import com.example.data.interpolateVariables
import com.example.data.parseHyperlinksForDisplay
import com.example.model.AssetKind
import com.example.model.CharacterImageItem
import com.example.model.CharacterPosition
import com.example.model.CloudSaveSlot
import com.example.model.DialogueChoice
import com.example.model.NO_BACKGROUND_ID
import com.example.model.RichTextSpan
import com.example.model.SlideEffect
import com.example.model.SlideInputMode
import com.example.model.SpeakerNameMode
import com.example.model.StatType
import com.example.model.StoryProject
import com.example.model.ZeroBgStyle
import com.example.model.formatBooleanStatValue
import com.example.model.parseBooleanStatValue
import com.example.ui.components.AnimatedCharacterSprite
import com.example.ui.components.AnimatedStageBackground
import com.example.ui.components.StoryImage
import com.example.ui.components.parseHexColor
import com.example.ui.viewmodel.PlaybackState
import com.example.ui.viewmodel.ZeroScreenMode
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    story: StoryProject,
    playback: PlaybackState,
    saves: List<CloudSaveSlot>,
    mediaStore: MediaStoreManager,
    onAdvanceNext: () -> Unit,
    onChoose: (DialogueChoice) -> Unit,
    onSubmitInput: (String) -> Unit = {},
    onToggleMute: () -> Unit,
    onSaveSlot: (String) -> Unit,
    onLoadSave: (CloudSaveSlot) -> Unit,
    onRestart: () -> Unit,
    onStartNewGameFromMenu: () -> Unit = {},
    onOpenSavesFromMenu: () -> Unit = {},
    onSetZeroScreen: (ZeroScreenMode) -> Unit = {},
    onEditCurrentScene: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler {
        when (playback.zeroScreen) {
            ZeroScreenMode.HELP, ZeroScreenMode.AUTHORS -> onSetZeroScreen(ZeroScreenMode.MENU)
            else -> onClose()
        }
    }

    // Resolve custom TTF fonts from story.customFonts
    val fontFamilyForId: (String) -> FontFamily? = { fontId ->
        if (fontId.isBlank()) null
        else story.customFonts.firstOrNull { it.id == fontId }?.let { mediaStore.loadFontFamily(it.assetKey) }
    }
    val menuTitleFont = remember(story.fontConfig.menuTitleFontId, story.customFonts) {
        fontFamilyForId(story.fontConfig.menuTitleFontId)
    }
    val menuDescFont = remember(story.fontConfig.menuDescFontId, story.customFonts) {
        fontFamilyForId(story.fontConfig.menuDescFontId)
    }
    val menuItemsFont = remember(story.fontConfig.menuItemsFontId, story.customFonts) {
        fontFamilyForId(story.fontConfig.menuItemsFontId)
    }

    // Zero scenes (Menu / Help / Authors)
    if (playback.zeroScreen == ZeroScreenMode.MENU) {
        ZeroMenuOverlay(
            story = story,
            mediaStore = mediaStore,
            titleFont = menuTitleFont,
            descFont = menuDescFont,
            itemsFont = menuItemsFont,
            onNewGame = onStartNewGameFromMenu,
            onContinue = onOpenSavesFromMenu,
            onHelp = { onSetZeroScreen(ZeroScreenMode.HELP) },
            onAuthors = { onSetZeroScreen(ZeroScreenMode.AUTHORS) },
            onClose = onClose
        )
        return
    }
    if (playback.zeroScreen == ZeroScreenMode.HELP) {
        ZeroInfoSubScene(
            story = story,
            mediaStore = mediaStore,
            title = story.zeroScenes.helpTitle.ifBlank { "Страница 1" },
            body = story.zeroScenes.helpText,
            bodySpans = story.zeroScenes.helpTextSpans,
            titleFont = menuTitleFont,
            bodyFont = menuDescFont,
            buttonFont = menuItemsFont,
            onBack = { onSetZeroScreen(ZeroScreenMode.MENU) }
        )
        return
    }
    if (playback.zeroScreen == ZeroScreenMode.AUTHORS) {
        ZeroInfoSubScene(
            story = story,
            mediaStore = mediaStore,
            title = story.zeroScenes.authorsTitle.ifBlank { "Страница 2" },
            body = story.zeroScenes.authorsText,
            bodySpans = story.zeroScenes.authorsTextSpans,
            titleFont = menuTitleFont,
            bodyFont = menuDescFont,
            buttonFont = menuItemsFont,
            onBack = { onSetZeroScreen(ZeroScreenMode.MENU) }
        )
        return
    }

    val scene = story.scenes.firstOrNull { it.id == playback.currentSceneId }
        ?: story.scenes.firstOrNull()
        ?: return

    val hasNoBackground = scene.backgroundId == NO_BACKGROUND_ID
    val bgAssetKey = if (hasNoBackground) {
        ""
    } else {
        story.backgrounds.firstOrNull { it.id == scene.backgroundId }?.assetKey ?: story.coverKey
    }

    val speaker = story.characters.firstOrNull { it.id == scene.speakerId }
    val resolvedSpeakerName = when (scene.speakerNameMode) {
        SpeakerNameMode.HIDDEN_QUESTION -> "???"
        SpeakerNameMode.CUSTOM -> scene.customSpeakerName.trim().ifBlank { "???" }
        SpeakerNameMode.NORMAL -> speaker?.name.orEmpty()
    }
    val showSpeakerBadge = story.hudConfig.showCharacterNames && resolvedSpeakerName.isNotBlank()
    val speakerBadgeColor = when {
        scene.speakerColorOverrideHex.isNotBlank() -> parseHexColor(scene.speakerColorOverrideHex)
        speaker != null -> parseHexColor(speaker.accentColorHex)
        else -> MaterialTheme.colorScheme.primary
    }

    val activeSlideFontId = scene.slideFontId.ifBlank { story.fontConfig.defaultSlideFontId }
    val slideFont = remember(activeSlideFontId, story.customFonts) {
        fontFamilyForId(activeSlideFontId)
    }

    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.tertiary

    // Interpolate $varName tokens (stats + items), append visible conditional extraTextBlocks, and parse [url|label] hyperlinks
    val parsedDisplay = remember(
        scene.id,
        scene.text,
        scene.textSpans,
        scene.extraTextBlocks,
        playback.statValues,
        playback.statTextValues,
        playback.collectedItemIds,
        story.stats,
        story.items
    ) {
        val (mainInterpolated, mainSpans) = interpolateTextWithSpans(
            rawText = scene.text,
            spans = scene.textSpans,
            stats = story.stats,
            numericValues = playback.statValues,
            textValues = playback.statTextValues,
            items = story.items
        )
        val mainParsed = parseHyperlinksForDisplay(mainInterpolated, mainSpans)

        val visibleExtras = scene.extraTextBlocks.filter { blk ->
            blk.text.isNotBlank() && evaluateChoiceCondition(
                condition = blk.condition,
                story = story,
                statValues = playback.statValues,
                statTextValues = playback.statTextValues,
                collectedItemIds = playback.collectedItemIds
            )
        }

        if (visibleExtras.isEmpty()) {
            mainParsed
        } else {
            val combinedText = StringBuilder(mainParsed.plainText)
            val combinedSpans = mainParsed.spans.toMutableList()
            val combinedLinks = mainParsed.links.toMutableList()

            visibleExtras.forEach { blk ->
                val (extInterpolated, extSpans) = interpolateTextWithSpans(
                    rawText = blk.text,
                    spans = blk.textSpans,
                    stats = story.stats,
                    numericValues = playback.statValues,
                    textValues = playback.statTextValues,
                    items = story.items
                )
                val extParsed = parseHyperlinksForDisplay(extInterpolated, extSpans)
                if (combinedText.isNotEmpty()) {
                    combinedText.append("\n\n")
                }
                val offset = combinedText.length
                combinedText.append(extParsed.plainText)
                extParsed.spans.forEach { sp ->
                    combinedSpans.add(sp.copy(start = sp.start + offset, end = sp.end + offset))
                }
                extParsed.links.forEach { lk ->
                    combinedLinks.add(
                        ResolvedLinkSpan(
                            start = lk.start + offset,
                            end = lk.end + offset,
                            url = lk.url
                        )
                    )
                }
            }

            ParsedRichDisplay(
                plainText = combinedText.toString(),
                spans = combinedSpans,
                links = combinedLinks
            )
        }
    }
    val fullText = parsedDisplay.plainText
    var revealedChars by remember(scene.id, fullText) { mutableIntStateOf(0) }
    var userInputText by remember(scene.id) { mutableStateOf("") }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val speedMs = story.hudConfig.typewriterSpeed

    LaunchedEffect(scene.id, fullText, speedMs) {
        if (speedMs <= 0) {
            revealedChars = fullText.length
        } else {
            revealedChars = 0
            while (revealedChars < fullText.length) {
                delay(speedMs.toLong())
                revealedChars = (revealedChars + 1).coerceAtMost(fullText.length)
            }
        }
    }

    val isTypingComplete = revealedChars >= fullText.length
    val hasInputMode = scene.inputConfig.mode != SlideInputMode.NONE
    val visibleAnnotatedText = remember(parsedDisplay, revealedChars, linkColor) {
        buildRichAnnotatedString(
            text = parsedDisplay.plainText,
            spans = parsedDisplay.spans,
            visibleLength = revealedChars,
            links = parsedDisplay.links,
            linkColor = linkColor
        )
    }

    val visibleChoices = remember(
        scene.id,
        scene.choices,
        playback.statValues,
        playback.statTextValues,
        playback.collectedItemIds,
        story.stats,
        story.items
    ) {
        scene.choices.filter { ch ->
            evaluateChoiceCondition(
                condition = ch.condition,
                story = story,
                statValues = playback.statValues,
                statTextValues = playback.statTextValues,
                collectedItemIds = playback.collectedItemIds
            )
        }
    }

    val handleStageTap: () -> Unit = {
        if (!isTypingComplete) {
            revealedChars = fullText.length
        } else if (visibleChoices.isEmpty() && !hasInputMode && scene.nextSceneId.isNotBlank()) {
            onAdvanceNext()
        }
    }

    var showSaveDialog by remember { mutableStateOf(false) }
    var showLogDialog by remember { mutableStateOf(false) }
    var showInventoryDialog by remember { mutableStateOf(false) }
    var showHudQuick by remember { mutableStateOf(true) }

    val shakeOffset = remember { Animatable(0f) }
    val flashAlpha = remember { Animatable(0f) }
    LaunchedEffect(scene.id, playback.visitedSceneIds.size, scene.slideEffect) {
        shakeOffset.snapTo(0f)
        flashAlpha.snapTo(0f)
        when (scene.slideEffect) {
            SlideEffect.SHAKE -> {
                listOf(-14f, 14f, -10f, 10f, -6f, 6f, -3f, 0f).forEach { target ->
                    shakeOffset.animateTo(target, tween(42))
                }
            }
            SlideEffect.FLASH -> {
                flashAlpha.snapTo(0.88f)
                flashAlpha.animateTo(0f, tween(600))
            }
            else -> Unit
        }
    }

    val multipleOnStage = scene.charactersOnStage.size >= 2
    val anyExplicitActive = scene.charactersOnStage.any { it.activeSpeaker || (scene.speakerId.isNotBlank() && it.characterId == scene.speakerId) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = handleStageTap
            )
    ) {
        // 1. Animated Background Layer (respects NO_BACKGROUND_ID and FILL vs FIT_WIDTH)
        if (hasNoBackground) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E0B1A))
            )
        } else {
            AnimatedStageBackground(
                assetKey = bgAssetKey,
                sceneId = scene.id,
                animation = scene.backgroundAnim,
                fitMode = scene.backgroundFitMode,
                mediaStore = mediaStore,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle atmospheric top & bottom vignettes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x990E0B1A),
                        0.22f to Color.Transparent,
                        0.62f to Color(0x330E0B1A),
                        1f to Color(0xEE0E0B1A)
                    )
                )
        )

        // 2. Character Stage (Left / Center / Right with Active Highlight / Passive Dim)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 72.dp, bottom = 190.dp)
        ) {
            scene.charactersOnStage.forEach { placement ->
                val ch = story.characters.firstOrNull { it.id == placement.characterId } ?: return@forEach
                val isActive = placement.activeSpeaker ||
                    (scene.speakerId.isNotBlank() && ch.id == scene.speakerId)
                val alignment = when (placement.position) {
                    CharacterPosition.LEFT -> Alignment.BottomStart
                    CharacterPosition.CENTER -> Alignment.BottomCenter
                    CharacterPosition.RIGHT -> Alignment.BottomEnd
                }
                val widthFraction = when {
                    multipleOnStage -> 0.56f
                    else -> 0.78f
                }

                val resolvedImage = ch.resolveImage(placement.imageId)
                    ?: if (ch.portraitKey.isNotBlank()) {
                        CharacterImageItem(
                            id = "${ch.id}_fallback",
                            name = ch.name,
                            imageKey = ch.portraitKey
                        )
                    } else {
                        return@forEach
                    }
                AnimatedCharacterSprite(
                    imageItem = resolvedImage,
                    characterName = ch.name,
                    accentHex = ch.accentColorHex,
                    sceneId = scene.id,
                    animation = placement.animation,
                    isActive = if (anyExplicitActive) isActive else true,
                    dimOthers = multipleOnStage && anyExplicitActive,
                    mediaStore = mediaStore,
                    modifier = Modifier
                        .align(alignment)
                        .fillMaxWidth(widthFraction)
                        .fillMaxHeight(0.92f)
                        .zIndex(if (isActive) 2f else 1f)
                )
            }

            // Stage Items layer
            scene.itemsOnStage.forEach { placement ->
                val item = story.items.firstOrNull { it.id == placement.itemId } ?: return@forEach
                if (item.imageKey.isBlank()) return@forEach
                val alignment = when (placement.position) {
                    CharacterPosition.LEFT -> Alignment.CenterStart
                    CharacterPosition.CENTER -> Alignment.Center
                    CharacterPosition.RIGHT -> Alignment.CenterEnd
                }
                AnimatedCharacterSprite(
                    imageItem = item.toCharacterImageItem(),
                    characterName = item.name,
                    accentHex = "#F4B860",
                    sceneId = scene.id,
                    animation = placement.animation,
                    isActive = true,
                    dimOthers = false,
                    mediaStore = mediaStore,
                    assetKind = AssetKind.ITEM,
                    modifier = Modifier
                        .align(alignment)
                        .fillMaxWidth(0.52f)
                        .fillMaxHeight(0.46f)
                        .padding(horizontal = 12.dp)
                        .zIndex(4f)
                )
            }
        }

        // Slide visual effect overlay (Dim / Day / Night / Flash)
        val effectTintColor = when (scene.slideEffect) {
            SlideEffect.DIM -> Color.Black.copy(alpha = 0.42f)
            SlideEffect.DAY_TINT -> Color(0x28FFE49B)
            SlideEffect.NIGHT_TINT -> Color(0x5212224A)
            else -> Color.Transparent
        }
        if (effectTintColor != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(effectTintColor)
                    .zIndex(6f)
            )
        }
        if (flashAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flashAlpha.value))
                    .zIndex(8f)
            )
        }

        // 3. Top HUD Bar (Optional Stats, Health, Audio, Cloud Save, Edit)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .zIndex(10f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Выйти в библиотеку",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (story.hudConfig.showSceneCounter) {
                            val idx = (story.scenes.indexOfFirst { it.id == scene.id } + 1).coerceAtLeast(1)
                            val numLabel = if (scene.sceneNumber > 0) "#${scene.sceneNumber}" else "$idx"
                            val counterText = if (story.hudConfig.showSceneTotalCount) {
                                "$numLabel • $idx/${story.scenes.size}"
                            } else {
                                numLabel
                            }
                            Text(
                                text = counterText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 14.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (story.items.isNotEmpty()) {
                            IconButton(
                                onClick = { showInventoryDialog = true },
                                modifier = Modifier.testTag("player_inventory_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Inventory2,
                                        contentDescription = "Вещи (${playback.collectedItemIds.size})",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    if (playback.collectedItemIds.isNotEmpty()) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(start = 12.dp, bottom = 12.dp)
                                        ) {
                                            Text(
                                                text = playback.collectedItemIds.size.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("player_mute_button")
                        ) {
                            Icon(
                                imageVector = if (playback.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (playback.isMuted) "Включить звук" else "Выключить звук",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { showLogDialog = true },
                            modifier = Modifier.testTag("player_log_button")
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = "История сцен",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.testTag("player_save_button")
                        ) {
                            Icon(
                                Icons.Rounded.BookmarkAdd,
                                contentDescription = "Сохранить в облако",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onEditCurrentScene(scene.id) },
                            modifier = Modifier.testTag("player_edit_scene_button")
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Изменить текущую сцену",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            // Per-scene Indicators Overlay (driven by scene.showStats checkbox!)
            AnimatedVisibility(
                visible = showHudQuick && scene.showStats && story.stats.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    story.stats.forEach { st ->
                        val color = parseHexColor(st.colorHex)
                        val isNumber = st.statType == StatType.NUMBER
                        val currentNum = playback.statValues[st.id] ?: st.initialValue
                        val currentStr = when (st.statType) {
                            StatType.BOOLEAN -> formatBooleanStatValue(
                                parseBooleanStatValue(playback.statTextValues[st.id] ?: st.initialTextValue)
                            )
                            StatType.TEXT -> playback.statTextValues[st.id] ?: st.initialTextValue
                            StatType.NUMBER -> currentNum.toString()
                        }
                        val fraction = if (isNumber && st.maxValue > st.minValue) {
                            ((currentNum - st.minValue).toFloat() / (st.maxValue - st.minValue)).coerceIn(0f, 1f)
                        } else 0f

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
                            modifier = if (isNumber && st.displayAsBar) Modifier.widthIn(min = 104.dp, max = 180.dp) else Modifier
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = st.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = currentStr.ifBlank { "—" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isNumber && st.displayAsBar) {
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        color = color,
                                        trackColor = color.copy(alpha = 0.2f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Stat change feedback banner
            if (!playback.lastDeltaBanner.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = playback.lastDeltaBanner,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // 4. Choices & Cinematic Dialogue Panel
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .zIndex(10f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Branching Choices (filtered by ChoiceCondition)
            if (isTypingComplete && visibleChoices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleChoices.forEach { choice ->
                        val hasValidTarget = choice.targetSceneId.isNotBlank() &&
                            story.scenes.any { it.id == choice.targetSceneId }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = hasValidTarget) { onChoose(choice) }
                                .testTag("choice_button_${choice.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val choiceLabel = interpolateVariables(choice.text, story.stats, playback.statValues, playback.statTextValues, story.items)
                                    Text(
                                        text = choiceLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (choice.badgeText.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = interpolateVariables(choice.badgeText, story.stats, playback.statValues, playback.statTextValues, story.items),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Slide Input (Assign or Compare Variable)
            if (isTypingComplete && hasInputMode) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = userInputText,
                            onValueChange = { userInputText = it.take(120) },
                            placeholder = {
                                Text(scene.inputConfig.prompt.ifBlank { "Введите ответ…" })
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (scene.inputConfig.numericOnly) KeyboardType.Number else KeyboardType.Text
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_slide_input_field")
                        )
                        Button(
                            onClick = { onSubmitInput(userInputText) },
                            enabled = userInputText.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("player_slide_input_submit")
                        ) {
                            Text(
                                text = scene.inputConfig.buttonText.ifBlank { "Отправить" },
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Dialogue Box (with Speaker Name Plaque OR clean Author Narration)
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = story.hudConfig.dialogueBoxOpacity),
                    border = BorderStroke(
                        1.dp,
                        if (showSpeakerBadge) {
                            speakerBadgeColor.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (showSpeakerBadge) 18.dp else 0.dp)
                        .testTag("dialogue_box")
                ) {
                    Column(
                        modifier = Modifier.padding(
                            start = 18.dp,
                            end = 18.dp,
                            top = if (showSpeakerBadge) 24.dp else 18.dp,
                            bottom = 14.dp
                        )
                    ) {
                        val baseDialogueStyle = if (showSpeakerBadge) {
                            MaterialTheme.typography.bodyLarge
                        } else {
                            MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic)
                        }
                        Text(
                            text = visibleAnnotatedText,
                            style = if (slideFont != null) baseDialogueStyle.copy(fontFamily = slideFont) else baseDialogueStyle,
                            color = MaterialTheme.colorScheme.onBackground,
                            onTextLayout = { textLayoutResult = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(visibleAnnotatedText, isTypingComplete, hasInputMode) {
                                    detectTapGestures { pos ->
                                        val layout = textLayoutResult
                                        if (layout != null) {
                                            val offset = layout.getOffsetForPosition(pos)
                                            val link = visibleAnnotatedText
                                                .getStringAnnotations("URL", offset, offset)
                                                .firstOrNull()
                                            if (link != null) {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(link.item))
                                                    )
                                                }
                                                return@detectTapGestures
                                            }
                                        }
                                        handleStageTap()
                                    }
                                }
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (story.hudConfig.showSceneTitle) {
                                Text(
                                    text = scene.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            when {
                                !isTypingComplete -> {
                                    Text(
                                        text = "Нажмите, чтобы показать всё",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                hasInputMode -> {
                                    Text(
                                        text = "Введите ответ выше",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                visibleChoices.isNotEmpty() -> {
                                    Text(
                                        text = "Выберите действие",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                scene.nextSceneId.isNotBlank() -> {
                                    Button(
                                        onClick = onAdvanceNext,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("player_next_button")
                                    ) {
                                        Text("Далее", fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                else -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = onRestart,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("player_restart_button")
                                        ) {
                                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Сначала")
                                        }
                                        Button(
                                            onClick = onClose,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("В меню")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Speaker Name Plaque (no dot next to name!)
                if (showSpeakerBadge) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.5.dp, speakerBadgeColor),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 18.dp)
                    ) {
                        Text(
                            text = resolvedSpeakerName,
                            style = MaterialTheme.typography.titleSmall,
                            color = speakerBadgeColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        QuickSaveCloudDialog(
            story = story,
            saves = saves.filter { it.storyId == story.id },
            sceneTitle = scene.title,
            onSave = { label ->
                onSaveSlot(label)
                showSaveDialog = false
            },
            onLoad = { slot ->
                onLoadSave(slot)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false }
        )
    }

    if (showLogDialog) {
        SceneHistoryDialog(
            story = story,
            visitedIds = playback.visitedSceneIds,
            onDismiss = { showLogDialog = false }
        )
    }

    if (showInventoryDialog) {
        PlayerInventoryDialog(
            story = story,
            collectedItemIds = playback.collectedItemIds,
            mediaStore = mediaStore,
            onDismiss = { showInventoryDialog = false }
        )
    }
}

@Composable
private fun PlayerInventoryDialog(
    story: StoryProject,
    collectedItemIds: Set<String>,
    mediaStore: MediaStoreManager,
    onDismiss: () -> Unit
) {
    val owned = remember(story.items, collectedItemIds) {
        story.items.filter { it.id in collectedItemIds }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Вещи (${owned.size})", style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            if (owned.isEmpty()) {
                Text(
                    text = "Инвентарь пока пуст. Находите предметы по ходу истории!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(owned, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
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
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (item.imageKey.isNotBlank()) {
                                        StoryImage(
                                            assetKey = item.imageKey,
                                            kind = AssetKind.ITEM,
                                            mediaStore = mediaStore,
                                            contentDescription = item.name,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        text = "\$${item.effectiveVarName()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (item.description.isNotBlank()) {
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun QuickSaveCloudDialog(
    story: StoryProject,
    saves: List<CloudSaveSlot>,
    sceneTitle: String,
    onSave: (String) -> Unit,
    onLoad: (CloudSaveSlot) -> Unit,
    onDismiss: () -> Unit
) {
    var slotLabel by remember { mutableStateOf("Слот: ${sceneTitle.take(24)}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Облачные сохранения", style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = slotLabel,
                    onValueChange = { slotLabel = it.take(80) },
                    label = { Text("Название слота") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSave(slotLabel) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_cloud_save_button")
                ) {
                    Text("Сохранить текущую сцену")
                }
                if (saves.isNotEmpty()) {
                    Text(
                        text = "Загрузить слот:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        modifier = Modifier.height(160.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(saves, key = { it.id }) { slot ->
                            val matchedScene = story.scenes.firstOrNull { it.id == slot.sceneId }
                            val fullTitle = matchedScene?.title?.ifBlank { slot.sceneTitle } ?: slot.sceneTitle
                            val sceneNumber = matchedScene?.sceneNumber ?: 0
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLoad(slot) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = slot.slotLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (slot.autoSave) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (sceneNumber > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = "#$sceneNumber",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = fullTitle.ifBlank { "Без названия" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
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
private fun SceneHistoryDialog(
    story: StoryProject,
    visitedIds: List<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Журнал сюжета", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.height(280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visitedIds.reversed()) { id ->
                    val sc = story.scenes.firstOrNull { it.id == id } ?: return@items
                    val sp = story.characters.firstOrNull { it.id == sc.speakerId }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = sp?.name ?: "Автор",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sp != null) parseHexColor(sp.accentColorHex) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = sc.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Понятно") }
        }
    )
}

@Composable
private fun ZeroMenuOverlay(
    story: StoryProject,
    mediaStore: MediaStoreManager,
    titleFont: FontFamily?,
    descFont: FontFamily?,
    itemsFont: FontFamily?,
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
    onHelp: () -> Unit,
    onAuthors: () -> Unit,
    onClose: () -> Unit
) {
    val cfg = story.zeroScenes
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0B1A))
    ) {
        // Main menu keeps a crisp (non-blurred) cover image; blur applies only to Help/Authors sub-pages.
        StoryImage(
            assetKey = story.coverKey,
            kind = AssetKind.BACKGROUND,
            mediaStore = mediaStore,
            contentDescription = story.title,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to if (cfg.bgStyle == ZeroBgStyle.DARK) Color(0xCC0E0B1A) else Color(0x780E0B1A),
                        0.45f to if (cfg.bgStyle == ZeroBgStyle.DARK) Color(0xDC0E0B1A) else Color(0xA80E0B1A),
                        1f to if (cfg.bgStyle == ZeroBgStyle.DARK) Color(0xFA0E0B1A) else Color(0xDC0E0B1A)
                    )
                )
        )

        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Закрыть",
                tint = Color.White
            )
        }

        val menuContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (cfg.showFrames) 22.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.headlineLarge.let {
                        if (titleFont != null) it.copy(fontFamily = titleFont) else it
                    },
                    color = Color.White,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                if (story.synopsis.isNotBlank()) {
                    Text(
                        text = story.synopsis,
                        style = MaterialTheme.typography.bodyMedium.let {
                            if (descFont != null) it.copy(fontFamily = descFont) else it
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                Spacer(Modifier.height(8.dp))
                val itemLabelStyle = MaterialTheme.typography.titleSmall.let {
                    if (itemsFont != null) it.copy(fontFamily = itemsFont) else it
                }
                if (cfg.newGameEnabled) {
                    Button(
                        onClick = onNewGame,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("zero_menu_new_game")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Новая игра", style = itemLabelStyle, fontWeight = FontWeight.Bold)
                    }
                }
                if (cfg.continueEnabled) {
                    OutlinedButton(
                        onClick = onContinue,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("zero_menu_continue")
                    ) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Продолжить", style = itemLabelStyle)
                    }
                }
                if (cfg.helpEnabled) {
                    OutlinedButton(
                        onClick = onHelp,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("zero_menu_help")
                    ) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(cfg.helpTitle.ifBlank { "Страница 1" }, style = itemLabelStyle)
                    }
                }
                if (cfg.authorsEnabled) {
                    OutlinedButton(
                        onClick = onAuthors,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("zero_menu_authors")
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(cfg.authorsTitle.ifBlank { "Страница 2" }, style = itemLabelStyle)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
        ) {
            if (cfg.showFrames) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    menuContent()
                }
            } else {
                menuContent()
            }
        }
    }
}

@Composable
private fun ZeroInfoSubScene(
    story: StoryProject,
    mediaStore: MediaStoreManager,
    title: String,
    body: String,
    bodySpans: List<RichTextSpan>,
    titleFont: FontFamily?,
    bodyFont: FontFamily?,
    buttonFont: FontFamily?,
    onBack: () -> Unit
) {
    val cfg = story.zeroScenes
    val useBlurredBg = cfg.bgStyle == ZeroBgStyle.BLURRED_MENU
    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.tertiary
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val annotatedBody = remember(body, bodySpans, story.stats, story.items, linkColor) {
        val raw = body.ifBlank { "Текст пока не добавлен." }
        val initNums = story.stats.filter { it.statType == StatType.NUMBER }.associate { it.id to it.initialValue }
        val initTexts = story.stats
            .filter { it.statType != StatType.NUMBER }
            .associate {
                it.id to if (it.statType == StatType.BOOLEAN) {
                    formatBooleanStatValue(parseBooleanStatValue(it.initialTextValue))
                } else {
                    it.initialTextValue
                }
            }
        val (interpolated, spans) = interpolateTextWithSpans(
            rawText = raw,
            spans = if (body.isBlank()) emptyList() else bodySpans,
            stats = story.stats,
            numericValues = initNums,
            textValues = initTexts,
            items = story.items
        )
        val parsed = parseHyperlinksForDisplay(interpolated, spans)
        buildRichAnnotatedString(
            text = parsed.plainText,
            spans = parsed.spans,
            links = parsed.links,
            linkColor = linkColor
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (useBlurredBg) {
            StoryImage(
                assetKey = story.coverKey,
                kind = AssetKind.BACKGROUND,
                mediaStore = mediaStore,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(22.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xC80E0B1A))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.let {
                    if (titleFont != null) it.copy(fontFamily = titleFont) else it
                },
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(16.dp))
            val bodyStyle = MaterialTheme.typography.bodyLarge.let {
                if (bodyFont != null) it.copy(fontFamily = bodyFont) else it
            }
            val bodyTextNode: @Composable (Color) -> Unit = { textColor ->
                Text(
                    text = annotatedBody,
                    style = bodyStyle,
                    color = textColor,
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(annotatedBody) {
                            detectTapGestures { pos ->
                                val layout = textLayoutResult ?: return@detectTapGestures
                                val offset = layout.getOffsetForPosition(pos)
                                val link = annotatedBody.getStringAnnotations("URL", offset, offset).firstOrNull()
                                if (link != null) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.item)))
                                    }
                                }
                            }
                        }
                )
            }
            if (cfg.showFrames) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (useBlurredBg) 0.78f else 1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        bodyTextNode(MaterialTheme.colorScheme.onSurface)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    bodyTextNode(if (useBlurredBg) Color.White else MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onBack,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("zero_subscene_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Назад",
                    style = MaterialTheme.typography.titleSmall.let {
                        if (buttonFont != null) it.copy(fontFamily = buttonFont) else it
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
