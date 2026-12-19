package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

class RaceConstructorTest {

    @Before
    fun setUp() {
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
    }

    @After
    fun tearDown() {
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
    }

    @Test
    fun `SWADE budget engine computes balance, edge rank costs, skill costs, and innate power costs`() {
        // Balanced +2 build: Adaptable (+2) -> net 2, remaining 0
        val adaptableOnly = listOf(RaceAbilitySelection(templateId = "swade_core:ability_adaptable"))
        val balanced = SwadeRaceConstructorEngine.calculateBudget(adaptableOnly)
        assertTrue(balanced.isBalanced)
        assertEquals(2, balanced.positivePointsSpent)
        assertEquals(0, balanced.negativePointsGained)
        assertEquals(0, balanced.remaining)

        // Over-budget: +3 minus 0 -> remaining -1
        val over = SwadeRaceConstructorEngine.calculateBudget(
            listOf(RaceAbilitySelection(templateId = "swade_core:ability_multi_tasking"))
        )
        assertFalse(over.isBalanced)
        assertEquals(-1, over.remaining)

        // First Power = +2, Second Power = +1 -> total +3, minus Major Hindrance (-2) -> +1 (remaining +1)
        val p1 = RaceAbilitySelection(
            uid = "p1",
            templateId = "swade_core:ability_supernatural_power",
            targetId = "swade_core:power_bolt"
        )
        val p2 = RaceAbilitySelection(
            uid = "p2",
            templateId = "swade_core:ability_supernatural_power",
            targetId = "swade_core:power_burst"
        )
        val majorHindrance = RaceAbilitySelection(
            uid = "h1",
            templateId = "swade_core:ability_grant_hindrance",
            targetId = "swade_core:hindrance_bloodthirsty_major"
        )
        val magicSelections = listOf(p1, p2, majorHindrance)
        assertEquals(2, SwadeRaceConstructorEngine.computeSelectionCost(p1, magicSelections))
        assertEquals(1, SwadeRaceConstructorEngine.computeSelectionCost(p2, magicSelections))
        assertEquals(-2, SwadeRaceConstructorEngine.computeSelectionCost(majorHindrance, magicSelections))
        val magicBudget = SwadeRaceConstructorEngine.calculateBudget(magicSelections)
        assertEquals(3, magicBudget.positivePointsSpent)
        assertEquals(2, magicBudget.negativePointsGained)
        assertEquals(1, magicBudget.netCost)
        assertEquals(1, magicBudget.remaining)

        // Core skill Notice -> +1 pt
        val coreSkillGain = RaceAbilitySelection(
            templateId = "swade_core:ability_skill_bonus",
            targetId = "swade_core:skill_notice",
            tierKey = "skill_d6_max"
        )
        assertEquals(1, SwadeRaceConstructorEngine.computeSelectionCost(coreSkillGain, listOf(coreSkillGain)))

        // Non-core Fighting d4 (+1) vs d6 (+2)
        val fightingD4 = RaceAbilitySelection(
            templateId = "swade_core:ability_skill_bonus",
            targetId = "swade_core:skill_fighting",
            tierKey = "skill_d4"
        )
        val fightingD6 = fightingD4.copy(tierKey = "skill_d6_max")
        assertEquals(1, SwadeRaceConstructorEngine.computeSelectionCost(fightingD4, listOf(fightingD4)))
        assertEquals(2, SwadeRaceConstructorEngine.computeSelectionCost(fightingD6, listOf(fightingD6)))

        // Novice Edge = +2, Seasoned Edge = +3
        val noviceEdge = SwadeCatalog.edgeById("swade_core:edge_alertness")!!
        assertEquals(2, SwadeRaceConstructorEngine.edgePointCost(noviceEdge))
        val seasonedEdge = SwadeCatalog.catalogState.value.edges.first { edge ->
            edge.requirements.any { it is EdgeRequirement.RankReq && it.minRank == SwadeRank.SEASONED }
        }
        assertEquals(3, SwadeRaceConstructorEngine.edgePointCost(seasonedEdge))
    }

