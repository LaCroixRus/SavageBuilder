package com.savagebuilder.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.RollPopupDuration
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.screens.CharacterSheetScreen
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CombatAndShopsUiCujTest : ComposeUiCujTestSupport() {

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
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals(String.format(ruStr(R.string.combat_inline_mag_count), 6, 6))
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
}
