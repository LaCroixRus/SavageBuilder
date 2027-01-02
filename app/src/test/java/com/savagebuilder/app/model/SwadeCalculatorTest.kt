package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

class SwadeCalculatorTest {

    @Before
    fun setUp() {
        LocalizationCatalog.ensureBuiltinRuAvailable()
    }

    @Test
    fun catalog_containsAllItemsFromJsonSources() {
        assertEquals(10, SwadeCatalog.ancestries.size)
        assertEquals(48, SwadeCatalog.abilities.size)
        assertEquals(32, SwadeCatalog.skills.size)
        assertEquals(80, SwadeCatalog.hindrances.size)
        assertEquals(138, SwadeCatalog.edges.size)
        assertEquals(189, SwadeCatalog.gear.size)
        assertEquals(SwadeCatalog.gear.size, SwadeCatalog.gear.map { it.id }.toSet().size)
        GearCategory.entries.forEach { cat ->
            assertTrue("Category $cat should not be empty", SwadeCatalog.gear.any { it.category == cat })
        }
    }

    @Test
    fun elfAndAvion_racialStartsAndMaxCapsWork() {
        val elf = SwadeCharacter(
            name = "Элара",
            ancestryId = "swade_core:race_elf",
            agilityDie = 6L,
            vigorDie = 6L
        )
        // Agility d6 is free for Elf; Vigor d6 costs 1 point
        assertEquals(1, SwadeCalculator.calculateAttributeSpent(elf))
        assertEquals(13, SwadeCalculator.maxAttributeDie(elf, SwadeAttribute.AGILITY))

        val avion = SwadeCharacter(
            name = "Крылатый",
            ancestryId = "swade_core:race_avion",
            smartsDie = 6L,
            vigorDie = 6L,
            skills = mapOf("swade_core:skill_notice" to 13L)
        )
        // Notice starts at d6 free -> steps d8(2) + d10(2) + d12(2) + d12+1(2) = 8 points
        assertEquals(13, SwadeCalculator.maxSkillDie(avion.ancestryId, "swade_core:skill_notice"))
        assertEquals(8, SwadeCalculator.calculateSkillSpent(avion))
        val avionDerived = SwadeCalculator.calculateDerivedStats(avion)
        // Pace = 6 - 1 = 5; Toughness = 2 + 3 - 1 = 4
        assertEquals(5, avionDerived.pace)
        assertEquals(4, avionDerived.toughness)
    }

    @Test
    fun halfElf_heritageTogglesBonusEdgeVsAgilityStart() {
        val humanSide = SwadeCharacter(
            name = "Полукровка-1",
            ancestryId = "swade_core:race_half_elf",
            halfElfHeritage = "human"
        )
        val humanBudget = SwadeCalculator.calculateBudget(humanSide)
        assertEquals(1, humanBudget.edgeBudget)
        assertEquals(4, SwadeCalculator.minAttributeDie(humanSide, SwadeAttribute.AGILITY))

        val elvenSide = SwadeCharacter(
            name = "Полукровка-2",
            ancestryId = "swade_core:race_half_elf",
            halfElfHeritage = "elven",
            agilityDie = 6L
        )
        val elvenBudget = SwadeCalculator.calculateBudget(elvenSide)
        assertEquals(0, elvenBudget.edgeBudget)
        assertEquals(0, elvenBudget.attributeSpent)
        assertEquals(13, SwadeCalculator.maxAttributeDie(elvenSide, SwadeAttribute.AGILITY))
    }

    @Test
    fun skillCost_doublesAboveLinkedAttribute_andElderlyGrantsSmartsBonus() {
        val hero = SwadeCharacter(
            name = "Стрелок",
            ancestryId = "swade_core:race_human",
            agilityDie = 6L,
            smartsDie = 8L,
            hindrances = listOf("swade_core:hindrance_elderly_major"),
            skills = mapOf(
                "swade_core:skill_shooting" to 8L, // d4(1)+d6(1)+d8(2) = 4
                "swade_core:skill_occult" to 8L, // Smarts-linked: d4(1)+d6(1)+d8(1) = 3 covered by Elderly +5
                "swade_core:skill_academics" to 6L // Smarts-linked: d4(1)+d6(1) = 2 covered by Elderly +5
            )
        )
        val budget = SwadeCalculator.calculateBudget(hero)
        assertEquals(5, budget.smartsSkillBonusBudget)
        assertEquals(5, budget.smartsSkillBonusUsed)
        assertEquals(4, budget.skillSpent)
    }

