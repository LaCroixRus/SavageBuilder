package com.savagebuilder.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.model.NotesMarkdownCodec

/**
 * Obsidian-style Live Preview [VisualTransformation] for Markdown notes.
 *
 * Equality includes [selection], [composition], and theme colors so `BasicTextField`
 * always re-runs [filter] whenever the cursor moves or theme colors change.
 * Uses explicit monotonic lookup arrays for [OffsetMapping] to satisfy Compose invariants
 * when hiding markers or substituting `- [ ] ` (6 chars) with `☐ ` (2 chars).
 */
data class MarkdownLivePreviewTransformation(
    val selection: TextRange,
    val composition: TextRange? = null,
    val headingColor: Color,
    val markerColor: Color,
    val checkboxColor: Color,
    val checkedTaskColor: Color,
    val numberedPrefixColor: Color,
    val h1Size: TextUnit = 22.sp,
    val h2Size: TextUnit = 19.sp,
    val h3Size: TextUnit = 17.sp
) : VisualTransformation {

    @Volatile
    private var cachedEntry: Pair<String, TransformedText>? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }
        cachedEntry?.let { (cachedRaw, cachedResult) ->
            if (cachedRaw == raw) return cachedResult
        }
        val result = LivePreviewBuilder(
            raw = raw,
            selection = selection,
            composition = composition,
            headingColor = headingColor,
            markerColor = markerColor,
            checkboxColor = checkboxColor,
            checkedTaskColor = checkedTaskColor,
            numberedPrefixColor = numberedPrefixColor,
            h1Size = h1Size,
            h2Size = h2Size,
            h3Size = h3Size
        ).build()
        cachedEntry = raw to result
        return result
    }

    internal fun buildOffsetMapping(raw: String): OffsetMapping = filter(AnnotatedString(raw)).offsetMapping
}

