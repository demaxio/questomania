package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MediaStoreManager
import com.example.data.formatAspectRatioInfo
import com.example.model.AssetKind
import com.example.model.CharacterDef
import com.example.model.CharacterFitMode
import com.example.model.CharacterImageItem
import com.example.model.CropPreset
import com.example.ui.components.CharacterSpriteImage
import com.example.ui.components.parseHexColor
import kotlin.math.roundToInt

@Composable
fun CharacterGalleryScreen(
    character: CharacterDef,
    mediaStore: MediaStoreManager,
    onAddImageFromUri: (Uri) -> Unit,
    onUpdateCharacter: (CharacterDef) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var editingImage by remember { mutableStateOf<CharacterImageItem?>(null) }
    var croppingImage by remember { mutableStateOf<CharacterImageItem?>(null) }
    val gallery = character.effectiveGallery()
    val filtered = remember(gallery, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) gallery else gallery.filter { it.name.lowercase().contains(q) }
    }
    val accent = parseHexColor(character.accentColorHex)

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAddImageFromUri(uri)
    }
    val explorerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAddImageFromUri(uri)
    }

    croppingImage?.let { target ->
        ImageCropEditorScreen(
            assetKey = target.imageKey,
            imageName = target.name,
            kind = AssetKind.CHARACTER,
            mediaStore = mediaStore,
            onSaved = { newKey, saveAsNew ->
                val updatedList = if (saveAsNew) {
                    val copyItem = target.copy(
                        id = "img_${System.currentTimeMillis() % 1000000}",
                        name = "${target.name} (обрезка)".take(40),
                        imageKey = newKey
                    )
                    gallery + copyItem
                } else {
                    gallery.map { if (it.id == target.id) it.copy(imageKey = newKey) else it }
                }
                onUpdateCharacter(
                    character.copy(
                        portraitKey = updatedList.firstOrNull()?.imageKey ?: character.portraitKey,
                        images = updatedList
                    )
                )
                croppingImage = null
                editingImage = if (saveAsNew) null else target.copy(imageKey = newKey)
            },
            onBack = { croppingImage = null }
        )
        return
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
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Галерея: ${character.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "PNG с прозрачностью • вертикальный 2:3 или 3:4",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { explorerPicker.launch(arrayOf("image/*")) }
                ) {
                    Icon(
                        Icons.Rounded.FolderOpen,
                        contentDescription = "Открыть через проводник",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                ) {
                    Icon(
                        Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Добавить образ",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Рекомендуемый формат персонажей",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Используйте вытянутые вертикальные изображения 2:3 или 3:4 в формате PNG с прозрачным фоном (например, 720×1080). Для каждого образа можно выбрать показ целиком, обрезку и плавное исчезновение нижней границы.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Поиск образа…", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { explorerPicker.launch(arrayOf("image/*")) }
                    ) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = "Выбрать в проводнике",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Добавить", maxLines = 1)
                    }
                }
            }

            items(filtered, key = { it.id }) { img ->
                val dims = remember(img.imageKey) { mediaStore.getImageDimensions(img.imageKey, AssetKind.CHARACTER) }
                val ratioText = remember(dims) { dims?.let { formatAspectRatioInfo(it.first, it.second).first } }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingImage = img }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 72.dp, height = 96.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1B162C))
                        ) {
                            CharacterSpriteImage(
                                imageItem = img,
                                characterName = img.name,
                                mediaStore = mediaStore,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = img.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = buildString {
                                    append(img.fitMode.labelRu)
                                    if (img.fitMode == CharacterFitMode.CROP) append(" (${img.cropPreset.labelRu})")
                                    if (img.fadeBottom) append(" • Мягкий низ")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (ratioText != null) {
                                Text(
                                    text = ratioText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { editingImage = img }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Настроить образ", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (gallery.size > 1) {
                            IconButton(
                                onClick = {
                                    val nextList = gallery.filterNot { it.id == img.id }
                                    onUpdateCharacter(
                                        character.copy(
                                            portraitKey = nextList.firstOrNull()?.imageKey.orEmpty(),
                                            images = nextList
                                        )
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить образ", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    editingImage?.let { item ->
        CharacterImageSettingsDialog(
            initial = item,
            mediaStore = mediaStore,
            onOpenCropEditor = {
                croppingImage = item
            },
            onSave = { updated ->
                val nextList = gallery.map { if (it.id == updated.id) updated else it }
                onUpdateCharacter(
                    character.copy(
                        portraitKey = nextList.firstOrNull()?.imageKey ?: character.portraitKey,
                        images = nextList
                    )
                )
                editingImage = null
            },
            onDismiss = { editingImage = null }
        )
    }
}

@Composable
private fun CharacterImageSettingsDialog(
    initial: CharacterImageItem,
    mediaStore: MediaStoreManager,
    onOpenCropEditor: () -> Unit,
    onSave: (CharacterImageItem) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var fitMode by remember(initial.id) { mutableStateOf(initial.fitMode) }
    var preset by remember(initial.id) { mutableStateOf(initial.cropPreset) }
    var zoom by remember(initial.id) { mutableFloatStateOf(initial.cropZoom) }
    var offX by remember(initial.id) { mutableFloatStateOf(initial.cropOffsetX) }
    var offY by remember(initial.id) { mutableFloatStateOf(initial.cropOffsetY) }
    var fadeBottom by remember(initial.id) { mutableStateOf(initial.fadeBottom) }

    val previewItem = initial.copy(
        name = name,
        fitMode = fitMode,
        cropPreset = preset,
        cropZoom = zoom,
        cropOffsetX = offX,
        cropOffsetY = offY,
        fadeBottom = fadeBottom
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Настройка образа", style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(
                modifier = Modifier.height(420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF141026)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        CharacterSpriteImage(
                            imageItem = previewItem,
                            characterName = name,
                            mediaStore = mediaStore,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onOpenCropEditor,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Редактор обрезки и отражения")
                    }
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Название образа (напр. Улыбка)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Вариант показа:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CharacterFitMode.entries.forEach { mode ->
                            FilterChip(
                                selected = fitMode == mode,
                                onClick = { fitMode = mode },
                                label = { Text(mode.labelRu) }
                            )
                        }
                    }
                }
                if (fitMode == CharacterFitMode.CROP) {
                    item {
                        Text("Пропорции обрезки:", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CropPreset.entries.forEach { p ->
                                FilterChip(
                                    selected = preset == p,
                                    onClick = { preset = p },
                                    label = { Text(p.labelRu) }
                                )
                            }
                        }
                    }
                    item {
                        Text("Масштаб: ${(zoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 1f..2.6f)
                        Text("Сдвиг по горизонтали", style = MaterialTheme.typography.labelSmall)
                        Slider(value = offX, onValueChange = { offX = it }, valueRange = -1f..1f)
                        Text("Сдвиг по вертикали", style = MaterialTheme.typography.labelSmall)
                        Slider(value = offY, onValueChange = { offY = it }, valueRange = -1f..1f)
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Плавное исчезновение нижней границы",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = fadeBottom, onCheckedChange = { fadeBottom = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(previewItem.copy(name = name.trim().ifBlank { "Образ" })) }
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
