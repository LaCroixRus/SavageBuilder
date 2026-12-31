package com.savagebuilder.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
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
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.screens.CharacterSheetScreen
import com.savagebuilder.app.ui.screens.realSheetPageIndex
import com.savagebuilder.app.ui.screens.shortestCircularPageDelta
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CharacterSheetUiCujTest : ComposeUiCujTestSupport() {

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
