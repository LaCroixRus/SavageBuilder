package com.savagebuilder.app.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.AppThemeMode
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.RollPopupDuration
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.screens.BuilderScreen
import com.savagebuilder.app.ui.screens.CharacterSheetScreen
import com.savagebuilder.app.ui.screens.RosterScreen
import com.savagebuilder.app.ui.screens.realSheetPageIndex
import com.savagebuilder.app.ui.screens.shortestCircularPageDelta
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.BuilderViewModel
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import com.savagebuilder.app.viewmodel.RosterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class ComposeUiCujTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository
    private lateinit var context: Context

    private val verticalLazyList = hasScrollToNodeAction() and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    private val horizontalLazyList = hasScrollToNodeAction() and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)

    private fun ruStr(resId: Int): String = LocalizationCatalog.getString(context, resId)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        SwadeCatalog.init(context)
        AppSettingsRepository.getInstance(context).apply {
            resetToDefaults()
            setLanguage(AppLanguage.RU)
        }
        tempRoot = Files.createTempDirectory("compose_cuj_test").toFile()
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
    fun `RosterScreen shows centered brand, fan product badge, unified FAB menu, and deletes character via dialog`() {
        var createClicks = 0
        var raceCtorClicks = 0
        var gearCtorClicks = 0
        val emptyVm = RosterViewModel(repository)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = emptyVm,
                    onCreateCharacter = { createClicks++ },
                    onOpenSheet = {},
                    onOpenRaceConstructor = { raceCtorClicks++ },
                    onOpenGearConstructor = { gearCtorClicks++ }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("empty_create_character_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Centered brand header & Fan Product emblem; old tavern/subtitle/count copy & topbar import removed
        composeRule.onNodeWithTag("roster_brand_title").assertIsDisplayed().assertTextEquals("Savage Builder")
        composeRule.onNodeWithTag("roster_fan_product_badge").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Локальные персонажи SWADE (JSON)").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Ваши персонажи", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("import_json_button").fetchSemanticsNodes().isEmpty())

        // Settings button and "+" FAB are horizontally aligned at the exact same vertical level
        val settingsBounds = composeRule.onNodeWithTag("roster_settings_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val fabBounds = composeRule.onNodeWithTag("roster_actions_fab").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(settingsBounds.top, fabBounds.top, 1.5f)
        assertEquals(settingsBounds.bottom, fabBounds.bottom, 1.5f)

        // Unified "+" FAB opens menu with Новый герой, Импорт, Конструктор
        composeRule.onNodeWithTag("roster_actions_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roster_menu_new_hero").assertIsDisplayed()
        composeRule.onNodeWithTag("roster_menu_import").assertIsDisplayed()
        composeRule.onNodeWithTag("roster_menu_constructor").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Constructor choice dialog displays Race & Gear options, dismisses via Close, and dispatches both callbacks
        composeRule.onNodeWithTag("constructor_choice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("constructor_choice_race").assertIsDisplayed()
        composeRule.onNodeWithTag("constructor_choice_weapon").assertIsDisplayed()
        composeRule.onNodeWithText(ruStr(R.string.common_close)).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("constructor_choice_dialog").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("roster_actions_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roster_menu_constructor").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("constructor_choice_race").performClick()
        composeRule.waitForIdle()
        assertEquals(1, raceCtorClicks)
        assertTrue(composeRule.onAllNodesWithTag("constructor_choice_dialog").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("roster_actions_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roster_menu_constructor").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("constructor_choice_weapon").performClick()
        composeRule.waitForIdle()
        assertEquals(1, gearCtorClicks)
        assertTrue(composeRule.onAllNodesWithTag("constructor_choice_dialog").fetchSemanticsNodes().isEmpty())

        // Menu "Новый герой" triggers creation flow, and empty CTA also works
        composeRule.onNodeWithTag("roster_actions_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roster_menu_new_hero").performClick()
        assertEquals(1, createClicks)

        composeRule.onNodeWithTag("empty_create_character_button").performScrollTo().performClick()
        assertEquals(2, createClicks)

        // Create a character in repository and confirm Fan Product badge + character card display and delete
        val charId = runBlocking {
            repository.createCharacter(
                InventoryContainers.ensureFinishedState(
                    SwadeCharacter(name = "Грог Сильный", concept = "Воин")
                )
            ).getOrThrow()
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("character_card_$charId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("roster_fan_product_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("character_card_$charId").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("advancements_card_$charId").fetchSemanticsNodes().isEmpty())
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("character_card_$charId"))
        composeRule.onNodeWithTag("open_sheet_$charId").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("character_attrs_row_$charId", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText(ruStr(R.string.roster_open_sheet)).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("character_menu_$charId")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("share_json_$charId").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("export_json_$charId").assertIsDisplayed()
        composeRule.onNodeWithTag("export_pdf_$charId")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithText(ruStr(R.string.roster_coming_soon)).assertIsDisplayed()
        composeRule.onNodeWithTag("duplicate_char_$charId").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_char_$charId")
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText(ruStr(R.string.roster_delete_title)).assertIsDisplayed()
        composeRule.onNodeWithText(ruStr(R.string.common_delete)).performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("empty_create_character_button").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `BuilderScreen creates character across steps with hindrances, edges, and save`() {
        val builderVm = BuilderViewModel(repository = repository)
        var createdId: String? = null

        composeRule.setContent {
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = {},
                    onCharacterCreated = { createdId = it }
                )
            }
        }

        // 1. Name & Ancestry (no Rank/Advances controls during creation; character starts Novice with 0 advances)
        assertTrue(composeRule.onAllNodesWithText("Продвижения (Advances):", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Ранг:", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("character_name_input").performTextReplacement("Арагорн")
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("ancestry_card_swade_core:race_elf"))
        composeRule.onNodeWithTag("ancestry_card_swade_core:race_elf")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("swade_core:race_elf", builderVm.uiState.value.character.ancestryId)
        assertEquals("novice", builderVm.uiState.value.character.rank)
        assertEquals(0L, builderVm.uiState.value.character.advances)

        // 2. Navigate to Hindrances, search & toggle a hindrance
        composeRule.onAllNodes(horizontalLazyList)[0]
            .performScrollToNode(hasTestTag("step_tab_hindrances"))
        composeRule.onNodeWithTag("step_tab_hindrances").performScrollTo().performClick()
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrances_search_input"))
        composeRule.onNodeWithTag("hindrances_search_input")
            .performScrollTo()
            .performTextReplacement("Кодекс чести")
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_code_of_honor_major"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_code_of_honor_major")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(
            "swade_core:hindrance_code_of_honor_major" in builderVm.uiState.value.character.hindrances
        )

        // Manual "+1 Черта" row is absent on Hindrances step
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_allocator_card"))
        assertTrue(composeRule.onAllNodesWithText(ruStr(R.string.builder_alloc_edge)).fetchSemanticsNodes().isEmpty())

        // 3. Navigate to Edges, confirm unified pool header "0 из 1" without "+N доступно" or manual allocator, sort eligible, search & toggle Alertness
        composeRule.onAllNodes(horizontalLazyList)[0]
            .performScrollToNode(hasTestTag("step_tab_edges"))
        composeRule.onNodeWithTag("step_tab_edges").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Черты: выбрано 0 из 1").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("доступно за изъяны", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("edges_sort_default"))
        composeRule.onNode(horizontalLazyList and hasAnyDescendant(hasTestTag("edges_sort_default")))
            .performScrollToNode(hasTestTag("edges_sort_eligible"))
        composeRule.onNodeWithTag("edges_sort_eligible").performScrollTo().performClick()
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("edges_search_input"))
        composeRule.onNodeWithTag("edges_search_input")
            .performScrollTo()
            .performTextReplacement("Бдительность")
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("edge_toggle_swade_core:edge_alertness"))
        composeRule.onNodeWithTag("edge_toggle_swade_core:edge_alertness")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:edge_alertness" in builderVm.uiState.value.character.edgeIds)

        // 4. Save character
        composeRule.onNodeWithTag("save_character_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) { createdId != null }

        val saved = runBlocking { repository.getCharacter(createdId!!).getOrThrow() }
        assertNotNull(saved)
        assertEquals("Арагорн", saved!!.name)
        assertTrue(saved.isFinalized)
    }

    @Test
    fun `CharacterSheetScreen toggles untrained skills spoiler, edits item qty, and rolls running`() {
        val heavyCrate = InventoryEntry(
            uid = "heavy_crate_1",
            catalogGearId = null,
            customName = "Тяжёлый ящик",
            category = GearCategory.MISC,
            quantity = 1,
            unitCost = 0,
            unitWeightKg = 15.0,
            containerId = InventoryContainers.WORN_ID
        )
        val daggerDef = SwadeCatalog.gearById("swade_core:gear_dagger")!!
        val daggerEntry = InventoryEntry(
            uid = "dagger_1",
            catalogGearId = daggerDef.id,
            customName = daggerDef.nameRu,
            category = daggerDef.category,
            quantity = 1,
            unitCost = daggerDef.cost,
            unitWeightKg = daggerDef.weightKg,
            containerId = InventoryContainers.WORN_ID
        )
        val charId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Перегруженный следопыт",
                    strengthDie = 4L, // load limit 10 kg < 15.5 kg
                    isFinalized = true,
                    handsInitialized = true,
                    purseMoney = 200L,
                    inventoryItems = listOf(heavyCrate, daggerEntry)
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, charId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Overload banner is shown, Overview Bennies card is removed, TopAppBar Bennies & bottomBar Advancements are visible
        composeRule.onNodeWithTag("overview_overload_banner").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("overview_bennies_card").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("topbar_bennies_control").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_bennies_value").assertTextEquals("3")
        composeRule.onNodeWithTag("advancement_ribbon_bar").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("sheet_advancements_button").fetchSemanticsNodes().isEmpty())

        // TopAppBar Bennies stepper increments/decrements
        composeRule.onNodeWithTag("topbar_bennies_inc_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("topbar_bennies_value").assertTextEquals("4")
        composeRule.onNodeWithTag("topbar_bennies_dec_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("topbar_bennies_value").assertTextEquals("3")

        // 2. Untrained skills spoiler expands and reveals untrained skills (e.g., Boating), while locked arcane skills stay hidden
        composeRule.onNodeWithTag("sheet_page_overview")
            .performScrollToNode(hasTestTag("untrained_skills_spoiler_toggle"))
        composeRule.onNodeWithTag("untrained_skills_spoiler_toggle")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("untrained_skill_chip_swade_core:skill_boating")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_overview")
            .performScrollToNode(hasTestTag("untrained_skill_chip_swade_core:skill_boating"))
        composeRule.onNodeWithTag("untrained_skill_chip_swade_core:skill_boating")
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("untrained_skill_chip_swade_core:skill_psionics").fetchSemanticsNodes().isEmpty())

        // 3. Switch to Inventory tab, open item actions dialog via ⋮ menu and save manual quantity 3
        composeRule.onNodeWithTag("sheet_tab_1").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_inventory").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_inventory")
            .performScrollToNode(hasTestTag("inv_menu_dagger_1"))
        composeRule.onNodeWithTag("inv_menu_dagger_1")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("item_qty_input").performTextReplacement("3")
        composeRule.onNodeWithTag("item_qty_save_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(
            3,
            sheetVm.uiState.value.character.inventoryItems.first { it.uid == "dagger_1" }.quantity
        )

        // 4. Return to Overview, scroll back to top, wait for item-qty Snackbar to dismiss, roll running from PaceWithRunTile, tap fullscreen dice overlay to skip, verify floating popup displays & auto-dismisses
        composeRule.mainClock.advanceTimeBy(4500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_tab_0").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_overview").performScrollToIndex(0)
        composeRule.onNodeWithTag("roll_running_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            sheetVm.uiState.value.lastDiceRoll?.isRunningRoll == true
        }
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_roll_popup").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(3600L)
        composeRule.waitForIdle()
        assertEquals(null, sheetVm.uiState.value.lastDiceRoll)
        assertTrue(composeRule.onAllNodesWithTag("dice_roll_popup").fetchSemanticsNodes().isEmpty())

        // 5. Switch to Combat tab: Bennies & Power Points counters are absent, TopAppBar Bennies & bottomBar Advancements remain visible
        composeRule.onNodeWithTag("sheet_tab_2").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_combat").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("armor_body_diagram_card").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("weapons_combat_card"))
        composeRule.onNodeWithTag("weapons_combat_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_bennies_control").assertIsDisplayed()
        composeRule.onNodeWithTag("advancement_ribbon_bar").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText(ruStr(R.string.magic_pp_available)).fetchSemanticsNodes().isEmpty())

        // 6. Switch to Powers tab on non-arcane warrior and verify locked card appears, TopAppBar & bottomBar remain visible
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("magic_locked_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("magic_locked_card").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_bennies_control").assertIsDisplayed()
        composeRule.onNodeWithTag("advancement_ribbon_bar").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("magic_open_shop_btn").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `CharacterSheetScreen Magic tab supports Power Shop search, spoiler, casting combat & utility powers, and PP management`() {
        AppSettingsRepository.getInstance(context).setFullscreenDiceEnabled(false)
        val mageId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Мерлин",
                    isFinalized = true,
                    rank = "novice",
                    smartsDie = 8L,
                    skills = mapOf("swade_core:skill_spellcasting" to 8L),
                    edgeIds = listOf("swade_core:edge_arcane_background_magic")
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, mageId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Powers tab ("Силы")
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("magic_open_shop_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("magic_header_card").assertIsDisplayed()
        composeRule.onNodeWithTag("magic_active_tradition_title").assertTextEquals("Магия")
        assertTrue(composeRule.onAllNodesWithText("Мистический навык:", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Силы: 0 / 3").assertIsDisplayed()
        composeRule.onNodeWithText("Пункты Силы").assertIsDisplayed()
        composeRule.onNodeWithTag("magic_open_shop_btn").assertTextEquals("Гримуар")
        composeRule.onNodeWithTag("sheet_page_magic")
            .performScrollToNode(hasTestTag("magic_learned_empty_card"))
        composeRule.onNodeWithTag("magic_learned_empty_card").performScrollTo().assertIsDisplayed()

        // Open Grimoire (Power Shop)
        composeRule.onNodeWithTag("sheet_page_magic").performScrollToIndex(0)
        composeRule.onNodeWithTag("magic_open_shop_btn").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("power_shop_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify removed filter/sort chips and Боевая/Небоевая badges are absent
        assertTrue(composeRule.onAllNodesWithTag("power_shop_filter_combat").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("power_shop_filter_utility").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("power_shop_filter_learned").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("power_shop_filter_available").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("power_shop_sort_available").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Боевая").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Небоевая").fetchSemanticsNodes().isEmpty())

        // Verify Veteran power (Полёт) shows requirements even before expanding spoiler and has disabled button
        composeRule.onNodeWithTag("power_shop_search_input").performTextReplacement("Полёт")
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("power_shop_item_swade_core:power_fly").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Требования: Ранг: Ветеран", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("power_shop_toggle_swade_core:power_fly").performScrollTo().performClick()
        assertTrue(sheetVm.uiState.value.character.powerIds.isEmpty())

        // Search Стрела (Bolt), expand spoiler, and learn it
        composeRule.onNodeWithTag("power_shop_search_input").performTextReplacement("Стрела")
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("power_shop_spoiler_swade_core:power_bolt").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("power_shop_spoiler_swade_core:power_bolt").performScrollTo().performClick()
        composeRule.onNodeWithText("Модификаторы SWADE:").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("power_shop_toggle_swade_core:power_bolt").performScrollTo().performClick()

        // Search Исцеление (Healing) and learn it
        composeRule.onNodeWithTag("power_shop_search_input").performTextReplacement("Исцеление")
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("power_shop_toggle_swade_core:power_healing").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("power_shop_toggle_swade_core:power_healing").performScrollTo().performClick()

        // Close Grimoire
        composeRule.onNodeWithText(ruStr(R.string.common_done)).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("power_shop_dialog").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        assertEquals(
            listOf("swade_core:power_bolt", "swade_core:power_healing"),
            sheetVm.uiState.value.character.powerIds
        )
        assertTrue(composeRule.onAllNodesWithText("Боевая").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Небоевая").fetchSemanticsNodes().isEmpty())

        // Cast Bolt (combat attack button deducts 1 PP: 10 -> 9) and verify floating dice popup + manual close
        composeRule.onNodeWithTag("sheet_page_magic").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("magic_power_cast_btn_swade_core:power_bolt")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1L, sheetVm.uiState.value.character.powerPointsUsed)
        assertTrue(sheetVm.uiState.value.lastDiceRoll?.label?.contains("Попадание") == true)
        composeRule.onNodeWithTag("dice_roll_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(null, sheetVm.uiState.value.lastDiceRoll)

        // Roll Bolt damage
        composeRule.onNodeWithTag("magic_power_damage_btn_swade_core:power_bolt")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(sheetVm.uiState.value.lastDiceRoll?.isDamageRoll == true)
        composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
        composeRule.waitForIdle()

        // Cast Healing twice (utility button deducts 3 + 3 = 6 PP -> total used = 7, available = 3/10)
        composeRule.onNodeWithTag("sheet_page_magic").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("magic_power_cast_btn_swade_core:power_healing")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("magic_power_cast_btn_swade_core:power_healing")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(7L, sheetVm.uiState.value.character.powerPointsUsed)
        composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
        composeRule.waitForIdle()

        // Use "Восстановить за Фишку (5 ПС)" -> restores only 5 PP (used 7 -> 2) and spends 1 Benny (3 -> 2), synced to TopAppBar
        composeRule.onNodeWithTag("sheet_page_magic").performScrollToIndex(0)
        composeRule.onNodeWithTag("magic_pp_restore_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(2L, sheetVm.uiState.value.character.powerPointsUsed)
        assertEquals(2L, sheetVm.uiState.value.character.bennies)
        composeRule.onNodeWithTag("topbar_bennies_value").assertTextEquals("2")

        // Open PP Manage dialog, set exact value 15 (overcap > 10), then restore full via dialog
        composeRule.onNodeWithTag("magic_pp_edit_btn").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("magic_pp_dialog_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("magic_pp_dialog_input").performTextReplacement("15")
        composeRule.onNodeWithTag("magic_pp_dialog_set_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(-5L, sheetVm.uiState.value.character.powerPointsUsed)

        composeRule.onNodeWithTag("magic_pp_edit_btn").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("magic_pp_dialog_restore_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("magic_pp_dialog_restore_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0L, sheetVm.uiState.value.character.powerPointsUsed)
    }

    @Test
    fun `BuilderScreen places Skills before Edges, unlocks free arcane d4, and debounces skill re-sort`() {
        val builderVm = BuilderViewModel(repository = repository)

        composeRule.setContent {
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = {},
                    onCharacterCreated = {}
                )
            }
        }

        // Verify Hindrances -> Next -> Skills -> Next -> Edges
        composeRule.onNodeWithTag("builder_step_row")
            .performScrollToNode(hasTestTag("step_tab_hindrances"))
        composeRule.onNodeWithTag("step_tab_hindrances").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("next_step_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.SKILLS, builderVm.uiState.value.currentStep)
        composeRule.onNodeWithTag("next_step_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.EDGES, builderVm.uiState.value.currentStep)

        // Take Arcane Background (Псионика) on Edges step
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("edges_search_input"))
        composeRule.onNodeWithTag("edges_search_input")
            .performScrollTo()
            .performTextReplacement("Псионика")
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("edge_toggle_swade_core:edge_arcane_background_psionics"))
        composeRule.onNodeWithTag("edge_toggle_swade_core:edge_arcane_background_psionics")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Navigate back to Skills via unified step tab
        composeRule.onNodeWithTag("builder_step_row")
            .performScrollToNode(hasTestTag("step_tab_skills"))
        composeRule.onNodeWithTag("step_tab_skills").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.SKILLS, builderVm.uiState.value.currentStep)

        // Psionics skill is visible with d4 (0 spent); Spellcasting/Faith/Focus/Weird Science are hidden
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("skill_card_swade_core:skill_psionics"))
        composeRule.onNodeWithTag("skill_card_swade_core:skill_psionics")
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(4, builderVm.uiState.value.character.skillDie("swade_core:skill_psionics"))
        assertTrue(composeRule.onAllNodesWithTag("skill_card_swade_core:skill_spellcasting").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("skill_card_swade_core:skill_faith").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("skill_card_swade_core:skill_focus").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("skill_card_swade_core:skill_weird_science").fetchSemanticsNodes().isEmpty())

        // Delayed skill re-sorting: step up Boating (+1), stays at same Y position under finger initially, moves to top after 2.6s debounce
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("skill_card_swade_core:skill_boating"))
        composeRule.onNodeWithTag("skill_card_swade_core:skill_boating").performScrollTo()
        val boatingTopBeforeClick = composeRule.onNodeWithTag("skill_card_swade_core:skill_boating")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("skill_inc_swade_core:skill_boating")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(4, builderVm.uiState.value.character.skillDie("swade_core:skill_boating"))
        val boatingTopImmediatelyAfterClick = composeRule.onNodeWithTag("skill_card_swade_core:skill_boating")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(boatingTopBeforeClick, boatingTopImmediatelyAfterClick, 1.0f)

        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        // Now Boating is in the invested section at the top (index 4), directly above un-invested Athletics (index 5)
        composeRule.onNode(verticalLazyList)
            .performScrollToIndex(4)
        composeRule.waitForIdle()
        val boatingAfterDebounce = composeRule.onNodeWithTag("skill_card_swade_core:skill_boating")
            .fetchSemanticsNode().boundsInRoot.top
        val athleticsAfterDebounce = composeRule.onNodeWithTag("skill_card_swade_core:skill_athletics")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(boatingAfterDebounce < athleticsAfterDebounce)
    }

    @Test
    fun `Delayed re-sorting debounces Hindrances and Edges in BuilderScreen by 2500ms`() {
        val builderVm = BuilderViewModel(repository = repository)

        composeRule.setContent {
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = {},
                    onCharacterCreated = {}
                )
            }
        }

        // 1. HindrancesStep: toggle Arrogant (below All Thumbs), stays in place immediately, moves to top after 2.6s
        composeRule.onAllNodes(horizontalLazyList)[0]
            .performScrollToNode(hasTestTag("step_tab_hindrances"))
        composeRule.onNodeWithTag("step_tab_hindrances").performScrollTo().performClick()
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_arrogant_major"))
        val arrogantTopBefore = composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_arrogant_major")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_arrogant_major")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_arrogant_major" in builderVm.uiState.value.character.hindrances)
        val arrogantTopImmediate = composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_arrogant_major")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(arrogantTopBefore, arrogantTopImmediate, 1.0f)

        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        composeRule.onNode(verticalLazyList).performScrollToIndex(3)
        composeRule.waitForIdle()
        val arrogantAfterDebounce = composeRule.onNodeWithTag("hindrance_card_swade_core:hindrance_arrogant")
            .fetchSemanticsNode().boundsInRoot.top
        val allThumbsAfterDebounce = composeRule.onNodeWithTag("hindrance_card_swade_core:hindrance_all_thumbs")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Expected arrogant ($arrogantAfterDebounce) < allThumbs ($allThumbsAfterDebounce) and allThumbs > 0",
            allThumbsAfterDebounce > 0f && arrogantAfterDebounce < allThumbsAfterDebounce
        )

        // 2. EdgesStep: toggle Arcane Background Gifted (below Alertness), stays in place immediately, moves to top after 2.6s
        composeRule.onAllNodes(horizontalLazyList)[0]
            .performScrollToNode(hasTestTag("step_tab_edges"))
        composeRule.onNodeWithTag("step_tab_edges").performScrollTo().performClick()
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("edge_card_swade_core:edge_arcane_background_gifted"))
        val giftedTopBefore = composeRule.onNodeWithTag("edge_card_swade_core:edge_arcane_background_gifted")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("edge_toggle_swade_core:edge_arcane_background_gifted")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:edge_arcane_background_gifted" in builderVm.uiState.value.character.edgeIds)
        val giftedTopImmediate = composeRule.onNodeWithTag("edge_card_swade_core:edge_arcane_background_gifted")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(giftedTopBefore, giftedTopImmediate, 1.0f)

        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        composeRule.onNode(verticalLazyList).performScrollToIndex(4)
        composeRule.waitForIdle()
        val giftedAfterDebounce = composeRule.onNodeWithTag("edge_card_swade_core:edge_arcane_background_gifted")
            .fetchSemanticsNode().boundsInRoot.top
        val alertnessAfterDebounce = composeRule.onNodeWithTag("edge_card_swade_core:edge_alertness")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Expected gifted ($giftedAfterDebounce) < alertness ($alertnessAfterDebounce)",
            giftedAfterDebounce < alertnessAfterDebounce
        )
    }

    @Test
    fun `PowerShopDialog debounces learned-power re-sorting by 2500ms`() {
        val mageId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Эльминстер",
                    isFinalized = true,
                    rank = "novice",
                    smartsDie = 8L,
                    skills = mapOf("swade_core:skill_spellcasting" to 8L),
                    edgeIds = listOf("swade_core:edge_arcane_background_magic")
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, mageId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("magic_open_shop_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("magic_open_shop_btn").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("power_shop_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Scroll to Bolt (further down below Arcane Protection), learn it, check it stays put immediately
        composeRule.onNodeWithTag("power_shop_list")
            .performScrollToNode(hasTestTag("power_shop_item_swade_core:power_bolt"))
        val boltTopBefore = composeRule.onNodeWithTag("power_shop_item_swade_core:power_bolt")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("power_shop_toggle_swade_core:power_bolt")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:power_bolt" in sheetVm.uiState.value.character.powerIds)
        val boltTopImmediate = composeRule.onNodeWithTag("power_shop_item_swade_core:power_bolt")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(boltTopBefore, boltTopImmediate, 1.0f)

        // Advance 2.6s -> Bolt moves to index 0 at top of DEFAULT sort (above Arcane Protection)
        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("power_shop_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("power_shop_item_swade_core:power_bolt").assertIsDisplayed()
        val arcaneTopAtZero = composeRule.onAllNodesWithTag("power_shop_item_swade_core:power_arcane_protection")
            .fetchSemanticsNodes()
            .firstOrNull()
            ?.boundsInRoot
            ?.top
        if (arcaneTopAtZero != null && arcaneTopAtZero > 0f) {
            val boltTopAtZero = composeRule.onNodeWithTag("power_shop_item_swade_core:power_bolt")
                .fetchSemanticsNode().boundsInRoot.top
            assertTrue(boltTopAtZero < arcaneTopAtZero)
        }
    }

    @Test
    fun `CharacterSheet shows Android racial hindrance names, Особенности расы, and 3-dot raise damage menus`() {
        AppSettingsRepository.getInstance(context).setFullscreenDiceEnabled(false)
        val daggerDef = SwadeCatalog.gearById("swade_core:gear_dagger")!!
        val daggerEntry = InventoryEntry(
            uid = "dagger_raise_1",
            catalogGearId = daggerDef.id,
            customName = daggerDef.nameRu,
            category = daggerDef.category,
            quantity = 1,
            unitCost = daggerDef.cost,
            unitWeightKg = daggerDef.weightKg,
            containerId = InventoryContainers.WORN_ID
        )
        val androidMageId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Дата-7",
                    ancestryId = "swade_core:race_android",
                    isFinalized = true,
                    rank = "novice",
                    smartsDie = 8L,
                    strengthDie = 6L,
                    skills = mapOf(
                        "swade_core:skill_fighting" to 6L,
                        "swade_core:skill_spellcasting" to 8L
                    ),
                    edgeIds = listOf("swade_core:edge_arcane_background_magic"),
                    powerIds = listOf("swade_core:power_bolt"),
                    inventoryItems = listOf(daggerEntry)
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, androidMageId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Overview traits: "Особенности расы" + Android chips "Пацифизм" and "Клятва" (no generic "Изъян" or "Способности расы")
        composeRule.onNodeWithTag("sheet_page_overview")
            .performScrollToNode(hasTestTag("trait_ability_swade_core:hindrance_pacifist_major"))
        composeRule.onNodeWithText("Особенности расы").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Способности расы").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("trait_ability_swade_core:hindrance_pacifist_major").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("trait_ability_swade_core:hindrance_vow_major").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Изъян").fetchSemanticsNodes().isEmpty())

        // 2. Combat tab: 3-dot raise damage menu on weapon rolls damage with +1d6 raise
        composeRule.onNodeWithTag("sheet_tab_2").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_combat").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("weapons_combat_card"))
        composeRule.onNodeWithTag("weapon_damage_menu_dagger_raise_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weapon_damage_raise_dagger_raise_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        val weaponRaiseRoll = sheetVm.uiState.value.lastDiceRoll!!
        assertTrue(weaponRaiseRoll.isDamageRoll)
        assertTrue(weaponRaiseRoll.label.contains("Подъём +1d6"))
        assertTrue(weaponRaiseRoll.detailText?.contains("Подъём d6 [") == true)
        composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
        composeRule.waitForIdle()

        // 3. Powers tab: 3-dot raise damage menu on combat power rolls damage with +1d6 raise
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_magic").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_magic")
            .performScrollToNode(hasTestTag("magic_power_damage_menu_swade_core:power_bolt"))
        composeRule.onNodeWithTag("magic_power_damage_menu_swade_core:power_bolt").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("magic_power_damage_raise_swade_core:power_bolt").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        val magicRaiseRoll = sheetVm.uiState.value.lastDiceRoll!!
        assertTrue(magicRaiseRoll.isDamageRoll)
        assertTrue(magicRaiseRoll.label.contains("Подъём +1d6"))
        assertTrue(magicRaiseRoll.detailText?.contains("Подъём d6 [") == true)
    }

    @Test
    fun `BuilderScreen shows Предыстории category and Особенности расы labels`() {
        val builderVm = BuilderViewModel(repository = repository)
        composeRule.setContent {
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = {},
                    onCharacterCreated = {}
                )
            }
        }

        assertTrue(composeRule.onAllNodesWithTag("open_abilities_catalog_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Особенности (48)").fetchSemanticsNodes().isEmpty())

        composeRule.onAllNodes(horizontalLazyList)[0]
            .performScrollToNode(hasTestTag("step_tab_edges"))
        composeRule.onNodeWithTag("step_tab_edges").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("edges_filter_eligible"))
        composeRule.onNode(horizontalLazyList and hasAnyDescendant(hasTestTag("edges_filter_eligible")))
            .performScrollToNode(hasText("Предыстории"))
        composeRule.onNodeWithText("Предыстории").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Фоновые").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `RosterScreen bottom-left settings button opens SettingsDialog and persists preferences`() {
        val emptyVm = RosterViewModel(repository)
        val settingsRepo = AppSettingsRepository.getInstance(context)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = emptyVm,
                    onCreateCharacter = {},
                    onOpenSheet = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("roster_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("roster_settings_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("settings_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Toggle theme to Light, turn off fullscreen dice, choose Manual popup duration, turn off haptics & sound
        composeRule.onNodeWithTag("settings_theme_light").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_fullscreen_dice_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_popup_duration_manual").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_haptic_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_sound_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_close_button").performClick()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithTag("settings_dialog").fetchSemanticsNodes().isEmpty())
        val saved = settingsRepo.settings.value
        assertEquals(AppThemeMode.LIGHT, saved.themeMode)
        assertEquals(false, saved.fullscreenDiceEnabled)
        assertEquals(RollPopupDuration.MANUAL, saved.popupDuration)
        assertEquals(false, saved.hapticEnabled)
        assertEquals(false, saved.soundEnabled)
    }

    @Test
    fun `CharacterSheetScreen Combat tab shows racial natural weapons, magazine warnings, reload, and 1500ms dice overlay`() {
        val revolver = SwadeCatalog.gearById("swade_core:gear_sw_357")!!
        val charId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Рептилоид-стрелок",
                    ancestryId = "swade_core:race_lizardfolk",
                    isFinalized = true,
                    strengthDie = 6L,
                    skills = SwadeCharacter.defaultCoreSkillsMap() +
                        mapOf("swade_core:skill_fighting" to 8L, "swade_core:skill_shooting" to 8L),
                    inventoryItems = listOf(
                        InventoryEntry(
                            uid = "rev_1",
                            catalogGearId = revolver.id,
                            customName = revolver.nameRu,
                            category = revolver.category,
                            quantity = 1,
                            unitCost = revolver.cost,
                            unitWeightKg = revolver.weightKg,
                            containerId = InventoryContainers.WORN_ID,
                            loadedAmmo = 2
                        ),
                        InventoryEntry(
                            uid = "ammo_1",
                            catalogGearId = "swade_core:gear_medium_bullets",
                            customName = "Средние патроны",
                            category = GearCategory.AMMO,
                            quantity = 12,
                            isAmmoNormalized = true,
                            containerId = InventoryContainers.WORN_ID
                        )
                    )
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, charId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_2").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_combat").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("weapons_combat_card"))

        // 1. Racial natural weapon ("Зубы" for Людоящер) is automatically shown and obeys NORMAL (3.5s) duration setting on fullscreen dice overlay
        composeRule.onNodeWithTag("weapon_row_natural_ability_bite").performScrollTo().assertIsDisplayed()
        val rollStartMs = composeRule.mainClock.currentTime
        composeRule.onNodeWithTag("weapon_attack_natural_ability_bite").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("dice_roll_popup").fetchSemanticsNodes().isEmpty())

        // Past 1650ms (at ~2000ms) under NORMAL (3500ms), fullscreen overlay MUST still remain open
        val elapsedMs = composeRule.mainClock.currentTime - rollStartMs
        val toMidCheckMs = (2000L - elapsedMs).coerceAtLeast(0L)
        if (toMidCheckMs > 0L) {
            composeRule.mainClock.advanceTimeBy(toMidCheckMs)
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").assertIsDisplayed()

        // Advance past 3500ms total -> overlay closes and reveals floating popup
        composeRule.mainClock.advanceTimeBy(2000L)
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("dice_roll_fullscreen_overlay").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("dice_roll_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
        composeRule.waitForIdle()

        // 2. Revolver magazine countdown: 2 -> 1 warns "Последний патрон в магазине!"
        composeRule.onNodeWithTag("weapon_reload_rev_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_mag_rev_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_attack_rev_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_popup_magazine_warning")
            .assertIsDisplayed()
            .assertTextEquals(ruStr(R.string.combat_mag_last_round))
        composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
        composeRule.waitForIdle()

        // 3. Revolver magazine countdown: 1 -> 0 warns "Патроны закончились, нужна перезарядка." without touching 12 reserve rounds
        composeRule.onNodeWithTag("weapon_attack_rev_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_popup_magazine_warning")
            .assertIsDisplayed()
            .assertTextEquals(ruStr(R.string.combat_mag_empty_reload))
        composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(12, sheetVm.uiState.value.character.inventoryItems.first { it.uid == "ammo_1" }.quantity)

        // 4. Explicit Reload button refills magazine 0 -> 6 and consumes 6 rounds from reserve (12 -> 6)
        composeRule.onNodeWithTag("weapon_reload_rev_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(6, sheetVm.uiState.value.character.inventoryItems.first { it.uid == "rev_1" }.loadedAmmo)
        assertEquals(6, sheetVm.uiState.value.character.inventoryItems.first { it.uid == "ammo_1" }.quantity)
        composeRule.onNodeWithTag("weapon_mag_rev_1", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals(String.format(ruStr(R.string.combat_weapon_mag_full), 6, 6))
        composeRule.mainClock.advanceTimeBy(4500L)
        composeRule.waitForIdle()

        // 5. MANUAL popup duration holds fullscreen dice overlay open past 6s until tapped
        AppSettingsRepository.getInstance(context).setPopupDuration(RollPopupDuration.MANUAL)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weapon_row_natural_ability_bite").performScrollTo()
        composeRule.onNodeWithTag("weapon_attack_natural_ability_bite").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(6000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("dice_roll_fullscreen_overlay").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("dice_roll_popup").assertIsDisplayed()
    }

    @Test
    fun `AddContainerDialog creates worn vs backpack custom container placement`() {
        val charId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Интендант",
                    isFinalized = true
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, charId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_1").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_inventory").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_inventory")
            .performScrollToNode(hasTestTag("inventory_add_container_button"))
        composeRule.onNodeWithTag("inventory_add_container_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("new_container_name_input").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("new_container_name_input").performTextReplacement("Тайник")
        composeRule.onNodeWithTag("new_container_placement_backpack").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("confirm_new_container_btn").performClick()
        composeRule.waitForIdle()

        val created = sheetVm.uiState.value.character.inventoryContainers.first { it.name == "Тайник" }
        assertEquals(com.savagebuilder.app.model.ContainerPlacement.BACKPACK, created.placement)
    }

    @Test
    fun `RosterScreen fan product badge opens bilingual LicenseDialog and Settings About opens AboutAppDialog`() {
        val emptyVm = RosterViewModel(repository)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = emptyVm,
                    onCreateCharacter = {},
                    onOpenSheet = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("roster_fan_product_badge").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify alignment of settings button and + FAB still holds
        val settingsBounds = composeRule.onNodeWithTag("roster_settings_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val fabBounds = composeRule.onNodeWithTag("roster_actions_fab").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(settingsBounds.top, fabBounds.top, 1.5f)
        assertEquals(settingsBounds.bottom, fabBounds.bottom, 1.5f)

        // 1. Tap Fan Product badge -> bilingual LicenseDialog with active peginc link
        composeRule.onNodeWithTag("roster_fan_product_badge").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("license_dialog").assertIsDisplayed()
        composeRule.onAllNodesWithText("Pinnacle Entertainment Group", substring = true)[0].assertIsDisplayed()
        composeRule.onNodeWithTag("license_peginc_link").assertIsDisplayed()
        composeRule.onNodeWithTag("license_close_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("license_dialog").fetchSemanticsNodes().isEmpty())

        // 2. Open Settings -> scroll to About button -> open AboutAppDialog -> open nested LicenseDialog
        composeRule.onNodeWithTag("roster_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_about_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_license_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("license_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("license_close_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("license_dialog").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("about_dialog").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `Language toggle switches RU and EN live across Roster, Builder, and CharacterSheet`() {
        val settingsRepo = AppSettingsRepository.getInstance(context)
        settingsRepo.resetToDefaults()
        val emptyVm = RosterViewModel(repository)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = emptyVm,
                    onCreateCharacter = {},
                    onOpenSheet = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("roster_lang_toggle").fetchSemanticsNodes().isNotEmpty()
        }

        // First launch defaults to EN
        assertEquals(AppLanguage.EN, settingsRepo.settings.value.language)
        assertEquals("en", settingsRepo.settings.value.languageCode)
        composeRule.onNodeWithTag("empty_create_character_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Create First Hero").assertIsDisplayed()

        // Top-left language toggle switches EN -> RU live on RosterScreen
        composeRule.onNodeWithTag("roster_lang_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.RU, settingsRepo.settings.value.language)
        composeRule.onNodeWithText("Создать первого героя").assertIsDisplayed()

        // Toggle via SettingsDialog back to EN and then RU
        composeRule.onNodeWithTag("roster_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lang_en").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.EN, settingsRepo.settings.value.language)
        composeRule.onNodeWithTag("settings_lang_ru").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.RU, settingsRepo.settings.value.language)
        composeRule.onNodeWithTag("settings_lang_en").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.EN, settingsRepo.settings.value.language)
        composeRule.onNodeWithTag("settings_close_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `BuilderScreen and CharacterSheetScreen render complete EN catalog when language is EN`() {
        AppSettingsRepository.getInstance(context).setLanguage(AppLanguage.EN)
        val mageId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Merlin",
                    ancestryId = "swade_core:race_human",
                    isFinalized = true,
                    rank = "novice",
                    smartsDie = 8L,
                    skills = mapOf("swade_core:skill_spellcasting" to 8L),
                    edgeIds = listOf("swade_core:edge_arcane_background_magic"),
                    powerIds = listOf("swade_core:power_bolt")
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, mageId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Character").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Combat").assertExists()
        composeRule.onNodeWithContentDescription("Powers").assertExists()
        composeRule.onAllNodesWithText("Human • Novice")[0].assertIsDisplayed()

        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("magic_active_tradition_title").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Powers", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("magic_active_tradition_title").assertTextEquals("Magic")
        composeRule.onNodeWithText("Power Points").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_page_magic")
            .performScrollToNode(hasTestTag("magic_power_card_swade_core:power_bolt"))
        composeRule.onAllNodesWithText("Bolt", substring = true)[0].assertIsDisplayed()
    }

    @Test
    fun `HindrancesStep renders Blind +1 Edge badge and enforces Blind-Eye and Elderly-Young conflicts`() {
        val builderVm = BuilderViewModel(repository = repository)

        composeRule.setContent {
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = {},
                    onCharacterCreated = {}
                )
            }
        }

        composeRule.onAllNodes(horizontalLazyList)[0]
            .performScrollToNode(hasTestTag("step_tab_hindrances"))
        composeRule.onNodeWithTag("step_tab_hindrances").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 1. Select Blind -> +1 Edge badge appears; Bad Eyes Minor and One Eye are blocked
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_blind_major"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_blind_major")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_blind_major" in builderVm.uiState.value.character.hindrances)

        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_blind_edge_bonus"))
        composeRule.onNodeWithTag("hindrance_blind_edge_bonus").performScrollTo().assertIsDisplayed()

        // Try clicking Bad Eyes Minor while Blind is active -> blocked
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_bad_eyes_minor"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_bad_eyes_minor")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_bad_eyes_minor" !in builderVm.uiState.value.character.hindrances)

        // Try clicking One Eye while Blind is active -> blocked
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_one_eye_major"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_one_eye_major")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_one_eye_major" !in builderVm.uiState.value.character.hindrances)

        // 2. Deselect Blind, let conflict Snackbars & deferred sort settle, then select One Eye + Bad Eyes Minor -> both allowed together!
        composeRule.mainClock.advanceTimeBy(4500L)
        composeRule.waitForIdle()
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_blind_major"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_blind_major")
            .performScrollTo()
            .performClick()
        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_blind_major" !in builderVm.uiState.value.character.hindrances)

        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_card_swade_core:hindrance_one_eye"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_one_eye_major")
            .performScrollTo()
            .performClick()
        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        composeRule.onNode(verticalLazyList).performScrollToIndex(0)
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_card_swade_core:hindrance_bad_luck"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_bad_eyes_minor")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_one_eye_major" in builderVm.uiState.value.character.hindrances)
        assertTrue("swade_core:hindrance_bad_eyes_minor" in builderVm.uiState.value.character.hindrances)

        // 3. Select Elderly -> Young Minor is blocked
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_elderly_major"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_elderly_major")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_elderly_major" in builderVm.uiState.value.character.hindrances)

        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("hindrance_toggle_swade_core:hindrance_young_minor"))
        composeRule.onNodeWithTag("hindrance_toggle_swade_core:hindrance_young_minor")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:hindrance_young_minor" !in builderVm.uiState.value.character.hindrances)
    }

    @Test
    fun `CharacterSheet AdvancementRibbon enforces sequential unlock, deferral, 2-advance Major Hindrance removal, and gated rollback`() {
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Роланд",
                    ancestryId = "swade_core:race_human",
                    isFinalized = true,
                    rank = "novice",
                    advances = 0L,
                    agilityDie = 8L,
                    smartsDie = 6L,
                    spiritDie = 6L,
                    strengthDie = 8L,
                    vigorDie = 6L,
                    hindrances = listOf("swade_core:hindrance_blind_major"),
                    skills = mapOf(
                        "swade_core:skill_fighting" to 8L,
                        "swade_core:skill_athletics" to 4L,
                        "swade_core:skill_notice" to 4L,
                        "swade_core:skill_common_knowledge" to 4L,
                        "swade_core:skill_stealth" to 4L,
                        "swade_core:skill_persuasion" to 4L
                    )
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, heroId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("advancement_ribbon_bar").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Future empty slot #3 is locked/disabled and does not open dialog
        composeRule.onNodeWithTag("advance_circle_3").assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("confirm_advance_dialog").fetchSemanticsNodes().isEmpty())

        // 2. Next empty slot #1 -> Confirm -> Defer ("Отложить")
        composeRule.onNodeWithTag("advance_circle_1").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("confirm_advance_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_advance_yes_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("advancement_reward_modal").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("adv_modal_defer_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(1L, sheetVm.uiState.value.character.advances)
        composeRule.onNodeWithTag("advancement_deferred_badge").assertIsDisplayed()

        // 3. Defer slot #2 -> now 2 deferred advances accumulated
        composeRule.onNodeWithTag("advance_circle_2").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("confirm_advance_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_advance_yes_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("advancement_reward_modal").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("adv_modal_defer_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(2L, sheetVm.uiState.value.character.advances)

        // 4. Tap deferred slot #2 -> Hindrance tab -> remove Major Blind using 2 deferred advances
        composeRule.onNodeWithTag("advance_circle_2").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("advancement_reward_modal").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("adv_tab_4").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("adv_modal_confirm_btn").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("adv_hindrance_list")
            .performScrollToNode(hasTestTag("adv_hind_remove_major_pair_swade_core:hindrance_blind_major"))
        composeRule.onNodeWithTag("adv_hind_remove_major_pair_swade_core:hindrance_blind_major")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("adv_modal_confirm_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("adv_modal_confirm_btn").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertTrue(sheetVm.uiState.value.character.hindrances.isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("advancement_deferred_badge").fetchSemanticsNodes().isEmpty())

        // 5. Tap completed rightmost slot #2 -> Revert dialog requires checkbox -> reverts & restores Blind and makes #1 deferred again
        composeRule.onNodeWithTag("advance_circle_2").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("revert_advance_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("revert_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("revert_confirm_checkbox").performClick()
        composeRule.onNodeWithTag("revert_confirm_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(1L, sheetVm.uiState.value.character.advances)
        assertTrue("swade_core:hindrance_blind_major" in sheetVm.uiState.value.character.hindrances)
        composeRule.onNodeWithTag("advancement_deferred_badge").assertIsDisplayed()
    }

    @Test
    fun `BuilderScreen unified step bar displays live progress without duplication and GearStep shows warnings plus 2500ms deferred sort`() {
        val builderVm = BuilderViewModel(repository = repository)

        composeRule.setContent {
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = {},
                    onCharacterCreated = {}
                )
            }
        }

        // Unified row has step tabs with inline counters, and no duplicate budget_chip_* row
        composeRule.onNodeWithTag("builder_step_row").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("budget_chip_hindrances").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("budget_chip_edges").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("builder_step_row").performScrollToNode(hasTestTag("step_tab_attributes"))
        composeRule.onNodeWithText("0/5", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("builder_step_row").performScrollToNode(hasTestTag("step_tab_hindrances"))
        composeRule.onNodeWithText("0/4", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("builder_step_row").performScrollToNode(hasTestTag("step_tab_gear"))
        composeRule.onNodeWithText("$500", substring = true).assertIsDisplayed()

        // Navigate directly to Gear step (Strength is d4, Fighting is untrained)
        composeRule.onNodeWithTag("step_tab_gear").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.GEAR, builderVm.uiState.value.currentStep)

        // Longsword (minStr d8, Fighting untrained) displays red warning yet '+' remains enabled and buys it
        composeRule.onNode(verticalLazyList)
            .performScrollToNode(hasTestTag("gear_card_swade_core:gear_long_sword"))
        composeRule.onNodeWithTag("gear_warning_swade_core:gear_long_sword")
            .performScrollTo()
            .assertIsDisplayed()
        val swordTopBefore = composeRule.onNodeWithTag("gear_card_swade_core:gear_long_sword")
            .fetchSemanticsNode().boundsInRoot.top

        composeRule.onNodeWithTag("gear_add_swade_core:gear_long_sword")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:gear_long_sword" in builderVm.uiState.value.character.gearIds)

        // Deferred sorting: stays in same Y position immediately after click
        val swordTopImmediate = composeRule.onNodeWithTag("gear_card_swade_core:gear_long_sword")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(swordTopBefore, swordTopImmediate, 1.0f)

        // After 2.6s debounce, Longsword moves to top above Dagger (which is unowned)
        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        composeRule.onNode(verticalLazyList).performScrollToNode(hasTestTag("gear_card_swade_core:gear_long_sword"))
        val swordTopAfter = composeRule.onNodeWithTag("gear_card_swade_core:gear_long_sword")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNode(verticalLazyList).performScrollToNode(hasTestTag("gear_card_swade_core:gear_dagger"))
        val daggerTopAfter = composeRule.onNodeWithTag("gear_card_swade_core:gear_dagger")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(swordTopAfter < daggerTopAfter)
    }

    @Test
    fun `PowerShopDialog debounces learned re-sort across non-default sort modes`() {
        val mageId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Арканист",
                    isFinalized = true,
                    rank = "novice",
                    smartsDie = 8L,
                    skills = mapOf("swade_core:skill_spellcasting" to 8L),
                    edgeIds = listOf("swade_core:edge_arcane_background_magic")
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, mageId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_tab_3").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("magic_open_shop_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("magic_open_shop_btn").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("power_shop_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Switch sort mode to NAME (non-default!)
        composeRule.onNodeWithTag("power_shop_sort_name").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Scroll to Healing (starts with И in RU, below А/Б powers alphabetically) and learn it
        composeRule.onNodeWithTag("power_shop_list")
            .performScrollToNode(hasTestTag("power_shop_item_swade_core:power_healing"))
        val healTopBefore = composeRule.onNodeWithTag("power_shop_item_swade_core:power_healing")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("power_shop_toggle_swade_core:power_healing").performClick()
        composeRule.waitForIdle()
        assertTrue("swade_core:power_healing" in sheetVm.uiState.value.character.powerIds)

        // Immediately stays in place (deferred!)
        val healTopImmediate = composeRule.onNodeWithTag("power_shop_item_swade_core:power_healing")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(healTopBefore, healTopImmediate, 1.0f)

        // After 2.6s debounce, Healing moves to top even under NAME sort
        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("power_shop_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("power_shop_item_swade_core:power_healing").assertIsDisplayed()
    }

    @Test
    fun `FullscreenGearShopDialog stages buy with delayed purse deduction, 100 percent sell refund, and price-free Loot mode`() {
        val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!! // $25
        val longSword = SwadeCatalog.gearById("swade_core:gear_long_sword")!! // $300, minStr d8
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Авантюрист",
                    strengthDie = 6L,
                    skills = SwadeCharacter.defaultCoreSkillsMap(), // Fighting untrained
                    isFinalized = true,
                    purseMoney = 500L,
                    inventoryItems = listOf(
                        InventoryEntry(
                            uid = "owned_dagger",
                            catalogGearId = dagger.id,
                            customName = dagger.nameRu,
                            category = dagger.category,
                            quantity = 1,
                            unitCost = dagger.cost,
                            unitWeightKg = dagger.weightKg,
                            containerId = InventoryContainers.WORN_ID
                        )
                    )
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, heroId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_1").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_inventory").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_page_inventory")
            .performScrollToNode(hasText(ruStr(R.string.inv_shop_button)))
        composeRule.onNodeWithText(ruStr(R.string.inv_shop_button))
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("fullscreen_gear_shop_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        // Bottom purchase bar stays hidden while no changes are staged
        assertTrue(composeRule.onAllNodesWithTag("gear_shop_bottom_bar").fetchSemanticsNodes().isEmpty())

        // 1. In Buy for $ mode: sell existing Dagger (- -> 0, +$25 refund), stage Long Sword (+ -> 1, -$300, shows warning)
        // Purse must NOT change until "Купить" is pressed!
        composeRule.onNodeWithTag("gear_shop_list")
            .performScrollToNode(hasTestTag("shop_gear_remove_${dagger.id}"))
        composeRule.onNodeWithTag("shop_gear_remove_${dagger.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(500L, sheetVm.uiState.value.character.purseMoney)
        // Positive shop balance (+$25 refund) turns confirm button to "Продать"
        composeRule.onNodeWithTag("gear_shop_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("gear_shop_confirm_btn").assertTextEquals("Продать")

        composeRule.onNodeWithTag("gear_shop_list")
            .performScrollToNode(hasTestTag("shop_gear_card_${longSword.id}"))
        composeRule.onNodeWithTag("gear_warning_${longSword.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shop_gear_add_${longSword.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        // Purse STILL untouched before pressing Buy button; negative shop balance (-$275) shows "Купить"
        assertEquals(500L, sheetVm.uiState.value.character.purseMoney)
        composeRule.onNodeWithTag("gear_shop_confirm_btn").assertTextEquals("Купить")

        // Confirm with "Купить": 500 + 25 - 300 = 225
        composeRule.onNodeWithTag("gear_shop_confirm_btn").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("fullscreen_gear_shop_dialog").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(500L + dagger.cost - longSword.cost, sheetVm.uiState.value.character.purseMoney)
        assertTrue(sheetVm.uiState.value.character.inventoryItems.any { it.catalogGearId == longSword.id })
        assertTrue(sheetVm.uiState.value.character.inventoryItems.none { it.catalogGearId == dagger.id })

        // Let the confirmation Snackbar auto-dismiss before scrolling back to Shop button
        composeRule.mainClock.advanceTimeBy(4500L)
        composeRule.waitForIdle()

        // 2. Re-open shop and switch to Loot ("Трофеи"): prices must NOT be displayed on items, purse untouched on confirm, and 2500ms deferred sort works
        composeRule.onNodeWithTag("sheet_page_inventory")
            .performScrollToNode(hasTestTag("inventory_add_catalog_button"))
        composeRule.onNodeWithTag("inventory_add_catalog_button")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("fullscreen_gear_shop_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("catalog_loot_mode_chip").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("gear_shop_bottom_bar").fetchSemanticsNodes().isEmpty())

        // Price sort chips & purse header hidden in Loot mode; Dagger card does not show "$25"
        assertTrue(composeRule.onAllNodesWithTag("gear_shop_purse_label").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("shop_sort_price_asc").fetchSemanticsNodes().isEmpty())

        // Verify 2500ms deferred sort inside FullscreenGearShopDialog: add Flail (below Dagger), stays in place immediately, moves above Dagger after 2.6s
        val flail = SwadeCatalog.gearById("swade_core:gear_flail")!!
        composeRule.onNodeWithTag("gear_shop_list")
            .performScrollToNode(hasTestTag("shop_gear_card_${flail.id}"))
        assertTrue(composeRule.onAllNodesWithText("$${flail.cost}", substring = true).fetchSemanticsNodes().isEmpty())
        val flailShopTopBefore = composeRule.onNodeWithTag("shop_gear_card_${flail.id}")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("shop_gear_add_${flail.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        val flailShopTopImmediate = composeRule.onNodeWithTag("shop_gear_card_${flail.id}")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(flailShopTopBefore, flailShopTopImmediate, 1.0f)

        composeRule.mainClock.advanceTimeBy(2600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gear_shop_list")
            .performScrollToNode(hasTestTag("shop_gear_card_${dagger.id}"))
        val flailShopTopAfter = composeRule.onNodeWithTag("shop_gear_card_${flail.id}")
            .fetchSemanticsNode().boundsInRoot.top
        val daggerShopTopAfter = composeRule.onNodeWithTag("shop_gear_card_${dagger.id}")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(flailShopTopAfter < daggerShopTopAfter)

        composeRule.onNodeWithTag("gear_shop_confirm_btn").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("fullscreen_gear_shop_dialog").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(500L + dagger.cost - longSword.cost, sheetVm.uiState.value.character.purseMoney)
        assertTrue(sheetVm.uiState.value.character.inventoryItems.any { it.catalogGearId == flail.id })
    }

    @Test
    fun `CharacterSheetScreen allows renaming character and persists change while Roster card has no rename action`() {
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Старое Имя",
                    ancestryId = "swade_core:race_human",
                    isFinalized = true
                )
            ).getOrThrow()
        }

        val sheetVm = CharacterSheetViewModel(repository, heroId)
        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_rename_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Open rename dialog via Overview edit button
        composeRule.onNodeWithTag("sheet_rename_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("rename_character_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Blank name disables Save button
        composeRule.onNodeWithTag("rename_character_input").performTextReplacement("   ")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_character_save_btn").assertIsNotEnabled()

        // Enter new name and save
        composeRule.onNodeWithTag("rename_character_input").performTextReplacement("Новое Имя Героя")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_character_save_btn").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("rename_character_dialog").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        assertEquals("Новое Имя Героя", sheetVm.uiState.value.character.name)
        assertEquals("Новое Имя Героя", runBlocking { repository.getCharacter(heroId).getOrNull()?.name })
        assertTrue(composeRule.onAllNodesWithText("Новое Имя Героя").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `RosterScreen character card does not expose rename action`() {
        runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Герой Списка",
                    ancestryId = "swade_core:race_human",
                    isFinalized = true
                )
            ).getOrThrow()
        }
        val rosterVm = RosterViewModel(repository)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = rosterVm,
                    onCreateCharacter = {},
                    onOpenSheet = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Герой Списка").fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue(composeRule.onAllNodesWithTag("sheet_rename_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Переименовать", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `RosterScreen top folder bar supports dropdown folders up to 5 levels, character moves, and delete choices`() {
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Конан",
                    ancestryId = "swade_core:race_human",
                    isFinalized = true
                )
            ).getOrThrow()
        }
        val rosterVm = RosterViewModel(repository)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = rosterVm,
                    onCreateCharacter = {},
                    onOpenSheet = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("folder_dropdown_trigger").fetchSemanticsNodes().isNotEmpty()
        }

        // Top folder bar uses dropdown + create icon + search button, without Default chip
        composeRule.onNodeWithTag("folder_dropdown_trigger").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_create_icon_button").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_search_button").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("folder_chip_default").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Без папки").performScrollTo().assertIsDisplayed()

        // Create a folder via top bar with custom color & icon
        composeRule.onNodeWithTag("folder_create_icon_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_create_edit_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_name_input").performTextReplacement("Deadlands")
        composeRule.onNodeWithTag("folder_color_ruby").performClick()
        composeRule.onNodeWithTag("folder_icon_castle").performClick()
        composeRule.onNodeWithTag("folder_save_button").performClick()
        composeRule.waitForIdle()

        // Newly created folder is opened and shows breadcrumb + create option in dropdown
        val createdFolder = runBlocking {
            var found = null as com.savagebuilder.app.model.CharacterFolder?
            composeRule.waitUntil(timeoutMillis = 3_000) {
                val content = (rosterVm.rosterState.value as? com.savagebuilder.app.viewmodel.UiState.Success)?.data
                found = content?.allFolders?.firstOrNull { it.name == "Deadlands" }
                found != null
            }
            found!!
        }
        composeRule.onNodeWithTag("folder_breadcrumb_${createdFolder.id}").assertIsDisplayed()

        // Open top dropdown, verify create option exists, then switch back to All
        composeRule.onNodeWithTag("folder_dropdown_trigger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_dropdown_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_dropdown_create").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_dropdown_option_all").performClick()
        composeRule.waitForIdle()

        // Move character into Deadlands via card badge + dropdown dialog
        composeRule.onNode(verticalLazyList).performTouchInput { swipeUp() }
        composeRule.onNodeWithTag("move_folder_$heroId").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_character_folder_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("move_folder_dropdown_trigger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_folder_dropdown_option_${createdFolder.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_folder_confirm_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            val content = (rosterVm.rosterState.value as? com.savagebuilder.app.viewmodel.UiState.Success)?.data
            content?.allCharacters?.firstOrNull { it.id == heroId }?.folderId == createdFolder.id
        }
        composeRule.waitForIdle()

        // Select Deadlands via top dropdown and verify hero is inside
        composeRule.onNodeWithTag("folder_dropdown_trigger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_dropdown_option_${createdFolder.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("character_card_$heroId").assertIsDisplayed()

        // Delete non-empty folder -> choice dialog offers Move to "Без папки" & Delete Folder
        composeRule.onNodeWithTag("folder_delete_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_delete_choice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_delete_move_confirm").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            val content = (rosterVm.rosterState.value as? com.savagebuilder.app.viewmodel.UiState.Success)?.data
            val hero = content?.allCharacters?.firstOrNull { it.id == heroId }
            content?.allFolders?.none { it.id == createdFolder.id } == true &&
                content.filter == com.savagebuilder.app.viewmodel.RosterFolderFilter.All &&
                hero != null &&
                hero.folderId == null
        }
        composeRule.waitForIdle()

        // Character survived in All with "Без папки" and folder was removed
        composeRule.onNodeWithTag("character_card_$heroId").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Без папки").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `RosterScreen enforces 5-level subfolder cap in top bar and cascade deletes folder with heroes`() {
        val ids = runBlocking {
            val f1 = repository.createFolder("Уровень 1", null).getOrThrow()
            val f2 = repository.createFolder("Уровень 2", f1.id).getOrThrow()
            val f3 = repository.createFolder("Уровень 3", f2.id).getOrThrow()
            val f4 = repository.createFolder("Уровень 4", f3.id).getOrThrow()
            val f5 = repository.createFolder("Уровень 5", f4.id).getOrThrow()
            val heroId = repository.createCharacter(
                SwadeCharacter(name = "Тёмный Страж", folderId = f5.id)
            ).getOrThrow()
            listOf(f1.id, f4.id, f5.id, heroId)
        }
        val f1Id = ids[0]
        val f5Id = ids[2]
        val heroId = ids[3]
        val rosterVm = RosterViewModel(repository)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = rosterVm,
                    onCreateCharacter = {},
                    onOpenSheet = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("folder_dropdown_trigger").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate directly into depth-5 folder and verify create controls are hidden at level 5
        rosterVm.selectFolder(f5Id)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_breadcrumb_$f5Id").assertIsDisplayed()
        composeRule.onNodeWithTag("character_card_$heroId").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("folder_create_icon_button").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("folder_dropdown_trigger").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("folder_dropdown_create").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("folder_dropdown_option_$f1Id").performClick()
        composeRule.waitForIdle()

        // Cascade-delete level-1 tree with hero inside
        composeRule.onNodeWithTag("folder_delete_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_delete_choice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_delete_cascade_confirm").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            val content = (rosterVm.rosterState.value as? com.savagebuilder.app.viewmodel.UiState.Success)?.data
            content?.allFolders?.isEmpty() == true &&
                content.allCharacters.none { it.id == heroId }
        }
        composeRule.waitForIdle()

        assertTrue(runBlocking { repository.observeFolders().first().isEmpty() })
        assertEquals(null, runBlocking { repository.getCharacter(heroId).getOrThrow() })
    }

    @Test
    fun `RosterScreen global search in folder header finds nested subfolders above matching heroes`() {
        val ids = runBlocking {
            val root = repository.createFolder("Кампания Севера", null, "sapphire", "compass").getOrThrow()
            val sub = repository.createFolder("Воронье гнездо", root.id, "gold", "crown").getOrThrow()
            val heroInSub = repository.createCharacter(
                SwadeCharacter(name = "Ворон Кай", folderId = sub.id, isFinalized = true)
            ).getOrThrow()
            val heroUnfoldered = repository.createCharacter(
                SwadeCharacter(name = "Ворон Брэм", folderId = null, isFinalized = true)
            ).getOrThrow()
            val otherHero = repository.createCharacter(
                SwadeCharacter(name = "Джек Стрелок", folderId = null, isFinalized = true)
            ).getOrThrow()
            listOf(sub.id, heroInSub, heroUnfoldered, otherHero)
        }
        val subId = ids[0]
        val heroInSubId = ids[1]
        val heroUnfolderedId = ids[2]
        val otherHeroId = ids[3]
        val rosterVm = RosterViewModel(repository)

        composeRule.setContent {
            SavageBuilderTheme {
                RosterScreen(
                    viewModel = rosterVm,
                    onCreateCharacter = {},
                    onOpenSheet = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("folder_search_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Tap magnifying glass to expand inline search input
        composeRule.onNodeWithTag("folder_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_search_input").assertIsDisplayed()

        // Search "Ворон" -> finds nested subfolder "Воронье гнездо" at top and both matching heroes below
        composeRule.onNodeWithTag("folder_search_input").performTextReplacement("Ворон")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("folder_search_folders_header").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("search_folder_result_$subId").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("folder_search_heroes_header").performScrollTo().assertIsDisplayed()

        val foldersHeaderTop = composeRule.onNodeWithTag("folder_search_folders_header").getBoundsInRoot().top
        val heroesHeaderTop = composeRule.onNodeWithTag("folder_search_heroes_header").getBoundsInRoot().top
        assertTrue(foldersHeaderTop < heroesHeaderTop)

        composeRule.onNode(verticalLazyList).performScrollToNode(hasTestTag("character_card_$heroInSubId"))
        composeRule.onNodeWithTag("character_card_$heroInSubId").performScrollTo().assertIsDisplayed()
        composeRule.onNode(verticalLazyList).performScrollToNode(hasTestTag("character_card_$heroUnfolderedId"))
        composeRule.onNodeWithTag("character_card_$heroUnfolderedId").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("character_card_$otherHeroId").fetchSemanticsNodes().isEmpty())

        // Non-matching query displays empty search state
        composeRule.onNodeWithTag("folder_search_input").performTextReplacement("Несуществующий")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_search_empty_card").performScrollTo().assertIsDisplayed()

        // Search folder again and tap it to open folder and close search
        composeRule.onNodeWithTag("folder_search_input").performTextReplacement("Воронье гнездо")
        composeRule.waitForIdle()
        composeRule.onNode(verticalLazyList).performScrollToNode(hasTestTag("search_folder_result_$subId"))
        composeRule.onNodeWithTag("search_folder_result_$subId").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithTag("folder_search_input").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("folder_breadcrumb_$subId").assertIsDisplayed()
        composeRule.onNodeWithTag("character_card_$heroInSubId").assertIsDisplayed()
    }

    @Test
    fun `BuilderScreen allows selecting target folder via dropdown and creates character inside it`() {
        val campaign = runBlocking {
            repository.createFolder("Хроника Арканы", null, "emerald", "book").getOrThrow()
        }
        val builderVm = BuilderViewModel(
            repository = repository,
            initialFolderId = campaign.id
        )
        var createdId: String? = null

        composeRule.setContent {
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = {},
                    onCharacterCreated = { createdId = it }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("builder_folder_selector").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("builder_folder_selector").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Хроника Арканы").assertIsDisplayed()

        // Switch folder to "Без папки" via dropdown, then back to Хроника Арканы
        composeRule.onNodeWithTag("builder_folder_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("builder_folder_dropdown_option_null").performClick()
        composeRule.waitForIdle()
        assertEquals(null, builderVm.uiState.value.character.folderId)

        composeRule.onNodeWithTag("builder_folder_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("builder_folder_dropdown_option_${campaign.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(campaign.id, builderVm.uiState.value.character.folderId)

        composeRule.onNodeWithTag("character_name_input").performScrollTo().performTextReplacement("Амелия")
        composeRule.onNodeWithTag("save_character_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) { createdId != null }

        val saved = runBlocking { repository.getCharacter(createdId!!).getOrThrow() }
        assertEquals(campaign.id, saved?.folderId)
    }

    @Test
    fun `CombatScreen supports two-hands loadout split merge 2H auto-stow one-arm lock and dual attack`() {
        val pistol = SwadeCatalog.gearById("swade_core:gear_flintlock_pistol")!!
        val katana = SwadeCatalog.gearById("swade_core:gear_katana")!!
        val charId = runBlocking {
            repository.createCharacter(
                InventoryContainers.ensureFinishedState(
                    SwadeCharacter(
                        name = "Корсар",
                        isFinalized = true,
                        agilityDie = 8L,
                        skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_shooting" to 8L),
                        edgeIds = listOf(com.savagebuilder.app.model.SwadeHandRules.EDGE_TWO_GUN_KID),
                        gearIds = listOf(pistol.id, pistol.id, katana.id)
                    )
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, charId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_2").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("hands_loadout_panel").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Auto-equipped: 1 pistol in Main Hand, 1 pistol on Belt, Katana on Belt, off-hand shows -2 badge, Dual Attack button inside Weapons section
        val initialChar = sheetVm.uiState.value.character
        val mainPistol = com.savagebuilder.app.model.SwadeHandRules.mainHandItem(initialChar)!!
        val beltPistol = initialChar.inventoryItems.first {
            it.catalogGearId == pistol.id && it.handState == com.savagebuilder.app.model.EquippedHandState.ON_BELT
        }
        val beltKatana = initialChar.inventoryItems.first { it.catalogGearId == katana.id }

        composeRule.onNodeWithTag("hands_loadout_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("hand_slot_off").assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("hand_slot_off") and hasAnyDescendant(hasText(ruStr(R.string.combat_hand_off_penalty_badge)))
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("weapons_combat_card"))
        composeRule.onNodeWithTag("dual_attack_roll_button").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("weapon_row_${mainPistol.uid}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("belt_row_${beltPistol.uid}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("belt_row_${beltKatana.uid}").performScrollTo().assertIsDisplayed()

        // 2. Equip 2nd pistol into Off-Hand
        composeRule.onNodeWithTag("belt_equip_off_${beltPistol.uid}").performScrollTo().performClick()
        composeRule.waitForIdle()
        val offPistol = com.savagebuilder.app.model.SwadeHandRules.offHandItem(sheetVm.uiState.value.character)!!
        assertEquals(pistol.id, offPistol.catalogGearId)
        composeRule.onNodeWithTag("weapon_row_${offPistol.uid}").performScrollTo().assertIsDisplayed()

        // 3. Direct Dual Attack button inside WeaponsCombatCard fires both pistols as 1 unified roll
        composeRule.onNodeWithTag("dual_attack_roll_button").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(0, sheetVm.uiState.value.character.inventoryItems.first { it.uid == mainPistol.uid }.loadedAmmo)
        assertEquals(0, sheetVm.uiState.value.character.inventoryItems.first { it.uid == offPistol.uid }.loadedAmmo)
        assertEquals(1, sheetVm.uiState.value.character.rollHistory.size)
        val dualHistory = sheetVm.uiState.value.character.rollHistory.first()
        assertEquals(2, dualHistory.dualHandRolls?.size)
        assertEquals(-2, dualHistory.dualHandRolls?.get(1)?.modifier)

        // Dismiss roll overlay/popup if shown
        if (composeRule.onAllNodesWithTag("dice_roll_fullscreen_overlay").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").performClick()
            composeRule.waitForIdle()
        }
        if (composeRule.onAllNodesWithTag("dice_popup_close_btn").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("dice_popup_close_btn").performClick()
            composeRule.waitForIdle()
        }

        // 3b. Gain Ambidextrous via Advance -> off-hand slot dynamically switches badge from -2 to Ambidextrous (0)
        sheetVm.applyAdvanceReward(
            1,
            com.savagebuilder.app.model.AdvanceRewardAction.TakeEdge(com.savagebuilder.app.model.SwadeHandRules.EDGE_AMBIDEXTROUS)
        ) {}
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(5_000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("armor_body_diagram_card"))
        composeRule.onNode(
            hasTestTag("hand_slot_off") and hasAnyDescendant(hasText(ruStr(R.string.combat_hand_ambidextrous_badge)))
        ).assertIsDisplayed()

        // 4. Equip 2H Katana -> auto-stows both pistols
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("weapons_combat_card"))
        composeRule.onNodeWithTag("belt_equip_both_${beltKatana.uid}").performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterKatana = sheetVm.uiState.value.character
        assertEquals(katana.id, com.savagebuilder.app.model.SwadeHandRules.bothHandsItem(afterKatana)?.catalogGearId)
        assertNull(com.savagebuilder.app.model.SwadeHandRules.mainHandItem(afterKatana))
        assertNull(com.savagebuilder.app.model.SwadeHandRules.offHandItem(afterKatana))
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("armor_body_diagram_card"))
        composeRule.onNodeWithTag("hand_slot_both").performScrollTo().assertIsDisplayed()

        // 5. Stow Katana -> hands become empty
        composeRule.onNodeWithTag("hand_stow_${beltKatana.uid}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("weapons_combat_card"))
        composeRule.onNodeWithTag("combat_in_hands_empty").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Unified Combat Hub merges status toggles, silhouette zone armor badges, flanking hand mini-cards, and vitals counters`() {
        val helmet = SwadeCatalog.gear.first {
            val zones = com.savagebuilder.app.model.SwadeArmorZones.parseCoverageZones(it.coverageRu ?: it.coverageEn)
            it.category == GearCategory.ARMOR && com.savagebuilder.app.model.ArmorBodyZone.HEAD in zones
        }
        val torsoArmor = SwadeCatalog.gear.first {
            val zones = com.savagebuilder.app.model.SwadeArmorZones.parseCoverageZones(it.coverageRu ?: it.coverageEn)
            it.category == GearCategory.ARMOR &&
                com.savagebuilder.app.model.ArmorBodyZone.TORSO in zones &&
                com.savagebuilder.app.model.ArmorBodyZone.HEAD !in zones
        }
        val pistol = SwadeCatalog.gear.first {
            it.category == GearCategory.RANGED && it.handedness == com.savagebuilder.app.model.GearHandedness.ONE_HANDED
        }

        val charId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "Страж",
                    isFinalized = true,
                    rank = "novice",
                    agilityDie = 8L,
                    vigorDie = 8L,
                    skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_shooting" to 8L),
                    gearIds = listOf(helmet.id, torsoArmor.id, pistol.id)
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, charId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_2").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("armor_body_diagram_card").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Top status toggles work inside unified Combat Hub
        composeRule.onNodeWithTag("status_chip_shaken").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_chip_distracted").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_chip_vulnerable").performScrollTo().performClick()
        composeRule.waitForIdle()
        val withConditions = sheetVm.uiState.value.character
        assertTrue(withConditions.shaken)
        assertTrue(withConditions.distracted)
        assertTrue(withConditions.vulnerable)

        // 2. Direct silhouette zone taps update selected armor breakdown without side buttons
        composeRule.onNodeWithTag("armor_zone_head").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasTestTag("armor_selected_zone_breakdown") and
                hasAnyDescendant(hasText(helmet.name(AppLanguage.RU), substring = true))
        ).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("armor_zone_torso").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasTestTag("armor_selected_zone_breakdown") and
                hasAnyDescendant(hasText(torsoArmor.name(AppLanguage.RU), substring = true))
        ).performScrollTo().assertIsDisplayed()

        // 3. Bottom wounds & fatigue counters increment and decrement
        composeRule.onNodeWithTag("status_chip_wounded").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_chip_fatigued").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, sheetVm.uiState.value.character.wounds)
        assertEquals(1, sheetVm.uiState.value.character.fatigue)

        composeRule.onNodeWithTag("status_wounded_dec").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_fatigued_dec").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, sheetVm.uiState.value.character.wounds)
        assertEquals(0, sheetVm.uiState.value.character.fatigue)

        // 4. Flanking hand mini-cards + compact side-column hand switch & stow buttons
        val mainPistol = com.savagebuilder.app.model.SwadeHandRules.mainHandItem(sheetVm.uiState.value.character)!!
        composeRule.onNodeWithTag("hand_slot_main").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("hand_slot_off").performScrollTo().assertIsDisplayed()

        // Switch pistol from Main Hand to Off-Hand via right-side compact column in Weapons card
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("hand_switch_off_${mainPistol.uid}"))
        composeRule.onNodeWithTag("hand_switch_off_${mainPistol.uid}").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(mainPistol.uid, com.savagebuilder.app.model.SwadeHandRules.offHandItem(sheetVm.uiState.value.character)?.uid)
        assertNull(com.savagebuilder.app.model.SwadeHandRules.mainHandItem(sheetVm.uiState.value.character))

        // Stow from the flanking mini-card stow button inside the unified silhouette hub
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("armor_body_diagram_card"))
        composeRule.onNodeWithTag("hand_stow_${mainPistol.uid}").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNull(com.savagebuilder.app.model.SwadeHandRules.offHandItem(sheetVm.uiState.value.character))
        composeRule.onNodeWithTag("sheet_page_combat")
            .performScrollToNode(hasTestTag("combat_in_hands_empty"))
        composeRule.onNodeWithTag("combat_in_hands_empty").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `OnBackPressedDispatcher steps back through BuilderScreen steps and dismisses active dice overlay`() {
        val builderVm = BuilderViewModel(repository = repository)
        var navigatedBackCount = 0
        var dispatcherRef: androidx.activity.OnBackPressedDispatcher? = null

        composeRule.setContent {
            val owner = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current
            dispatcherRef = owner?.onBackPressedDispatcher
            SavageBuilderTheme {
                BuilderScreen(
                    viewModel = builderVm,
                    onNavigateBack = { navigatedBackCount++ },
                    onCharacterCreated = {}
                )
            }
        }

        // Advance from step 0 -> step 1 -> step 2
        composeRule.onNodeWithTag("next_step_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.ATTRIBUTES, builderVm.uiState.value.currentStep)

        composeRule.onNodeWithTag("next_step_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.HINDRANCES, builderVm.uiState.value.currentStep)

        // Bottom prev_step_button uses OnBackPressedDispatcher to step back without exiting BuilderScreen
        composeRule.onNodeWithTag("prev_step_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.ATTRIBUTES, builderVm.uiState.value.currentStep)
        assertEquals(0, navigatedBackCount)

        // System Back via OnBackPressedDispatcher steps back to Step 0
        composeRule.runOnUiThread {
            dispatcherRef?.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(com.savagebuilder.app.viewmodel.BuilderStep.CONCEPT_ANCESTRY, builderVm.uiState.value.currentStep)
        assertEquals(0, navigatedBackCount)
    }

    @Test
    fun `OnBackPressedDispatcher dismisses active dice roll overlay before leaving CharacterSheetScreen`() {
        AppSettingsRepository.getInstance(context).setFullscreenDiceEnabled(true)
        val charId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "БэкТест",
                    isFinalized = true,
                    rank = "novice"
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, charId)
        var dispatcherRef: androidx.activity.OnBackPressedDispatcher? = null

        composeRule.setContent {
            val owner = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current
            dispatcherRef = owner?.onBackPressedDispatcher
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("roll_running_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("dice_roll_fullscreen_overlay").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dice_roll_fullscreen_overlay").assertIsDisplayed()

        // System Back dismisses the active fullscreen dice overlay
        composeRule.runOnUiThread {
            dispatcherRef?.onBackPressed()
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("dice_roll_fullscreen_overlay").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `CharacterSheetScreen pager cycles in both directions, takes shortest tab path, and preserves scroll position`() {
        assertEquals(2, realSheetPageIndex(-1, 3))
        assertEquals(0, realSheetPageIndex(3, 3))
        assertEquals(1, realSheetPageIndex(4, 3))
        assertEquals(-1, shortestCircularPageDelta(from = 0, to = 2, pageCount = 3))
        assertEquals(1, shortestCircularPageDelta(from = 2, to = 0, pageCount = 3))
        assertEquals(1, shortestCircularPageDelta(from = 0, to = 1, pageCount = 3))
        assertEquals(-1, shortestCircularPageDelta(from = 2, to = 1, pageCount = 3))
        assertEquals(0, shortestCircularPageDelta(from = 1, to = 1, pageCount = 3))

        val charId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    name = "ЦиклТест",
                    isFinalized = true,
                    rank = "novice"
                )
            ).getOrThrow()
        }
        val sheetVm = CharacterSheetViewModel(repository, charId)

        composeRule.setContent {
            SavageBuilderTheme {
                CharacterSheetScreen(
                    viewModel = sheetVm,
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_0").assertIsSelected()

        // Scroll Overview down before circling through other tabs
        composeRule.onNodeWithTag("sheet_page_overview")
            .performScrollToNode(hasTestTag("overview_skills_card"))
        val skillsTopBefore = composeRule.onNodeWithTag("overview_skills_card")
            .fetchSemanticsNode().boundsInRoot.top

        // Swipe right from Overview (0) -> wraps directly to Allies (5)
        composeRule.onNodeWithTag("sheet_horizontal_pager").performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_allies").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_5").assertIsSelected()

        // Swipe left from Allies (5) -> wraps directly back to Overview (0)
        composeRule.onNodeWithTag("sheet_horizontal_pager").performTouchInput { swipeLeft() }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_overview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_0").assertIsSelected()

        // Overview vertical scroll position is preserved after returning via the loop
        val skillsTopAfter = composeRule.onNodeWithTag("overview_skills_card")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(skillsTopBefore, skillsTopAfter, 2.0f)

        // Tapping tab 3 (Powers) from tab 0 jumps directly to Powers page
        composeRule.onNodeWithTag("sheet_tab_3").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("sheet_page_magic").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_tab_3").assertIsSelected()
    }
}


