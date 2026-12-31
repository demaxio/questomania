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
import com.example.model.StoryItem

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

/**
 * 32 distinct colors for indicator/stat customization.
 */
val STAT_PALETTE_32_COLORS: List<PaletteSwatch> = listOf(
    PaletteSwatch("Янтарный", "#F4B860"),
    PaletteSwatch("Коралловый", "#E07A70"),
    PaletteSwatch("Бирюзовый", "#5CC8C2"),
    PaletteSwatch("Фиолетовый", "#A78BFA"),
    PaletteSwatch("Мятный", "#66D19E"),
    PaletteSwatch("Алый", "#EF4444"),
    PaletteSwatch("Малиновый", "#E11D48"),
    PaletteSwatch("Рубиновый", "#B91C1C"),
    PaletteSwatch("Лососевый", "#FB7185"),
    PaletteSwatch("Розовый", "#F472B6"),
    PaletteSwatch("Фуксия", "#D946EF"),
    PaletteSwatch("Пудровый", "#F9A8D4"),
    PaletteSwatch("Оранжевый", "#F97316"),
    PaletteSwatch("Мандарин", "#EA580C"),
    PaletteSwatch("Персиковый", "#FDBA74"),
    PaletteSwatch("Золотой", "#F59E0B"),
    PaletteSwatch("Жёлтый", "#FACC15"),
    PaletteSwatch("Лимонный", "#FDE047"),
    PaletteSwatch("Лайм", "#A3E635"),
    PaletteSwatch("Салатовый", "#84CC16"),
    PaletteSwatch("Зелёный", "#22C55E"),
    PaletteSwatch("Изумрудный", "#10B981"),
    PaletteSwatch("Хвойный", "#059669"),
    PaletteSwatch("Аквамарин", "#2DD4BF"),
    PaletteSwatch("Циан", "#06B6D4"),
    PaletteSwatch("Небесный", "#38BDF8"),
    PaletteSwatch("Голубой", "#0EA5E9"),
    PaletteSwatch("Синий", "#3B82F6"),
    PaletteSwatch("Кобальт", "#6366F1"),
    PaletteSwatch("Индиго", "#8B5CF6"),
    PaletteSwatch("Лавандовый", "#C4B5FD"),
    PaletteSwatch("Серебристый", "#CBD5E1")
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
    textValues: Map<String, String>,
    items: List<StoryItem> = emptyList()
): Pair<String, List<RichTextSpan>> {
    if (!rawText.contains('$') || (stats.isEmpty() && items.isEmpty())) return rawText to spans
    var curText = rawText
    var curSpans = spans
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
            add(item.effectiveVarName() to item.name)
        }
    }.sortedByDescending { it.first.length }

    replacements.forEach { (token, displayVal) ->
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

private val HYPERLINK_REGEX = Regex("\\[([^\\[\\]|\\n]+)\\|([^\\[\\]\\n]+)]")

/**
 * Validates and normalizes a hyperlink URL from [url|label] syntax.
 * Rejects dangerous schemes like javascript:, file:, content:, data:.
 */
fun sanitizeHyperlinkUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("https://") || lower.startsWith("http://") ||
            lower.startsWith("mailto:") || lower.startsWith("tel:") -> trimmed
        lower.contains(":") -> {
            // Reject unknown or unsafe schemes
            val beforeColon = lower.substringBefore(':')
            if (beforeColon.contains('.')) "https://$trimmed" else null
        }
        else -> "https://$trimmed"
    }
}

data class ResolvedLinkSpan(
    val start: Int,
    val end: Int,
    val url: String
)

data class ParsedRichDisplay(
    val plainText: String,
    val spans: List<RichTextSpan>,
    val links: List<ResolvedLinkSpan>
)

/**
 * Expands [url|label] tokens into displayable label text while tracking clickable link ranges
 * and shifting rich-text [spans] so bold/italic/underline/color stay aligned.
 */
fun parseHyperlinksForDisplay(
    rawText: String,
    spans: List<RichTextSpan>
): ParsedRichDisplay {
    if (!rawText.contains('[') || !rawText.contains('|')) {
        return ParsedRichDisplay(rawText, spans, emptyList())
    }
    var curText = rawText
    var curSpans = spans
    val links = mutableListOf<ResolvedLinkSpan>()
    var searchFrom = 0
    while (searchFrom < curText.length) {
        val m = HYPERLINK_REGEX.find(curText, searchFrom) ?: break
        val rawUrl = m.groupValues[1]
        val label = m.groupValues[2]
        val safeUrl = sanitizeHyperlinkUrl(rawUrl)
        val start = m.range.first
        val nextText = curText.replaceRange(m.range, label)
        curSpans = adjustSpansForTextEdit(curText, nextText, curSpans)
        if (safeUrl != null) {
            links.add(ResolvedLinkSpan(start = start, end = start + label.length, url = safeUrl))
        }
        curText = nextText
        searchFrom = (start + label.length).coerceAtMost(curText.length)
    }
    return ParsedRichDisplay(curText, curSpans, links)
}

/**
 * Builds a Compose [AnnotatedString] with stacked bold, italic, underline, color spans,
 * and optional clickable URL annotations.
 */
fun buildRichAnnotatedString(
    text: String,
    spans: List<RichTextSpan>,
    visibleLength: Int = text.length,
    links: List<ResolvedLinkSpan> = emptyList(),
    linkColor: Color = Color(0xFF5CC8C2)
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
        links.forEach { lk ->
            val s = lk.start.coerceIn(0, clippedLen)
            val e = lk.end.coerceIn(0, clippedLen)
            if (s < e) {
                addStyle(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = s,
                    end = e
                )
                addStringAnnotation(
                    tag = "URL",
                    annotation = lk.url,
                    start = s,
                    end = e
                )
            }
        }
    }
}

/**
 * VisualTransformation so users immediately see bold, italic, underline, colors,
 * and highlighted [url|label] syntax directly inside the SceneEditor OutlinedTextField!
 */
class RichTextVisualTransformation(
    private val spans: List<RichTextSpan>,
    private val linkColor: Color = Color(0xFF5CC8C2)
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val styled = buildAnnotatedString {
            append(buildRichAnnotatedString(raw, spans, raw.length))
            HYPERLINK_REGEX.findAll(raw).forEach { m ->
                addStyle(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline
                    ),
                    start = m.range.first,
                    end = m.range.last + 1
                )
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
