package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ValidationIssue
import com.example.data.ValidationSeverity
import com.example.data.findDuplicateVarOwner
import com.example.data.findVariableUsages
import com.example.data.normalizeVarToken
import com.example.model.StoryProject

@Composable
fun ProjectValidationDialog(
    issues: List<ValidationIssue>,
    onOpenScene: (String) -> Unit,
    onDismiss: () -> Unit,
    onProceedExport: (() -> Unit)? = null
) {
    val errorCount = issues.count { it.severity == ValidationSeverity.ERROR }
    val warnCount = issues.count { it.severity == ValidationSeverity.WARNING }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = when {
                        errorCount > 0 -> Icons.Rounded.ErrorOutline
                        warnCount > 0 -> Icons.Rounded.WarningAmber
                        else -> Icons.Rounded.CheckCircle
                    },
                    contentDescription = null,
                    tint = when {
                        errorCount > 0 -> MaterialTheme.colorScheme.error
                        warnCount > 0 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.tertiary
                    }
                )
                Text(
                    text = "Проверка проекта",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (issues.isEmpty()) {
                            "Всё чисто! Битых ссылок, тупиков и неиспользуемых переменных не найдено."
                        } else {
                            "Ошибок: $errorCount • Предупреждений: $warnCount\nНажмите на пункт, чтобы перейти к сцене."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (issues.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(issues) { issue ->
                            val isErr = issue.severity == ValidationSeverity.ERROR
                            val accent = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = issue.sceneId != null) {
                                        issue.sceneId?.let {
                                            onDismiss()
                                            onOpenScene(it)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isErr) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = issue.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = accent
                                        )
                                        Text(
                                            text = issue.detail,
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
            if (onProceedExport != null) {
                Button(
                    onClick = {
                        onDismiss()
                        onProceedExport()
                    },
                    modifier = Modifier.testTag("validation_proceed_export_button")
                ) {
                    Text(if (errorCount > 0) "Всё равно экспорт" else "Экспортировать")
                }
            } else {
                Button(onClick = onDismiss) { Text("Понятно") }
            }
        },
        dismissButton = if (onProceedExport != null) {
            { TextButton(onClick = onDismiss) { Text("Исправить") } }
        } else null
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariableUsageDialog(
    story: StoryProject,
    initialVarToken: String,
    onOpenScene: (String) -> Unit,
    onRenameVariable: (oldVar: String, newVar: String) -> Unit,
    onDismiss: () -> Unit
) {
    val allTokens = remember(story.stats, story.items) {
        buildList {
            story.stats.forEach { add(it.effectiveVarName() to "Показатель: ${it.name}") }
            story.items.forEach { add(it.effectiveVarName() to "Вещь: ${it.name}") }
        }.distinctBy { it.first.lowercase() }
    }
    var selectedVar by remember(initialVarToken) {
        mutableStateOf(
            normalizeVarToken(initialVarToken).ifBlank { allTokens.firstOrNull()?.first.orEmpty() }
        )
    }
    var newNameInput by remember(selectedVar) { mutableStateOf(selectedVar) }

    val usages = remember(story, selectedVar) {
        if (selectedVar.isBlank()) emptyList() else findVariableUsages(story, selectedVar)
    }
    val sanitizedNew = normalizeVarToken(newNameInput)
    val canRename = selectedVar.isNotBlank() &&
        sanitizedNew.isNotBlank() &&
        !sanitizedNew.equals(selectedVar, ignoreCase = true)
    val collision = remember(story, selectedVar, sanitizedNew) {
        if (!canRename) null
        else {
            val matchStat = story.stats.firstOrNull { it.effectiveVarName().equals(selectedVar, ignoreCase = true) }
            val matchItem = story.items.firstOrNull { it.effectiveVarName().equals(selectedVar, ignoreCase = true) }
            findDuplicateVarOwner(
                story = story,
                candidateVar = sanitizedNew,
                excludeStatId = matchStat?.id,
                excludeItemId = matchItem?.id
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Где используется \$$selectedVar", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (allTokens.isEmpty()) {
                    Text(
                        text = "В проекте пока нет показателей или вещей.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text("Выберите переменную:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allTokens.forEach { (tok, _) ->
                            FilterChip(
                                selected = selectedVar.equals(tok, ignoreCase = true),
                                onClick = { selectedVar = tok },
                                label = { Text("\$$tok") }
                            )
                        }
                    }

                    // Global rename block
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Безопасное переименование по всему проекту:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newNameInput,
                                    onValueChange = { newNameInput = it.take(28) },
                                    label = { Text("Новое имя") },
                                    prefix = { Text("$") },
                                    singleLine = true,
                                    isError = collision != null,
                                    supportingText = if (collision != null) {
                                        { Text("Занято: $collision") }
                                    } else null,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        onRenameVariable(selectedVar, sanitizedNew)
                                        selectedVar = sanitizedNew
                                    },
                                    enabled = canRename && collision == null,
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .testTag("rename_variable_button")
                                ) {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Заменить", maxLines = 1)
                                }
                            }
                        }
                    }

                    Text(
                        text = "Найдено упоминаний: ${usages.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (usages.isEmpty()) {
                        Text(
                            text = "Эта переменная нигде не используется.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(usages) { m ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = m.sceneId != null) {
                                            m.sceneId?.let {
                                                onDismiss()
                                                onOpenScene(it)
                                            }
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = m.locationLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (m.snippet.isNotBlank()) {
                                            Text(
                                                text = m.snippet,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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
