package com.savagebuilder.app.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.CustomModuleRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class AncestrySnapshotTest {

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var charRepo: CharacterRepository
    private lateinit var moduleRepo: CustomModuleRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SwadeCatalog.init(context)
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        tempDir = Files.createTempDirectory("ancestry_snapshot_test").toFile()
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

    private fun buildRichCustomPackage(
        moduleId: String = "custom_sky_kin",
        ancestryId: String = "custom_sky_kin:race_aerian",
        paceModifier: Int = 2,
        toughnessModifier: Int = 1,
        parryModifier: Int = 1,
        naturalArmor: Int = 2,
        abilityCost: Int = 2,
        abilityDescRu: String = "Крылья позволяют парить.",
        abilityDescEn: String = "Wings allow gliding.",
        extraEffectValue: Int = 2
    ): CustomModulePackage {
        val customAbilityId = "$moduleId:ability_storm_glide"
        val abilityDef = SwadeAbilityDef(
            id = customAbilityId,
            nameRu = "Штормовое парение",
            descriptionRu = abilityDescRu,
            origin = "custom",
            polarity = "POSITIVE",
            maxRepeats = 1,
            costPointsLabel = "$abilityCost",
            effects = listOf(
                StatEffect(
                    key = "pace_modifier",
                    operator = "add",
                    value = extraEffectValue.toDouble()
                )
            ),
            nameEn = "Storm Glide",
            descriptionEn = abilityDescEn,
            costPointsLabelEn = "$abilityCost"
        )
        val ancestry = SwadeAncestry(
            id = ancestryId,
            nameRu = "Аэрианин",
            nameEn = "Aerian",
            summaryRu = "Крылатый народ небесных шпилей.",
            summaryEn = "Winged people of the sky spires.",
            paceModifier = paceModifier,
            parryModifier = parryModifier,
            toughnessModifier = toughnessModifier,
            naturalArmor = naturalArmor,
            skillModifiers = mapOf("swade_core:skill_notice" to 1),
            attributeStarts = mapOf(SwadeAttribute.AGILITY to 6),
            abilities = listOf(
                RacialAbilityEntry(
                    abilityId = customAbilityId,
                    polarity = "POSITIVE",
                    nameRu = "Когти ветра",
                    nameEn = "Wind Talons",
                    descriptionRu = abilityDescRu,
                    descriptionEn = abilityDescEn,
                    costPoints = abilityCost,
                    isCustomAbility = true,
                    naturalWeaponDamageRu = "Сил+d6",
                    naturalWeaponDamageEn = "Str+d6",
                    customEffects = listOf(
                        StatEffect(
                            key = "toughness_modifier",
                            operator = "add",
                            value = 1.0
                        )
                    )
                )
            )
        )
        val pkg = CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = moduleId,
                name = "Sky Kin",
                badgeText = "SKY",
                badgeColorHex = "#2E8B6E",
                enabled = true,
                origin = CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR
            ),
            abilities = listOf(abilityDef),
            ancestries = listOf(ancestry)
        )
        return pkg.copy(metadata = pkg.metadata.copy(counts = pkg.recomputeCounts()))
    }

    @Test
    fun `export custom race and import without module preserves snapshot fields and derived stats`() {
        val pkg = buildRichCustomPackage()
        SwadeCatalog.reloadWithCustomPackages(listOf(pkg), setOf(pkg.metadata.id))

        val original = SwadeCharacter(
            id = "char-aerian",
            name = "Кай",
            ancestryId = "custom_sky_kin:race_aerian",
            agilityDie = 8L,
            vigorDie = 6L,
            skills = mapOf("swade_core:skill_fighting" to 6L)
        )
        val expectedStats = SwadeCalculator.calculateDerivedStats(original)

        val exportedJson = CharacterJsonSerializer.toJson(original)
        assertTrue(exportedJson.contains("ancestrySnapshot"))
        assertTrue(exportedJson.contains("custom_sky_kin:ability_storm_glide"))
        assertTrue(exportedJson.contains("Str+d6"))
        assertTrue(exportedJson.contains("toughness_modifier"))

        // Simulate another device without the custom module installed
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        assertNull(SwadeCatalog.ancestryByIdOrNull("custom_sky_kin:race_aerian"))

        val importResult = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        val imported = importResult.character

        assertEquals("custom_sky_kin:race_aerian", imported.ancestryId)
        assertTrue(importResult.ancestryResolution is AncestryImportResolution.MissingWithSnapshot)
        assertNotNull(imported.ancestrySnapshot)
        assertTrue(SwadeCatalog.isUsingEmbeddedAncestry(imported))

        val snapAnc = imported.ancestrySnapshot!!.ancestry
        assertEquals("Аэрианин", snapAnc.nameRu)
        assertEquals("Aerian", snapAnc.nameEn)
        assertEquals("Сил+d6", snapAnc.abilities.first().naturalWeaponDamageRu)
        assertEquals("Str+d6", snapAnc.abilities.first().naturalWeaponDamageEn)
        assertEquals(1, snapAnc.abilities.first().customEffects.size)
        assertEquals(1, imported.ancestrySnapshot!!.customAbilities.size)

        val importedStats = SwadeCalculator.calculateDerivedStats(imported)
        assertEquals(expectedStats.pace, importedStats.pace)
        assertEquals(expectedStats.parry, importedStats.parry)
        assertEquals(expectedStats.toughness, importedStats.toughness)
        assertEquals(expectedStats.armor, importedStats.armor)
    }

    @Test
    fun `legacy JSON without snapshot preserves unknown ancestryId and emits warning`() {
        val legacyJson = """
            {
              "system": "SWADE",
              "name": "Странник",
              "ancestryId": "custom_lost:race_nomad",
              "agilityDie": 6
            }
        """.trimIndent()

        val result = CharacterJsonSerializer.fromJsonWithWarnings(legacyJson).getOrThrow()
        assertEquals("custom_lost:race_nomad", result.character.ancestryId)
        assertNull(result.character.ancestrySnapshot)
        assertTrue(result.ancestryResolution is AncestryImportResolution.MissingWithoutSnapshot)
        assertTrue(result.warnings.isNotEmpty())
        assertNotEquals("swade_core:race_human", result.character.ancestryId)
    }

    @Test
    fun `import with same id and identical content returns Matched without false conflict`() {
        val pkg = buildRichCustomPackage()
        SwadeCatalog.reloadWithCustomPackages(listOf(pkg), setOf(pkg.metadata.id))

        val hero = SwadeCharacter(name = "Кай", ancestryId = pkg.ancestries.first().id)
        val exportedJson = CharacterJsonSerializer.toJson(hero)

        val result = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        assertEquals(AncestryImportResolution.Matched, result.ancestryResolution)
        assertFalse(SwadeCatalog.isUsingEmbeddedAncestry(result.character))
    }

    @Test
    fun `import with same id and differing abilities returns Conflict with diff and all choices work`() = runBlocking {
        val exportedPkg = buildRichCustomPackage(
            paceModifier = 3,
            naturalArmor = 4,
            abilityCost = 3,
            abilityDescEn = "Master storm wings.",
            extraEffectValue = 3
        )
        SwadeCatalog.reloadWithCustomPackages(listOf(exportedPkg), setOf(exportedPkg.metadata.id))
        val sampleHero = SwadeCharacter(name = "Кай", ancestryId = exportedPkg.ancestries.first().id)
        val exportedExpectedPace = SwadeCalculator.calculateDerivedStats(sampleHero).pace
        val exportedJson = CharacterJsonSerializer.toJson(sampleHero)

        // Local device has same ID with different stats & ability
        val localPkg = buildRichCustomPackage(
            paceModifier = 0,
            naturalArmor = 0,
            abilityCost = 1,
            abilityDescEn = "Basic glide.",
            extraEffectValue = 1
        )
        SwadeCatalog.reloadWithCustomPackages(listOf(localPkg), setOf(localPkg.metadata.id))
        val localExpectedPace = SwadeCalculator.calculateDerivedStats(sampleHero).pace
        assertNotEquals(localExpectedPace, exportedExpectedPace)

        val preview = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        assertTrue(preview.ancestryResolution is AncestryImportResolution.Conflict)
        val conflict = preview.ancestryResolution as AncestryImportResolution.Conflict
        assertTrue(conflict.diff.hasDifferences)
        assertTrue(conflict.diff.items.any { it.labelEn == "Pace modifier" })
        assertTrue(conflict.diff.items.any { it.labelEn == "Natural armor" })
        assertTrue(conflict.diff.items.any { it.labelEn == "Racial abilities" })

        // Choice 1: KEEP_LOCAL (refreshes snapshot to local catalog version for future portability)
        val keptLocal = charRepo.importFromJsonWithWarnings(
            rawJson = exportedJson,
            clearAncestrySnapshot = true,
            useEmbeddedAncestrySnapshot = false
        ).getOrThrow().character
        assertEquals(0, keptLocal.ancestrySnapshot?.ancestry?.paceModifier)
        assertEquals("Basic glide.", keptLocal.ancestrySnapshot?.ancestry?.abilities?.first()?.descriptionEn)
        assertFalse(keptLocal.useEmbeddedAncestrySnapshot)
        assertFalse(SwadeCatalog.isUsingEmbeddedAncestry(keptLocal))
        assertEquals(localExpectedPace, SwadeCalculator.calculateDerivedStats(keptLocal).pace)

        // Choice 2: USE_SNAPSHOT (read-only embedded)
        val usedSnap = charRepo.importFromJsonWithWarnings(
            rawJson = exportedJson,
            clearAncestrySnapshot = false,
            useEmbeddedAncestrySnapshot = true
        ).getOrThrow().character
        assertNotNull(usedSnap.ancestrySnapshot)
        assertEquals(3, usedSnap.ancestrySnapshot?.ancestry?.paceModifier)
        assertTrue(usedSnap.useEmbeddedAncestrySnapshot)
        assertTrue(SwadeCatalog.isUsingEmbeddedAncestry(usedSnap))
        assertEquals(exportedExpectedPace, SwadeCalculator.calculateDerivedStats(usedSnap).pace)

        // Choice 3: SAVE_AS_NEW_MODULE
        val savedResult = moduleRepo.saveExtractedBundleModule(
            bundle = MissingEmbeddedBundle(ancestry = conflict.snapshot),
            name = "Aerian (Imported)",
            badgeText = "SK2",
            badgeColorHex = "#D4AF37",
            forceNewIds = true
        ).getOrThrow()
        val savedMeta = savedResult.metadata
        val newAncestryId = savedResult.ancestryIdMap[conflict.snapshot.ancestry.id]!!
        assertNotEquals(localPkg.ancestries.first().id, newAncestryId)
        assertNotNull(SwadeCatalog.ancestryByIdOrNull(newAncestryId))
        val linkedChar = charRepo.importFromJsonWithWarnings(
            rawJson = exportedJson,
            overrideAncestryId = newAncestryId,
            clearAncestrySnapshot = true,
            useEmbeddedAncestrySnapshot = false
        ).getOrThrow().character
        assertEquals(newAncestryId, linkedChar.ancestryId)
        assertFalse(SwadeCatalog.isUsingEmbeddedAncestry(linkedChar))
        assertEquals(exportedExpectedPace, SwadeCalculator.calculateDerivedStats(linkedChar).pace)
        assertTrue(moduleRepo.modules.value.any { it.id == savedMeta.id })
    }

    @Test
    fun `saveExtractedBundleModule persists ancestry module and generates unique ids on forceNewIds`() = runBlocking {
        val pkg = buildRichCustomPackage()
        SwadeCatalog.reloadWithCustomPackages(listOf(pkg), setOf(pkg.metadata.id))
        val snapshot = AncestrySnapshotHelper.buildFromCatalog(pkg.ancestries.first().id)
        assertNotNull(snapshot)

        // Simulate clean device
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())

        val firstRes = moduleRepo.saveExtractedBundleModule(
            bundle = MissingEmbeddedBundle(ancestry = snapshot!!),
            name = "Sky Kin Saved",
            badgeText = "SKY",
            badgeColorHex = "#2E8B6E",
            forceNewIds = false
        ).getOrThrow()
        val firstMeta = firstRes.metadata
        val firstAncId = firstRes.ancestryIdMap[snapshot.ancestry.id]!!
        assertNotNull(SwadeCatalog.ancestryByIdOrNull(firstAncId))
        assertEquals(firstAncId, pkg.ancestries.first().id)
        assertTrue(firstMeta.enabled)

        // Save a second copy with forceNewIds = true -> distinct IDs and both coexist in catalog
        val secondRes = moduleRepo.saveExtractedBundleModule(
            bundle = MissingEmbeddedBundle(ancestry = snapshot),
            name = "Sky Kin Copy",
            badgeText = "SKC",
            badgeColorHex = "#B8403A",
            forceNewIds = true
        ).getOrThrow()
        val secondMeta = secondRes.metadata
        val secondAncId = secondRes.ancestryIdMap[snapshot.ancestry.id]!!
        assertNotEquals(firstMeta.id, secondMeta.id)
        assertNotEquals(firstAncId, secondAncId)
        assertNotNull(SwadeCatalog.ancestryByIdOrNull(firstAncId))
        assertNotNull(SwadeCatalog.ancestryByIdOrNull(secondAncId))
    }

    @Test
    fun `oversized deeply nested and malformed ancestrySnapshot are safely skipped with warning`() {
        // 1. Oversized snapshot
        val bigSummary = "A".repeat(AncestrySnapshotHelper.MAX_SNAPSHOT_JSON_CHARS + 500)
        val oversizedSnapshot = JSONObject()
            .put(
                "ancestry",
                JSONObject()
                    .put("id", "custom_big:race_giant")
                    .put("nameEn", "Giant")
                    .put("summaryEn", bigSummary)
            )
        val oversizedWarnings = mutableListOf<String>()
        val parsedOversized = AncestrySnapshotHelper.fromJsonObjectSafe(
            obj = oversizedSnapshot,
            fallbackAncestryId = "custom_big:race_giant",
            warnings = oversizedWarnings
        )
        assertNull(parsedOversized)
        assertTrue(oversizedWarnings.isNotEmpty())

        // 2. Deeply nested snapshot
        var nested = JSONObject().put("leaf", "x")
        repeat(25) {
            nested = JSONObject().put("next", nested)
        }
        val deepSnapshot = JSONObject().put("ancestry", nested)
        val deepWarnings = mutableListOf<String>()
        val parsedDeep = AncestrySnapshotHelper.fromJsonObjectSafe(
            obj = deepSnapshot,
            fallbackAncestryId = "custom_deep:race_nest",
            warnings = deepWarnings
        )
        assertNull(parsedDeep)
        assertTrue(deepWarnings.isNotEmpty())

        // 3. Malformed snapshot missing required ancestry object
        val malformedJson = JSONObject()
            .put("system", "SWADE")
            .put("name", "Malformed")
            .put("ancestryId", "custom_bad:race_broken")
            .put("ancestrySnapshot", JSONObject().put("customAbilities", JSONArray()))
            .toString()
        val malformedResult = CharacterJsonSerializer.fromJsonWithWarnings(malformedJson).getOrThrow()
        assertEquals("custom_bad:race_broken", malformedResult.character.ancestryId)
        assertNull(malformedResult.character.ancestrySnapshot)
        assertTrue(malformedResult.warnings.isNotEmpty())
    }
}
