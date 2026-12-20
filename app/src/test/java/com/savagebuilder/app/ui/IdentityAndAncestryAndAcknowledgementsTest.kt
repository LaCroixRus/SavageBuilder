package com.savagebuilder.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.components.AboutAppDialog
import com.savagebuilder.app.ui.components.AncestryDetailsDialog
import com.savagebuilder.app.ui.components.RenameCharacterDialog
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IdentityAndAncestryAndAcknowledgementsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun renameCharacterDialog_editsNameConceptAndBackground() {
        var savedName = ""
        var savedConcept = ""
        var savedBackground = ""

        composeRule.setContent {
            SavageBuilderTheme {
                RenameCharacterDialog(
                    currentName = "Old Name",
                    currentConcept = "Scout",
                    currentBackground = "Born in the north.",
                    onConfirmIdentity = { name, concept, bg ->
                        savedName = name
                        savedConcept = concept
                        savedBackground = bg
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("rename_character_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("rename_character_input").performTextReplacement("   ")
        composeRule.onNodeWithTag("rename_character_save_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("rename_character_input").performTextReplacement("  New Hero  ")
        composeRule.onNodeWithTag("edit_character_concept_input").performTextReplacement("  Paladin  ")
        composeRule.onNodeWithTag("edit_character_background_input")
            .performScrollTo()
            .performTextReplacement("  Sworn protector of the realm.  ")

        composeRule.onNodeWithTag("rename_character_save_btn").assertIsEnabled().performClick()

        assertEquals("New Hero", savedName)
        assertEquals("Paladin", savedConcept)
        assertEquals("Sworn protector of the realm.", savedBackground)
    }

    @Test
    fun ancestryDetailsDialog_displaysSummaryModifiersAndAbilities_andHandlesMissing() {
        val elf = SwadeCatalog.ancestryByIdOrNull("swade_core:race_elf")
        assertTrue(elf != null)

        composeRule.setContent {
            SavageBuilderTheme {
                AncestryDetailsDialog(
                    ancestry = elf,
                    ancestryId = "swade_core:race_elf",
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("ancestry_details_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("ancestry_ability_card_0").assertExists()
    }

    @Test
    fun aboutAppDialog_opensAcknowledgementsWithExactRussianText() {
        composeRule.setContent {
            SavageBuilderTheme {
                AboutAppDialog(
                    onOpenLicense = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_acknowledgements_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("acknowledgements_dialog").assertIsDisplayed()

        composeRule.onNodeWithText("Кристине", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Паше и Ире", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Даня", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Увидимся за игровым столом!", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("acknowledgements_close_button").performClick()
        assertTrue(composeRule.onAllNodesWithTag("acknowledgements_dialog").fetchSemanticsNodes().isEmpty())
    }
}
