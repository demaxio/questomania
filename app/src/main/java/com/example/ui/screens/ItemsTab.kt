package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.findDuplicateVarOwner
import com.example.data.normalizeVarToken
import com.example.model.AssetKind
import com.example.model.CharacterFitMode
import com.example.model.StoryItem
import com.example.model.StoryProject
import com.example.ui.components.CharacterSpriteImage
import com.example.ui.components.StoryImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemsTab(
    story: StoryProject,
    mediaStore: MediaStoreManager,
    onUpsertItem: (StoryItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onAddItemFromUri: (android.net.Uri) -> Unit,
    onOpenCropEditor: (StoryItem) -> Unit,
    onFindUsage: (String) -> Unit = {}
) {
    var editingItem by remember { mutableStateOf<StoryItem?>(null) }

    val quickExplorer = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAddItemFromUri(uri)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Вещи — отдельные изображения с названием и переменной (\$имя). Их можно показывать на слайде, вставлять в текст и использовать в проверках. Имя переменной должно быть уникальным среди всех показателей и вещей.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        var idx = story.items.size + 1
                        var candidate = "item_$idx"
                        while (findDuplicateVarOwner(story, candidate) != null) {
                            idx++
                            candidate = "item_$idx"
                        }
                        editingItem = StoryItem(
                            id = "item_${System.currentTimeMillis() % 1000000}",
                            name = "",
                            varName = candidate
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_item_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Новая вещь", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { quickExplorer.launch(arrayOf("image/*")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("item_quick_explorer_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Проводник", maxLines = 1)
                }
            }
        }

        if (story.items.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Вещей пока нет",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Нажмите «Новая вещь» или загрузите изображение через проводник.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(story.items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingItem = item }
                        .testTag("item_card_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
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
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "\$${item.effectiveVarName()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = item.fitMode.labelRu,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onFindUsage(item.effectiveVarName()) }) {
                                    Icon(
                                        Icons.Rounded.Search,
                                        contentDescription = "Где используется",
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                IconButton(onClick = { editingItem = item }) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Редактировать вещь",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteItem(item.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Удалить вещь",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { draft ->
        ItemEditDialog(
            story = story,
            draft = draft,
            isNew = story.items.none { it.id == draft.id },
            mediaStore = mediaStore,
            onOpenCropEditor = { current ->
                editingItem = null
                onOpenCropEditor(current)
            },
            onSave = { saved ->
                onUpsertItem(saved)
                editingItem = null
            },
            onDismiss = { editingItem = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemEditDialog(
    story: StoryProject,
    draft: StoryItem,
    isNew: Boolean,
    mediaStore: MediaStoreManager,
    onOpenCropEditor: (StoryItem) -> Unit,
    onSave: (StoryItem) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember(draft.id) { mutableStateOf(draft.name) }
    var description by remember(draft.id) { mutableStateOf(draft.description) }
    var varName by remember(draft.id) { mutableStateOf(draft.varName) }
    var imageKey by remember(draft.id) { mutableStateOf(draft.imageKey) }
    var fitMode by remember(draft.id) { mutableStateOf(draft.fitMode) }
    var fadeBottom by remember(draft.id) { mutableStateOf(draft.fadeBottom) }
    var importError by remember(draft.id) { mutableStateOf<String?>(null) }

    val handleUri: (android.net.Uri) -> Unit = { uri ->
        scope.launch {
            runCatching {
                mediaStore.importMediaFromUri(uri, AssetKind.ITEM)
            }.onSuccess { (label, key) ->
                imageKey = key
                if (name.isBlank()) name = label.take(60)
                importError = null
            }.onFailure { err ->
                importError = err.localizedMessage ?: "Не удалось загрузить файл"
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) handleUri(uri) }

    val explorerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) handleUri(uri) }

    val sanitizedVar = normalizeVarToken(varName)
    val effectiveVar = sanitizedVar.ifBlank {
        normalizeVarToken(name).ifBlank { "item" }
    }
    val duplicateOwner = remember(story.stats, story.items, effectiveVar, draft.id) {
        findDuplicateVarOwner(story, effectiveVar, excludeItemId = draft.id)
    }

    val previewItem = draft.copy(
        name = name.trim().ifBlank { "Вещь" },
        description = description.trim().take(280),
        varName = effectiveVar,
        imageKey = imageKey,
        fitMode = fitMode,
        fadeBottom = fadeBottom
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = if (isNew) "Новая вещь" else "Редактировать вещь",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageKey.isNotBlank()) {
                        CharacterSpriteImage(
                            imageItem = previewItem.toCharacterImageItem(),
                            characterName = previewItem.name,
                            mediaStore = mediaStore,
                            assetKind = AssetKind.ITEM,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Изображение не выбрано",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Галерея", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { explorerPicker.launch(arrayOf("image/*")) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Проводник", maxLines = 1)
                    }
                }

                if (imageKey.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            onSave(previewItem)
                            onOpenCropEditor(previewItem)
                        },
                        enabled = name.isNotBlank() && duplicateOwner == null,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Обрезка и отражение")
                    }
                }

                if (importError != null) {
                    Text(
                        text = importError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Название вещи (напр. Старый ключ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(280) },
                    label = { Text("Краткое описание для инвентаря") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_description_input")
                )
                OutlinedTextField(
                    value = varName,
                    onValueChange = { varName = it.take(28) },
                    label = { Text("Переменная (без \$, напр. old_key)") },
                    isError = duplicateOwner != null,
                    supportingText = {
                        if (duplicateOwner != null) {
                            Text(
                                text = "Имя \$$effectiveVar уже занято: $duplicateOwner",
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text("В тексте используйте: \$$effectiveVar")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Показ на сцене:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CharacterFitMode.entries.forEach { mode ->
                        FilterChip(
                            selected = fitMode == mode,
                            onClick = { fitMode = mode },
                            label = { Text(mode.labelRu) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Плавное затухание низа",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = fadeBottom, onCheckedChange = { fadeBottom = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(previewItem) },
                enabled = name.isNotBlank() && duplicateOwner == null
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
