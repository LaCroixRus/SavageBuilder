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
class TraitSnapshotsTest {

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var charRepo: CharacterRepository
    private lateinit var moduleRepo: CustomModuleRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SwadeCatalog.init(context)
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        tempDir = Files.createTempDirectory("trait_snapshots_test").toFile()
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

    private fun buildRichTraitPackage(
        moduleId: String = "custom_void_arts",
        skillNameEn: String = "Voidweaving",
        hindranceToughnessMod: Double = -1.0,
        edgeParryMod: Double = 2.0,
        startingPp: Int = 18,
        startingPowers: Int = 4,
        ancestryPaceMod: Int = 1
    ): CustomModulePackage {
        val skillId = "$moduleId:skill_voidweaving"
        val hindranceId = "$moduleId:hindrance_void_marked"
        val edgeId = "$moduleId:edge_ab_void"
        val ancestryId = "$moduleId:race_voidborn"

        val skill = SwadeSkillDef(
            id = skillId,
            nameRu = "Плетение пустоты",
            nameEn = skillNameEn,
            linkedAttribute = SwadeAttribute.SPIRIT,
            isCore = false,
            descriptionRu = "Управление эфирной пустотой.",
            descriptionEn = "Manipulate the astral void."
        )
        val hindrance = SwadeHindranceDef(
            id = hindranceId,
            groupId = "$moduleId:group_void_marked",
            nameRu = "Метка пустоты",
            nameEn = "Void Marked",
            level = HindranceSeverity.MAJOR,
            descriptionRu = "Пустота ослабляет тело.",
            descriptionEn = "The void weakens your body.",
            creationBudget = HindranceCreationBudget(
                skillPointBonus = 1,
                skillPointBonusAttribute = SwadeAttribute.SPIRIT
            ),
            effects = listOf(
                StatEffect(key = "toughness_modifier", operator = "add", value = hindranceToughnessMod)
            ),
            conflictsWithIds = listOf("swade_core:edge_arcane_background_magic")
        )
        val edge = SwadeEdgeDef(
            id = edgeId,
            nameRu = "Дар: Плетельщик пустоты",
            nameEn = "AB: Voidweaver",
            category = EdgeCategory.POWER,
            requirements = listOf(
                EdgeRequirement.RankReq(SwadeRank.NOVICE),
                EdgeRequirement.SkillReq(skillId, 4),
                EdgeRequirement.AttrReq(SwadeAttribute.SPIRIT, 6)
            ),
            effects = listOf(
                StatEffect(key = "parry_modifier", operator = "add", value = edgeParryMod)
            ),
            reqSummaryRu = "Дух d6+, Плетение пустоты d4+",
            reqSummaryEn = "Spirit d6+, Voidweaving d4+",
            descriptionRu = "Открывает мистический дар пустоты.",
            descriptionEn = "Unlocks the Voidweaver arcane background.",
            arcaneTradition = CustomArcaneTraditionDef(
                skillId = skillId,
                startingPowers = startingPowers,
                startingPp = startingPp,
                nameRu = "Плетельщик пустоты",
                nameEn = "Voidweaver"
            ),
            conflictsWithIds = listOf("swade_core:edge_arcane_background_miracles")
        )
        val ancestry = SwadeAncestry(
            id = ancestryId,
            nameRu = "Дитя пустоты",
            nameEn = "Voidborn",
            summaryRu = "Рождённый в разломе.",
            summaryEn = "Born in the rift.",
            paceModifier = ancestryPaceMod
        )
        val pkg = CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = moduleId,
                name = "Void Arts",
                badgeText = "VOID",
                badgeColorHex = "#4B3F72",
                enabled = true,
                origin = CustomModuleMetadata.MODULE_ORIGIN_IMPORTED
            ),
            ancestries = listOf(ancestry),
            skills = listOf(skill),
            hindrances = listOf(hindrance),
            edges = listOf(edge)
        )
        return pkg.copy(metadata = pkg.metadata.copy(counts = pkg.recomputeCounts()))
    }

    @Test
    fun `export custom traits and import without module preserves fields stats prereqs and magic`() {
        val pkg = buildRichTraitPackage()
        SwadeCatalog.reloadWithCustomPackages(listOf(pkg), setOf(pkg.metadata.id))

        val skillId = "custom_void_arts:skill_voidweaving"
        val hindranceId = "custom_void_arts:hindrance_void_marked"
        val edgeId = "custom_void_arts:edge_ab_void"

        val original = SwadeCharacter(
            id = "char-void",
            name = "Астра",
            spiritDie = 8L,
            vigorDie = 6L,
            skills = mapOf(
                "swade_core:skill_fighting" to 6L,
                skillId to 6L
            ),
            hindrances = listOf(hindranceId),
            edgeIds = listOf(edgeId)
        )
        val expectedStats = SwadeCalculator.calculateDerivedStats(original)
        val expectedTraditions = SwadeMagicRules.arcaneTraditions(original)
        assertEquals(1, expectedTraditions.size)
        assertEquals(18, expectedTraditions.first().startingPp)

        val exportedJson = CharacterJsonSerializer.toJson(original)
        assertTrue(exportedJson.contains("traitSnapshots"))
        assertTrue(exportedJson.contains("Voidweaving"))
        assertTrue(exportedJson.contains("creationBudget"))
        assertTrue(exportedJson.contains("arcaneTradition"))

        // Simulate clean device without the module
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        assertNull(SwadeCatalog.skillById(skillId))
        assertNull(SwadeCatalog.hindranceById(hindranceId))
        assertNull(SwadeCatalog.edgeById(edgeId))

        val parsed = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        assertFalse(parsed.importResolution.hasConflicts)
        assertEquals(3, parsed.importResolution.missingEmbeddedCount)

        val imported = parsed.character
        assertEquals(6L, imported.skills[skillId])
        assertTrue(hindranceId in imported.hindrances)
        assertTrue(edgeId in imported.edgeIds)

        // All snapshot details preserved
        assertTrue(SwadeCatalog.isUsingEmbeddedSkill(imported, skillId))
        assertTrue(SwadeCatalog.isUsingEmbeddedHindrance(imported, hindranceId))
        assertTrue(SwadeCatalog.isUsingEmbeddedEdge(imported, edgeId))

        val resolvedHindrance = SwadeCatalog.resolveHindrance(imported, hindranceId)
        assertNotNull(resolvedHindrance?.creationBudget)
        assertEquals(1, resolvedHindrance?.creationBudget?.skillPointBonus)
        assertEquals(SwadeAttribute.SPIRIT, resolvedHindrance?.creationBudget?.skillPointBonusAttribute)
        assertEquals(listOf("swade_core:edge_arcane_background_magic"), resolvedHindrance?.conflictsWithIds)

        val resolvedEdge = SwadeCatalog.resolveEdge(imported, edgeId)
        assertEquals(3, resolvedEdge?.requirements?.size)
        assertEquals(listOf("swade_core:edge_arcane_background_miracles"), resolvedEdge?.conflictsWithIds)

        // Derived stats match original
        val importedStats = SwadeCalculator.calculateDerivedStats(imported)
        assertEquals(expectedStats.parry, importedStats.parry)
        assertEquals(expectedStats.toughness, importedStats.toughness)
        assertEquals(expectedStats.maxPowerPoints, importedStats.maxPowerPoints)

        // Magic rules recognize embedded arcane tradition and unlocked skill
        val importedTraditions = SwadeMagicRules.arcaneTraditions(imported)
        assertEquals(1, importedTraditions.size)
        assertEquals(skillId, importedTraditions.first().skillId)
        assertEquals(18, importedTraditions.first().startingPp)
        assertEquals(4, importedTraditions.first().startingPowers)
        assertTrue(SwadeMagicRules.isArcaneSkillUnlocked(imported, skillId))

        // Prerequisite description resolves embedded skill name
        val prereqCheck = SwadeEdgePrerequisites.checkEdgePrerequisites(resolvedEdge!!, imported)
        assertTrue(prereqCheck.first)
    }

    @Test
    fun `active only rule excludes custom items referenced solely in advanceHistory`() {
        val pkg = buildRichTraitPackage()
        val extraSkill = SwadeSkillDef(
            id = "custom_void_arts:skill_hist_only",
            nameRu = "Исторический навык",
            nameEn = "Historical Skill",
            linkedAttribute = SwadeAttribute.SMARTS,
            descriptionRu = "Только в истории.",
            descriptionEn = "History only."
        )
        val extraHindrance = SwadeHindranceDef(
            id = "custom_void_arts:hindrance_hist_only",
            groupId = "custom_void_arts:group_hist_only",
            nameRu = "Снятый изъян",
            nameEn = "Removed Hindrance",
            level = HindranceSeverity.MINOR,
            descriptionRu = "Только в истории.",
            descriptionEn = "History only."
        )
        val extraEdge = SwadeEdgeDef(
            id = "custom_void_arts:edge_hist_only",
            nameRu = "Прошлая черта",
            nameEn = "Past Edge",
            category = EdgeCategory.COMBAT,
            reqSummaryRu = "",
            descriptionRu = "Только в истории.",
            descriptionEn = "History only."
        )
        val fullPkg = pkg.copy(
            skills = pkg.skills + extraSkill,
            hindrances = pkg.hindrances + extraHindrance,
            edges = pkg.edges + extraEdge
        )
        SwadeCatalog.reloadWithCustomPackages(listOf(fullPkg), setOf(fullPkg.metadata.id))

        val character = SwadeCharacter(
            id = "char-active-only",
            name = "Нова",
            skills = mapOf("custom_void_arts:skill_voidweaving" to 4L),
            advanceHistory = listOf(
                AdvanceRecord(
                    stepIndex = 0,
                    status = AdvanceSlotStatus.COMPLETED,
                    rewardType = AdvanceRewardType.EDGE,
                    edgeId = extraEdge.id,
                    unlockedArcaneSkillId = extraSkill.id,
                    removedHindranceId = extraHindrance.id
                )
            )
        )

        val snaps = TraitSnapshotsHelper.buildForCharacter(character)
        assertNotNull(snaps)
        assertEquals(listOf("custom_void_arts:skill_voidweaving"), snaps!!.skills.map { it.item.id })
        assertTrue(snaps.hindrances.isEmpty())
        assertTrue(snaps.edges.isEmpty())
    }

    @Test
    fun `identical local items yield no conflicts while differing items yield accurate diffs`() {
        val pkgA = buildRichTraitPackage()
        SwadeCatalog.reloadWithCustomPackages(listOf(pkgA), setOf(pkgA.metadata.id))

        val character = SwadeCharacter(
            id = "char-diff",
            name = "Вейл",
            ancestryId = "custom_void_arts:race_voidborn",
            skills = mapOf("custom_void_arts:skill_voidweaving" to 6L),
            hindrances = listOf("custom_void_arts:hindrance_void_marked"),
            edgeIds = listOf("custom_void_arts:edge_ab_void")
        )
        val exportedJson = CharacterJsonSerializer.toJson(character)

        // Identical local module -> 0 conflicts
        val sameParsed = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        assertFalse(sameParsed.importResolution.hasConflicts)
        assertTrue(sameParsed.importResolution.traitConflicts.isEmpty())

        // Differing local module across ancestry, skill, hindrance, and edge -> 4 conflicts
        val pkgB = buildRichTraitPackage(
            skillNameEn = "Null Weaving",
            hindranceToughnessMod = -2.0,
            edgeParryMod = 0.0,
            startingPp = 10,
            ancestryPaceMod = 0
        )
        SwadeCatalog.reloadWithCustomPackages(listOf(pkgB), setOf(pkgB.metadata.id))

        val diffParsed = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        assertTrue(diffParsed.importResolution.hasConflicts)
        val conflicts = diffParsed.importResolution.traitConflicts
        assertEquals(4, conflicts.size)
        assertEquals(
            setOf(
                TraitSnapshotCategory.ANCESTRY,
                TraitSnapshotCategory.SKILL,
                TraitSnapshotCategory.HINDRANCE,
                TraitSnapshotCategory.EDGE
            ),
            conflicts.map { it.category }.toSet()
        )
        conflicts.forEach { assertTrue(it.diff.items.isNotEmpty()) }
    }

    @Test
    fun `unified conflict resolution supports mixed per item choices and bundled remap`() = runBlocking {
        val pkgA = buildRichTraitPackage()
        SwadeCatalog.reloadWithCustomPackages(listOf(pkgA), setOf(pkgA.metadata.id))

        val skillId = "custom_void_arts:skill_voidweaving"
        val hindranceId = "custom_void_arts:hindrance_void_marked"
        val edgeId = "custom_void_arts:edge_ab_void"

        val character = SwadeCharacter(
            id = "char-mixed",
            name = "Зет",
            spiritDie = 8L,
            skills = mapOf(skillId to 6L),
            hindrances = listOf(hindranceId),
            edgeIds = listOf(edgeId)
        )
        val exportedJson = CharacterJsonSerializer.toJson(character)

        // Simulate Device B having a differing local version with the same IDs
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
        val pkgB = buildRichTraitPackage(
            skillNameEn = "Local Void",
            hindranceToughnessMod = -2.0,
            edgeParryMod = 0.0,
            startingPp = 10
        )
        assertTrue(moduleRepo.saveExtractedBundleModule(
            bundle = MissingEmbeddedBundle(
                skills = listOf(TraitSnapshotEntry(pkgB.skills.first())),
                hindrances = listOf(TraitSnapshotEntry(pkgB.hindrances.first())),
                edges = listOf(TraitSnapshotEntry(pkgB.edges.first()))
            ),
            name = "Local Void Arts",
            badgeText = "LOC",
            badgeColorHex = "#224466",
            forceNewIds = false
        ).isSuccess)

        val parsed = CharacterJsonSerializer.fromJsonWithWarnings(exportedJson).getOrThrow()
        assertEquals(3, parsed.importResolution.traitConflicts.size)

        // User chooses:
        // - hindrance -> KEEP_LOCAL
        // - skill & edge -> SAVE_AS_NEW_MODULE (bundled together with cross-ref remap!)
        val skillConflict = parsed.importResolution.traitConflicts.first { it.category == TraitSnapshotCategory.SKILL }
        val edgeConflict = parsed.importResolution.traitConflicts.first { it.category == TraitSnapshotCategory.EDGE }
        val saveBundle = MissingEmbeddedBundle(
            skills = listOf(skillConflict.skillSnapshot!!),
            edges = listOf(edgeConflict.edgeSnapshot!!)
        )

        val extracted = moduleRepo.saveExtractedBundleModule(
            bundle = saveBundle,
            name = "Imported Void Duo",
            badgeText = "NEW",
            badgeColorHex = "#8B3A62",
            forceNewIds = true
        ).getOrThrow()

        val remappedSkillId = extracted.skillIdMap[skillId]
        val remappedEdgeId = extracted.edgeIdMap[edgeId]
        assertNotNull(remappedSkillId)
        assertNotNull(remappedEdgeId)
        assertNotEquals(skillId, remappedSkillId)
        assertNotEquals(edgeId, remappedEdgeId)

        // Verify cross-reference inside newly saved edge points to remapped skill ID!
        val savedEdge = SwadeCatalog.edgeById(remappedEdgeId!!)
        assertNotNull(savedEdge)
        assertEquals(remappedSkillId, savedEdge!!.arcaneTradition?.skillId)
        val skillReq = savedEdge.requirements.filterIsInstance<EdgeRequirement.SkillReq>().first()
        assertEquals(remappedSkillId, skillReq.skillId)

        // Import character applying KEEP_LOCAL for hindrance + remaps for skill & edge
        val importedResult = charRepo.importFromJsonWithWarnings(
            rawJson = exportedJson,
            skillIdRemap = extracted.skillIdMap,
            edgeIdRemap = extracted.edgeIdMap,
            clearTraitSnapshotIds = setOf(hindranceId, skillId, edgeId),
            useEmbeddedTraitIds = emptySet()
        ).getOrThrow()
        val imported = importedResult.character
        assertTrue(remappedSkillId in imported.skills.keys)
        assertTrue(remappedEdgeId in imported.edgeIds)
        assertTrue(hindranceId in imported.hindrances)
        assertFalse(SwadeCatalog.isUsingEmbeddedHindrance(imported, hindranceId))
        assertEquals(-2.0, SwadeCatalog.resolveHindrance(imported, hindranceId)!!.effects.first().value, 0.001)
    }

    @Test
    fun `single item and full bundle extraction reload catalog with unique ids`() = runBlocking {
        val pkg = buildRichTraitPackage()
        val singleBundle = MissingEmbeddedBundle(
            hindrances = listOf(TraitSnapshotEntry(pkg.hindrances.first()))
        )
        val firstSave = moduleRepo.saveExtractedBundleModule(
            bundle = singleBundle,
            name = "Void Hindrance Only",
            badgeText = "VH",
            badgeColorHex = "#335577",
            forceNewIds = false
        ).getOrThrow()

        val firstHindId = firstSave.hindranceIdMap.values.single()
        assertNotNull(SwadeCatalog.hindranceById(firstHindId))

        // Saving again with forceNewIds creates a distinct module and ID
        val secondSave = moduleRepo.saveExtractedBundleModule(
            bundle = singleBundle,
            name = "Void Hindrance Copy",
            badgeText = "VH2",
            badgeColorHex = "#773355",
            forceNewIds = true
        ).getOrThrow()
        val secondHindId = secondSave.hindranceIdMap.values.single()
        assertNotEquals(firstHindId, secondHindId)
        assertNotNull(SwadeCatalog.hindranceById(secondHindId))
    }

    @Test
    fun `oversized deeply nested and malformed traitSnapshots are skipped safely while unknown ids without snapshots sanitize`() {
        val baseJson = JSONObject(
            CharacterJsonSerializer.toJson(
                SwadeCharacter(id = "char-bad", name = "Test")
            )
        )

        // Case 1: Oversized traitSnapshots
        val hugeJson = JSONObject(baseJson.toString()).apply {
            put(
                "traitSnapshots",
                JSONObject().put("skills", JSONArray().put(JSONObject().put("padding", "x".repeat(205_000))))
            )
        }
        val hugeRes = CharacterJsonSerializer.fromJsonWithWarnings(hugeJson.toString()).getOrThrow()
        assertNull(hugeRes.character.traitSnapshots)
        assertTrue(hugeRes.warnings.isNotEmpty())

        // Case 2: Deeply nested JSON inside traitSnapshots
        var nested = JSONObject().put("leaf", "v")
        repeat(15) { nested = JSONObject().put("n", nested) }
        val deepJson = JSONObject(baseJson.toString()).apply {
            put("traitSnapshots", nested)
        }
        val deepRes = CharacterJsonSerializer.fromJsonWithWarnings(deepJson.toString()).getOrThrow()
        assertNull(deepRes.character.traitSnapshots)
        assertTrue(deepRes.warnings.isNotEmpty())

        // Case 3: Malformed / missing traitSnapshots with bogus IDs -> sanitized as before
        val bogusJson = JSONObject(baseJson.toString()).apply {
            put("skills", JSONObject().put("bogus:missing_skill", 6))
            put("hindrances", JSONArray().put("bogus:missing_hindrance"))
            put("edgeIds", JSONArray().put("bogus:missing_edge"))
            put("traitSnapshots", "not-an-object")
        }
        val bogusRes = CharacterJsonSerializer.fromJsonWithWarnings(bogusJson.toString()).getOrThrow()
        assertNull(bogusRes.character.traitSnapshots)
        assertFalse("bogus:missing_skill" in bogusRes.character.skills)
        assertFalse("bogus:missing_hindrance" in bogusRes.character.hindrances)
        assertFalse("bogus:missing_edge" in bogusRes.character.edgeIds)
        assertTrue(bogusRes.warnings.isNotEmpty())
    }

    @Test
    fun `explicit JSON null metadata never coerces to literal null string`() {
        val pkg = buildRichTraitPackage()
        val skillJson = JSONObject(SnapshotJsonCodec.toJsonValue(CustomModuleParser.skillToJson(pkg.skills.first())).toString())
        val wrapper = JSONObject()
            .put("def", skillJson)
            .put("sourceModuleId", JSONObject.NULL)
            .put("sourceModuleName", JSONObject.NULL)
            .put("sourceBadgeText", JSONObject.NULL)
            .put("sourceBadgeColorHex", JSONObject.NULL)
        val snapsJson = JSONObject()
            .put("skills", JSONArray().put(wrapper))
            .put("useEmbeddedIds", JSONArray().put(JSONObject.NULL).put(pkg.skills.first().id))
        val warnings = mutableListOf<String>()
        val parsed = TraitSnapshotsHelper.fromJsonObjectSafe(snapsJson, warnings)
        assertNotNull(parsed)
        val entry = parsed!!.skills.single()
        assertNull(entry.sourceModuleId)
        assertNull(entry.sourceModuleName)
        assertNull(entry.sourceBadgeText)
        assertNull(entry.sourceBadgeColorHex)
        assertEquals(setOf(pkg.skills.first().id), parsed.useEmbeddedIds)

        val ancJson = JSONObject()
            .put("ancestry", JSONObject().put("id", "custom_null:race_test").put("nameEn", "Null Test"))
            .put("sourceModuleId", JSONObject.NULL)
            .put("sourceModuleName", JSONObject.NULL)
            .put("sourceBadgeText", JSONObject.NULL)
            .put("sourceBadgeColorHex", JSONObject.NULL)
        val parsedAnc = AncestrySnapshotHelper.fromJsonObjectSafe(ancJson, "custom_null:race_test", warnings)
        assertNotNull(parsedAnc)
        assertNull(parsedAnc!!.sourceModuleId)
        assertNull(parsedAnc.sourceModuleName)
        assertNull(parsedAnc.sourceBadgeText)
        assertNull(parsedAnc.sourceBadgeColorHex)
    }

    @Test
    fun `differing core ancestry snapshot surfaces conflict while non-object ancestrySnapshot is rejected`() {
        val base = JSONObject(CharacterJsonSerializer.toJson(SwadeCharacter(id = "c-core", name = "CoreTest")))

        val coreSnap = JSONObject()
            .put("ancestry", JSONObject().put("id", "swade_core:race_human").put("nameEn", "Fake Human"))
        val coreJson = JSONObject(base.toString()).put("ancestrySnapshot", coreSnap)
        val coreRes = CharacterJsonSerializer.fromJsonWithWarnings(coreJson.toString()).getOrThrow()
        assertNotNull(coreRes.character.ancestrySnapshot)
        assertTrue(coreRes.importResolution.traitConflicts.any { it.category == TraitSnapshotCategory.ANCESTRY && it.itemId == "swade_core:race_human" })

        val badSnapJson = JSONObject(base.toString()).put("ancestrySnapshot", "not-an-object")
        val badRes = CharacterJsonSerializer.fromJsonWithWarnings(badSnapJson.toString()).getOrThrow()
        assertNull(badRes.character.ancestrySnapshot)
        assertTrue(badRes.warnings.isNotEmpty())
    }

    @Test
    fun `pre-parse guard blocks wide node bombs and oversized UTF-8 payloads`() {
        val wide = buildString {
            append('{')
            for (i in 0 until 20) {
                if (i > 0) append(',')
                append("\"k").append(i).append("\":1")
            }
            append('}')
        }
        assertFalse(SnapshotJsonGuard.checkRawJsonLimits(wide, maxBytes = 10_000, maxDepth = 10, maxNodes = 25))
        assertTrue(SnapshotJsonGuard.checkRawJsonLimits(wide, maxBytes = 10_000, maxDepth = 10, maxNodes = 200))

        // Cyrillic takes 2 UTF-8 bytes per char
        val cyrillicJson = "{\"t\":\"${"я".repeat(60)}\"}"
        assertFalse(SnapshotJsonGuard.checkRawJsonLimits(cyrillicJson, maxBytes = 100, maxDepth = 10, maxNodes = 50))
        assertTrue(SnapshotJsonGuard.checkRawJsonLimits(cyrillicJson, maxBytes = 200, maxDepth = 10, maxNodes = 50))

        // Nested list-in-list string truncation in sanitizeMap
        val deepList = mapOf("outer" to listOf(listOf(mapOf("txt" to "A".repeat(500)))))
        val sanitized = SnapshotJsonCodec.sanitizeMap(deepList, maxStringLength = 10, maxListEntries = 5)
        @Suppress("UNCHECKED_CAST")
        val innerTxt = (((sanitized["outer"] as List<*>)[0] as List<*>)[0] as Map<String, Any?>)["txt"] as String
        assertEquals(10, innerTxt.length)

        // Non-finite Double rejected in canonicalization
        var threw = false
        try {
            SnapshotJsonCodec.toJsonValue(mapOf("x" to Double.NaN))
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `calculator includes embedded custom skill costs and conflict rules see embedded conflictsWithIds`() {
        val pkg = buildRichTraitPackage()
        val skill = pkg.skills.first()
        val hind = pkg.hindrances.first().copy(conflictsWithIds = listOf(pkg.edges.first().id))
        val edge = pkg.edges.first()

        val snaps = TraitSnapshots(
            skills = listOf(TraitSnapshotEntry(skill)),
            hindrances = listOf(TraitSnapshotEntry(hind)),
            edges = listOf(TraitSnapshotEntry(edge)),
            useEmbeddedIds = setOf(skill.id, hind.id, edge.id)
        ).withComputedHash()

        val charWithSkill = SwadeCharacter(
            id = "c-calc",
            name = "Calc",
            spiritDie = 6L,
            skills = mapOf(skill.id to 6L), // d4 (1) + d6 (1) = 2 pts (Spirit skill)
            hindrances = listOf(hind.id),
            edgeIds = emptyList(),
            traitSnapshots = snaps
        )
        val (totalSpent, smartsSpent) = SwadeCalculator.calculateSkillSpentRaw(charWithSkill)
        assertEquals(2, totalSpent)
        assertEquals(0, smartsSpent)

        // Conflict detected bidirectionally via embedded hindrance conflictsWithIds
        assertNotNull(SwadeConflictRules.edgeConflictReason(edge.id, charWithSkill))
        val charWithEdge = charWithSkill.copy(hindrances = emptyList(), edgeIds = listOf(edge.id))
        assertNotNull(SwadeConflictRules.hindranceConflictReason(hind.id, charWithEdge))
    }

    @Test
    fun `bundle remapping updates ability targetId avoids groupId collisions and formats edge diff cleanly`() {
        val pkg = buildRichTraitPackage()
        val skill = pkg.skills.first()
        val hind = pkg.hindrances.first()
        val edge = pkg.edges.first()
        val anc = SwadeAncestry(
            id = "custom_link:race_linked",
            nameRu = "Связанный",
            summaryRu = "Связанная раса",
            nameEn = "Linked",
            summaryEn = "Linked ancestry",
            abilities = listOf(
                RacialAbilityEntry(
                    abilityId = "swade_core:ability_bonus_edge",
                    nameRu = "Дар",
                    descriptionRu = "Выдаёт черту",
                    nameEn = "Grant",
                    descriptionEn = "Grants an edge",
                    polarity = "positive",
                    targetId = edge.id
                )
            )
        )
        val bundle = MissingEmbeddedBundle(
            ancestry = AncestrySnapshot(ancestry = anc),
            skills = listOf(TraitSnapshotEntry(skill)),
            hindrances = listOf(TraitSnapshotEntry(hind)),
            edges = listOf(TraitSnapshotEntry(edge))
        )
        val draft = TraitSnapshotModuleBuilder.buildPackage(
            bundle = bundle,
            moduleName = "Linked Bundle",
            badgeText = "LNK",
            badgeColorHex = "#123456",
            forceNewIds = true
        )
        val existingGroup = "custom_new:${hind.groupId.substringAfter(':')}"
        val (remapped, result) = TraitSnapshotModuleBuilder.remapPackageIds(
            pkg = draft,
            targetModuleId = "custom_new",
            forceNewIds = true,
            existingAncestryIds = emptySet(),
            existingAbilityIds = emptySet(),
            existingSkillIds = emptySet(),
            existingHindranceIds = emptySet(),
            existingEdgeIds = emptySet(),
            existingGroupIds = setOf(existingGroup)
        )
        val newEdgeId = result.edgeIdMap[edge.id]!!
        assertEquals(newEdgeId, remapped.ancestries.first().abilities.first().targetId)
        assertNotEquals(existingGroup, remapped.hindrances.first().groupId)

        // Human-readable requirement diff (no raw Kotlin class names like SkillReq/RankReq)
        val diff = TraitSnapshotsHelper.computeEdgeDiff(
            local = edge.copy(requirements = listOf(EdgeRequirement.RankReq(SwadeRank.NOVICE))),
            imp = edge.copy(requirements = listOf(EdgeRequirement.RankReq(SwadeRank.SEASONED))),
            lang = com.savagebuilder.app.data.AppLanguage.EN
        )
        val reqDiff = diff.items.first { it.labelEn == "Requirements" }
        assertFalse(reqDiff.localValue.contains("RankReq("))
        assertFalse(reqDiff.importedValue.contains("RankReq("))
    }

    @Test
    fun `runCancellableCatching rethrows CancellationException`() {
        var rethrown = false
        try {
            runCancellableCatching {
                throw kotlinx.coroutines.CancellationException("stop")
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
            rethrown = true
        }
        assertTrue(rethrown)
    }
}
