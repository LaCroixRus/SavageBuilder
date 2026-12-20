package com.savagebuilder.app.model

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.ui.components.ItemModifierDialog
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrademarkWeaponTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun trademarkWeaponBonus_respectsEdgeAndImprovedEdge() {
        val noEdge = SwadeCharacter(id = "c1", name = "Plain", ancestryId = "swade_core:human")
        assertEquals(0, SwadeCalculator.trademarkWeaponBonus(noEdge))

        val withBase = noEdge.copy(edgeIds = listOf(SwadeCalculator.TRADEMARK_WEAPON_EDGE_ID))
        assertEquals(1, SwadeCalculator.trademarkWeaponBonus(withBase))

        val withImproved = noEdge.copy(
            edgeIds = listOf(
                SwadeCalculator.TRADEMARK_WEAPON_EDGE_ID,
                SwadeCalculator.IMPROVED_TRADEMARK_WEAPON_EDGE_ID
            )
        )
        assertEquals(2, SwadeCalculator.trademarkWeaponBonus(withImproved))

        // Improved edge without base edge should not activate.
        val onlyImproved = noEdge.copy(edgeIds = listOf(SwadeCalculator.IMPROVED_TRADEMARK_WEAPON_EDGE_ID))
        assertEquals(0, SwadeCalculator.trademarkWeaponBonus(onlyImproved))
    }

    @Test
    fun jsonSerialization_roundTripsIsTrademarkWeaponAndOmitsWhenFalse() {
        val tmSword = InventoryEntry(
            uid = "w1",
            customName = "Excalibur",
            category = GearCategory.MELEE,
            handState = EquippedHandState.MAIN_HAND,
            overrides = ItemCustomOverrides(isTrademarkWeapon = true)
        )
        val regularSword = InventoryEntry(
            uid = "w2",
            customName = "Iron Sword",
            category = GearCategory.MELEE,
            handState = EquippedHandState.ON_BELT
        )
        val hero = SwadeCharacter(
            id = "hero_tm",
            name = "Arthur",
            ancestryId = "swade_core:human",
            edgeIds = listOf(SwadeCalculator.TRADEMARK_WEAPON_EDGE_ID),
            inventoryItems = listOf(tmSword, regularSword),
            isFinalized = true
        )

        val json = CharacterJsonSerializer.toJson(hero)
        assertTrue(Regex("\"isTrademarkWeapon\"\\s*:\\s*true").containsMatchIn(json))

        val restored = CharacterJsonSerializer.fromJson(json).getOrThrow()
        val restoredTm = restored.inventoryItems.first { it.uid == "w1" }
        val restoredRegular = restored.inventoryItems.first { it.uid == "w2" }
        assertTrue(restoredTm.overrides?.isTrademarkWeapon == true)
        assertTrue(restoredTm.isModified)
        assertFalse(restoredRegular.overrides?.isTrademarkWeapon == true)
    }

    @Test
    fun derivedParry_appliesTrademarkBonusToHeldMeleeAndRangedWeaponsOnlyWithEdge() {
        val baseHero = SwadeCharacter(
            id = "hero_p",
            name = "Duelist",
            ancestryId = "swade_core:human",
            skills = mapOf("swade_core:skill_fighting" to 8), // Parry base = 2 + 4 = 6
            isFinalized = true
        )

        val tmMeleeHeld = InventoryEntry(
            uid = "m1",
            customName = "Sabre",
            category = GearCategory.MELEE,
            parryBonus = 1,
            handState = EquippedHandState.MAIN_HAND,
            overrides = ItemCustomOverrides(isTrademarkWeapon = true)
        )
        val tmRangedHeld = InventoryEntry(
            uid = "r1",
            customName = "Peacemaker",
            category = GearCategory.RANGED,
            handState = EquippedHandState.MAIN_HAND,
            overrides = ItemCustomOverrides(isTrademarkWeapon = true)
        )
        val tmOnBelt = tmMeleeHeld.copy(handState = EquippedHandState.ON_BELT)
        val shieldHeld = InventoryEntry(
            uid = "s1",
            customName = "Buckler",
            category = GearCategory.SHIELD,
            parryBonus = 2,
            handState = EquippedHandState.OFF_HAND
        )

        // Without edge: only weapon's own parryBonus (+1) applies.
        val noEdgeMelee = baseHero.copy(inventoryItems = listOf(tmMeleeHeld))
        assertEquals(7, SwadeCalculator.calculateDerivedStats(noEdgeMelee).parry)

        // With edge + held melee weapon (+1 own + +1 trademark = +2 -> 8).
        val withEdgeMelee = noEdgeMelee.copy(edgeIds = listOf(SwadeCalculator.TRADEMARK_WEAPON_EDGE_ID))
        assertEquals(8, SwadeCalculator.calculateDerivedStats(withEdgeMelee).parry)

        // With edge + held ranged weapon (+1 trademark -> 7).
        val withEdgeRanged = baseHero.copy(
            edgeIds = listOf(SwadeCalculator.TRADEMARK_WEAPON_EDGE_ID),
            inventoryItems = listOf(tmRangedHeld)
        )
        assertEquals(7, SwadeCalculator.calculateDerivedStats(withEdgeRanged).parry)

        // With edge + held ranged weapon + shield (+1 tm + +2 shield -> 9).
        val withEdgeRangedAndShield = withEdgeRanged.copy(
            inventoryItems = listOf(tmRangedHeld, shieldHeld)
        )
        assertEquals(9, SwadeCalculator.calculateDerivedStats(withEdgeRangedAndShield).parry)

        // On belt: 0 parry bonus from weapon or trademark.
        val withEdgeOnBelt = baseHero.copy(
            edgeIds = listOf(SwadeCalculator.TRADEMARK_WEAPON_EDGE_ID),
            inventoryItems = listOf(tmOnBelt)
        )
        assertEquals(6, SwadeCalculator.calculateDerivedStats(withEdgeOnBelt).parry)
    }

    @Test
    fun trademarkBonusForEntry_appliesToMeleeThrownAndRangedWeapons() {
        val hero = SwadeCharacter(
            id = "hero_atk",
            name = "Ranger",
            ancestryId = "swade_core:human",
            edgeIds = listOf(SwadeCalculator.TRADEMARK_WEAPON_EDGE_ID)
        )
        val melee = InventoryEntry(
            uid = "m",
            customName = "Blade",
            category = GearCategory.MELEE,
            overrides = ItemCustomOverrides(isTrademarkWeapon = true)
        )
        val ranged = InventoryEntry(
            uid = "r",
            customName = "Revolver",
            category = GearCategory.RANGED,
            overrides = ItemCustomOverrides(isTrademarkWeapon = true)
        )
        val thrown = InventoryEntry(
            uid = "t",
            customName = "Throwing Knife",
            category = GearCategory.RANGED,
            overrides = ItemCustomOverrides(
                attackSkillOverride = WeaponAttackSkillOverride.ATHLETICS,
                isTrademarkWeapon = true
            )
        )
        val armor = InventoryEntry(
            uid = "a",
            customName = "Coat",
            category = GearCategory.ARMOR,
            overrides = ItemCustomOverrides(isTrademarkWeapon = true)
        )

        assertEquals(1, SwadeCalculator.trademarkBonusForEntry(hero, melee))
        assertEquals(1, SwadeCalculator.trademarkBonusForEntry(hero, ranged))
        assertEquals(1, SwadeCalculator.trademarkBonusForEntry(hero, thrown))
        assertEquals("swade_core:skill_athletics", SwadeGearModifier.resolve(thrown).attackSkillId)
        assertEquals(0, SwadeCalculator.trademarkBonusForEntry(hero, armor))
    }

    @Test
    fun itemModifierDialog_hidesSwitchWithoutEdgeAndTogglesWithEdge() {
        val weapon = InventoryEntry(
            uid = "w_ui",
            customName = "Colt",
            category = GearCategory.RANGED
        )

        // First verify hidden without edge.
        var savedOverrides: ItemCustomOverrides? = null
        composeRule.setContent {
            SavageBuilderTheme {
                ItemModifierDialog(
                    entry = weapon,
                    trademarkWeaponBonus = 0,
                    onSave = { ov, _, _, _, _ -> savedOverrides = ov },
                    onReset = {},
                    onDismiss = {}
                )
            }
        }
        assertTrue(composeRule.onAllNodesWithTag("item_mod_trademark_switch").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun itemModifierDialog_showsAndSavesTrademarkSwitchWhenEdgePresent() {
        val weapon = InventoryEntry(
            uid = "w_ui_2",
            customName = "Colt",
            category = GearCategory.RANGED
        )
        var savedOverrides: ItemCustomOverrides? = null

        composeRule.setContent {
            SavageBuilderTheme {
                ItemModifierDialog(
                    entry = weapon,
                    trademarkWeaponBonus = 1,
                    onSave = { ov, _, _, _, _ -> savedOverrides = ov },
                    onReset = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("item_mod_trademark_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("weapon_trademark_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("item_mod_save_btn").performClick()

        assertTrue(savedOverrides?.isTrademarkWeapon == true)
    }
}
