package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CustomTraitModuleBuilderTest {

    @Before
    fun setUp() {
        LocalizationCatalog.ensureBuiltinRuAvailable()
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
    }

    @After
    fun tearDown() {
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
    }

    @Test
    fun `custom edge builds standalone 3rd module, round-trips JSON, enforces requirements, and applies stat effects in calculator`() {
        val extraReqs = listOf(
            EdgeRequirement.AttrReq(SwadeAttribute.STRENGTH, 8),
            EdgeRequirement.SkillReq("swade_core:skill_stealth", 6),
            EdgeRequirement.HindranceReq("swade_core:hindrance_one_eye_major")
        )
        val draft = CustomEdgeDraft(
            name = "Железная хватка",
            category = EdgeCategory.COMBAT,
            minRank = SwadeRank.SEASONED,
            extraRequirements = extraReqs,
            description = "+1 к Парированию и +2 к Стойкости, +1 к Драке.",
            effects = listOf(
                StatEffect(key = "derived:parry", operator = "add", value = 1.0),
                StatEffect(key = "derived:toughness", operator = "add", value = 2.0),
                StatEffect(key = "skill:swade_core:skill_fighting", operator = "add", value = 1.0)
            )
        )

        val pkg = CustomTraitModuleBuilder.buildEdgePackage(draft)
        assertEquals(CustomModuleFilterType.EDGES, pkg.metadata.filterType)
        assertTrue(pkg.metadata.isStandaloneConstructedModule)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_TEXT, pkg.metadata.badgeText)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX, pkg.metadata.badgeColorHex)
        assertEquals(1, pkg.edges.size)

        val builtSummary = pkg.edges.single().reqSummary(AppLanguage.RU)
        assertTrue(builtSummary.contains("Закалённый"))
        assertTrue(builtSummary.contains("Сила d8+"))
        assertTrue(builtSummary.contains("Скрытность d6+"))
        assertTrue(builtSummary.contains("Отсутствие глаза"))

        val json = CustomModuleParser.toJson(pkg)
        val preview = CustomModuleParser.parsePreview(json, lang = AppLanguage.RU)
        assertTrue("Expected valid custom edge JSON: ${preview.errorMessage}", preview.isValid)
        val reparsed = preview.pkg!!
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_EDGE_CONSTRUCTOR, reparsed.metadata.origin)
        assertEquals(CustomModuleFilterType.EDGES, reparsed.metadata.filterType)
        assertEquals("3rd", reparsed.metadata.badgeText)
        assertEquals("#4A148C", reparsed.metadata.badgeColorHex)

        val restoredDraft = CustomTraitModuleBuilder.extractEdgeDraft(reparsed)
        assertNotNull(restoredDraft)
        assertEquals("Железная хватка", restoredDraft!!.name)
        assertEquals(EdgeCategory.COMBAT, restoredDraft.category)
        assertEquals(SwadeRank.SEASONED, restoredDraft.minRank)
        assertEquals(extraReqs, restoredDraft.extraRequirements)
        assertEquals(3, restoredDraft.effects.size)

        SwadeCatalog.reloadWithCustomPackages(listOf(reparsed), emptySet())
        val loadedEdge = reparsed.edges.single()
        assertNotNull(SwadeCatalog.edgeById(loadedEdge.id))
        assertEquals("3rd", SwadeCatalog.badgeForItem(loadedEdge.id)?.badgeText)

        // Fresh character missing prerequisites fails prerequisite check
        val baseChar = SwadeCharacter(
            name = "Тест Черта",
            rank = SwadeRank.SEASONED.id,
            agilityDie = 6L,
            smartsDie = 4L,
            spiritDie = 4L,
            strengthDie = 6L,
            vigorDie = 6L,
            skills = mapOf("swade_core:skill_fighting" to 6L, "swade_core:skill_stealth" to 4L)
        )
        assertFalse(loadedEdge.id in baseChar.edgeIds)
        assertFalse(SwadeCalculator.checkEdgePrerequisites(loadedEdge, baseChar, AppLanguage.RU).first)

        // Character meeting Strength d8, Stealth d6, Seasoned, and One Eye passes prerequisite check
        val eligibleChar = baseChar.copy(
            strengthDie = 8L,
            skills = mapOf("swade_core:skill_fighting" to 6L, "swade_core:skill_stealth" to 6L),
            hindrances = listOf("swade_core:hindrance_one_eye_major")
        )
        assertTrue(SwadeCalculator.checkEdgePrerequisites(loadedEdge, eligibleChar, AppLanguage.RU).first)

        val baseDerived = SwadeCalculator.calculateDerivedStats(eligibleChar)
        assertEquals(5, baseDerived.parry) // 2 + 6/2
        assertEquals(5, baseDerived.toughness) // 2 + 6/2

        // Selecting the custom edge applies its StatEffects
        val withEdge = eligibleChar.copy(edgeIds = listOf(loadedEdge.id))
        val derivedWithEdge = SwadeCalculator.calculateDerivedStats(withEdge)
        assertEquals(6, derivedWithEdge.parry)
        assertEquals(7, derivedWithEdge.toughness)
        assertEquals(1, derivedWithEdge.skillModifiers["swade_core:skill_fighting"])
    }

    @Test
    fun `custom hindrance builds minor and major group with separate stat modifiers and preserves 3rd badge`() {
        val minorEffects = listOf(
            StatEffect(key = "derived:pace", operator = "add", value = -1.0),
            StatEffect(key = "skill:swade_core:skill_athletics", operator = "add", value = -1.0)
        )
        val majorEffects = listOf(
            StatEffect(key = "derived:pace", operator = "add", value = -2.0),
            StatEffect(key = "derived:persuasion", operator = "add", value = -1.0),
            StatEffect(key = "skill:swade_core:skill_athletics", operator = "add", value = -2.0)
        )
        val draft = CustomHindranceDraft(
            name = "Хромота",
            includeMinor = true,
            includeMajor = true,
            minorDescription = "-1 к Шагу.",
            majorDescription = "-2 к Шагу и тяжело бежать.",
            minorEffects = minorEffects,
            majorEffects = majorEffects
        )

        val pkg = CustomTraitModuleBuilder.buildHindrancePackage(draft)
        assertEquals(CustomModuleFilterType.HINDRANCES, pkg.metadata.filterType)
        assertEquals(2, pkg.hindrances.size)
        assertEquals("3rd", pkg.metadata.badgeText)
        assertEquals("#4A148C", pkg.metadata.badgeColorHex)

        val json = CustomModuleParser.toJson(pkg)
        val preview = CustomModuleParser.parsePreview(json, lang = AppLanguage.RU)
        assertTrue("Expected valid custom hindrance JSON: ${preview.errorMessage}", preview.isValid)
        val reparsed = preview.pkg!!
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_HINDRANCE_CONSTRUCTOR, reparsed.metadata.origin)
        assertEquals(CustomModuleFilterType.HINDRANCES, reparsed.metadata.filterType)

        val restoredDraft = CustomTraitModuleBuilder.extractHindranceDraft(reparsed)
        assertNotNull(restoredDraft)
        assertEquals("Хромота", restoredDraft!!.name)
        assertTrue(restoredDraft.includeMinor)
        assertTrue(restoredDraft.includeMajor)
        assertEquals(minorEffects, restoredDraft.minorEffects)
        assertEquals(majorEffects, restoredDraft.majorEffects)

        SwadeCatalog.reloadWithCustomPackages(listOf(reparsed), emptySet())
        val minorDef = reparsed.hindrances.first { it.level == HindranceSeverity.MINOR }
        val majorDef = reparsed.hindrances.first { it.level == HindranceSeverity.MAJOR }
        assertEquals(minorDef.groupId, majorDef.groupId)
        assertEquals("3rd", SwadeCatalog.badgeForItem(minorDef.id)?.badgeText)
        assertEquals("3rd", SwadeCatalog.badgeForItem(majorDef.id)?.badgeText)

        val matchingGroup = SwadeCatalog.catalogState.value.hindranceGroups.firstOrNull {
            it.groupId == minorDef.groupId
        }
        assertNotNull(matchingGroup)
        assertNotNull(matchingGroup!!.minor)
        assertNotNull(matchingGroup.major)

        val charWithMinor = SwadeCharacter(
            name = "Тест Мелкий",
            hindrances = listOf(minorDef.id)
        )
        val derivedMinor = SwadeCalculator.calculateDerivedStats(charWithMinor)
        assertEquals(5, derivedMinor.pace) // 6 - 1
        assertEquals(null, derivedMinor.skillModifiers["swade_core:skill_persuasion"])
        assertEquals(-1, derivedMinor.skillModifiers["swade_core:skill_athletics"])

        val charWithMajor = SwadeCharacter(
            name = "Тест Крупный",
            hindrances = listOf(majorDef.id)
        )
        val derivedMajor = SwadeCalculator.calculateDerivedStats(charWithMajor)
        assertEquals(4, derivedMajor.pace) // 6 - 2
        assertEquals(-1, derivedMajor.skillModifiers["swade_core:skill_persuasion"])
        assertEquals(-2, derivedMajor.skillModifiers["swade_core:skill_athletics"])
    }

    @Test
    fun `custom skill builds non-core standalone 3rd module and works in catalog and calculator`() {
        val draft = CustomSkillDraft(
            name = "Астронавигация",
            linkedAttribute = SwadeAttribute.SMARTS,
            description = "Прокладка гиперпространственных маршрутов."
        )

        val pkg = CustomTraitModuleBuilder.buildSkillPackage(draft)
        assertEquals(CustomModuleFilterType.SKILLS, pkg.metadata.filterType)
        assertEquals("3rd", pkg.metadata.badgeText)
        assertEquals("#4A148C", pkg.metadata.badgeColorHex)
        assertEquals(1, pkg.skills.size)
        assertFalse(pkg.skills.single().isCore)

        val json = CustomModuleParser.toJson(pkg)
        val preview = CustomModuleParser.parsePreview(json, lang = AppLanguage.RU)
        assertTrue("Expected valid custom skill JSON: ${preview.errorMessage}", preview.isValid)
        val reparsed = preview.pkg!!
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_SKILL_CONSTRUCTOR, reparsed.metadata.origin)
        assertEquals(CustomModuleFilterType.SKILLS, reparsed.metadata.filterType)

        val restoredDraft = CustomTraitModuleBuilder.extractSkillDraft(reparsed)
        assertNotNull(restoredDraft)
        assertEquals("Астронавигация", restoredDraft!!.name)
        assertEquals(SwadeAttribute.SMARTS, restoredDraft.linkedAttribute)

        SwadeCatalog.reloadWithCustomPackages(listOf(reparsed), emptySet())
        val skillDef = reparsed.skills.single()
        assertNotNull(SwadeCatalog.skillById(skillDef.id))
        assertEquals("3rd", SwadeCatalog.badgeForItem(skillDef.id)?.badgeText)

        // Not auto-selected for a character without it
        val charWithoutSkill = SwadeCharacter(
            name = "Пилот",
            smartsDie = 6L,
            skills = emptyMap()
        )
        assertEquals(0, SwadeCalculator.minSkillDie(charWithoutSkill.ancestryId, skillDef.id))

        // Costs 1 point to buy at d4, and 2 points to exceed linked Smarts d4 -> d6
        val charWithD6 = SwadeCharacter(
            name = "Пилот",
            smartsDie = 4L,
            skills = mapOf(skillDef.id to 6L)
        )
        val skillSpent = SwadeCalculator.calculateSkillCost(charWithD6, skillDef, 6)
        assertEquals(3, skillSpent) // d4 (1) + d6 over Smarts d4 (2) = 3
    }

    @Test
    fun `custom racial ability builds standalone 3rd module, round-trips JSON, and drives Race Constructor and calculator`() {
        val draft = CustomAbilityDraft(
            name = "Хвостовой баланс",
            description = "Хвост помогает удерживать равновесие и уклоняться.",
            polarity = "positive",
            costMagnitude = 2,
            maxRepeats = 1,
            effects = listOf(
                StatEffect(key = "derived:parry", operator = "add", value = 1.0),
                StatEffect(key = "skill:swade_core:skill_athletics", operator = "add", value = 1.0)
            )
        )

        val pkg = CustomTraitModuleBuilder.buildAbilityPackage(draft)
        assertEquals(CustomModuleFilterType.ABILITIES, pkg.metadata.filterType)
        assertTrue(pkg.metadata.isStandaloneConstructedModule)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_TEXT, pkg.metadata.badgeText)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX, pkg.metadata.badgeColorHex)
        assertEquals(1, pkg.abilities.size)

        // Export & re-import JSON round-trip
        val json = CustomModuleParser.toJson(pkg)
        val preview = CustomModuleParser.parsePreview(json, lang = AppLanguage.RU)
        assertTrue("Expected valid custom ability JSON: ${preview.errorMessage}", preview.isValid)
        val reparsed = preview.pkg!!
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_ABILITY_CONSTRUCTOR, reparsed.metadata.origin)
        assertEquals(CustomModuleFilterType.ABILITIES, reparsed.metadata.filterType)
        assertEquals("3rd", reparsed.metadata.badgeText)
        assertEquals("#4A148C", reparsed.metadata.badgeColorHex)

        val restoredDraft = CustomTraitModuleBuilder.extractAbilityDraft(reparsed)
        assertNotNull(restoredDraft)
        assertEquals("Хвостовой баланс", restoredDraft!!.name)
        assertEquals("positive", restoredDraft.polarity)
        assertEquals(2, restoredDraft.costMagnitude)
        assertEquals(1, restoredDraft.maxRepeats)
        assertEquals(2, restoredDraft.effects.size)

        // Load into catalog and ensure constructorCustomAbilities exposes it with 3rd badge
        SwadeCatalog.reloadWithCustomPackages(listOf(reparsed), emptySet())
        val abDef = reparsed.abilities.single()
        assertNotNull(SwadeCatalog.abilityById(abDef.id))
        assertEquals("3rd", SwadeCatalog.badgeForItem(abDef.id)?.badgeText)
        assertTrue(SwadeCatalog.catalogState.value.constructorCustomAbilities.any { it.id == abDef.id })

        // Convert to RaceAbilityTemplate and build a balanced +2 race with it
        val template = SwadeRaceConstructorEngine.templateFromAbilityDef(abDef)
        assertEquals(2, template.baseCostPoints)
        assertEquals(1, template.maxRepeats)

        val selection = RaceAbilitySelection(templateId = template.id)
        val budget = SwadeRaceConstructorEngine.calculateBudget(listOf(selection))
        assertTrue(budget.isBalanced)
        assertEquals(2, budget.positivePointsSpent)
        assertEquals(0, budget.remaining)

        val racePkg = SwadeRaceConstructorEngine.compileAncestryModule(
            existingModuleId = null,
            raceName = "Ящер-прыгун",
            raceSummary = "Ловкий хвостатый вид.",
            selections = listOf(selection)
        )
        // Standalone ability stays separate (not duplicated into racePkg.abilities), while ancestry retains compiled effects
        assertTrue(racePkg.abilities.isEmpty())

        // Reload with both modules and verify character derived stats + decompile
        SwadeCatalog.reloadWithCustomPackages(listOf(reparsed, racePkg), emptySet())
        val ancestry = racePkg.ancestries.single()
        val char = SwadeCharacter(
            name = "Хвостатый",
            ancestryId = ancestry.id
        )
        val derived = SwadeCalculator.calculateDerivedStats(char)
        assertEquals(3, derived.parry) // base 2 + 1
        assertEquals(1, derived.skillModifiers["swade_core:skill_athletics"])

        val raceDraft = SwadeRaceConstructorEngine.decompileAncestryModule(racePkg)
        assertNotNull(raceDraft)
        assertEquals(1, raceDraft!!.selections.size)
        assertEquals(abDef.id, raceDraft.selections.single().templateId)
    }

    @Test
    fun `filterType separates races, abilities, edges, hindrances, skills, and package modules`() {
        val racePkg = SwadeRaceConstructorEngine.compileAncestryModule(
            existingModuleId = null,
            raceName = "Киборг",
            raceSummary = "Тест",
            selections = listOf(
                RaceAbilitySelection(templateId = "swade_core:ability_adaptable")
            )
        )
        val abilityPkg = CustomTraitModuleBuilder.buildAbilityPackage(CustomAbilityDraft(name = "Ночное зрение"))
        val edgePkg = CustomTraitModuleBuilder.buildEdgePackage(CustomEdgeDraft(name = "Рывок"))
        val hindrancePkg = CustomTraitModuleBuilder.buildHindrancePackage(CustomHindranceDraft(name = "Близорукость"))
        val skillPkg = CustomTraitModuleBuilder.buildSkillPackage(CustomSkillDraft(name = "Взлом"))
        val bundlePkg = CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = "sci_fi_bundle",
                name = "Sci-Fi Pack",
                badgeText = "SciFi",
                badgeColorHex = "#1E88E5",
                origin = CustomModuleMetadata.MODULE_ORIGIN_IMPORTED,
                counts = CustomModuleItemCounts(edges = 1, skills = 1)
            ),
            edges = edgePkg.edges,
            skills = skillPkg.skills
        )

        assertEquals(CustomModuleFilterType.RACES, racePkg.metadata.filterType)
        assertEquals(CustomModuleFilterType.ABILITIES, abilityPkg.metadata.filterType)
        assertEquals(CustomModuleFilterType.EDGES, edgePkg.metadata.filterType)
        assertEquals(CustomModuleFilterType.HINDRANCES, hindrancePkg.metadata.filterType)
        assertEquals(CustomModuleFilterType.SKILLS, skillPkg.metadata.filterType)
        assertEquals(CustomModuleFilterType.PACKAGES, bundlePkg.metadata.filterType)
        assertFalse(bundlePkg.metadata.isStandaloneConstructedModule)
    }
}
