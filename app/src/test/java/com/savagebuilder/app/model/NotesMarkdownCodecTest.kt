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

    @Test
    fun parseBlocks_classifiesHeadingLevels() {
        val text = "# Title\n## Subtitle\n### Section\n#### Too deep"
        val blocks = NotesMarkdownCodec.parseBlocks(text)
        assertEquals(4, blocks.size)
        assertEquals(NoteBlock.Heading(0, 1, "Title"), blocks[0])
        assertEquals(NoteBlock.Heading(1, 2, "Subtitle"), blocks[1])
        assertEquals(NoteBlock.Heading(2, 3, "Section"), blocks[2])
        assertEquals(NoteBlock.Paragraph(3, "#### Too deep"), blocks[3])
    }

    @Test
    fun toggleHeadingLevel_addsSwitchesAndRemovesPrefix() {
        val base = TextFieldValue("Intro", TextRange(5, 5))
        val h1 = NotesMarkdownCodec.toggleHeadingLevel(base, 1)
        assertEquals("# Intro", h1.text)
        assertEquals(TextRange(7, 7), h1.selection)

        val h2 = NotesMarkdownCodec.toggleHeadingLevel(h1, 2)
        assertEquals("## Intro", h2.text)
        assertEquals(TextRange(8, 8), h2.selection)

        val removed = NotesMarkdownCodec.toggleHeadingLevel(h2, 2)
        assertEquals("Intro", removed.text)
        assertEquals(TextRange(5, 5), removed.selection)
    }

    @Test
    fun toggleCheckboxAtCursor_insertsOrTogglesCurrentLine() {
        val plain = TextFieldValue("Pack rations", TextRange(4, 4))
        val inserted = NotesMarkdownCodec.toggleCheckboxAtCursor(plain)
        assertEquals("- [ ] Pack rations", inserted.text)

        val checked = NotesMarkdownCodec.toggleCheckboxAtCursor(inserted)
        assertEquals("- [x] Pack rations", checked.text)

        val unchecked = NotesMarkdownCodec.toggleCheckboxAtCursor(checked)
        assertEquals("- [ ] Pack rations", unchecked.text)
    }

    @Test
    fun lineIndexAndCheckboxPrefixRange_locateExpectedRanges() {
        val text = "Intro\n- [ ] Find clue\n- [x] Camp"
        assertEquals(0, NotesMarkdownCodec.lineIndexAtOffset(text, 0))
        assertEquals(0, NotesMarkdownCodec.lineIndexAtOffset(text, 5))
        assertEquals(1, NotesMarkdownCodec.lineIndexAtOffset(text, 6))
        assertEquals(2, NotesMarkdownCodec.lineIndexAtOffset(text, text.length))

        assertEquals(null, NotesMarkdownCodec.findCheckboxPrefixRange(text, 0))
        assertEquals(6 until 12, NotesMarkdownCodec.findCheckboxPrefixRange(text, 1))
        assertEquals("- [ ] ", text.substring(NotesMarkdownCodec.findCheckboxPrefixRange(text, 1)!!))
        assertEquals("- [x] ", text.substring(NotesMarkdownCodec.findCheckboxPrefixRange(text, 2)!!))
        assertEquals(null, NotesMarkdownCodec.findCheckboxPrefixRange(text, 9))
    }

    @Test
    fun handleNewlineContinuation_autoIncrementsNumberedListAndExitsOnEmptyItem() {
        val prev1 = TextFieldValue("1. First item", TextRange(13, 13))
        val rawNext1 = TextFieldValue("1. First item\n", TextRange(14, 14))
        val cont1 = NotesMarkdownCodec.handleNewlineContinuation(prev1, rawNext1)
        assertEquals("1. First item\n2. ", cont1.text)
        assertEquals(TextRange(17, 17), cont1.selection)

        val prev2 = TextFieldValue("1. First item\n2. Second", TextRange(23, 23))
        val rawNext2 = TextFieldValue("1. First item\n2. Second\n", TextRange(24, 24))
        val cont2 = NotesMarkdownCodec.handleNewlineContinuation(prev2, rawNext2)
        assertEquals("1. First item\n2. Second\n3. ", cont2.text)
        assertEquals(TextRange(27, 27), cont2.selection)

        // Pressing Enter on an empty numbered line exits the list.
        val prevEmpty = TextFieldValue("1. First item\n2. ", TextRange(17, 17))
        val rawNextEmpty = TextFieldValue("1. First item\n2. \n", TextRange(18, 18))
        val exited = NotesMarkdownCodec.handleNewlineContinuation(prevEmpty, rawNextEmpty)
        assertEquals("1. First item\n", exited.text)
        assertEquals(TextRange(14, 14), exited.selection)
    }

    @Test
    fun handleNewlineContinuation_splitsNumberedItemMidLine() {
        val prev = TextFieldValue("1. AlphaBeta", TextRange(8, 8))
        val rawNext = TextFieldValue("1. Alpha\nBeta", TextRange(9, 9))
        val cont = NotesMarkdownCodec.handleNewlineContinuation(prev, rawNext)
        assertEquals("1. Alpha\n2. Beta", cont.text)
        assertEquals(TextRange(12, 12), cont.selection)
    }

    @Test
    fun handleNewlineContinuation_continuesCheckboxesAndExitsOnEmptyItem() {
        val prevOpen = TextFieldValue("- [ ] Pack gear", TextRange(15, 15))
        val rawNextOpen = TextFieldValue("- [ ] Pack gear\n", TextRange(16, 16))
        val contOpen = NotesMarkdownCodec.handleNewlineContinuation(prevOpen, rawNextOpen)
        assertEquals("- [ ] Pack gear\n- [ ] ", contOpen.text)
        assertEquals(TextRange(22, 22), contOpen.selection)

        // Checked item continues with an unchecked checkbox, preserving indent and bullet.
        val prevDone = TextFieldValue("  * [x] Done", TextRange(12, 12))
        val rawNextDone = TextFieldValue("  * [x] Done\n", TextRange(13, 13))
        val contDone = NotesMarkdownCodec.handleNewlineContinuation(prevDone, rawNextDone)
        assertEquals("  * [x] Done\n  * [ ] ", contDone.text)
        assertEquals(TextRange(21, 21), contDone.selection)

        // Empty checkbox exits list.
        val prevEmpty = TextFieldValue("- [ ] ", TextRange(6, 6))
        val rawNextEmpty = TextFieldValue("- [ ] \n", TextRange(7, 7))
        val exited = NotesMarkdownCodec.handleNewlineContinuation(prevEmpty, rawNextEmpty)
        assertEquals("", exited.text)
        assertEquals(TextRange(0, 0), exited.selection)
    }

    @Test
    fun handleNewlineContinuation_ignoresPlainTextAndPaste() {
        val prevPlain = TextFieldValue("Hello world", TextRange(11, 11))
        val nextPlain = TextFieldValue("Hello world\n", TextRange(12, 12))
        assertEquals(nextPlain, NotesMarkdownCodec.handleNewlineContinuation(prevPlain, nextPlain))

        val prevList = TextFieldValue("1. Item", TextRange(7, 7))
        val pasted = TextFieldValue("1. Item\nExtra\n", TextRange(14, 14))
        assertEquals(pasted, NotesMarkdownCodec.handleNewlineContinuation(prevList, pasted))
    }
}
