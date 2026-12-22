package com.savagebuilder.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.AdvancementRewardModal
import com.savagebuilder.app.ui.components.PlayerNotesEditorDialog
import com.savagebuilder.app.ui.components.PlayerNotesPreviewCard
import com.savagebuilder.app.ui.components.PortraitDecodeError
import com.savagebuilder.app.ui.components.PortraitDecodeResult
import com.savagebuilder.app.ui.components.PortraitImageProcessor
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesAndPortraitBugfixTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun portraitDecode_returnsTypedFailureForMissingOrEmptyFile() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val missingFile = File(context.cacheDir, "does_not_exist_portrait.jpg")
        val missingResult = PortraitImageProcessor.decodeBitmapResultFromUri(
            context = context,
            uri = Uri.fromFile(missingFile)
        )
        assertTrue(missingResult is PortraitDecodeResult.Failure)

        val emptyFile = File.createTempFile("empty_portrait_", ".jpg", context.cacheDir)
        try {
            val emptyResult = PortraitImageProcessor.decodeBitmapResultFromUri(
                context = context,
                uri = Uri.fromFile(emptyFile)
            )
            assertTrue(emptyResult is PortraitDecodeResult.Failure)
            val err = (emptyResult as PortraitDecodeResult.Failure).error
            assertTrue(
                err == PortraitDecodeError.EMPTY_OR_UNREADABLE ||
                    err == PortraitDecodeError.UNSUPPORTED_FORMAT
            )
        } finally {
            emptyFile.delete()
        }
    }

    @Test
    fun portraitDecode_decodesValidFileUriAndProducesSoftwareBitmap() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validFile = File.createTempFile("valid_portrait_", ".png", context.cacheDir)
        try {
            val source = android.graphics.Bitmap.createBitmap(
                16,
                16,
                android.graphics.Bitmap.Config.ARGB_8888
            )
            validFile.outputStream().use { out ->
                source.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            }
            source.recycle()

            val result = PortraitImageProcessor.decodeBitmapResultFromUri(
                context = context,
                uri = Uri.fromFile(validFile)
            )
            assertTrue(result is PortraitDecodeResult.Success)
            val decoded = (result as PortraitDecodeResult.Success).bitmap
            assertTrue(decoded.width > 0 && decoded.height > 0)
            // Software bitmap must be usable by Canvas & JPEG compression without throwing.
            val jpegBytes = PortraitImageProcessor.encodeFullPortraitJpegBytes(decoded)
            assertTrue(jpegBytes.isNotEmpty())
            decoded.recycle()
        } finally {
            validFile.delete()
        }
    }

    @Test
    fun playerNotesPreviewCard_rendersHeadingTogglesCheckboxAndOpensEditor() {
        var latestNotes = "# Quest Log\n- [ ] Find map\n- [x] Meet contact"
        var openCalls = 0

        composeRule.setContent {
            SavageBuilderTheme {
                var notesState by remember { mutableStateOf(latestNotes) }
                PlayerNotesPreviewCard(
                    notes = notesState,
                    onNotesChange = {
                        notesState = it
                        latestNotes = it
                    },
                    onOpenEditor = { openCalls++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notes_preview_heading_1_0", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Quest Log", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("notes_preview_checkbox_1").performClick()
        assertEquals("# Quest Log\n- [x] Find map\n- [x] Meet contact", latestNotes)

        composeRule.onNodeWithTag("notes_open_editor_btn").performClick()
        assertEquals(1, openCalls)
    }

    @Test
    fun playerNotesEditorDialog_usesSinglePaneLivePreviewAndVerticalRightToolbar() {
        var savedNotes = ""

        composeRule.setContent {
            SavageBuilderTheme {
                var notesState by remember { mutableStateOf(savedNotes) }
                PlayerNotesEditorDialog(
                    characterName = "Indiana",
                    notes = notesState,
                    onNotesChange = {
                        notesState = it
                        savedNotes = it
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("notes_tab_preview").assertDoesNotExist()
        composeRule.onNodeWithTag("notes_formatting_toolbar").assertIsDisplayed()
        val editorBounds = composeRule.onNodeWithTag("notes_editor_input")
            .fetchSemanticsNode().boundsInRoot
        val toolbarBounds = composeRule.onNodeWithTag("notes_formatting_toolbar")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected toolbar to sit to the right of editor (toolbar=$toolbarBounds, editor=$editorBounds)",
            toolbarBounds.left >= editorBounds.right
        )
        assertTrue(
            "Expected toolbar to start near the top of the editor area (toolbar=$toolbarBounds, editor=$editorBounds)",
            toolbarBounds.top <= editorBounds.top
        )
        composeRule.onNodeWithTag("notes_fmt_bold_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_italic_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_underline_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_strike_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_h1_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_h2_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_h3_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_numbered_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_checkbox_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_fmt_toggle_checkbox_btn").assertDoesNotExist()

        val editor = composeRule.onNodeWithTag("notes_editor_input")
        editor.performTextReplacement("Bring torch")
        assertEquals("Bring torch", savedNotes)

        composeRule.onNodeWithTag("notes_fmt_h1_btn").performClick()
        assertEquals("# Bring torch", savedNotes)
        composeRule.onNodeWithTag("notes_fmt_h1_btn").performClick()
        assertEquals("Bring torch", savedNotes)

        composeRule.onNodeWithTag("notes_fmt_checkbox_btn").performClick()
        assertEquals("- [ ] Bring torch", savedNotes)

        editor.performTextInput("\n")
        assertEquals("- [ ] Bring torch\n- [ ] ", savedNotes)

        editor.performTextReplacement("1. First step")
        editor.performTextInput("\n")
        assertEquals("1. First step\n2. ", savedNotes)
    }

    @Test
    fun advancementRewardModal_showsConfirmFabWithinBoundsWhenSelectionMade() {
        val hero = SwadeCharacter(
            id = "test_hero",
            name = "Test Hero",
            ancestryId = "swade_core:human"
        )

        composeRule.setContent {
            SavageBuilderTheme {
                AdvancementRewardModal(
                    character = hero,
                    targetStepIndex = 1,
                    onDefer = {},
                    onCancelDeferred = {},
                    onConfirmReward = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("adv_tab_3").performClick()
        composeRule.onNodeWithTag("adv_attr_item_strength").performClick()
        composeRule.onNodeWithTag("adv_modal_confirm_btn").assertIsDisplayed()
    }
}