private class LivePreviewBuilder(
    private val raw: String,
    private val selection: TextRange,
    private val composition: TextRange?,
    private val headingColor: Color,
    private val markerColor: Color,
    private val checkboxColor: Color,
    private val checkedTaskColor: Color,
    private val numberedPrefixColor: Color,
    private val h1Size: TextUnit,
    private val h2Size: TextUnit,
    private val h3Size: TextUnit
) {
    private val origLen = raw.length
    private val out = AnnotatedString.Builder()
    private val origToTrans = IntArray(origLen + 1)
    private val transToOrig = ArrayList<Int>(origLen + 1)
    private var outLen = 0

    private val selMin = selection.min.coerceIn(0, origLen)
    private val selMax = selection.max.coerceIn(0, origLen)
    private val compMin = composition?.min?.coerceIn(0, origLen)
    private val compMax = composition?.max?.coerceIn(0, origLen)

    fun build(): TransformedText {
        var lineStart = 0
        while (lineStart <= origLen) {
            val nl = raw.indexOf('\n', lineStart)
            val lineEnd = if (nl == -1) origLen else nl
            processLine(lineStart, lineEnd)
            if (nl == -1) break
            emitCopied(nl, nl + 1, null)
            lineStart = nl + 1
        }
        origToTrans[origLen] = outLen
        transToOrig.add(origLen)

        val transToOrigArr = transToOrig.toIntArray()
        val transformed = out.toAnnotatedString()
        val maxOrig = origLen
        val maxTrans = transformed.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return origToTrans[offset.coerceIn(0, maxOrig)].coerceIn(0, maxTrans)
            }

            override fun transformedToOriginal(offset: Int): Int {
                return transToOrigArr[offset.coerceIn(0, maxTrans)].coerceIn(0, maxOrig)
            }
        }
        return TransformedText(transformed, mapping)
    }

    private fun isRangeActive(start: Int, end: Int): Boolean {
        if (selMin == selMax) {
            if (selMin in start..end) return true
        } else {
            if (selMin <= end && selMax >= start) return true
        }
        val cMin = compMin
        val cMax = compMax
        if (cMin != null && cMax != null) {
            if (cMin == cMax) {
                if (cMin in start..end) return true
            } else {
                if (cMin <= end && cMax >= start) return true
            }
        }
        return false
    }

    private fun processLine(lineStart: Int, lineEnd: Int) {
        if (lineStart == lineEnd) return
        val line = raw.substring(lineStart, lineEnd)
        val lineActive = isRangeActive(lineStart, lineEnd)

        // 1. Headings (# , ## , ### )
        val heading = NotesMarkdownCodec.matchHeading(line)
        if (heading != null) {
            val size = when (heading.level) {
                1 -> h1Size
                2 -> h2Size
                else -> h3Size
            }
            val contentStart = lineStart + heading.prefixLength
            if (lineActive) {
                emitCopied(
                    lineStart,
                    contentStart,
                    SpanStyle(
                        color = markerColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = size
                    )
                )
            } else {
                emitHidden(lineStart, contentStart)
            }
            emitInlineSegment(
                from = contentStart,
                to = lineEnd,
                bold = true,
                italic = false,
                underline = false,
                strikethrough = false,
                baseColor = headingColor,
                baseFontSize = size,
                forceRevealMarkers = false
            )
            return
        }

        // 2. Checkboxes (- [ ]  / - [x] )
        val checkbox = NotesMarkdownCodec.matchCheckbox(line)
        if (checkbox != null) {
            val contentStart = lineStart + checkbox.prefixLength
            val glyph = if (checkbox.checked) "☑ " else "☐ "
            if (lineActive) {
                emitCopied(
                    lineStart,
                    contentStart,
                    SpanStyle(
                        color = if (checkbox.checked) checkboxColor else markerColor,
                        fontWeight = FontWeight.Medium
                    )
                )
            } else {
                emitReplaced(
                    lineStart,
                    contentStart,
                    glyph,
                    SpanStyle(
                        color = if (checkbox.checked) checkedTaskColor else checkboxColor,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
            emitInlineSegment(
                from = contentStart,
                to = lineEnd,
                bold = false,
                italic = false,
                underline = false,
                strikethrough = checkbox.checked,
                baseColor = if (checkbox.checked) checkedTaskColor else Color.Unspecified,
                baseFontSize = TextUnit.Unspecified,
                forceRevealMarkers = false
            )
            return
        }

        // 3. Numbered lists (1. )
        val numbered = NotesMarkdownCodec.matchNumbered(line)
        if (numbered != null) {
            val contentStart = lineStart + numbered.prefixLength
            emitCopied(
                lineStart,
                contentStart,
                SpanStyle(
                    color = numberedPrefixColor,
                    fontWeight = FontWeight.SemiBold
                )
            )
            emitInlineSegment(
                from = contentStart,
                to = lineEnd,
                bold = false,
                italic = false,
                underline = false,
                strikethrough = false,
                baseColor = Color.Unspecified,
                baseFontSize = TextUnit.Unspecified,
                forceRevealMarkers = false
            )
            return
        }

        // 4. Regular paragraph line
        emitInlineSegment(
            from = lineStart,
            to = lineEnd,
            bold = false,
            italic = false,
            underline = false,
            strikethrough = false,
            baseColor = Color.Unspecified,
            baseFontSize = TextUnit.Unspecified,
            forceRevealMarkers = false
        )
    }

    private fun emitInlineSegment(
        from: Int,
        to: Int,
        bold: Boolean,
        italic: Boolean,
        underline: Boolean,
        strikethrough: Boolean,
        baseColor: Color,
        baseFontSize: TextUnit,
        forceRevealMarkers: Boolean
    ) {
        var i = from
        var runStart = from

        fun flushPlain(end: Int) {
            if (end <= runStart) return
            emitCopied(
                runStart,
                end,
                buildSpanStyle(bold, italic, underline, strikethrough, baseColor, baseFontSize)
            )
        }

        fun emitMarker(start: Int, end: Int, reveal: Boolean) {
            if (reveal) {
                emitCopied(
                    start,
                    end,
                    SpanStyle(
                        color = markerColor,
                        fontWeight = FontWeight.Normal,
                        fontStyle = FontStyle.Normal,
                        fontSize = baseFontSize,
                        textDecoration = TextDecoration.None
                    )
                )
            } else {
                emitHidden(start, end)
            }
        }

        while (i < to) {
            // Underline: <u>...</u>
            if (raw.regionMatches(i, "<u>", 0, 3, ignoreCase = true)) {
                val closeIdx = NotesMarkdownCodec.findClosingIgnoreCase(raw, "</u>", i + 3, to)
                if (closeIdx != -1) {
                    val tokenEnd = closeIdx + 4
                    val reveal = forceRevealMarkers || isRangeActive(i, tokenEnd)
                    flushPlain(i)
                    emitMarker(i, i + 3, reveal)
                    emitInlineSegment(
                        from = i + 3,
                        to = closeIdx,
                        bold = bold,
                        italic = italic,
                        underline = true,
                        strikethrough = strikethrough,
                        baseColor = baseColor,
                        baseFontSize = baseFontSize,
                        forceRevealMarkers = reveal
                    )
                    emitMarker(closeIdx, tokenEnd, reveal)
                    i = tokenEnd
                    runStart = i
                    continue
                }
            }

            // Strikethrough: ~~...~~
            if (i + 1 < to && raw[i] == '~' && raw[i + 1] == '~') {
                val closeIdx = NotesMarkdownCodec.findClosingDouble(raw, "~~", i + 2, to)
                if (closeIdx != -1) {
                    val tokenEnd = closeIdx + 2
                    val reveal = forceRevealMarkers || isRangeActive(i, tokenEnd)
                    flushPlain(i)
                    emitMarker(i, i + 2, reveal)
                    emitInlineSegment(
                        from = i + 2,
                        to = closeIdx,
                        bold = bold,
                        italic = italic,
                        underline = underline,
                        strikethrough = true,
                        baseColor = baseColor,
                        baseFontSize = baseFontSize,
                        forceRevealMarkers = reveal
                    )
                    emitMarker(closeIdx, tokenEnd, reveal)
                    i = tokenEnd
                    runStart = i
                    continue
                }
            }

            // Bold: **...**
            if (i + 1 < to && raw[i] == '*' && raw[i + 1] == '*') {
                val closeIdx = NotesMarkdownCodec.findClosingBold(raw, i + 2, to)
                if (closeIdx != -1) {
                    val tokenEnd = closeIdx + 2
                    val reveal = forceRevealMarkers || isRangeActive(i, tokenEnd)
                    flushPlain(i)
                    emitMarker(i, i + 2, reveal)
                    emitInlineSegment(
                        from = i + 2,
                        to = closeIdx,
                        bold = true,
                        italic = italic,
                        underline = underline,
                        strikethrough = strikethrough,
                        baseColor = baseColor,
                        baseFontSize = baseFontSize,
                        forceRevealMarkers = reveal
                    )
                    emitMarker(closeIdx, tokenEnd, reveal)
                    i = tokenEnd
                    runStart = i
                    continue
                }
            }

            // Italic: *...* (single asterisk not part of **)
            if (raw[i] == '*' && !(i + 1 < to && raw[i + 1] == '*')) {
                val closeIdx = NotesMarkdownCodec.findClosingItalic(raw, i + 1, to)
                if (closeIdx != -1) {
                    val tokenEnd = closeIdx + 1
                    val reveal = forceRevealMarkers || isRangeActive(i, tokenEnd)
                    flushPlain(i)
                    emitMarker(i, i + 1, reveal)
                    emitInlineSegment(
                        from = i + 1,
                        to = closeIdx,
                        bold = bold,
                        italic = true,
                        underline = underline,
                        strikethrough = strikethrough,
                        baseColor = baseColor,
                        baseFontSize = baseFontSize,
                        forceRevealMarkers = reveal
                    )
                    emitMarker(closeIdx, tokenEnd, reveal)
                    i = tokenEnd
                    runStart = i
                    continue
                }
            }

            i++
        }

        flushPlain(to)
    }

    private fun buildSpanStyle(
        bold: Boolean,
        italic: Boolean,
        underline: Boolean,
        strikethrough: Boolean,
        baseColor: Color,
        baseFontSize: TextUnit
    ): SpanStyle? {
        val hasColor = baseColor != Color.Unspecified
        val hasSize = baseFontSize != TextUnit.Unspecified
        if (!bold && !italic && !underline && !strikethrough && !hasColor && !hasSize) return null
        val decorations = buildList {
            if (underline) add(TextDecoration.Underline)
            if (strikethrough) add(TextDecoration.LineThrough)
        }
        val decoration = when (decorations.size) {
            0 -> null
            1 -> decorations.first()
            else -> TextDecoration.combine(decorations)
        }
        return SpanStyle(
            color = baseColor,
            fontSize = baseFontSize,
            fontWeight = if (bold) FontWeight.Bold else null,
            fontStyle = if (italic) FontStyle.Italic else null,
            textDecoration = decoration
        )
    }

    private fun emitCopied(origStart: Int, origEnd: Int, style: SpanStyle?) {
        if (origEnd <= origStart) return
        val outStart = outLen
        for (i in origStart until origEnd) {
            origToTrans[i] = outLen
            transToOrig.add(i)
            out.append(raw[i])
            outLen++
        }
        if (style != null) {
            out.addStyle(style, outStart, outLen)
        }
    }

    private fun emitHidden(origStart: Int, origEnd: Int) {
        for (i in origStart until origEnd) {
            origToTrans[i] = outLen
        }
    }

    private fun emitReplaced(origStart: Int, origEnd: Int, replacement: String, style: SpanStyle?) {
        val oldLen = origEnd - origStart
        if (oldLen <= 0) return
        val newLen = replacement.length
        val outStart = outLen
        for (i in 0 until oldLen) {
            origToTrans[origStart + i] = outStart + (i * newLen) / oldLen
        }
        for (j in 0 until newLen) {
            transToOrig.add(origStart + (j * oldLen) / newLen)
            out.append(replacement[j])
            outLen++
        }
        if (style != null) {
            out.addStyle(style, outStart, outLen)
        }
    }
}
