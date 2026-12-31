package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import com.example.model.RichTextSpan
import com.example.model.StatDef
import com.example.model.StatType

/**
 * 16 standard rich-text colors usable in slide text and speaker names.
 */
data class PaletteSwatch(val nameRu: String, val hex: String)

val RICH_TEXT_COLORS: List<PaletteSwatch> = listOf(
    PaletteSwatch("Белый", "#FFFFFF"),
    PaletteSwatch("Светло-серый", "#CBD5E1"),
    PaletteSwatch("Серый", "#94A3B8"),
    PaletteSwatch("Чёрный", "#111827"),
    PaletteSwatch("Красный", "#EF4444"),
    PaletteSwatch("Розовый", "#F472B6"),
    PaletteSwatch("Оранжевый", "#F97316"),
    PaletteSwatch("Янтарный", "#F4B860"),
    PaletteSwatch("Жёлтый", "#FACC15"),
    PaletteSwatch("Лайм", "#A3E635"),
    PaletteSwatch("Зелёный", "#22C55E"),
    PaletteSwatch("Бирюзовый", "#2DD4BF"),
    PaletteSwatch("Голубой", "#38BDF8"),
    PaletteSwatch("Синий", "#60A5FA"),
    PaletteSwatch("Фиолетовый", "#A78BFA"),
    PaletteSwatch("Коралловый", "#E07A70")
)

private fun parseColorOrNull(hex: String): Color? {
    if (hex.isBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}

/**
 * Adjusts rich-text span offsets when the plain text changes from [oldText] to [newText].
 * Uses common prefix/suffix diffing so typing, pasting, and deleting keep styling aligned.
 */
fun adjustSpansForTextEdit(
    oldText: String,
    newText: String,
    spans: List<RichTextSpan>
): List<RichTextSpan> {
    if (spans.isEmpty() || oldText == newText) return spans
    if (newText.isEmpty()) return emptyList()

    var prefix = 0
    val minLen = minOf(oldText.length, newText.length)
    while (prefix < minLen && oldText[prefix] == newText[prefix]) {
        prefix++
    }
    var oldSuffix = oldText.length
    var newSuffix = newText.length
    while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
        oldSuffix--
        newSuffix--
    }
    val delta = newText.length - oldText.length

    return spans.mapNotNull { sp ->
        var s = sp.start.coerceIn(0, oldText.length)
        var e = sp.end.coerceIn(0, oldText.length)
        if (s >= e) return@mapNotNull null

        s = when {
            s <= prefix -> s
            s >= oldSuffix -> (s + delta).coerceIn(0, newText.length)
            else -> prefix.coerceIn(0, newText.length)
        }
        e = when {
            e <= prefix -> e
            e >= oldSuffix -> (e + delta).coerceIn(0, newText.length)
            else -> newSuffix.coerceIn(0, newText.length)
        }
        if (e <= s) null else sp.copy(start = s, end = e)
    }
}

/**
 * Merges a new style attribute over [rangeStart, rangeEnd) while preserving
 * all other simultaneous attributes (bold + italic + underline + color).
 */
