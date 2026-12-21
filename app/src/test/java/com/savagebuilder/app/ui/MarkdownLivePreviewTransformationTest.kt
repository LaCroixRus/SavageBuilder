package com.savagebuilder.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.ui.components.MarkdownLivePreviewTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownLivePreviewTransformationTest {

    private val headingColor = Color(0xFFD4AF37)
    private val markerColor = Color(0xFF888888)
    private val checkboxColor = Color(0xFFD4AF37)
    private val checkedTaskColor = Color(0xFF666666)
    private val numberedPrefixColor = Color(0xFFD4AF37)

    private fun transform(
        raw: String,
        selection: TextRange,
        composition: TextRange? = null
    ) = MarkdownLivePreviewTransformation(
        selection = selection,
        composition = composition,
        headingColor = headingColor,
        markerColor = markerColor,
        checkboxColor = checkboxColor,
        checkedTaskColor = checkedTaskColor,
        numberedPrefixColor = numberedPrefixColor
    ).filter(AnnotatedString(raw))

    @Test
    fun headings_hideHashesWhenCursorIsOnAnotherLineAndRevealWhenActive() {
        val raw = "# Title\nBody"
        val hidden = transform(raw, TextRange(raw.length))
        assertEquals("Title\nBody", hidden.text.text)
        val hiddenSpan = hidden.text.spanStyles.first { it.start == 0 && it.end == 5 }
        assertEquals(22.sp, hiddenSpan.item.fontSize)
        assertEquals(FontWeight.Bold, hiddenSpan.item.fontWeight)

        val revealed = transform(raw, TextRange(2))
        assertEquals("# Title\nBody", revealed.text.text)
        val markerSpan = revealed.text.spanStyles.first { it.start == 0 && it.end == 2 }
        assertEquals(markerColor, markerSpan.item.color)
        assertEquals(22.sp, markerSpan.item.fontSize)
        val textSpan = revealed.text.spanStyles.first { it.start == 2 && it.end == 7 }
        assertEquals(headingColor, textSpan.item.color)
        assertEquals(FontWeight.Bold, textSpan.item.fontWeight)
    }

    @Test
    fun inlineMarkers_hideWhenInactiveAndRevealOnCursorSelectionOrComposition() {
        val raw = "**bold** *it* ~~del~~ <u>ul</u>"
        val hidden = transform(raw, TextRange(0))
        // Cursor is at index 0, which touches **bold**, so **bold** is revealed while others stay hidden.
        assertEquals("**bold** it del ul", hidden.text.text)

        val allHidden = transform("Intro\n**bold** *it* ~~del~~ <u>ul</u>", TextRange(0))
        assertEquals("Intro\nbold it del ul", allHidden.text.text)
        assertTrue(allHidden.text.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(allHidden.text.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
        assertTrue(allHidden.text.spanStyles.any { it.item.textDecoration == TextDecoration.LineThrough })
        assertTrue(allHidden.text.spanStyles.any { it.item.textDecoration == TextDecoration.Underline })

        // Selection overlapping ~~del~~ reveals it even while cursor start is earlier/later.
        val selOverlap = transform(raw, TextRange(16, 19))
        assertTrue(selOverlap.text.text.contains("~~del~~"))
        assertTrue(!selOverlap.text.text.contains("<u>"))

        // Active IME composition touching <u>ul</u> reveals it.
        val compOverlap = transform(raw, TextRange(0), composition = TextRange(25, 28))
        assertTrue(compOverlap.text.text.contains("<u>ul</u>"))
    }

    @Test
    fun checkboxes_substituteGlyphsWhenInactiveAndRevealRawWhenCursorOnLine() {
        val raw = "- [ ] Open\n- [x] Done\nOther"
        val inactive = transform(raw, TextRange(raw.length))
        assertEquals("☐ Open\n☑ Done\nOther", inactive.text.text)

        val doneSpan = inactive.text.spanStyles.first {
            inactive.text.text.substring(it.start, it.end) == "Done"
        }
        assertEquals(TextDecoration.LineThrough, doneSpan.item.textDecoration)
        assertEquals(checkedTaskColor, doneSpan.item.color)

        val activeFirst = transform(raw, TextRange(3))
        assertEquals("- [ ] Open\n☑ Done\nOther", activeFirst.text.text)
    }

    @Test
    fun offsetMapping_isMonotonicAndInBoundsForDiverseInputs() {
        val samples = listOf(
            "",
            "# H1\n## H2\n### H3\nPlain",
            "- [ ] Todo\n- [x] **Done** *now*\n1. First",
            "<u>~~nested **all** *here*~~</u>",
            "Unmatched * and ~~ and <u>open"
        )

        for (raw in samples) {
            val cursors = listOf(0, raw.length / 2, raw.length)
            for (cursor in cursors) {
                val result = transform(raw, TextRange(cursor))
                val transLen = result.text.length
                val mapping = result.offsetMapping

                var prevTrans = -1
                for (i in 0..raw.length) {
                    val mapped = mapping.originalToTransformed(i)
                    assertTrue(
                        "orig->trans out of bounds for '$raw' at $i: $mapped (max=$transLen)",
                        mapped in 0..transLen
                    )
                    assertTrue(
                        "orig->trans not monotonic for '$raw' at $i: $mapped < $prevTrans",
                        mapped >= prevTrans
                    )
                    prevTrans = mapped
                }

                var prevOrig = -1
                for (j in 0..transLen) {
                    val mapped = mapping.transformedToOriginal(j)
                    assertTrue(
                        "trans->orig out of bounds for '$raw' at $j: $mapped (max=${raw.length})",
                        mapped in 0..raw.length
                    )
                    assertTrue(
                        "trans->orig not monotonic for '$raw' at $j: $mapped < $prevOrig",
                        mapped >= prevOrig
                    )
                    prevOrig = mapped
                }
            }
        }
    }
}
