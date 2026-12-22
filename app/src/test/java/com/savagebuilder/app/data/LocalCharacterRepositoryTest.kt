package com.savagebuilder.app.data

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.model.SwadeCharacter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class LocalCharacterRepositoryTest {

    private lateinit var tempRoot: File
    private lateinit var storageDir: File
    private lateinit var shareDir: File
    private lateinit var repository: CharacterRepository

    @Before
    fun setUp() {
        tempRoot = Files.createTempDirectory("savage_builder_test").toFile()
        storageDir = File(tempRoot, "characters")
        shareDir = File(tempRoot, "shared_characters")
        repository = CharacterRepository(storageDir, shareDir)
    }

    @After
    fun tearDown() {
        tempRoot.deleteRecursively()
    }

    @Test
    fun `serializer round-trip preserves full SWADE character`() {
        val original = SwadeCharacter(
            id = "char-42",
            name = "Сэр Роланд",
            concept = "Рыцарь-паладин",
            background = "Защитник границ.",
            ancestryId = "swade_core:race_half_elf",
            halfElfHeritage = "elven",
            rank = "seasoned",
            advances = 5L,
            agilityDie = 8L,
            smartsDie = 6L,
            spiritDie = 8L,
            strengthDie = 10L,
            vigorDie = 8L,
            skills = mapOf(
                "swade_core:skill_athletics" to 6L,
                "swade_core:skill_fighting" to 10L,
                "swade_core:skill_notice" to 6L
            ),
            hindrances = listOf("swade_core:hindrance_code_of_honor_major", "swade_core:hindrance_loyal_minor"),
            edgeIds = listOf("swade_core:edge_brawny", "swade_core:edge_iron_jaw"),
            gearIds = listOf("swade_core:gear_rapier", "swade_core:gear_chain_mail"),
            hindrancePtsAttr = 2L,
            hindrancePtsSkill = 1L,
            hindrancePtsWealth = 0L,
            wounds = 1L,
            fatigue = 1L,
            bennies = 4L,
            shaken = true,
            powerPointsUsed = 3L,
            notes = "Ранен в таверне",
            createdAt = 1000L,
            updatedAt = 2000L
        )

        val json = CharacterJsonSerializer.toJson(original)
        val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()

        assertEquals(original, parsed)
    }

    @Test
    fun `serializer rejects malformed or non-SWADE JSON`() {
        assertTrue(CharacterJsonSerializer.fromJson("").isFailure)
        assertTrue(CharacterJsonSerializer.fromJson("not json").isFailure)
        assertTrue(CharacterJsonSerializer.fromJson("""{"foo": "bar"}""").isFailure)
        assertTrue(CharacterJsonSerializer.fromJson("""{"system": "DND5E", "name": "Bob"}""").isFailure)
    }

    @Test
    fun `serializer preserves unknown ancestry with warning and sanitizes unknown items and dice`() {
        val raw = """
            {
              "system": "SWADE",
              "name": "Тестовый Герой",
              "ancestryId": "unknown_race",
              "agilityDie": 7,
              "skills": {
                "swade_core:skill_fighting": 9,
                "unknown:skill": 8
              },
              "edgeIds": ["swade_core:edge_luck", "fake_edge"],
              "gearIds": ["swade_core:gear_dagger", "fake_gear"]
            }
        """.trimIndent()

        val result = CharacterJsonSerializer.fromJsonWithWarnings(raw).getOrThrow()
        val parsed = result.character
        assertEquals("unknown_race", parsed.ancestryId)
        assertTrue(result.warnings.isNotEmpty())
        assertEquals(6L, parsed.agilityDie)
        assertEquals(mapOf("swade_core:skill_fighting" to 8L), parsed.skills)
        assertEquals(listOf("swade_core:edge_luck"), parsed.edgeIds)
        assertEquals(listOf("swade_core:gear_dagger"), parsed.gearIds)
    }

    @Test
    fun `serializer sanitizes non-finite weights, bad timestamps, and invalid legacy hindrances`() {
        val raw = """
            {
              "system": "SWADE",
              "name": "Битый JSON",
              "createdAt": "invalid",
              "updatedAt": -5,
              "hindrances": ["loyal:minor", "bogus:garbage", "fake:a:b"],
              "inventoryItems": [
                {
                  "uid": "c1",
                  "customName": "Аномальный камень",
                  "category": "MISC",
                  "quantity": 1,
                  "unitCost": 0,
                  "unitWeightKg": "NaN",
                  "containerId": "worn"
                }
              ]
            }
        """.trimIndent()

        val parsed = CharacterJsonSerializer.fromJson(raw).getOrThrow()
        assertNull(parsed.createdAt)
        assertNull(parsed.updatedAt)
        assertEquals(listOf("loyal:minor"), parsed.hindrances)
        assertEquals(0.0, parsed.inventoryItems.first().resolvedUnitWeightKg(), 0.0)
        assertEquals(
            0.0,
            com.savagebuilder.app.model.InventoryEntry(customName = "NaN", unitWeightKg = Double.NaN).resolvedUnitWeightKg(),
            0.0
        )
    }

    @Test
    fun `suggestedFileName produces clean json filename`() {
        val filename = CharacterJsonSerializer.suggestedFileName(
            SwadeCharacter(name = "Сэр Роланд / №1!")
        )
        assertTrue(filename.endsWith(".json"))
        assertFalse(filename.contains("/"))
        assertFalse(filename.contains(" "))
    }

    @Test
    fun `repository creates updates tracks and deletes local json files`() {
        runBlocking {
            val newId = repository.createCharacter(
                SwadeCharacter(name = "Ария", concept = "Следопыт")
            ).getOrThrow()

            val listAfterCreate = repository.observeCharacters().first()
            assertEquals(1, listAfterCreate.size)
            assertEquals("Ария", listAfterCreate.first().name)
            assertTrue(File(storageDir, "$newId.json").exists())

            val created = repository.getCharacter(newId).getOrThrow()!!
            repository.updateCharacter(
                created.copy(
                    wounds = 2L,
                    fatigue = 1L,
                    bennies = 2L,
                    shaken = true,
                    powerPointsUsed = 0L,
                    notes = "В засаде"
                )
            ).getOrThrow()

            val loaded = repository.getCharacter(newId).getOrThrow()
            assertNotNull(loaded)
            assertEquals(2L, loaded!!.wounds)
            assertTrue(loaded.shaken)
            assertEquals("В засаде", loaded.notes)

            repository.deleteCharacter(newId).getOrThrow()
            assertFalse(File(storageDir, "$newId.json").exists())
            assertNull(repository.getCharacter(newId).getOrThrow())
            assertTrue(repository.observeCharacters().first().isEmpty())
        }
    }

    @Test
    fun `importFromJson assigns fresh unique id without overwriting existing character`() {
        runBlocking {
            val originalId = repository.createCharacter(
                SwadeCharacter(name = "Кэссиди Кейн", strengthDie = 6L)
            ).getOrThrow()
            val original = repository.getCharacter(originalId).getOrThrow()!!
            val exportedJson = repository.exportToJson(original)

            val imported = repository.importFromJson(exportedJson).getOrThrow()
            assertNotEquals(originalId, imported.id)

            val allChars = repository.observeCharacters().first()
            assertEquals(2, allChars.size)
        }
    }

    @Test
    fun `prepareShareFile writes valid json compatible with FileProvider`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val realCacheShareDir = File(context.cacheDir, "shared_characters")
            val realRepo = CharacterRepository(storageDir, realCacheShareDir)

            val char = SwadeCharacter(name = "Элиас Вейл", smartsDie = 10L)
            val shareFile = realRepo.prepareShareFile(char).getOrThrow()

            assertTrue(shareFile.exists())
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )
            assertNotNull(contentUri)
            assertTrue(contentUri.toString().startsWith("content://"))
            shareFile.delete()
        }
    }

    @Test
    fun `folders enforce max depth 5, prevent cycles, and persist across reload`() {
        runBlocking {
            val l1 = repository.createFolder("Level 1", null, "gold", "crown").getOrThrow()
            val l2 = repository.createFolder("Level 2", l1.id, "ruby", "shield").getOrThrow()
            val l3 = repository.createFolder("Level 3", l2.id, "emerald", "sword").getOrThrow()
            val l4 = repository.createFolder("Level 4", l3.id, "sapphire", "castle").getOrThrow()
            val l5 = repository.createFolder("Level 5", l4.id, "amethyst", "book").getOrThrow()

            // Depth 6 must be rejected
            val l6Result = repository.createFolder("Level 6", l5.id)
            assertTrue(l6Result.isFailure)

            // Cycle / moving l2 into its own descendant l4 must be rejected
            val cycleResult = repository.updateFolder(
                folderId = l2.id,
                name = l2.name,
                parentId = l4.id,
                colorKey = l2.colorKey,
                iconKey = l2.iconKey
            )
            assertTrue(cycleResult.isFailure)

            // Moving l2 (which has subtree height 4: l2->l3->l4->l5) under another depth-2 folder must be rejected (2 + 4 > 5)
            val otherRoot = repository.createFolder("Other Root", null).getOrThrow()
            val otherChild = repository.createFolder("Other Child", otherRoot.id).getOrThrow()
            assertTrue(
                repository.updateFolder(
                    folderId = l2.id,
                    name = l2.name,
                    parentId = otherChild.id,
                    colorKey = l2.colorKey,
                    iconKey = l2.iconKey
                ).isFailure
            )

            // Reload from disk with fresh repository instance
            val reloadedRepo = CharacterRepository(storageDir, shareDir)
            val folders = reloadedRepo.observeFolders().first()
            assertEquals(7, folders.size)
            assertEquals("crown", folders.first { it.id == l1.id }.iconKey)
            assertEquals(l4.id, folders.first { it.id == l5.id }.parentId)
        }
    }

    @Test
    fun `characters move between folders, import into target folder, and handle folder delete choices`() {
        runBlocking {
            val campaign = repository.createFolder("Кампания", null, "ruby", "castle").getOrThrow()
            val act1 = repository.createFolder("Акт 1", campaign.id, "amber", "book").getOrThrow()

            val heroId = repository.createCharacter(
                SwadeCharacter(name = "Ван Хельсинг", folderId = act1.id)
            ).getOrThrow()
            assertEquals(act1.id, repository.getCharacter(heroId).getOrThrow()!!.folderId)

            // Portable export strips local folderId; importFromJson places into chosen folder
            val exported = repository.exportToJson(repository.getCharacter(heroId).getOrThrow()!!)
            val imported = repository.importFromJson(exported, targetFolderId = campaign.id).getOrThrow()
            assertEquals(campaign.id, imported.folderId)

            // Move hero to Default (null) and back to act1
            repository.moveCharacterToFolder(heroId, null).getOrThrow()
            assertNull(repository.getCharacter(heroId).getOrThrow()!!.folderId)
            repository.moveCharacterToFolder(heroId, act1.id).getOrThrow()
            assertEquals(act1.id, repository.getCharacter(heroId).getOrThrow()!!.folderId)

            // Delete act1 moving contents to Default (null) -> hero moves to Default and survives
            repository.deleteFolderMovingContents(act1.id, null).getOrThrow()
            assertNull(repository.getCharacter(heroId).getOrThrow()!!.folderId)
            assertFalse(repository.observeFolders().first().any { it.id == act1.id })

            // Cascade delete campaign -> deletes campaign and hero imported inside it, leaves Default hero intact
            repository.deleteFolderWithCharacters(campaign.id).getOrThrow()
            assertNull(repository.getCharacter(imported.id).getOrThrow())
            assertNotNull(repository.getCharacter(heroId).getOrThrow())
            assertTrue(repository.observeFolders().first().isEmpty())
        }
    }
}
