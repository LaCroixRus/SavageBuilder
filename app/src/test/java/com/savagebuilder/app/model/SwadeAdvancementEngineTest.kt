package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwadeAdvancementEngineTest {

    private fun baseHero(
        ancestryId: String = "swade_core:race_human",
        hindrances: List<String> = emptyList(),
        edgeIds: List<String> = emptyList()
    ): SwadeCharacter = SwadeCharacter(
        name = "Test Hero",
        ancestryId = ancestryId,
        rank = "novice",
        advances = 0L,
        agilityDie = 8L,
        smartsDie = 6L,
        spiritDie = 6L,
        strengthDie = 6L,
        vigorDie = 6L,
        skills = mapOf(
            "swade_core:skill_athletics" to 6L,
            "swade_core:skill_common_knowledge" to 4L,
            "swade_core:skill_notice" to 6L,
            "swade_core:skill_persuasion" to 4L,
            "swade_core:skill_stealth" to 4L,
            "swade_core:skill_fighting" to 8L
        ),
        hindrances = hindrances,
        edgeIds = edgeIds,
        isFinalized = true
    )

    @Test
    fun `4th advance immediately promotes hero to Seasoned before reward evaluation`() {
        var hero = baseHero()
        repeat(3) {
            hero = SwadeAdvancementEngine.deferNextAdvance(hero, AppLanguage.EN).first
        }
        assertEquals(3L, hero.advances)
        assertEquals("novice", hero.rank)

        // Check a Seasoned Edge (e.g. Level Headed: Seasoned, Smarts d8) with smartsDie = 8
        hero = hero.copy(smartsDie = 8L)
        val seasonedEdge = SwadeCatalog.edgeById("swade_core:edge_level_headed")!!

        // At step 3 (Novice) -> Seasoned edge is ineligible
        val (okAt3, _) = SwadeAdvancementEngine.edgeEligibility(hero, 3, seasonedEdge, AppLanguage.EN)
        assertFalse(okAt3)

        // At step 4 (Seasoned threshold) -> eligible right away and updates character rank
        val (okAt4, reason4) = SwadeAdvancementEngine.edgeEligibility(hero, 4, seasonedEdge, AppLanguage.EN)
        assertTrue("Expected Level Headed eligible at step 4, got: $reason4", okAt4)

        val result = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            targetStepIndex = 4,
            action = AdvanceRewardAction.TakeEdge(seasonedEdge.id),
            lang = AppLanguage.EN
        ).getOrThrow().first

        assertEquals(4L, result.advances)
        assertEquals("seasoned", result.rank)
        assertTrue(seasonedEdge.id in result.edgeIds)
    }

    @Test
    fun `attribute advance allowed once per Rank and every other advance at Legendary`() {
        var hero = baseHero()

        // Step 1: raise Strength d6 -> d8 (Novice)
        hero = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            targetStepIndex = 1,
            action = AdvanceRewardAction.RaiseAttribute(SwadeAttribute.STRENGTH),
            lang = AppLanguage.EN
        ).getOrThrow().first
        assertEquals(8L, hero.strengthDie)

        // Step 2 (still Novice): second attribute increase blocked
        val (okStep2, _) = SwadeAdvancementEngine.attributeEligibility(hero, 2, SwadeAttribute.VIGOR, AppLanguage.EN)
        assertFalse(okStep2)

        // Defer steps 2 and 3, then step 4 enters Seasoned -> Attribute allowed again!
        hero = SwadeAdvancementEngine.deferNextAdvance(hero).first
        hero = SwadeAdvancementEngine.deferNextAdvance(hero).first
        val (okStep4, _) = SwadeAdvancementEngine.attributeEligibility(hero, 4, SwadeAttribute.VIGOR, AppLanguage.EN)
        assertTrue(okStep4)
        hero = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            targetStepIndex = 4,
            action = AdvanceRewardAction.RaiseAttribute(SwadeAttribute.VIGOR),
            lang = AppLanguage.EN
        ).getOrThrow().first
        assertEquals(8L, hero.vigorDie)

        // Defer advances up to step 15 (end of Heroic)
        while (hero.advanceHistory.size < 15) {
            hero = SwadeAdvancementEngine.deferNextAdvance(hero).first
        }

        // Step 16 (Legendary): Attribute allowed
        val (okStep16, _) = SwadeAdvancementEngine.attributeEligibility(hero, 16, SwadeAttribute.SPIRIT, AppLanguage.EN)
        assertTrue(okStep16)
        hero = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            targetStepIndex = 16,
            action = AdvanceRewardAction.RaiseAttribute(SwadeAttribute.SPIRIT),
            lang = AppLanguage.EN
        ).getOrThrow().first
        assertEquals(8L, hero.spiritDie)

        // Step 17 (Legendary adjacent to 16): blocked
        val (okStep17, _) = SwadeAdvancementEngine.attributeEligibility(hero, 17, SwadeAttribute.SMARTS, AppLanguage.EN)
        assertFalse(okStep17)

        // Defer step 17 -> Step 18 (Legendary every-other): allowed!
        hero = SwadeAdvancementEngine.deferNextAdvance(hero).first
        val (okStep18, _) = SwadeAdvancementEngine.attributeEligibility(hero, 18, SwadeAttribute.SMARTS, AppLanguage.EN)
        assertTrue(okStep18)
    }

    @Test
    fun `skill eligibility enforces linked attribute split, buys new skill at d4, and respects racial max`() {
        val hero = baseHero(ancestryId = "swade_core:race_elf") // Agility max d12+1 (13), Athletics skill max d12
        val fightingDef = SwadeCatalog.skillById("swade_core:skill_fighting")!! // d8 == Agility d8 -> high
        val athleticsDef = SwadeCatalog.skillById("swade_core:skill_athletics")!! // d6 < Agility d8 -> low
        val shootingDef = SwadeCatalog.skillById("swade_core:skill_shooting")!! // untrained (0) < Agility d8 -> low

        assertTrue(SwadeAdvancementEngine.highSkillEligibility(hero, fightingDef, AppLanguage.EN).first)
        assertFalse(SwadeAdvancementEngine.lowSkillEligibility(hero, fightingDef, AppLanguage.EN).first)

        assertFalse(SwadeAdvancementEngine.highSkillEligibility(hero, athleticsDef, AppLanguage.EN).first)
        assertTrue(SwadeAdvancementEngine.lowSkillEligibility(hero, athleticsDef, AppLanguage.EN).first)
        assertTrue(SwadeAdvancementEngine.lowSkillEligibility(hero, shootingDef, AppLanguage.EN).first)

        // Raise Athletics (d6 -> d8) and Shooting (untrained -> d4)
        val updated = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            targetStepIndex = 1,
            action = AdvanceRewardAction.RaiseTwoLowSkills(athleticsDef.id, shootingDef.id),
            lang = AppLanguage.EN
        ).getOrThrow().first

        assertEquals(8, updated.skillDie(athleticsDef.id))
        assertEquals(4, updated.skillDie(shootingDef.id))

        // Rollback removes Shooting completely back to 0 and restores Athletics to d6
        val reverted = SwadeAdvancementEngine.revertLatestAdvance(updated, AppLanguage.EN).getOrThrow().first
        assertEquals(6, reverted.skillDie(athleticsDef.id))
        assertFalse(shootingDef.id in reverted.skills)

        // Racial max d12 on Fighting blocks further high-skill raise
        val maxedHero = hero.copy(skills = hero.skills + (fightingDef.id to 12L))
        assertFalse(SwadeAdvancementEngine.highSkillEligibility(maxedHero, fightingDef, AppLanguage.EN).first)
    }

    @Test
    fun `repeatable New Powers and 1-per-Rank Power Points stack correctly`() {
        var hero = baseHero(edgeIds = listOf("swade_core:edge_arcane_background_magic"))
            .copy(smartsDie = 8L, spiritDie = 8L, skills = baseHero().skills + ("swade_core:skill_spellcasting" to 8L))

        val newPowersEdge = SwadeCatalog.edgeById("swade_core:edge_new_powers")!!
        val ppEdge = SwadeCatalog.edgeById("swade_core:edge_power_points")!!

        // Take New Powers twice at Novice
        hero = SwadeAdvancementEngine.applyAdvanceReward(hero, 1, AdvanceRewardAction.TakeEdge(newPowersEdge.id)).getOrThrow().first
        hero = SwadeAdvancementEngine.applyAdvanceReward(hero, 2, AdvanceRewardAction.TakeEdge(newPowersEdge.id)).getOrThrow().first
        assertEquals(2, hero.edgeIds.count { it == newPowersEdge.id })

        // Take Power Points at step 3 (Novice) -> allowed, PP becomes 10 + 5 = 15
        hero = SwadeAdvancementEngine.applyAdvanceReward(hero, 3, AdvanceRewardAction.TakeEdge(ppEdge.id)).getOrThrow().first
        assertEquals(15, SwadeCalculator.calculateDerivedStats(hero).maxPowerPoints)

        // Defer step 3? Already 3. Step 4 (Seasoned) -> Power Points allowed again -> PP becomes 20!
        hero = SwadeAdvancementEngine.applyAdvanceReward(hero, 4, AdvanceRewardAction.TakeEdge(ppEdge.id)).getOrThrow().first
        assertEquals(20, SwadeCalculator.calculateDerivedStats(hero).maxPowerPoints)

        // Step 5 (Seasoned) -> second Power Points in Seasoned is blocked
        assertFalse(SwadeAdvancementEngine.edgeEligibility(hero, 5, ppEdge, AppLanguage.EN).first)
    }

    @Test
    fun `taking Arcane Background unlocks skill at d4 and rollback cleans up edge and d4 skill`() {
        val hero = baseHero()
        val withAb = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            targetStepIndex = 1,
            action = AdvanceRewardAction.TakeEdge("swade_core:edge_arcane_background_psionics"),
            lang = AppLanguage.EN
        ).getOrThrow().first

        assertTrue("swade_core:edge_arcane_background_psionics" in withAb.edgeIds)
        assertEquals(4, withAb.skillDie("swade_core:skill_psionics"))

        val reverted = SwadeAdvancementEngine.revertLatestAdvance(withAb, AppLanguage.EN).getOrThrow().first
        assertFalse("swade_core:edge_arcane_background_psionics" in reverted.edgeIds)
        assertFalse("swade_core:skill_psionics" in reverted.skills)
    }

    @Test
    fun `hindrance removal, major reduction, 2-advance paired removal, and rollback work`() {
        var hero = baseHero(
            hindrances = listOf(
                "swade_core:hindrance_loyal_minor",
                "swade_core:hindrance_code_of_honor_major",
                "swade_core:hindrance_blind_major"
            )
        )

        // 1. Remove Minor Hindrance
        hero = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            1,
            AdvanceRewardAction.RemoveMinorHindrance("swade_core:hindrance_loyal_minor")
        ).getOrThrow().first
        assertFalse("swade_core:hindrance_loyal_minor" in hero.hindrances)

        // 2. Reduce Major (Code of Honor has no minor? Wait let's test Bad Eyes or Pacifist/Arrogant)
        val majorWithMinor = SwadeCatalog.hindrances.first { def ->
            def.level == HindranceSeverity.MAJOR && SwadeAdvancementEngine.minorVersionForMajor(def) != null
        }
        val expectedMinor = SwadeAdvancementEngine.minorVersionForMajor(majorWithMinor)!!
        hero = hero.copy(hindrances = hero.hindrances + majorWithMinor.id)
        hero = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            2,
            AdvanceRewardAction.ReduceMajorHindrance(majorWithMinor.id)
        ).getOrThrow().first
        assertFalse(majorWithMinor.id in hero.hindrances)
        assertTrue(expectedMinor.id in hero.hindrances)

        // 3. Defer #3 and #4 -> Spend 2 deferred advances to remove Blind Major
        hero = SwadeAdvancementEngine.deferNextAdvance(hero).first
        hero = SwadeAdvancementEngine.deferNextAdvance(hero).first
        hero = SwadeAdvancementEngine.applyAdvanceReward(
            hero,
            targetStepIndex = 4,
            action = AdvanceRewardAction.RemoveMajorHindrancePair("swade_core:hindrance_blind_major", partnerStepIndex = 3)
        ).getOrThrow().first
        assertFalse("swade_core:hindrance_blind_major" in hero.hindrances)
        assertEquals(4, hero.advanceHistory.size)
        assertEquals(AdvanceSlotStatus.COMPLETED, hero.advanceHistory[2].status)
        assertEquals(AdvanceSlotStatus.COMPLETED, hero.advanceHistory[3].status)
        assertEquals(4L, hero.advances)
        assertEquals("seasoned", hero.rank)

        // Revert step #4 -> restores Blind Major, removes #4, and turns #3 back to DEFERRED
        val reverted = SwadeAdvancementEngine.revertLatestAdvance(hero).getOrThrow().first
        assertTrue("swade_core:hindrance_blind_major" in reverted.hindrances)
        assertEquals(3, reverted.advanceHistory.size)
        assertEquals(AdvanceSlotStatus.DEFERRED, reverted.advanceHistory.last().status)
        assertEquals("novice", reverted.rank)
    }
}
