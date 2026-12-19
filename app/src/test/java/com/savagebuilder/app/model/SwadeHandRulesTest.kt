package com.savagebuilder.app.model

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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
@OptIn(ExperimentalCoroutinesApi::class)
class SwadeHandRulesTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        SwadeCatalog.init(context)
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE)
        AppLanguageHolder.current = AppLanguage.RU
        tempRoot = Files.createTempDirectory("swade_hand_rules_test").toFile()
    }

    @After
    fun tearDown() {
        LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE)
        AppLanguageHolder.current = AppLanguage.EN
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    @Test
    fun `every core melee ranged and shield catalog item specifies handedness`() {
        val combatGear = SwadeCatalog.gear.filter {
            it.category == GearCategory.MELEE ||
                it.category == GearCategory.RANGED ||
                it.category == GearCategory.SHIELD
        }
        assertTrue(combatGear.isNotEmpty())
        val missing = combatGear.filter { it.handedness == null }
        assertTrue(
            "Expected all core melee/ranged/shield items to define handedness, missing: ${missing.map { it.id }}",
            missing.isEmpty()
        )
        assertEquals(GearHandedness.ONE_HANDED, SwadeCatalog.gearById("swade_core:gear_flintlock_pistol")!!.handedness)
        assertEquals(GearHandedness.TWO_HANDED, SwadeCatalog.gearById("swade_core:gear_katana")!!.handedness)
        assertEquals(GearHandedness.ONE_HANDED, SwadeCatalog.gearById("swade_core:gear_medium_shield")!!.handedness)
    }

    @Test
    fun `two flintlock pistols and katana enforce splitting merging and 2H auto-stowing`() {
        val pistolDef = SwadeCatalog.gearById("swade_core:gear_flintlock_pistol")!!
        val katanaDef = SwadeCatalog.gearById("swade_core:gear_katana")!!

        val draft = SwadeCharacter(
            name = "Дуэлянт",
            gearIds = listOf(pistolDef.id, pistolDef.id, katanaDef.id)
        )
        val finalized = InventoryContainers.ensureFinishedState(draft)

        // Initial auto-equip splits 2 pistols: 1 in MAIN_HAND, 1 ON_BELT, and Katana ON_BELT
        val mainPistol = SwadeHandRules.mainHandItem(finalized)
        assertNotNull(mainPistol)
        assertEquals(pistolDef.id, mainPistol!!.catalogGearId)
        assertEquals(1, mainPistol.quantity)
        assertEquals(1, mainPistol.effectiveLoadedAmmo())

        val beltPistol = finalized.inventoryItems.firstOrNull {
            it.catalogGearId == pistolDef.id && it.handState == EquippedHandState.ON_BELT
        }
        assertNotNull(beltPistol)
        assertEquals(1, beltPistol!!.quantity)

        // Equip 2nd pistol to OFF_HAND
        val (dualWielding, errOff) = SwadeHandRules.equipItemToHand(
            finalized,
            beltPistol.uid,
            EquippedHandState.OFF_HAND
        )
        assertNull(errOff)
        assertEquals(pistolDef.id, SwadeHandRules.mainHandItem(dualWielding)?.catalogGearId)
        assertEquals(pistolDef.id, SwadeHandRules.offHandItem(dualWielding)?.catalogGearId)
        assertEquals(-2, SwadeHandRules.offHandAttackPenalty(dualWielding, SwadeHandRules.offHandItem(dualWielding)!!))

        // Equip 2H Katana -> auto-stows BOTH pistols and merges matching unmodified pistols on belt back into qty=2
        val katanaEntry = dualWielding.inventoryItems.first { it.catalogGearId == katanaDef.id }
        val (withKatana, errKatana) = SwadeHandRules.equipItemToHand(dualWielding, katanaEntry.uid)
        assertNull(errKatana)
        assertEquals(katanaDef.id, SwadeHandRules.bothHandsItem(withKatana)?.catalogGearId)
        assertNull(SwadeHandRules.mainHandItem(withKatana))
        assertNull(SwadeHandRules.offHandItem(withKatana))
        val mergedPistols = withKatana.inventoryItems.filter { it.catalogGearId == pistolDef.id }
        assertEquals(1, mergedPistols.size)
        assertEquals(2, mergedPistols.first().quantity)
        assertEquals(EquippedHandState.ON_BELT, mergedPistols.first().handState)

        // Stow Katana -> hands completely empty
        val emptyHands = SwadeHandRules.stowItemToBelt(withKatana, katanaEntry.uid)
        assertNull(SwadeHandRules.bothHandsItem(emptyHands))
        assertNull(SwadeHandRules.mainHandItem(emptyHands))
        assertNull(SwadeHandRules.offHandItem(emptyHands))
        assertTrue(emptyHands.inventoryItems.none { it.isHeldInHand() })

        // Taking 1 pistol from the merged stack of 2 splits 1 into MAIN_HAND and leaves 1 ON_BELT
        val mergedUid = emptyHands.inventoryItems.first { it.catalogGearId == pistolDef.id }.uid
        val (oneDrawn, _) = SwadeHandRules.equipItemToHand(emptyHands, mergedUid)
        val pistolsAfterDraw = oneDrawn.inventoryItems.filter { it.catalogGearId == pistolDef.id }
        assertEquals(2, pistolsAfterDraw.size)
        assertEquals(1, pistolsAfterDraw.count { it.handState == EquippedHandState.MAIN_HAND && it.quantity == 1 })
        assertEquals(1, pistolsAfterDraw.count { it.handState == EquippedHandState.ON_BELT && it.quantity == 1 })
    }

    @Test
    fun `shield and melee parry bonuses apply only while held in hand`() {
        val rapier = SwadeCatalog.gearById("swade_core:gear_rapier")!! // +1 Parry
        val shield = SwadeCatalog.gearById("swade_core:gear_medium_shield")!! // +2 Parry

        val base = SwadeCharacter(
            name = "Фехтовальщик",
            isFinalized = true,
            handsInitialized = true,
            skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_fighting" to 8L), // base Parry 6
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "w_rapier",
                    catalogGearId = rapier.id,
                    category = rapier.category,
                    parryBonus = rapier.parryBonus,
                    containerId = InventoryContainers.WORN_ID,
                    handState = EquippedHandState.ON_BELT
                ),
                InventoryEntry(
                    uid = "s_med",
                    catalogGearId = shield.id,
                    category = shield.category,
                    parryBonus = shield.parryBonus,
                    containerId = InventoryContainers.WORN_ID,
                    handState = EquippedHandState.ON_BELT
                )
            )
        )

        // Both on belt -> Parry = 2 + 8/2 = 6
        assertEquals(6, SwadeCalculator.calculateDerivedStats(base).parry)

        // Equip rapier in main hand -> Parry = 6 + 1 = 7
        val (withRapier, _) = SwadeHandRules.equipItemToHand(base, "w_rapier", EquippedHandState.MAIN_HAND)
        assertEquals(7, SwadeCalculator.calculateDerivedStats(withRapier).parry)

        // Equip shield in off hand -> Parry = 6 + 1 + 2 = 9
        val (withBoth, _) = SwadeHandRules.equipItemToHand(withRapier, "s_med", EquippedHandState.OFF_HAND)
        assertEquals(9, SwadeCalculator.calculateDerivedStats(withBoth).parry)

        // Stow shield back to belt -> Parry drops back to 7
        val stowedShield = SwadeHandRules.stowItemToBelt(withBoth, "s_med")
        assertEquals(7, SwadeCalculator.calculateDerivedStats(stowedShield).parry)
    }

    @Test
    fun `one arm blocks two handed weapons and off hand while ambidextrous removes -2 penalty`() {
        val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!!
        val katana = SwadeCatalog.gearById("swade_core:gear_katana")!!

        val oneArmHero = SwadeCharacter(
            name = "Однорукий",
            isFinalized = true,
            handsInitialized = true,
            hindrances = listOf(SwadeHandRules.HINDRANCE_ONE_ARM),
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "d1",
                    catalogGearId = dagger.id,
                    category = dagger.category,
                    quantity = 2,
                    containerId = InventoryContainers.WORN_ID,
                    handState = EquippedHandState.ON_BELT
                ),
                InventoryEntry(
                    uid = "k1",
                    catalogGearId = katana.id,
                    category = katana.category,
                    containerId = InventoryContainers.WORN_ID,
                    handState = EquippedHandState.ON_BELT
                )
            )
        )

        val (_, err2h) = SwadeHandRules.equipItemToHand(oneArmHero, "k1")
        assertNotNull(err2h)
        assertTrue(err2h!!.contains("двуручное"))

        val (_, errOff) = SwadeHandRules.equipItemToHand(oneArmHero, "d1", EquippedHandState.OFF_HAND)
        assertNotNull(errOff)
        assertTrue(errOff!!.contains("Вторая рука"))

        val (mainOnly, errMain) = SwadeHandRules.equipItemToHand(oneArmHero, "d1", EquippedHandState.MAIN_HAND)
        assertNull(errMain)
        assertEquals(1, SwadeHandRules.mainHandItem(mainOnly)?.quantity)

        // Gaining One Arm via sanitizeHandLoadout stows off-hand & 2H gear
        val forcedOff = oneArmHero.copy(
            hindrances = emptyList(),
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "k1",
                    catalogGearId = katana.id,
                    category = katana.category,
                    containerId = InventoryContainers.WORN_ID,
                    handState = EquippedHandState.BOTH_HANDS
                )
            )
        )
        val afterHindrance = SwadeHandRules.sanitizeHandLoadout(
            forcedOff.copy(hindrances = listOf(SwadeHandRules.HINDRANCE_ONE_ARM))
        )
        assertNull(SwadeHandRules.bothHandsItem(afterHindrance))
        assertEquals(EquippedHandState.ON_BELT, afterHindrance.inventoryItems.first().handState)

        // Ambidextrous removes -2 off-hand penalty
        val ambiHero = SwadeCharacter(
            name = "Амбидекстр",
            edgeIds = listOf(SwadeHandRules.EDGE_AMBIDEXTROUS),
            isFinalized = true
        )
        val offDagger = InventoryEntry(
            uid = "d_off",
            catalogGearId = dagger.id,
            category = dagger.category,
            handState = EquippedHandState.OFF_HAND
        )
        assertEquals(0, SwadeHandRules.offHandAttackPenalty(ambiHero, offDagger))
    }

    @Test
    fun `dual attack validates edges and rolls both hands with independent ammo tracking`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_dual"), File(tempRoot, "share_dual"))
            val pistol = SwadeCatalog.gearById("swade_core:gear_flintlock_pistol")!!
            val katana = SwadeCatalog.gearById("swade_core:gear_katana")!!

            val hero = SwadeCharacter(
                name = "Стрелок с двумя стволами",
                isFinalized = true,
                handsInitialized = true,
                skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_shooting" to 8L),
                edgeIds = listOf(SwadeHandRules.EDGE_TWO_GUN_KID),
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "p1",
                        catalogGearId = pistol.id,
                        category = pistol.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 1,
                        handState = EquippedHandState.MAIN_HAND
                    ),
                    InventoryEntry(
                        uid = "p2",
                        catalogGearId = pistol.id,
                        category = pistol.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 1,
                        handState = EquippedHandState.OFF_HAND
                    ),
                    InventoryEntry(
                        uid = "k1",
                        catalogGearId = katana.id,
                        category = katana.category,
                        containerId = InventoryContainers.WORN_ID,
                        handState = EquippedHandState.ON_BELT
                    )
                )
            )
            val charId = repo.createCharacter(hero).getOrThrow()
            val vm = CharacterSheetViewModel(repo, charId)
            vm.uiState.first { !it.isLoading }

            assertTrue(SwadeHandRules.dualAttackStatus(vm.uiState.value.character).first)

            // Roll dual attack -> deducts 1 from EACH pistol's magazine, records 1 unified roll entry containing both hands, applies -2 only to off-hand
            vm.rollDualAttack()
            val updated = vm.uiState.value.character
            assertEquals(0, updated.inventoryItems.first { it.uid == "p1" }.loadedAmmo)
            assertEquals(0, updated.inventoryItems.first { it.uid == "p2" }.loadedAmmo)
            assertEquals(1, updated.rollHistory.size)
            val unifiedEntry = updated.rollHistory.first()
            val hands = unifiedEntry.dualHandRolls
            assertNotNull(hands)
            assertEquals(2, hands!!.size)
            assertEquals(0, hands[0].modifier)
            assertEquals(-2, hands[1].modifier)
            assertTrue(hands[1].modifierBreakdown!!.contains("−2"))

            // Attempting to attack with stowed katana on belt emits error and leaves history unchanged
            vm.rollWeaponAttack(updated.inventoryItems.first { it.uid == "k1" })
            val beltErr = vm.uiEvents.first() as com.savagebuilder.app.viewmodel.UiEvent.ShowMessage
            assertTrue(beltErr.isError)
            assertEquals(1, vm.uiState.value.character.rollHistory.size)

            // JSON serialization preserves handsInitialized, handState, and dualHandRolls
            val json = CharacterJsonSerializer.toJson(updated)
            val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()
            assertTrue(parsed.handsInitialized)
            assertEquals(EquippedHandState.MAIN_HAND, parsed.inventoryItems.first { it.uid == "p1" }.handState)
            assertEquals(EquippedHandState.OFF_HAND, parsed.inventoryItems.first { it.uid == "p2" }.handState)
            assertEquals(EquippedHandState.ON_BELT, parsed.inventoryItems.first { it.uid == "k1" }.handState)
            assertEquals(2, parsed.rollHistory.first().dualHandRolls?.size)
            vm.awaitPendingSavesForTest()
        }
    }

    @Test
    fun `ambidextrous added or reverted via advance dynamically updates off-hand penalty`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_ambi"), File(tempRoot, "share_ambi"))
            val pistol = SwadeCatalog.gearById("swade_core:gear_flintlock_pistol")!!
            val hero = SwadeCharacter(
                name = "Стрелок без амбидекстрии",
                isFinalized = true,
                handsInitialized = true,
                agilityDie = 8L,
                skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_shooting" to 8L),
                edgeIds = listOf(SwadeHandRules.EDGE_TWO_GUN_KID),
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "p_main",
                        catalogGearId = pistol.id,
                        category = pistol.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 5,
                        handState = EquippedHandState.MAIN_HAND
                    ),
                    InventoryEntry(
                        uid = "p_off",
                        catalogGearId = pistol.id,
                        category = pistol.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 5,
                        handState = EquippedHandState.OFF_HAND
                    )
                )
            )
            val charId = repo.createCharacter(hero).getOrThrow()
            val vm = CharacterSheetViewModel(repo, charId)
            vm.uiState.first { !it.isLoading }

            val initialOff = SwadeHandRules.offHandItem(vm.uiState.value.character)!!
            assertFalse(SwadeHandRules.hasAmbidextrous(vm.uiState.value.character))
            assertEquals(-2, SwadeHandRules.offHandAttackPenalty(vm.uiState.value.character, initialOff))

            // Gain Ambidextrous via Advance #1 -> penalty becomes 0
            vm.applyAdvanceReward(1, AdvanceRewardAction.TakeEdge(SwadeHandRules.EDGE_AMBIDEXTROUS)) {}
            val afterAdvance = vm.uiState.value.character
            assertTrue(SwadeHandRules.hasAmbidextrous(afterAdvance))
            assertEquals(0, SwadeHandRules.offHandAttackPenalty(afterAdvance, SwadeHandRules.offHandItem(afterAdvance)!!))

            vm.rollDualAttack()
            val ambiDualHands = vm.uiState.value.character.rollHistory.first().dualHandRolls!!
            assertEquals(0, ambiDualHands[1].modifier)
            assertTrue(ambiDualHands[1].modifierBreakdown!!.contains("Амбидекстр"))

            // Revert Advance #1 -> penalty switches back to -2
            vm.revertLatestAdvance {}
            val afterRevert = vm.uiState.value.character
            assertFalse(SwadeHandRules.hasAmbidextrous(afterRevert))
            assertEquals(-2, SwadeHandRules.offHandAttackPenalty(afterRevert, SwadeHandRules.offHandItem(afterRevert)!!))
            vm.awaitPendingSavesForTest()
        }
    }
}
