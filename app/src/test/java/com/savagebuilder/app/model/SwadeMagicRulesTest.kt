package com.savagebuilder.app.model

import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import com.savagebuilder.app.viewmodel.UiEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class SwadeMagicRulesTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        SwadeCatalog.init(context)
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE)
        AppLanguageHolder.current = AppLanguage.RU
        tempRoot = Files.createTempDirectory("magic_rules_test").toFile()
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
    fun `arcane traditions, power limits, and rank prerequisites follow SWADE rules`() {
        val plainWarrior = SwadeCharacter(name = "Воин")
        assertFalse(SwadeMagicRules.hasArcaneBackground(plainWarrior))
        assertEquals(0, SwadeMagicRules.powerLimit(plainWarrior))

        val mage = plainWarrior.copy(
            rank = "novice",
            edgeIds = listOf("swade_core:edge_arcane_background_magic")
        )
        assertTrue(SwadeMagicRules.hasArcaneBackground(mage))
        assertEquals(3, SwadeMagicRules.powerLimit(mage))
        assertEquals("swade_core:skill_spellcasting", SwadeMagicRules.primaryArcaneTradition(mage)?.skillId)

        val inventor = plainWarrior.copy(
            edgeIds = listOf("swade_core:edge_arcane_background_weird_science", "swade_core:edge_new_powers")
        )
        assertEquals(4, SwadeMagicRules.powerLimit(inventor)) // 2 base + 2 from New Powers

        val gifted = plainWarrior.copy(
            edgeIds = listOf("swade_core:edge_arcane_background_gifted")
        )
        assertEquals(1, SwadeMagicRules.powerLimit(gifted))

        val bolt = SwadeCatalog.powerById("swade_core:power_bolt")!!
        val fly = SwadeCatalog.powerById("swade_core:power_fly")!!
        assertTrue(SwadeMagicRules.canLearnPower(bolt, mage).first)
        assertFalse(SwadeMagicRules.canLearnPower(fly, mage).first) // Veteran required
        assertTrue(SwadeMagicRules.canLearnPower(fly, mage.copy(rank = "veteran")).first)

        assertEquals("Арканная защита", SwadeCatalog.powerById("swade_core:power_arcane_protection")?.nameRu)
        assertEquals("Обнаружение / Скрытие магии", SwadeCatalog.powerById("swade_core:power_detect_conceal_arcana")?.nameRu)
        assertEquals("Защита от стихии", SwadeCatalog.powerById("swade_core:power_environmental_protection")?.nameRu)
    }

    @Test
    fun `JSON serialization preserves learned powerIds and overcap negative powerPointsUsed`() {
        val mage = SwadeCharacter(
            name = "Архимаг",
            isFinalized = true,
            edgeIds = listOf("swade_core:edge_arcane_background_magic"),
            powerIds = listOf("swade_core:power_bolt", "swade_core:power_healing"),
            powerPointsUsed = -5L // 15/10 PP (overcap)
        )
        val json = CharacterJsonSerializer.toJson(mage)
        val decoded = CharacterJsonSerializer.fromJson(json).getOrThrow()

        assertEquals(listOf("swade_core:power_bolt", "swade_core:power_healing"), decoded.powerIds)
        assertEquals(-5L, decoded.powerPointsUsed)
        assertEquals(15, SwadeMagicRules.availablePowerPoints(decoded, 10))
    }

    @Test
    fun `CharacterSheetViewModel learns powers with over-limit warning, casts, rolls damage, and manages PP`() = runTest {
        val charId = repository.createCharacter(
            SwadeCharacter(
                name = "Чародей",
                isFinalized = true,
                rank = "novice",
                smartsDie = 8L,
                skills = mapOf("swade_core:skill_spellcasting" to 8L),
                edgeIds = listOf("swade_core:edge_arcane_background_magic")
            )
        ).getOrThrow()

        val vm = CharacterSheetViewModel(repository, charId)
        vm.uiState.first { !it.isLoading }

        val events = mutableListOf<UiEvent>()
        val job = launch { vm.uiEvents.collect { events.add(it) } }
        testScheduler.runCurrent()

        val bolt = SwadeCatalog.powerById("swade_core:power_bolt")!!
        val healing = SwadeCatalog.powerById("swade_core:power_healing")!!
        val light = SwadeCatalog.powerById("swade_core:power_light_darkness")!!
        val armor = SwadeCatalog.powerById("swade_core:power_arcane_protection")!!
        val fly = SwadeCatalog.powerById("swade_core:power_fly")!!

        // Rank-blocked power emits error and does not add
        vm.togglePowerSelection(fly)
        testScheduler.runCurrent()
        assertFalse(fly.id in vm.uiState.value.character.powerIds)
        assertTrue((events.last() as UiEvent.ShowMessage).isError)

        // Learn 4 powers (limit is 3 -> 4th warns about over-limit but succeeds)
        vm.togglePowerSelection(bolt)
        vm.togglePowerSelection(healing)
        vm.togglePowerSelection(light)
        vm.togglePowerSelection(armor)
        testScheduler.runCurrent()
        assertEquals(4, vm.uiState.value.character.powerIds.size)
        val lastMsg = events.last() as UiEvent.ShowMessage
        assertFalse(lastMsg.isError)
        assertTrue(lastMsg.message.contains("сверх лимита"))

        // Cast Bolt (cost 1 -> 9/10 PP left) and verify dice roll
        vm.castPower(bolt, castCost = 1, optionLabel = null)
        assertEquals(1L, vm.uiState.value.character.powerPointsUsed)
        assertNotNull(vm.uiState.value.lastDiceRoll)
        assertTrue(vm.uiState.value.lastDiceRoll!!.label.contains("Стрела"))

        // Cast Bolt amplified (cost 3 -> 6/10 PP left)
        vm.castPower(bolt, castCost = 3, optionLabel = "Усиление (+1d6 урона)")
        assertEquals(4L, vm.uiState.value.character.powerPointsUsed)
        assertTrue(vm.uiState.value.lastDiceRoll!!.detailText?.contains("Усиление") == true)

        // Roll Bolt damage (normal & raise)
        vm.rollPowerDamage(bolt, damageSpecOverride = "3d6", optionLabel = "Усиление")
        assertTrue(vm.uiState.value.lastDiceRoll!!.isDamageRoll)
        assertFalse(vm.uiState.value.lastDiceRoll!!.label.contains("Подъём"))

        vm.rollPowerDamage(bolt, damageSpecOverride = "3d6", optionLabel = "Усиление", withRaise = true)
        val raisePowerRoll = vm.uiState.value.lastDiceRoll!!
        assertTrue(raisePowerRoll.isDamageRoll)
        assertTrue(raisePowerRoll.label.contains("Подъём +1d6"))
        assertTrue(raisePowerRoll.detailText?.contains("Подъём d6 [") == true)
        assertTrue(raisePowerRoll.traitRolls.size >= 4)

        // Verify renamed EdgeCategory and resolved racial hindrance names
        assertEquals("Предыстории", EdgeCategory.BACKGROUND.titleRu)
        val android = SwadeCatalog.ancestryById("swade_core:race_android")!!
        val androidHindranceNames = android.abilities
            .filter { it.abilityId == "swade_core:ability_grant_hindrance" }
            .map { it.nameRu }
        assertEquals(listOf("Пацифизм", "Клятва"), androidHindranceNames)
        assertEquals(
            "Жажда крови",
            SwadeCatalog.ancestryById("swade_core:race_rakashan")!!.abilities
                .first { it.abilityId == "swade_core:ability_grant_hindrance" }.nameRu
        )
        assertEquals(
            "Кривые руки",
            SwadeCatalog.ancestryById("swade_core:race_elf")!!.abilities
                .first { it.abilityId == "swade_core:ability_grant_hindrance" }.nameRu
        )

        // Manual PP management: add over max, subtract, set exact, restore full
        vm.addPowerPoints(10L) // available was 6 -> 16/10 (used = -6)
        assertEquals(-6L, vm.uiState.value.character.powerPointsUsed)
        vm.subtractPowerPoints(2L) // 14/10 (used = -4)
        assertEquals(-4L, vm.uiState.value.character.powerPointsUsed)
        vm.setPowerPoints(2L) // 2/10 (used = 8)
        assertEquals(8L, vm.uiState.value.character.powerPointsUsed)

        // Refuses cast requiring 3 PP when only 2 PP available
        vm.castPower(healing, castCost = 3, optionLabel = null)
        testScheduler.runCurrent()
        assertEquals(8L, vm.uiState.value.character.powerPointsUsed)
        assertTrue((events.last() as UiEvent.ShowMessage).isError)

        // Restore 5 PP with Benny (available 2/10 -> 7/10, bennies 3 -> 2)
        vm.restorePowerPointsWithBenny()
        assertEquals(3L, vm.uiState.value.character.powerPointsUsed)
        assertEquals(2L, vm.uiState.value.character.bennies)

        // Restore 5 PP again capped at max (available 7/10 -> 10/10, bennies 2 -> 1)
        vm.restorePowerPointsWithBenny()
        assertEquals(0L, vm.uiState.value.character.powerPointsUsed)
        assertEquals(1L, vm.uiState.value.character.bennies)

        // Spend 6 PP and exhaust last benny, then ensure 0-benny restore emits error
        vm.subtractPowerPoints(6L)
        vm.restorePowerPointsWithBenny() // used 6 -> 1, bennies 1 -> 0
        assertEquals(1L, vm.uiState.value.character.powerPointsUsed)
        assertEquals(0L, vm.uiState.value.character.bennies)

        vm.restorePowerPointsWithBenny()
        testScheduler.runCurrent()
        assertEquals(1L, vm.uiState.value.character.powerPointsUsed)
        assertTrue((events.last() as UiEvent.ShowMessage).isError)

        // Full restore (from PP management dialog) resets to 10/10 (used = 0)
        vm.restoreFullPowerPoints()
        assertEquals(0L, vm.uiState.value.character.powerPointsUsed)

        job.cancel()
    }
}
