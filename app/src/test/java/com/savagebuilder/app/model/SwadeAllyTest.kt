package com.savagebuilder.app.model

import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

private class FixedSequenceRandom(private val values: List<Int>) : Random() {
    private var idx = 0
    override fun nextBits(bitCount: Int): Int = 0
    override fun nextInt(from: Int, until: Int): Int {
        val raw = values.getOrElse(idx++) { from }
        return raw.coerceIn(from, until - 1)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwadeAllyTest {

    @Before
    fun setUp() {
        LocalizationCatalog.ensureBuiltinRuAvailable(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun soldierTemplateMatchesExactSpec() {
        val char = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER)
        assertEquals(6L, char.agilityDie)
        assertEquals(4L, char.smartsDie)
        assertEquals(6L, char.spiritDie)
        assertEquals(6L, char.strengthDie)
        assertEquals(6L, char.vigorDie)

        assertEquals(6L, char.skills["swade_core:skill_athletics"])
        assertEquals(6L, char.skills["swade_core:skill_notice"])
        assertEquals(6L, char.skills["swade_core:skill_fighting"])
        assertEquals(6L, char.skills["swade_core:skill_intimidation"])
        assertEquals(6L, char.skills["swade_core:skill_common_knowledge"])
        assertEquals(4L, char.skills["swade_core:skill_stealth"])
        assertEquals(6L, char.skills["swade_core:skill_shooting"])
        assertEquals(6L, char.skills["swade_core:skill_persuasion"])

        assertEquals(listOf(SwadeAllyTemplates.EDGE_SOLDIER_ID), char.edgeIds)
        assertTrue(char.hindrances.isEmpty())
        assertTrue(char.isFinalized)

        val derived = SwadeCalculator.calculateDerivedStats(char, isWildCard = false)
        assertEquals(6, derived.pace)
        assertEquals(5, derived.parry)
        assertEquals(5, derived.toughness)
        assertEquals(1, derived.maxWounds)
        assertEquals(0, derived.maxBennies)
    }

    @Test
    fun veteranSoldierTemplateMatchesExactSpecWithTwoCombatEdges() {
        val char = SwadeAllyTemplates.buildBaseCharacter(
            template = AllyTemplateType.VETERAN_SOLDIER,
            selectedCombatEdgeIds = listOf("swade_core:edge_sweep", "swade_core:edge_first_strike", "swade_core:edge_block")
        )
        assertEquals(6L, char.agilityDie)
        assertEquals(6L, char.smartsDie)
        assertEquals(6L, char.spiritDie)
        assertEquals(8L, char.strengthDie)
        assertEquals(8L, char.vigorDie)

        assertEquals(6L, char.skills["swade_core:skill_athletics"])
        assertEquals(6L, char.skills["swade_core:skill_notice"])
        assertEquals(8L, char.skills["swade_core:skill_fighting"])
        assertEquals(6L, char.skills["swade_core:skill_intimidation"])
        assertEquals(6L, char.skills["swade_core:skill_common_knowledge"])
        assertEquals(6L, char.skills["swade_core:skill_stealth"])
        assertEquals(8L, char.skills["swade_core:skill_shooting"])
        assertEquals(6L, char.skills["swade_core:skill_persuasion"])

        assertEquals(3, char.edgeIds.size)
        assertEquals(SwadeAllyTemplates.EDGE_SOLDIER_ID, char.edgeIds.first())
        assertTrue(char.hindrances.isEmpty())

        val derived = SwadeCalculator.calculateDerivedStats(char, isWildCard = false)
        assertEquals(6, derived.pace)
        assertEquals(6, derived.parry)
        assertEquals(6, derived.toughness)
    }

    @Test
    fun blankTemplateStartsWithAllD4AttributesAndCoreSkills() {
        val char = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK)
        assertEquals(4L, char.agilityDie)
        assertEquals(4L, char.smartsDie)
        assertEquals(4L, char.spiritDie)
        assertEquals(4L, char.strengthDie)
        assertEquals(4L, char.vigorDie)
        assertEquals(SwadeCharacter.defaultCoreSkillsMap(), char.skills)
        assertTrue(char.edgeIds.isEmpty())
        assertTrue(char.hindrances.isEmpty())
    }

    @Test
    fun extraDiceRollOmitsWildDieAndSupportsCritFailCheck() {
        val naturalOneResult = SwadeDiceRoller.rollTrait(
            label = "Soldier: Shooting",
            dieSides = 6,
            modifier = 0,
            random = FixedSequenceRandom(listOf(1)),
            includeWildDie = false
        )
        assertTrue(naturalOneResult.wildRolls.isEmpty())
        assertEquals(0, naturalOneResult.wildTotal)
        assertEquals(1, naturalOneResult.finalResult)
        assertFalse(naturalOneResult.isCriticalFailure)
        assertTrue(naturalOneResult.canCheckExtraCritFail)

        val critConfirmed = SwadeDiceRoller.rollExtraCritFailCheck(
            label = "Soldier: Shooting",
            random = FixedSequenceRandom(listOf(1)),
            lang = AppLanguage.EN
        )
        assertTrue(critConfirmed.isCriticalFailure)

        val ordinaryFailure = SwadeDiceRoller.rollExtraCritFailCheck(
            label = "Soldier: Shooting",
            random = FixedSequenceRandom(listOf(4)),
            lang = AppLanguage.EN
        )
        assertFalse(ordinaryFailure.isCriticalFailure)
    }

    @Test
    fun extraWoundPenaltyAndCacheKeyRespectWildCardFlag() {
        val base = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER)
            .copy(wounds = 2L)
        assertEquals(0, SwadeCalculator.woundPenalty(base, isWildCard = false))
        assertEquals(-2, SwadeCalculator.woundPenalty(base, isWildCard = true))
        assertNotEquals(
            SwadeCalculator.derivedStatsCacheKey(base, isWildCard = false),
            SwadeCalculator.derivedStatsCacheKey(base, isWildCard = true)
        )
    }

    @Test
    fun wildCardReqBlocksExtrasAndAllowsWildCards() {
        val char = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER)
        val wcOnlyEdge = SwadeEdgeDef(
            id = "test:wc_only",
            category = EdgeCategory.LEADERSHIP,
            nameRu = "Только ДК",
            nameEn = "WC Only",
            reqSummaryRu = "",
            descriptionRu = "",
            descriptionEn = "",
            requirements = listOf(EdgeRequirement.WildCardReq)
        )
        val (extraOk, extraReason) = SwadeEdgePrerequisites.checkEdgePrerequisites(
            edge = wcOnlyEdge,
            character = char,
            lang = AppLanguage.EN,
            isWildCard = false
        )
        assertFalse(extraOk)
        assertTrue(!extraReason.isNullOrBlank())

        val (wcOk, _) = SwadeEdgePrerequisites.checkEdgePrerequisites(
            edge = wcOnlyEdge,
            character = char,
            lang = AppLanguage.EN,
            isWildCard = true
        )
        assertTrue(wcOk)
    }