    @Test
    fun `limits and incompatibilities enforce Construct vs Doesnt Breathe and repeat caps`() {
        // Armor max 3
        val armorTpl = SwadeRaceConstructorCatalog.templateById("swade_core:ability_armor")!!
        val threeArmors = List(3) { RaceAbilitySelection(templateId = armorTpl.id) }
        val (can4thArmor, _) = SwadeRaceConstructorEngine.canAddSelection(threeArmors, armorTpl, lang = AppLanguage.EN)
        assertFalse(can4thArmor)

        // Bite max 1
        val biteTpl = SwadeRaceConstructorCatalog.templateById("swade_core:ability_bite")!!
        val oneBite = listOf(RaceAbilitySelection(templateId = biteTpl.id))
        val (can2ndBite, _) = SwadeRaceConstructorEngine.canAddSelection(oneBite, biteTpl, lang = AppLanguage.EN)
        assertFalse(can2ndBite)

        // Construct vs Doesn't Breathe incompatibility both directions
        val constructTpl = SwadeRaceConstructorCatalog.templateById("swade_core:ability_artificial")!!
        val noBreathTpl = SwadeRaceConstructorCatalog.templateById("swade_core:ability_no_breath")!!
        assertFalse(
            SwadeRaceConstructorEngine.canAddSelection(
                listOf(RaceAbilitySelection(templateId = constructTpl.id)),
                noBreathTpl,
                lang = AppLanguage.EN
            ).first
        )
        assertFalse(
            SwadeRaceConstructorEngine.canAddSelection(
                listOf(RaceAbilitySelection(templateId = noBreathTpl.id)),
                constructTpl,
                lang = AppLanguage.EN
            ).first
        )

        // Attribute Penalty max 1 per attribute, allows different attribute
        val attrPenTpl = SwadeRaceConstructorCatalog.templateById("swade_core:ability_attribute_penalty")!!
        val strPen = listOf(
            RaceAbilitySelection(
                templateId = attrPenTpl.id,
                targetId = SwadeAttribute.STRENGTH.id,
                tierKey = "attr_pen_1"
            )
        )
        assertFalse(
            SwadeRaceConstructorEngine.canAddSelection(
                strPen,
                attrPenTpl,
                targetId = SwadeAttribute.STRENGTH.id,
                lang = AppLanguage.EN
            ).first
        )
        assertTrue(
            SwadeRaceConstructorEngine.canAddSelection(
                strPen,
                attrPenTpl,
                targetId = SwadeAttribute.AGILITY.id,
                lang = AppLanguage.EN
            ).first
        )

        // Reduced Core Skill vs Skill conflict on same core skill
        val reducedCoreTpl = SwadeRaceConstructorCatalog.templateById("swade_core:ability_fewer_core_skills")!!
        val skillGainTpl = SwadeRaceConstructorCatalog.templateById("swade_core:ability_skill_bonus")!!
        val reducedStealth = listOf(
            RaceAbilitySelection(
                templateId = reducedCoreTpl.id,
                targetId = "swade_core:skill_stealth"
            )
        )
        assertFalse(
            SwadeRaceConstructorEngine.canAddSelection(
                reducedStealth,
                skillGainTpl,
                targetId = "swade_core:skill_stealth",
                lang = AppLanguage.EN
            ).first
        )
    }