fun applyStyleToRange(
    textLength: Int,
    spans: List<RichTextSpan>,
    rangeStart: Int,
    rangeEnd: Int,
    toggleBold: Boolean = false,
    toggleItalic: Boolean = false,
    toggleUnderline: Boolean = false,
    setColorHex: String? = null
): List<RichTextSpan> {
    val start = rangeStart.coerceIn(0, textLength)
    val end = rangeEnd.coerceIn(0, textLength)
    if (start >= end || textLength == 0) return spans

    // Per-character resolved style array for exact overlapping & stacking support
    val boldArr = BooleanArray(textLength)
    val italicArr = BooleanArray(textLength)
    val underArr = BooleanArray(textLength)
    val colorArr = Array(textLength) { "" }

    spans.forEach { sp ->
        val s = sp.start.coerceIn(0, textLength)
        val e = sp.end.coerceIn(0, textLength)
        for (i in s until e) {
            if (sp.bold) boldArr[i] = true
            if (sp.italic) italicArr[i] = true
            if (sp.underline) underArr[i] = true
            if (sp.colorHex.isNotBlank()) colorArr[i] = sp.colorHex
        }
    }

    if (toggleBold) {
        val allBold = (start until end).all { boldArr[it] }
        for (i in start until end) boldArr[i] = !allBold
    }
    if (toggleItalic) {
        val allItalic = (start until end).all { italicArr[it] }
        for (i in start until end) italicArr[i] = !allItalic
    }
    if (toggleUnderline) {
        val allUnder = (start until end).all { underArr[it] }
        for (i in start until end) underArr[i] = !allUnder
    }
    if (setColorHex != null) {
        for (i in start until end) colorArr[i] = setColorHex
    }

    return compactStyles(boldArr, italicArr, underArr, colorArr)
}

fun clearStylesInRange(
    textLength: Int,
    spans: List<RichTextSpan>,
    rangeStart: Int,
    rangeEnd: Int
): List<RichTextSpan> {
    val start = rangeStart.coerceIn(0, textLength)
    val end = rangeEnd.coerceIn(0, textLength)
    if (start >= end || textLength == 0 || spans.isEmpty()) return spans

    val boldArr = BooleanArray(textLength)
    val italicArr = BooleanArray(textLength)
    val underArr = BooleanArray(textLength)
    val colorArr = Array(textLength) { "" }

    spans.forEach { sp ->
        val s = sp.start.coerceIn(0, textLength)
        val e = sp.end.coerceIn(0, textLength)
        for (i in s until e) {
            if (sp.bold) boldArr[i] = true
            if (sp.italic) italicArr[i] = true
            if (sp.underline) underArr[i] = true
            if (sp.colorHex.isNotBlank()) colorArr[i] = sp.colorHex
        }
    }
    for (i in start until end) {
        boldArr[i] = false
        italicArr[i] = false
        underArr[i] = false
        colorArr[i] = ""
    }
    return compactStyles(boldArr, italicArr, underArr, colorArr)
}

private fun compactStyles(
    boldArr: BooleanArray,
    italicArr: BooleanArray,
    underArr: BooleanArray,
    colorArr: Array<String>
): List<RichTextSpan> {
    val result = mutableListOf<RichTextSpan>()
    var i = 0
    val n = boldArr.size
    while (i < n) {
        val b = boldArr[i]
        val it = italicArr[i]
        val u = underArr[i]
        val c = colorArr[i]
        if (!b && !it && !u && c.isBlank()) {
            i++
            continue
        }
        var j = i + 1
        while (j < n &&
            boldArr[j] == b &&
            italicArr[j] == it &&
            underArr[j] == u &&
            colorArr[j] == c
        ) {
            j++
        }
        result.add(RichTextSpan(start = i, end = j, bold = b, italic = it, underline = u, colorHex = c))
        i = j
    }
    return result
}

/**
 * Interpolates $varName / ${varName} tokens in [rawText] while shifting [spans]
 * so formatting stays attached to the exact text even after variable substitution.
 */
fun interpolateTextWithSpans(
    rawText: String,
    spans: List<RichTextSpan>,
    stats: List<StatDef>,
    numericValues: Map<String, Int>,
    textValues: Map<String, String>
): Pair<String, List<RichTextSpan>> {
    if (!rawText.contains('$') || stats.isEmpty()) return rawText to spans
    var curText = rawText
    var curSpans = spans
    stats.sortedByDescending { it.effectiveVarName().length }.forEach { st ->
        val token = st.effectiveVarName()
        val displayVal = when (st.statType) {
            StatType.TEXT -> textValues[st.id] ?: st.initialTextValue
            StatType.NUMBER -> (numericValues[st.id] ?: st.initialValue).toString()
        }
        val patterns = listOf(
            Regex("\\$\\{${Regex.escape(token)}\\}"),
            Regex("\\$${Regex.escape(token)}(?![a-zA-Z0-9_а-яА-ЯёЁ])")
        )
        patterns.forEach { rx ->
            var m = rx.find(curText)
            while (m != null) {
                val r = m.range
                val nextText = curText.replaceRange(r, displayVal)
                curSpans = adjustSpansForTextEdit(curText, nextText, curSpans)
                curText = nextText
                m = rx.find(curText, startIndex = (r.first + displayVal.length).coerceAtMost(curText.length))
            }
        }
    }
    return curText to curSpans
}