    @Test
    fun withWildCardModeClampsWoundsAndSyncsBennies() {
        val wcAlly = SwadeAlly(
            id = "a1",
            isWildCard = true,
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER).copy(
                wounds = 3L,
                bennies = 2L
            )
        )
        val (asExtra, clamped) = wcAlly.withWildCardMode(false)
        assertTrue(clamped)
        assertFalse(asExtra.isWildCard)
        assertEquals(1L, asExtra.character.wounds)
        assertEquals(0L, asExtra.character.bennies)
        assertTrue(asExtra.isOutOfAction)

        val (backToWc, clampedBack) = asExtra.withWildCardMode(true)
        assertFalse(clampedBack)
        assertTrue(backToWc.isWildCard)
        assertEquals(1L, backToWc.character.wounds)
        assertEquals(3L, backToWc.character.bennies)
    }

    @Test
    fun duplicateRegeneratesAllIdsAndItemUids() {
        val source = SwadeAlly(
            id = "orig_ally",
            isWildCard = false,
            customNaturalWeapons = listOf(AllyNaturalWeapon(id = "nw1", name = "Bite", damage = "Str+d6")),
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER).copy(
                id = "orig_char",
                name = "Guard",
                inventoryItems = listOf(
                    InventoryEntry(uid = "item_1", customName = "Rifle", category = GearCategory.RANGED)
                )
            )
        )
        val copy = SwadeAllyTemplates.duplicate(source, "(copy)")
        assertNotEquals(source.id, copy.id)
        assertNotEquals(source.character.id, copy.character.id)
        assertNotEquals(source.character.inventoryItems.first().uid, copy.character.inventoryItems.first().uid)
        assertNotEquals(source.customNaturalWeapons.first().id, copy.customNaturalWeapons.first().id)
        assertEquals("Guard (copy)", copy.character.name)
    }

    @Test
    fun jsonSerializerRoundTripsAlliesAndPreservesBackwardCompat() {
        val heroNoAllies = SwadeCharacter(id = "h0", name = "Hero Zero", isFinalized = true)
        val jsonNoAllies = CharacterJsonSerializer.toJson(heroNoAllies, includePortraitBase64 = false, lang = AppLanguage.EN)
        assertFalse(jsonNoAllies.contains("\"allies\""))

        val ally = SwadeAlly(
            id = "ally_1",
            isWildCard = true,
            customNaturalWeapons = listOf(AllyNaturalWeapon(id = "nw_1", name = "Claws", damage = "Str+d4")),
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER).copy(
                id = "ally_char_1",
                name = "Sgt. Vance",
                wounds = 2L,
                bennies = 3L,
                allies = listOf(SwadeAlly(id = "nested", character = SwadeCharacter(name = "ShouldNotPersist"))),
                portraitCroppedBase64 = "SHOULD_BE_STRIPPED",
                rollHistory = listOf(
                    RollHistoryEntry(
                        id = "r1",
                        timestampMs = 1L,
                        kind = RollKind.TRAIT,
                        label = "Secret",
                        traitDieSides = 6,
                        traitRolls = listOf(4),
                        wildRolls = listOf(2),
                        modifier = 0,
                        traitTotal = 4,
                        wildTotal = 2,
                        finalResult = 4,
                        isCriticalFailure = false,
                        raises = 0
                    )
                )
            )
        )
        val heroWithAlly = heroNoAllies.copy(allies = listOf(ally))
        val encoded = CharacterJsonSerializer.toJson(heroWithAlly, includePortraitBase64 = false, lang = AppLanguage.EN)
        assertFalse(encoded.contains("SHOULD_BE_STRIPPED"))
        assertFalse(encoded.contains("ShouldNotPersist"))
        assertFalse(encoded.contains("\"rollHistory\""))

        val decoded = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = encoded,
            lang = AppLanguage.EN,
            preserveUnresolvedCatalogIds = true
        ).getOrThrow().character
        assertEquals(1, decoded.allies.size)
        val restored = decoded.allies.first()
        assertEquals("ally_1", restored.id)
        assertTrue(restored.isWildCard)
        assertEquals("Sgt. Vance", restored.character.name)
        assertEquals(2L, restored.character.wounds)
        assertEquals(3L, restored.character.bennies)
        assertEquals(1, restored.customNaturalWeapons.size)
        assertEquals("Claws", restored.customNaturalWeapons.first().name)
        assertTrue(restored.character.allies.isEmpty())
        assertTrue(restored.character.rollHistory.isEmpty())
    }

    @Test
    fun autoEquipFirstWeaponIfHandsEmptyEquipsFirstWeaponEvenWhenInitialized() {
        val base = SwadeAllyTemplates.build(
            type = AllyTemplateType.BLANK,
            isWildCard = false,
            nameOverride = "Recruit",
            lang = AppLanguage.EN
        )
        assertTrue(base.character.handsInitialized)
        assertTrue(base.character.inventoryItems.isEmpty())

        val knife = InventoryEntry(
            uid = "wpn_knife",
            customName = "Knife",
            category = GearCategory.MELEE,
            containerId = InventoryContainers.WORN_ID,
            handState = EquippedHandState.ON_BELT
        )
        val afterAdd = SwadeHandRules.autoEquipFirstWeaponIfHandsEmpty(
            base.character.copy(inventoryItems = listOf(knife))
        )
        val equipped = afterAdd.inventoryItems.first { it.uid == "wpn_knife" }
        assertTrue(equipped.isHeldInHand())
        assertEquals(EquippedHandState.MAIN_HAND, equipped.handState)
    }

    @Test
    fun autoEquipFirstWeaponIfHandsEmptyKeepsSecondWeaponOnBelt() {
        val first = InventoryEntry(
            uid = "wpn_1",
            customName = "Sword",
            category = GearCategory.MELEE,
            containerId = InventoryContainers.WORN_ID,
            handState = EquippedHandState.MAIN_HAND
        )
        val second = InventoryEntry(
            uid = "wpn_2",
            customName = "Pistol",
            category = GearCategory.RANGED,
            containerId = InventoryContainers.WORN_ID,
            handState = EquippedHandState.ON_BELT
        )
        val result = SwadeHandRules.autoEquipFirstWeaponIfHandsEmpty(
            SwadeCharacter(
                name = "Guard",
                isFinalized = true,
                handsInitialized = true,
                inventoryItems = listOf(first, second)
            )
        )
        assertEquals(EquippedHandState.MAIN_HAND, result.inventoryItems.first { it.uid == "wpn_1" }.handState)
        assertEquals(EquippedHandState.ON_BELT, result.inventoryItems.first { it.uid == "wpn_2" }.handState)
    }

    @Test
    fun applyAncestryRaisesMinimumsRemovesDuplicatesAndExposesNaturalWeapons() {
        val blank = SwadeAllyTemplates.build(
            type = AllyTemplateType.BLANK,
            isWildCard = false,
            nameOverride = "Scout",
            lang = AppLanguage.EN
        ).let {
            it.copy(
                character = it.character.copy(
                    hindrances = listOf("swade_core:hindrance_bloodthirsty_major"),
                    useEmbeddedAncestrySnapshot = true
                )
            )
        }
        assertEquals(4L, blank.character.agilityDie)

        val (rakashan, messages) = SwadeAllyAncestryRules.applyAncestry(
            ally = blank,
            newAncestryId = "swade_core:race_rakashan",
            lang = AppLanguage.EN
        )
        assertEquals("swade_core:race_rakashan", rakashan.character.ancestryId)
        assertFalse(rakashan.character.useEmbeddedAncestrySnapshot)
        assertEquals(6L, rakashan.character.agilityDie)
        assertFalse("swade_core:hindrance_bloodthirsty_major" in rakashan.character.hindrances)
        assertTrue(messages.isNotEmpty())
        assertTrue(SwadeNaturalWeapons.forCharacter(rakashan.character).isNotEmpty())
    }

    @Test
    fun applyHalfElfHeritageRaisesAgilityToD6WhenElven() {
        val blank = SwadeAllyTemplates.build(
            type = AllyTemplateType.BLANK,
            isWildCard = false,
            nameOverride = "Ranger",
            lang = AppLanguage.EN
        )
        val (halfElf, _) = SwadeAllyAncestryRules.applyAncestry(
            ally = blank,
            newAncestryId = "swade_core:race_half_elf",
            lang = AppLanguage.EN
        )
        assertEquals("swade_core:race_half_elf", halfElf.character.ancestryId)
        assertEquals("human", halfElf.character.halfElfHeritage)
        assertEquals(4L, halfElf.character.agilityDie)

        val derived = SwadeCalculator.calculateDerivedStats(halfElf.character, isWildCard = false)
        assertEquals(-2, derived.skillModifiers["swade_core:skill_persuasion"])

        val elven = SwadeAllyAncestryRules.applyHalfElfHeritage(halfElf, "elven")
        assertEquals("elven", elven.character.halfElfHeritage)
        assertEquals(6L, elven.character.agilityDie)
    }

    @Test
    fun naturalWeaponFormatFormulaCoversEmptyAttrAllAttrsAndBonuses() {
        assertEquals("d6", AllyNaturalWeapon.formatFormula(null, 6, 0, AppLanguage.RU))
        assertEquals("d8+2", AllyNaturalWeapon.formatFormula(null, 8, 2, AppLanguage.RU))
        assertEquals("d6-1", AllyNaturalWeapon.formatFormula(null, 6, -1, AppLanguage.RU))
        assertEquals("Хар+d4+5", AllyNaturalWeapon.formatFormula(SwadeAttribute.SPIRIT, 4, 5, AppLanguage.RU))
        assertEquals("Spi+d4+5", AllyNaturalWeapon.formatFormula(SwadeAttribute.SPIRIT, 4, 5, AppLanguage.EN))
        assertEquals("Лов+d8+1", AllyNaturalWeapon.formatFormula(SwadeAttribute.AGILITY, 8, 1, AppLanguage.RU))
        assertEquals("Agi+d8+1", AllyNaturalWeapon.formatFormula(SwadeAttribute.AGILITY, 8, 1, AppLanguage.EN))
        assertEquals("Сила+d10", AllyNaturalWeapon.formatFormula(SwadeAttribute.STRENGTH, 10, 0, AppLanguage.RU))
        assertEquals("Вын+d12+3", AllyNaturalWeapon.formatFormula(SwadeAttribute.VIGOR, 12, 3, AppLanguage.RU))
        assertEquals("Смек+d4", AllyNaturalWeapon.formatFormula(SwadeAttribute.SMARTS, 4, 0, AppLanguage.RU))
    }

    @Test
    fun naturalWeaponAttackTypeMapsToExpectedSkills() {
        assertEquals("swade_core:skill_fighting", AllyNaturalAttackType.MELEE.skillId)
        assertEquals("swade_core:skill_shooting", AllyNaturalAttackType.RANGED.skillId)
        assertEquals("swade_core:skill_athletics", AllyNaturalAttackType.THROWN.skillId)
        assertEquals(AllyNaturalAttackType.MELEE, AllyNaturalAttackType.fromId(null))
        assertEquals(AllyNaturalAttackType.MELEE, AllyNaturalAttackType.fromId("unknown"))
        assertEquals(AllyNaturalAttackType.RANGED, AllyNaturalAttackType.fromId("ranged"))
        assertEquals(AllyNaturalAttackType.THROWN, AllyNaturalAttackType.fromId("thrown"))
    }

    @Test
    fun diceRollerSupportsAllFiveAttributesAndPenalties() {
        assertTrue(SwadeDiceRoller.canRollDamage("Хар+d4+5"))
        assertTrue(SwadeDiceRoller.canRollDamage("Лов+d8+1"))
        assertTrue(SwadeDiceRoller.canRollDamage("Вын+d6"))
        assertTrue(SwadeDiceRoller.canRollDamage("d6-1"))
        assertTrue(SwadeDiceRoller.canRollDamage("Spi+d4+5"))

        val attrDice = mapOf(
            SwadeAttribute.AGILITY to 8,
            SwadeAttribute.SPIRIT to 10,
            SwadeAttribute.VIGOR to 6,
            SwadeAttribute.STRENGTH to 4,
            SwadeAttribute.SMARTS to 6
        )
        val spiritRoll = SwadeDiceRoller.rollWeaponDamage(
            weaponName = "Spirit Blast",
            damageSpec = "Хар+d4+5",
            strengthDieSides = 4,
            random = FixedSequenceRandom(listOf(7, 3)),
            withRaise = false,
            lang = AppLanguage.RU,
            attributeDice = attrDice,
            attributePenalties = mapOf(SwadeAttribute.SPIRIT to -1)
        )
        // 7 (Spi d10) + 3 (d4) + 5 (flat) - 1 (penalty) = 14
        assertEquals(14, spiritRoll.finalResult)

        val agilityWithRaise = SwadeDiceRoller.rollWeaponDamage(
            weaponName = "Tail Whip",
            damageSpec = "Лов+d8+1",
            strengthDieSides = 4,
            random = FixedSequenceRandom(listOf(5, 4, 2)),
            withRaise = true,
            lang = AppLanguage.RU,
            attributeDice = attrDice,
            attributePenalties = emptyMap()
        )
        // 5 (Agi d8) + 4 (d8) + 2 (raise d6) + 1 (flat) = 12
        assertEquals(12, agilityWithRaise.finalResult)

        val flatOnlyNegative = SwadeDiceRoller.rollWeaponDamage(
            weaponName = "Weak Dart",
            damageSpec = "d6-1",
            strengthDieSides = 6,
            random = FixedSequenceRandom(listOf(4)),
            withRaise = false,
            lang = AppLanguage.RU
        )
        assertEquals(3, flatOnlyNegative.finalResult)
    }

    @Test
    fun jsonSerializerRoundTripsStructuredAndLegacyNaturalWeapons() {
        val structured = AllyNaturalWeapon(
            id = "nw_struct",
            name = "Acid Spit",
            damage = "Хар+d4+5",
            notes = "Corrosive",
            attackType = AllyNaturalAttackType.RANGED,
            damageAttribute = SwadeAttribute.SPIRIT,
            damageDieSides = 4,
            damageFlatBonus = 5
        )
        val legacy = AllyNaturalWeapon(
            id = "nw_legacy",
            name = "Bite",
            damage = "Str+d6"
        )
        val hero = SwadeCharacter(
            id = "hero_nw",
            name = "Tamer",
            isFinalized = true,
            allies = listOf(
                SwadeAlly(
                    id = "ally_nw",
                    customNaturalWeapons = listOf(structured, legacy),
                    character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(name = "Beast")
                )
            )
        )
        val encoded = CharacterJsonSerializer.toJson(hero, includePortraitBase64 = false, lang = AppLanguage.RU)
        val decoded = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = encoded,
            lang = AppLanguage.RU,
            preserveUnresolvedCatalogIds = true
        ).getOrThrow().character
        val weapons = decoded.allies.first().customNaturalWeapons
        assertEquals(2, weapons.size)

        val restoredStruct = weapons.first { it.id == "nw_struct" }
        assertEquals(AllyNaturalAttackType.RANGED, restoredStruct.attackType)
        assertEquals(SwadeAttribute.SPIRIT, restoredStruct.damageAttribute)
        assertEquals(4, restoredStruct.damageDieSides)
        assertEquals(5, restoredStruct.damageFlatBonus)
        assertEquals("Хар+d4+5", restoredStruct.damage)

        val restoredLegacy = weapons.first { it.id == "nw_legacy" }
        assertEquals(AllyNaturalAttackType.MELEE, restoredLegacy.attackType)
        assertEquals(null, restoredLegacy.damageAttribute)
        assertEquals(null, restoredLegacy.damageDieSides)
        assertEquals(0, restoredLegacy.damageFlatBonus)
        assertEquals("Str+d6", restoredLegacy.damage)
    }
}
