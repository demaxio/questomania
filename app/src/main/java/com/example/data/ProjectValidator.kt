package com.example.data

import com.example.model.ChoiceCondition
import com.example.model.ChoiceConditionType
import com.example.model.NO_BACKGROUND_ID
import com.example.model.SlideInputMode
import com.example.model.StatType
import com.example.model.StoryProject
import com.example.model.formatBooleanStatValue
import com.example.model.parseBooleanStatValue

enum class ValidationSeverity {
    ERROR,
    WARNING
}

data class ValidationIssue(
    val severity: ValidationSeverity,
    val title: String,
    val detail: String,
    val sceneId: String? = null
)

data class VariableUsageMatch(
    val sceneId: String? = null,
    val locationLabel: String,
    val snippet: String
)

/**
 * Evaluates whether a [DialogueChoice]'s condition allows it to be shown to the player.
 */
fun evaluateChoiceCondition(
    condition: ChoiceCondition,
    story: StoryProject,
    statValues: Map<String, Int>,
    statTextValues: Map<String, String>,
    collectedItemIds: Set<String>
): Boolean {
    if (!condition.isActive()) return true
    val targetRaw = condition.targetVar.trim().removePrefix("$")
    val matchedItem = story.items.firstOrNull {
        it.id == targetRaw || it.effectiveVarName().equals(targetRaw, ignoreCase = true)
    }
    val matchedStat = story.stats.firstOrNull {
        it.id == targetRaw || it.effectiveVarName().equals(targetRaw, ignoreCase = true)
    }

    return when (condition.type) {
        ChoiceConditionType.NONE -> true
        ChoiceConditionType.HAS_ITEM -> matchedItem != null && collectedItemIds.contains(matchedItem.id)
        ChoiceConditionType.NO_ITEM -> matchedItem == null || !collectedItemIds.contains(matchedItem.id)
        ChoiceConditionType.EQ,
        ChoiceConditionType.NEQ,
        ChoiceConditionType.GTE,
        ChoiceConditionType.LTE,
        ChoiceConditionType.GT,
        ChoiceConditionType.LT -> {
            val actualStr = when {
                matchedStat != null && matchedStat.statType == StatType.NUMBER ->
                    (statValues[matchedStat.id] ?: matchedStat.initialValue).toString()
                matchedStat != null && matchedStat.statType == StatType.BOOLEAN ->
                    formatBooleanStatValue(parseBooleanStatValue(statTextValues[matchedStat.id] ?: matchedStat.initialTextValue))
                matchedStat != null ->
                    statTextValues[matchedStat.id] ?: matchedStat.initialTextValue
                matchedItem != null ->
                    if (collectedItemIds.contains(matchedItem.id)) "1" else "0"
                else -> ""
            }.trim()
            val expectedStr = if (matchedStat?.statType == StatType.BOOLEAN) {
                formatBooleanStatValue(parseBooleanStatValue(condition.value))
            } else {
                condition.value.trim()
            }
            val actualNum = actualStr.toDoubleOrNull()
            val expectedNum = expectedStr.toDoubleOrNull()

            if (actualNum != null && expectedNum != null) {
                when (condition.type) {
                    ChoiceConditionType.EQ -> actualNum == expectedNum
                    ChoiceConditionType.NEQ -> actualNum != expectedNum
                    ChoiceConditionType.GTE -> actualNum >= expectedNum
                    ChoiceConditionType.LTE -> actualNum <= expectedNum
                    ChoiceConditionType.GT -> actualNum > expectedNum
                    ChoiceConditionType.LT -> actualNum < expectedNum
                    ChoiceConditionType.NONE,
                    ChoiceConditionType.HAS_ITEM,
                    ChoiceConditionType.NO_ITEM -> true
                }
            } else {
                when (condition.type) {
                    ChoiceConditionType.EQ -> actualStr.equals(expectedStr, ignoreCase = true)
                    ChoiceConditionType.NEQ -> !actualStr.equals(expectedStr, ignoreCase = true)
                    ChoiceConditionType.GTE -> actualStr.compareTo(expectedStr, ignoreCase = true) >= 0
                    ChoiceConditionType.LTE -> actualStr.compareTo(expectedStr, ignoreCase = true) <= 0
                    ChoiceConditionType.GT -> actualStr.compareTo(expectedStr, ignoreCase = true) > 0
                    ChoiceConditionType.LT -> actualStr.compareTo(expectedStr, ignoreCase = true) < 0
                    ChoiceConditionType.NONE,
                    ChoiceConditionType.HAS_ITEM,
                    ChoiceConditionType.NO_ITEM -> true
                }
            }
        }
    }
}