data class ActiveTextStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val colorHex: String = ""
)

/**
 * Returns the formatting state active across [selStart, selEnd) (or at cursor position
 * when collapsed) so the formatting toolbar reflects existing styles on the selected text.
 */
fun getActiveStyleAtSelection(
    textLength: Int,
    spans: List<RichTextSpan>,
    selStart: Int,
    selEnd: Int
): ActiveTextStyle {
    if (spans.isEmpty() || textLength == 0) return ActiveTextStyle()
    val start = minOf(selStart, selEnd).coerceIn(0, textLength)
    val end = maxOf(selStart, selEnd).coerceIn(0, textLength)
    if (start == end) {
        val probe = if (start > 0) start - 1 else 0
        val matching = spans.filter { probe >= it.start && probe < it.end }
        return ActiveTextStyle(
            bold = matching.any { it.bold },
            italic = matching.any { it.italic },
            underline = matching.any { it.underline },
            colorHex = matching.lastOrNull { it.colorHex.isNotBlank() }?.colorHex.orEmpty()
        )
    }
    var boldCount = 0
    var italicCount = 0
    var underCount = 0
    var commonColor: String? = null
    val len = end - start
    for (i in start until end) {
        var b = false
        var it = false
        var u = false
        var c = ""
        for (sp in spans) {
            if (i >= sp.start && i < sp.end) {
                if (sp.bold) b = true
                if (sp.italic) it = true
                if (sp.underline) u = true
                if (sp.colorHex.isNotBlank()) c = sp.colorHex
            }
        }
        if (b) boldCount++
        if (it) italicCount++
        if (u) underCount++
        if (i == start) commonColor = c
        else if (!commonColor.equals(c, ignoreCase = true)) commonColor = ""
    }
    return ActiveTextStyle(
        bold = boldCount == len,
        italic = italicCount == len,
        underline = underCount == len,
        colorHex = commonColor.orEmpty()
    )
}

/**
 * Builds a Compose [AnnotatedString] with stacked bold, italic, underline, and color spans.
 */
fun buildRichAnnotatedString(
    text: String,
    spans: List<RichTextSpan>,
    visibleLength: Int = text.length
): AnnotatedString {
    val clippedLen = visibleLength.coerceIn(0, text.length)
    val sub = text.substring(0, clippedLen)
    return buildAnnotatedString {
        append(sub)
        spans.forEach { sp ->
            val s = sp.start.coerceIn(0, clippedLen)
            val e = sp.end.coerceIn(0, clippedLen)
            if (s < e) {
                addStyle(
                    style = SpanStyle(
                        fontWeight = if (sp.bold) FontWeight.ExtraBold else null,
                        fontStyle = if (sp.italic) FontStyle.Italic else null,
                        fontSynthesis = FontSynthesis.All,
                        textDecoration = if (sp.underline) TextDecoration.Underline else null,
                        color = parseColorOrNull(sp.colorHex) ?: Color.Unspecified
                    ),
                    start = s,
                    end = e
                )
            }
        }
    }
}

/**
 * VisualTransformation so users immediately see bold, italic, underline, and colors
 * directly inside the SceneEditor OutlinedTextField as they format!
 */
class RichTextVisualTransformation(
    private val spans: List<RichTextSpan>
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildRichAnnotatedString(text.text, spans, text.text.length)
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
