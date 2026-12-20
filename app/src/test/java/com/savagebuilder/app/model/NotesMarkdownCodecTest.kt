package com.savagebuilder.app.model

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesMarkdownCodecTest {

    @Test
    fun applyInlineFormat_wrapsSelectionAndUnwrapsOnSecondCall() {
        val initial = TextFieldValue("Hello Hero", TextRange(6, 10))
        val bolded = NotesMarkdownCodec.applyInlineFormat(initial, InlineNoteStyle.BOLD)
        assertEquals("Hello **Hero**", bolded.text)
        assertEquals(TextRange(8, 12), bolded.selection)

        val unbolded = NotesMarkdownCodec.applyInlineFormat(bolded, InlineNoteStyle.BOLD)
        assertEquals("Hello Hero", unbolded.text)
        assertEquals(TextRange(6, 10), unbolded.selection)
    }

    @Test
    fun applyInlineFormat_insertsEmptyPairAndPlacesCursorInside() {
        val initial = TextFieldValue("Note: ", TextRange(6, 6))
        val underlined = NotesMarkdownCodec.applyInlineFormat(initial, InlineNoteStyle.UNDERLINE)
        assertEquals("Note: <u></u>", underlined.text)
        assertEquals(TextRange(9, 9), underlined.selection)
    }

    @Test
    fun applyInlineFormat_supportsAllInlineStyles() {
        val base = TextFieldValue("text", TextRange(0, 4))
        assertEquals("**text**", NotesMarkdownCodec.applyInlineFormat(base, InlineNoteStyle.BOLD).text)
        assertEquals("*text*", NotesMarkdownCodec.applyInlineFormat(base, InlineNoteStyle.ITALIC).text)
        assertEquals("<u>text</u>", NotesMarkdownCodec.applyInlineFormat(base, InlineNoteStyle.UNDERLINE).text)
        assertEquals("~~text~~", NotesMarkdownCodec.applyInlineFormat(base, InlineNoteStyle.STRIKETHROUGH).text)
    }

    @Test
    fun insertNumberedListLine_autoIncrementsFromCurrentAndPreviousLines() {
        val empty = NotesMarkdownCodec.insertNumberedListLine(TextFieldValue("", TextRange(0, 0)))
        assertEquals("1. ", empty.text)
        assertEquals(TextRange(3, 3), empty.selection)

        val second = NotesMarkdownCodec.insertNumberedListLine(
            TextFieldValue("1. Find clue", TextRange(12, 12))
        )
        assertEquals("1. Find clue\n2. ", second.text)
        assertEquals(TextRange(16, 16), second.selection)

        val afterBlankNext = NotesMarkdownCodec.insertNumberedListLine(
            TextFieldValue("2. Talk to sheriff\n", TextRange(19, 19))
        )
        assertEquals("2. Talk to sheriff\n3. ", afterBlankNext.text)
    }

    @Test
    fun insertCheckboxLine_andToggleCheckboxAtLine() {
        val first = NotesMarkdownCodec.insertCheckboxLine(TextFieldValue("", TextRange(0, 0)))
        assertEquals("- [ ] ", first.text)

        val multi = "- [ ] Buy rope\nPlain line\n- [x] Visit tavern"
        val checkedFirst = NotesMarkdownCodec.toggleCheckboxAtLine(multi, 0)
        assertEquals("- [x] Buy rope\nPlain line\n- [x] Visit tavern", checkedFirst)

        val uncheckedLast = NotesMarkdownCodec.toggleCheckboxAtLine(checkedFirst, 2)
        assertEquals("- [x] Buy rope\nPlain line\n- [ ] Visit tavern", uncheckedLast)

        // Non-checkbox line remains untouched.
        assertEquals(uncheckedLast, NotesMarkdownCodec.toggleCheckboxAtLine(uncheckedLast, 1))
    }

    @Test
    fun parseBlocks_preservesIndicesAndClassifiesLines() {
        val text = "Intro\n\n1. Step one\n- [ ] Task\n- [x] Done"
        val blocks = NotesMarkdownCodec.parseBlocks(text)
        assertEquals(5, blocks.size)
        assertTrue(blocks[0] is NoteBlock.Paragraph)
        assertTrue(blocks[1] is NoteBlock.Blank)
        assertEquals(NoteBlock.Numbered(2, 1, "Step one"), blocks[2])
        assertEquals(NoteBlock.Checkbox(3, false, "Task"), blocks[3])
        assertEquals(NoteBlock.Checkbox(4, true, "Done"), blocks[4])
    }

    @Test
    fun parseInlineSpans_appliesMixedAndNestedStylesAndCombinesDecorations() {
        val parsed = NotesMarkdownCodec.parseInlineSpans(
            "**bold** *italic* <u>~~both~~</u> ***tri***"
        )
        assertEquals("bold italic both tri", parsed.text)

        val boldSpan = parsed.spanStyles.first { it.start == 0 && it.end == 4 }
        assertEquals(FontWeight.Bold, boldSpan.item.fontWeight)

        val italicSpan = parsed.spanStyles.first { it.start == 5 && it.end == 11 }
        assertEquals(FontStyle.Italic, italicSpan.item.fontStyle)

        val bothSpan = parsed.spanStyles.first { it.start == 12 && it.end == 16 }
        assertEquals(
            TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough)),
            bothSpan.item.textDecoration
        )

        val triSpan = parsed.spanStyles.first { it.start == 17 && it.end == 20 }
        assertEquals(FontWeight.Bold, triSpan.item.fontWeight)
        assertEquals(FontStyle.Italic, triSpan.item.fontStyle)
    }

    @Test
    fun parseInlineSpans_leavesUnmatchedMarkersAndPlainTextIntact() {
        val unmatched = NotesMarkdownCodec.parseInlineSpans("Price *5 and <u>open ~~text")
        assertEquals("Price *5 and <u>open ~~text", unmatched.text)
        assertTrue(unmatched.spanStyles.isEmpty())

        val plain = NotesMarkdownCodec.parseInlineSpans("Just regular campaign notes")
        assertEquals("Just regular campaign notes", plain.text)
        assertFalse(plain.spanStyles.isNotEmpty())
    }
}
