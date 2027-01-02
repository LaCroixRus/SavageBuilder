package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwadeAmmoPresetsTest {

    @Test
    fun registryContainsAllSeventeenTacticalSwadePresetsSplitIntoTwoGroups() {
        assertEquals(17, SwadeAmmoPresets.all.size)
        assertEquals(11, SwadeAmmoPresets.firearmPresets.size)
        assertEquals(6, SwadeAmmoPresets.shotShellPresets.size)
        assertEquals(17, SwadeAmmoPresets.all.map { it.id }.toSet().size)
    }

    @Test
    fun sabotIsBlockedOnSmallBulletsAndAllowedOnMediumHeavyAndSlugs() {
        val sabot = SwadeAmmoPresets.byId("sabot")
        assertNotNull(sabot)
        assertFalse(SwadeAmmoPresets.isPresetAllowedForAmmo(sabot!!, "swade_core:gear_small_bullets"))
        assertTrue(SwadeAmmoPresets.isPresetAllowedForAmmo(sabot, "swade_core:gear_medium_bullets"))
        assertTrue(SwadeAmmoPresets.isPresetAllowedForAmmo(sabot, "swade_core:gear_heavy_bullets"))
        assertTrue(SwadeAmmoPresets.isPresetAllowedForAmmo(sabot, SwadeShotgunRules.SLUG_GEAR_ID))
        assertEquals(3, sabot.apBonus)
        assertEquals(100, sabot.costMultiplier)
    }

    @Test
    fun rubberAppliesMinusTwoForBulletsAndMinusThreeForShotgun12G() {
        val rubber = SwadeAmmoPresets.byId("rubber")!!
        val bulletMods = rubber.toAmmoModifiers(isShotgun12G = false)
        val shotgunMods = rubber.toAmmoModifiers(isShotgun12G = true)
        assertEquals(-2, bulletMods.flatDamage)
        assertEquals(-3, shotgunMods.flatDamage)

        val bulletUp = rubber.toUpgradeModifiers(isShotgun12G = false, lang = AppLanguage.RU)
        val shotgunUp = rubber.toUpgradeModifiers(isShotgun12G = true, lang = AppLanguage.RU)
        assertEquals(-2, bulletUp.first { it.kind == GearUpgradeKind.FLAT_DAMAGE }.value)
        assertEquals(-3, shotgunUp.first { it.kind == GearUpgradeKind.FLAT_DAMAGE }.value)
    }

    @Test
    fun switchingPresetsReplacesOnlyPresetUpgradesAndPreservesManualOnes() {
        val manual = GearUpgradeModifier(
            id = "manual_user_upgrade",
            label = "Homebrew",
            kind = GearUpgradeKind.ATTACK_BONUS,
            value = 1,
            enabled = true
        )
        val ap = SwadeAmmoPresets.byId("ap")!!
        val hp = SwadeAmmoPresets.byId("hollow_point")!!

        val withAp = SwadeAmmoPresets.replacePresetUpgrades(listOf(manual), ap, isShotgun12G = false, AppLanguage.RU)
        assertEquals("ap", SwadeAmmoPresets.detectPresetId(withAp))
        assertTrue(withAp.any { it.id == "manual_user_upgrade" })
        assertEquals(-1, withAp.first { it.kind == GearUpgradeKind.FLAT_DAMAGE }.value)
        assertEquals(2, withAp.first { it.kind == GearUpgradeKind.AP_BONUS }.value)

        val withHp = SwadeAmmoPresets.replacePresetUpgrades(withAp, hp, isShotgun12G = false, AppLanguage.RU)
        assertEquals("hollow_point", SwadeAmmoPresets.detectPresetId(withHp))
        assertTrue(withHp.any { it.id == "manual_user_upgrade" })
        assertFalse(withHp.any { it.kind == GearUpgradeKind.AP_BONUS })
        assertEquals(1, withHp.first { it.kind == GearUpgradeKind.FLAT_DAMAGE }.value)

        val cleared = SwadeAmmoPresets.replacePresetUpgrades(withHp, null, isShotgun12G = false, AppLanguage.RU)
        assertNull(SwadeAmmoPresets.detectPresetId(cleared))
        assertEquals(listOf(manual), cleared)
    }

    @Test
    fun costMultiplicationIsPackAwareAndNeverCompoundsOnRepeatedSwitching() {
        // Pack of 50 bullets costing 15
        assertEquals(1, SwadeAmmoPresets.computePackAwareCost(15, 50, 1))
        assertEquals(1, SwadeAmmoPresets.computePackAwareCost(15, 50, 2)) // AP x2 -> ceil(30/50) = 1
        assertEquals(3, SwadeAmmoPresets.computePackAwareCost(15, 50, 10)) // Silent x10 -> ceil(150/50) = 3
        assertEquals(15, SwadeAmmoPresets.computePackAwareCost(15, 50, 50)) // Silver x50 -> ceil(750/50) = 15
        assertEquals(30, SwadeAmmoPresets.computePackAwareCost(15, 50, 100)) // Sabot x100 -> ceil(1500/50) = 30

        // Un-normalized pack / Gear Constructor base cost
        assertEquals(30, SwadeAmmoPresets.computeMultipliedCost(15, 2))
        assertEquals(45, SwadeAmmoPresets.computeMultipliedCost(15, 3))
        assertEquals(1500, SwadeAmmoPresets.computeMultipliedCost(15, 100))
        assertEquals(0, SwadeAmmoPresets.computeMultipliedCost(0, 50))
    }

    @Test
    fun nameSuffixAndNotesReplaceCleanlyWithoutDuplication() {
        val ap = SwadeAmmoPresets.byId("ap")!!
        val inc = SwadeAmmoPresets.byId("incendiary")!!
        com.savagebuilder.app.data.LocalizationCatalog.ensureBuiltinRuAvailable()

        val name1 = SwadeAmmoPresets.applyNameSuffix("9mm", "9mm", ap, AppLanguage.RU)
        assertEquals("9mm • AP", name1)
        val name2 = SwadeAmmoPresets.applyNameSuffix(name1, "9mm", inc, AppLanguage.RU)
        assertEquals("9mm • Зажиг.", name2)
        val name3 = SwadeAmmoPresets.applyNameSuffix(name2, "9mm", null, AppLanguage.RU)
        assertEquals("9mm", name3)
        val blankName = SwadeAmmoPresets.applyNameSuffix("", "", ap, AppLanguage.EN)
        assertEquals("Armor-Piercing (AP)", blankName)

        val notes1 = SwadeAmmoPresets.applyNotesPreset("My house rule", ap, AppLanguage.EN)
        assertTrue(notes1.contains("My house rule"))
        assertTrue(notes1.contains("AP 2"))
        val notes2 = SwadeAmmoPresets.applyNotesPreset(notes1, inc, AppLanguage.EN)
        assertTrue(notes2.contains("My house rule"))
        assertFalse(notes2.contains("AP 2"))
        assertTrue(notes2.contains("Fire rules"))
        val notes3 = SwadeAmmoPresets.applyNotesPreset(notes2, null, AppLanguage.EN)
        assertEquals("My house rule", notes3)
    }

    @Test
    fun incendiaryAndDragonsBreathCarryFireElement() {
        val inc = SwadeAmmoPresets.byId("incendiary")!!
        val db = SwadeAmmoPresets.byId("dragons_breath")!!
        assertEquals(DamageElementType.FIRE, inc.damageType)
        assertEquals(DamageElementType.FIRE, db.damageType)
        assertEquals(ShotgunProfileMode.BUCKSHOT, db.toAmmoModifiers(isShotgun12G = true).shotgunProfileMode)

        val up = inc.toUpgradeModifiers(isShotgun12G = false, lang = AppLanguage.RU)
        assertEquals(1, up.size)
        assertEquals(DamageElementType.FIRE, up.first().damageType)
    }
}
