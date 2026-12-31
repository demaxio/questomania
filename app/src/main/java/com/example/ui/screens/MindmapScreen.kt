package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.matchesSceneQuery
import com.example.model.SceneNode
import com.example.model.SlideInputMode
import com.example.model.StoryProject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val NODE_WIDTH_DP = 224f
private const val NODE_HEIGHT_DP = 148f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MindmapScreen(
    story: StoryProject,
    onOpenSceneEditor: (String) -> Unit,
    onPreviewFromScene: (String) -> Unit,
    onAddScene: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val density = LocalDensity.current
    val nodeWidthPx = with(density) { NODE_WIDTH_DP.dp.toPx() }
    val nodeHeightPx = with(density) { NODE_HEIGHT_DP.dp.toPx() }

    // Locked by default so user can freely pan/zoom without accidentally dragging or opening scenes!
    var isLocked by remember { mutableStateOf(true) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var panOffset by remember { mutableStateOf(Offset(40f, 160f)) }
    var zoom by remember { mutableFloatStateOf(0.84f) }

    val positions = remember(story.id) { mutableStateMapOf<String, Offset>() }

    val matchedIds = remember(story.scenes, searchQuery) {
        if (searchQuery.isBlank()) emptySet()
        else story.scenes.filter { matchesSceneQuery(it, searchQuery) }.map { it.id }.toSet()
    }

    fun focusOnScene(sceneId: String) {
        val pos = positions[sceneId] ?: return
        val targetZoom = zoom.coerceAtLeast(0.85f)
        zoom = targetZoom
        panOffset = Offset(
            x = 120f - pos.x * targetZoom,
            y = 320f - pos.y * targetZoom
        )
    }

    fun autoLayout() {
        positions.clear()
        val computed = computeBfsLayout(story, nodeWidthPx, nodeHeightPx)
        positions.putAll(computed)
    }

    LaunchedEffect(story.id, story.scenes.map { it.id }) {
        if (positions.isEmpty()) {
            autoLayout()
        } else {
            val fresh = computeBfsLayout(story, nodeWidthPx, nodeHeightPx)
            story.scenes.forEach { sc ->
                if (!positions.containsKey(sc.id)) {
                    positions[sc.id] = fresh[sc.id] ?: Offset(0f, 0f)
                }
            }
        }
    }

    val amberLine = MaterialTheme.colorScheme.primary
    val tealLine = MaterialTheme.colorScheme.tertiary
    val coralLine = MaterialTheme.colorScheme.secondary
    val gridDot = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Always allows smooth panning & pinch-to-zoom with fingers across the entire field!
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val newZoom = (zoom * gestureZoom).coerceIn(0.4f, 1.8f)
                    zoom = newZoom
                    panOffset += pan
                }
            }
    ) {
        // Subtle dot-grid background for spatial depth
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = (44.dp.toPx() * zoom).coerceAtLeast(18f)
            val startX = ((panOffset.x % step) + step) % step
            val startY = ((panOffset.y % step) + step) % step
            var x = startX
            while (x < size.width) {
                var y = startY
                while (y < size.height) {
                    drawCircle(color = gridDot, radius = 2.2f, center = Offset(x, y))
                    y += step
                }
                x += step
            }
        }

        // World Transform Container (Edges + Nodes)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = panOffset.x
                    translationY = panOffset.y
                    scaleX = zoom
                    scaleY = zoom
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                }
        ) {
            // Edges Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                story.scenes.forEach { scene ->
                    val fromPos = positions[scene.id] ?: return@forEach
                    val start = Offset(fromPos.x + nodeWidthPx, fromPos.y + nodeHeightPx * 0.5f)

                    val cfg = scene.inputConfig
                    val inputTargets = buildList {
                        when (cfg.mode) {
                            SlideInputMode.ASSIGN_VARIABLE -> if (cfg.nextSceneId.isNotBlank()) add(cfg.nextSceneId)
                            SlideInputMode.COMPARE_VARIABLE -> {
                                if (cfg.onEqualSceneId.isNotBlank()) add(cfg.onEqualSceneId)
                                if (cfg.onGreaterSceneId.isNotBlank()) add(cfg.onGreaterSceneId)
                                if (cfg.onLessSceneId.isNotBlank()) add(cfg.onLessSceneId)
                                if (cfg.onOtherSceneId.isNotBlank()) add(cfg.onOtherSceneId)
                            }
                            SlideInputMode.NONE -> Unit
                        }
                    }

                    if (scene.choices.isNotEmpty()) {
                        scene.choices.forEachIndexed { idx, choice ->
                            val toPos = positions[choice.targetSceneId] ?: return@forEachIndexed
                            val end = Offset(toPos.x, toPos.y + nodeHeightPx * 0.5f)
                            val edgeColor = if (idx % 2 == 0) tealLine else coralLine
                            drawBezierArrow(start, end, edgeColor)
                        }
                    }
                    if (inputTargets.isNotEmpty()) {
                        inputTargets.distinct().forEachIndexed { idx, tid ->
                            val toPos = positions[tid] ?: return@forEachIndexed
                            val end = Offset(toPos.x, toPos.y + nodeHeightPx * 0.5f)
                            drawBezierArrow(start, end, if (idx % 2 == 0) amberLine else tealLine)
                        }
                    } else if (scene.choices.isEmpty() && scene.nextSceneId.isNotBlank()) {
                        val toPos = positions[scene.nextSceneId] ?: return@forEach
                        val end = Offset(toPos.x, toPos.y + nodeHeightPx * 0.5f)
                        drawBezierArrow(start, end, amberLine)
                    }
                }
            }

            // Scene Nodes
            story.scenes.forEach { scene ->
                val nodePos = positions[scene.id] ?: Offset.Zero
                val isStart = story.startSceneId == scene.id
                val hasInputTarget = when (scene.inputConfig.mode) {
                    SlideInputMode.ASSIGN_VARIABLE -> scene.inputConfig.nextSceneId.isNotBlank()
                    SlideInputMode.COMPARE_VARIABLE ->
                        scene.inputConfig.onEqualSceneId.isNotBlank() ||
                            scene.inputConfig.onGreaterSceneId.isNotBlank() ||
                            scene.inputConfig.onLessSceneId.isNotBlank() ||
                            scene.inputConfig.onOtherSceneId.isNotBlank()
                    SlideInputMode.NONE -> false
                }
                val isEnding = scene.choices.isEmpty() && scene.nextSceneId.isBlank() && !hasInputTarget
                val speaker = story.characters.firstOrNull { it.id == scene.speakerId }
                val isMatched = searchQuery.isNotBlank() && scene.id in matchedIds
                val isDimmed = searchQuery.isNotBlank() && !isMatched

                MindmapSceneNode(
                    scene = scene,
                    speakerName = speaker?.name,
                    isStart = isStart,
                    isEnding = isEnding,
                    isLocked = isLocked,
                    isHighlighted = isMatched,
                    isDimmed = isDimmed,
                    onClick = { if (!isLocked) onOpenSceneEditor(scene.id) },
                    onPreviewClick = { if (!isLocked) onPreviewFromScene(scene.id) },
                    modifier = Modifier
                        .offset { IntOffset(nodePos.x.roundToInt(), nodePos.y.roundToInt()) }
                        .width(NODE_WIDTH_DP.dp)
                        .height(NODE_HEIGHT_DP.dp)
                        .then(
                            if (!isLocked) {
                                Modifier.pointerInput(scene.id, zoom) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val cur = positions[scene.id] ?: Offset.Zero
                                        positions[scene.id] = cur + (dragAmount / zoom)
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                )
            }
        }

        // Top Bar (Adaptive, full readable subtitle + search by #ID)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("mindmap_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Карта ветвлений",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isLocked) {
                                    "Заблокировано • двигайте поле пальцами"
                                } else {
                                    "Открыто • перетаскивайте или нажмите на сцену"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                maxLines = 2
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            },
                            modifier = Modifier.testTag("mindmap_search_toggle")
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Поиск сцены по номеру или названию"
                            )
                        }
                        FilledTonalIconButton(
                            onClick = { isLocked = !isLocked },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isLocked) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (isLocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("mindmap_lock_toggle")
                        ) {
                            Icon(
                                imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (isLocked) "Разблокировать редактирование карты" else "Заблокировать карту"
                            )
                        }
                    }
                }
                if (searchOpen) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Номер #ID или название сцены…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Очистить", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("mindmap_search_input")
                    )
                    if (searchQuery.isNotBlank()) {
                        val firstMatches = story.scenes.filter { it.id in matchedIds }.take(4)
                        if (firstMatches.isEmpty()) {
                            Text(
                                text = "Сцены не найдены",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        } else {
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                firstMatches.forEach { matched ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .clickable { focusOnScene(matched.id) }
                                            .padding(0.dp)
                                    ) {
                                        Text(
                                            text = "#${matched.sceneNumber} ${matched.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls Bar (Single compact horizontal row — no awkward wrapped "+")
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { isLocked = !isLocked },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        contentColor = if (isLocked) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("mindmap_lock_pill")
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isLocked) "Заблокировано" else "Открыто",
                        maxLines = 1,
                        fontWeight = FontWeight.Bold
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        panOffset = Offset(40f, 180f)
                        zoom = 0.84f
                    }
                ) {
                    Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Сбросить камеру")
                }
                FilledTonalIconButton(
                    onClick = {
                        autoLayout()
                        panOffset = Offset(40f, 180f)
                        zoom = 0.84f
                    }
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Авто-расстановка")
                }
                FilledTonalIconButton(
                    onClick = onAddScene,
                    modifier = Modifier.testTag("mindmap_add_scene_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Добавить сцену")
                }
            }
        }
    }
}