    @Test
    fun derivedStats_includeArmorShieldEdgesAndWeirdScienceFreeArtificer() {
        val knight = SwadeCharacter(
            name = "Роланд",
            ancestryId = "swade_core:race_human",
            rank = "seasoned",
            advances = 4L,
            vigorDie = 8L,
            skills = mapOf("swade_core:skill_fighting" to 8L),
            edgeIds = listOf(
                "swade_core:edge_brawny",
                "swade_core:edge_block",
                "swade_core:edge_luck",
                "swade_core:edge_arcane_background_weird_science"
            ),
            gearIds = listOf(
                "swade_core:gear_chain_mail",
                "swade_core:gear_medium_shield",
                "swade_core:gear_rapier"
            )
        )
        val effectiveEdges = SwadeCalculator.effectiveEdgeIds(knight)
        assertTrue("swade_core:edge_artificer" in effectiveEdges)

        val derived = SwadeCalculator.calculateDerivedStats(knight)
        // Parry = 2 + 8/2 + 1 (block) + 2 (medium_shield) + 1 (rapier) = 10
        assertEquals(10, derived.parry)
        // Toughness = 2 + 8/2 + 1 (brawny) + 3 (chain_mail armor) = 10, armor 3
        assertEquals(10, derived.toughness)
        assertEquals(3, derived.armor)
        // Bennies = 3 + 1 (luck) = 4
        assertEquals(4, derived.maxBennies)
        // Weird Science starts with 15 PP
        assertEquals(15, derived.maxPowerPoints)
    }

    @Test
    fun edgePrerequisites_handleOrReqAndSlowExclusion() {
        val novice = SwadeCharacter(
            name = "Новичок",
            rank = "novice",
            agilityDie = 6L,
            skills = mapOf("swade_core:skill_fighting" to 8L)
        )
        val blockEdge = SwadeCatalog.edgeById("swade_core:edge_block")!!
        val (okNovice, _) = SwadeCalculator.checkEdgePrerequisites(blockEdge, novice)
        assertFalse(okNovice) // Block requires Seasoned in SWADE Core

        val seasoned = novice.copy(rank = "seasoned", advances = 4L)
        val (okSeasoned, _) = SwadeCalculator.checkEdgePrerequisites(blockEdge, seasoned)
        assertTrue(okSeasoned)

        val powerPointsEdge = SwadeCatalog.edgeById("swade_core:edge_power_points")!!
        assertFalse(SwadeCalculator.checkEdgePrerequisites(powerPointsEdge, novice).first)
        val mage = novice.copy(edgeIds = listOf("swade_core:edge_arcane_background_magic"))
        assertTrue(SwadeCalculator.checkEdgePrerequisites(powerPointsEdge, mage).first)

        val slowHero = novice.copy(hindrances = listOf("swade_core:hindrance_slow_minor"))
        val fleetEdge = SwadeCatalog.edgeById("swade_core:edge_fleet_footed")!!
        assertFalse(SwadeCalculator.checkEdgePrerequisites(fleetEdge, slowHero).first)
    }

    @Test
    fun diceRoller_handlesD12Plus1() {
        val roll = SwadeDiceRoller.rollTrait("Внимание", 13, modifier = 0, random = Random(42))
        assertEquals(13, roll.traitDieSides)
        assertEquals(1, roll.modifier)
        assertTrue(roll.traitRolls.isNotEmpty())
        assertTrue(roll.finalResult >= 2)
    }