/**
 * Automated pre-export audit checking broken links, unreachable scenes, dead-ends, and unused variables.
 */
fun validateProject(story: StoryProject): List<ValidationIssue> {
    val issues = mutableListOf<ValidationIssue>()
    val scenes = story.scenes
    if (scenes.isEmpty()) {
        issues += ValidationIssue(
            severity = ValidationSeverity.ERROR,
            title = "В проекте нет ни одной сцены",
            detail = "Добавьте хотя бы одну сцену перед экспортом."
        )
        return issues
    }

    val sceneMap = scenes.associateBy { it.id }
    val bgIds = story.backgrounds.map { it.id }.toSet()
    val audioIds = story.audioTracks.map { it.id }.toSet()
    val charIds = story.characters.map { it.id }.toSet()
    val itemIds = story.items.map { it.id }.toSet()
    val statIds = story.stats.map { it.id }.toSet()
    val varTokens = (story.stats.map { normalizeVarToken(it.effectiveVarName()) } +
        story.items.map { normalizeVarToken(it.effectiveVarName()) }).filter { it.isNotBlank() }.toSet()

    val startId = story.startSceneId.takeIf { it in sceneMap }
    if (startId == null) {
        issues += ValidationIssue(
            severity = ValidationSeverity.ERROR,
            title = "Не задана стартовая сцена",
            detail = "Ссылка на стартовую сцену пуста или удалена. Выберите старт флажком в списке сцен."
        )
    }

    // BFS reachability from startSceneId
    val reachable = mutableSetOf<String>()
    val effectiveStart = startId ?: scenes.first().id
    val queue = ArrayDeque<String>()
    queue.add(effectiveStart)
    reachable.add(effectiveStart)
    while (queue.isNotEmpty()) {
        val curId = queue.removeFirst()
        val sc = sceneMap[curId] ?: continue
        val outgoing = buildList {
            if (sc.nextSceneId.isNotBlank()) add(sc.nextSceneId)
            sc.choices.forEach { if (it.targetSceneId.isNotBlank()) add(it.targetSceneId) }
            val cfg = sc.inputConfig
            if (cfg.mode == SlideInputMode.ASSIGN_VARIABLE && cfg.nextSceneId.isNotBlank()) {
                add(cfg.nextSceneId)
            } else if (cfg.mode == SlideInputMode.COMPARE_VARIABLE) {
                if (cfg.onEqualSceneId.isNotBlank()) add(cfg.onEqualSceneId)
                if (cfg.onGreaterSceneId.isNotBlank()) add(cfg.onGreaterSceneId)
                if (cfg.onLessSceneId.isNotBlank()) add(cfg.onLessSceneId)
                if (cfg.onOtherSceneId.isNotBlank()) add(cfg.onOtherSceneId)
            }
        }
        outgoing.forEach { next ->
            if (next in sceneMap && reachable.add(next)) {
                queue.add(next)
            }
        }
    }

    scenes.forEach { sc ->
        val label = "#${sc.sceneNumber} «${sc.title}»"

        // Unreachable check
        if (sc.id !in reachable) {
            issues += ValidationIssue(
                severity = ValidationSeverity.WARNING,
                title = "Недостижимая сцена $label",
                detail = "На эту сцену нет пути из стартовой сцены.",
                sceneId = sc.id
            )
        }

        // Broken next/choice/input links
        if (sc.nextSceneId.isNotBlank() && sc.nextSceneId !in sceneMap) {
            issues += ValidationIssue(
                severity = ValidationSeverity.ERROR,
                title = "Битый переход в $label",
                detail = "Следующая сцена не найдена (вероятно, удалена).",
                sceneId = sc.id
            )
        }
        sc.choices.forEach { ch ->
            if (ch.targetSceneId.isBlank() || ch.targetSceneId !in sceneMap) {
                issues += ValidationIssue(
                    severity = ValidationSeverity.ERROR,
                    title = "Битая кнопка выбора в $label",
                    detail = "Вариант «${ch.text.take(40)}» ведёт в несуществующую сцену.",
                    sceneId = sc.id
                )
            }
            if (ch.condition.isActive()) {
                val raw = ch.condition.targetVar.removePrefix("$")
                val norm = normalizeVarToken(raw)
                if (raw !in statIds && raw !in itemIds && norm !in varTokens) {
                    issues += ValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "Битое условие в $label",
                        detail = "Переменная/вещь «${ch.condition.targetVar}» в кнопке «${ch.text.take(30)}» не найдена.",
                        sceneId = sc.id
                    )
                }
            }
            (ch.grantItemIds + ch.removeItemIds).forEach { iid ->
                if (iid !in itemIds) {
                    issues += ValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "Битая вещь в выборе $label",
                        detail = "Вещь в выдаче/изъятии кнопки «${ch.text.take(30)}» была удалена.",
                        sceneId = sc.id
                    )
                }
            }
        }

        val cfg = sc.inputConfig
        if (cfg.mode == SlideInputMode.ASSIGN_VARIABLE || cfg.mode == SlideInputMode.COMPARE_VARIABLE) {
            val tgt = cfg.targetVarName.trim()
            val normTgt = normalizeVarToken(tgt)
            if (tgt.isBlank() || (tgt !in statIds && tgt !in itemIds && normTgt !in varTokens)) {
                issues += ValidationIssue(
                    severity = ValidationSeverity.ERROR,
                    title = "Нет переменной ввода в $label",
                    detail = "Поле ввода не привязано к существующей переменной.",
                    sceneId = sc.id
                )
            }
            val refs = if (cfg.mode == SlideInputMode.ASSIGN_VARIABLE) {
                listOf("После ввода" to cfg.nextSceneId)
            } else {
                listOf(
                    "Если ==" to cfg.onEqualSceneId,
                    "Если >" to cfg.onGreaterSceneId,
                    "Если <" to cfg.onLessSceneId,
                    "Иначе" to cfg.onOtherSceneId
                )
            }
            refs.forEach { (branchName, refId) ->
                if (refId.isNotBlank() && refId !in sceneMap) {
                    issues += ValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "Битая ветка ввода в $label",
                        detail = "Ветка «$branchName» ссылается на удалённую сцену.",
                        sceneId = sc.id
                    )
                }
            }
        }

        // Broken asset links
        if (sc.backgroundId.isNotBlank() && sc.backgroundId != NO_BACKGROUND_ID && sc.backgroundId !in bgIds) {
            issues += ValidationIssue(
                severity = ValidationSeverity.ERROR,
                title = "Отсутствует фон в $label",
                detail = "Выбранный фон был удалён из проекта.",
                sceneId = sc.id
            )
        }
        sc.extraTextBlocks.forEachIndexed { bIdx, blk ->
            if (blk.condition.isActive()) {
                val raw = blk.condition.targetVar.removePrefix("$")
                val norm = normalizeVarToken(raw)
                if (raw !in statIds && raw !in itemIds && norm !in varTokens) {
                    issues += ValidationIssue(
                        severity = ValidationSeverity.ERROR,
                        title = "Битое условие текстового блока в $label",
                        detail = "Блок #${bIdx + 2}: переменная/вещь «${blk.condition.targetVar}» не найдена.",
                        sceneId = sc.id
                    )
                }
            }
        }
        if (sc.musicId.isNotBlank() && sc.musicId !in audioIds) {
            issues += ValidationIssue(
                severity = ValidationSeverity.WARNING,
                title = "Отсутствует фоновая музыка в $label",
                detail = "Аудиофайл был удалён из проекта.",
                sceneId = sc.id
            )
        }
        if (sc.onceMusicId.isNotBlank() && sc.onceMusicId !in audioIds) {
            issues += ValidationIssue(
                severity = ValidationSeverity.WARNING,
                title = "Отсутствует разовая мелодия в $label",
                detail = "Аудиофайл был удалён из проекта.",
                sceneId = sc.id
            )
        }
        if (sc.speakerId.isNotBlank() && sc.speakerId !in charIds) {
            issues += ValidationIssue(
                severity = ValidationSeverity.WARNING,
                title = "Удалённый говорящий в $label",
                detail = "Персонаж-рассказчик больше не существует.",
                sceneId = sc.id
            )
        }
        sc.charactersOnStage.forEach { st ->
            if (st.characterId !in charIds) {
                issues += ValidationIssue(
                    severity = ValidationSeverity.WARNING,
                    title = "Удалённый герой в кадре $label",
                    detail = "На сцене указан удалённый персонаж.",
                    sceneId = sc.id
                )
            }
        }
        sc.itemsOnStage.forEach { si ->
            if (si.itemId !in itemIds) {
                issues += ValidationIssue(
                    severity = ValidationSeverity.WARNING,
                    title = "Удалённая вещь на слайде $label",
                    detail = "На сцене указана удалённая вещь.",
                    sceneId = sc.id
                )
            }
        }
        (sc.grantItemIds + sc.removeItemIds).forEach { iid ->
            if (iid !in itemIds) {
                issues += ValidationIssue(
                    severity = ValidationSeverity.WARNING,
                    title = "Удалённая вещь в выдаче $label",
                    detail = "В выдаче/изъятии сцены указана удалённая вещь.",
                    sceneId = sc.id
                )
            }
        }

        // Dead-end / dangling scenes check (no next, no choices, no input branches)
        val hasInputExit = when (cfg.mode) {
            SlideInputMode.NONE -> false
            SlideInputMode.ASSIGN_VARIABLE -> cfg.nextSceneId in sceneMap
            SlideInputMode.COMPARE_VARIABLE ->
                cfg.onEqualSceneId in sceneMap || cfg.onGreaterSceneId in sceneMap ||
                    cfg.onLessSceneId in sceneMap || cfg.onOtherSceneId in sceneMap
        }
        val hasAnyExit = sc.nextSceneId in sceneMap || sc.choices.any { it.targetSceneId in sceneMap } || hasInputExit
        if (!hasAnyExit && scenes.size > 1) {
            issues += ValidationIssue(
                severity = ValidationSeverity.WARNING,
                title = "Тупиковая сцена / финал: $label",
                detail = "Нет переходов дальше. Если это не задуманный финал — добавьте кнопку «Далее» или выборы.",
                sceneId = sc.id
            )
        }
    }

    // Unused stats & items
    story.stats.forEach { st ->
        val usages = findVariableUsages(story, st.effectiveVarName(), statId = st.id)
        if (usages.isEmpty()) {
            issues += ValidationIssue(
                severity = ValidationSeverity.WARNING,
                title = "Неиспользуемый показатель \$${st.effectiveVarName()}",
                detail = "Показатель «${st.name}» не встречается в тексте, выборах или условиях."
            )
        }
    }
    story.items.forEach { item ->
        val usages = findVariableUsages(story, item.effectiveVarName(), itemId = item.id)
        if (usages.isEmpty()) {
            issues += ValidationIssue(
                severity = ValidationSeverity.WARNING,
                title = "Неиспользуемая вещь \$${item.effectiveVarName()}",
                detail = "Вещь «${item.name}» не показана ни на одном слайде и не используется в условиях/тексте."
            )
        }
    }

    return issues
}

