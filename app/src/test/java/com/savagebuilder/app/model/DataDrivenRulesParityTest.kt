package com.savagebuilder.app.model

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [36])
class DataDrivenRulesParityTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        SwadeCatalog.init(context)
    }

    @Test
    fun ammoRules_areLoadedDirectlyFromJson() {
        val bow = SwadeAmmoRules.requirementForWeapon("swade_core:gear_bow", AppLanguage.EN)
        assertEquals(listOf("swade_core:gear_arrows_bolts"), bow?.ammoGearIds)
        assertEquals(5, SwadeAmmoRules.ammoPackSize("swade_core:gear_arrows_bolts"))

        val shotgun = SwadeAmmoRules.requirementForWeapon("swade_core:gear_pump_shotgun", AppLanguage.RU)
        assertEquals(
            listOf("swade_core:gear_shotgun_buckshot", "swade_core:gear_shotgun_slugs"),
            shotgun?.ammoGearIds
        )
        assertEquals("Боеприпасы 12G", shotgun?.caliberLabel)

        val laser = SwadeAmmoRules.requirementForWeapon("swade_core:gear_gatling_laser", AppLanguage.EN)
        assertEquals(listOf("swade_core:gear_laser_battery_gatling"), laser?.ammoGearIds)
        assertEquals(200, SwadeAmmoRules.ammoPackSize("swade_core:gear_laser_battery_gatling"))
        assertNull(SwadeAmmoRules.requirementForWeapon("swade_core:gear_frag_grenade", AppLanguage.EN))
    }

    @Test
    fun hindranceEffects_drivePaceToughnessAndSkillPenalties() {
        val base = SwadeCalculator.calculateDerivedStats(SwadeCharacter())

        val slowMajor = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(hindrances = listOf("swade_core:hindrance_slow_major"))
        )
        assertEquals(base.pace - 2, slowMajor.pace)
        assertEquals(-2, slowMajor.skillModifiers["swade_core:skill_athletics"])

        val obese = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(hindrances = listOf("swade_core:hindrance_obese_minor"))
        )
        assertEquals(base.pace - 1, obese.pace)
        assertEquals(base.toughness + 1, obese.toughness)

        val small = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(hindrances = listOf("swade_core:hindrance_small_minor"))
        )
        assertEquals(base.toughness - 1, small.toughness)

        val tongueTied = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(hindrances = listOf("swade_core:hindrance_tongue_tied_major"))
        )
        assertEquals(-1, tongueTied.skillModifiers["swade_core:skill_intimidation"])
        assertEquals(-1, tongueTied.skillModifiers["swade_core:skill_persuasion"])
        assertEquals(-1, tongueTied.skillModifiers["swade_core:skill_taunt"])

        val clueless = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(hindrances = listOf("swade_core:hindrance_clueless_major"))
        )
        assertEquals(-2, clueless.skillModifiers["swade_core:skill_common_knowledge"])
        assertEquals(-2, clueless.skillModifiers["swade_core:skill_notice"])

        val clumsy = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(hindrances = listOf("swade_core:hindrance_clumsy_major"))
        )
        assertEquals(-2, clumsy.skillModifiers["swade_core:skill_athletics"])
        assertEquals(-2, clumsy.skillModifiers["swade_core:skill_stealth"])
    }

    @Test
    fun conflictRules_areLoadedBidirectionallyFromJson() {
        assertTrue(
            "swade_core:edge_command" in
                SwadeConflictRules.conflictingEdgeIdsForHindrance("swade_core:hindrance_mute_major")
        )
        assertTrue(
            "swade_core:hindrance_mute_major" in
                SwadeConflictRules.conflictingHindranceIdsForEdge("swade_core:edge_command")
        )
        assertTrue(
            "swade_core:hindrance_one_eye_major" in
                SwadeConflictRules.conflictingHindranceIdsForHindrance("swade_core:hindrance_blind_major")
        )
        assertNotNull(
            SwadeConflictRules.hindranceConflictReason(
                "swade_core:hindrance_pacifist_major",
                SwadeCharacter(hindrances = listOf("swade_core:hindrance_bloodthirsty_major"))
            )
        )
        // One Eye + Bad Eyes stays allowed
        assertNull(
            SwadeConflictRules.hindranceConflictReason(
                "swade_core:hindrance_bad_eyes_minor",
                SwadeCharacter(hindrances = listOf("swade_core:hindrance_one_eye_major"))
            )
        )
    }

    @Test
    fun shortStrideAncestries_exposeRunningDieModifierInJson() {
        for (id in listOf("swade_core:race_avion", "swade_core:race_gnome", "swade_core:race_halfling")) {
            assertEquals(-1, SwadeCatalog.ancestryById(id).runningDieModifier)
        }
    }
}