    @Test
    fun hindranceBudget_tracksEarnedAndRawPoints() {
        val base = SwadeCharacter(name = "Тест")
        val b0 = SwadeCalculator.calculateBudget(base)
        assertEquals(0, b0.hindranceEarned)
        assertEquals(0, b0.hindranceRawEarned)

        val oneMinor = base.copy(hindrances = listOf("swade_core:hindrance_stubborn_minor"))
        val b1 = SwadeCalculator.calculateBudget(oneMinor)
        assertEquals(1, b1.hindranceEarned)
        assertEquals(1, b1.hindranceRawEarned)
        assertEquals(1, b1.hindranceCount)

        val overCap = base.copy(
            hindrances = listOf(
                "swade_core:hindrance_code_of_honor_major",
                "swade_core:hindrance_heroic_major",
                "swade_core:hindrance_loyal_minor"
            )
        )
        val b5 = SwadeCalculator.calculateBudget(overCap)
        assertEquals(4, b5.hindranceEarned)
        assertEquals(5, b5.hindranceRawEarned)
        assertEquals(3, b5.hindranceCount)
    }

    @Test
    fun twoMajorHindrances_autoAllocateToEdges_whenSelectingEligibleEdges() {
        val elfWithTwoMajors = SwadeCharacter(
            name = "Элронд",
            ancestryId = "swade_core:race_elf",
            hindrances = listOf(
                "swade_core:hindrance_code_of_honor_major",
                "swade_core:hindrance_heroic_major"
            )
        )
        // Free hindrance points (4) automatically count toward edgeBudget (4 / 2 = 2)
        val initialBudget = SwadeCalculator.calculateBudget(elfWithTwoMajors)
        assertEquals(4, initialBudget.hindranceEarned)
        assertEquals(0, initialBudget.hindranceAllocated)
        assertEquals(2, initialBudget.edgeBudget)

        // Allocating 2 pts to Attribute shrinks remaining edgeBudget to 1
        val attrAllocatedBudget = SwadeCalculator.calculateBudget(
            elfWithTwoMajors.copy(hindrancePtsAttr = 2L)
        )
        assertEquals(1, attrAllocatedBudget.edgeBudget)
        assertEquals(2, attrAllocatedBudget.hindranceAllocated)

        val alertness = SwadeCatalog.edgeById("swade_core:edge_alertness")!!
        val luck = SwadeCatalog.edgeById("swade_core:edge_luck")!!
        val aristocrat = SwadeCatalog.edgeById("swade_core:edge_aristocrat")!!

        val (afterFirst, msg1) = SwadeCalculator.toggleEdgeSelection(elfWithTwoMajors, alertness)
        assertEquals(null, msg1)
        val budget1 = SwadeCalculator.calculateBudget(afterFirst)
        assertEquals(2, budget1.edgeBudget)
        assertEquals(1, budget1.edgeSpent)
        assertEquals(2, budget1.hindranceAllocated)

        val (afterSecond, msg2) = SwadeCalculator.toggleEdgeSelection(afterFirst, luck)
        assertEquals(null, msg2)
        assertEquals(4L, afterSecond.bennies)

        val badLuckChar = SwadeCharacter(
            name = "Неудачник",
            hindrances = listOf("swade_core:hindrance_bad_luck_major")
        )
        val (luckAllowed, luckReason) = SwadeCalculator.checkEdgePrerequisites(luck, badLuckChar, AppLanguage.RU)
        assertFalse(luckAllowed)
        assertTrue(luckReason?.contains("Невезение") == true)
        assertEquals(2, SwadeCalculator.calculateDerivedStats(badLuckChar).maxBennies)
        val budget2 = SwadeCalculator.calculateBudget(afterSecond)
        assertEquals(2, budget2.edgeBudget)
        assertEquals(2, budget2.edgeSpent)
        assertEquals(4, budget2.hindranceAllocated)

        // Third edge exceeds limit and emits informative message
        val (afterThird, msg3) = SwadeCalculator.toggleEdgeSelection(afterSecond, aristocrat, AppLanguage.RU)
        assertTrue(msg3 != null && msg3.contains("сверх лимита"))
        assertEquals(3, SwadeCalculator.calculateBudget(afterThird).edgeSpent)

        // Verify BuilderStep order: HINDRANCES (2) -> SKILLS (3) -> EDGES (4) -> GEAR (5) -> SHEET (6)
        assertEquals(7, com.savagebuilder.app.viewmodel.BuilderStep.entries.size)
        assertEquals("Раса", com.savagebuilder.app.viewmodel.BuilderStep.CONCEPT_ANCESTRY.titleRu)
        assertEquals("Хар-ки", com.savagebuilder.app.viewmodel.BuilderStep.ATTRIBUTES.titleRu)
        assertEquals("Изъяны", com.savagebuilder.app.viewmodel.BuilderStep.HINDRANCES.titleRu)
        assertEquals("Навыки", com.savagebuilder.app.viewmodel.BuilderStep.SKILLS.titleRu)
        assertEquals("Черты", com.savagebuilder.app.viewmodel.BuilderStep.EDGES.titleRu)
        assertEquals("Снаряжение", com.savagebuilder.app.viewmodel.BuilderStep.GEAR.titleRu)
        assertEquals("Создание", com.savagebuilder.app.viewmodel.BuilderStep.SHEET.titleRu)
        assertTrue(com.savagebuilder.app.viewmodel.BuilderStep.HINDRANCES.ordinal < com.savagebuilder.app.viewmodel.BuilderStep.SKILLS.ordinal)
        assertTrue(com.savagebuilder.app.viewmodel.BuilderStep.SKILLS.ordinal < com.savagebuilder.app.viewmodel.BuilderStep.EDGES.ordinal)
        assertTrue(com.savagebuilder.app.viewmodel.BuilderStep.EDGES.ordinal < com.savagebuilder.app.viewmodel.BuilderStep.GEAR.ordinal)
        assertEquals(6, com.savagebuilder.app.viewmodel.BuilderStep.SHEET.ordinal)
    }

