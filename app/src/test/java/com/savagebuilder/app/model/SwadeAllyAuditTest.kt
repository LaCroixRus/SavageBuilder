package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.CharacterJsonSerializer
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import com.savagebuilder.app.viewmodel.GearShopChange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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
import kotlin.random.Random

private class AuditSequenceRandom(private val values: List<Int>) : Random() {
    private var idx = 0
    override fun nextBits(bitCount: Int): Int = 0
    override fun nextInt(from: Int, until: Int): Int {
        val raw = values.getOrElse(idx++) { from }
        return raw.coerceIn(from, until - 1)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class SwadeAllyAuditTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository

    @Before
    fun setUp() {
        LocalizationCatalog.ensureBuiltinRuAvailable()
        Dispatchers.setMain(testDispatcher)
        tempRoot = Files.createTempDirectory("ally_audit_test").toFile()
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

    private fun createViewModelWithHero(hero: SwadeCharacter): Pair<String, CharacterSheetViewModel> {
        val id = runBlocking { repository.createCharacter(hero).getOrThrow() }
        val vm = CharacterSheetViewModel(repository, id)
        runBlocking {
            withTimeout(5_000L) { vm.uiState.first { !it.isLoading } }
            vm.awaitPendingSavesForTest()
        }
        return id to vm
    }

    @Test
    fun diceRollerUsesPrimaryTokenDieSidesAndSubtractsNegativeDice() {
        val attrDice = mapOf(
            SwadeAttribute.STRENGTH to 4,
            SwadeAttribute.SPIRIT to 10
        )
        val spiritRoll = SwadeDiceRoller.rollWeaponDamage(
            weaponName = "Spirit Lance",
            damageSpec = "Хар+d4+2",
            strengthDieSides = 4,
            random = AuditSequenceRandom(listOf(6, 3)),
            withRaise = false,
            lang = AppLanguage.RU,
            attributeDice = attrDice,
            attributePenalties = emptyMap()
        )
        assertEquals(10, spiritRoll.traitDieSides)
        assertEquals(11, spiritRoll.finalResult)

        val pureRoll = SwadeDiceRoller.rollWeaponDamage(
            weaponName = "Crossbow",
            damageSpec = "d8+1",
            strengthDieSides = 4,
            random = AuditSequenceRandom(listOf(5)),
            withRaise = false,
            lang = AppLanguage.EN
        )
        assertEquals(8, pureRoll.traitDieSides)
        assertEquals(6, pureRoll.finalResult)

        val negativeDiceRoll = SwadeDiceRoller.rollWeaponDamage(
            weaponName = "Drained Strike",
            damageSpec = "2d6-d4",
            strengthDieSides = 6,
            random = AuditSequenceRandom(listOf(5, 4, 3)),
            withRaise = false,
            lang = AppLanguage.EN
        )
        // 5 + 4 - 3 = 6
        assertEquals(6, negativeDiceRoll.finalResult)
        assertTrue(negativeDiceRoll.detailText?.contains("-") == true)
    }

    @Test
    fun applyAncestryIgnoresUnknownIdWithoutMorphingToHuman() {
        val rakashan = SwadeAlly(
            id = "a_rak",
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(
                ancestryId = "swade_core:race_rakashan",
                agilityDie = 6L
            )
        )
        val (result, messages) = SwadeAllyAncestryRules.applyAncestry(
            ally = rakashan,
            newAncestryId = "homebrew:nonexistent_species",
            lang = AppLanguage.EN
        )
        assertEquals("swade_core:race_rakashan", result.character.ancestryId)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun codecSanitizesDamageDieAndDerivesMissingBenniesDefault() {
        val badDieWeapon = AllyNaturalWeapon(
            id = "nw_bad",
            name = "Spike",
            damage = "d6",
            damageDieSides = 7
        )
        val hero = SwadeCharacter(
            id = "hero_codec",
            name = "Hero",
            isFinalized = true,
            allies = listOf(
                SwadeAlly(
                    id = "ally_bad_luck",
                    isWildCard = true,
                    customNaturalWeapons = listOf(badDieWeapon),
                    character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(
                        name = "Unlucky",
                        hindrances = listOf("swade_core:hindrance_bad_luck_major"),
                        bennies = 2L
                    )
                ),
                SwadeAlly(
                    id = "ally_lucky",
                    isWildCard = true,
                    character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(
                        name = "Lucky",
                        edgeIds = listOf("swade_core:edge_luck"),
                        bennies = 4L
                    )
                )
            )
        )

        val encoded = CharacterJsonSerializer.toJson(hero, includePortraitBase64 = false, lang = AppLanguage.EN)
        val root = JSONObject(encoded)
        val alliesArr = root.getJSONArray("allies")

        // Verify sanitized die on write (7 -> 6 or 8, must be in AVAILABLE_DAMAGE_DICE)
        val writtenDie = alliesArr.getJSONObject(0)
            .getJSONArray("customNaturalWeapons")
            .getJSONObject(0)
            .getInt("damageDieSides")
        assertTrue(writtenDie in AllyNaturalWeapon.AVAILABLE_DAMAGE_DICE)

        // Remove bennies field to simulate legacy payload missing bennies
        alliesArr.getJSONObject(0).getJSONObject("character").remove("bennies")
        alliesArr.getJSONObject(1).getJSONObject("character").remove("bennies")

        val decoded = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = root.toString(),
            lang = AppLanguage.EN,
            preserveUnresolvedCatalogIds = true
        ).getOrThrow().character

        val badLuck = decoded.allies.first { it.id == "ally_bad_luck" }
        val lucky = decoded.allies.first { it.id == "ally_lucky" }
        assertEquals(2L, badLuck.character.bennies)
        assertEquals(4L, lucky.character.bennies)
    }

    @Test
    fun toggleAllyEdgeClampsWoundsWhenRemovingToughAsNails() {
        val ally = SwadeAlly(
            id = "a_tan",
            isWildCard = true,
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER).copy(
                name = "Tank",
                edgeIds = listOf("swade_core:edge_tough_as_nails"),
                wounds = 4L
            )
        )
        val (_, vm) = createViewModelWithHero(
            SwadeCharacter(id = "h_tan", name = "Hero", isFinalized = true, allies = listOf(ally))
        )
        assertEquals(4L, vm.uiState.value.character.allies.first().character.wounds)

        vm.toggleAllyEdge("a_tan", "swade_core:edge_tough_as_nails")
        val after = vm.uiState.value.character.allies.first()
        assertFalse("swade_core:edge_tough_as_nails" in after.character.edgeIds)
        assertEquals(3L, after.character.wounds)
    }

    @Test
    fun toggleAllyHindranceBlocksRacialDuplicatesAndReplacesConflicts() {
        val ally = SwadeAlly(
            id = "a_hind",
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(
                name = "Scout",
                ancestryId = "swade_core:race_rakashan",
                hindrances = listOf("swade_core:hindrance_bad_eyes_minor")
            )
        )
        val (_, vm) = createViewModelWithHero(
            SwadeCharacter(id = "h_hind", name = "Hero", isFinalized = true, allies = listOf(ally))
        )

        // Rakashan has racial Bloodthirsty; trying to add it must be a no-op
        vm.toggleAllyHindrance("a_hind", "swade_core:hindrance_bloodthirsty_major")
        assertFalse(
            "swade_core:hindrance_bloodthirsty_major" in vm.uiState.value.character.allies.first().character.hindrances
        )

        // Adding Blind must replace conflicting Bad Eyes (minor)
        vm.toggleAllyHindrance("a_hind", "swade_core:hindrance_blind_major")
        val updatedHindrances = vm.uiState.value.character.allies.first().character.hindrances
        assertTrue("swade_core:hindrance_blind_major" in updatedHindrances)
        assertFalse("swade_core:hindrance_bad_eyes_minor" in updatedHindrances)
    }

    @Test
    fun allyHandRulesSupportTwoHandedOneArmStackSplittingAndAutoEquip() {
        val twoHanded = InventoryEntry(
            uid = "wpn_2h",
            customName = "Greataxe",
            category = GearCategory.MELEE,
            containerId = InventoryContainers.WORN_ID,
            handState = EquippedHandState.ON_BELT,
            overrides = ItemCustomOverrides(handednessOverride = GearHandedness.TWO_HANDED)
        )
        val stack = InventoryEntry(
            uid = "wpn_daggers",
            customName = "Dagger",
            category = GearCategory.MELEE,
            quantity = 3,
            containerId = InventoryContainers.WORN_ID,
            handState = EquippedHandState.ON_BELT
        )
        val ally = SwadeAlly(
            id = "a_hands",
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(
                name = "Warrior",
                handsInitialized = true,
                inventoryItems = listOf(twoHanded, stack)
            )
        )
        val (_, vm) = createViewModelWithHero(
            SwadeCharacter(id = "h_hands", name = "Hero", isFinalized = true, allies = listOf(ally))
        )

        // Equip 2H weapon -> BOTH_HANDS
        vm.equipAllyItemToHand("a_hands", "wpn_2h", null)
        assertEquals(
            EquippedHandState.BOTH_HANDS,
            vm.uiState.value.character.allies.first().character.inventoryItems.first { it.uid == "wpn_2h" }.handState
        )

        // Removing 2H weapon auto-equips a single dagger split from the 3-stack
        vm.removeAllyItem("a_hands", "wpn_2h")
        val itemsAfterRemove = vm.uiState.value.character.allies.first().character.inventoryItems
        assertEquals(3, itemsAfterRemove.sumOf { it.quantity })
        val heldAfterRemove = itemsAfterRemove.filter { it.isHeldInHand() }
        assertEquals(1, heldAfterRemove.size)
        assertEquals(1, heldAfterRemove.first().quantity)

        // Add One Arm hindrance and verify 2H weapon cannot be equipped
        vm.toggleAllyHindrance("a_hands", SwadeHandRules.HINDRANCE_ONE_ARM)
        vm.addAllyCustomGear(
            allyId = "a_hands",
            name = "Pike",
            category = GearCategory.MELEE,
            damage = "Str+d8"
        )
        val pike = vm.uiState.value.character.allies.first().character.inventoryItems.first { it.customName == "Pike" }
        // Force two-handed override via repository reload test or directly check SwadeHandRules
        val allyChar = vm.uiState.value.character.allies.first().character
        val withTwoHandedPike = allyChar.copy(
            inventoryItems = allyChar.inventoryItems.map {
                if (it.uid == pike.uid) {
                    it.copy(
                        overrides = ItemCustomOverrides(handednessOverride = GearHandedness.TWO_HANDED),
                        handState = EquippedHandState.ON_BELT
                    )
                } else {
                    it
                }
            }
        )
        val (_, oneArmErr) = SwadeHandRules.equipItemToHand(
            character = withTwoHandedPike,
            entryUid = pike.uid,
            requestedHand = null,
            lang = AppLanguage.EN
        )
        assertTrue(!oneArmErr.isNullOrBlank())
    }

    @Test
    fun gearShopTransactionRespectsTargetContainerIdAndNotesFlushPersists() {
        val packId = "pack_custom"
        val ally = SwadeAlly(
            id = "a_shop",
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(
                name = "Quartermaster",
                inventoryContainers = listOf(
                    InventoryContainer(id = packId, name = "Field Pack")
                )
            )
        )
        val (heroId, vm) = createViewModelWithHero(
            SwadeCharacter(id = "h_shop", name = "Hero", isFinalized = true, allies = listOf(ally))
        )

        val fakeGear = SwadeGearDef(
            id = "custom:rope_test",
            nameRu = "Верёвка",
            nameEn = "Rope",
            category = GearCategory.MISC,
            cost = 10,
            weightKg = 1.0,
            descriptionRu = "Тестовая верёвка"
        )
        vm.applyAllyGearShopTransaction(
            allyId = "a_shop",
            changes = listOf(GearShopChange(gear = fakeGear, packDelta = 2, targetContainerId = packId))
        )
        val item = vm.uiState.value.character.allies.first().character.inventoryItems.first {
            it.catalogGearId == "custom:rope_test"
        }
        assertEquals(packId, item.containerId)
        assertEquals(2, item.quantity)

        vm.updateAllyNotes("a_shop", "Watch the north gate")
        vm.flushPendingSaves()
        runBlocking { vm.awaitPendingSavesForTest() }

        val reloaded = runBlocking { repository.getCharacter(heroId).getOrThrow() }
        assertEquals("Watch the north gate", reloaded?.allies?.first()?.character?.notes)
    }

    @Test
    fun loadCharacterMigratesLegacyAllyWoundsAndHands() {
        val legacyAlly = SwadeAlly(
            id = "a_legacy",
            isWildCard = false,
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.BLANK).copy(
                name = "Legacy",
                wounds = 5L,
                handsInitialized = false,
                inventoryItems = listOf(
                    InventoryEntry(
                        uid = "legacy_blade",
                        customName = "Blade",
                        category = GearCategory.MELEE,
                        containerId = InventoryContainers.WORN_ID,
                        handState = EquippedHandState.ON_BELT
                    )
                )
            )
        )
        val (_, vm) = createViewModelWithHero(
            SwadeCharacter(id = "h_legacy", name = "Hero", isFinalized = true, allies = listOf(legacyAlly))
        )
        val migrated = vm.uiState.value.character.allies.first()
        assertEquals(1L, migrated.character.wounds)
        assertTrue(migrated.character.handsInitialized)
        assertTrue(migrated.character.inventoryItems.first().isHeldInHand())
    }
}