private fun containsVarToken(text: String, token: String): Boolean {
    if (text.isBlank() || token.isBlank() || !text.contains('$')) return false
    val rx = Regex("\\$(\\{${Regex.escape(token)}\\}|${Regex.escape(token)}(?![a-zA-Z0-9_а-яА-ЯёЁ]))", RegexOption.IGNORE_CASE)
    return rx.containsMatchIn(text)
}

/**
 * Finds all references to a variable (`$varName`), stat ID, or item ID across the entire project.
 */
fun findVariableUsages(
    story: StoryProject,
    varToken: String,
    statId: String? = null,
    itemId: String? = null
): List<VariableUsageMatch> {
    val cleanToken = normalizeVarToken(varToken)
    val resolvedStatId = statId ?: story.stats.firstOrNull {
        normalizeVarToken(it.effectiveVarName()).equals(cleanToken, ignoreCase = true)
    }?.id
    val resolvedItemId = itemId ?: story.items.firstOrNull {
        normalizeVarToken(it.effectiveVarName()).equals(cleanToken, ignoreCase = true)
    }?.id

    val matches = mutableListOf<VariableUsageMatch>()

    if (containsVarToken(story.zeroScenes.helpText, cleanToken)) {
        matches += VariableUsageMatch(null, "Нулевая страница 1", story.zeroScenes.helpText.take(80))
    }
    if (containsVarToken(story.zeroScenes.authorsText, cleanToken)) {
        matches += VariableUsageMatch(null, "Нулевая страница 2", story.zeroScenes.authorsText.take(80))
    }

    story.scenes.forEach { sc ->
        val scLabel = "#${sc.sceneNumber} ${sc.title}"
        if (containsVarToken(sc.text, cleanToken)) {
            matches += VariableUsageMatch(sc.id, "$scLabel • Текст", sc.text.take(90))
        }
        sc.extraTextBlocks.forEachIndexed { bIdx, blk ->
            if (containsVarToken(blk.text, cleanToken)) {
                matches += VariableUsageMatch(sc.id, "$scLabel • Текст. блок #${bIdx + 2}", blk.text.take(90))
            }
            if (blk.condition.isActive()) {
                val cNorm = normalizeVarToken(blk.condition.targetVar)
                if (cNorm.equals(cleanToken, ignoreCase = true) ||
                    (resolvedStatId != null && blk.condition.targetVar == resolvedStatId) ||
                    (resolvedItemId != null && blk.condition.targetVar == resolvedItemId)
                ) {
                    matches += VariableUsageMatch(
                        sc.id,
                        "$scLabel • Условие блока #${bIdx + 2}",
                        blk.condition.formatLabel(story)
                    )
                }
            }
        }
        if (resolvedStatId != null && sc.entryStatValues.containsKey(resolvedStatId)) {
            matches += VariableUsageMatch(
                sc.id,
                "$scLabel • Значение на входе",
                "= ${sc.entryStatValues[resolvedStatId]}"
            )
        }
        if (resolvedItemId != null) {
            if (sc.itemsOnStage.any { it.itemId == resolvedItemId }) {
                matches += VariableUsageMatch(sc.id, "$scLabel • Вещь на слайде", "Показывается на экране (и выдаётся)")
            }
            if (resolvedItemId in sc.grantItemIds) {
                matches += VariableUsageMatch(sc.id, "$scLabel • Выдача вещи", "Добавляется в инвентарь при входе")
            }
            if (resolvedItemId in sc.removeItemIds) {
                matches += VariableUsageMatch(sc.id, "$scLabel • Изъятие вещи", "Убирается из инвентаря при входе")
            }
        }
        val inp = sc.inputConfig
        if (inp.mode != SlideInputMode.NONE) {
            val inpTargetNorm = normalizeVarToken(inp.targetVarName)
            if (inpTargetNorm.equals(cleanToken, ignoreCase = true) ||
                (resolvedStatId != null && inp.targetVarName == resolvedStatId) ||
                (resolvedItemId != null && inp.targetVarName == resolvedItemId)
            ) {
                matches += VariableUsageMatch(sc.id, "$scLabel • Ввод (${inp.mode.labelRu})", inp.prompt.ifBlank { "Поле ввода" })
            }
        }
        sc.choices.forEach { ch ->
            if (containsVarToken(ch.text, cleanToken) || containsVarToken(ch.badgeText, cleanToken)) {
                matches += VariableUsageMatch(sc.id, "$scLabel • Текст выбора", ch.text.take(80))
            }
            if (ch.condition.isActive()) {
                val cNorm = normalizeVarToken(ch.condition.targetVar)
                if (cNorm.equals(cleanToken, ignoreCase = true) ||
                    (resolvedStatId != null && ch.condition.targetVar == resolvedStatId) ||
                    (resolvedItemId != null && ch.condition.targetVar == resolvedItemId)
                ) {
                    matches += VariableUsageMatch(sc.id, "$scLabel • Условие выбора", "${ch.text.take(36)}: ${ch.condition.formatLabel(story)}")
                }
            }
            if (resolvedItemId != null && (resolvedItemId in ch.grantItemIds || resolvedItemId in ch.removeItemIds)) {
                val action = if (resolvedItemId in ch.grantItemIds) "Выдаёт" else "Забирает"
                matches += VariableUsageMatch(sc.id, "$scLabel • Вещь в выборе", "$action при нажатии «${ch.text.take(36)}»")
            }
        }
    }
    return matches
}