    @Test
    fun diceRoller_tracksExplosionDepthAndRaiseDieSeparately() {
        // Seed until we observe an exploding trait roll
        var explodingRoll: DiceRollResult? = null
        for (seed in 1..200) {
            val candidate = SwadeDiceRoller.rollTrait("Стрельба", 4, random = Random(seed))
            if (candidate.traitRolls.size > 1 || candidate.wildRolls.size > 1) {
                explodingRoll = candidate
                break
            }
        }
        val roll = explodingRoll!!
        assertTrue(roll.visualDice.any { it.explosionDepth == 0 && !it.isExplodedExtra })
        assertTrue(roll.visualDice.any { it.explosionDepth >= 1 && it.isExplodedExtra })

        // Damage roll with raise marks raise d6 as isRaiseDie=true and base explosionDepth=0
        val dmg = SwadeDiceRoller.rollWeaponDamage(
            weaponName = "Кинжал",
            damageSpec = "Сил+d4",
            strengthDieSides = 6,
            random = Random(7),
            withRaise = true
        )
        val firstRaiseDie = dmg.visualDice.first { it.isRaiseDie && it.explosionDepth == 0 }
        assertFalse(firstRaiseDie.isExplodedExtra)
    }

    @Test
    fun arcaneBackground_grantsFreeD4Skill_andTogglingRemovesFreeStart() {
        val base = SwadeCharacter(name = "Псионик", smartsDie = 6L, spiritDie = 6L)
        val psionicsEdge = SwadeCatalog.edgeById("swade_core:edge_arcane_background_psionics")!!

        val (withPsionics, msg) = SwadeCalculator.toggleEdgeSelection(base, psionicsEdge)
        assertEquals(null, msg)
        assertEquals(4, withPsionics.skillDie("swade_core:skill_psionics"))
        assertEquals(0, SwadeCalculator.calculateSkillSpent(withPsionics))
        assertEquals(4, SwadeCalculator.minSkillDie(withPsionics, "swade_core:skill_psionics", false))

        // Raising Psionics d4 -> d6 with Smarts d6 costs 1 skill point (not 2)
        val raised = withPsionics.copy(
            skills = withPsionics.skills + ("swade_core:skill_psionics" to 6L)
        )
        assertEquals(1, SwadeCalculator.calculateSkillSpent(raised))

        // Toggling off resets the free d4
        val (removed, _) = SwadeCalculator.toggleEdgeSelection(withPsionics, psionicsEdge)
        assertEquals(0, removed.skillDie("swade_core:skill_psionics"))
        assertEquals(0, SwadeCalculator.minSkillDie(removed, "swade_core:skill_psionics", false))
    }

