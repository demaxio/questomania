package com.example.data

import com.example.model.SceneNode
import com.example.model.SlideInputMode
import com.example.model.StatDef
import com.example.model.StatType
import com.example.model.StoryItem
import com.example.model.StoryProject
import kotlin.math.abs

/**
 * Normalizes unique positive scene numbers inside a story project.
 * Existing unique positive numbers are preserved; duplicates or <=0 are reassigned sequentially.
 */
fun ensureUniqueSceneNumbers(scenes: List<SceneNode>): List<SceneNode> {
    val used = mutableSetOf<Int>()
    var nextCandidate = 1
    return scenes.map { sc ->
        if (sc.sceneNumber > 0 && used.add(sc.sceneNumber)) {
            sc
        } else {
            while (nextCandidate in used) nextCandidate++
            used.add(nextCandidate)
            sc.copy(sceneNumber = nextCandidate++)
        }
    }
}

fun nextUniqueSceneNumber(scenes: List<SceneNode>): Int {
    val maxNum = scenes.maxOfOrNull { it.sceneNumber } ?: 0
    return (maxNum + 1).coerceAtLeast(1)
}

fun normalizeVarToken(raw: String): String =
    raw.trim().removePrefix("$").replace(Regex("[^a-zA-Z0-9_а-яА-ЯёЁ]"), "_")

/**
 * Checks whether [candidateVar] collides (case-insensitively) with any existing stat
 * or item variable inside [story]. Returns a human-readable Russian owner label or null.
 */
fun findDuplicateVarOwner(
    story: StoryProject,
    candidateVar: String,
    excludeStatId: String? = null,
    excludeItemId: String? = null
): String? {
    val norm = normalizeVarToken(candidateVar).lowercase()
    if (norm.isBlank()) return null
    story.stats.firstOrNull { st ->
        st.id != excludeStatId && normalizeVarToken(st.effectiveVarName()).lowercase() == norm
    }?.let { return "показатель «${it.name.ifBlank { it.effectiveVarName() }}»" }
    story.items.firstOrNull { item ->
        item.id != excludeItemId && normalizeVarToken(item.effectiveVarName()).lowercase() == norm
    }?.let { return "вещь «${it.name.ifBlank { it.effectiveVarName() }}»" }
    return null
}

/**
 * Replaces $varName and ${varName} tokens in text with live indicator or item values.
 */
fun interpolateVariables(
    rawText: String,
    stats: List<StatDef>,
    numericValues: Map<String, Int>,
    textValues: Map<String, String>,
    items: List<StoryItem> = emptyList()
): String {
    if (!rawText.contains('$') || (stats.isEmpty() && items.isEmpty())) return rawText
    var result = rawText
    val replacements = buildList {
        stats.forEach { st ->
            val token = st.effectiveVarName()
            val displayVal = when (st.statType) {
                StatType.TEXT -> textValues[st.id] ?: st.initialTextValue
                StatType.NUMBER -> (numericValues[st.id] ?: st.initialValue).toString()
                StatType.BOOLEAN -> com.example.model.formatBooleanStatValue(
                    com.example.model.parseBooleanStatValue(textValues[st.id] ?: st.initialTextValue)
                )
            }
            add(token to displayVal)
        }
        items.forEach { item ->
            val token = item.effectiveVarName()
            add(token to item.name)
        }
    }.sortedByDescending { it.first.length }

    replacements.forEach { (token, displayVal) ->
        result = result.replace("\${$token}", displayVal)
        result = result.replace(Regex("\\$${Regex.escape(token)}(?![a-zA-Z0-9_а-яА-ЯёЁ])"), Regex.escapeReplacement(displayVal))
    }
    return result
}

/**
 * Computes effective numeric & text values after entering each scene from the start,
 * then returns hints showing what value a given stat had in each direct predecessor scene
 * that transitions into [targetSceneId].
 */
data class PredecessorHint(
    val sceneNumber: Int,
    val sceneTitle: String,
    val valueText: String
)