private fun replaceVarTokenWithSpans(
    text: String,
    spans: List<com.example.model.RichTextSpan>,
    oldToken: String,
    newToken: String
): Pair<String, List<com.example.model.RichTextSpan>> {
    if (text.isBlank() || oldToken.isBlank() || newToken.isBlank() || !text.contains('$')) return text to spans
    var curText = text
    var curSpans = spans
    val patterns = listOf(
        Regex("\\$\\{${Regex.escape(oldToken)}\\}", RegexOption.IGNORE_CASE) to "\${$newToken}",
        Regex("\\$${Regex.escape(oldToken)}(?![a-zA-Z0-9_а-яА-ЯёЁ])", RegexOption.IGNORE_CASE) to "\$$newToken"
    )
    patterns.forEach { (rx, replacement) ->
        var m = rx.find(curText)
        while (m != null) {
            val r = m.range
            val next = curText.replaceRange(r, replacement)
            curSpans = adjustSpansForTextEdit(curText, next, curSpans)
            curText = next
            m = rx.find(curText, startIndex = (r.first + replacement.length).coerceAtMost(curText.length))
        }
    }
    return curText to curSpans
}

/**
 * Globally renames a variable token (`$oldVar` -> `$newVar`) across stat/item definitions,
 * zero pages, scene texts (preserving rich spans!), choices, conditions, and input configs.
 */