    @Test
    fun encumbrance_penalizesPaceMin1_runningDieAndAgilityLinkedSkillsOnly() {
        // Strength d4 -> load limit = 10 kg.
        // Heavy plate corselet = 13 kg (> 10 kg) -> overloaded!
        val baseSlowHero = SwadeCharacter(
            name = "Перегруженный",
            strengthDie = 4L,
            agilityDie = 6L,
            smartsDie = 8L,
            hindrances = listOf("swade_core:hindrance_slow_major"), // pace -2 => base 4
            gearIds = listOf(
                "swade_core:gear_plate_corselet",
                "swade_core:gear_plate_corselet" // 26 kg total -> well over 10 kg load limit
            )
        )
        val budget = SwadeCalculator.calculateBudget(baseSlowHero)
        assertTrue(budget.isOverloaded)

        val derived = SwadeCalculator.calculateDerivedStats(baseSlowHero)
        assertTrue(derived.isOverloaded)
        // Base 6 - 2 (Slow Major) - 2 (Overloaded) = 2 (>= 1)
        assertEquals(2, derived.pace)
        assertEquals(-2, derived.runningModifier)
        assertEquals(-2, derived.agilityRollModifier)
        // Agility-linked skills receive -2; Slow Major also gives -2 to Athletics -> -4 total
        assertEquals(-2, derived.skillModifiers["swade_core:skill_fighting"])
        assertEquals(-2, derived.skillModifiers["swade_core:skill_shooting"])
        assertEquals(-2, derived.skillModifiers["swade_core:skill_stealth"])
        assertEquals(-4, derived.skillModifiers["swade_core:skill_athletics"])
        // Smarts/Spirit skills unaffected by encumbrance
        assertEquals(null, derived.skillModifiers["swade_core:skill_notice"])
        assertEquals(null, derived.skillModifiers["swade_core:skill_persuasion"])

        // Running roll applies runningModifier (-2), with running die contribution clamped >= 1
        val runRoll = SwadeDiceRoller.rollRunning(
            pace = derived.pace,
            runningDieSides = derived.runningDieSides,
            runningModifier = derived.runningModifier,
            random = Random(123)
        )
        val rolled = runRoll.traitRolls.first()
        val expectedContribution = (rolled - 2).coerceAtLeast(1)
        assertEquals(derived.pace + expectedContribution, runRoll.finalResult)
        assertEquals(-2, runRoll.modifier)

        // Verify Pace clamps at minimum 1 even with multiple negative modifiers + overload
        val tinyPaceHero = baseSlowHero.copy(ancestryId = "swade_core:race_avion") // additional -1 Pace -> 6-1-2-2=1
        assertEquals(1, SwadeCalculator.calculateDerivedStats(tinyPaceHero).pace)
    }

