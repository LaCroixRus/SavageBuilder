package com.savagebuilder.app.model

import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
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
@OptIn(ExperimentalCoroutinesApi::class)
class SwadeAmmoVariantEngineTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository
    private var prevLang: AppLanguage = AppLanguage.RU

    @Before
    fun setUp() {
        prevLang = AppLanguageHolder.current
        AppLanguageHolder.current = AppLanguage.RU
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        SwadeCatalog.init(context)
        tempRoot = Files.createTempDirectory("ammo_variant_test").toFile()
        repository = CharacterRepository(
            storageDir = File(tempRoot, "characters"),
            shareCacheDir = File(tempRoot, "shared"),
            portraitsDir = File(tempRoot, "portraits")
        )
    }

    @After
    fun tearDown() {
        AppLanguageHolder.current = prevLang
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    private fun makeAmmo(
        uid: String,
        gearId: String,
        rounds: Int,
        containerId: String = InventoryContainers.WORN_ID,
        nameOverride: String? = null,
        upgrades: List<GearUpgradeModifier> = emptyList()
    ) = InventoryEntry(
        uid = uid,
        catalogGearId = gearId,
        category = GearCategory.AMMO,
        quantity = rounds,
        containerId = containerId,
        isAmmoNormalized = true,
        overrides = nameOverride?.let { ItemCustomOverrides(displayNameOverride = it) },
        upgrades = upgrades
    )

    private fun makeRangedWeapon(
        uid: String,
        gearId: String,
        loaded: Int,
        ammoTypeId: String? = null,
        snapshot: LoadedAmmoSnapshot? = null,
        ammoGearIdsOverride: List<String>? = null
    ) = InventoryEntry(
        uid = uid,
        catalogGearId = gearId,
        category = GearCategory.RANGED,
        quantity = 1,
        loadedAmmo = loaded,
        loadedAmmoTypeId = ammoTypeId,
        loadedAmmoSnapshot = snapshot,
        handState = EquippedHandState.MAIN_HAND,
        overrides = ammoGearIdsOverride?.let { ItemCustomOverrides(ammoGearIdsOverride = it) }
    )

    @Test
    fun dieStepMathHandlesScaleFloorAndSwadeD12Overflow() {
        assertEquals("d6", SwadeAmmoStepMath.shiftDamageFormula("d4", 1))
        assertEquals("d4", SwadeAmmoStepMath.shiftDamageFormula("d4", -1))
        assertEquals("d4", SwadeAmmoStepMath.shiftDamageFormula("d6", -2))
        assertEquals("2d8", SwadeAmmoStepMath.shiftDamageFormula("2d6", 1))
        assertEquals("2d12+2", SwadeAmmoStepMath.shiftDamageFormula("2d12", 1))
        assertEquals("2d12+4", SwadeAmmoStepMath.shiftDamageFormula("2d12", 2))
        assertEquals("2d12+3", SwadeAmmoStepMath.shiftDamageFormula("2d12+1", 1))
        assertEquals("Str+d12+1", SwadeAmmoStepMath.shiftDamageFormula("Str+d12", 1))
        assertEquals("3d8/2d8/1d8", SwadeAmmoStepMath.shiftDamageFormula("3d6/2d6/1d6", 1))
    }

    @Test
    fun characterJsonRoundTripPreservesLoadedSnapshotAndAmmoOverride() {
        val snap = LoadedAmmoSnapshot(
            catalogGearId = "swade_core:gear_medium_bullets",
            variantKey = SwadeAmmoVariantEngine.variantKeyFor(
                "swade_core:gear_medium_bullets",
                "9 мм JHP",
                AmmoModifiers(
                    apBonus = -1,
                    flatDamage = 1,
                    damageDieStep = 1,
                    attackBonus = 1,
                    damageType = DamageElementType.FIRE,
                    customDamageType = "",
                    shotgunProfileMode = ShotgunProfileMode.SLUGS
                )
            ),
            displayName = "9 мм JHP",
            modifiers = AmmoModifiers(
                apBonus = -1,
                flatDamage = 1,
                damageDieStep = 1,
                attackBonus = 1,
                damageType = DamageElementType.FIRE,
                shotgunProfileMode = ShotgunProfileMode.SLUGS
            )
        )
        val wpn = makeRangedWeapon(
            uid = "wpn_rt",
            gearId = "swade_core:gear_colt_1911",
            loaded = 7,
            ammoTypeId = "swade_core:gear_medium_bullets",
            snapshot = snap,
            ammoGearIdsOverride = listOf("swade_core:gear_medium_bullets", "swade_core:gear_heavy_bullets")
        )
        val ammo = makeAmmo(
            uid = "ammo_rt",
            gearId = "swade_core:gear_medium_bullets",
            rounds = 20,
            nameOverride = "9 мм JHP",
            upgrades = listOf(GearUpgradeModifier(kind = GearUpgradeKind.DAMAGE_DIE_STEP, value = 1))
        )
        val hero = SwadeCharacter(
            id = "h_rt",
            name = "Tester",
            isFinalized = true,
            inventoryItems = listOf(wpn, ammo)
        )

        val json = CharacterJsonSerializer.toJson(hero)
        val restored = CharacterJsonSerializer.fromJson(json).getOrThrow()

        val rWpn = restored.inventoryItems.first { it.uid == "wpn_rt" }
        assertEquals(snap, rWpn.loadedAmmoSnapshot)
        assertEquals(
            listOf("swade_core:gear_medium_bullets", "swade_core:gear_heavy_bullets"),
            rWpn.overrides?.ammoGearIdsOverride
        )
        val rAmmo = restored.inventoryItems.first { it.uid == "ammo_rt" }
        assertEquals(GearUpgradeKind.DAMAGE_DIE_STEP, rAmmo.upgrades.first().kind)
        assertEquals(1, rAmmo.upgrades.first().value)
    }

    @Test
    fun catalogAndWriterRoundTripAmmoModifiersAndShotgunProfileMode() {
        val original = SwadeGearDef(
            id = "custom:gear_12g_db",
            nameRu = "12G Драконобойные",
            nameEn = "12G Dragon's Breath",
            category = GearCategory.AMMO,
            cost = 50,
            weightKg = 0.5,
            descriptionRu = "Зажигательные патроны 12 калибра",
            descriptionEn = "Incendiary 12G shells",
            ammoPackSize = 10,
            ammoModifiers = AmmoModifiers(
                apBonus = -1,
                flatDamage = 2,
                damageDieStep = 1,
                attackBonus = 1,
                damageType = DamageElementType.FIRE,
                shotgunProfileMode = ShotgunProfileMode.BUCKSHOT
            )
        )
        val map = CustomModuleJsonWriter.gearToJson(original)
        val parsed = SwadeCatalogLoader.parseGearObject(map)
        assertEquals(original.ammoModifiers, parsed.ammoModifiers)
        assertEquals(ShotgunProfileMode.BUCKSHOT, parsed.ammoModifiers?.shotgunProfileMode)
        assertEquals(DamageElementType.FIRE, parsed.ammoModifiers?.damageType)
    }

    @Test
    fun groupsIdenticalAmmoAcrossContainersAndSeparatesModifiedVariants() {
        val pistol = makeRangedWeapon(
            uid = "p_grp",
            gearId = "swade_core:gear_colt_peacemaker",
            loaded = 6
        )
        val compatId = SwadeAmmoVariantEngine.compatibleAmmoIds(pistol).first()
        val stdBelt = makeAmmo("a_std_1", compatId, 10, containerId = InventoryContainers.WORN_ID)
        val stdBag = makeAmmo("a_std_2", compatId, 15, containerId = InventoryContainers.BACKPACK_ID)
        val fmj = makeAmmo(
            "a_fmj",
            compatId,
            8,
            containerId = InventoryContainers.BACKPACK_ID,
            nameOverride = "FMJ",
            upgrades = listOf(GearUpgradeModifier(kind = GearUpgradeKind.AP_BONUS, value = 1))
        )

        val variants = SwadeAmmoVariantEngine.availableVariantsForWeapon(
            inventoryItems = listOf(stdBelt, stdBag, fmj),
            weapon = pistol,
            lang = AppLanguage.RU
        )
        assertEquals(2, variants.size)
        val stdOpt = variants.first { it.isDefaultCatalog }
        val fmjOpt = variants.first { it.displayName == "FMJ" }
        assertEquals(25, stdOpt.availableCount)
        assertEquals(8, fmjOpt.availableCount)
        assertNotEquals(stdOpt.variantKey, fmjOpt.variantKey)
    }

    @Test
    fun switchReloadAndDeductOperateStrictlyByVariantKeyAndPreserveModifiersOnReturn() {
        val pistol = makeRangedWeapon(
            uid = "p_sw",
            gearId = "swade_core:gear_colt_peacemaker",
            loaded = 4
        )
        val compatId = SwadeAmmoVariantEngine.compatibleAmmoIds(pistol).first()
        val stdAmmo = makeAmmo("a_std", compatId, 12)
        val hpUpgrades = listOf(
            GearUpgradeModifier(kind = GearUpgradeKind.DAMAGE_DIE_STEP, value = 1),
            GearUpgradeModifier(kind = GearUpgradeKind.AP_BONUS, value = -1)
        )
        val hpAmmo = makeAmmo("a_hp", compatId, 6, nameOverride = "Hollowpoint", upgrades = hpUpgrades)
        val hero = SwadeCharacter(
            id = "h_swv",
            name = "Gunslinger",
            isFinalized = true,
            inventoryItems = listOf(pistol, stdAmmo, hpAmmo)
        )

        val variants = SwadeAmmoVariantEngine.availableVariantsForWeapon(hero.inventoryItems, pistol, AppLanguage.RU, hero)
        val stdVariant = variants.first { it.isDefaultCatalog }
        val hpVariant = variants.first { it.displayName == "Hollowpoint" }

        // Switch from standard (4 loaded) -> Hollowpoint (0 loaded, 4 standard returned to std stack 12->16)
        val sw1 = SwadeAmmoVariantEngine.switchWeaponAmmoVariant(hero, "p_sw", hpVariant, AppLanguage.RU)
        assertTrue(sw1 is UniversalAmmoSwitchOutcome.Success)
        val afterSw1 = (sw1 as UniversalAmmoSwitchOutcome.Success).updatedCharacter
        assertEquals(16, afterSw1.inventoryItems.first { it.uid == "a_std" }.quantity)
        assertEquals(6, afterSw1.inventoryItems.first { it.uid == "a_hp" }.quantity)
        assertEquals(0, afterSw1.inventoryItems.first { it.uid == "p_sw" }.loadedAmmo)

        // Deduct strictly Hollowpoint (6 available -> 0 left, stack removed; std stack untouched at 16)
        val ded = SwadeAmmoVariantEngine.deductAmmoVariantRounds(
            items = afterSw1.inventoryItems,
            containers = InventoryContainers.effectiveContainers(afterSw1),
            targetVariantKey = hpVariant.variantKey,
            needed = 6,
            lang = AppLanguage.RU,
            character = afterSw1
        )
        assertEquals(6, ded.loadedCount)
        assertEquals(16, ded.updatedItems.first { it.uid == "a_std" }.quantity)
        assertNull(ded.updatedItems.firstOrNull { it.uid == "a_hp" })

        val loadedHpChar = afterSw1.copy(
            inventoryItems = ded.updatedItems.map {
                if (it.uid == "p_sw") it.copy(loadedAmmo = 6) else it
            }
        )

        // Switch back to Standard while Hollowpoint reserve is 0 -> recreates normalized Hollowpoint stack with modifiers
        val sw2 = SwadeAmmoVariantEngine.switchWeaponAmmoVariant(loadedHpChar, "p_sw", stdVariant, AppLanguage.RU)
        assertTrue(sw2 is UniversalAmmoSwitchOutcome.Success)
        val afterSw2 = (sw2 as UniversalAmmoSwitchOutcome.Success).updatedCharacter
        val recreatedHp = afterSw2.inventoryItems.firstOrNull {
            it.catalogGearId == compatId && it.overrides?.displayNameOverride == "Hollowpoint"
        }
        assertNotNull(recreatedHp)
        assertEquals(6, recreatedHp!!.quantity)
        assertTrue(recreatedHp.isAmmoNormalized)
        assertEquals(
            hpVariant.modifiers.fingerprint(),
            SwadeAmmoVariantEngine.effectiveModifiersForAmmoEntry(recreatedHp, afterSw2).fingerprint()
        )
    }

    @Test
    fun gearModifierAppliesAmmoBonusesClampsApShowsElementAndKeepsWholeAmmoStack() {
        val pistolBase = makeRangedWeapon(uid = "p_mod", gearId = "swade_core:gear_colt_1911", loaded = 7)
        val compatId = SwadeAmmoVariantEngine.compatibleAmmoIds(pistolBase).first()
        val ammoMods = AmmoModifiers(
            apBonus = -5, // Glock has AP 1 -> clamped to 0
            flatDamage = 0,
            damageDieStep = 1,
            attackBonus = 2,
            damageType = DamageElementType.FIRE
        )
        val snap = LoadedAmmoSnapshot(
            catalogGearId = compatId,
            variantKey = SwadeAmmoVariantEngine.variantKeyFor(compatId, "Fire", ammoMods),
            displayName = "Fire",
            modifiers = ammoMods
        )
        val resolved = pistolBase.copy(loadedAmmoSnapshot = snap).resolvedProfile(AppLanguage.RU)
        assertNull(resolved.ap)
        assertEquals(2, resolved.attackBonus)
        assertTrue(resolved.fullDamageText.orEmpty().contains("2d8"))
        assertTrue(resolved.fullDamageText.orEmpty().contains(DamageElementType.FIRE.title(AppLanguage.RU)))

        // AMMO stack editing must NOT split stack even if splitSingleFromStack = true
        val stack = makeAmmo("a_whole", compatId, 20)
        val (updated, _) = SwadeGearModifier.applyModificationToInventory(
            items = listOf(stack),
            targetUid = "a_whole",
            newOverrides = ItemCustomOverrides(displayNameOverride = "AP"),
            newUpgrades = listOf(GearUpgradeModifier(kind = GearUpgradeKind.AP_BONUS, value = 2)),
            splitSingleFromStack = true
        )
        assertEquals(1, updated.size)
        assertEquals(20, updated.first().quantity)
        assertEquals("AP", updated.first().overrides?.displayNameOverride)
    }

    @Test
    fun autoSwitchOnlyAfterEmptyMagAndLastFiredAmmoPreservesFinalShotDamage() {
        val pistolBase = makeRangedWeapon(uid = "p_auto", gearId = "swade_core:gear_colt_1911", loaded = 2)
        val compatId = SwadeAmmoVariantEngine.compatibleAmmoIds(pistolBase).first()
        val hpMods = AmmoModifiers(flatDamage = 3, damageDieStep = 1, apBonus = 2)
        val hpSnap = LoadedAmmoSnapshot(
            catalogGearId = compatId,
            variantKey = SwadeAmmoVariantEngine.variantKeyFor(compatId, "Hollowpoint", hpMods),
            displayName = "Hollowpoint",
            modifiers = hpMods
        )
        val weapon = pistolBase.copy(
            loadedAmmo = 2,
            loadedAmmoTypeId = compatId,
            loadedAmmoSnapshot = hpSnap
        )
        val stdReserve = makeAmmo("a_std_res", compatId, 10)

        // While mag > 0 and reserve == 0, loaded bonuses stay intact
        val kept = SwadeAmmoVariantEngine.reconcileEmptyMagAmmoSelection(
            weapon = weapon,
            inventoryItems = listOf(weapon, stdReserve),
            lang = AppLanguage.RU
        )
        assertEquals(hpSnap, kept.loadedAmmoSnapshot)

        // When mag == 0 and reserve == 0, auto-switch picks next available compatible variant in inventory
        val switchedToStd = SwadeAmmoVariantEngine.reconcileEmptyMagAmmoSelection(
            weapon = weapon.copy(loadedAmmo = 0),
            inventoryItems = listOf(weapon.copy(loadedAmmo = 0), stdReserve),
            lang = AppLanguage.RU
        )
        assertEquals(compatId, switchedToStd.loadedAmmoTypeId)
        assertNotEquals(hpSnap.variantKey, switchedToStd.loadedAmmoSnapshot?.variantKey)

        // When mag == 0 and NO compatible ammo exists in inventory, reset to catalog default (snapshot cleared)
        val resetDefault = SwadeAmmoVariantEngine.reconcileEmptyMagAmmoSelection(
            weapon = weapon.copy(loadedAmmo = 0),
            inventoryItems = listOf(weapon.copy(loadedAmmo = 0)),
            lang = AppLanguage.RU
        )
        assertEquals(compatId, resetDefault.loadedAmmoTypeId)
        assertNull(resetDefault.loadedAmmoSnapshot)

        // End-to-end ViewModel check: firing final round (1 -> 0) auto-switches selection,
        // yet immediate Damage roll still uses the fired Hollowpoint snapshot!
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    id = "h_last_shot",
                    name = "Vex",
                    isFinalized = true,
                    skills = mapOf("swade_core:skill_shooting" to 8L),
                    inventoryItems = listOf(weapon.copy(loadedAmmo = 1), stdReserve)
                )
            ).getOrThrow()
        }
        val vm = CharacterSheetViewModel(repository, heroId)
        runBlocking { vm.uiState.first { !it.isLoading } }

        val liveWeapon = vm.uiState.value.character.inventoryItems.first { it.uid == "p_auto" }
        vm.rollWeaponAttack(liveWeapon, CombatRangeBand.SHORT)
        val afterShot = vm.uiState.value.character.inventoryItems.first { it.uid == "p_auto" }
        assertEquals(0, afterShot.loadedAmmo)
        // Persisted selection switched away from empty Hollowpoint to available standard ammo
        assertNotEquals(hpSnap.variantKey, afterShot.loadedAmmoSnapshot?.variantKey)

        // Immediate damage roll must still carry Hollowpoint bonuses (label + +3 flat dmg + die step)
        vm.rollWeaponDamage(afterShot, withRaise = false)
        val dmgRoll = vm.uiState.value.lastDiceRoll
        assertNotNull(dmgRoll)
        assertTrue(dmgRoll!!.label.contains("Hollowpoint"))
        assertTrue(dmgRoll.detailText.orEmpty().contains("2d8"))
    }

    @Test
    fun custom12GAmmoSupportsBuckshotSlugsAndWeaponDefaultProfiles() {
        val db = makeRangedWeapon(
            uid = "sg_custom",
            gearId = "swade_core:gear_double_barrel_shotgun",
            loaded = 2
        )

        fun sgWith(mode: ShotgunProfileMode, step: Int = 0): InventoryEntry {
            val mods = AmmoModifiers(damageDieStep = step, shotgunProfileMode = mode)
            return db.copy(
                loadedAmmoTypeId = "custom:ammo_12g_${mode.id}",
                loadedAmmoSnapshot = LoadedAmmoSnapshot(
                    catalogGearId = "custom:ammo_12g_${mode.id}",
                    variantKey = "custom:ammo_12g_${mode.id}|test|${mods.fingerprint()}",
                    displayName = "12G ${mode.id}",
                    modifiers = mods
                )
            )
        }

        val asBuck = sgWith(ShotgunProfileMode.BUCKSHOT, step = 1)
        assertEquals(ShotgunProfileMode.BUCKSHOT, SwadeShotgunRules.effectiveProfileMode(asBuck))
        assertEquals(2, SwadeShotgunRules.attackBonus(asBuck))
        assertFalse(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(asBuck))
        assertEquals("3d8", SwadeShotgunRules.damageFormula(asBuck, CombatRangeBand.SHORT))
        assertEquals("2d8", SwadeShotgunRules.damageFormula(asBuck, CombatRangeBand.MEDIUM))
        assertEquals("1d8", SwadeShotgunRules.damageFormula(asBuck, CombatRangeBand.LONG))

        val asSlug = sgWith(ShotgunProfileMode.SLUGS, step = 1)
        assertEquals(ShotgunProfileMode.SLUGS, SwadeShotgunRules.effectiveProfileMode(asSlug))
        assertEquals(0, SwadeShotgunRules.attackBonus(asSlug))
        assertTrue(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(asSlug))
        assertEquals("2d12", SwadeShotgunRules.damageFormula(asSlug, CombatRangeBand.LONG))

        val asDefault = sgWith(ShotgunProfileMode.WEAPON_DEFAULT, step = 0)
        assertEquals(ShotgunProfileMode.WEAPON_DEFAULT, SwadeShotgunRules.effectiveProfileMode(asDefault))
        assertEquals(0, SwadeShotgunRules.attackBonus(asDefault))
        assertTrue(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(asDefault))
    }

    @Test
    fun nonShotgunModifiedWith12GAmmoUsesShotgunBallisticsAndRetainsSlugDamageOnLastShot() {
        val mediumId = "swade_core:gear_medium_bullets"
        val slugId = SwadeShotgunRules.SLUG_GEAR_ID
        val buckId = SwadeShotgunRules.BUCKSHOT_GEAR_ID
        val basePistol = makeRangedWeapon(
            uid = "p_12g",
            gearId = "swade_core:gear_colt_1911",
            loaded = 1
        ).copy(
            overrides = ItemCustomOverrides(
                ammoGearIdsOverride = listOf(mediumId, slugId, buckId)
            )
        )

        // 1. Standard medium bullets -> normal weapon damage, no shotgun ballistics
        val withMedium = basePistol.copy(
            loadedAmmoTypeId = mediumId,
            loadedAmmoSnapshot = SwadeAmmoVariantEngine.defaultSnapshotForCatalogId(mediumId, AppLanguage.RU)
        )
        assertFalse(SwadeShotgunRules.usesShotgunBallistics(withMedium))
        assertEquals("2d6+1", SwadeShotgunRules.damageDisplaySummary(withMedium))
        assertEquals(0, SwadeShotgunRules.attackBonus(withMedium))
        assertTrue(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(withMedium))

        // 2. 12G Slugs -> switches to 2d10, attack bonus 0, EXTREME allowed
        val slugSnap = SwadeAmmoVariantEngine.defaultSnapshotForCatalogId(slugId, AppLanguage.RU)
        val withSlugs = basePistol.copy(
            loadedAmmoTypeId = slugId,
            loadedAmmoSnapshot = slugSnap
        )
        assertTrue(SwadeShotgunRules.usesShotgunBallistics(withSlugs))
        assertEquals("2d10", SwadeShotgunRules.damageDisplaySummary(withSlugs))
        assertEquals("2d10", SwadeShotgunRules.damageFormula(withSlugs, CombatRangeBand.MEDIUM))
        assertEquals(0, SwadeShotgunRules.attackBonus(withSlugs))
        assertTrue(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(withSlugs))

        // 3. 12G Buckshot -> switches to 3d6/2d6/1d6, +2 hit, blocks EXTREME
        val buckSnap = SwadeAmmoVariantEngine.defaultSnapshotForCatalogId(buckId, AppLanguage.RU)
        val withBuck = basePistol.copy(
            loadedAmmoTypeId = buckId,
            loadedAmmoSnapshot = buckSnap
        )
        assertTrue(SwadeShotgunRules.usesShotgunBallistics(withBuck))
        assertEquals("3d6/2d6/1d6", SwadeShotgunRules.damageDisplaySummary(withBuck))
        assertEquals("3d6", SwadeShotgunRules.damageFormula(withBuck, CombatRangeBand.SHORT))
        assertEquals("2d6", SwadeShotgunRules.damageFormula(withBuck, CombatRangeBand.MEDIUM))
        assertEquals("1d6", SwadeShotgunRules.damageFormula(withBuck, CombatRangeBand.LONG))
        assertEquals(2, SwadeShotgunRules.attackBonus(withBuck))
        assertFalse(CombatRangeBand.EXTREME in SwadeShotgunRules.allowedRangeBands(withBuck))

        // 4. End-to-end ViewModel check: firing final slug round (1->0, auto-switching to mediumBullets)
        //    must still roll 2d10 damage via lastFiredAmmo!
        val mediumReserve = makeAmmo("a_med_res", mediumId, 10)
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(
                    id = "h_pistol_slug",
                    name = "Mara",
                    isFinalized = true,
                    skills = mapOf("swade_core:skill_shooting" to 8L),
                    inventoryItems = listOf(withSlugs.copy(loadedAmmo = 1), mediumReserve)
                )
            ).getOrThrow()
        }
        val vm = CharacterSheetViewModel(repository, heroId)
        runBlocking { vm.uiState.first { !it.isLoading } }

        val livePistol = vm.uiState.value.character.inventoryItems.first { it.uid == "p_12g" }
        vm.rollWeaponAttack(livePistol, CombatRangeBand.SHORT)
        val afterShot = vm.uiState.value.character.inventoryItems.first { it.uid == "p_12g" }
        assertEquals(0, afterShot.loadedAmmo)
        assertEquals(mediumId, afterShot.loadedAmmoTypeId)

        vm.rollWeaponDamage(afterShot, withRaise = false)
        val dmgRoll = vm.uiState.value.lastDiceRoll
        assertNotNull(dmgRoll)
        assertTrue(
            "Expected 2d10 slug damage on final shot, got: ${dmgRoll!!.detailText}",
            dmgRoll.detailText.orEmpty().contains("2d10")
        )
    }
}
