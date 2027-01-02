package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

class SwadeGearConstructorAndModifierTest {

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
    fun `gear constructor builds ranged weapon as 3rd module, round-trips JSON, and extracts draft`() {
        val draft = CustomGearDraft(
            category = GearCategory.RANGED,
            name = "Штурмовой арбалет",
            group = "Фэнтези",
            cost = 450,
            weightKg = 4.5,
            description = "Тяжёлый магазинный арбалет с оптикой.",
            damage = "2d6",
            range = "15/30/60",
            ap = 2,
            rof = 1,
            shots = 5,
            minStr = "d6",
            handedness = GearHandedness.TWO_HANDED,
            ammoGearIds = listOf("swade_core:gear_arrows_bolts")
        )

        val validation = SwadeGearConstructorEngine.validateDraft(draft, AppLanguage.RU)
        assertTrue(validation.isValid)

        val pkg = SwadeGearConstructorEngine.buildGearPackage(draft, AppLanguage.RU)
        assertEquals(CustomModuleFilterType.GEAR, pkg.metadata.filterType)
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_GEAR_CONSTRUCTOR, pkg.metadata.origin)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_TEXT, pkg.metadata.badgeText)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX, pkg.metadata.badgeColorHex)
        assertEquals(1, pkg.gear.size)

        val json = CustomModuleParser.toJson(pkg)
        val preview = CustomModuleParser.parsePreview(json, lang = AppLanguage.RU)
        assertTrue("Expected valid gear JSON: ${preview.errorMessage}", preview.isValid)
        val reparsed = preview.pkg!!
        assertEquals(CustomModuleFilterType.GEAR, reparsed.metadata.filterType)
        assertEquals(CustomModuleMetadata.MODULE_ORIGIN_GEAR_CONSTRUCTOR, reparsed.metadata.origin)

        val loaded = reparsed.gear.single()
        assertEquals("Штурмовой арбалет", loaded.nameRu)
        assertEquals(GearCategory.RANGED, loaded.category)
        assertEquals(GearHandedness.TWO_HANDED, loaded.handedness)
        assertEquals(5, loaded.shots)
        assertEquals(2, loaded.ap)
        assertEquals("15/30/60", loaded.rangeRu)
        assertEquals(listOf("swade_core:gear_arrows_bolts"), loaded.ammoGearIds)

        SwadeCatalog.reloadWithCustomPackages(listOf(reparsed), emptySet())
        assertNotNull(SwadeCatalog.gearById(loaded.id))
        assertEquals("3rd", SwadeCatalog.badgeForItem(loaded.id)?.badgeText)

        val extracted = SwadeGearConstructorEngine.extractGearDraft(reparsed)
        assertNotNull(extracted)
        assertEquals("Штурмовой арбалет", extracted!!.name)
        assertEquals(GearHandedness.TWO_HANDED, extracted.handedness)
        assertEquals(5, extracted.shots)
    }

    @Test
    fun `gear constructor supports armor zones and shields and rejects invalid drafts`() {
        val invalidArmor = CustomGearDraft(
            category = GearCategory.ARMOR,
            name = "Пустая кираса",
            armorBonus = 0,
            coverageZones = emptySet()
        )
        assertFalse(SwadeGearConstructorEngine.validateDraft(invalidArmor, AppLanguage.RU).isValid)

        val armorDraft = CustomGearDraft(
            category = GearCategory.ARMOR,
            name = "Чешуя дракона",
            cost = 800,
            weightKg = 8.0,
            armorBonus = 4,
            parryBonus = 1,
            minStr = "d8",
            coverageZones = setOf(ArmorBodyZone.TORSO, ArmorBodyZone.ARMS, ArmorBodyZone.HEAD)
        )
        val armorPkg = SwadeGearConstructorEngine.buildGearPackage(armorDraft, AppLanguage.RU)
        val armorGear = armorPkg.gear.single()
        assertEquals(4, armorGear.armorBonus)
        assertEquals(1, armorGear.parryBonus)
        assertNull(armorGear.handedness)
        assertTrue(armorGear.coverageRu!!.contains("Торс"))
        assertTrue(armorGear.coverageRu!!.contains("Голова"))

        val shieldDraft = CustomGearDraft(
            category = GearCategory.SHIELD,
            name = "Башенный щит",
            parryBonus = 3,
            armorBonus = 1,
            handedness = GearHandedness.ONE_HANDED
        )
        val shieldPkg = SwadeGearConstructorEngine.buildGearPackage(shieldDraft, AppLanguage.RU)
        val shieldGear = shieldPkg.gear.single()
        assertEquals(3, shieldGear.parryBonus)
        assertEquals(1, shieldGear.armorBonus)
        assertEquals(GearHandedness.ONE_HANDED, shieldGear.handedness)
    }

    @Test
    fun `trophy crossbow scenario applies demon flat fire and inventor 5-bolt mag plus extra d6 die`() {
        // Install a catalog crossbow item
        val baseCrossbowPkg = SwadeGearConstructorEngine.buildGearPackage(
            CustomGearDraft(
                category = GearCategory.RANGED,
                name = "Трофейный Арбалет",
                damage = "2d6",
                range = "15/30/60",
                ap = 2,
                rof = 1,
                shots = 1,
                handedness = GearHandedness.TWO_HANDED
            ),
            AppLanguage.RU
        )
        val baseCrossbowDef = baseCrossbowPkg.gear.single()
        SwadeCatalog.reloadWithCustomPackages(listOf(baseCrossbowPkg), emptySet())

        val initialEntry = InventoryEntry(
            uid = "crossbow_1",
            catalogGearId = baseCrossbowDef.id,
            customName = baseCrossbowDef.nameRu,
            category = GearCategory.RANGED,
            quantity = 1,
            unitCost = baseCrossbowDef.cost,
            unitWeightKg = baseCrossbowDef.weightKg,
            containerId = InventoryContainers.WORN_ID,
            loadedAmmo = 1
        )

        val demonFlatFire = GearUpgradeModifier(
            id = "up_demon",
            label = "Печать демона",
            kind = GearUpgradeKind.FLAT_DAMAGE,
            value = 1,
            damageType = DamageElementType.FIRE
        )
        val inventorExtraDie = GearUpgradeModifier(
            id = "up_inventor_die",
            label = "Доводчик изобретателя",
            kind = GearUpgradeKind.EXTRA_DAMAGE_DIE,
            dieCount = 1,
            dieSides = 6,
            damageType = DamageElementType.NONE
        )

        val (updatedList, modUid) = SwadeGearModifier.applyModificationToInventory(
            items = listOf(initialEntry),
            targetUid = initialEntry.uid,
            newOverrides = ItemCustomOverrides(
                displayNameOverride = "Демонический Арбалет",
                shotsOverride = 5
            ),
            newUpgrades = listOf(demonFlatFire, inventorExtraDie),
            splitSingleFromStack = true
        )
        assertEquals("crossbow_1", modUid)
        val modifiedEntry = updatedList.single()
        assertTrue(modifiedEntry.isModified)
        assertEquals(5, modifiedEntry.magazineCapacity())

        val profile = modifiedEntry.resolvedProfile(AppLanguage.RU)
        assertEquals("Демонический Арбалет", profile.displayName)
        assertEquals(5, profile.shots)
        assertEquals("2d6", profile.baseDamage)
        assertEquals(1, profile.extraDamageDice.size)
        assertEquals(1, profile.flatDamageBonuses.size)
        assertEquals("Огненный", profile.flatDamageBonuses.single().typeLabel)
        assertTrue(profile.fullDamageText!!.contains("2d6"))
        assertTrue(profile.fullDamageText!!.contains("+1d6"))
        assertTrue(profile.fullDamageText!!.contains("+1 (Огненный)"))

        // Roll weapon damage: 2d6 base + 1d6 bonus die animate, +1 fire is informational modifier only
        val roll = SwadeDiceRoller.rollWeaponDamage(
            weaponName = profile.displayName,
            damageSpec = profile.baseDamage!!,
            strengthDieSides = 6,
            random = Random(42),
            withRaise = false,
            lang = AppLanguage.RU,
            extraDamageDice = profile.extraDamageDice,
            flatDamageBonuses = profile.flatDamageBonuses
        )
        assertEquals(1, roll.modifier)
        assertEquals(roll.traitRolls.sum() + 1, roll.finalResult)
        // Base 2d6 = 2 dice + 1d6 bonus = 1 die (plus any explosions); no extra die for flat +1
        val baseVisuals = roll.visualDice.filter { !it.isExplodedExtra && !it.isBonusDamageDie }
        val bonusVisuals = roll.visualDice.filter { !it.isExplodedExtra && it.isBonusDamageDie }
        assertEquals(2, baseVisuals.size)
        assertEquals(1, bonusVisuals.size)
        assertEquals(6, bonusVisuals.single().sides)
        assertTrue(roll.detailText!!.contains("+ 1 (Огненный)"))

        // Verify item modifications remain isolated to this character's inventory entry
        // and do not mutate the global catalog definition or another character's copy
        val hero = SwadeCharacter(
            id = "hero_crossbow",
            name = "Охотник",
            isFinalized = true,
            inventoryItems = updatedList
        )
        val otherHero = SwadeCharacter(
            id = "hero_other",
            name = "Спутник",
            isFinalized = true,
            inventoryItems = listOf(initialEntry.copy(uid = "crossbow_other"))
        )
        val moddedCopy = hero.inventoryItems.single()
        val unmoddedCopy = otherHero.inventoryItems.single()
        assertTrue(moddedCopy.isModified)
        assertEquals("Демонический Арбалет", moddedCopy.displayName(AppLanguage.RU))
        assertEquals(5, moddedCopy.magazineCapacity())
        assertEquals(2, moddedCopy.upgrades.size)
        assertEquals(DamageElementType.FIRE, moddedCopy.upgrades[0].damageType)

        assertFalse(unmoddedCopy.isModified)
        assertEquals("Трофейный Арбалет", unmoddedCopy.displayName(AppLanguage.RU))
        assertEquals(1, unmoddedCopy.magazineCapacity())
        assertEquals("2d6", unmoddedCopy.resolvedProfile(AppLanguage.RU).fullDamageText)
        assertEquals(1, SwadeCatalog.gearById(baseCrossbowDef.id)!!.shots)
    }

    @Test
    fun `stack splitting modifies only one copy and armor overrides update calculator and zones`() {
        val armorPkg = SwadeGearConstructorEngine.buildGearPackage(
            CustomGearDraft(
                category = GearCategory.ARMOR,
                name = "Кожаный доспех",
                armorBonus = 1,
                coverageZones = setOf(ArmorBodyZone.TORSO)
            ),
            AppLanguage.RU
        )
        val armorDef = armorPkg.gear.single()
        SwadeCatalog.reloadWithCustomPackages(listOf(armorPkg), emptySet())

        val stackEntry = InventoryEntry(
            uid = "armor_stack",
            catalogGearId = armorDef.id,
            customName = armorDef.nameRu,
            category = GearCategory.ARMOR,
            quantity = 3,
            unitCost = armorDef.cost,
            unitWeightKg = armorDef.weightKg,
            containerId = InventoryContainers.WORN_ID,
            armorBonus = 1
        )

        val (splitItems, newUid) = SwadeGearModifier.applyModificationToInventory(
            items = listOf(stackEntry),
            targetUid = stackEntry.uid,
            newOverrides = ItemCustomOverrides(
                displayNameOverride = "Зачарованный кожаный доспех",
                coverageOverrideRu = "Торс, Голова",
                coverageOverrideEn = "Torso, Head"
            ),
            newUpgrades = listOf(
                GearUpgradeModifier(
                    label = "Руна стойкости",
                    kind = GearUpgradeKind.ARMOR_BONUS,
                    value = 2
                ),
                GearUpgradeModifier(
                    label = "Руна защиты",
                    kind = GearUpgradeKind.PARRY_BONUS,
                    value = 1
                )
            ),
            splitSingleFromStack = true
        )
        assertEquals(2, splitItems.size)
        assertNotEquals("armor_stack", newUid)
        val remainingStack = splitItems.first { it.uid == "armor_stack" }
        val moddedPiece = splitItems.first { it.uid == newUid }
        assertEquals(2, remainingStack.quantity)
        assertFalse(remainingStack.isModified)
        assertEquals(1, moddedPiece.quantity)
        assertTrue(moddedPiece.isModified)

        val char = SwadeCharacter(
            name = "Тест Броня",
            vigorDie = 6L,
            skills = mapOf("swade_core:skill_fighting" to 6L),
            isFinalized = true,
            inventoryItems = listOf(moddedPiece)
        )
        val derived = SwadeCalculator.calculateDerivedStats(char)
        assertEquals(3, derived.armor) // 1 base + 2 upgrade
        assertEquals(6, derived.parry) // 2 + 6/2 + 1 shield/armor parry upgrade
        assertEquals(8, derived.toughness) // 2 + 6/2 + 3 armor

        val zones = SwadeArmorZones.calculate(char, AppLanguage.RU)
        assertEquals(3, zones.torso)
        assertEquals(3, zones.head)
        assertEquals(0, zones.legs)

        // Reset restores original stats
        val afterReset = SwadeGearModifier.resetModificationInInventory(listOf(moddedPiece), moddedPiece.uid)
        assertFalse(afterReset.single().isModified)
        assertEquals(1, afterReset.single().resolvedArmorBonus())
        assertEquals(0, afterReset.single().resolvedParryBonus())
    }
}
