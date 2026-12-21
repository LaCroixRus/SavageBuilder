package com.savagebuilder.app.model

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration

enum class InlineNoteStyle(val openTag: String, val closeTag: String) {
    BOLD("**", "**"),
    ITALIC("*", "*"),
    UNDERLINE("<u>", "</u>"),
    STRIKETHROUGH("~~", "~~")
}

sealed interface NoteBlock {
    val lineIndex: Int

    data class Heading(
        override val lineIndex: Int,
        val level: Int,
        val rawText: String
    ) : NoteBlock

    data class Checkbox(
        override val lineIndex: Int,
        val checked: Boolean,
        val rawText: String
    ) : NoteBlock

    data class Numbered(
        override val lineIndex: Int,
        val number: Int,
        val rawText: String
    ) : NoteBlock

    data class Paragraph(
        override val lineIndex: Int,
        val rawText: String
    ) : NoteBlock

    data class Blank(
        override val lineIndex: Int
    ) : NoteBlock
}

object NotesMarkdownCodec {

    private val HEADING_REGEX = Regex("^(#{1,3})\\s+(.*)$")
    private val CHECKBOX_REGEX = Regex("^(\\s*[-*]\\s\\[)([ xX])(\\]\\s*)(.*)$")
    private val NUMBERED_REGEX = Regex("^(\\s*)(\\d+)\\.\\s+(.*)$")
    private val NUMBERED_PREFIX_ONLY_REGEX = Regex("^\\s*(\\d+)\\.\\s*$")

    internal data class HeadingLineMatch(val level: Int, val prefixLength: Int, val content: String)
    internal data class CheckboxLineMatch(val checked: Boolean, val prefixLength: Int, val content: String)
    internal data class NumberedLineMatch(val indentLength: Int, val prefixLength: Int, val number: Int, val content: String)

    internal fun matchHeading(line: String): HeadingLineMatch? {
        val m = HEADING_REGEX.matchEntire(line) ?: return null
        val hashes = m.groupValues[1]
        val content = m.groupValues[2]
        val prefixLen = line.length - content.length
        return HeadingLineMatch(level = hashes.length, prefixLength = prefixLen, content = content)
    }

    internal fun matchCheckbox(line: String): CheckboxLineMatch? {
        val m = CHECKBOX_REGEX.matchEntire(line) ?: return null
        val checked = m.groupValues[2].equals("x", ignoreCase = true)
        val content = m.groupValues[4]
        val prefixLen = line.length - content.length
        return CheckboxLineMatch(checked = checked, prefixLength = prefixLen, content = content)
    }

    internal fun matchNumbered(line: String): NumberedLineMatch? {
        val m = NUMBERED_REGEX.matchEntire(line) ?: return null
        val indent = m.groupValues[1]
        val num = m.groupValues[2].toIntOrNull() ?: 1
        val content = m.groupValues[3]
        val prefixLen = line.length - content.length
        return NumberedLineMatch(
            indentLength = indent.length,
            prefixLength = prefixLen,
            number = num,
            content = content
        )
    }

    internal fun findClosingDouble(raw: String, marker: String, from: Int, to: Int): Int =
        findClosingDoubleMarker(raw, marker, from, to)

    internal fun findClosingBold(raw: String, from: Int, to: Int): Int =
        findClosingBoldMarker(raw, from, to)

    internal fun findClosingItalic(raw: String, from: Int, to: Int): Int =
        findClosingItalicMarker(raw, from, to)

    internal fun findClosingIgnoreCase(raw: String, needle: String, from: Int, to: Int): Int =
        indexOfIgnoreCase(raw, needle, from, to)

    fun lineIndexAtOffset(text: String, offset: Int): Int {
        val clamped = offset.coerceIn(0, text.length)
        var line = 0
        for (i in 0 until clamped) {
            if (text[i] == '\n') line++
        }
        return line
    }