fun renameVariableGlobally(
    story: StoryProject,
    oldVar: String,
    newVar: String
): StoryProject {
    val cleanOld = normalizeVarToken(oldVar)
    val cleanNew = normalizeVarToken(newVar)
    if (cleanOld.isBlank() || cleanNew.isBlank() || cleanOld.equals(cleanNew, ignoreCase = true)) return story

    val updatedStats = story.stats.map { st ->
        if (normalizeVarToken(st.effectiveVarName()).equals(cleanOld, ignoreCase = true)) {
            st.copy(varName = cleanNew)
        } else st
    }
    val updatedItems = story.items.map { item ->
        if (normalizeVarToken(item.effectiveVarName()).equals(cleanOld, ignoreCase = true)) {
            item.copy(varName = cleanNew)
        } else item
    }
    val (newHelpText, newHelpSpans) = replaceVarTokenWithSpans(
        story.zeroScenes.helpText, story.zeroScenes.helpTextSpans, cleanOld, cleanNew
    )
    val (newAuthorsText, newAuthorsSpans) = replaceVarTokenWithSpans(
        story.zeroScenes.authorsText, story.zeroScenes.authorsTextSpans, cleanOld, cleanNew
    )
    val updatedZero = story.zeroScenes.copy(
        helpText = newHelpText,
        helpTextSpans = newHelpSpans,
        authorsText = newAuthorsText,
        authorsTextSpans = newAuthorsSpans
    )
    val updatedScenes = story.scenes.map { sc ->
        val (nextText, nextSpans) = replaceVarTokenWithSpans(sc.text, sc.textSpans, cleanOld, cleanNew)
        val nextExtraBlocks = sc.extraTextBlocks.map { blk ->
            val (bText, bSpans) = replaceVarTokenWithSpans(blk.text, blk.textSpans, cleanOld, cleanNew)
            val bCond = if (normalizeVarToken(blk.condition.targetVar).equals(cleanOld, ignoreCase = true)) {
                blk.condition.copy(targetVar = cleanNew)
            } else blk.condition
            blk.copy(text = bText, textSpans = bSpans, condition = bCond)
        }
        val nextInput = if (normalizeVarToken(sc.inputConfig.targetVarName).equals(cleanOld, ignoreCase = true)) {
            sc.inputConfig.copy(targetVarName = cleanNew)
        } else sc.inputConfig
        val nextChoices = sc.choices.map { ch ->
            val (cText, _) = replaceVarTokenWithSpans(ch.text, emptyList(), cleanOld, cleanNew)
            val (cBadge, _) = replaceVarTokenWithSpans(ch.badgeText, emptyList(), cleanOld, cleanNew)
            val cCond = if (normalizeVarToken(ch.condition.targetVar).equals(cleanOld, ignoreCase = true)) {
                ch.condition.copy(targetVar = cleanNew)
            } else ch.condition
            ch.copy(text = cText, badgeText = cBadge, condition = cCond)
        }
        sc.copy(
            text = nextText,
            textSpans = nextSpans,
            extraTextBlocks = nextExtraBlocks,
            inputConfig = nextInput,
            choices = nextChoices
        )
    }

    return story.copy(
        stats = updatedStats,
        items = updatedItems,
        zeroScenes = updatedZero,
        scenes = updatedScenes
    )
}
