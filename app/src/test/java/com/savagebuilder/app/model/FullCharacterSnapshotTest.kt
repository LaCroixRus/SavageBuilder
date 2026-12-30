package com.savagebuilder.app.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.CustomModuleManifestCodec
import com.savagebuilder.app.data.CustomModuleRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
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
class FullCharacterSnapshotTest {

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var charRepo: CharacterRepository
    private lateinit var moduleRepo: CustomModuleRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SwadeCatalog.init(context)
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        tempDir = Files.createTempDirectory("full_snapshot_test").toFile()
        charRepo = CharacterRepository(File(tempDir, "chars"), File(tempDir, "shared"))
        moduleRepo = CustomModuleRepository(
            modulesDir = File(tempDir, "modules"),
            appContext = context,
            seedBuiltinLocalization = false
        )
    }

    @After
    fun tearDown() {
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        tempDir.deleteRecursively()
    }

    private fun buildBrkwldPackage(
        skillMod: Int = 1,
        edgeParryMod: Double = 2.0,
        powerPp: Int = 4,
        weaponDamageRu: String = "3d6"
    ): CustomModulePackage {
        val modId = "brkwld_mod"
        val ammoId = "$modId:ammo_plasma"
        val weaponId = "$modId:weapon_plasma_rifle"
        val armorId = "$modId:armor_scrap"
        val powerId = "$modId:power_rift"
        val skillId = "$modId:skill_tech"
        val edgeId = "$modId:edge_wastelander"
        val hindId = "$modId:hind_radiated"
        val abId = "$modId:ab_mutant"
        val raceId = "$modId:race_mutant"

        return CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = modId,
                name = "Broken World",
                badgeText = "BRKWLD",
                badgeColorHex = "#000000",
                enabled = true
            ),
            abilities = listOf(
                SwadeAbilityDef(
                    id = abId,
                    nameRu = "Мутация",
                    nameEn = "Mutation",
                    origin = "custom",
                    polarity = "positive",
                    maxRepeats = 1,
                    costPointsLabel = "+2",
                    effects = listOf(StatEffect(key = "derived:pace", operator = "add", value = 1.0)),
                    descriptionRu = "Ускоренный шаг +1",
                    descriptionEn = "Pace +1"
                )
            ),
            ancestries = listOf(
                SwadeAncestry(
                    id = raceId,
                    nameRu = "Мутант Пустоши",
                    nameEn = "Wasteland Mutant",
                    summaryRu = "Выживший в зоне разлома",
                    summaryEn = "Rift survivor",
                    abilities = listOf(
                        RacialAbilityEntry(
                            abilityId = abId,
                            nameRu = "Мутация",
                            nameEn = "Mutation",
                            descriptionRu = "Ускоренный шаг +1",
                            descriptionEn = "Pace +1",
                            polarity = "positive",
                            costPoints = 2
                        )
                    )
                )
            ),
            skills = listOf(
                SwadeSkillDef(
                    id = skillId,
                    nameRu = "Реликты",
                    nameEn = "Relics",
                    linkedAttribute = SwadeAttribute.SMARTS,
                    isCore = false,
                    descriptionRu = "Работа с древними устройствами.",
                    descriptionEn = "Operate ancient tech."
                )
            ),
            hindrances = listOf(
                SwadeHindranceDef(
                    id = hindId,
                    groupId = "$modId:group_radiated",
                    nameRu = "Облучённый",
                    nameEn = "Radiated",
                    level = HindranceSeverity.MINOR,
                    descriptionRu = "Фонит в темноте.",
                    descriptionEn = "Glows in the dark."
                )
            ),
            edges = listOf(
                SwadeEdgeDef(
                    id = edgeId,
                    nameRu = "Закалка Пустоши",
                    nameEn = "Wasteland Grit",
                    category = EdgeCategory.COMBAT,
                    effects = listOf(StatEffect(key = "derived:parry", operator = "add", value = edgeParryMod)),
                    reqSummaryRu = "—",
                    reqSummaryEn = "—",
                    descriptionRu = "Защита +${edgeParryMod.toInt()}.",
                    descriptionEn = "Parry +${edgeParryMod.toInt()}."
                )
            ),
            powers = listOf(
                SwadePowerDef(
                    id = powerId,
                    nameRu = "Разлом",
                    nameEn = "Rift",
                    rank = SwadeRank.NOVICE,
                    ppCost = powerPp,
                    ppCostLabel = "$powerPp",
                    rangeRu = "Смекалка",
                    durationRu = "Мгновенно",
                    requirementsRu = "—",
                    isCombat = true,
                    damageRu = "2d8",
                    summaryRu = "Энергетический разлом",
                    descriptionRu = "Открывает мини-разлом.",
                    rangeEn = "Smarts",
                    durationEn = "Instant",
                    requirementsEn = "—",
                    damageEn = "2d8",
                    summaryEn = "Energy rift",
                    descriptionEn = "Opens a mini rift."
                )
            ),
            gear = listOf(
                SwadeGearDef(
                    id = ammoId,
                    nameRu = "Плазменные батареи",
                    nameEn = "Plasma Cells",
                    category = GearCategory.AMMO,
                    cost = 40,
                    weightKg = 0.5,
                    descriptionRu = "Батареи для плазменной винтовки.",
                    descriptionEn = "Cells for plasma rifle.",
                    ammoPackSize = 10
                ),
                SwadeGearDef(
                    id = weaponId,
                    nameRu = "Плазменная винтовка",
                    nameEn = "Plasma Rifle",
                    category = GearCategory.RANGED,
                    cost = 500,
                    weightKg = 4.0,
                    descriptionRu = "Реликтовая винтовка.",
                    descriptionEn = "Relic rifle.",
                    damageRu = weaponDamageRu,
                    damageEn = weaponDamageRu,
                    rangeRu = "20/40/80",
                    rangeEn = "20/40/80",
                    shots = 10,
                    ammoGearIds = listOf(ammoId),
                    handedness = GearHandedness.TWO_HANDED
                ),
                SwadeGearDef(
                    id = armorId,
                    nameRu = "Броня из хлама",
                    nameEn = "Scrap Armor",
                    category = GearCategory.ARMOR,
                    cost = 150,
                    weightKg = 6.0,
                    effects = listOf(StatEffect(key = "derived:armor", operator = "add", value = 3.0)),
                    descriptionRu = "Усиленная броня +3.",
                    descriptionEn = "Reinforced armor +3."
                )
            )
        )
    }

    private fun buildDeadlandsPackage(): CustomModulePackage {
        val modId = "ddlnd_mod"
        return CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = modId,
                name = "Dead Lands",
                badgeText = "DDLND",
                badgeColorHex = "#FFD54F",
                enabled = true
            ),
            hindrances = listOf(
                SwadeHindranceDef(
                    id = "$modId:hind_cursed",
                    groupId = "$modId:group_cursed",
                    nameRu = "Проклятый стрелок",
                    nameEn = "Cursed Gunslinger",
                    level = HindranceSeverity.MAJOR,
                    descriptionRu = "Тени преследуют героя.",
                    descriptionEn = "Shadows follow the hero."
                )
            )
        )
    }

    private fun buildThirdPartyAncestryPackage(): CustomModulePackage {
        val modId = "user_custom_race"
        val abId = "$modId:ab_wings"
        return CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = modId,
                name = "My Homebrew Race",
                badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
                enabled = true
            ),
            abilities = listOf(
                SwadeAbilityDef(
                    id = abId,
                    nameRu = "Крылья",
                    nameEn = "Wings",
                    origin = "custom",
                    polarity = "positive",
                    maxRepeats = 1,
                    costPointsLabel = "+2",
                    descriptionRu = "Полёт.",
                    descriptionEn = "Flight."
                )
            ),
            ancestries = listOf(
                SwadeAncestry(
                    id = "$modId:race_winged",
                    nameRu = "Крылатый",
                    nameEn = "Winged Folk",
                    summaryRu = "Собран в редакторе.",
                    summaryEn = "Built in editor.",
                    abilities = listOf(
                        RacialAbilityEntry(
                            abilityId = abId,
                            nameRu = "Крылья",
                            nameEn = "Wings",
                            descriptionRu = "Полёт.",
                            descriptionEn = "Flight.",
                            polarity = "positive",
                            costPoints = 2
                        )
                    )
                )
            )
        )
    }

    @Test
    fun finalizedHeroWithCoreAndMultipleModulesExportsAndImportsWithOriginalBadges() = runBlocking {
        val brkwld = buildBrkwldPackage()
        val ddlnd = buildDeadlandsPackage()
        val thirdParty = buildThirdPartyAncestryPackage()
        SwadeCatalog.reloadWithCustomPackages(listOf(brkwld, ddlnd, thirdParty), emptySet())

        val hero = SwadeCharacter(
            id = "hero-portable",
            name = "Stalker",
            isFinalized = true,
            ancestryId = "user_custom_race:race_winged",
            agilityDie = 8L,
            smartsDie = 6L,
            spiritDie = 6L,
            strengthDie = 6L,
            vigorDie = 6L,
            skills = mapOf(
                "swade_core:skill_shooting" to 8L,
                "brkwld_mod:skill_tech" to 6L
            ),
            hindrances = listOf("ddlnd_mod:hind_cursed", "brkwld_mod:hind_radiated"),
            edgeIds = listOf("swade_core:edge_arcane_background_magic", "brkwld_mod:edge_wastelander"),
            powerIds = listOf("swade_core:power_bolt", "brkwld_mod:power_rift"),
            gearIds = listOf("brkwld_mod:weapon_plasma_rifle", "brkwld_mod:ammo_plasma", "brkwld_mod:armor_scrap"),
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "inv-plasma",
                    catalogGearId = "brkwld_mod:weapon_plasma_rifle",
                    quantity = 1,
                    loadedAmmo = 8,
                    loadedAmmoTypeId = "brkwld_mod:ammo_plasma"
                ),
                InventoryEntry(
                    uid = "inv-armor",
                    catalogGearId = "brkwld_mod:armor_scrap",
                    quantity = 1
                )
            )
        )

        val exportedJson = charRepo.exportToJson(hero)
        val root = JSONObject(exportedJson)
        val snapsObj = root.getJSONObject("traitSnapshots")
        assertTrue("Finalized export must include core power snapshot", snapsObj.getJSONArray("powers").toString().contains("swade_core:power_bolt"))
        assertTrue("Finalized export must include custom weapon + transitive ammo", snapsObj.getJSONArray("gear").toString().contains("brkwld_mod:ammo_plasma"))
        assertTrue("Finalized export must include core skill snapshot", snapsObj.getJSONArray("skills").toString().contains("swade_core:skill_shooting"))

        // Clear all custom modules (simulate new device without modules installed)
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())

        val importResult = charRepo.importFromJsonWithWarnings(exportedJson).getOrThrow()
        val imported = importResult.character
        assertTrue("No conflicts when custom modules are absent and core matches", importResult.importResolution.traitConflicts.isEmpty())

        // Resolve definitions via embedded snapshots
        assertEquals("Winged Folk", SwadeCatalog.effectiveAncestryOrNull(imported)?.nameEn)
        assertEquals("Relics", SwadeCatalog.resolveSkill(imported, "brkwld_mod:skill_tech")?.nameEn)
        assertEquals("Cursed Gunslinger", SwadeCatalog.resolveHindrance(imported, "ddlnd_mod:hind_cursed")?.nameEn)
        assertEquals("Wasteland Grit", SwadeCatalog.resolveEdge(imported, "brkwld_mod:edge_wastelander")?.nameEn)
        assertEquals("Rift", SwadeCatalog.resolvePower(imported, "brkwld_mod:power_rift")?.nameEn)
        assertEquals("Plasma Rifle", SwadeCatalog.resolveGear(imported, "brkwld_mod:weapon_plasma_rifle")?.nameEn)
        assertEquals("Plasma Cells", SwadeCatalog.resolveGear(imported, "brkwld_mod:ammo_plasma")?.nameEn)

        // Derived stats still reflect embedded bonuses (Parry +2 from edge, Armor +3 from scrap armor)
        val derived = SwadeCalculator.calculateDerivedStats(imported)
        assertEquals(3, derived.armor)
        assertEquals(4, derived.parry) // 2 base + 2 from Wasteland Grit

        // Source badges remain preserved and visible even when modules are missing!
        val raceBadge = SwadeCatalog.badgeForCharacterAncestry(imported)
        assertNotNull(raceBadge)
        assertEquals("3rd", raceBadge!!.badgeText)
        assertEquals(CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX, raceBadge.badgeColorHex)

        val edgeBadge = SwadeCatalog.badgeForCharacterItem(imported, "brkwld_mod:edge_wastelander")
        assertNotNull(edgeBadge)
        assertEquals("BRKWLD", edgeBadge!!.badgeText)
        assertEquals("#000000", edgeBadge.badgeColorHex)

        val hindBadge = SwadeCatalog.badgeForCharacterItem(imported, "ddlnd_mod:hind_cursed")
        assertNotNull(hindBadge)
        assertEquals("DDLND", hindBadge!!.badgeText)
        assertEquals("#FFD54F", hindBadge.badgeColorHex)

        val powerBadge = SwadeCatalog.badgeForCharacterItem(imported, "brkwld_mod:power_rift")
        assertNotNull(powerBadge)
        assertEquals("BRKWLD", powerBadge!!.badgeText)
        assertEquals("#000000", powerBadge.badgeColorHex)

        val weaponBadge = SwadeCatalog.badgeForCharacterItem(imported, "brkwld_mod:weapon_plasma_rifle")
        assertNotNull(weaponBadge)
        assertEquals("BRKWLD", weaponBadge!!.badgeText)
        assertEquals("#000000", weaponBadge.badgeColorHex)

        // Bundle count includes missing custom ancestry + skill + 2 hindrances + edge + power + 3 gear
        val missingBundle = TraitSnapshotsHelper.collectMissingEmbeddedBundle(imported)
        assertEquals(1, missingBundle.powers.size)
        assertEquals(3, missingBundle.gear.size)
        assertNotNull(missingBundle.ancestry)
    }

    @Test
    fun thirdPartyBadgeDefaultsToDarkPurpleAcrossImportManifestAndSnapshots() = runBlocking {
        assertEquals("#4A148C", CustomBadgeColors.resolveBadgeColorHex("3rd", ""))
        assertEquals("#4A148C", CustomBadgeColors.resolveBadgeColorHex("3RD", "#7B1FA2"))
        assertEquals("#4A148C", CustomBadgeColors.resolveBadgeColorHex("3rd", null))
        assertEquals("#000000", CustomBadgeColors.resolveBadgeColorHex("BRKWLD", "#000000"))
        assertEquals("#FFD54F", CustomBadgeColors.resolveBadgeColorHex("DDLND", "#FFD54F"))

        // Import module with "3rd" and legacy default #7B1FA2 -> becomes #4A148C
        val importedMeta = moduleRepo.importModule(
            parsedPackage = buildThirdPartyAncestryPackage().let {
                it.copy(metadata = it.metadata.copy(badgeColorHex = "#7B1FA2"))
            },
            name = "Imported 3rd",
            badgeText = "3rd",
            badgeColorHex = "#7B1FA2"
        ).getOrThrow()
        assertEquals("#4A148C", importedMeta.badgeColorHex)

        // Manifest codec also normalizes legacy #7B1FA2 on "3rd"
        val manifestJson = JSONArray().put(
            JSONObject()
                .put("id", "m1")
                .put("name", "Legacy 3rd")
                .put("badgeText", "3rd")
                .put("badgeColorHex", "#7B1FA2")
                .put("enabled", true)
        ).toString()
        val parsedManifest = CustomModuleManifestCodec.parseManifest(manifestJson)
        assertEquals("#4A148C", parsedManifest.first().badgeColorHex)

        // Snapshot reader normalizes missing/#7B1FA2 on "3rd" while keeping explicit custom color on named badges
        val snapJson = JSONObject()
            .put("id", "user_x:race_test")
            .put("nameRu", "Тест")
            .put("nameEn", "Test")
        val fullAncSnap = JSONObject()
            .put("ancestry", snapJson)
            .put("sourceBadgeText", "3rd")
            .put("sourceBadgeColorHex", "#7B1FA2")
        val parsedAncSnap = AncestrySnapshotHelper.fromJsonObjectSafe(
            obj = fullAncSnap,
            fallbackAncestryId = "user_x:race_test",
            warnings = mutableListOf()
        )
        assertNotNull(parsedAncSnap)
        assertEquals("#4A148C", parsedAncSnap!!.toModuleBadgeInfo()?.badgeColorHex)
    }

    @Test
    fun allySnapshotsIncludePowersAndSurfaceConflictsWithOwnerLabels() = runBlocking {
        val v1 = buildBrkwldPackage(powerPp = 4, weaponDamageRu = "3d6")
        SwadeCatalog.reloadWithCustomPackages(listOf(v1), emptySet())

        val allyChar = SwadeCharacter(
            id = "ally-mage",
            name = "Pyromancer Ally",
            ancestryId = "brkwld_mod:race_mutant",
            skills = mapOf("brkwld_mod:skill_tech" to 6L),
            edgeIds = listOf("brkwld_mod:edge_wastelander"),
            powerIds = listOf("brkwld_mod:power_rift", "swade_core:power_bolt"),
            gearIds = listOf("brkwld_mod:weapon_plasma_rifle")
        )
        val hero = SwadeCharacter(
            id = "hero-commander",
            name = "Commander",
            isFinalized = true,
            ancestryId = "swade_core:race_human",
            allies = listOf(SwadeAlly(id = "ally-slot-1", isWildCard = true, character = allyChar))
        )

        val exportedJson = charRepo.exportToJson(hero)
        val allyPowerArray = JSONObject(exportedJson)
            .getJSONArray("allies")
            .getJSONObject(0)
            .getJSONObject("character")
            .getJSONArray("powerIds")
        assertTrue("Ally JSON must persist powerIds", allyPowerArray.toString().contains("brkwld_mod:power_rift"))

        // Install a DIFFERENT local version of BRKWLD (power PP 4 vs 6, weapon 3d6 vs 4d6)
        val v2 = buildBrkwldPackage(powerPp = 6, weaponDamageRu = "4d6")
        SwadeCatalog.reloadWithCustomPackages(listOf(v2), emptySet())

        val preview = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        val powerConflict = preview.importResolution.traitConflicts.firstOrNull {
            it.category == TraitSnapshotCategory.POWER && it.itemId == "brkwld_mod:power_rift"
        }
        val gearConflict = preview.importResolution.traitConflicts.firstOrNull {
            it.category == TraitSnapshotCategory.GEAR && it.itemId == "brkwld_mod:weapon_plasma_rifle"
        }
        assertNotNull("Expected POWER conflict from ally snapshot", powerConflict)
        assertNotNull("Expected GEAR conflict from ally snapshot", gearConflict)
        assertTrue("Conflict ownerLabels should include ally name", powerConflict!!.ownerLabels.any { it.contains("Pyromancer Ally") })

        // Choosing USE_SNAPSHOT propagates to the ally and keeps embedded 3d6 / PP 4
        val importedWithSnapshot = charRepo.importFromJsonWithWarnings(
            rawJson = exportedJson,
            useEmbeddedTraitIds = setOf("brkwld_mod:power_rift", "brkwld_mod:weapon_plasma_rifle")
        ).getOrThrow().character
        val importedAlly = importedWithSnapshot.allies.single().character
        assertEquals(4, SwadeCatalog.resolvePower(importedAlly, "brkwld_mod:power_rift")?.ppCost)
        assertEquals("3d6", SwadeCatalog.resolveGear(importedAlly, "brkwld_mod:weapon_plasma_rifle")?.damageRu)
    }

    @Test
    fun draftExcludesCoreSnapshotsUntilFinalizedOrExported() {
        val draft = SwadeCharacter(
            id = "draft-1",
            name = "Draft Hero",
            isFinalized = false,
            ancestryId = "swade_core:race_human",
            skills = mapOf("swade_core:skill_shooting" to 6L),
            powerIds = listOf("swade_core:power_bolt")
        )
        val draftJson = CharacterJsonSerializer.toJson(draft, forceFullSnapshots = false)
        val draftRoot = JSONObject(draftJson)
        assertFalse("Draft should not embed core ancestry snapshot", draftRoot.has("ancestrySnapshot"))
        assertFalse("Draft should not embed core trait snapshots", draftRoot.has("traitSnapshots"))

        val finalizedJson = CharacterJsonSerializer.toJson(draft.copy(isFinalized = true), forceFullSnapshots = false)
        val finRoot = JSONObject(finalizedJson)
        assertTrue("Finalized sheet must embed core ancestry snapshot", finRoot.has("ancestrySnapshot"))
        assertTrue("Finalized sheet must embed core trait snapshots", finRoot.has("traitSnapshots"))

        val forcedExportJson = CharacterJsonSerializer.toJson(draft, forceFullSnapshots = true)
        val forcedRoot = JSONObject(forcedExportJson)
        assertTrue("Export must embed core ancestry snapshot even for draft", forcedRoot.has("ancestrySnapshot"))
        assertTrue("Export must embed core trait snapshots even for draft", forcedRoot.has("traitSnapshots"))
    }

    @Test
    fun legacyJsonWithoutPowersGearOrAllyPowerIdsLoadsCleanly() {
        val legacyJson = JSONObject()
            .put("schemaVersion", 1)
            .put("id", "legacy-1")
            .put("name", "Legacy Hero")
            .put("ancestryId", "swade_core:race_human")
            .put("allies", JSONArray().put(
                JSONObject()
                    .put("id", "ally-1")
                    .put("isWildCard", false)
                    .put("character", JSONObject().put("name", "Old Guard"))
            ))
            .toString()

        val parsed = CharacterJsonSerializer.fromJsonWithWarnings(legacyJson).getOrThrow()
        assertEquals("Legacy Hero", parsed.character.name)
        assertNull(parsed.character.traitSnapshots)
        assertTrue(parsed.character.allies.single().character.powerIds.isEmpty())
    }
}
