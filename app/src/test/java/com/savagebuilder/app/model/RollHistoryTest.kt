package com.savagebuilder.app.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@OptIn(ExperimentalCoroutinesApi::class)
class RollHistoryTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        SwadeCatalog.init(context)
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE)
        AppLanguageHolder.current = AppLanguage.RU
        tempRoot = Files.createTempDirectory("roll_history_test").toFile()
        repository = CharacterRepository(
            storageDir = File(tempRoot, "characters"),
            shareCacheDir = File(tempRoot, "shared"),
            portraitsDir = File(tempRoot, "portraits")
        )
    }

    @After
    fun tearDown() {
        LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE)
        AppLanguageHolder.current = AppLanguage.EN
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    @Test
    fun `serializer round-trip preserves rollHistory, handles legacy JSON, and caps oversized arrays`() {
        val entries = (1..10).map { idx ->
            RollHistoryEntry(
                id = "roll-$idx",
                timestampMs = 1_700_000_000_000L + idx,
                kind = if (idx % 2 == 0) RollKind.ATTACK else RollKind.DAMAGE,
                label = "Тест #$idx",
                traitDieSides = 8,
                traitRolls = listOf(8, 5),
                wildRolls = if (idx % 2 == 0) listOf(6, 2) else emptyList(),
                modifier = -2,
                traitTotal = 11,
                wildTotal = 6,
                finalResult = 11,
                isCriticalFailure = false,
                raises = 1,
                detailText = "Дистанция: Средняя (-2)",
                modifierBreakdown = "Раны −1 • Дистанция −2",
                magazineWarning = if (idx == 1) "Последний патрон!" else null,
                isMagazineEmptyWarning = false
            )
        }

        val character = SwadeCharacter(
            id = "hero-history",
            name = "Стрелок",
            isFinalized = true,
            rollHistory = entries
        )
        val json = CharacterJsonSerializer.toJson(character)
        val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()
        assertEquals(character.rollHistory, parsed.rollHistory)

        // Raw JSON with >10 entries is capped at 10 on deserialization
        val oversizedJson = JSONObject(json).apply {
            val arr = getJSONArray("rollHistory")
            val extra = JSONArray()
            for (i in 0 until arr.length()) extra.put(arr.getJSONObject(i))
            repeat(2) { extraIdx ->
                extra.put(JSONObject().apply {
                    put("id", "extra-$extraIdx")
                    put("kind", RollKind.TRAIT.name)
                    put("label", "Лишний #$extraIdx")
                })
            }
            put("rollHistory", extra)
        }.toString()
        val cappedParsed = CharacterJsonSerializer.fromJson(oversizedJson).getOrThrow()
        assertEquals(10, cappedParsed.rollHistory.size)
        assertEquals("Тест #10", cappedParsed.rollHistory.last().label)

        // Legacy JSON without rollHistory works cleanly
        val legacyParsed = CharacterJsonSerializer.fromJson("""{"system":"SWADE","name":"Старый"}""").getOrThrow()
        assertTrue(legacyParsed.rollHistory.isEmpty())
    }

    @Test
    fun `ViewModel records all roll types, persists across sessions, and caps at 10`() = runTest {
        val weapon = SwadeCatalog.gearById("swade_core:gear_dagger")!!
        val bolt = SwadeCatalog.powerById("swade_core:power_bolt")!!
        val weaponEntry = InventoryEntry(
            uid = "dagger-1",
            catalogGearId = weapon.id,
            customName = weapon.nameRu,
            category = weapon.category,
            quantity = 1,
            unitCost = weapon.cost,
            unitWeightKg = weapon.weightKg,
            containerId = InventoryContainers.WORN_ID
        )

        val charId = repository.createCharacter(
            SwadeCharacter(
                name = "Авантюрист",
                agilityDie = 8L,
                smartsDie = 8L,
                strengthDie = 8L,
                skills = mapOf(
                    "swade_core:skill_fighting" to 8L,
                    "swade_core:skill_spellcasting" to 8L
                ),
                edgeIds = listOf("swade_core:edge_arcane_background_magic"),
                powerIds = listOf(bolt.id),
                inventoryItems = listOf(weaponEntry),
                gearIds = listOf(weapon.id),
                wounds = 1L,
                distracted = true,
                isFinalized = true
            )
        ).getOrThrow()

        val vm1 = CharacterSheetViewModel(repository, charId)
        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                vm1.uiState.first { !it.isLoading }
            }
        }
        assertTrue(vm1.uiState.value.character.rollHistory.isEmpty())

        // 7 trait rolls, then 1 of each specialized roll type (12 total -> oldest 2 trait rolls evicted)
        repeat(7) { idx ->
            vm1.rollDice(label = "Навык #$idx", dieSides = 8, bonusModifier = 1)
        }
        vm1.rollWeaponAttack(weaponEntry)
        vm1.rollWeaponDamage(weaponEntry)
        vm1.castPower(bolt)
        vm1.rollPowerDamage(bolt)
        vm1.rollRunning()

        val inMemoryHistory = vm1.uiState.value.character.rollHistory
        assertEquals(10, inMemoryHistory.size)
        assertEquals(
            listOf(
                RollKind.RUNNING,
                RollKind.DAMAGE,
                RollKind.POWER_CAST,
                RollKind.DAMAGE,
                RollKind.ATTACK,
                RollKind.TRAIT,
                RollKind.TRAIT,
                RollKind.TRAIT,
                RollKind.TRAIT,
                RollKind.TRAIT
            ),
            inMemoryHistory.map { it.kind }
        )
        assertEquals("Навык #2", inMemoryHistory.last().label)
        assertFalse(inMemoryHistory[4].modifierBreakdown.isNullOrBlank())

        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                repository.observeCharacters().first { list ->
                    list.firstOrNull { it.id == charId }?.rollHistory == inMemoryHistory
                }
            }
        }

        // Recreate ViewModel from disk to verify persistence across sessions
        val vm2 = CharacterSheetViewModel(repository, charId)
        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                vm2.uiState.first { !it.isLoading }
            }
        }
        assertEquals(inMemoryHistory, vm2.uiState.value.character.rollHistory)
        vm1.awaitPendingSavesForTest()
        vm2.awaitPendingSavesForTest()
    }
}