    @Test
    fun nonTorsoArmorAndHorseBarding_doNotIncreaseCharacterTorsoToughness() {
        val draftOnlyHeadLegsBarding = SwadeCharacter(
            name = "Всадник",
            vigorDie = 6L, // base toughness = 2 + 3 = 5
            gearIds = listOf(
                "swade_core:gear_plate_barding",
                "swade_core:gear_heavy_helm",
                "swade_core:gear_chain_leggings"
            )
        )
        val draftDerived = SwadeCalculator.calculateDerivedStats(draftOnlyHeadLegsBarding)
        assertEquals(0, draftDerived.armor)
        assertEquals(5, draftDerived.toughness)

        val finalized = InventoryContainers.ensureFinishedState(draftOnlyHeadLegsBarding)
        val finalizedDerived = SwadeCalculator.calculateDerivedStats(finalized)
        assertEquals(0, finalizedDerived.armor)
        assertEquals(5, finalizedDerived.toughness)

        // Adding torso armor updates armor & toughness properly
        val withLeather = finalized.copy(
            inventoryItems = finalized.inventoryItems + InventoryEntry(
                uid = "torso_leather",
                catalogGearId = "swade_core:gear_leather_armor",
                category = GearCategory.ARMOR,
                armorBonus = 2,
                containerId = InventoryContainers.WORN_ID
            )
        )
        val torsoDerived = SwadeCalculator.calculateDerivedStats(withLeather)
        assertEquals(2, torsoDerived.armor)
        assertEquals(7, torsoDerived.toughness)

        // Custom armor item with catalogGearId == null still counts
        val withCustomArmor = finalized.copy(
            inventoryItems = finalized.inventoryItems + InventoryEntry(
                uid = "custom_armor",
                catalogGearId = null,
                customName = "Мифриловая кольчуга",
                category = GearCategory.ARMOR,
                armorBonus = 3,
                containerId = InventoryContainers.WORN_ID
            )
        )
        assertEquals(3, SwadeCalculator.calculateDerivedStats(withCustomArmor).armor)
    }

    @Test
    fun woundPenalty_capsAtMinus3_andAppliesNervesOfSteelAndArtificialReductions() {
        val toughHero = SwadeCharacter(
            name = "Живучий",
            vigorDie = 8L,
            edgeIds = listOf("swade_core:edge_tougher_than_nails"),
            wounds = 4L
        )
        assertEquals(5, SwadeCalculator.calculateDerivedStats(toughHero).maxWounds)
        assertEquals(-3, SwadeCalculator.woundPenalty(toughHero))

        val nerves = SwadeCharacter(
            name = "Стойкий",
            edgeIds = listOf("swade_core:edge_nerves_of_steel"),
            wounds = 2L
        )
        assertEquals(-1, SwadeCalculator.woundPenalty(nerves))

        val improvedNerves = SwadeCharacter(
            name = "Железные нервы",
            edgeIds = listOf("swade_core:edge_nerves_of_steel", "swade_core:edge_improved_nerves_of_steel"),
            wounds = 2L
        )
        assertEquals(0, SwadeCalculator.woundPenalty(improvedNerves))
        assertEquals(-2, SwadeCalculator.woundPenalty(improvedNerves.copy(wounds = 4L)))

        val android = SwadeCharacter(
            name = "Андроид",
            ancestryId = "swade_core:race_android",
            wounds = 1L
        )
        assertEquals(0, SwadeCalculator.woundPenalty(android))
        assertEquals(-2, SwadeCalculator.woundPenalty(android.copy(wounds = 3L)))

        val androidWithNerves = android.copy(
            edgeIds = listOf("swade_core:edge_nerves_of_steel"),
            wounds = 3L
        )
        assertEquals(-1, SwadeCalculator.woundPenalty(androidWithNerves))
    }

