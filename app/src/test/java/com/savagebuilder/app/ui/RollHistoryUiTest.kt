package com.savagebuilder.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.screens.CharacterSheetScreen
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class RollHistoryUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository
    private lateinit var context: Context

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        SwadeCatalog.init(context)
        AppSettingsRepository.getInstance(context).apply {
            resetToDefaults()
            setLanguage(AppLanguage.RU)
        }
        tempRoot = Files.createTempDirectory("roll_history_ui_test").toFile()
        repository = CharacterRepository(
            storageDir = File(tempRoot, "characters"),
            shareCacheDir = File(tempRoot, "shared"),
            portraitsDir = File(tempRoot, "portraits")
        )
    }

    @After
    fun tearDown() {
        AppSettingsRepository.getInstance(context).resetToDefaults()
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    @Test
    fun `CharacterSheet top bar shows roll history button, empty popover, and expandable spoilers up to 10`() {
        val charId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Джон Доу",
                    agilityDie = 8L,
                    wounds = 1L,
                    isFinalized = true
                )
            ).getOrThrow()
        }

        val viewModel = CharacterSheetViewModel(repository, charId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = viewModel,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("topbar_roll_history_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Top bar displays both History button and Bennies control
        composeRule.onNodeWithTag("topbar_roll_history_button").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_bennies_control").assertIsDisplayed()

        // Empty state when opened before any rolls
        composeRule.onNodeWithTag("topbar_roll_history_button").performClick()
        composeRule.onNodeWithTag("roll_history_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("roll_history_popover_title").assertTextEquals("История бросков")
        composeRule.onNodeWithTag("roll_history_empty_state").assertIsDisplayed()

        // Perform 11 rolls through ViewModel to verify UI caps at 10 and renders newest first
        composeRule.runOnUiThread {
            repeat(10) { idx ->
                viewModel.rollDice(label = "Стрельба #$idx", dieSides = 8, bonusModifier = 1)
            }
            viewModel.rollRunning()
            viewModel.clearDiceRoll()
        }
        composeRule.waitForIdle()

        // Popover shows plain title, Running roll at index 0, and Стрельба #9 at index 1
        composeRule.onNodeWithTag("roll_history_popover_title").assertTextEquals("История бросков")
        composeRule.onNodeWithTag("roll_history_item_0").assertIsDisplayed()
        composeRule.onNodeWithText("Бег").assertIsDisplayed()
        composeRule.onNodeWithTag("roll_history_item_1").assertIsDisplayed()
        composeRule.onNodeWithText("Стрельба #9").assertIsDisplayed()

        // Oldest roll (#0) was evicted
        assertTrue(composeRule.onAllNodesWithText("Стрельба #0").fetchSemanticsNodes().isEmpty())

        // Spoilers are collapsed initially
        assertTrue(
            composeRule.onAllNodesWithTag("roll_history_spoiler_0", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithTag("roll_history_spoiler_1", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )

        // Tap item 1 (Trait roll) to expand spoiler and inspect full calculation breakdown
        composeRule.onNodeWithTag("roll_history_item_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roll_history_spoiler_1", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Расчёт броска", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Tap item 1 again to collapse spoiler
        composeRule.onNodeWithTag("roll_history_item_1").performClick()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithTag("roll_history_spoiler_1", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }
}