    fun findCheckboxPrefixRange(text: String, lineIndex: Int): IntRange? {
        if (lineIndex < 0) return null
        var currentLine = 0
        var lineStart = 0
        while (currentLine < lineIndex) {
            val nl = text.indexOf('\n', lineStart)
            if (nl == -1) return null
            lineStart = nl + 1
            currentLine++
        }
        val lineEnd = text.indexOf('\n', lineStart).let { if (it == -1) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val match = matchCheckbox(line) ?: return null
        val prefixEnd = (lineStart + match.prefixLength).coerceAtMost(lineEnd)
        return lineStart until prefixEnd
    }

    fun applyInlineFormat(value: TextFieldValue, style: InlineNoteStyle): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(0, text.length)
        val open = style.openTag
        val close = style.closeTag

        if (start == end) {
            val inserted = open + close
            val newText = text.replaceRange(start, end, inserted)
            val cursor = start + open.length
            return value.copy(
                text = newText,
                selection = TextRange(cursor, cursor)
            )
        }

        val selected = text.substring(start, end)

        // Toggle off if the selection itself includes matching open/close markers.
        if (selected.length >= open.length + close.length &&
            selected.startsWith(open, ignoreCase = style == InlineNoteStyle.UNDERLINE) &&
            selected.endsWith(close, ignoreCase = style == InlineNoteStyle.UNDERLINE)
        ) {
            val inner = selected.substring(open.length, selected.length - close.length)
            val newText = text.replaceRange(start, end, inner)
            return value.copy(
                text = newText,
                selection = TextRange(start, start + inner.length)
            )
        }

        // Toggle off if matching open/close markers immediately surround the selection.
        val hasSurroundingOpen = start >= open.length &&
            text.substring(start - open.length, start).equals(open, ignoreCase = style == InlineNoteStyle.UNDERLINE)
        val hasSurroundingClose = end + close.length <= text.length &&
            text.substring(end, end + close.length).equals(close, ignoreCase = style == InlineNoteStyle.UNDERLINE)
        if (hasSurroundingOpen && hasSurroundingClose) {
            val newText = buildString {
                append(text, 0, start - open.length)
                append(selected)
                append(text, end + close.length, text.length)
            }
            val newStart = start - open.length
            return value.copy(
                text = newText,
                selection = TextRange(newStart, newStart + selected.length)
            )
        }

        val wrapped = open + selected + close
        val newText = text.replaceRange(start, end, wrapped)
        return value.copy(
            text = newText,
            selection = TextRange(start + open.length, end + open.length)
        )
    }

    fun insertNumberedListLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { idx ->
            if (cursor == 0 || idx == -1) 0 else idx + 1
        }
        val lineEnd = text.indexOf('\n', cursor).let { if (it == -1) text.length else it }
        val currentLine = text.substring(lineStart, lineEnd)

        val currentNumber = NUMBERED_REGEX.matchEntire(currentLine)?.groupValues?.get(2)?.toIntOrNull()
            ?: NUMBERED_PREFIX_ONLY_REGEX.matchEntire(currentLine)?.groupValues?.get(1)?.toIntOrNull()

        if (currentNumber != null) {
            val prefix = "\n${currentNumber + 1}. "
            val newText = text.replaceRange(lineEnd, lineEnd, prefix)
            val nextCursor = lineEnd + prefix.length
            return value.copy(text = newText, selection = TextRange(nextCursor, nextCursor))
        }

