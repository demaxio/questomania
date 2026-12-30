package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.MediaStoreManager
import com.example.model.CharacterPosition
import com.example.model.CloudSaveSlot
import com.example.model.DialogueChoice
import com.example.model.StoryProject
import com.example.ui.components.AnimatedCharacterSprite
import com.example.ui.components.AnimatedStageBackground
import com.example.ui.components.parseHexColor
import com.example.ui.viewmodel.PlaybackState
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
    onToggleMute: () -> Unit,
    onSaveSlot: (String) -> Unit,
    onLoadSave: (CloudSaveSlot) -> Unit,
    onRestart: () -> Unit,
    onEditCurrentScene: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val scene = story.scenes.firstOrNull { it.id == playback.currentSceneId }
        ?: story.scenes.firstOrNull()
        ?: return

    val bgAssetKey = story.backgrounds.firstOrNull { it.id == scene.backgroundId }?.assetKey
        ?: story.coverKey

    val speaker = story.characters.firstOrNull { it.id == scene.speakerId }
    val showSpeakerBadge = story.hudConfig.showCharacterNames && speaker != null

    // Typewriter animation
    var revealedChars by remember(scene.id) { mutableIntStateOf(0) }
    val fullText = scene.text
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
    val visibleText = fullText.take(revealedChars)

    var showSaveDialog by remember { mutableStateOf(false) }
    var showLogDialog by remember { mutableStateOf(false) }
    var showHudQuick by remember { mutableStateOf(true) }

    val multipleOnStage = scene.charactersOnStage.size >= 2
    val anyExplicitActive = scene.charactersOnStage.any { it.activeSpeaker || (scene.speakerId.isNotBlank() && it.characterId == scene.speakerId) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (!isTypingComplete) {
                    revealedChars = fullText.length
                } else if (scene.choices.isEmpty() && scene.nextSceneId.isNotBlank()) {
                    onAdvanceNext()
                }
            }
    ) {
        // 1. Animated Background Layer
        AnimatedStageBackground(
            assetKey = bgAssetKey,
            sceneId = scene.id,
            animation = scene.backgroundAnim,
            mediaStore = mediaStore,
            modifier = Modifier.fillMaxSize()
        )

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

                AnimatedCharacterSprite(
                    assetKey = ch.portraitKey,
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
                            Text(
                                text = "$idx / ${story.scenes.size}",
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

            // Optional Health & Custom Stats Overlay (adaptive wrapping)
            AnimatedVisibility(
                visible = showHudQuick && (story.hudConfig.showStatsBar || story.hudConfig.showHealthBar) && story.stats.isNotEmpty(),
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
                        val isHealth = st.id.equals("health", ignoreCase = true) ||
                            st.name.contains("здоров", ignoreCase = true)
                        if (isHealth && !story.hudConfig.showHealthBar) return@forEach
                        if (!isHealth && !story.hudConfig.showStatsBar) return@forEach

                        val currentVal = playback.statValues[st.id] ?: st.initialValue
                        val color = parseHexColor(st.colorHex)
                        val fraction = if (st.maxValue > st.minValue) {
                            ((currentVal - st.minValue).toFloat() / (st.maxValue - st.minValue)).coerceIn(0f, 1f)
                        } else 0f

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
                            modifier = if (st.displayAsBar) Modifier.widthIn(min = 104.dp, max = 180.dp) else Modifier
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isHealth) {
                                            Icon(
                                                Icons.Rounded.Favorite,
                                                contentDescription = null,
                                                tint = color,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = st.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "$currentVal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                                if (st.displayAsBar) {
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
            // Branching Choices (shown once typing finishes or user tapped)
            if (isTypingComplete && scene.choices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    scene.choices.forEach { choice ->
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
                                    Text(
                                        text = choice.text,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (choice.badgeText.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = choice.badgeText,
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

            // Dialogue Box (with Speaker Name Plaque OR clean Author Narration)
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = story.hudConfig.dialogueBoxOpacity),
                    border = BorderStroke(
                        1.dp,
                        if (showSpeakerBadge) {
                            parseHexColor(speaker.accentColorHex).copy(alpha = 0.55f)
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
                        Text(
                            text = visibleText,
                            style = if (showSpeakerBadge) {
                                MaterialTheme.typography.bodyLarge
                            } else {
                                MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic)
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = scene.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            when {
                                !isTypingComplete -> {
                                    Text(
                                        text = "Нажмите, чтобы показать всё",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                scene.choices.isNotEmpty() -> {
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

                // Floating Speaker Name Plaque (omitted for author narration!)
                if (showSpeakerBadge) {
                    val badgeColor = parseHexColor(speaker.accentColorHex)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.5.dp, badgeColor),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = speaker.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        QuickSaveCloudDialog(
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
}

@Composable
private fun QuickSaveCloudDialog(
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
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLoad(slot) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = slot.slotLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (slot.autoSave) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = slot.sceneTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