    @Test
    fun blindHindrance_grantsBonusEdge_respectsFourPointCap_andDoesNotStackDouble() {
        // Elf has bonusEdges = 0: 2 free hindrance points (1 Edge) + Blind bonus Edge (+1 Edge) = 2
        val blindElf = SwadeCharacter(
            name = "Слепой эльф",
            ancestryId = "swade_core:race_elf",
            hindrances = listOf("swade_core:hindrance_blind_major")
        )
        val be = SwadeCalculator.calculateBudget(blindElf)
        assertEquals(2, be.hindranceEarned)
        assertEquals(2, be.edgeBudget)

        // Human has bonusEdges = 1: 1 racial + 1 Blind + 1 from 2 free hindrance pts = 3
        val blindHuman = SwadeCharacter(
            name = "Слепой человек",
            ancestryId = "swade_core:race_human",
            hindrances = listOf("swade_core:hindrance_blind_major")
        )
        val b1 = SwadeCalculator.calculateBudget(blindHuman)
        assertEquals(2, b1.hindranceEarned)
        assertEquals(3, b1.edgeBudget)

        // Spending 2 hindrance pts on Skills leaves 1 racial + 1 Blind = 2 Edges
        val b2 = SwadeCalculator.calculateBudget(blindHuman.copy(hindrancePtsSkill = 2L))
        assertEquals(2, b2.edgeBudget)

        // Blind + Code of Honor + Loyal Minor -> raw 5, capped at 4 hindrance pts -> 1 Human + 2 from pts + 1 Blind = 4
        val overCapWithBlind = SwadeCharacter(
            name = "Сорвиголова",
            ancestryId = "swade_core:race_human",
            hindrances = listOf(
                "swade_core:hindrance_blind_major",
                "swade_core:hindrance_code_of_honor_major",
                "swade_core:hindrance_loyal_minor"
            )
        )
        val b3 = SwadeCalculator.calculateBudget(overCapWithBlind)
        assertEquals(5, b3.hindranceRawEarned)
        assertEquals(4, b3.hindranceEarned)
        assertEquals(4, b3.edgeBudget)
    }

