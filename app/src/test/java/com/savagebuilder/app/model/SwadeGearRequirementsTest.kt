package com.savagebuilder.app.model

import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwadeGearRequirementsTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        SwadeCatalog.init(context)
    }

    @Test
    fun `long sword warns when strength below d8 even when fighting is trained`() {
        val longSword = SwadeCatalog.gearById("swade_core:gear_long_sword")!!
        val weakHero = SwadeCharacter(
            name = "Слабый фехтовальщик",
            strengthDie = 6L,
            skills = mapOf("swade_core:skill_fighting" to 6L)
        )

        val warning = SwadeGearRequirements.evaluate(longSword, weakHero, AppLanguage.RU)
        assertTrue(warning.hasAnyWarning)
        assertTrue(warning.minStrMissing)
        assertEquals("d8", warning.requiredMinStr)
        assertEquals("d6", warning.currentStrLabel)
        assertNull(warning.untrainedSkillId)

        val strongHero = weakHero.copy(strengthDie = 8L)
        val ok = SwadeGearRequirements.evaluate(longSword, strongHero, AppLanguage.RU)
        assertFalse(ok.hasAnyWarning)
        assertFalse(ok.minStrMissing)
        assertNull(ok.untrainedSkillId)
    }

    @Test
    fun `melee and shield warn when fighting is untrained and ranged warns when shooting is untrained`() {
        val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!!
        val shield = SwadeCatalog.gearById("swade_core:gear_large_shield")!!
        val bow = SwadeCatalog.gearById("swade_core:gear_bow")!!
        val hero = SwadeCharacter(
            name = "Новичок",
            strengthDie = 6L,
            skills = SwadeCharacter.defaultCoreSkillsMap() // Athletics d4, Fighting/Shooting untrained
        )

        val daggerWarn = SwadeGearRequirements.evaluate(dagger, hero, AppLanguage.RU)
        assertTrue(daggerWarn.hasAnyWarning)
        assertFalse(daggerWarn.minStrMissing)
        assertEquals("swade_core:skill_fighting", daggerWarn.untrainedSkillId)
        assertEquals("Драка", daggerWarn.untrainedSkillName)

        val shieldWarn = SwadeGearRequirements.evaluate(shield, hero, AppLanguage.EN)
        assertTrue(shieldWarn.hasAnyWarning)
        assertTrue(shieldWarn.minStrMissing) // d6 < d8
        assertEquals("swade_core:skill_fighting", shieldWarn.untrainedSkillId)
        assertEquals("Fighting", shieldWarn.untrainedSkillName)

        val bowWarn = SwadeGearRequirements.evaluate(bow, hero, AppLanguage.RU)
        assertTrue(bowWarn.hasAnyWarning)
        assertEquals("swade_core:skill_shooting", bowWarn.untrainedSkillId)
        assertEquals("Стрельба", bowWarn.untrainedSkillName)
    }

    @Test
    fun `armor checks minStr only and misc or ammo never require fighting skill`() {
        val chainMail = SwadeCatalog.gearById("swade_core:gear_chain_mail")!!
        val backpack = SwadeCatalog.gearById("swade_core:gear_backpack")!!
        val arrows = SwadeCatalog.gearById("swade_core:gear_arrows_bolts")!!
        val untrainedHero = SwadeCharacter(
            name = "Учёный",
            strengthDie = 6L,
            skills = SwadeCharacter.defaultCoreSkillsMap()
        )

        val armorWarn = SwadeGearRequirements.evaluate(chainMail, untrainedHero, AppLanguage.RU)
        assertTrue(armorWarn.hasAnyWarning)
        assertTrue(armorWarn.minStrMissing)
        assertNull(armorWarn.untrainedSkillId)

        val armorOk = SwadeGearRequirements.evaluate(chainMail, untrainedHero.copy(strengthDie = 8L), AppLanguage.RU)
        assertFalse(armorOk.hasAnyWarning)

        assertFalse(SwadeGearRequirements.evaluate(backpack, untrainedHero, AppLanguage.RU).hasAnyWarning)
        assertFalse(SwadeGearRequirements.evaluate(arrows, untrainedHero, AppLanguage.RU).hasAnyWarning)
    }
}