        val prevNumber = findPreviousLineNumber(text, lineStart)
        val nextNum = (prevNumber ?: 0) + 1
        val prefix = "$nextNum. "
        return if (currentLine.isBlank()) {
            val newText = text.replaceRange(lineStart, lineEnd, prefix)
            val nextCursor = lineStart + prefix.length
            value.copy(text = newText, selection = TextRange(nextCursor, nextCursor))
        } else {
            val newText = text.replaceRange(lineStart, lineStart, prefix)
            val nextCursor = cursor + prefix.length
            value.copy(text = newText, selection = TextRange(nextCursor, nextCursor))
        }
    }

    fun insertCheckboxLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { idx ->
            if (cursor == 0 || idx == -1) 0 else idx + 1
        }
        val lineEnd = text.indexOf('\n', cursor).let { if (it == -1) text.length else it }
        val currentLine = text.substring(lineStart, lineEnd)
        val checkboxPrefix = "- [ ] "

        if (CHECKBOX_REGEX.matches(currentLine)) {
            val inserted = "\n$checkboxPrefix"
            val newText = text.replaceRange(lineEnd, lineEnd, inserted)
            val nextCursor = lineEnd + inserted.length
            return value.copy(text = newText, selection = TextRange(nextCursor, nextCursor))
        }

        return if (currentLine.isBlank()) {
            val newText = text.replaceRange(lineStart, lineEnd, checkboxPrefix)
            val nextCursor = lineStart + checkboxPrefix.length
            value.copy(text = newText, selection = TextRange(nextCursor, nextCursor))
        } else {
            val newText = text.replaceRange(lineStart, lineStart, checkboxPrefix)
            val nextCursor = cursor + checkboxPrefix.length
            value.copy(text = newText, selection = TextRange(nextCursor, nextCursor))
        }
    }

    /**
     * Continues numbered lists (`1. ` -> `2. `) and checkbox lists (`- [ ] ` / `- [x] ` -> `- [ ] `)
     * when the user inserts a single newline. Pressing Enter on an empty list item exits the list.
     */
    fun handleNewlineContinuation(
        previous: TextFieldValue,
        next: TextFieldValue
    ): TextFieldValue {
        if (!next.selection.collapsed) return next
        val cursor = next.selection.start
        if (cursor <= 0 || cursor > next.text.length || next.text[cursor - 1] != '\n') return next

        val prevMin = previous.selection.min.coerceIn(0, previous.text.length)
        val prevMax = previous.selection.max.coerceIn(0, previous.text.length)
        if (cursor - 1 != prevMin) return next
        val expectedText = previous.text.replaceRange(prevMin, prevMax, "\n")
        if (next.text != expectedText) return next

        val prevLineEnd = cursor - 1
        val prevLineStart = next.text.lastIndexOf('\n', (prevLineEnd - 1).coerceAtLeast(0)).let { idx ->
            if (prevLineEnd == 0 || idx == -1) 0 else idx + 1
        }
        val prevLine = next.text.substring(prevLineStart, prevLineEnd)
        val afterNewlineEnd = next.text.indexOf('\n', cursor).let { if (it == -1) next.text.length else it }
        val newLineContent = next.text.substring(cursor, afterNewlineEnd)

        val checkbox = matchCheckbox(prevLine)
        val numbered = if (checkbox == null) matchNumbered(prevLine) else null
        val (isEmptyItem, prefix) = when {
            checkbox != null -> {
                val indent = prevLine.takeWhile { it == ' ' || it == '\t' }
                val bullet = prevLine.getOrNull(indent.length)?.takeIf { it == '*' || it == '-' } ?: '-'
                checkbox.content.isBlank() to "$indent$bullet [ ] "
            }
            numbered != null -> {
                val indent = prevLine.substring(0, numbered.indentLength)
                numbered.content.isBlank() to "$indent${numbered.number + 1}. "
            }
            else -> return next
        }

        if (isEmptyItem && newLineContent.isEmpty()) {
            val newText = next.text.removeRange(prevLineStart, cursor)
            return next.copy(
                text = newText,
                selection = TextRange(prevLineStart, prevLineStart),
                composition = null
            )
        }
        val newText = next.text.replaceRange(cursor, cursor, prefix)
        val nextCursor = cursor + prefix.length
        return next.copy(
            text = newText,
            selection = TextRange(nextCursor, nextCursor),
            composition = null
        )
    }

    fun toggleHeadingLevel(value: TextFieldValue, level: Int): TextFieldValue {
        val safeLevel = level.coerceIn(1, 3)
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { idx ->
            if (cursor == 0 || idx == -1) 0 else idx + 1
        }
        val lineEnd = text.indexOf('\n', cursor).let { if (it == -1) text.length else it }
        val currentLine = text.substring(lineStart, lineEnd)
        val existing = matchHeading(currentLine)
        val desiredPrefix = "#".repeat(safeLevel) + " "

        val (newLine, delta) = when {
            existing != null && existing.level == safeLevel -> {
                existing.content to -existing.prefixLength
            }
            existing != null -> {
                (desiredPrefix + existing.content) to (desiredPrefix.length - existing.prefixLength)
            }
            else -> {
                (desiredPrefix + currentLine) to desiredPrefix.length
            }
        }
        val newText = text.replaceRange(lineStart, lineEnd, newLine)
        val nextStart = (value.selection.start + delta).coerceIn(lineStart, newText.length)
        val nextEnd = (value.selection.end + delta).coerceIn(lineStart, newText.length)
        return value.copy(text = newText, selection = TextRange(nextStart, nextEnd))
    }

    fun toggleCheckboxAtCursor(value: TextFieldValue): TextFieldValue {
        val lineIndex = lineIndexAtOffset(value.text, value.selection.start)
        val toggled = toggleCheckboxAtLine(value.text, lineIndex)
        if (toggled != value.text) {
            val safeStart = value.selection.start.coerceIn(0, toggled.length)
            val safeEnd = value.selection.end.coerceIn(0, toggled.length)
            return value.copy(text = toggled, selection = TextRange(safeStart, safeEnd))
        }
        return insertCheckboxLine(value)
    }

    fun toggleCheckboxAtLine(text: String, lineIndex: Int): String {
        val lines = text.split('\n').toMutableList()
        if (lineIndex !in lines.indices) return text
        val match = CHECKBOX_REGEX.matchEntire(lines[lineIndex]) ?: return text
        val prefix = match.groupValues[1]
        val marker = match.groupValues[2]
        val mid = match.groupValues[3]
        val rest = match.groupValues[4]
        val nextMarker = if (marker == " ") "x" else " "
        lines[lineIndex] = prefix + nextMarker + mid + rest
        return lines.joinToString("\n")
    }

    fun parseBlocks(text: String): List<NoteBlock> {
        if (text.isEmpty()) return emptyList()
        return text.split('\n').mapIndexed { index, line ->
            val headingMatch = matchHeading(line)
            if (headingMatch != null) {
                return@mapIndexed NoteBlock.Heading(
                    lineIndex = index,
                    level = headingMatch.level,
                    rawText = headingMatch.content
                )
            }
            val cbMatch = CHECKBOX_REGEX.matchEntire(line)
            if (cbMatch != null) {
                val checked = cbMatch.groupValues[2].equals("x", ignoreCase = true)
                return@mapIndexed NoteBlock.Checkbox(
                    lineIndex = index,
                    checked = checked,
                    rawText = cbMatch.groupValues[4]
                )
            }
            val numMatch = NUMBERED_REGEX.matchEntire(line)
            if (numMatch != null) {
                val number = numMatch.groupValues[2].toIntOrNull() ?: 1
                return@mapIndexed NoteBlock.Numbered(
                    lineIndex = index,
                    number = number,
                    rawText = numMatch.groupValues[3]
                )
            }
            if (line.isBlank()) {
                NoteBlock.Blank(lineIndex = index)
            } else {
                NoteBlock.Paragraph(lineIndex = index, rawText = line)
            }
        }
    }

    fun parseInlineSpans(raw: String): AnnotatedString {
        if (raw.isEmpty()) return AnnotatedString("")
        val builder = AnnotatedString.Builder()
        appendInlineSegment(
            raw = raw,
            from = 0,
            to = raw.length,
            bold = false,
            italic = false,
            underline = false,
            strikethrough = false,
            builder = builder
        )
        return builder.toAnnotatedString()
    }

    private fun appendInlineSegment(
        raw: String,
        from: Int,
        to: Int,
        bold: Boolean,
        italic: Boolean,
        underline: Boolean,
        strikethrough: Boolean,
        builder: AnnotatedString.Builder
    ) {
        var i = from
        var runStart = i

        fun flushPlain(end: Int) {
            if (end <= runStart) return
            val chunk = raw.substring(runStart, end)
            val style = buildSpanStyle(bold, italic, underline, strikethrough)
            if (style != null) {
                val startIdx = builder.length
                builder.append(chunk)
                builder.addStyle(style, startIdx, builder.length)
            } else {
                builder.append(chunk)
            }
        }

        while (i < to) {
            // 1. Underline <u>...</u>
            if (raw.regionMatches(i, "<u>", 0, 3, ignoreCase = true)) {
                val closeIdx = indexOfIgnoreCase(raw, "</u>", i + 3, to)
                if (closeIdx != -1) {
                    flushPlain(i)
                    appendInlineSegment(
                        raw = raw,
                        from = i + 3,
                        to = closeIdx,
                        bold = bold,
                        italic = italic,
                        underline = true,
                        strikethrough = strikethrough,
                        builder = builder
                    )
                    i = closeIdx + 4
                    runStart = i
                    continue
                }
            }

            // 2. Strikethrough ~~...~~
            if (i + 1 < to && raw[i] == '~' && raw[i + 1] == '~') {
                val closeIdx = findClosingDoubleMarker(raw, "~~", i + 2, to)
                if (closeIdx != -1) {
                    flushPlain(i)
                    appendInlineSegment(
                        raw = raw,
                        from = i + 2,
                        to = closeIdx,
                        bold = bold,
                        italic = italic,
                        underline = underline,
                        strikethrough = true,
                        builder = builder
                    )
                    i = closeIdx + 2
                    runStart = i
                    continue
                }
            }

            // 3. Bold **...**
            if (i + 1 < to && raw[i] == '*' && raw[i + 1] == '*') {
                val closeIdx = findClosingBoldMarker(raw, i + 2, to)
                if (closeIdx != -1) {
                    flushPlain(i)
                    appendInlineSegment(
                        raw = raw,
                        from = i + 2,
                        to = closeIdx,
                        bold = true,
                        italic = italic,
                        underline = underline,
                        strikethrough = strikethrough,
                        builder = builder
                    )
                    i = closeIdx + 2
                    runStart = i
                    continue
                }
            }

            // 4. Italic *...* (single asterisk not part of **)
            if (raw[i] == '*' && !(i + 1 < to && raw[i + 1] == '*')) {
                val closeIdx = findClosingItalicMarker(raw, i + 1, to)
                if (closeIdx != -1) {
                    flushPlain(i)
                    appendInlineSegment(
                        raw = raw,
                        from = i + 1,
                        to = closeIdx,
                        bold = bold,
                        italic = true,
                        underline = underline,
                        strikethrough = strikethrough,
                        builder = builder
                    )
                    i = closeIdx + 1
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
        strikethrough: Boolean
    ): SpanStyle? {
        if (!bold && !italic && !underline && !strikethrough) return null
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
            fontWeight = if (bold) FontWeight.Bold else null,
            fontStyle = if (italic) FontStyle.Italic else null,
            textDecoration = decoration
        )
    }

    private fun findPreviousLineNumber(text: String, currentLineStart: Int): Int? {
        if (currentLineStart <= 0) return null
        val prevEnd = currentLineStart - 1
        val prevStart = text.lastIndexOf('\n', (prevEnd - 1).coerceAtLeast(0)).let { idx ->
            if (prevEnd == 0 || idx == -1) 0 else idx + 1
        }
        val prevLine = text.substring(prevStart, prevEnd)
        return NUMBERED_REGEX.matchEntire(prevLine)?.groupValues?.get(2)?.toIntOrNull()
            ?: NUMBERED_PREFIX_ONLY_REGEX.matchEntire(prevLine)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun findClosingDoubleMarker(raw: String, marker: String, from: Int, to: Int): Int {
        var idx = from
        while (idx + 1 < to) {
            if (raw[idx] == marker[0] && raw[idx + 1] == marker[1]) {
                return if (idx > from) idx else -1
            }
            idx++
        }
        return -1
    }

    private fun findClosingBoldMarker(raw: String, from: Int, to: Int): Int {
        var idx = from
        while (idx + 1 < to) {
            if (raw[idx] == '*' && raw[idx + 1] == '*') {
                // Handle ***bold and italic***: match the outer ** at the end of an exact triple run.
                if (idx + 2 < to && raw[idx + 2] == '*' && (idx + 3 >= to || raw[idx + 3] != '*')) {
                    return if (idx + 1 > from) idx + 1 else -1
                }
                return if (idx > from) idx else -1
            }
            idx++
        }
        return -1
    }

    private fun findClosingItalicMarker(raw: String, from: Int, to: Int): Int {
        var idx = from
        while (idx < to) {
            if (raw[idx] == '*') {
                if (idx + 1 < to && raw[idx + 1] == '*') {
                    // Skip bold markers inside italic text so we pair the outer single '*'.
                    idx += 2
                    continue
                }
                return if (idx > from) idx else -1
            }
            idx++
        }
        return -1
    }

    private fun indexOfIgnoreCase(raw: String, needle: String, from: Int, to: Int): Int {
        val len = needle.length
        var idx = from
        while (idx + len <= to) {
            if (raw.regionMatches(idx, needle, 0, len, ignoreCase = true)) {
                return if (idx > from) idx else -1
            }
            idx++
        }
        return -1
    }
}