@Composable
private fun MindmapSceneNode(
    scene: SceneNode,
    speakerName: String?,
    isStart: Boolean,
    isEnding: Boolean,
    isLocked: Boolean,
    isHighlighted: Boolean,
    isDimmed: Boolean,
    onClick: () -> Unit,
    onPreviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isHighlighted -> MaterialTheme.colorScheme.primary
        isStart -> MaterialTheme.colorScheme.primary
        isEnding -> MaterialTheme.colorScheme.secondary
        scene.choices.isNotEmpty() -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDimmed) 0.42f else 0.97f),
        border = BorderStroke(if (isHighlighted || isStart || !isLocked) 2.2.dp else 1.3.dp, borderColor),
        shadowElevation = if (isHighlighted) 10.dp else if (isLocked) 2.dp else 6.dp,
        modifier = modifier
            .then(if (!isLocked) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("mindmap_node_${scene.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${scene.sceneNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    if (isStart) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            Icons.Rounded.Flag,
                            contentDescription = "Старт",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    } else if (scene.choices.isNotEmpty()) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.CallSplit,
                            contentDescription = "Ветвление",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (!isLocked) {
                    IconButton(
                        onClick = onPreviewClick,
                        modifier = Modifier.testTag("mindmap_preview_${scene.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Запуск",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = scene.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = when {
                    isEnding -> "Финал • ${speakerName ?: "Автор"}"
                    scene.inputConfig.mode == SlideInputMode.COMPARE_VARIABLE -> "Ввод (сравнение) • ${speakerName ?: "Автор"}"
                    scene.inputConfig.mode == SlideInputMode.ASSIGN_VARIABLE -> "Ввод в переменную • ${speakerName ?: "Автор"}"
                    scene.choices.isNotEmpty() -> "${scene.choices.size} выбора • ${speakerName ?: "Автор"}"
                    else -> speakerName ?: "Текст автора"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBezierArrow(
    start: Offset,
    end: Offset,
    color: Color
) {
    val dx = (end.x - start.x).coerceAtLeast(60f) * 0.48f
    val c1 = Offset(start.x + dx, start.y)
    val c2 = Offset(end.x - dx, end.y)
    val path = Path().apply {
        moveTo(start.x, start.y)
        cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
    }
    drawPath(
        path = path,
        color = color.copy(alpha = 0.95f),
        style = Stroke(width = 7f, cap = StrokeCap.Round)
    )
    // Prominent filled triangle arrowhead at end
    val angle = atan2(end.y - c2.y, end.x - c2.x)
    val arrowLen = 28f
    val wingSpread = 0.48f
    val p1 = Offset(
        end.x - arrowLen * cos(angle - wingSpread),
        end.y - arrowLen * sin(angle - wingSpread)
    )
    val p2 = Offset(
        end.x - arrowLen * cos(angle + wingSpread),
        end.y - arrowLen * sin(angle + wingSpread)
    )
    val head = Path().apply {
        moveTo(end.x, end.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        close()
    }
    drawPath(head, color = color)
}

private fun computeBfsLayout(
    story: StoryProject,
    nodeW: Float,
    nodeH: Float
): Map<String, Offset> {
    val scenesById = story.scenes.associateBy { it.id }
    val depths = mutableMapOf<String, Int>()
    val startId = story.startSceneId.takeIf { scenesById.containsKey(it) }
        ?: story.scenes.firstOrNull()?.id
        ?: return emptyMap()

    val queue = ArrayDeque<Pair<String, Int>>()
    queue.add(startId to 0)
    depths[startId] = 0

    while (queue.isNotEmpty()) {
        val (id, d) = queue.removeFirst()
        val sc = scenesById[id] ?: continue
        val targets = buildList {
            if (sc.choices.isNotEmpty()) addAll(sc.choices.map { it.targetSceneId })
            when (sc.inputConfig.mode) {
                SlideInputMode.ASSIGN_VARIABLE -> if (sc.inputConfig.nextSceneId.isNotBlank()) add(sc.inputConfig.nextSceneId)
                SlideInputMode.COMPARE_VARIABLE -> {
                    add(sc.inputConfig.onEqualSceneId)
                    add(sc.inputConfig.onGreaterSceneId)
                    add(sc.inputConfig.onLessSceneId)
                    add(sc.inputConfig.onOtherSceneId)
                }
                SlideInputMode.NONE -> Unit
            }
            if (isEmpty() && sc.nextSceneId.isNotBlank()) add(sc.nextSceneId)
        }
        targets.forEach { tid ->
            if (tid.isNotBlank() && scenesById.containsKey(tid) && !depths.containsKey(tid)) {
                depths[tid] = d + 1
                queue.add(tid to (d + 1))
            }
        }
    }

    val maxDepth = (depths.values.maxOrNull() ?: 0)
    story.scenes.forEach { sc ->
        if (!depths.containsKey(sc.id)) {
            depths[sc.id] = maxDepth + 1
        }
    }

    val columns = depths.entries.groupBy({ it.value }, { it.key })
    val hGap = nodeW + 140f
    val vGap = nodeH + 56f
    val out = mutableMapOf<String, Offset>()
    columns.entries.sortedBy { it.key }.forEach { (col, ids) ->
        val totalH = ids.size * vGap
        ids.forEachIndexed { row, id ->
            val x = col * hGap + 36f
            val y = row * vGap + (360f - totalH * 0.5f).coerceAtLeast(180f)
            out[id] = Offset(x, y)
        }
    }
    return out
}