    @Test
    fun conflictRules_enforceAll11SymmetricGroups_allowOneEyeWithBadEyes_andCleanUpForAncestry() {
        // 1. Blind vs Bad Eyes (minor/major) and One Eye (symmetric); One Eye + Bad Eyes allowed
        val blindChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_blind_major"))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_bad_eyes_minor", blindChar) != null)
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_bad_eyes_major", blindChar) != null)
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_one_eye_major", blindChar) != null)

        val oneEyeChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_one_eye_major"))
        assertEquals(null, SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_bad_eyes_minor", oneEyeChar))
        assertEquals(null, SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_bad_eyes_major", oneEyeChar))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_blind_major", oneEyeChar) != null)

        // 2. Elderly <-> Young
        val elderlyChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_elderly_major"))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_young_minor", elderlyChar) != null)
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_young_major", elderlyChar) != null)
        val youngChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_young_minor"))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_elderly_major", youngChar) != null)

        // 3. Small <-> Obese
        val smallChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_small_minor"))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_obese_minor", smallChar) != null)
        val obeseChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_obese_minor"))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_small_minor", obeseChar) != null)

        // 4. Bloodthirsty <-> Pacifist (minor/major)
        val bloodChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_bloodthirsty_major"))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_pacifist_minor", bloodChar) != null)
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_pacifist_major", bloodChar) != null)
        val pacifistChar = SwadeCharacter(hindrances = listOf("swade_core:hindrance_pacifist_minor"))
        assertTrue(SwadeConflictRules.hindranceConflictReason("swade_core:hindrance_bloodthirsty_major", pacifistChar) != null)

        // 5-11. Hindrance <-> Edge symmetric conflicts
        val hindranceEdgePairs = listOf(
            "swade_core:hindrance_ugly_minor" to "swade_core:edge_attractive",
            "swade_core:hindrance_ugly_major" to "swade_core:edge_very_attractive",
            "swade_core:hindrance_slow_minor" to "swade_core:edge_fleet_footed",
            "swade_core:hindrance_slow_major" to "swade_core:edge_fleet_footed",
            "swade_core:hindrance_bad_luck_major" to "swade_core:edge_luck",
            "swade_core:hindrance_yellow_major" to "swade_core:edge_brave",
            "swade_core:hindrance_poverty_minor" to "swade_core:edge_rich",
            "swade_core:hindrance_illiterate_minor" to "swade_core:edge_scholar",
            "swade_core:hindrance_mute_major" to "swade_core:edge_command"
        )
        hindranceEdgePairs.forEach { (hindId, edgeId) ->
            val withHind = SwadeCharacter(hindrances = listOf(hindId))
            assertTrue(
                "Expected hindrance $hindId to block edge $edgeId",
                SwadeConflictRules.edgeConflictReason(edgeId, withHind) != null
            )
            val edgeDef = SwadeCatalog.edgeById(edgeId)!!
            assertFalse(
                "Expected checkEdgePrerequisites to block $edgeId when $hindId is active",
                SwadeCalculator.checkEdgePrerequisites(edgeDef, withHind).first
            )
            val withEdge = SwadeCharacter(edgeIds = listOf(edgeId))
            assertTrue(
                "Expected edge $edgeId to block hindrance $hindId",
                SwadeConflictRules.hindranceConflictReason(hindId, withEdge) != null
            )
        }

        // Ancestry cleanup: selecting Android (which has innate Pacifist Major) removes Bloodthirsty Major
        val bloodyHuman = SwadeCharacter(
            ancestryId = "swade_core:race_human",
            hindrances = listOf("swade_core:hindrance_bloodthirsty_major")
        )
        val cleanup = SwadeConflictRules.cleanupConflictsForAncestry(
            bloodyHuman.copy(ancestryId = "swade_core:race_android")
        )
        assertFalse("swade_core:hindrance_bloodthirsty_major" in cleanup.character.hindrances)
        assertTrue(cleanup.messages.isNotEmpty())
    }

    @Test
    fun allTenAncestries_andInventoryPlacementAndDerivedEffects_matchSwadeFixes() {
        assertEquals(10, SwadeCatalog.ancestries.size)

        val halfling = SwadeCatalog.ancestryById("swade_core:race_halfling")
        val luckyAbility = halfling.abilities.first { it.abilityId == "swade_core:ability_grant_edge" }
        assertEquals("Удачливый", luckyAbility.nameRu)
        assertEquals("Lucky", luckyAbility.nameEn)
        assertEquals(-1, halfling.paceModifier)
        assertEquals(-1, halfling.toughnessModifier)
        assertEquals(6, halfling.attributeStarts[SwadeAttribute.SPIRIT])
        assertEquals(13, halfling.attributeMaxOverrides[SwadeAttribute.SPIRIT])

        val construct = SwadeCatalog.abilities.first { it.id == "swade_core:ability_artificial" }
        assertEquals("8 п.", construct.costPointsLabel)
        assertEquals("8 pts.", construct.costPointsLabelEn)

        val halfElfHeritage = SwadeCatalog.abilities.first { it.id == "swade_core:ability_heritage_half_elf" }
        assertFalse(halfElfHeritage.descriptionRu.contains("Agility"))
        assertTrue(halfElfHeritage.descriptionRu.contains("Ловкость d6"))

        // EN container placement keywords & Backpack EN recognition
        assertEquals(
            ContainerPlacement.WORN,
            InventoryContainer.inferDefaultPlacement("custom_1", "Belt Pouch")
        )
        assertEquals(
            ContainerPlacement.WORN,
            InventoryContainer.inferDefaultPlacement("custom_2", "Quiver")
        )
        assertEquals(
            ContainerPlacement.BACKPACK,
            InventoryContainer.inferDefaultPlacement("custom_3", "Saddlebags")
        )
        assertTrue(
            InventoryContainers.hasBackpack(
                listOf(InventoryEntry(customName = "Backpack", quantity = 1))
            )
        )

        // Single-pass edge effects loop in calculateDerivedStats
        val speedyFighter = SwadeCharacter(
            ancestryId = "swade_core:race_human",
            vigorDie = 6L,
            skills = mapOf("swade_core:skill_fighting" to 6L),
            edgeIds = listOf(
                "swade_core:edge_fleet_footed",
                "swade_core:edge_block",
                "swade_core:edge_brawny",
                "swade_core:edge_arcane_background_magic"
            )
        )
        val derived = SwadeCalculator.calculateDerivedStats(speedyFighter)
        assertEquals(8, derived.pace) // 6 + 2 Fleet-Footed
        assertEquals(8, derived.runningDieSides) // d8 Fleet-Footed
        assertEquals(6, derived.parry) // 2 + 6/2 + 1 Block
        assertEquals(6, derived.toughness) // 2 + 6/2 + 1 Brawny
        assertEquals(10, derived.maxPowerPoints) // Arcane Background Magic
    }
}
