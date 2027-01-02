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
class SwadeInventoryTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private val trackedSheetVms = mutableListOf<CharacterSheetViewModel>()

    private fun createSheetVm(repo: CharacterRepository, charId: String): CharacterSheetViewModel =
        CharacterSheetViewModel(repo, charId).also { trackedSheetVms.add(it) }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        SwadeCatalog.init(context)
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE)
        AppLanguageHolder.current = AppLanguage.RU
        tempRoot = Files.createTempDirectory("swade_inventory_test").toFile()
    }

    @After
    fun tearDown() {
        runBlocking {
            trackedSheetVms.forEach { it.awaitPendingSavesForTest() }
            trackedSheetVms.clear()
        }
        LocalizationCatalog.setActiveLanguageCode(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE)
        AppLanguageHolder.current = AppLanguage.EN
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    @Test
    fun `ensureFinishedState initializes purse and auto-sorts into worn and backpack when backpack owned`() {
        val draft = SwadeCharacter(
            name = "Стрелок",
            gearIds = listOf(
                "swade_core:gear_dagger",
                "swade_core:gear_leather_armor",
                "swade_core:gear_backpack",
                "swade_core:gear_arrows_bolts",
                "swade_core:gear_arrows_bolts"
            )
        )
        val expectedSpent = listOf(
            "swade_core:gear_dagger",
            "swade_core:gear_leather_armor",
            "swade_core:gear_backpack",
            "swade_core:gear_arrows_bolts",
            "swade_core:gear_arrows_bolts"
        ).sumOf { SwadeCatalog.gearById(it)!!.cost }

        val finalized = InventoryContainers.ensureFinishedState(draft)

        assertTrue(finalized.isFinalized)
        assertEquals((500 - expectedSpent).toLong(), finalized.purseMoney)

        val containers = InventoryContainers.effectiveContainers(finalized)
        assertTrue(containers.any { it.id == InventoryContainers.WORN_ID })
        assertTrue(containers.any { it.id == InventoryContainers.BACKPACK_ID })

        val dagger = finalized.inventoryItems.first { it.catalogGearId == "swade_core:gear_dagger" }
        val armor = finalized.inventoryItems.first { it.catalogGearId == "swade_core:gear_leather_armor" }
        val backpack = finalized.inventoryItems.first { it.catalogGearId == InventoryContainers.BACKPACK_GEAR_ID }
        val arrows = finalized.inventoryItems.first { it.catalogGearId == "swade_core:gear_arrows_bolts" }

        assertEquals(InventoryContainers.WORN_ID, dagger.containerId)
        assertEquals(InventoryContainers.WORN_ID, armor.containerId)
        assertEquals(InventoryContainers.WORN_ID, backpack.containerId)
        assertEquals(InventoryContainers.BACKPACK_ID, arrows.containerId)
        assertEquals(10, arrows.quantity)
        assertTrue(arrows.isAmmoNormalized)
    }

    @Test
    fun `without backpack gear goes into worn and backpack container stays hidden`() {
        val draft = SwadeCharacter(
            name = "Без рюкзака",
            gearIds = listOf("swade_core:gear_dagger", "swade_core:gear_arrows_bolts")
        )

        val finalized = InventoryContainers.ensureFinishedState(draft)
        val containers = InventoryContainers.effectiveContainers(finalized)

        assertEquals(listOf(InventoryContainers.WORN_ID), containers.map { it.id })
        assertTrue(finalized.inventoryItems.all { it.containerId == InventoryContainers.WORN_ID })
    }

    @Test
    fun `armor and parry bonuses apply only from worn container while weight counts all containers`() {
        val chainMail = SwadeCatalog.gearById("swade_core:gear_chain_mail")!!
        val buckler = SwadeCatalog.gearById("swade_core:gear_buckler")!!

        val wornCharacter = SwadeCharacter(
            name = "Рыцарь",
            skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_fighting" to 6L),
            isFinalized = true,
            purseMoney = 100L,
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "armor-1",
                    catalogGearId = chainMail.id,
                    category = chainMail.category,
                    quantity = 1,
                    unitWeightKg = chainMail.weightKg,
                    armorBonus = chainMail.armorBonus,
                    containerId = InventoryContainers.WORN_ID
                ),
                InventoryEntry(
                    uid = "shield-1",
                    catalogGearId = buckler.id,
                    category = buckler.category,
                    quantity = 1,
                    unitWeightKg = buckler.weightKg,
                    parryBonus = buckler.parryBonus,
                    containerId = InventoryContainers.WORN_ID,
                    handState = EquippedHandState.MAIN_HAND
                )
            )
        )

        val statsWorn = SwadeCalculator.calculateDerivedStats(wornCharacter)
        val budgetWorn = SwadeCalculator.calculateBudget(wornCharacter)
        assertEquals(chainMail.armorBonus, statsWorn.armor)
        assertEquals(2 + (6 / 2) + buckler.parryBonus, statsWorn.parry)
        assertTrue(budgetWorn.totalWeight > 0.0)

        val beltShieldCharacter = wornCharacter.copy(
            inventoryItems = wornCharacter.inventoryItems.map {
                if (it.uid == "shield-1") it.copy(handState = EquippedHandState.ON_BELT) else it
            }
        )
        val statsBeltShield = SwadeCalculator.calculateDerivedStats(beltShieldCharacter)
        assertEquals(2 + (6 / 2), statsBeltShield.parry)

        val stowedCharacter = wornCharacter.copy(
            inventoryContainers = listOf(InventoryContainer("camp", "На базе")),
            inventoryItems = wornCharacter.inventoryItems.map { it.copy(containerId = "camp", handState = EquippedHandState.ON_BELT) }
        )

        val statsStowed = SwadeCalculator.calculateDerivedStats(stowedCharacter)
        val budgetStowed = SwadeCalculator.calculateBudget(stowedCharacter)
        assertEquals(0, statsStowed.armor)
        assertEquals(2 + (6 / 2), statsStowed.parry)
        assertEquals(budgetWorn.totalWeight, budgetStowed.totalWeight, 0.001)
    }

    @Test
    fun `json round-trip preserves finalized inventory containers and purse`() {
        val original = SwadeCharacter(
            id = "char-inv-1",
            name = "Мастер",
            isFinalized = true,
            purseMoney = 275L,
            inventoryContainers = listOf(InventoryContainer("pouch", "Поясная сумка", isSystem = false)),
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "item-1",
                    catalogGearId = "swade_core:gear_dagger",
                    customName = "Кинжал",
                    category = GearCategory.MELEE,
                    quantity = 2,
                    unitCost = 25,
                    unitWeightKg = 0.5,
                    containerId = InventoryContainers.WORN_ID
                ),
                InventoryEntry(
                    uid = "item-2",
                    catalogGearId = null,
                    customName = "Волшебный компас",
                    category = GearCategory.MISC,
                    quantity = 1,
                    unitCost = 0,
                    unitWeightKg = 0.2,
                    containerId = "pouch"
                )
            )
        )

        val json = CharacterJsonSerializer.toJson(original)
        val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()

        assertEquals(
            original,
            parsed.copy(
                ancestrySnapshot = null,
                useEmbeddedAncestrySnapshot = false,
                traitSnapshots = null
            )
        )
        assertTrue(parsed.traitSnapshots?.gear?.any { it.item.id == "swade_core:gear_dagger" } == true)
    }

    @Test
    fun `CharacterSheetViewModel supports purse add-sub-set, custom containers, move, and loot vs purchase`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars"), File(tempRoot, "share"))
            val charId = repo.createCharacter(
                InventoryContainers.ensureFinishedState(
                    SwadeCharacter(
                        name = "Искатель",
                        gearIds = listOf("swade_core:gear_backpack")
                    )
                )
            ).getOrThrow()

            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            assertEquals(450L, vm.uiState.value.character.purseMoney)

            // Purse actions: Add, Subtract, Set
            vm.addPurseMoney(150L)
            assertEquals(600L, vm.uiState.value.character.purseMoney)
            vm.subtractPurseMoney(100L)
            assertEquals(500L, vm.uiState.value.character.purseMoney)
            vm.setPurseMoney(200L)
            assertEquals(200L, vm.uiState.value.character.purseMoney)

            // Custom container & custom item (loot free)
            vm.addCustomContainer("Поясная сумка")
            val customContainer = vm.uiState.value.character.inventoryContainers.firstOrNull { it.name == "Поясная сумка" }
            assertNotNull(customContainer)

            vm.addCustomItem(
                rawName = "Золотое кольцо",
                quantity = 1,
                unitWeightKg = 0.1,
                unitCost = 100,
                category = GearCategory.MISC,
                targetContainerId = customContainer!!.id,
                purchase = false
            )
            assertEquals(200L, vm.uiState.value.character.purseMoney)

            // Buy catalog item (deducts money)
            val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!!
            vm.addCatalogItem(gearDef = dagger, quantity = 1, targetContainerId = InventoryContainers.WORN_ID, purchase = true)
            assertEquals(200L - dagger.cost, vm.uiState.value.character.purseMoney)

            // Move item & decrement to remove
            val ringEntry = vm.uiState.value.character.inventoryItems.first { it.customName == "Золотое кольцо" }
            vm.moveItemToContainer(ringEntry.uid, InventoryContainers.BACKPACK_ID)
            assertEquals(
                InventoryContainers.BACKPACK_ID,
                vm.uiState.value.character.inventoryItems.first { it.uid == ringEntry.uid }.containerId
            )

            vm.adjustItemQuantity(ringEntry.uid, -1)
            assertFalse(vm.uiState.value.character.inventoryItems.any { it.uid == ringEntry.uid })

            // Attempt over-budget purchase should not change money or inventory count
            val expensive = SwadeCatalog.gear.first { it.cost > 500 }
            val countBefore = vm.uiState.value.character.inventoryItems.size
            vm.addCatalogItem(gearDef = expensive, quantity = 1, purchase = true)
            assertEquals(200L - dagger.cost, vm.uiState.value.character.purseMoney)
            assertEquals(countBefore, vm.uiState.value.character.inventoryItems.size)
        }
    }

    @Test
    fun `ensureFinishedState sets bennies from Luck and Bad Luck on creation and preserves session bennies`() {
        val defaultFinal = InventoryContainers.ensureFinishedState(SwadeCharacter(name = "Обычный", isFinalized = false))
        assertEquals(3L, defaultFinal.bennies)

        val luckyFinal = InventoryContainers.ensureFinishedState(
            SwadeCharacter(
                name = "Везунчик",
                edgeIds = listOf("swade_core:edge_luck"),
                isFinalized = false
            )
        )
        assertEquals(4L, luckyFinal.bennies)

        val greatLuckFinal = InventoryContainers.ensureFinishedState(
            SwadeCharacter(
                name = "Сверхвезунчик",
                edgeIds = listOf("swade_core:edge_luck", "swade_core:edge_great_luck"),
                isFinalized = false
            )
        )
        assertEquals(5L, greatLuckFinal.bennies)

        val badLuckFinal = InventoryContainers.ensureFinishedState(
            SwadeCharacter(
                name = "Неудачник",
                hindrances = listOf("swade_core:hindrance_bad_luck_major"),
                isFinalized = false
            )
        )
        assertEquals(2L, badLuckFinal.bennies)

        // Already finalized character preserves session bennies count
        val updatedInSession = InventoryContainers.ensureFinishedState(luckyFinal.copy(bennies = 1L))
        assertEquals(1L, updatedInSession.bennies)
    }

    @Test
    fun `running die reflects edges and hindrances and rolls Pace plus running die`() {
        val baseStats = SwadeCalculator.calculateDerivedStats(SwadeCharacter(name = "Бегун"))
        assertEquals(6, baseStats.pace)
        assertEquals(6, baseStats.runningDieSides)

        val fleetFooted = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(
                name = "Спринтер",
                agilityDie = 6L,
                edgeIds = listOf("swade_core:edge_fleet_footed")
            )
        )
        assertEquals(8, fleetFooted.pace)
        assertEquals(8, fleetFooted.runningDieSides)

        val slowStats = SwadeCalculator.calculateDerivedStats(
            SwadeCharacter(
                name = "Хромой",
                hindrances = listOf("swade_core:hindrance_slow_minor")
            )
        )
        assertEquals(5, slowStats.pace)
        assertEquals(4, slowStats.runningDieSides)

        val runRoll = SwadeDiceRoller.rollRunning(
            pace = fleetFooted.pace,
            runningDieSides = fleetFooted.runningDieSides,
            random = kotlin.random.Random(7)
        )
        assertTrue(runRoll.isRunningRoll)
        assertEquals(fleetFooted.pace + runRoll.traitRolls.first(), runRoll.finalResult)
        assertTrue(runRoll.detailText!!.contains("Шаг ${fleetFooted.pace} + d${fleetFooted.runningDieSides}"))
    }

    @Test
    fun `BuilderViewModel blocks Bad Luck when Luck edge is present`() {
        val repo = CharacterRepository(File(tempRoot, "chars_bennies"), File(tempRoot, "share_bennies"))
        val vm = com.savagebuilder.app.viewmodel.BuilderViewModel(
            repository = repo,
            presetArchetype = "gunslinger"
        )
        val badLuck = SwadeCatalog.hindranceById("swade_core:hindrance_bad_luck_major")!!

        // gunslinger has edge_luck and 4 starting bennies
        assertEquals(4L, vm.uiState.value.character.bennies)
        vm.toggleHindrance(badLuck)
        assertFalse("swade_core:hindrance_bad_luck_major" in vm.uiState.value.character.hindrances)
        val event = runBlocking { vm.uiEvents.first() } as com.savagebuilder.app.viewmodel.UiEvent.ShowMessage
        assertTrue(event.message.contains("Везение"))
    }

    @Test
    fun `portrait crop and full base64 persist cleanly through JSON serializer`() {
        val sampleBmp = android.graphics.Bitmap.createBitmap(120, 80, android.graphics.Bitmap.Config.ARGB_8888)
        sampleBmp.eraseColor(android.graphics.Color.rgb(180, 90, 40))

        val croppedB64 = com.savagebuilder.app.ui.components.PortraitImageProcessor.cropAndEncodePortraitBase64(
            bitmap = sampleBmp,
            panFractionX = 0.25f,
            panFractionY = -0.1f,
            zoom = 1.5f
        )
        val fullB64 = com.savagebuilder.app.ui.components.PortraitImageProcessor.encodeFullPortraitBase64(sampleBmp)

        assertNotNull(com.savagebuilder.app.ui.components.PortraitImageProcessor.decodeBase64Bitmap(croppedB64))
        assertNotNull(com.savagebuilder.app.ui.components.PortraitImageProcessor.decodeBase64Bitmap(fullB64))

        val original = SwadeCharacter(
            id = "portrait-char-1",
            name = "Портретный герой",
            isFinalized = true,
            portraitCroppedBase64 = croppedB64,
            portraitFullBase64 = fullB64
        )
        val json = CharacterJsonSerializer.toJson(original)
        val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()

        assertEquals(croppedB64, parsed.portraitCroppedBase64)
        assertEquals(fullB64, parsed.portraitFullBase64)
    }

    @Test
    fun `weapon attack skill resolution and damage roll parsing cover catalog formulas`() {
        val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!!
        val bow = SwadeCatalog.gearById("swade_core:gear_bow")!!
        val throwingAxe = SwadeCatalog.gearById("swade_core:gear_throwing_axe")!!
        val stunBaton = SwadeCatalog.gear.first { it.damageRu == "Оглушение" }

        assertEquals("swade_core:skill_fighting", SwadeDiceRoller.attackSkillForWeapon(dagger, GearCategory.MELEE))
        assertEquals("swade_core:skill_shooting", SwadeDiceRoller.attackSkillForWeapon(bow, GearCategory.RANGED))
        assertEquals("swade_core:skill_athletics", SwadeDiceRoller.attackSkillForWeapon(throwingAxe, GearCategory.RANGED))

        assertTrue(SwadeDiceRoller.canRollDamage("Сил+d6+1"))
        assertTrue(SwadeDiceRoller.canRollDamage("2d8−1"))
        assertTrue(SwadeDiceRoller.canRollDamage("1–3d6"))
        assertFalse(SwadeDiceRoller.canRollDamage(stunBaton.damageRu))
        assertFalse(SwadeDiceRoller.canRollDamage("—"))

        val fixedRandom = kotlin.random.Random(42)
        val meleeDmg = SwadeDiceRoller.rollWeaponDamage("Кинжал", "Сил+d4", strengthDieSides = 8, random = fixedRandom)
        assertTrue(meleeDmg.isDamageRoll)
        assertTrue(meleeDmg.finalResult >= 2)
        assertNotNull(meleeDmg.detailText)

        val minusDmg = SwadeDiceRoller.rollWeaponDamage("Лук", "2d6−1", strengthDieSides = 6, random = fixedRandom)
        assertTrue(minusDmg.isDamageRoll)
        assertEquals(-1, minusDmg.modifier)

        val shotgunDmg = SwadeDiceRoller.rollWeaponDamage("Дробовик", "1–3d6", strengthDieSides = 6, random = fixedRandom)
        assertTrue(shotgunDmg.isDamageRoll)
        assertTrue(shotgunDmg.detailText!!.contains("3d6"))

        val raiseMeleeDmg = SwadeDiceRoller.rollWeaponDamage(
            "Кинжал",
            "Сил+d4",
            strengthDieSides = 8,
            random = kotlin.random.Random(7),
            withRaise = true
        )
        assertTrue(raiseMeleeDmg.isDamageRoll)
        assertTrue(raiseMeleeDmg.label.contains("Подъём +1d6"))
        assertTrue(raiseMeleeDmg.detailText!!.contains("Подъём d6 ["))
        assertTrue(raiseMeleeDmg.traitRolls.size >= 3)

        val raiseShotgunDmg = SwadeDiceRoller.rollWeaponDamage(
            "Дробовик",
            "1–3d6",
            strengthDieSides = 6,
            random = kotlin.random.Random(9),
            withRaise = true
        )
        assertTrue(raiseShotgunDmg.isDamageRoll)
        assertTrue(raiseShotgunDmg.label.contains("Подъём +1d6"))
        assertTrue(raiseShotgunDmg.detailText!!.contains("Подъём d6 ["))
        assertTrue(raiseShotgunDmg.traitRolls.size >= 4)
    }

    @Test
    fun `CharacterSheetViewModel rolls weapon attack and damage cleanly`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_weapons"), File(tempRoot, "share_weapons"))
            val charId = repo.createCharacter(
                InventoryContainers.ensureFinishedState(
                    SwadeCharacter(
                        name = "Боец",
                        strengthDie = 8L,
                        skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_fighting" to 8L),
                        gearIds = listOf(
                            "swade_core:gear_dagger",
                            "swade_core:gear_bow",
                            "swade_core:gear_arrows_bolts"
                        )
                    )
                )
            ).getOrThrow()

            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            val daggerEntry = vm.uiState.value.character.inventoryItems.first { it.catalogGearId == "swade_core:gear_dagger" }
            val bowEntry = vm.uiState.value.character.inventoryItems.first { it.catalogGearId == "swade_core:gear_bow" }

            // Trained fighting attack (dagger auto-equipped into main hand on load)
            vm.rollWeaponAttack(daggerEntry)
            val atkResult = vm.uiState.value.lastDiceRoll
            assertNotNull(atkResult)
            assertFalse(atkResult!!.isDamageRoll)
            assertEquals(8, atkResult.traitDieSides)
            assertTrue(atkResult.label.contains("Попадание"))

            // Equip bow into main hand (stows dagger) and roll untrained shooting attack (-2 penalty, deducts 1 arrow)
            vm.equipItemToHand(bowEntry.uid, EquippedHandState.MAIN_HAND)
            vm.rollWeaponAttack(bowEntry)
            val bowAtk = vm.uiState.value.lastDiceRoll!!
            assertEquals(4, bowAtk.traitDieSides)
            assertEquals(-2, bowAtk.modifier)
            assertTrue(bowAtk.label.contains("неизуч"))
            assertEquals(
                4,
                SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, bowEntry.catalogGearId)
            )

            // Weapon damage roll
            vm.rollWeaponDamage(daggerEntry)
            val dmgResult = vm.uiState.value.lastDiceRoll!!
            assertTrue(dmgResult.isDamageRoll)
            assertTrue(dmgResult.finalResult >= 2)

            // Running roll
            vm.rollRunning()
            val runResult = vm.uiState.value.lastDiceRoll!!
            assertTrue(runResult.isRunningRoll)
            assertTrue(runResult.finalResult in 7..12)

            // Distracted state applies -2 to trait/attack rolls and persists via JSON
            vm.equipItemToHand(daggerEntry.uid, EquippedHandState.MAIN_HAND)
            vm.updateTracker(distracted = true, vulnerable = true)
            vm.rollWeaponAttack(daggerEntry)
            val distractedAtk = vm.uiState.value.lastDiceRoll!!
            assertEquals(-2, distractedAtk.modifier)

            kotlinx.coroutines.withTimeout(3_000) {
                repo.observeCharacters().first { list ->
                    val persisted = list.firstOrNull { it.id == charId }
                    persisted?.distracted == true && persisted.vulnerable
                }
            }
            val saved = repo.getCharacter(charId).getOrThrow()!!
            assertTrue(saved.distracted)
            assertTrue(saved.vulnerable)
        }
    }

    @Test
    fun `SwadeArmorZones computes best worn armor per body zone plus natural armor`() {
        val robe = SwadeCatalog.gearById("swade_core:gear_cloth_robes")!! // +1 Торс, руки, ноги
        val plateChest = SwadeCatalog.gearById("swade_core:gear_plate_corselet")!! // +4 Торс
        val leatherHelm = SwadeCatalog.gearById("swade_core:gear_leather_helm")!! // +2 Голова
        val chainLeggings = SwadeCatalog.gearById("swade_core:gear_chain_leggings")!! // +3 Ноги (in backpack)
        val barding = SwadeCatalog.gearById("swade_core:gear_plate_barding")!! // +4 Конь

        val char = SwadeCharacter(
            name = "Паладин",
            ancestryId = "swade_core:race_lizardfolk", // +2 природная броня
            isFinalized = true,
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "e1",
                    catalogGearId = robe.id,
                    category = GearCategory.ARMOR,
                    containerId = InventoryContainers.WORN_ID,
                    armorBonus = robe.armorBonus
                ),
                InventoryEntry(
                    uid = "e2",
                    catalogGearId = plateChest.id,
                    category = GearCategory.ARMOR,
                    containerId = InventoryContainers.WORN_ID,
                    armorBonus = plateChest.armorBonus
                ),
                InventoryEntry(
                    uid = "e3",
                    catalogGearId = leatherHelm.id,
                    category = GearCategory.ARMOR,
                    containerId = InventoryContainers.WORN_ID,
                    armorBonus = leatherHelm.armorBonus
                ),
                InventoryEntry(
                    uid = "e4",
                    catalogGearId = chainLeggings.id,
                    category = GearCategory.ARMOR,
                    containerId = InventoryContainers.BACKPACK_ID,
                    armorBonus = chainLeggings.armorBonus
                ),
                InventoryEntry(
                    uid = "e5",
                    catalogGearId = barding.id,
                    category = GearCategory.ARMOR,
                    containerId = InventoryContainers.WORN_ID,
                    armorBonus = barding.armorBonus
                )
            )
        )

        val breakdown = SwadeArmorZones.calculate(char)
        assertEquals(2, breakdown.naturalArmor)
        assertEquals(4, breakdown.head) // +2 helm + 2 natural
        assertEquals(6, breakdown.torso) // max(4 plate, 1 robe) + 2 natural
        assertEquals(3, breakdown.arms) // +1 robe + 2 natural
        assertEquals(3, breakdown.legs) // +1 robe (chainLeggings is in backpack) + 2 natural

        val bombSuit = SwadeCatalog.gearById("swade_core:gear_bombproof_suit")!! // +10 Всё тело
        val fullSuitChar = SwadeCharacter(
            name = "Сапёр",
            isFinalized = true,
            inventoryItems = listOf(
                InventoryEntry(
                    uid = "suit1",
                    catalogGearId = bombSuit.id,
                    category = GearCategory.ARMOR,
                    containerId = InventoryContainers.WORN_ID,
                    armorBonus = bombSuit.armorBonus
                )
            )
        )
        val fullBreakdown = SwadeArmorZones.calculate(fullSuitChar)
        assertEquals(10, fullBreakdown.head)
        assertEquals(10, fullBreakdown.torso)
        assertEquals(10, fullBreakdown.arms)
        assertEquals(10, fullBreakdown.legs)
    }

    @Test
    fun `ammo pack normalization converts packs to individual rounds, preserves weight, and survives JSON`() {
        val draft = SwadeCharacter(
            id = "ammo-norm-1",
            name = "Стрелок",
            gearIds = listOf(
                "swade_core:gear_medium_bullets",
                "swade_core:gear_medium_bullets"
            )
        )
        val finalized = InventoryContainers.ensureFinishedState(draft)
        val ammoEntry = finalized.inventoryItems.first { it.catalogGearId == "swade_core:gear_medium_bullets" }

        assertEquals(100, ammoEntry.quantity)
        assertTrue(ammoEntry.isAmmoNormalized)
        assertFalse(ammoEntry.displayName().contains("50 шт."))

        val budget = SwadeCalculator.calculateBudget(finalized)
        val expectedPackWeight = SwadeCatalog.gearById("swade_core:gear_medium_bullets")!!.weightKg * 2.0
        assertEquals(expectedPackWeight, budget.totalWeight, 0.001)

        val json = CharacterJsonSerializer.toJson(finalized)
        val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()
        val parsedAmmo = parsed.inventoryItems.first { it.catalogGearId == "swade_core:gear_medium_bullets" }
        assertTrue(parsedAmmo.isAmmoNormalized)
        assertEquals(100, parsedAmmo.quantity)
    }

    @Test
    fun `weapon attack uses magazine without touching reserve, non-mag bow deducts arrows, and skips melee or thrown`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_ammo"), File(tempRoot, "share_ammo"))
            val glock = SwadeCatalog.gearById("swade_core:gear_glock_9mm")!!
            val ak47 = SwadeCatalog.gearById("swade_core:gear_ak47")!!
            val bow = SwadeCatalog.gearById("swade_core:gear_bow")!!
            val knife = SwadeCatalog.gearById("swade_core:gear_throwing_knife")!!
            val grenade = SwadeCatalog.gearById("swade_core:gear_frag_grenade")!!

            val initial = SwadeCharacter(
                name = "Оперативник",
                isFinalized = true,
                purseMoney = 500L,
                skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_shooting" to 8L),
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "w_glock",
                        catalogGearId = glock.id,
                        category = glock.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 0
                    ),
                    InventoryEntry(
                        uid = "w_ak",
                        catalogGearId = ak47.id,
                        category = ak47.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 6
                    ),
                    InventoryEntry(
                        uid = "w_bow",
                        catalogGearId = bow.id,
                        category = bow.category,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "w_knife",
                        catalogGearId = knife.id,
                        category = knife.category,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "w_grenade",
                        catalogGearId = grenade.id,
                        category = grenade.category,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "a_arrows",
                        catalogGearId = "swade_core:gear_arrows_bolts",
                        category = GearCategory.AMMO,
                        quantity = 1,
                        isAmmoNormalized = true,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "a_heavy_worn",
                        catalogGearId = "swade_core:gear_heavy_bullets",
                        category = GearCategory.AMMO,
                        quantity = 2,
                        isAmmoNormalized = true,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "a_heavy_pack",
                        catalogGearId = "swade_core:gear_heavy_bullets",
                        category = GearCategory.AMMO,
                        quantity = 10,
                        isAmmoNormalized = true,
                        containerId = InventoryContainers.BACKPACK_ID
                    )
                )
            )

            val charId = repo.createCharacter(initial).getOrThrow()
            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            // 1. Glock with empty magazine (0/17) warns without blocking or touching other ammo
            vm.rollWeaponAttack(initial.inventoryItems.first { it.uid == "w_glock" })
            val glockRoll = vm.uiState.value.lastDiceRoll!!
            assertTrue(glockRoll.isMagazineEmptyWarning)
            assertEquals("Патроны закончились, нужна перезарядка.", glockRoll.magazineWarning)
            assertEquals(1, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, bow.id))
            assertEquals(12, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, ak47.id))

            // 2. Non-magazine Bow consumes 1 arrow (1 -> 0); second Bow attack blocked cleanly
            vm.equipItemToHand("w_bow", EquippedHandState.MAIN_HAND)
            vm.rollWeaponAttack(vm.uiState.value.character.inventoryItems.first { it.uid == "w_bow" })
            assertEquals(0, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, bow.id))
            vm.rollWeaponAttack(vm.uiState.value.character.inventoryItems.first { it.uid == "w_bow" })
            val bowBlockEvent = vm.uiEvents.first() as com.savagebuilder.app.viewmodel.UiEvent.ShowMessage
            assertTrue(bowBlockEvent.isError && bowBlockEvent.message.contains("отсутствуют боеприпасы"))

            // 3. AK-47 (RoF 3) deducts 3 from loadedAmmo (6 -> 3) WITHOUT touching 12 heavy rounds in inventory
            vm.equipItemToHand("w_ak", EquippedHandState.MAIN_HAND)
            vm.rollWeaponAttack(vm.uiState.value.character.inventoryItems.first { it.uid == "w_ak" })
            assertEquals(3, vm.uiState.value.character.inventoryItems.first { it.uid == "w_ak" }.loadedAmmo)
            assertEquals(12, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, ak47.id))

            // 4. Reloading AK-47 pulls needed rounds (27 -> capped by 12 available) from reserves -> mag becomes 15, reserves 0
            vm.reloadWeapon(vm.uiState.value.character.inventoryItems.first { it.uid == "w_ak" })
            assertEquals(15, vm.uiState.value.character.inventoryItems.first { it.uid == "w_ak" }.loadedAmmo)
            assertEquals(0, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, ak47.id))

            // 5. Throwing knife & frag grenade do not consume catalog ammo
            vm.equipItemToHand("w_knife", EquippedHandState.MAIN_HAND)
            vm.rollWeaponAttack(vm.uiState.value.character.inventoryItems.first { it.uid == "w_knife" })
            vm.equipItemToHand("w_grenade", EquippedHandState.MAIN_HAND)
            vm.rollWeaponAttack(vm.uiState.value.character.inventoryItems.first { it.uid == "w_grenade" })
            assertEquals(0, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, bow.id))

            // 6. Buying a pack of 9mm bullets via addCatalogItem adds 50 rounds and charges pack cost
            val medAmmoDef = SwadeCatalog.gearById("swade_core:gear_medium_bullets")!!
            val purseBefore = vm.uiState.value.character.purseMoney!!
            vm.addCatalogItem(gearDef = medAmmoDef, quantity = 1, purchase = true)
            assertEquals(purseBefore - medAmmoDef.cost, vm.uiState.value.character.purseMoney)
            assertEquals(50, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, glock.id))
        }
    }

    @Test
    fun `setItemQuantity sets exact count, recomputes encumbrance, and deletes item at zero`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_qty"), File(tempRoot, "share_qty"))
            val charId = repo.createCharacter(
                InventoryContainers.ensureFinishedState(
                    SwadeCharacter(
                        name = "Кладовщик",
                        strengthDie = 4L, // load limit 10 kg
                        gearIds = listOf(
                            "swade_core:gear_backpack",
                            "swade_core:gear_medium_bullets"
                        )
                    )
                )
            ).getOrThrow()

            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            val ammoEntry = vm.uiState.value.character.inventoryItems.first {
                it.catalogGearId == "swade_core:gear_medium_bullets"
            }
            val backpackEntry = vm.uiState.value.character.inventoryItems.first {
                it.catalogGearId == InventoryContainers.BACKPACK_GEAR_ID
            }
            assertEquals(50, ammoEntry.quantity)
            assertFalse(SwadeCalculator.calculateDerivedStats(vm.uiState.value.character).isOverloaded)

            // Manually set exact ammo quantity to 400 rounds (> 10 kg total -> triggers overload)
            vm.setItemQuantity(ammoEntry.uid, 400)
            val overloadedChar = vm.uiState.value.character
            val updatedAmmo = overloadedChar.inventoryItems.first { it.uid == ammoEntry.uid }
            val overloadedBudget = SwadeCalculator.calculateBudget(overloadedChar)
            val overloadedDerived = SwadeCalculator.calculateDerivedStats(overloadedChar)
            assertEquals(400, updatedAmmo.quantity)
            assertTrue(overloadedBudget.isOverloaded)
            assertTrue(overloadedDerived.isOverloaded)
            assertEquals(-2, overloadedDerived.agilityRollModifier)

            // Setting quantity to 0 removes the item cleanly
            vm.setItemQuantity(ammoEntry.uid, 0)
            assertFalse(vm.uiState.value.character.inventoryItems.any { it.uid == ammoEntry.uid })
            assertFalse(SwadeCalculator.calculateDerivedStats(vm.uiState.value.character).isOverloaded)

            // Removing backpack via setItemQuantity(0) also triggers backpack fallback to worn
            vm.setItemQuantity(backpackEntry.uid, 0)
            assertFalse(vm.uiState.value.character.inventoryItems.any { it.uid == backpackEntry.uid })
        }
    }

    @Test
    fun `BuilderViewModel blocks duplicate racial hindrances and strips colliding traits on ancestry switch`() {
        val repo = CharacterRepository(File(tempRoot, "chars_racial"), File(tempRoot, "share_racial"))
        val vm = com.savagebuilder.app.viewmodel.BuilderViewModel(repository = repo)

        val allThumbs = SwadeCatalog.hindranceById("swade_core:hindrance_all_thumbs_minor")!!
        val alertness = SwadeCatalog.edgeById("swade_core:edge_alertness")!!

        // Elf already has racial All Thumbs -> manual toggle must be blocked
        vm.selectAncestry("swade_core:race_elf")
        vm.toggleHindrance(allThumbs)
        assertFalse(allThumbs.id in vm.uiState.value.character.hindrances)
        assertEquals(0, SwadeCalculator.calculateBudget(vm.uiState.value.character).hindranceEarned)

        // Human chooses All Thumbs (+1 skill point), then switches to Elf -> hindrance stripped & allocation reset
        vm.selectAncestry("swade_core:race_human")
        vm.toggleHindrance(allThumbs)
        assertTrue(allThumbs.id in vm.uiState.value.character.hindrances)
        vm.adjustHindranceAllocation(com.savagebuilder.app.viewmodel.HindranceAllocationTarget.SKILL, increase = true)
        assertEquals(1L, vm.uiState.value.character.hindrancePtsSkill)

        vm.selectAncestry("swade_core:race_elf")
        assertFalse(allThumbs.id in vm.uiState.value.character.hindrances)
        assertEquals(0L, vm.uiState.value.character.hindrancePtsSkill)

        // Human chooses Alertness edge, then switches to Lizardfolk (gets Alertness free) -> stripped from edgeIds
        vm.selectAncestry("swade_core:race_human")
        vm.toggleEdge(alertness)
        assertTrue(alertness.id in vm.uiState.value.character.edgeIds)
        vm.selectAncestry("swade_core:race_lizardfolk")
        assertFalse(alertness.id in vm.uiState.value.character.edgeIds)
        assertTrue(alertness.id in SwadeCalculator.effectiveEdgeIds(vm.uiState.value.character))
    }

    @Test
    fun `removing backpack merges duplicate catalog and custom items into worn container`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_merge"), File(tempRoot, "share_merge"))
            val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!!
            val initial = SwadeCharacter(
                name = "Сборщик",
                isFinalized = true,
                handsInitialized = true,
                purseMoney = 100L,
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "bp",
                        catalogGearId = InventoryContainers.BACKPACK_GEAR_ID,
                        category = GearCategory.MISC,
                        quantity = 1,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "dagger_worn",
                        catalogGearId = dagger.id,
                        category = dagger.category,
                        quantity = 1,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "dagger_pack",
                        catalogGearId = dagger.id,
                        category = dagger.category,
                        quantity = 2,
                        containerId = InventoryContainers.BACKPACK_ID
                    ),
                    InventoryEntry(
                        uid = "torch_worn",
                        catalogGearId = null,
                        customName = "Факел",
                        category = GearCategory.MISC,
                        quantity = 1,
                        unitCost = 2,
                        unitWeightKg = 0.5,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "torch_pack",
                        catalogGearId = null,
                        customName = "Факел",
                        category = GearCategory.MISC,
                        quantity = 2,
                        unitCost = 2,
                        unitWeightKg = 0.5,
                        containerId = InventoryContainers.BACKPACK_ID
                    )
                )
            )
            val charId = repo.createCharacter(initial).getOrThrow()
            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            vm.removeItem("bp")
            val items = vm.uiState.value.character.inventoryItems
            val daggers = items.filter { it.catalogGearId == dagger.id }
            val torches = items.filter { it.customName == "Факел" }

            assertEquals(1, daggers.size)
            assertEquals(3, daggers.first().quantity)
            assertEquals(InventoryContainers.WORN_ID, daggers.first().containerId)

            assertEquals(1, torches.size)
            assertEquals(3, torches.first().quantity)
            assertEquals(InventoryContainers.WORN_ID, torches.first().containerId)
        }
    }

    @Test
    fun `SwadeNaturalWeapons extracts bite and claws for lizardfolk and rakashan and supports attack and damage rolls`() {
        runBlocking {
            val lizardChar = SwadeCharacter(
                name = "Ящер",
                ancestryId = "swade_core:race_lizardfolk",
                isFinalized = true,
                strengthDie = 8L,
                skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_fighting" to 8L)
            )
            val lizardWeapons = SwadeNaturalWeapons.forCharacter(lizardChar)
            assertEquals(1, lizardWeapons.size)
            assertEquals("Зубы", lizardWeapons.first().nameRu)
            assertEquals("Сил+d4", lizardWeapons.first().damageRu)

            val rakashanChar = SwadeCharacter(
                name = "Когтелап",
                ancestryId = "swade_core:race_rakashan",
                isFinalized = true
            )
            val rakashanWeapons = SwadeNaturalWeapons.forCharacter(rakashanChar)
            assertEquals(1, rakashanWeapons.size)
            assertEquals("Зубы и когти", rakashanWeapons.first().nameRu)

            val humanWeapons = SwadeNaturalWeapons.forCharacter(SwadeCharacter(ancestryId = "swade_core:race_human"))
            assertTrue(humanWeapons.isEmpty())

            val repo = CharacterRepository(File(tempRoot, "chars_nat"), File(tempRoot, "share_nat"))
            val charId = repo.createCharacter(lizardChar).getOrThrow()
            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            vm.rollNaturalWeaponAttack(lizardWeapons.first())
            val attackRoll = vm.uiState.value.lastDiceRoll!!
            assertTrue(attackRoll.label.contains("Зубы"))
            assertTrue(attackRoll.label.contains("Драка"))
            assertTrue(attackRoll.visualDice.isNotEmpty())

            vm.rollNaturalWeaponDamage(lizardWeapons.first(), withRaise = true)
            val dmgRoll = vm.uiState.value.lastDiceRoll!!
            assertTrue(dmgRoll.isDamageRoll)
            assertTrue(dmgRoll.label.contains("Подъём +1d6"))
            assertTrue(dmgRoll.visualDice.any { it.sides == 8 } && dmgRoll.visualDice.any { it.sides == 4 } && dmgRoll.visualDice.any { it.sides == 6 })
        }
    }

    @Test
    fun `firearm magazine warns on last round and empty magazine non-blockingly, reloads on button, and persists in JSON`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_mag"), File(tempRoot, "share_mag"))
            val revolver = SwadeCatalog.gearById("swade_core:gear_sw_357")!! // shots = 6, rof = 1, medium bullets
            val initial = SwadeCharacter(
                name = "Ковбой",
                isFinalized = true,
                purseMoney = 100L,
                skills = SwadeCharacter.defaultCoreSkillsMap() + ("swade_core:skill_shooting" to 8L),
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "w_rev",
                        catalogGearId = revolver.id,
                        category = revolver.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 2
                    ),
                    InventoryEntry(
                        uid = "a_med",
                        catalogGearId = "swade_core:gear_medium_bullets",
                        category = GearCategory.AMMO,
                        quantity = 10,
                        isAmmoNormalized = true,
                        containerId = InventoryContainers.WORN_ID
                    )
                )
            )
            val charId = repo.createCharacter(initial).getOrThrow()
            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            // Shot 1: magazine 2 -> 1 => "Последний патрон в магазине!", reserves stay untouched (10)
            val revEntry = vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" }
            vm.rollWeaponAttack(revEntry)
            val lastRoundRoll = vm.uiState.value.lastDiceRoll!!
            assertEquals("Последний патрон в магазине!", lastRoundRoll.magazineWarning)
            assertFalse(lastRoundRoll.isMagazineEmptyWarning)
            assertEquals(1, vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" }.loadedAmmo)
            assertEquals(10, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, revolver.id))

            // Shot 2: magazine 1 -> 0 => "Патроны закончились, нужна перезарядка.", reserves still 10
            vm.rollWeaponAttack(vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" })
            val emptyMagRoll = vm.uiState.value.lastDiceRoll!!
            assertEquals("Патроны закончились, нужна перезарядка.", emptyMagRoll.magazineWarning)
            assertTrue(emptyMagRoll.isMagazineEmptyWarning)
            assertEquals(0, vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" }.loadedAmmo)
            assertEquals(10, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, revolver.id))

            // Shot 3: magazine still 0, reserve untouched at 10
            vm.rollWeaponAttack(vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" })
            val dryMagRoll = vm.uiState.value.lastDiceRoll!!
            assertEquals("Патроны закончились, нужна перезарядка.", dryMagRoll.magazineWarning)
            assertTrue(dryMagRoll.isMagazineEmptyWarning)
            assertEquals(10, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, revolver.id))

            // Reload pulls 6 rounds from reserve (10 -> 4) and fills magazine 0 -> 6
            vm.reloadWeapon(vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" })
            val reloadedEntry = vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" }
            assertEquals(6, reloadedEntry.loadedAmmo)
            assertEquals(4, SwadeAmmoRules.availableCountForWeapon(vm.uiState.value.character.inventoryItems, revolver.id))

            // JSON serialization preserves loadedAmmo
            val json = CharacterJsonSerializer.toJson(vm.uiState.value.character)
            val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()
            assertEquals(6, parsed.inventoryItems.first { it.uid == "w_rev" }.loadedAmmo)
        }
    }

    @Test
    fun `reloadWeapon consumes reserve ammo in strict 4-tier container priority and persists ContainerPlacement`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_4tier"), File(tempRoot, "share_4tier"))
            val revolver = SwadeCatalog.gearById("swade_core:gear_sw_357")!! // 6 shots, medium bullets
            val wornPouch = InventoryContainer(
                id = "pouch_worn_1",
                name = "Бандольера",
                isSystem = false,
                placement = ContainerPlacement.WORN
            )
            val packPouch = InventoryContainer(
                id = "pouch_pack_1",
                name = "Кейс в рюкзаке",
                isSystem = false,
                placement = ContainerPlacement.BACKPACK
            )
            val initial = SwadeCharacter(
                name = "Тактик",
                isFinalized = true,
                inventoryContainers = listOf(wornPouch, packPouch),
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "w_rev",
                        catalogGearId = revolver.id,
                        category = revolver.category,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 0
                    ),
                    // Tier 3: custom backpack pouch (has 5)
                    InventoryEntry(
                        uid = "a_tier3",
                        catalogGearId = "swade_core:gear_medium_bullets",
                        category = GearCategory.AMMO,
                        quantity = 5,
                        isAmmoNormalized = true,
                        containerId = packPouch.id
                    ),
                    // Tier 2: backpack (has 2)
                    InventoryEntry(
                        uid = "a_tier2",
                        catalogGearId = "swade_core:gear_medium_bullets",
                        category = GearCategory.AMMO,
                        quantity = 2,
                        isAmmoNormalized = true,
                        containerId = InventoryContainers.BACKPACK_ID
                    ),
                    // Tier 1: custom worn pouch (has 2)
                    InventoryEntry(
                        uid = "a_tier1",
                        catalogGearId = "swade_core:gear_medium_bullets",
                        category = GearCategory.AMMO,
                        quantity = 2,
                        isAmmoNormalized = true,
                        containerId = wornPouch.id
                    ),
                    // Tier 0: worn on body (has 1)
                    InventoryEntry(
                        uid = "a_tier0",
                        catalogGearId = "swade_core:gear_medium_bullets",
                        category = GearCategory.AMMO,
                        quantity = 1,
                        isAmmoNormalized = true,
                        containerId = InventoryContainers.WORN_ID
                    )
                )
            )
            val charId = repo.createCharacter(initial).getOrThrow()
            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            // Need 6 rounds: takes 1 (Tier 0) + 2 (Tier 1) + 2 (Tier 2) + 1 from Tier 3 => 4 left in Tier 3!
            vm.reloadWeapon(vm.uiState.value.character.inventoryItems.first { it.uid == "w_rev" })
            val itemsAfter = vm.uiState.value.character.inventoryItems
            assertEquals(6, itemsAfter.first { it.uid == "w_rev" }.loadedAmmo)
            assertFalse(itemsAfter.any { it.uid == "a_tier0" })
            assertFalse(itemsAfter.any { it.uid == "a_tier1" })
            assertFalse(itemsAfter.any { it.uid == "a_tier2" })
            assertEquals(4, itemsAfter.first { it.uid == "a_tier3" }.quantity)

            // Verify ContainerPlacement round-trips cleanly through JSON
            val json = CharacterJsonSerializer.toJson(vm.uiState.value.character)
            val parsed = CharacterJsonSerializer.fromJson(json).getOrThrow()
            assertEquals(ContainerPlacement.WORN, parsed.inventoryContainers.first { it.id == wornPouch.id }.placement)
            assertEquals(ContainerPlacement.BACKPACK, parsed.inventoryContainers.first { it.id == packPouch.id }.placement)
        }
    }

    @Test
    fun `AppSettingsRepository persists theme, fullscreen dice, popup duration, haptic, and sound preferences`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val settingsRepo = com.savagebuilder.app.data.AppSettingsRepository.getInstance(context)
        settingsRepo.resetToDefaults()

        assertEquals(com.savagebuilder.app.data.AppThemeMode.SYSTEM, settingsRepo.settings.value.themeMode)
        assertTrue(settingsRepo.settings.value.fullscreenDiceEnabled)
        assertEquals(com.savagebuilder.app.data.RollPopupDuration.NORMAL, settingsRepo.settings.value.popupDuration)
        assertTrue(settingsRepo.settings.value.hapticEnabled)
        assertTrue(settingsRepo.settings.value.soundEnabled)

        settingsRepo.setThemeMode(com.savagebuilder.app.data.AppThemeMode.LIGHT)
        settingsRepo.setFullscreenDiceEnabled(false)
        settingsRepo.setPopupDuration(com.savagebuilder.app.data.RollPopupDuration.MANUAL)
        settingsRepo.setHapticEnabled(false)
        settingsRepo.setSoundEnabled(false)

        val updated = settingsRepo.settings.value
        assertEquals(com.savagebuilder.app.data.AppThemeMode.LIGHT, updated.themeMode)
        assertFalse(updated.fullscreenDiceEnabled)
        assertEquals(com.savagebuilder.app.data.RollPopupDuration.MANUAL, updated.popupDuration)
        assertFalse(updated.hapticEnabled)
        assertFalse(updated.soundEnabled)

        settingsRepo.resetToDefaults()
    }

    @Test
    fun `applyGearShopTransaction handles staged buy, 100 percent sell refund, backpack fallback, and loot without touching purse`() {
        runBlocking {
            val repo = CharacterRepository(
                storageDir = File(tempRoot, "chars_shop"),
                shareCacheDir = File(tempRoot, "shared_shop"),
                portraitsDir = File(tempRoot, "portraits_shop")
            )
            val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!! // $25
            val longSword = SwadeCatalog.gearById("swade_core:gear_long_sword")!! // $300
            val backpack = SwadeCatalog.gearById(InventoryContainers.BACKPACK_GEAR_ID)!! // $50
            val bullets = SwadeCatalog.gearById("swade_core:gear_medium_bullets")!! // $10 for 50

            val initial = SwadeCharacter(
                name = "Торговец",
                isFinalized = true,
                purseMoney = 200L,
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "d_1",
                        catalogGearId = dagger.id,
                        customName = dagger.nameRu,
                        category = dagger.category,
                        quantity = 1,
                        unitCost = dagger.cost,
                        unitWeightKg = dagger.weightKg,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "bp_1",
                        catalogGearId = backpack.id,
                        customName = backpack.nameRu,
                        category = backpack.category,
                        quantity = 1,
                        unitCost = backpack.cost,
                        unitWeightKg = backpack.weightKg,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "b_1",
                        catalogGearId = bullets.id,
                        customName = SwadeAmmoRules.ammoCleanName(bullets),
                        category = bullets.category,
                        quantity = 50,
                        unitCost = bullets.cost,
                        unitWeightKg = bullets.weightKg,
                        containerId = InventoryContainers.BACKPACK_ID,
                        isAmmoNormalized = true
                    )
                )
            )
            val charId = repo.createCharacter(initial).getOrThrow()
            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            // 1. Insufficient funds check: buying Long Sword ($300) with $200 purse is rejected without mutating state
            vm.applyGearShopTransaction(
                changes = listOf(com.savagebuilder.app.viewmodel.GearShopChange(longSword, 1)),
                purchase = true
            )
            assertEquals(200L, vm.uiState.value.character.purseMoney)
            assertFalse(vm.uiState.value.character.inventoryItems.any { it.catalogGearId == longSword.id })

            // 2. Trade-in + Sell: sell Backpack (+$50), sell Dagger (+$25), sell 1 pack of Bullets (+$10) -> $285? No, +$85 = $285;
            // Let's also test trade-in: sell Backpack (+$50) + Dagger (+$25) + Bullets (+$10) + buy Long Sword (-$300) => $200 + $85 - $300 = -$15 (still rejected)
            // Sell Backpack (+$50) + Dagger (+$25) + 1 pack Bullets (+$10) => purse becomes $285, bullets removed, backpack removed
            val expectedAfterSell = 200L + backpack.cost + dagger.cost + bullets.cost
            vm.applyGearShopTransaction(
                changes = listOf(
                    com.savagebuilder.app.viewmodel.GearShopChange(backpack, -1),
                    com.savagebuilder.app.viewmodel.GearShopChange(dagger, -1),
                    com.savagebuilder.app.viewmodel.GearShopChange(bullets, -1)
                ),
                purchase = true
            )
            assertEquals(expectedAfterSell, vm.uiState.value.character.purseMoney)
            assertTrue(vm.uiState.value.character.inventoryItems.isEmpty())

            // 3. Loot mode: add Long Sword + 1 pack Bullets as loot -> purse stays unchanged, Bullets expanded to 50 rounds
            vm.applyGearShopTransaction(
                changes = listOf(
                    com.savagebuilder.app.viewmodel.GearShopChange(longSword, 1),
                    com.savagebuilder.app.viewmodel.GearShopChange(bullets, 1)
                ),
                purchase = false
            )
            assertEquals(expectedAfterSell, vm.uiState.value.character.purseMoney)
            val itemsAfterLoot = vm.uiState.value.character.inventoryItems
            assertEquals(1, itemsAfterLoot.first { it.catalogGearId == longSword.id }.quantity)
            assertEquals(50, itemsAfterLoot.first { it.catalogGearId == bullets.id }.quantity)

            // 4. Sell looted Long Sword in Buy mode -> 100% refund (+longSword.cost)
            vm.applyGearShopTransaction(
                changes = listOf(com.savagebuilder.app.viewmodel.GearShopChange(longSword, -1)),
                purchase = true
            )
            assertEquals(expectedAfterSell + longSword.cost, vm.uiState.value.character.purseMoney)
            assertFalse(vm.uiState.value.character.inventoryItems.any { it.catalogGearId == longSword.id })
        }
    }

    @Test
    fun `moveItemToContainer keeps modified items and differing loadedAmmo unmerged while merging identical copies`() {
        runBlocking {
            val repo = CharacterRepository(File(tempRoot, "chars_stack"), File(tempRoot, "share_stack"))
            val glock = SwadeCatalog.gearById("swade_core:gear_glock_9mm")!!
            val ak47 = SwadeCatalog.gearById("swade_core:gear_ak47")!!
            val dagger = SwadeCatalog.gearById("swade_core:gear_dagger")!!
            val backpack = SwadeCatalog.gearById(InventoryContainers.BACKPACK_GEAR_ID)!!

            val initial = SwadeCharacter(
                name = "Снабженец",
                isFinalized = true,
                handsInitialized = true,
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "bp",
                        catalogGearId = backpack.id,
                        category = backpack.category,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "glock_worn",
                        catalogGearId = glock.id,
                        category = glock.category,
                        quantity = 1,
                        unitCost = glock.cost,
                        unitWeightKg = glock.weightKg,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 17
                    ),
                    InventoryEntry(
                        uid = "glock_pack",
                        catalogGearId = glock.id,
                        category = glock.category,
                        quantity = 1,
                        unitCost = glock.cost,
                        unitWeightKg = glock.weightKg,
                        containerId = InventoryContainers.BACKPACK_ID,
                        loadedAmmo = 17
                    ),
                    InventoryEntry(
                        uid = "dagger_plain",
                        catalogGearId = dagger.id,
                        category = dagger.category,
                        quantity = 1,
                        unitCost = dagger.cost,
                        unitWeightKg = dagger.weightKg,
                        containerId = InventoryContainers.WORN_ID
                    ),
                    InventoryEntry(
                        uid = "dagger_mod",
                        catalogGearId = dagger.id,
                        category = dagger.category,
                        quantity = 1,
                        unitCost = dagger.cost,
                        unitWeightKg = dagger.weightKg,
                        containerId = InventoryContainers.BACKPACK_ID,
                        overrides = ItemCustomOverrides(displayNameOverride = "Серебряный кинжал")
                    ),
                    InventoryEntry(
                        uid = "ak_full",
                        catalogGearId = ak47.id,
                        category = ak47.category,
                        quantity = 1,
                        unitCost = ak47.cost,
                        unitWeightKg = ak47.weightKg,
                        containerId = InventoryContainers.WORN_ID,
                        loadedAmmo = 30
                    ),
                    InventoryEntry(
                        uid = "ak_partial",
                        catalogGearId = ak47.id,
                        category = ak47.category,
                        quantity = 1,
                        unitCost = ak47.cost,
                        unitWeightKg = ak47.weightKg,
                        containerId = InventoryContainers.BACKPACK_ID,
                        loadedAmmo = 5
                    )
                )
            )
            val charId = repo.createCharacter(initial).getOrThrow()
            val vm = createSheetVm(repo, charId)
            vm.uiState.first { !it.isLoading }

            // Identical unmodified pistols with identical loadedAmmo merge cleanly
            vm.moveItemToContainer("glock_pack", InventoryContainers.WORN_ID)
            val glocks = vm.uiState.value.character.inventoryItems.filter { it.catalogGearId == glock.id }
            assertEquals(1, glocks.size)
            assertEquals(2, glocks.single().quantity)

            // Modified dagger stays separate from plain dagger
            vm.moveItemToContainer("dagger_mod", InventoryContainers.WORN_ID)
            val daggers = vm.uiState.value.character.inventoryItems.filter { it.catalogGearId == dagger.id }
            assertEquals(2, daggers.size)
            assertEquals(InventoryContainers.WORN_ID, daggers.first { it.uid == "dagger_mod" }.containerId)

            // Differing magazine levels stay separate and preserve each magazine state
            vm.moveItemToContainer("ak_partial", InventoryContainers.WORN_ID)
            val rifles = vm.uiState.value.character.inventoryItems.filter { it.catalogGearId == ak47.id }
            assertEquals(2, rifles.size)
            assertEquals(30, rifles.first { it.uid == "ak_full" }.loadedAmmo)
            assertEquals(5, rifles.first { it.uid == "ak_partial" }.loadedAmmo)
        }
    }
}
