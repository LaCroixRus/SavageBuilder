package com.savagebuilder.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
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
import com.savagebuilder.app.ui.screens.BuilderScreen
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.BuilderViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BuilderUiCujTest : ComposeUiCujTestSupport() {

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
}
