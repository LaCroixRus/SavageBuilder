package com.savagebuilder.app.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.DieBadge
import com.savagebuilder.app.ui.components.EquippedWeaponCombatCard
import com.savagebuilder.app.ui.components.buildArtDecoPolyDieVertices
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiceAndWeaponVisualsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun testDerivedStats(): DerivedStats = DerivedStats(
        pace = 6,
        parry = 4,
        toughness = 5,
        armor = 0,
        maxPowerPoints = 0,
        maxBennies = 3,
        maxWounds = 3,
        skillModifiers = emptyMap()
    )

    @Test
    fun polyDieVertices_matchOverlaySilhouettes() {
        assertEquals(3, buildArtDecoPolyDieVertices(4, 50f, 50f, 20f).size)
        assertEquals(8, buildArtDecoPolyDieVertices(6, 50f, 50f, 20f).size)
        assertEquals(4, buildArtDecoPolyDieVertices(8, 50f, 50f, 20f).size)
        assertEquals(6, buildArtDecoPolyDieVertices(10, 50f, 50f, 20f).size)
        assertEquals(5, buildArtDecoPolyDieVertices(12, 50f, 50f, 20f).size)
        assertEquals(6, buildArtDecoPolyDieVertices(20, 50f, 50f, 20f).size)
    }

    @Test
    fun dieBadge_rendersCoreFacesAndBonusModifiers() {
        composeRule.setContent {
            SavageBuilderTheme(darkTheme = true) {
                Column {
                    DieBadge(dieSides = 0)
                    DieBadge(dieSides = 4, highlighted = true)
                    DieBadge(dieSides = 6)
                    DieBadge(dieSides = 8)
                    DieBadge(dieSides = 10)
                    DieBadge(dieSides = 12)
                    DieBadge(dieSides = 13, highlighted = true)
                    DieBadge(dieSides = 14)
                }
            }
        }

        composeRule.onNodeWithText("—").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("d4").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("d6").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("d8").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("d10").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("d12").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("d12+1").assertIsDisplayed()
        composeRule.onNodeWithText("+1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("d12+2").assertIsDisplayed()
        composeRule.onNodeWithText("+2").assertIsDisplayed()
    }

    @Test
    fun equippedWeaponCard_showsChipsAndMagazineInReloadButton_ru() {
        val partialWeapon = InventoryEntry(
            uid = "w_partial",
            customName = "Peacemaker",
            category = GearCategory.RANGED,
            loadedAmmo = 3,
            handState = EquippedHandState.MAIN_HAND,
            overrides = ItemCustomOverrides(
                damageOverride = "2d6+1",
                rangeOverride = "12/24/48",
                apOverride = 2,
                shotsOverride = 6
            )
        )
        val emptyWeapon = partialWeapon.copy(uid = "w_empty", loadedAmmo = 0)
        val fullWeapon = partialWeapon.copy(uid = "w_full", loadedAmmo = 6)
        val character = SwadeCharacter(
            id = "hero",
            name = "Test",
            inventoryItems = listOf(partialWeapon, emptyWeapon, fullWeapon)
        )
        val derived = testDerivedStats()

        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.RU,
                LocalAppLanguageCode provides "ru",
                LocalLocalizationRevision provides 0
            ) {
                SavageBuilderTheme(darkTheme = true) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        listOf(partialWeapon, emptyWeapon, fullWeapon).forEach { w ->
                            EquippedWeaponCombatCard(
                                entry = w,
                                character = character,
                                derived = derived,
                                containerNameMap = emptyMap(),
                                oneArm = false,
                                ambidextrous = false,
                                onEquipToHand = { _, _ -> },
                                onStowToBelt = {},
                                onRollAttack = { _, _, _ -> },
                                onRollDamage = { _, _, _, _ -> },
                                onReloadWeapon = {},
                                onModifyWeapon = null
                            )
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("weapon_range_chip_w_partial").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_ap_chip_w_partial").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_reload_w_partial").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("weapon_mag_w_partial", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals(LocalizationCatalog.getString(context, "ru", R.string.combat_weapon_reload_btn_mag, 3, 6))
        composeRule.onNodeWithTag("weapon_reload_w_empty").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_mag_w_empty", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals(LocalizationCatalog.getString(context, "ru", R.string.weapon_reload_empty_btn, 0, 6))
        composeRule.onNodeWithTag("weapon_reload_w_full").assertDoesNotExist()
        composeRule.onNodeWithTag("weapon_mag_w_full", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals(LocalizationCatalog.getString(context, "ru", R.string.combat_inline_mag_count, 6, 6))
    }

    @Test
    fun equippedWeaponCard_showsEnglishReloadAndChipLabels() {
        val weapon = InventoryEntry(
            uid = "w_en",
            customName = "Colt",
            category = GearCategory.RANGED,
            loadedAmmo = 2,
            handState = EquippedHandState.MAIN_HAND,
            overrides = ItemCustomOverrides(
                damageOverride = "2d6",
                rangeOverride = "10/20/40",
                apOverride = 1,
                shotsOverride = 6
            )
        )
        val character = SwadeCharacter(id = "hero_en", name = "Jane", inventoryItems = listOf(weapon))
        val derived = testDerivedStats()

        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.EN,
                LocalAppLanguageCode provides "en",
                LocalLocalizationRevision provides 0
            ) {
                SavageBuilderTheme(darkTheme = false) {
                    EquippedWeaponCombatCard(
                        entry = weapon,
                        character = character,
                        derived = derived,
                        containerNameMap = emptyMap(),
                        oneArm = false,
                        ambidextrous = false,
                        onEquipToHand = { _, _ -> },
                        onStowToBelt = {},
                        onRollAttack = { _, _, _ -> },
                        onRollDamage = { _, _, _, _ -> },
                        onReloadWeapon = {},
                        onModifyWeapon = null
                    )
                }
            }
        }

        composeRule.onNodeWithTag("weapon_range_chip_w_en").assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_ap_chip_w_en").assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_mag_w_en", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Reload 2/6")
    }
}