    @Test
    fun `compiled race exports to portable JSON, preserves 3rd badge, and round-trips through decompile`() {
        val customAbility = CustomRaceAbilitySpec(
            customId = "thermal_sense",
            name = "Тепловидение",
            description = "Видит тепловые следы и +1 к Вниманию.",
            polarity = "positive",
            costMagnitude = 2,
            maxRepeats = 1,
            effects = listOf(
                StatEffect(key = "derived:pace", operator = "add", value = 1.0),
                StatEffect(key = "skill:swade_core:skill_notice", operator = "add", value = 1.0)
            )
        )
        val selections = listOf(
            RaceAbilitySelection(
                templateId = "swade_core:ability_outstanding_attribute",
                targetId = SwadeAttribute.AGILITY.id
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_attribute_penalty",
                targetId = SwadeAttribute.STRENGTH.id,
                tierKey = "attr_pen_1"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_claws",
                tierKey = "claws_3_d6"
            ),
            RaceAbilitySelection(
                templateId = "custom:${customAbility.customId}",
                customSpec = customAbility
            )
        )

        val compiled = SwadeRaceConstructorEngine.compileAncestryModule(
            existingModuleId = null,
            raceName = "Драконид",
            raceSummary = "Быстрая рептилия с когтями и тепловидением.",
            selections = selections
        )

        assertTrue(compiled.metadata.isCustomRaceModule)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_TEXT, compiled.metadata.badgeText)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX, compiled.metadata.badgeColorHex)
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR, compiled.metadata.origin)

        // Export JSON and re-import as portable module
        val exportedJson = CustomModuleParser.toJson(compiled)
        val preview = CustomModuleParser.parsePreview(exportedJson, lang = AppLanguage.EN)
        assertTrue("Expected valid re-importable race JSON: ${preview.errorMessage}", preview.isValid)
        val reparsedPkg = preview.pkg!!
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR, reparsedPkg.metadata.origin)
        assertEquals("3rd", reparsedPkg.metadata.badgeText)
        assertEquals("#4A148C", reparsedPkg.metadata.badgeColorHex)
        assertTrue(reparsedPkg.metadata.isCustomRaceModule)
        assertEquals(1, reparsedPkg.ancestries.size)

        // Lossless decompile back into Race Constructor draft
        val draft = SwadeRaceConstructorEngine.decompileAncestryModule(reparsedPkg)
        assertNotNull(draft)
        assertEquals("Драконид", draft!!.raceName)
        assertEquals(4, draft.selections.size)
        val restoredCustom = draft.selections.last().customSpec
        assertNotNull(restoredCustom)
        assertEquals("Тепловидение", restoredCustom!!.name)
        assertEquals(2, restoredCustom.costMagnitude)
        assertEquals(2, restoredCustom.effects.size)
    }

    @Test
    fun `constructed race drives all SWADE mechanics in calculator, magic, natural weapons, and damage`() {
        val customAbility = CustomRaceAbilitySpec(
            customId = "stone_stride",
            name = "Каменный шаг",
            description = "+1 к Стойкости и +1 к Запугиванию",
            polarity = "positive",
            costMagnitude = 2,
            maxRepeats = 1,
            effects = listOf(
                StatEffect(key = "derived:toughness", operator = "add", value = 1.0),
                StatEffect(key = "skill:swade_core:skill_intimidation", operator = "add", value = 1.0)
            )
        )
        val selections = listOf(
            RaceAbilitySelection(
                templateId = "swade_core:ability_outstanding_attribute",
                targetId = SwadeAttribute.AGILITY.id
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_attribute_penalty",
                targetId = SwadeAttribute.STRENGTH.id,
                tierKey = "attr_pen_1"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_armor"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_parry_bonus"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_size_increase"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_speed"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_fewer_core_skills",
                targetId = "swade_core:skill_stealth"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_skill_bonus",
                targetId = "swade_core:skill_notice",
                tierKey = "skill_d6_max"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_skill_advantage",
                targetId = "swade_core:skill_notice",
                tierKey = "skill_mod_2"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_skill_penalty",
                targetId = "swade_core:skill_persuasion",
                tierKey = "skill_pen_1"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_claws",
                tierKey = "claws_3_d6"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_grant_edge",
                targetId = "swade_core:edge_alertness"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_grant_hindrance",
                targetId = "swade_core:hindrance_cautious_minor"
            ),
            RaceAbilitySelection(
                templateId = "swade_core:ability_supernatural_power",
                targetId = "swade_core:power_bolt"
            ),
            RaceAbilitySelection(
                templateId = "custom:${customAbility.customId}",
                customSpec = customAbility
            )
        )

        val pkg = SwadeRaceConstructorEngine.compileAncestryModule(
            existingModuleId = null,
            raceName = "Гаргулья",
            raceSummary = "Крылатый страж.",
            selections = selections
        )
        SwadeCatalog.reloadWithCustomPackages(listOf(pkg), emptySet())
        val ancestry = pkg.ancestries.single()

        assertEquals("3rd", SwadeCatalog.badgeForItem(ancestry.id)?.badgeText)
        assertEquals(6, ancestry.attributeStarts[SwadeAttribute.AGILITY])
        assertEquals(13, ancestry.attributeMaxOverrides[SwadeAttribute.AGILITY])
        assertEquals(13, ancestry.attributeMaxOverrides[SwadeAttribute.STRENGTH]) // from Size +1
        assertEquals(-1, ancestry.attributePenalties[SwadeAttribute.STRENGTH])
        assertTrue("swade_core:skill_stealth" in ancestry.disabledCoreSkillIds)
        assertEquals(6, ancestry.skillStarts["swade_core:skill_notice"])
        assertEquals(13, ancestry.skillMaxOverrides["swade_core:skill_notice"])

        // Build character with this race using starting traits
        val skillsMap = mutableMapOf<String, Long>()
        for (sk in SwadeCatalog.catalogState.value.skills) {
            val start = SwadeCalculator.minSkillDie(ancestry.id, sk.id)
            if (start > 0) skillsMap[sk.id] = start.toLong()
        }
        assertFalse(skillsMap.containsKey("swade_core:skill_stealth"))
        assertEquals(6L, skillsMap["swade_core:skill_notice"])

        val char = SwadeCharacter(
            name = "Тест Гаргулья",
            ancestryId = ancestry.id,
            agilityDie = 6L,
            smartsDie = 4L,
            spiritDie = 4L,
            strengthDie = 6L,
            vigorDie = 6L,
            skills = skillsMap
        )

        val derived = SwadeCalculator.calculateDerivedStats(char)
        // Base Pace 6 + Speed (+2) = 8
        assertEquals(8, derived.pace)
        // Base Running d6 + 1 step = d8
        assertEquals(8, derived.runningDieSides)
        // Base Parry 2 + ParryBonus (+1) = 3 (Fighting not learned)
        assertEquals(3, derived.parry)
        // Natural Armor (+2)
        assertEquals(2, derived.armor)
        // Base Toughness (2 + 6/2 = 5) + Size(+1) + Custom(+1) + NaturalArmor(+2) = 9
        assertEquals(9, derived.toughness)
        // Attribute penalty stored in DerivedStats.attributeModifiers
        assertEquals(-1, derived.attributeModifiers[SwadeAttribute.STRENGTH])
        // Skill modifiers: Notice +2 + Alertness(+2) = +4, Persuasion -1, Intimidation +1
        assertEquals(4, derived.skillModifiers["swade_core:skill_notice"])
        assertEquals(-1, derived.skillModifiers["swade_core:skill_persuasion"])
        assertEquals(1, derived.skillModifiers["swade_core:skill_intimidation"])

        // Innate Gifted + Power Bolt
        assertTrue(SwadeMagicRules.hasArcaneBackground(char))
        assertTrue("swade_core:power_bolt" in SwadeMagicRules.autoGrantedPowerIds(char))
        assertTrue("swade_core:power_bolt" in SwadeMagicRules.effectivePowerIds(char))
        assertEquals(15, derived.maxPowerPoints)

        // Natural weapon Claws (Str+d6) & Strength penalty on melee damage
        val naturals = SwadeNaturalWeapons.forCharacter(char)
        assertEquals(1, naturals.size)
        assertEquals("Сил+d6", naturals.first().damageRu)
        assertEquals("Str+d6", naturals.first().damageEn)

        val dmgRoll = SwadeDiceRoller.rollWeaponDamage(
            weaponName = naturals.first().nameEn,
            damageSpec = naturals.first().damageEn,
            strengthDieSides = 6,
            random = Random(42),
            lang = AppLanguage.EN,
            meleeStrengthPenalty = derived.attributeModifiers[SwadeAttribute.STRENGTH] ?: 0
        )
        assertEquals(-1, dmgRoll.modifier)
        assertEquals(dmgRoll.traitRolls.sum() - 1, dmgRoll.finalResult)
    }
}
