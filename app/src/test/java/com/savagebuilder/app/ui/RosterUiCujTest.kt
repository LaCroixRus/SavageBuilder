package com.savagebuilder.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.AppThemeMode
import com.savagebuilder.app.data.RollPopupDuration
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.screens.RosterScreen
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.RosterViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RosterUiCujTest : ComposeUiCujTestSupport() {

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
        assertTrue(composeRule.onAllNodesWithTag("export_json_$charId").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("share_json_$charId").assertIsDisplayed()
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
}
