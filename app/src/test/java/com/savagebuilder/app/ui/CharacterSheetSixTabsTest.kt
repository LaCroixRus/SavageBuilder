package com.savagebuilder.app.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.screens.CharacterSheetScreen
import com.savagebuilder.app.ui.screens.realSheetPageIndex
import com.savagebuilder.app.ui.screens.shortestCircularPageDelta
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class CharacterSheetSixTabsTest {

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
        tempRoot = Files.createTempDirectory("six_tabs_tdd_test").toFile()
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

    private fun createHeroAndVm(character: SwadeCharacter): Pair<String, CharacterSheetViewModel> {
        val id = runBlocking { repository.createCharacter(character).getOrThrow() }
        val vm = CharacterSheetViewModel(repository, id)
        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(viewModel = vm, onNavigateBack = {})
            }
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        return id to vm
    }

    @Test
    fun `circular math handles six sheet pages shortest path`() {
        assertEquals(0, realSheetPageIndex(600_000, 6))
        assertEquals(5, realSheetPageIndex(599_999, 6))
        assertEquals(-1, shortestCircularPageDelta(from = 0, to = 5, pageCount = 6))
        assertEquals(1, shortestCircularPageDelta(from = 5, to = 0, pageCount = 6))
        assertEquals(2, shortestCircularPageDelta(from = 1, to = 3, pageCount = 6))
        assertEquals(-2, shortestCircularPageDelta(from = 3, to = 1, pageCount = 6))
        assertEquals(3, shortestCircularPageDelta(from = 1, to = 4, pageCount = 6))
    }

    @Test
    fun `six tabs show icons only when inactive and reveal full title including Силы when active`() {
        createHeroAndVm(
            SwadeCharacter(
                id = "",
                name = "ВкладкиТест",
                isFinalized = true,
                rank = "novice"
            )
        )

        val expectedRuTitles = listOf(
            "Персонаж",
            "Инвентарь",
            "Бой",
            "Силы",
            "Заметки",
            "Союзники"
        )

        // All 6 tabs exist with accessible contentDescription
        expectedRuTitles.forEachIndexed { idx, title ->
            composeRule.onNodeWithTag("sheet_tab_$idx").assertExists()
            val descs = composeRule.onNodeWithTag("sheet_tab_$idx")
                .fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
            assertTrue("Tab $idx missing contentDescription '$title': $descs", descs.contains(title))
        }

        // Only tab 0 label is shown initially; inactive tabs 1..5 have no visible label node
        composeRule.onNodeWithTag("sheet_tab_0").assertIsSelected()
        composeRule.onNodeWithTag("sheet_tab_label_0", useUnmergedTree = true).assertIsDisplayed()
        (1..5).forEach { idx ->
            assertTrue(
                "Inactive tab $idx should not display text label",
                composeRule.onAllNodesWithTag("sheet_tab_label_$idx", useUnmergedTree = true)
                    .fetchSemanticsNodes().isEmpty()
            )
        }

        // Switch to tab 3 ("Силы") and verify full label appears while tab 0 collapses
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_magic").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_3").assertIsSelected()
        composeRule.onNodeWithTag("sheet_tab_label_3", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithTag("sheet_tab_label_0", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithText("Силы", useUnmergedTree = true).assertIsDisplayed()

        // Switch to tab 5 ("Союзники") and verify swipe right from 0 wraps directly to 5
        composeRule.onNodeWithTag("sheet_tab_0").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_horizontal_pager").performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_allies").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_5").assertIsSelected()
        composeRule.onNodeWithTag("sheet_tab_label_5", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_horizontal_pager").performTouchInput { swipeLeft() }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `overview splits attributes and skills into separate cards and excludes inventory and notes`() {
        createHeroAndVm(
            SwadeCharacter(
                id = "",
                name = "РаздельныйГерой",
                background = "Ветеран северных походов",
                isFinalized = true,
                rank = "novice",
                notes = "# Секретный план\n- [ ] Проверить ловушку",
                purseMoney = 500L,
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "rope_1",
                        customName = "Верёвка",
                        category = GearCategory.MISC,
                        quantity = 1,
                        containerId = InventoryContainers.BACKPACK_ID
                    )
                )
            )
        )

        composeRule.onNodeWithTag("sheet_page_overview")
            .performScrollToNode(hasTestTag("overview_attributes_card"))
        composeRule.onNodeWithTag("overview_attributes_card").assertIsDisplayed()

        composeRule.onNodeWithTag("sheet_page_overview")
            .performScrollToNode(hasTestTag("overview_skills_card"))
        composeRule.onNodeWithTag("overview_skills_card").assertIsDisplayed()

        // Ensure Inventory and Notes are NOT rendered on Overview anymore
        assertTrue(composeRule.onAllNodesWithTag("inventory_add_catalog_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("notes_preview_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Верёвка").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Секретный план").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `inventory tab hosts purse and all containers including custom containers`() {
        createHeroAndVm(
            SwadeCharacter(
                id = "",
                name = "Купец",
                isFinalized = true,
                rank = "novice",
                purseMoney = 350L,
                inventoryContainers = listOf(
                    InventoryContainer(id = "custom_saddle", name = "Седельные сумки", isSystem = false)
                ),
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "lantern_1",
                        customName = "Фонарь",
                        category = GearCategory.MISC,
                        quantity = 2,
                        containerId = "custom_saddle"
                    )
                )
            )
        )

        composeRule.onNodeWithTag("sheet_tab_1").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_inventory").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("inventory_add_catalog_button").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_page_inventory")
            .performScrollToNode(hasText("Седельные сумки", substring = true))
        composeRule.onNodeWithText("Седельные сумки", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_page_inventory")
            .performScrollToNode(hasText("Фонарь"))
        composeRule.onNodeWithText("Фонарь").assertIsDisplayed()
    }

    @Test
    fun `notes tab renders full note without truncation toggles checkboxes live and opens editor on tap`() {
        val longNotes = buildString {
            appendLine("# Журнал экспедиции")
            appendLine("- [ ] Найти ключ")
            appendLine("- [x] Поговорить с трактирщиком")
            for (i in 1..10) {
                appendLine("Запись дневника номер $i")
            }
        }.trimEnd()

        val (_, vm) = createHeroAndVm(
            SwadeCharacter(
                id = "",
                name = "Летописец",
                isFinalized = true,
                rank = "novice",
                notes = longNotes
            )
        )

        composeRule.onNodeWithTag("sheet_tab_4").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_notes").fetchSemanticsNodes().isNotEmpty()
        }

        // All blocks beyond the old 8-block preview limit are rendered
        composeRule.onNodeWithTag("notes_page_scroll")
            .performScrollToNode(hasText("Запись дневника номер 10"))
        composeRule.onNodeWithText("Запись дневника номер 10").assertIsDisplayed()

        // Checkbox toggle mutates note text WITHOUT opening editor
        composeRule.onNodeWithTag("notes_page_scroll")
            .performScrollToNode(hasTestTag("notes_page_checkbox_1"))
        composeRule.onNodeWithTag("notes_page_checkbox_1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        val updated = runBlocking { vm.uiState.first { it.character?.notes?.contains("- [x] Найти ключ") == true } }
        assertTrue(updated.character!!.notes.contains("- [x] Найти ключ"))
        assertTrue(composeRule.onAllNodesWithTag("notes_editor_dialog").fetchSemanticsNodes().isEmpty())

        // Tapping note reading area opens editor dialog
        composeRule.onNodeWithTag("notes_page_scroll")
            .performScrollToNode(hasTestTag("notes_page_body"))
        composeRule.onNodeWithTag("notes_page_body").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("notes_editor_dialog").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `notes tab empty state prompts user and opens editor on click`() {
        createHeroAndVm(
            SwadeCharacter(
                id = "",
                name = "ЧистыйЛист",
                isFinalized = true,
                rank = "novice",
                notes = ""
            )
        )

        composeRule.onNodeWithTag("sheet_tab_4").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_notes").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("notes_empty_hint", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("notes_page_body").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("notes_editor_dialog").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `allies tab shows empty state with add ally action`() {
        createHeroAndVm(
            SwadeCharacter(
                id = "",
                name = "Капитан",
                isFinalized = true,
                rank = "novice"
            )
        )

        composeRule.onNodeWithTag("sheet_tab_5").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_allies").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("allies_empty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("allies_add_empty_btn").assertExists()
        assertTrue(
            composeRule.onNodeWithTag("allies_add_empty_btn")
                .fetchSemanticsNode().config.contains(SemanticsActions.OnClick)
        )
    }

    @Test
    fun `english locale shows Powers on active tab 3`() {
        AppSettingsRepository.getInstance(context).setLanguage(AppLanguage.EN)
        createHeroAndVm(
            SwadeCharacter(
                id = "",
                name = "ArcaneHero",
                isFinalized = true,
                rank = "novice"
            )
        )
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_magic").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Powers", useUnmergedTree = true).assertIsDisplayed()
    }
}
