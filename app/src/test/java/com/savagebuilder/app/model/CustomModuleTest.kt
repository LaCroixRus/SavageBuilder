package com.savagebuilder.app.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.data.LocalizationCatalog
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomModuleTest {

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        SwadeCatalog.init(context)
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        tempDir = Files.createTempDirectory("custom_module_test").toFile()
    }

    @After
    fun tearDown() {
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        tempDir.deleteRecursively()
    }

    @Test
    fun `sample Test World JSONC module parses cleanly with expected metadata and item counts`() {
        val preview = CustomModuleParser.parsePreview(
            rawSource = CustomModuleTemplates.sampleModuleJsonc(),
            fileNameHint = "test_world.jsonc",
            lang = AppLanguage.RU
        )

        assertTrue("Expected valid Test World preview: ${preview.errorMessage}", preview.isValid)
        assertEquals(CustomModuleImportFormat.UNIFIED_PACKAGE, preview.format)
        assertEquals("Тестовый мир", preview.suggestedName)
        assertEquals("TestW", preview.suggestedBadgeText)
        assertEquals("#7B1FA2", preview.suggestedBadgeColorHex)
        assertEquals(1, preview.counts.ancestries)
        assertEquals(1, preview.counts.skills)
        assertEquals(1, preview.counts.hindrances)
        assertEquals(1, preview.counts.edges)
        assertEquals(1, preview.counts.gear)
        assertEquals(1, preview.counts.powers)
        assertEquals(6, preview.counts.total)

        val pkg = preview.pkg!!
        assertEquals("custom_test_world", pkg.metadata.id)
        assertEquals("custom_test_world:race_sylph", pkg.ancestries.first().id)
        assertEquals("custom_test_world:skill_resonance", pkg.skills.first().id)
        assertEquals("custom_test_world:edge_harmonic_weaver", pkg.edges.first().id)
        assertNotNull(pkg.edges.first().arcaneTradition)

        val allTemplateTexts = listOf(
            CustomModuleTemplates.userGuideText(AppLanguage.RU),
            CustomModuleTemplates.userGuideText(AppLanguage.EN),
            CustomModuleTemplates.aiPromptAndSchema(AppLanguage.RU),
            CustomModuleTemplates.aiPromptAndSchema(AppLanguage.EN),
            CustomModuleTemplates.sampleModuleJsonc()
        ).joinToString("\n")
        assertFalse(allTemplateTexts.contains("Art Deco", ignoreCase = true))
        assertFalse(allTemplateTexts.contains("шильдик", ignoreCase = true))
        assertFalse(allTemplateTexts.contains("эвтерп", ignoreCase = true))
        assertFalse(allTemplateTexts.contains("euterpe", ignoreCase = true))
        assertFalse(allTemplateTexts.contains("evtrp", ignoreCase = true))

        val promptRu = CustomModuleTemplates.aiPromptAndSchema(AppLanguage.RU)
        assertTrue(promptRu.contains("язык автора запроса", ignoreCase = true))
        assertTrue(promptRu.contains("дополнительный вопрос", ignoreCase = true))

        val promptEn = CustomModuleTemplates.aiPromptAndSchema(AppLanguage.EN)
        assertTrue(promptEn.contains("language of the requester", ignoreCase = true))
        assertTrue(promptEn.contains("follow-up question", ignoreCase = true))
    }

    @Test
    fun `standalone category arrays and single objects auto-detect and support manual override`() {
        val standaloneGearArray = """
            [
              {
                "id": "plasma_dagger",
                "nameRu": "Плазменный кинжал",
                "nameEn": "Plasma Dagger",
                "category": "melee",
                "cost": 400,
                "weightKg": 0.7,
                "damageRu": "Сил+d6",
                "damageEn": "Str+d6",
                "ap": 4,
                "descriptionRu": "Режет броню.",
                "descriptionEn": "Cuts armor."
              }
            ]
        """.trimIndent()

        val preview = CustomModuleParser.parsePreview(
            rawSource = standaloneGearArray,
            fileNameHint = "cyber_weapons.jsonc",
            lang = AppLanguage.EN
        )

        assertTrue("Expected valid standalone gear preview: ${preview.errorMessage}", preview.isValid)
        assertEquals(CustomModuleImportFormat.SINGLE_CATEGORY, preview.format)
        assertEquals(CustomModuleCategory.GEAR, preview.detectedCategory)
        assertEquals(1, preview.counts.gear)
        assertEquals(1, preview.counts.total)

        val singleEdgeObj = """
            {
              "id": "custom_duelist",
              "nameRu": "Дуэлянт",
              "category": "combat",
              "reqSummaryRu": "Новичок",
              "descriptionRu": "+1 к Защите клинком."
            }
        """.trimIndent()
        val forcedPreview = CustomModuleParser.parsePreview(
            rawSource = singleEdgeObj,
            fileNameHint = "duelist.json",
            forcedCategory = CustomModuleCategory.EDGES,
            lang = AppLanguage.RU
        )
        assertTrue(forcedPreview.isValid)
        assertEquals(CustomModuleCategory.EDGES, forcedPreview.detectedCategory)
        assertEquals(1, forcedPreview.counts.edges)

        val emptyPreview = CustomModuleParser.parsePreview("   ", lang = AppLanguage.EN)
        assertFalse(emptyPreview.isValid)
        assertNotNull(emptyPreview.errorMessage)

        val invalidJsonPreview = CustomModuleParser.parsePreview("{not valid json", lang = AppLanguage.EN)
        assertFalse(invalidJsonPreview.isValid)
        assertNotNull(invalidJsonPreview.errorMessage)

        val unknownObjectPreview = CustomModuleParser.parsePreview("""[{"foo": "bar"}]""", lang = AppLanguage.EN)
        assertFalse(unknownObjectPreview.isValid)
        assertNotNull(unknownObjectPreview.errorMessage)
    }

    @Test
    fun `namespace protection prevents core ID hijacking and remaps internal cross-references`() {
        val raw = """
            {
              "module": {
                "id": "starlight",
                "name": "Starlight",
                "badgeText": "Strlt",
                "badgeColorHex": "#1E88E5"
              },
              "abilities": [
                {
                  "id": "swade_core:ability_star_born",
                  "nameRu": "Звёздная кровь",
                  "descriptionRu": "Даёт особую способность.",
                  "origin": "racial",
                  "polarity": "positive",
                  "costPointsLabel": "2 п."
                }
              ],
              "skills": [
                {
                  "id": "astro_nav",
                  "nameRu": "Астронавигация",
                  "linkedAttribute": "swade_core:attr_smarts",
                  "isCore": false,
                  "descriptionRu": "Полёты между звёздами."
                }
              ],
              "edges": [
                {
                  "id": "swade_core:edge_pilot_ace",
                  "nameRu": "Звёздный ас",
                  "category": "professional",
                  "requirements": [
                    { "type": "skill", "skillId": "astro_nav", "minDie": 8 },
                    { "type": "skill", "skillId": "swade_core:skill_notice", "minDie": 6 }
                  ],
                  "reqSummaryRu": "Астронавигация d8+, Внимание d6+",
                  "descriptionRu": "+2 к астронавигации."
                }
              ],
              "ancestries": [
                {
                  "id": "void_kin",
                  "nameRu": "Дети пустоты",
                  "summaryRu": "Рождённые в космосе.",
                  "skillStarts": {
                    "astro_nav": 6,
                    "swade_core:skill_notice": 6
                  },
                  "racialEdgeIds": ["swade_core:edge_pilot_ace"],
                  "abilities": [
                    {
                      "abilityId": "swade_core:ability_star_born",
                      "nameRu": "Звёздная кровь",
                      "descriptionRu": "Адаптация к невесомости.",
                      "polarity": "positive"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val preview = CustomModuleParser.parsePreview(raw, lang = AppLanguage.EN)
        assertTrue("Expected valid package: ${preview.errorMessage}", preview.isValid)
        val pkg = preview.pkg!!

        assertEquals("custom_starlight", pkg.metadata.id)
        val ability = pkg.abilities.single()
        val skill = pkg.skills.single()
        val edge = pkg.edges.single()
        val ancestry = pkg.ancestries.single()

        assertEquals("custom_starlight:ability_star_born", ability.id)
        assertEquals("custom_starlight:astro_nav", skill.id)
        assertEquals("custom_starlight:edge_pilot_ace", edge.id)
        assertEquals("custom_starlight:void_kin", ancestry.id)

        // Internal refs remapped; core refs preserved
        val reqSkillIds = edge.requirements.filterIsInstance<EdgeRequirement.SkillReq>().map { it.skillId }
        assertTrue(skill.id in reqSkillIds)
        assertTrue("swade_core:skill_notice" in reqSkillIds)

        assertTrue(ancestry.skillStarts.containsKey(skill.id))
        assertTrue(ancestry.skillStarts.containsKey("swade_core:skill_notice"))
        assertEquals(listOf(edge.id), ancestry.racialEdgeIds)
        assertEquals(ability.id, ancestry.abilities.single().abilityId)
        assertTrue(preview.warnings.isNotEmpty())
    }

    @Test
    fun `badge sanitization, hex normalization, and contrast ink calculation behave accurately`() {
        assertEquals("TestW", CustomBadgeColors.sanitizeBadgeText("  TestW  "))
        assertEquals("123456", CustomBadgeColors.sanitizeBadgeText("1234567890"))
        assertEquals("A B C", CustomBadgeColors.sanitizeBadgeText("A   B   C"))

        assertEquals("#7B1FA2", CustomBadgeColors.normalizeHexColor("7b1fa2"))
        assertEquals("#D4AF37", CustomBadgeColors.normalizeHexColor("  #d4af37 "))
        assertNull(CustomBadgeColors.normalizeHexColor("#123"))
        assertNull(CustomBadgeColors.normalizeHexColor("zzzzzz"))

        // Light backgrounds -> dark ink; dark backgrounds -> light ink
        assertTrue(CustomBadgeColors.isLightColor("#D4AF37"))
        assertTrue(CustomBadgeColors.isLightColor("#FFFFFF"))
        assertFalse(CustomBadgeColors.isLightColor("#7B1FA2"))
        assertFalse(CustomBadgeColors.isLightColor("#1A1A2E"))

        assertEquals(0xFF171411L, CustomBadgeColors.contrastInkLong("#D4AF37"))
        assertEquals(0xFFFFFBF2L, CustomBadgeColors.contrastInkLong("#7B1FA2"))
    }

    @Test
    fun `repository CRUD lifecycle updates manifest, catalog snapshot, badges, and disabled IDs`() = runBlocking {
        val repo = CustomModuleRepository(tempDir)
        val preview = CustomModuleParser.parsePreview(CustomModuleTemplates.sampleModuleJsonc())
        val parsedPkg = preview.pkg!!

        val imported = repo.importModule(
            parsedPackage = parsedPkg,
            name = "Хроники мира",
            badgeText = "TestW",
            badgeColorHex = "#7B1FA2"
        ).getOrThrow()

        assertEquals("Хроники мира", imported.name)
        assertEquals("TestW", imported.badgeText)
        assertTrue(imported.enabled)
        assertEquals(1, repo.modules.value.size)

        // Sync snapshot into SwadeCatalog
        var snapshot = repo.loadCatalogSnapshot()
        SwadeCatalog.reloadWithCustomPackages(snapshot.enabledPackages, snapshot.disabledItemIds)

        assertNotNull(SwadeCatalog.ancestryByIdOrNull("custom_test_world:race_sylph"))
        assertEquals("TestW", SwadeCatalog.badgeForItem("custom_test_world:race_sylph")?.badgeText)
        assertEquals("#7B1FA2", SwadeCatalog.badgeForItem("custom_test_world:gear_chorus_rapier")?.badgeColorHex)
        assertFalse(SwadeCatalog.isKnownDisabledItemId("custom_test_world:race_sylph"))

        // Disable module -> items leave active catalog and move into disabledItemIds
        repo.setModuleEnabled(imported.id, enabled = false).getOrThrow()
        assertFalse(repo.modules.value.single().enabled)

        snapshot = repo.loadCatalogSnapshot()
        SwadeCatalog.reloadWithCustomPackages(snapshot.enabledPackages, snapshot.disabledItemIds)

        assertNull(SwadeCatalog.ancestryByIdOrNull("custom_test_world:race_sylph"))
        assertNull(SwadeCatalog.badgeForItem("custom_test_world:race_sylph"))
        assertTrue(SwadeCatalog.isKnownDisabledItemId("custom_test_world:race_sylph"))
        assertTrue(SwadeCatalog.isKnownDisabledItemId("custom_test_world:edge_harmonic_weaver"))

        // Update metadata and re-enable
        val updated = repo.updateModuleMetadata(
            moduleId = imported.id,
            name = "Тестовый мир v2",
            badgeText = "TstW2",
            badgeColorHex = "#00897B"
        ).getOrThrow()
        assertEquals("Тестовый мир v2", updated.name)
        assertEquals("TstW2", updated.badgeText)
        assertEquals("#00897B", updated.badgeColorHex)

        repo.setModuleEnabled(imported.id, enabled = true).getOrThrow()
        snapshot = repo.loadCatalogSnapshot()
        SwadeCatalog.reloadWithCustomPackages(snapshot.enabledPackages, snapshot.disabledItemIds)

        val updatedBadge = SwadeCatalog.badgeForItem("custom_test_world:power_harmonic_lance")
        assertNotNull(updatedBadge)
        assertEquals("TstW2", updatedBadge?.badgeText)
        assertEquals("#00897B", updatedBadge?.badgeColorHex)

        // Delete module -> removed from manifest and disk
        repo.deleteModule(imported.id).getOrThrow()
        assertTrue(repo.modules.value.isEmpty())
        snapshot = repo.loadCatalogSnapshot()
        assertTrue(snapshot.enabledPackages.isEmpty())
        assertTrue(snapshot.disabledItemIds.isEmpty())
    }

    @Test
    fun `disabled module IDs on characters are preserved while unknown bogus IDs are sanitized`() {
        val samplePkg = CustomModuleParser.parsePreview(
            CustomModuleTemplates.sampleModuleJsonc()
        ).pkg!!

        SwadeCatalog.reloadWithCustomPackages(listOf(samplePkg), emptySet())

        val character = SwadeCharacter(
            id = "char_test_world_1",
            name = "Лира",
            ancestryId = "custom_test_world:race_sylph",
            skills = mapOf(
                "swade_core:skill_notice" to 6L,
                "custom_test_world:skill_resonance" to 8L
            ),
            hindrances = listOf("custom_test_world:hindrance_ether_echo_minor"),
            edgeIds = listOf("custom_test_world:edge_harmonic_weaver"),
            gearIds = listOf("custom_test_world:gear_chorus_rapier"),
            powerIds = listOf("custom_test_world:power_harmonic_lance")
        )
        val rawJson = CharacterJsonSerializer.toJson(character, lang = AppLanguage.RU)

        // Simulate module disabled: items are in disabledItemIds, not active catalog
        SwadeCatalog.reloadWithCustomPackages(
            packages = emptyList(),
            disabledIds = samplePkg.allItemIds()
        )

        val restoredWithDisabledCheck = CharacterJsonSerializer.fromJson(
            rawJson = rawJson,
            lang = AppLanguage.RU,
            preserveUnresolvedCatalogIds = false
        ).getOrThrow()

        assertEquals("custom_test_world:race_sylph", restoredWithDisabledCheck.ancestryId)
        assertEquals(8L, restoredWithDisabledCheck.skills["custom_test_world:skill_resonance"])
        assertTrue("custom_test_world:hindrance_ether_echo_minor" in restoredWithDisabledCheck.hindrances)
        assertTrue("custom_test_world:edge_harmonic_weaver" in restoredWithDisabledCheck.edgeIds)
        assertTrue("custom_test_world:gear_chorus_rapier" in restoredWithDisabledCheck.gearIds)
        assertTrue("custom_test_world:power_harmonic_lance" in restoredWithDisabledCheck.powerIds)

        // Simulate local file reload after module deletion (preserveUnresolvedCatalogIds = true)
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        val restoredPreserved = CharacterJsonSerializer.fromJson(
            rawJson = rawJson,
            lang = AppLanguage.RU,
            preserveUnresolvedCatalogIds = true
        ).getOrThrow()
        assertEquals("custom_test_world:race_sylph", restoredPreserved.ancestryId)
        assertTrue("custom_test_world:edge_harmonic_weaver" in restoredPreserved.edgeIds)

        // Bogus unknown IDs without preserve flag must still be sanitized
        val bogusJson = """
            {
              "name": "Bogus",
              "ancestryId": "bogus:unknown_race",
              "skills": { "bogus:fake_skill": 8, "swade_core:skill_notice": 6 },
              "hindrances": ["bogus:fake_hindrance"],
              "edgeIds": ["bogus:fake_edge"],
              "gearIds": ["bogus:fake_gear"],
              "powerIds": ["bogus:fake_power"]
            }
        """.trimIndent()
        val sanitizedResult = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = bogusJson,
            lang = AppLanguage.EN,
            preserveUnresolvedCatalogIds = false
        ).getOrThrow()
        val sanitized = sanitizedResult.character

        assertEquals("bogus:unknown_race", sanitized.ancestryId)
        assertTrue(sanitizedResult.warnings.isNotEmpty())
        assertFalse(sanitized.skills.containsKey("bogus:fake_skill"))
        assertTrue(sanitized.hindrances.isEmpty())
        assertTrue(sanitized.edgeIds.isEmpty())
        assertTrue(sanitized.gearIds.isEmpty())
        assertTrue(sanitized.powerIds.isEmpty())
    }

    @Test
    fun `generalized rule hooks evaluate custom magic, natural weapons, ammo, and conflicts`() {
        val customModuleJsonc = """
            {
              "module": {
                "id": "custom_aether",
                "name": "Aether",
                "badgeText": "Aethr",
                "badgeColorHex": "#D4AF37"
              },
              "skills": [
                {
                  "id": "custom_aether:skill_aethercraft",
                  "nameRu": "Эфиромантия",
                  "nameEn": "Aethercraft",
                  "linkedAttribute": "swade_core:attr_smarts",
                  "isCore": false,
                  "descriptionRu": "Магия эфира."
                }
              ],
              "ancestries": [
                {
                  "id": "custom_aether:race_draconian",
                  "nameRu": "Драконид",
                  "nameEn": "Draconian",
                  "summaryRu": "Чешуйчатый воин.",
                  "abilities": [
                    {
                      "abilityId": "custom_aether:ability_tail_blade",
                      "nameRu": "Хвостовой клинок",
                      "nameEn": "Tail Blade",
                      "descriptionRu": "Естественное оружие.",
                      "polarity": "positive",
                      "naturalWeaponDamageRu": "Сил+d8",
                      "naturalWeaponDamageEn": "Str+d8"
                    }
                  ]
                }
              ],
              "hindrances": [
                {
                  "id": "custom_aether:hindrance_arcane_allergy_minor",
                  "groupId": "custom_aether:hindrance_arcane_allergy",
                  "nameRu": "Аллергия на эфир",
                  "nameEn": "Aether Allergy",
                  "level": "minor",
                  "descriptionRu": "Отторгает магию.",
                  "conflictsWithIds": ["custom_aether:edge_aether_mage"]
                }
              ],
              "edges": [
                {
                  "id": "custom_aether:edge_aether_mage",
                  "nameRu": "Маг эфира",
                  "nameEn": "Aether Mage",
                  "category": "power",
                  "requirements": [{ "type": "rank", "minRank": "novice" }],
                  "reqSummaryRu": "Новичок",
                  "descriptionRu": "Открывает Эфиромантию и даёт 15 ПС.",
                  "arcaneTradition": {
                    "skillId": "custom_aether:skill_aethercraft",
                    "startingPowers": 4,
                    "startingPp": 15,
                    "nameRu": "Магия эфира",
                    "nameEn": "Aether Magic"
                  }
                }
              ],
              "gear": [
                {
                  "id": "custom_aether:gear_aether_cell",
                  "nameRu": "Эфирная ячейка (12 шт.)",
                  "nameEn": "Aether Cell (12)",
                  "category": "ammo",
                  "cost": 40,
                  "weightKg": 0.4,
                  "descriptionRu": "Заряд для эфирострела.",
                  "groupRu": "Боеприпасы",
                  "ammoPackSize": 12
                },
                {
                  "id": "custom_aether:gear_aether_carbine",
                  "nameRu": "Эфирный карабин",
                  "nameEn": "Aether Carbine",
                  "category": "ranged",
                  "cost": 600,
                  "weightKg": 3.0,
                  "damageRu": "2d8",
                  "rangeRu": "20/40/80",
                  "shots": 12,
                  "descriptionRu": "Стреляет эфирными зарядами.",
                  "groupRu": "Оружие",
                  "ammoGearIds": ["custom_aether:gear_aether_cell"]
                }
              ]
            }
        """.trimIndent()

        val preview = CustomModuleParser.parsePreview(customModuleJsonc)
        assertTrue(preview.isValid)
        SwadeCatalog.reloadWithCustomPackages(listOf(preview.pkg!!), emptySet())

        // 1. Custom Arcane Tradition unlocks skill, grants starting PP & power limit
        val baseChar = SwadeCharacter(
            ancestryId = "custom_aether:race_draconian",
            edgeIds = listOf("custom_aether:edge_aether_mage")
        )
        assertTrue("custom_aether:skill_aethercraft" in SwadeMagicRules.ALL_ARCANE_SKILL_IDS)
        assertTrue(SwadeMagicRules.isArcaneSkillUnlocked(baseChar, "custom_aether:skill_aethercraft"))
        assertEquals(4, SwadeMagicRules.powerLimit(baseChar))
        assertEquals(15, SwadeCalculator.calculateDerivedStats(baseChar).maxPowerPoints)

        // 2. Natural weapon from custom racial ability
        val naturals = SwadeNaturalWeapons.forCharacter(baseChar)
        assertEquals(1, naturals.size)
        assertEquals("Хвостовой клинок", naturals.first().nameRu)
        assertEquals("Сил+d8", naturals.first().damageRu)
        assertEquals("Str+d8", naturals.first().damageEn)

        // 3. Custom ammo link and pack size
        assertEquals(12, SwadeAmmoRules.ammoPackSize("custom_aether:gear_aether_cell"))
        val ammoReq = SwadeAmmoRules.requirementForWeapon("custom_aether:gear_aether_carbine", AppLanguage.EN)
        assertNotNull(ammoReq)
        assertEquals(listOf("custom_aether:gear_aether_cell"), ammoReq?.ammoGearIds)

        // 4. Bidirectional conflict detection
        val conflictWithEdge = SwadeConflictRules.hindranceConflictReason(
            hindranceId = "custom_aether:hindrance_arcane_allergy_minor",
            character = baseChar,
            lang = AppLanguage.EN
        )
        assertNotNull(conflictWithEdge)

        val charWithHindrance = SwadeCharacter(
            hindrances = listOf("custom_aether:hindrance_arcane_allergy_minor")
        )
        val conflictWithHindrance = SwadeConflictRules.edgeConflictReason(
            edgeId = "custom_aether:edge_aether_mage",
            character = charWithHindrance,
            lang = AppLanguage.EN
        )
        assertNotNull(conflictWithHindrance)
    }
}