fun computePredecessorStatHints(
    story: StoryProject,
    targetSceneId: String,
    stat: StatDef
): List<PredecessorHint> {
    val scenes = ensureUniqueSceneNumbers(story.scenes)
    val byId = scenes.associateBy { it.id }

    // Direct predecessors leading to targetSceneId (via nextSceneId, choices, or inputConfig)
    val predecessors = scenes.filter { sc ->
        sc.id != targetSceneId && (
            sc.nextSceneId == targetSceneId ||
                sc.choices.any { it.targetSceneId == targetSceneId } ||
                (sc.inputConfig.mode != SlideInputMode.NONE && (
                    sc.inputConfig.nextSceneId == targetSceneId ||
                        sc.inputConfig.onEqualSceneId == targetSceneId ||
                        sc.inputConfig.onGreaterSceneId == targetSceneId ||
                        sc.inputConfig.onLessSceneId == targetSceneId ||
                        sc.inputConfig.onOtherSceneId == targetSceneId
                    ))
            )
    }
    if (predecessors.isEmpty()) return emptyList()

    // Forward BFS propagation to estimate each scene's outgoing value for [stat]
    val outgoingValues = mutableMapOf<String, String>()
    val startId = story.startSceneId.takeIf { byId.containsKey(it) } ?: scenes.firstOrNull()?.id

    fun applySceneValue(prevValue: String, scene: SceneNode): String {
        val manual = scene.entryStatValues[stat.id]
        if (manual != null) return manual
        if (stat.statType == StatType.NUMBER) {
            val delta = scene.entryStatEffects[stat.id] ?: 0
            if (delta != 0) {
                val base = prevValue.toIntOrNull() ?: stat.initialValue
                return (base + delta).toString()
            }
        }
        return prevValue
    }

    fun applyChoiceValue(prevValue: String, scene: SceneNode, targetId: String): String {
        val matchingChoice = scene.choices.firstOrNull { it.targetSceneId == targetId } ?: return prevValue
        val manualChoice = matchingChoice.statSetValues[stat.id]
        if (manualChoice != null) return manualChoice
        if (stat.statType == StatType.NUMBER) {
            val delta = matchingChoice.statEffects[stat.id] ?: 0
            if (delta != 0) {
                val base = prevValue.toIntOrNull() ?: stat.initialValue
                return (base + delta).toString()
            }
        }
        return prevValue
    }

    if (startId != null) {
        val queue = ArrayDeque<String>()
        val startScene = byId[startId]
        if (startScene != null) {
            outgoingValues[startId] = applySceneValue(stat.defaultDisplayValue(), startScene)
            queue.add(startId)
        }
        var guard = 0
        while (queue.isNotEmpty() && guard < 400) {
            guard++
            val curId = queue.removeFirst()
            val curScene = byId[curId] ?: continue
            val curOut = outgoingValues[curId] ?: stat.defaultDisplayValue()

            val nextTargets = buildList {
                if (curScene.choices.isNotEmpty()) addAll(curScene.choices.map { it.targetSceneId })
                else if (curScene.nextSceneId.isNotBlank()) add(curScene.nextSceneId)
            }
            nextTargets.forEach { tid ->
                val targetSc = byId[tid] ?: return@forEach
                if (!outgoingValues.containsKey(tid)) {
                    val afterChoice = applyChoiceValue(curOut, curScene, tid)
                    outgoingValues[tid] = applySceneValue(afterChoice, targetSc)
                    queue.add(tid)
                }
            }
        }
    }

    return predecessors.sortedBy { it.sceneNumber }.map { pred ->
        val predBase = outgoingValues[pred.id]
            ?: pred.entryStatValues[stat.id]
            ?: stat.defaultDisplayValue()
        val withEdge = applyChoiceValue(predBase, pred, targetSceneId)
        PredecessorHint(
            sceneNumber = pred.sceneNumber,
            sceneTitle = pred.title,
            valueText = withEdge.ifBlank { "—" }
        )
    }
}

/**
 * Formats a detected pixel dimension into a friendly aspect ratio label & mobile recommendation.
 */
fun formatAspectRatioInfo(width: Int, height: Int): Pair<String, String> {
    if (width <= 0 || height <= 0) return "—" to "Рекомендуем вертикальный формат 9:16 (1080×1920)"
    val ratio = width.toFloat() / height.toFloat()
    val label = when {
        abs(ratio - 1f) < 0.08f -> "1:1"
        abs(ratio - 9f / 16f) < 0.1f -> "9:16"
        abs(ratio - 16f / 9f) < 0.12f -> "16:9"
        abs(ratio - 2f / 3f) < 0.08f -> "2:3"
        abs(ratio - 3f / 2f) < 0.1f -> "3:2"
        abs(ratio - 3f / 4f) < 0.08f -> "3:4"
        abs(ratio - 4f / 3f) < 0.1f -> "4:3"
        else -> String.format("%.2f:1", ratio)
    }
    val tip = when {
        ratio < 0.72f -> "Отлично подходит для экрана телефона ($label)"
        ratio in 0.72f..1.1f -> "Квадрат / планшет ($label). Для фонов на весь экран лучше 9:16"
        else -> "Горизонтальный ($label) — на телефоне обрежется по бокам. Рекомендуем 9:16"
    }
    return "${width}×${height} • $label" to tip
}

fun matchesSceneQuery(scene: SceneNode, rawQuery: String): Boolean {
    val q = rawQuery.trim().lowercase()
    if (q.isBlank()) return true
    val numOnly = q.removePrefix("#")
    if (numOnly.isNotBlank() && numOnly.all { it.isDigit() }) {
        if (scene.sceneNumber.toString() == numOnly || scene.sceneNumber.toString().contains(numOnly)) {
            return true
        }
    }
    return scene.title.lowercase().contains(q) ||
        scene.text.lowercase().contains(q) ||
        "#${scene.sceneNumber}".contains(q)
}
