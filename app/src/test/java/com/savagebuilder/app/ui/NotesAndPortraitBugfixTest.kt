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
    fun playerNotesPreviewCard_togglesCheckboxAndOpensEditor() {
        var latestNotes = "- [ ] Find map\n- [x] Meet contact"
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

        composeRule.onNodeWithTag("notes_preview_checkbox_0").performClick()
        assertEquals("- [x] Find map\n- [x] Meet contact", latestNotes)

        composeRule.onNodeWithTag("notes_open_editor_btn").performClick()
        assertEquals(1, openCalls)
    }

    @Test
    fun playerNotesEditorDialog_formatsAutoSavesAndTogglesInPreviewTab() {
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

        composeRule.onNodeWithTag("notes_editor_input").performTextReplacement("Bring torch")
        assertEquals("Bring torch", savedNotes)

        composeRule.onNodeWithTag("notes_fmt_checkbox_btn").performClick()
        assertEquals("- [ ] Bring torch", savedNotes)

        composeRule.onNodeWithTag("notes_tab_preview").performClick()
        composeRule.onNodeWithTag("notes_editor_preview").assertIsDisplayed()
        composeRule.onNodeWithText("Bring torch").assertIsDisplayed()

        composeRule.onNodeWithTag("notes_editor_preview_checkbox_0").performClick()
        assertEquals("- [x] Bring torch", savedNotes)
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
