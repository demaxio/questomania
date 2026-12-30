package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MediaStoreManager
import com.example.model.AssetKind
import com.example.model.CropPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private enum class DragHandle { NONE, MOVE, TL, TR, BL, BR, LEFT, RIGHT, TOP, BOTTOM }

/**
 * Full-screen image crop & flip editor with interactive draggable frame,
 * free-mode edge/corner resizing, aspect ratio presets, horizontal & vertical flips,
 * and option to overwrite the same file or save as a new gallery image.
 */
@Composable
fun ImageCropEditorScreen(
    assetKey: String,
    imageName: String,
    kind: AssetKind,
    mediaStore: MediaStoreManager,
    onSaved: (newAssetKey: String, saveAsNew: Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    var bitmap by remember(assetKey) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(assetKey) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }

    var preset by remember { mutableStateOf(CropPreset.FREE) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }

    // Normalized crop rect relative to displayed image [0..1]
    var left by remember { mutableFloatStateOf(0.08f) }
    var top by remember { mutableFloatStateOf(0.08f) }
    var right by remember { mutableFloatStateOf(0.92f) }
    var bottom by remember { mutableFloatStateOf(0.92f) }

    LaunchedEffect(assetKey) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) { mediaStore.loadBitmap(assetKey, kind, maxDim = 1440) }
        bitmap = loaded
        isLoading = false
        if (loaded == null) errorText = "Не удалось открыть изображение"
    }

    fun applyAspectPreset(target: CropPreset, bmp: Bitmap?) {
        preset = target
        val targetRatio = target.ratio ?: return
        if (bmp == null || bmp.height == 0) return
        val imgRatio = bmp.width.toFloat() / bmp.height.toFloat()
        // Normalized width/height ratio inside [0..1] image coordinates
        val desiredNormRatio = targetRatio / imgRatio
        val maxW = 0.88f
        val maxH = 0.88f
        val (nw, nh) = if (desiredNormRatio >= 1f) {
            val w = maxW
            val h = (w / desiredNormRatio).coerceAtMost(maxH)
            (h * desiredNormRatio).coerceAtMost(maxW) to h
        } else {
            val h = maxH
            val w = (h * desiredNormRatio).coerceAtMost(maxW)
            w to (w / desiredNormRatio).coerceAtMost(maxH)
        }
        left = ((1f - nw) / 2f).coerceIn(0f, 0.9f)
        right = (left + nw).coerceIn(left + 0.08f, 1f)
        top = ((1f - nh) / 2f).coerceIn(0f, 0.9f)
        bottom = (top + nh).coerceIn(top + 0.08f, 1f)
    }

    fun performSave(saveAsNew: Boolean) {
        showSaveDialog = false
        isSaving = true
        errorText = null
        scope.launch {
            runCatching {
                mediaStore.cropAndFlipImage(
                    assetKey = assetKey,
                    kind = kind,
                    leftNorm = left,
                    topNorm = top,
                    rightNorm = right,
                    bottomNorm = bottom,
                    flipH = flipH,
                    flipV = flipV,
                    saveAsNew = saveAsNew
                )
            }.onSuccess { newKey ->
                isSaving = false
                onSaved(newKey, saveAsNew)
            }.onFailure { err ->
                isSaving = false
                errorText = err.localizedMessage ?: "Ошибка сохранения изображения"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF100C1C))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("crop_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Обрезка и отражение",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = imageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                IconButton(
                    onClick = {
                        flipH = false
                        flipV = false
                        left = 0.05f; top = 0.05f; right = 0.95f; bottom = 0.95f
                        preset = CropPreset.FREE
                    }
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Сбросить рамку")
                }
                Button(
                    onClick = { showSaveDialog = true },
                    enabled = bitmap != null && !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("crop_done_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Готово", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (errorText != null) {
            Text(
                text = errorText!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Interactive Image + Draggable Crop Frame Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            } else if (bmp != null) {
                val maxW = constraints.maxWidth.toFloat().coerceAtLeast(100f)
                val maxH = constraints.maxHeight.toFloat().coerceAtLeast(100f)
                val imgAspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                val boxAspect = maxW / maxH
                val (dispW, dispH) = if (imgAspect > boxAspect) {
                    maxW to (maxW / imgAspect)
                } else {
                    (maxH * imgAspect) to maxH
                }
                val dispWdp = with(androidx.compose.ui.platform.LocalDensity.current) { dispW.toDp() }
                val dispHdp = with(androidx.compose.ui.platform.LocalDensity.current) { dispH.toDp() }

                Box(
                    modifier = Modifier
                        .size(width = dispWdp, height = dispHdp)
                        .pointerInput(preset, bmp.width, bmp.height) {
                            var activeHandle = DragHandle.NONE
                            val hitRadius = 42.dp.toPx()
                            val minSpan = 0.12f

                            detectDragGestures(
                                onDragStart = { start ->
                                    val lx = left * size.width
                                    val rx = right * size.width
                                    val ty = top * size.height
                                    val by = bottom * size.height

                                    activeHandle = when {
                                        abs(start.x - lx) < hitRadius && abs(start.y - ty) < hitRadius -> DragHandle.TL
                                        abs(start.x - rx) < hitRadius && abs(start.y - ty) < hitRadius -> DragHandle.TR
                                        abs(start.x - lx) < hitRadius && abs(start.y - by) < hitRadius -> DragHandle.BL
                                        abs(start.x - rx) < hitRadius && abs(start.y - by) < hitRadius -> DragHandle.BR
                                        preset == CropPreset.FREE && abs(start.x - lx) < hitRadius && start.y in ty..by -> DragHandle.LEFT
                                        preset == CropPreset.FREE && abs(start.x - rx) < hitRadius && start.y in ty..by -> DragHandle.RIGHT
                                        preset == CropPreset.FREE && abs(start.y - ty) < hitRadius && start.x in lx..rx -> DragHandle.TOP
                                        preset == CropPreset.FREE && abs(start.y - by) < hitRadius && start.x in lx..rx -> DragHandle.BOTTOM
                                        start.x in lx..rx && start.y in ty..by -> DragHandle.MOVE
                                        else -> DragHandle.NONE
                                    }
                                },
                                onDragEnd = { activeHandle = DragHandle.NONE },
                                onDragCancel = { activeHandle = DragHandle.NONE },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val dx = drag.x / size.width.toFloat().coerceAtLeast(1f)
                                    val dy = drag.y / size.height.toFloat().coerceAtLeast(1f)
                                    val targetRatio = preset.ratio
                                    val imgRatio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)

                                    when (activeHandle) {
                                        DragHandle.MOVE -> {
                                            val w = right - left
                                            val h = bottom - top
                                            val nl = (left + dx).coerceIn(0f, 1f - w)
                                            val nt = (top + dy).coerceIn(0f, 1f - h)
                                            left = nl; right = nl + w
                                            top = nt; bottom = nt + h
                                        }
                                        DragHandle.LEFT -> left = (left + dx).coerceIn(0f, right - minSpan)
                                        DragHandle.RIGHT -> right = (right + dx).coerceIn(left + minSpan, 1f)
                                        DragHandle.TOP -> top = (top + dy).coerceIn(0f, bottom - minSpan)
                                        DragHandle.BOTTOM -> bottom = (bottom + dy).coerceIn(top + minSpan, 1f)
                                        DragHandle.TL -> {
                                            val nl = (left + dx).coerceIn(0f, right - minSpan)
                                            val nt = if (targetRatio != null) {
                                                val nw = right - nl
                                                val nh = nw * imgRatio / targetRatio
                                                (bottom - nh).coerceIn(0f, bottom - minSpan)
                                            } else (top + dy).coerceIn(0f, bottom - minSpan)
                                            left = nl; top = nt
                                        }
                                        DragHandle.TR -> {
                                            val nr = (right + dx).coerceIn(left + minSpan, 1f)
                                            val nt = if (targetRatio != null) {
                                                val nw = nr - left
                                                val nh = nw * imgRatio / targetRatio
                                                (bottom - nh).coerceIn(0f, bottom - minSpan)
                                            } else (top + dy).coerceIn(0f, bottom - minSpan)
                                            right = nr; top = nt
                                        }
                                        DragHandle.BL -> {
                                            val nl = (left + dx).coerceIn(0f, right - minSpan)
                                            val nb = if (targetRatio != null) {
                                                val nw = right - nl
                                                val nh = nw * imgRatio / targetRatio
                                                (top + nh).coerceIn(top + minSpan, 1f)
                                            } else (bottom + dy).coerceIn(top + minSpan, 1f)
                                            left = nl; bottom = nb
                                        }
                                        DragHandle.BR -> {
                                            val nr = (right + dx).coerceIn(left + minSpan, 1f)
                                            val nb = if (targetRatio != null) {
                                                val nw = nr - left
                                                val nh = nw * imgRatio / targetRatio
                                                (top + nh).coerceIn(top + minSpan, 1f)
                                            } else (bottom + dy).coerceIn(top + minSpan, 1f)
                                            right = nr; bottom = nb
                                        }
                                        DragHandle.NONE -> Unit
                                    }
                                }
                            )
                        }
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = imageName,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = if (flipH) -1f else 1f
                                scaleY = if (flipV) -1f else 1f
                            }
                    )

                    // Dimmed mask, grid, borders & corner L-handles
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val lx = left * size.width
                        val ty = top * size.height
                        val rx = right * size.width
                        val by = bottom * size.height
                        val mask = Color(0x99000000)

                        // Outside mask (4 strips)
                        drawRect(mask, Offset.Zero, Size(size.width, ty))
                        drawRect(mask, Offset(0f, by), Size(size.width, size.height - by))
                        drawRect(mask, Offset(0f, ty), Size(lx, by - ty))
                        drawRect(mask, Offset(rx, ty), Size(size.width - rx, by - ty))

                        // Rule-of-thirds grid lines
                        val w = rx - lx
                        val h = by - ty
                        for (i in 1..2) {
                            val gx = lx + w * (i / 3f)
                            val gy = ty + h * (i / 3f)
                            drawLine(Color.White.copy(alpha = 0.5f), Offset(gx, ty), Offset(gx, by), strokeWidth = 1.5f)
                            drawLine(Color.White.copy(alpha = 0.5f), Offset(lx, gy), Offset(rx, gy), strokeWidth = 1.5f)
                        }

                        // Main white crop border
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(lx, ty),
                            size = Size(w, h),
                            style = Stroke(width = 3.5f)
                        )

                        // Bold amber corner handles
                        val handleLen = 28.dp.toPx().coerceAtMost(minOf(w, h) * 0.35f)
                        val handleColor = Color(0xFFF4B860)
                        val strokeW = 7f
                        // Top-left
                        drawLine(handleColor, Offset(lx, ty), Offset(lx + handleLen, ty), strokeW, StrokeCap.Round)
                        drawLine(handleColor, Offset(lx, ty), Offset(lx, ty + handleLen), strokeW, StrokeCap.Round)
                        // Top-right
                        drawLine(handleColor, Offset(rx, ty), Offset(rx - handleLen, ty), strokeW, StrokeCap.Round)
                        drawLine(handleColor, Offset(rx, ty), Offset(rx, ty + handleLen), strokeW, StrokeCap.Round)
                        // Bottom-left
                        drawLine(handleColor, Offset(lx, by), Offset(lx + handleLen, by), strokeW, StrokeCap.Round)
                        drawLine(handleColor, Offset(lx, by), Offset(lx, by - handleLen), strokeW, StrokeCap.Round)
                        // Bottom-right
                        drawLine(handleColor, Offset(rx, by), Offset(rx - handleLen, by), strokeW, StrokeCap.Round)
                        drawLine(handleColor, Offset(rx, by), Offset(rx, by - handleLen), strokeW, StrokeCap.Round)
                    }
                }
            }
        }

        // Bottom Toolbar: Presets & Flip Actions
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (preset == CropPreset.FREE) {
                        "Свободный режим: тяните за углы или края рамки"
                    } else {
                        "Формат ${preset.labelRu}: тяните за углы или перемещайте рамку"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CropPreset.entries.forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = { applyAspectPreset(p, bitmap) },
                            label = { Text(p.labelRu, maxLines = 1) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { flipH = !flipH },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("crop_flip_h_button")
                    ) {
                        Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (flipH) "Гориз. ✓" else "По гориз.", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { flipV = !flipV },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("crop_flip_v_button")
                    ) {
                        Icon(
                            Icons.Rounded.Flip,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = 90f }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (flipV) "Верт. ✓" else "По верт.", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        val canOverwrite = assetKey.startsWith("local:")
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            icon = { Icon(Icons.Rounded.Crop, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Сохранить изменения?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    if (canOverwrite) {
                        "Вы можете заменить текущий файл изображения или сохранить обрезанную копию отдельным образом в галерее."
                    } else {
                        "Встроенный файл нельзя перезаписать — результат сохранится как новый образ в галерее."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { performSave(saveAsNew = true) },
                    modifier = Modifier.testTag("crop_save_new_button")
                ) {
                    Text("Сохранить отдельно")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canOverwrite) {
                        TextButton(
                            onClick = { performSave(saveAsNew = false) },
                            modifier = Modifier.testTag("crop_save_overwrite_button")
                        ) {
                            Text("В этот же файл")
                        }
                    }
                    TextButton(onClick = { showSaveDialog = false }) { Text("Отмена") }
                }
            }
        )
    }
}
