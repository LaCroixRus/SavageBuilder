package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SwadeAuditRegressionTest {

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
    fun `SwadeIdUtils transliterates Cyrillic names to deterministic ASCII slugs`() {
        assertEquals(
            "schuka-elf №1",
            SwadeIdUtils.transliterateCyrillicToAscii("Щука-Эльф №1")
        )
        assertEquals(
            "schuka_elf_1",
            SwadeIdUtils.buildSafeAsciiSlug("Щука-Эльф №1")
        )
        assertEquals(
            "kiber_klan",
            SwadeIdUtils.buildSafeAsciiSlug("Кибер-Клан")
        )
        val blankSlug = SwadeIdUtils.buildSafeAsciiSlug("   !!!   ", fallbackPrefix = "race")
        assertTrue(blankSlug.startsWith("race_"))
    }

    @Test
    fun `race constructor and custom module parser preserve Cyrillic names in generated ASCII IDs`() {
        val racePkg = SwadeRaceConstructorEngine.compileAncestryModule(
            existingModuleId = null,
            raceName = "Щука-Эльф",
            raceSummary = "",
            selections = listOf(RaceAbilitySelection(templateId = "swade_core:ability_adaptable"))
        )
        assertEquals("custom_race_schuka_elf", racePkg.metadata.id)
        assertEquals("custom_race_schuka_elf:race", racePkg.ancestries.single().id)

        val moduleJson = """
            {
              "module": {
                "name": "Кибер-Клан"
              },
              "gear": [
                {
                  "id": "neuro_blade",
                  "nameRu": "Нейроклинок",
                  "nameEn": "Neuro Blade",
                  "category": "melee",
                  "cost": 300,
                  "weightKg": 1.0,
                  "damageRu": "Сил+d6",
                  "descriptionRu": "Острый клинок."
                }
              ]
            }
        """.trimIndent()
        val preview = CustomModuleParser.parsePreview(moduleJson, lang = AppLanguage.RU)
        assertTrue("Expected valid module preview: ${preview.errorMessage}", preview.isValid)
        assertEquals("custom_kiber_klan", preview.pkg!!.metadata.id)
        assertEquals("custom_kiber_klan:neuro_blade", preview.pkg!!.gear.single().id)
    }

    @Test
    fun `SwadeArmorZones matches body zones accurately and avoids substring false positives`() {
        assertEquals(
            setOf(ArmorBodyZone.TORSO, ArmorBodyZone.ARMS),
            SwadeArmorZones.parseCoverageZones("Торс, руки")
        )
        assertEquals(
            setOf(ArmorBodyZone.HEAD, ArmorBodyZone.LEGS),
            SwadeArmorZones.parseCoverageZones("Голова и ноги")
        )
        assertEquals(
            ArmorBodyZone.entries.toSet(),
            SwadeArmorZones.parseCoverageZones("Всё тело")
        )
        assertEquals(
            ArmorBodyZone.entries.toSet(),
            SwadeArmorZones.parseCoverageZones("Full body")
        )
        assertEquals(
            setOf(
                ArmorBodyZone.TORSO,
                ArmorBodyZone.ARMS,
                ArmorBodyZone.LEGS
            ),
            SwadeArmorZones.parseCoverageZones("Torso, Arms, Legs")
        )
        assertEquals(setOf(ArmorBodyZone.HEAD), SwadeArmorZones.parseCoverageZones("Head"))
        assertEquals(setOf(ArmorBodyZone.ARMS), SwadeArmorZones.parseCoverageZones("Right Arm"))
        assertEquals(setOf(ArmorBodyZone.LEGS), SwadeArmorZones.parseCoverageZones("Leg"))

        // Substring traps & horse barding must not yield human armor zones
        assertEquals(emptySet<ArmorBodyZone>(), SwadeArmorZones.parseCoverageZones("ballistic"))
        assertEquals(emptySet<ArmorBodyZone>(), SwadeArmorZones.parseCoverageZones("legendary"))
        assertEquals(emptySet<ArmorBodyZone>(), SwadeArmorZones.parseCoverageZones("armory"))
        assertEquals(emptySet<ArmorBodyZone>(), SwadeArmorZones.parseCoverageZones("charmed"))
        assertEquals(emptySet<ArmorBodyZone>(), SwadeArmorZones.parseCoverageZones("helmet"))
        assertEquals(emptySet<ArmorBodyZone>(), SwadeArmorZones.parseCoverageZones("horse barding"))
        assertEquals(emptySet<ArmorBodyZone>(), SwadeArmorZones.parseCoverageZones("Конь"))
    }

    @Test
    fun `resetModificationInInventory restores catalog defaults for price, weight, normalized ammo, and magazine`() {
        val crossbow = SwadeCatalog.gearById("swade_core:gear_crossbow")!!
        val originalCrossbow = InventoryEntry(
            uid = "xbow_1",
            catalogGearId = crossbow.id,
            customName = crossbow.nameRu,
            category = crossbow.category,
            quantity = 1,
            unitCost = crossbow.cost,
            unitWeightKg = crossbow.weightKg,
            containerId = InventoryContainers.WORN_ID,
            loadedAmmo = crossbow.shots
        )

        val (modList, modUid) = SwadeGearModifier.applyModificationToInventory(
            items = listOf(originalCrossbow),
            targetUid = originalCrossbow.uid,
            newOverrides = ItemCustomOverrides(
                displayNameOverride = "Зачарованный арбалет",
                shotsOverride = 5,
                costOverride = 1234,
                weightOverrideKg = 9.5
            ),
            newUpgrades = listOf(
                GearUpgradeModifier(
                    label = "Руна пламени",
                    kind = GearUpgradeKind.FLAT_DAMAGE,
                    value = 2,
                    damageType = DamageElementType.FIRE
                )
            ),
            newCost = 1234,
            newWeightKg = 9.5
        )
        assertEquals("xbow_1", modUid)
        val modifiedCrossbow = modList.single().copy(loadedAmmo = 5)
        assertTrue(modifiedCrossbow.isModified)
        assertEquals(1234, modifiedCrossbow.unitCost)
        assertEquals(9.5, modifiedCrossbow.unitWeightKg, 0.0001)
        assertEquals(5, modifiedCrossbow.magazineCapacity())

        val resetCrossbow = SwadeGearModifier.resetModificationInInventory(
            items = listOf(modifiedCrossbow),
            targetUid = modifiedCrossbow.uid
        ).single()
        assertFalse(resetCrossbow.isModified)
        assertNull(resetCrossbow.overrides)
        assertTrue(resetCrossbow.upgrades.isEmpty())
        assertEquals(crossbow.cost, resetCrossbow.unitCost)
        assertEquals(crossbow.weightKg, resetCrossbow.unitWeightKg, 0.0001)
        assertEquals(crossbow.shots, resetCrossbow.magazineCapacity())
        assertEquals(crossbow.shots, resetCrossbow.loadedAmmo)

        // Normalized ammo pack must restore per-round catalog weight (weightKg / packSize)
        val bullets = SwadeCatalog.gearById("swade_core:gear_medium_bullets")!!
        val packSize = SwadeAmmoRules.ammoPackSize(bullets.id)
        val expectedRoundWeight = bullets.weightKg / packSize
        val modifiedAmmo = InventoryEntry(
            uid = "ammo_1",
            catalogGearId = bullets.id,
            customName = SwadeAmmoRules.ammoCleanName(bullets),
            category = GearCategory.AMMO,
            quantity = 20,
            unitCost = 999,
            unitWeightKg = 0.75,
            containerId = InventoryContainers.BACKPACK_ID,
            isAmmoNormalized = true,
            overrides = ItemCustomOverrides(
                customNotes = "Серебряные пули",
                costOverride = 999,
                weightOverrideKg = 0.75
            )
        )
        val resetAmmo = SwadeGearModifier.resetModificationInInventory(
            items = listOf(modifiedAmmo),
            targetUid = modifiedAmmo.uid
        ).single()
        assertFalse(resetAmmo.isModified)
        assertEquals(bullets.cost, resetAmmo.unitCost)
        assertEquals(expectedRoundWeight, resetAmmo.unitWeightKg, 0.00001)
    }

    @Test
    fun `SwadeMagicRules and SwadeConflictRules refresh caches when catalog reloads custom packages`() {
        val customSkillId = "custom_audit:skill_rune_lore"
        val customEdgeId = "custom_audit:edge_runemaster"
        val customHindranceId = "custom_audit:hind_rune_cursed"

        assertNull(SwadeMagicRules.traditionForEdge(customEdgeId))
        assertFalse(customSkillId in SwadeMagicRules.ALL_ARCANE_SKILL_IDS)
        assertFalse(customHindranceId in SwadeConflictRules.conflictingHindranceIdsForEdge(customEdgeId))

        val pkg = CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = "custom_audit",
                name = "Audit World",
                badgeText = "Audit",
                badgeColorHex = "#6A1B9A",
                enabled = true
            ),
            skills = listOf(
                SwadeSkillDef(
                    id = customSkillId,
                    nameRu = "Знание рун",
                    nameEn = "Rune Lore",
                    linkedAttribute = SwadeAttribute.SMARTS,
                    descriptionRu = "Руническая магия."
                )
            ),
            hindrances = listOf(
                SwadeHindranceDef(
                    id = customHindranceId,
                    groupId = customHindranceId,
                    nameRu = "Проклятие рун",
                    nameEn = "Rune Curse",
                    level = HindranceSeverity.MINOR,
                    descriptionRu = "Несовместимо с рунами.",
                    conflictsWithIds = listOf(customEdgeId)
                )
            ),
            edges = listOf(
                SwadeEdgeDef(
                    id = customEdgeId,
                    nameRu = "Мастер рун",
                    nameEn = "Runemaster",
                    category = EdgeCategory.POWER,
                    reqSummaryRu = "Новичок, Дух d6",
                    descriptionRu = "Даёт мистический дар рун.",
                    arcaneTradition = CustomArcaneTraditionDef(
                        skillId = customSkillId,
                        startingPowers = 2,
                        startingPp = 12,
                        nameRu = "Руны",
                        nameEn = "Runes"
                    )
                )
            )
        )

        SwadeCatalog.reloadWithCustomPackages(listOf(pkg), emptySet())

        val tradition = SwadeMagicRules.traditionForEdge(customEdgeId)
        assertNotNull(tradition)
        assertEquals(customSkillId, tradition!!.skillId)
        assertEquals(12, tradition.startingPp)
        assertTrue(customSkillId in SwadeMagicRules.ALL_ARCANE_SKILL_IDS)
        assertFalse(
            SwadeMagicRules.isArcaneSkillUnlocked(
                SwadeCharacter(name = "Без дара"),
                customSkillId
            )
        )
        assertTrue(
            SwadeMagicRules.isArcaneSkillUnlocked(
                SwadeCharacter(name = "Рунный маг", edgeIds = listOf(customEdgeId)),
                customSkillId
            )
        )

        assertTrue(customHindranceId in SwadeConflictRules.conflictingHindranceIdsForEdge(customEdgeId))
        assertTrue(customEdgeId in SwadeConflictRules.conflictingEdgeIdsForHindrance(customHindranceId))
        assertNotNull(
            SwadeConflictRules.edgeConflictReason(
                edgeId = customEdgeId,
                character = SwadeCharacter(hindrances = listOf(customHindranceId)),
                lang = AppLanguage.RU
            )
        )

        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())

        assertNull(SwadeMagicRules.traditionForEdge(customEdgeId))
        assertFalse(customSkillId in SwadeMagicRules.ALL_ARCANE_SKILL_IDS)
        assertFalse(customHindranceId in SwadeConflictRules.conflictingHindranceIdsForEdge(customEdgeId))
        assertFalse(customEdgeId in SwadeConflictRules.conflictingEdgeIdsForHindrance(customHindranceId))
    }
}
