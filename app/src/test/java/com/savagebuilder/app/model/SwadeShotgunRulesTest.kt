package com.savagebuilder.app.model

import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@OptIn(ExperimentalCoroutinesApi::class)
class SwadeShotgunRulesTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        SwadeCatalog.init(context)
        tempRoot = Files.createTempDirectory("shotgun_rules_test").toFile()
        repository = CharacterRepository(
            storageDir = File(tempRoot, "characters"),
            shareCacheDir = File(tempRoot, "shared"),
            portraitsDir = File(tempRoot, "portraits")
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    private fun makeShotgun(
        uid: String = "sg_1",
        gearId: String = "swade_core:gear_double_barrel_shotgun",
        loaded: Int = 2,
        ammoTypeId: String? = null
    ) = InventoryEntry(
        uid = uid,
        catalogGearId = gearId,
        category = GearCategory.RANGED,
        quantity = 1,
        loadedAmmo = loaded,
        loadedAmmoTypeId = ammoTypeId,
        handState = EquippedHandState.BOTH_HANDS
    )

    private fun makeAmmo(uid: String, gearId: String, rounds: Int) = InventoryEntry(
        uid = uid,
        catalogGearId = gearId,
        category = GearCategory.AMMO,
        quantity = rounds,
        isAmmoNormalized = true
    )

    @Test
    fun identifiesShotgunsAndBothDoubleBarrelModels() {
        val db = makeShotgun(gearId = "swade_core:gear_double_barrel_shotgun")
        val sawed = makeShotgun(gearId = "swade_core:gear_sawed_off_shotgun")
        val pump = makeShotgun(gearId = "swade_core:gear_pump_shotgun", loaded = 6)
        val street = makeShotgun(gearId = "swade_core:gear_streetsweeper", loaded = 12)
        val pistol = InventoryEntry(uid = "p_1", catalogGearId = "swade_core:gear_colt_peacemaker", category = GearCategory.RANGED)

        assertTrue(SwadeShotgunRules.isShotgun(db))
        assertTrue(SwadeShotgunRules.isShotgun(sawed))
        assertTrue(SwadeShotgunRules.isShotgun(pump))
        assertTrue(SwadeShotgunRules.isShotgun(street))
        assertFalse(SwadeShotgunRules.isShotgun(pistol))

        assertTrue(SwadeShotgunRules.isDoubleBarrel(db))
        assertTrue(SwadeShotgunRules.isDoubleBarrel(sawed))
        assertFalse(SwadeShotgunRules.isDoubleBarrel(pump))
        assertFalse(SwadeShotgunRules.isDoubleBarrel(street))

        assertTrue(SwadeShotgunRules.canFireDoubleBarrel(db.copy(loadedAmmo = 2)))
        assertFalse(SwadeShotgunRules.canFireDoubleBarrel(db.copy(loadedAmmo = 1)))
        assertFalse(SwadeShotgunRules.canFireDoubleBarrel(db.copy(loadedAmmo = 0)))
    }

    @Test
    fun switchAmmoTypeUnloadsToZeroReturnsOldTypeAndCreatesStackWhenMissing() {
        val hero = SwadeCharacter(
            id = "h_sw1",
            name = "Hero",
            inventoryItems = listOf(
                makeShotgun(uid = "sg", gearId = "swade_core:gear_pump_shotgun", loaded = 4, ammoTypeId = null)
            )
        )

        val outcome = SwadeShotgunRules.switchAmmoType(hero, "sg", AppLanguage.RU)
        assertTrue(outcome is SwadeShotgunRules.SwitchAmmoOutcome.Success)
        val success = outcome as SwadeShotgunRules.SwitchAmmoOutcome.Success
        assertEquals(ShotgunAmmoType.SLUGS, success.newAmmoType)
        assertEquals(4, success.returnedRounds)

        val sgAfter = success.updatedCharacter.inventoryItems.first { it.uid == "sg" }
        assertEquals(0, sgAfter.loadedAmmo)
        assertEquals(SwadeShotgunRules.SLUG_GEAR_ID, sgAfter.loadedAmmoTypeId)

        val buckshotAfter = success.updatedCharacter.inventoryItems.firstOrNull {
            it.catalogGearId == SwadeShotgunRules.BUCKSHOT_GEAR_ID
        }
        assertEquals(4, buckshotAfter?.quantity)
        assertTrue(buckshotAfter?.isAmmoNormalized == true)
    }

    @Test
    fun switchAmmoTypeMergesReturnedShellsIntoExistingStack() {
        val hero = SwadeCharacter(
            id = "h_sw2",
            name = "Hero",
            inventoryItems = listOf(
                makeShotgun(uid = "sg", gearId = "swade_core:gear_double_barrel_shotgun", loaded = 2, ammoTypeId = SwadeShotgunRules.SLUG_GEAR_ID),
                makeAmmo("a_slug", SwadeShotgunRules.SLUG_GEAR_ID, 5)
            )
        )

        val outcome = SwadeShotgunRules.switchAmmoType(hero, "sg", AppLanguage.EN)
            as SwadeShotgunRules.SwitchAmmoOutcome.Success
        assertEquals(ShotgunAmmoType.BUCKSHOT, outcome.newAmmoType)
        val sgAfter = outcome.updatedCharacter.inventoryItems.first { it.uid == "sg" }
        assertEquals(0, sgAfter.loadedAmmo)
        assertEquals(SwadeShotgunRules.BUCKSHOT_GEAR_ID, sgAfter.loadedAmmoTypeId)

        val slugStacks = outcome.updatedCharacter.inventoryItems.filter {
            it.catalogGearId == SwadeShotgunRules.SLUG_GEAR_ID
        }
        assertEquals(1, slugStacks.size)
        assertEquals(7, slugStacks.first().quantity)
    }

    @Test
    fun buckshotAndSlugParametersMatchSwadeRules() {
        val buck = makeShotgun(ammoTypeId = SwadeShotgunRules.BUCKSHOT_GEAR_ID)
        val slug = makeShotgun(ammoTypeId = SwadeShotgunRules.SLUG_GEAR_ID)

        assertEquals(2, SwadeShotgunRules.attackBonus(buck))
        assertEquals(0, SwadeShotgunRules.attackBonus(slug))

        assertFalse(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(buck))
        assertTrue(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(slug))

        assertEquals("3d6", SwadeShotgunRules.damageFormula(buck, CombatRangeBand.SHORT))
        assertEquals("2d6", SwadeShotgunRules.damageFormula(buck, CombatRangeBand.MEDIUM))
        assertEquals("1d6", SwadeShotgunRules.damageFormula(buck, CombatRangeBand.LONG))

        assertEquals("2d10", SwadeShotgunRules.damageFormula(slug, CombatRangeBand.SHORT))
        assertEquals("2d10", SwadeShotgunRules.damageFormula(slug, CombatRangeBand.MEDIUM))
        assertEquals("2d10", SwadeShotgunRules.damageFormula(slug, CombatRangeBand.LONG))
        assertEquals("2d10", SwadeShotgunRules.damageFormula(slug, CombatRangeBand.EXTREME))
    }

    @Test
    fun reloadConsumesOnlyActiveAmmoTypeAndNeverOppositeType() {
        val sg = makeShotgun(uid = "sg", gearId = "swade_core:gear_double_barrel_shotgun", loaded = 0, ammoTypeId = SwadeShotgunRules.SLUG_GEAR_ID)
        val buckStack = makeAmmo("a_buck", SwadeShotgunRules.BUCKSHOT_GEAR_ID, 10)
        val slugStack = makeAmmo("a_slug", SwadeShotgunRules.SLUG_GEAR_ID, 1)
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    id = "h_reload",
                    name = "Hero",
                    isFinalized = true,
                    inventoryItems = listOf(sg, buckStack, slugStack)
                )
            ).getOrThrow()
        }
        val vm = CharacterSheetViewModel(repository, heroId)
        val loaded = runBlocking { vm.uiState.first { !it.isLoading } }
        val weapon = loaded.character.inventoryItems.first { it.uid == "sg" }

        vm.reloadWeapon(weapon)
        val after = vm.uiState.value.character
        val sgAfter = after.inventoryItems.first { it.uid == "sg" }
        assertEquals(1, sgAfter.loadedAmmo)
        assertEquals(10, after.inventoryItems.first { it.catalogGearId == SwadeShotgunRules.BUCKSHOT_GEAR_ID }.quantity)
        assertTrue(after.inventoryItems.none { it.catalogGearId == SwadeShotgunRules.SLUG_GEAR_ID })
    }

    @Test
    fun doubleBarrelAttackConsumesTwoShellsAndDamageAddsFlatFourForBothAmmoTypes() {
        val sg = makeShotgun(uid = "sg", gearId = "swade_core:gear_sawed_off_shotgun", loaded = 2, ammoTypeId = SwadeShotgunRules.BUCKSHOT_GEAR_ID)
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    id = "h_db",
                    name = "Hero",
                    isFinalized = true,
                    skills = mapOf("swade_core:skill_shooting" to 8L),
                    inventoryItems = listOf(sg)
                )
            ).getOrThrow()
        }
        val vm = CharacterSheetViewModel(repository, heroId)
        runBlocking { vm.uiState.first { !it.isLoading } }

        // Attack at medium range with double barrel consumes 2 shells and remembers MEDIUM
        vm.rollWeaponAttack(sg, CombatRangeBand.MEDIUM, doubleBarrel = true)
        val afterAtk = vm.uiState.value.character
        assertEquals(0, afterAtk.inventoryItems.first { it.uid == "sg" }.loadedAmmo)

        // Last attack range was MEDIUM -> buckshot damage uses 2d6 + 4 flat bonus
        vm.rollWeaponDamage(sg, withRaise = false, rangeBandOverride = null, doubleBarrel = true)
        val dmgBuck = vm.uiState.value.lastDiceRoll!!
        assertEquals(4, dmgBuck.modifier)
        assertTrue(dmgBuck.detailText.orEmpty().contains("2d6"))

        // Override to LONG -> 1d6 (formatted as d6 [...]) + 4
        vm.rollWeaponDamage(sg, withRaise = false, rangeBandOverride = CombatRangeBand.LONG, doubleBarrel = true)
        val dmgLong = vm.uiState.value.lastDiceRoll!!
        assertEquals(4, dmgLong.modifier)
        assertTrue(dmgLong.detailText.orEmpty().contains("d6 ["))

        // Switch to slugs -> 2d10 + 4
        vm.switchShotgunAmmo(afterAtk.inventoryItems.first { it.uid == "sg" })
        val slugWeapon = vm.uiState.value.character.inventoryItems.first { it.uid == "sg" }
        vm.rollWeaponDamage(slugWeapon, withRaise = false, rangeBandOverride = null, doubleBarrel = true)
        val dmgSlug = vm.uiState.value.lastDiceRoll!!
        assertEquals(4, dmgSlug.modifier)
        assertTrue(dmgSlug.detailText.orEmpty().contains("2d10"))
    }

    @Test
    fun jsonCodecPreservesLoadedAmmoTypeIdAndOmitsWhenNull() {
        val withType = SwadeCharacter(
            id = "j1",
            name = "Hero",
            inventoryItems = listOf(makeShotgun(uid = "sg1", ammoTypeId = SwadeShotgunRules.SLUG_GEAR_ID))
        )
        val jsonWith = CharacterJsonSerializer.toJson(withType)
        assertTrue(jsonWith.contains("loadedAmmoTypeId"))
        val decodedWith = CharacterJsonSerializer.fromJson(jsonWith).getOrThrow()
        assertEquals(SwadeShotgunRules.SLUG_GEAR_ID, decodedWith.inventoryItems.first().loadedAmmoTypeId)

        val withoutType = SwadeCharacter(
            id = "j2",
            name = "Hero",
            inventoryItems = listOf(makeShotgun(uid = "sg2", ammoTypeId = null))
        )
        val jsonWithout = CharacterJsonSerializer.toJson(withoutType)
        assertFalse(jsonWithout.contains("loadedAmmoTypeId"))
        val decodedWithout = CharacterJsonSerializer.fromJson(jsonWithout).getOrThrow()
        assertNull(decodedWithout.inventoryItems.first().loadedAmmoTypeId)
    }

    @Test
    fun buckshotAddsPlusTwoToBothTraitAndWildDieWithoutExploding() {
        // Exact scenario: Shooting d8 rolls 6, Wild d6 rolls 2, buckshot +2 -> 8 and 4, 1 raise, no explosion.
        val deterministicRandom = object : kotlin.random.Random() {
            private val seq = intArrayOf(6, 2)
            private var idx = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = seq[idx++ % seq.size].coerceIn(from, until - 1)
        }
        val roll = SwadeDiceRoller.rollTrait(
            label = "Shotgun — Attack",
            dieSides = 8,
            modifier = 2,
            random = deterministicRandom,
            includeWildDie = true
        )
        assertEquals(listOf(6), roll.traitRolls)
        assertEquals(listOf(2), roll.wildRolls)
        assertEquals(8, roll.traitTotal)
        assertEquals(4, roll.wildTotal)
        assertEquals(8, roll.finalResult)
        assertEquals(1, roll.raises)
        assertFalse(roll.visualDice.any { it.isExplodedExtra })
    }

    @Test
    fun buckshotAttackIncludesPlusTwoModifierAndBreakdownAndSlugDoesNot() {
        val prevLang = com.savagebuilder.app.data.AppLanguageHolder.current
        com.savagebuilder.app.data.AppLanguageHolder.current = AppLanguage.RU
        try {
            val sg = makeShotgun(
                uid = "sg_atk",
                gearId = "swade_core:gear_pump_shotgun",
                loaded = 6,
                ammoTypeId = SwadeShotgunRules.BUCKSHOT_GEAR_ID
            )
            val heroId = runBlocking {
                repository.createCharacter(
                    SwadeCharacter(
                        id = "h_atk_bonus",
                        name = "Hero",
                        isFinalized = true,
                        skills = mapOf("swade_core:skill_shooting" to 8L),
                        inventoryItems = listOf(sg)
                    )
                ).getOrThrow()
            }
            val vm = CharacterSheetViewModel(repository, heroId)
            runBlocking { vm.uiState.first { !it.isLoading } }

            vm.rollWeaponAttack(sg, CombatRangeBand.SHORT)
            val buckRoll = vm.uiState.value.lastDiceRoll!!
            assertEquals(2, buckRoll.modifier)
            assertEquals(buckRoll.traitRolls.sum() + 2, buckRoll.traitTotal)
            assertEquals(buckRoll.wildRolls.sum() + 2, buckRoll.wildTotal)
            assertTrue(buckRoll.modifierBreakdown.orEmpty().contains("Картечь +2"))

            vm.switchShotgunAmmo(vm.uiState.value.character.inventoryItems.first { it.uid == "sg_atk" })
            val slugWeapon = vm.uiState.value.character.inventoryItems.first { it.uid == "sg_atk" }
                .copy(loadedAmmo = 6)
            vm.rollWeaponAttack(slugWeapon, CombatRangeBand.SHORT)
            val slugRoll = vm.uiState.value.lastDiceRoll!!
            assertEquals(0, slugRoll.modifier)
            assertFalse(slugRoll.modifierBreakdown.orEmpty().contains("Картечь"))
        } finally {
            com.savagebuilder.app.data.AppLanguageHolder.current = prevLang
        }
    }

    @Test
    fun blunderbussIsFixedBuckshotShotgunUsingShotAndPowder() {
        val blunderbuss = makeShotgun(
            uid = "bb_1",
            gearId = SwadeShotgunRules.BLUNDERBUSS_GEAR_ID,
            loaded = 1,
            ammoTypeId = SwadeShotgunRules.SLUG_GEAR_ID // must still behave as buckshot
        )
        assertTrue(SwadeShotgunRules.isShotgun(blunderbuss))
        assertTrue(SwadeShotgunRules.isFixedBuckshotShotgun(blunderbuss))
        assertFalse(SwadeShotgunRules.canSwitchAmmoType(blunderbuss))
        assertFalse(SwadeShotgunRules.isDoubleBarrel(blunderbuss))
        assertEquals(ShotgunAmmoType.BUCKSHOT, SwadeShotgunRules.effectiveAmmoType(blunderbuss))
        assertEquals(SwadeShotgunRules.SHOT_POWDER_GEAR_ID, SwadeShotgunRules.effectiveAmmoGearId(blunderbuss))
        assertEquals("Пули и порох", SwadeShotgunRules.ammoInventoryLabel(blunderbuss, AppLanguage.RU))
        assertEquals("Shot & Powder", SwadeShotgunRules.ammoInventoryLabel(blunderbuss, AppLanguage.EN))
        assertEquals(2, SwadeShotgunRules.attackBonus(blunderbuss))
        assertFalse(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(blunderbuss))
        assertEquals("3d6", SwadeShotgunRules.damageFormula(blunderbuss, CombatRangeBand.SHORT))
        assertEquals("2d6", SwadeShotgunRules.damageFormula(blunderbuss, CombatRangeBand.MEDIUM))
        assertEquals("1d6", SwadeShotgunRules.damageFormula(blunderbuss, CombatRangeBand.LONG))

        val powder = makeAmmo("a_pw", SwadeShotgunRules.SHOT_POWDER_GEAR_ID, 5)
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    id = "h_bb",
                    name = "Musketeer",
                    isFinalized = true,
                    skills = mapOf("swade_core:skill_shooting" to 8L),
                    inventoryItems = listOf(blunderbuss, powder)
                )
            ).getOrThrow()
        }

        // Switching ammo type is disallowed for Blunderbuss
        val switchOutcome = SwadeShotgunRules.switchAmmoType(
            SwadeCharacter(id = "x", name = "X", inventoryItems = listOf(blunderbuss)),
            "bb_1",
            AppLanguage.RU
        )
        assertTrue(switchOutcome is SwadeShotgunRules.SwitchAmmoOutcome.NotShotgun)

        val vm = CharacterSheetViewModel(repository, heroId)
        val prevLang = com.savagebuilder.app.data.AppLanguageHolder.current
        com.savagebuilder.app.data.AppLanguageHolder.current = AppLanguage.RU
        try {
            runBlocking { vm.uiState.first { !it.isLoading } }

            // Extreme range is rejected for Blunderbuss
            vm.rollWeaponAttack(blunderbuss, CombatRangeBand.EXTREME)
            assertNull(vm.uiState.value.lastDiceRoll)

            // Valid attack applies +2 and spends the single loaded shot
            vm.rollWeaponAttack(blunderbuss, CombatRangeBand.SHORT)
            val atk = vm.uiState.value.lastDiceRoll!!
            assertEquals(2, atk.modifier)
            assertTrue(atk.modifierBreakdown.orEmpty().contains("Картечь +2"))
            assertEquals(0, vm.uiState.value.character.inventoryItems.first { it.uid == "bb_1" }.loadedAmmo)

            // Reload deducts from shot & powder (5 -> 4)
            val emptyBb = vm.uiState.value.character.inventoryItems.first { it.uid == "bb_1" }
            assertEquals(5, SwadeShotgunRules.availableAmmoForActiveType(vm.uiState.value.character.inventoryItems, emptyBb))
            vm.reloadWeapon(emptyBb)
            val afterReload = vm.uiState.value.character
            assertEquals(1, afterReload.inventoryItems.first { it.uid == "bb_1" }.loadedAmmo)
            assertEquals(4, afterReload.inventoryItems.first { it.catalogGearId == SwadeShotgunRules.SHOT_POWDER_GEAR_ID }.quantity)
        } finally {
            com.savagebuilder.app.data.AppLanguageHolder.current = prevLang
        }
    }

    @Test
    fun doubleBarrelAttackAndDamageSupportAllBuckshotRangesRaiseAndEmptyMag() {
        val db = makeShotgun(
            uid = "db_all",
            gearId = "swade_core:gear_sawed_off_shotgun",
            loaded = 2,
            ammoTypeId = SwadeShotgunRules.BUCKSHOT_GEAR_ID
        )
        val shells = makeAmmo("a_db_bk", SwadeShotgunRules.BUCKSHOT_GEAR_ID, 20)
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    id = "h_db_all",
                    name = "Outlaw",
                    isFinalized = true,
                    skills = mapOf("swade_core:skill_shooting" to 6L),
                    inventoryItems = listOf(db, shells)
                )
            ).getOrThrow()
        }

        val vm = CharacterSheetViewModel(repository, heroId)
        val prevLang = com.savagebuilder.app.data.AppLanguageHolder.current
        com.savagebuilder.app.data.AppLanguageHolder.current = AppLanguage.RU
        try {
            runBlocking { vm.uiState.first { !it.isLoading } }

            // Firing double-barrel at MEDIUM range: +2 buckshot -2 medium = 0, consumes 2 shells -> 0/2
            vm.rollWeaponAttack(db, CombatRangeBand.MEDIUM, doubleBarrel = true)
            val atk = vm.uiState.value.lastDiceRoll!!
            assertEquals(0, atk.modifier)
            assertTrue("Expected Дуплет in attack detailText: ${atk.detailText}", atk.detailText.orEmpty().contains("Дуплет"))
            assertEquals(0, vm.uiState.value.character.inventoryItems.first { it.uid == "db_all" }.loadedAmmo)

            // Immediately rolling double-barrel damage at 0/2 still works for all 3 range bands & Raise!
            val emptyDb = vm.uiState.value.character.inventoryItems.first { it.uid == "db_all" }
            val cases = listOf(
                Triple(CombatRangeBand.SHORT, false, 3),
                Triple(CombatRangeBand.MEDIUM, false, 2),
                Triple(CombatRangeBand.LONG, false, 1),
                Triple(CombatRangeBand.SHORT, true, 4),
                Triple(CombatRangeBand.MEDIUM, true, 3),
                Triple(CombatRangeBand.LONG, true, 2)
            )
            cases.forEach { (band, raise, expectedBaseDiceCount) ->
                vm.rollWeaponDamage(emptyDb, withRaise = raise, rangeBandOverride = band, doubleBarrel = true)
                val dmg = vm.uiState.value.lastDiceRoll!!
                assertTrue("Expected Дуплет in damage label: ${dmg.label}", dmg.label.contains("Дуплет"))
                assertEquals(4, dmg.modifier)
                assertEquals(expectedBaseDiceCount, dmg.visualDice.count { !it.isExplodedExtra })
            }

            // Double-barrel attack with only 1 shell loaded is rejected
            val oneShellDb = emptyDb.copy(loadedAmmo = 1)
            runBlocking {
                repository.updateCharacter(
                    vm.uiState.value.character.copy(inventoryItems = listOf(oneShellDb, shells))
                )
            }
            val beforeRoll = vm.uiState.value.lastDiceRoll
            vm.rollWeaponAttack(oneShellDb, CombatRangeBand.SHORT, doubleBarrel = true)
            assertEquals(beforeRoll, vm.uiState.value.lastDiceRoll)
        } finally {
            com.savagebuilder.app.data.AppLanguageHolder.current = prevLang
        }
    }
}

