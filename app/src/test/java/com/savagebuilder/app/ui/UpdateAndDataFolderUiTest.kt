package com.savagebuilder.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.savagebuilder.app.data.ApkVerificationResult
import com.savagebuilder.app.data.AppSettings
import com.savagebuilder.app.data.DataFolderConflictMode
import com.savagebuilder.app.data.DataFolderInspection
import com.savagebuilder.app.data.ReleaseInfo
import com.savagebuilder.app.data.SavedApkLocation
import com.savagebuilder.app.data.UpdateErrorKind
import com.savagebuilder.app.ui.components.AppUpdateDialog
import com.savagebuilder.app.ui.components.DataFolderConflictDialog
import com.savagebuilder.app.ui.components.FirstLaunchDataFolderDialog
import com.savagebuilder.app.ui.components.SettingsDialog
import com.savagebuilder.app.ui.theme.SavageBuilderTheme
import com.savagebuilder.app.viewmodel.UpdateSettingsSummary
import com.savagebuilder.app.viewmodel.UpdateUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateAndDataFolderUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsDialog_showsPrereleaseSwitchAndChannelChangedPrompt() {
        var toggledTo: Boolean? = null
        var checkedNow = false
        composeRule.setContent {
            SavageBuilderTheme {
                SettingsDialog(
                    settings = AppSettings(includePrereleaseUpdates = true),
                    onSelectTheme = {},
                    onToggleFullscreenDice = {},
                    onSelectPopupDuration = {},
                    onToggleHaptic = {},
                    onToggleSound = {},
                    updateSummary = UpdateSettingsSummary(
                        currentVersion = "1.0.7",
                        channelChangedNeedsCheck = true,
                        includePrerelease = true
                    ),
                    onToggleIncludePrerelease = { toggledTo = it },
                    onCheckForUpdates = { checkedNow = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_include_prerelease_switch").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(false, toggledTo)
        composeRule.onNodeWithTag("settings_channel_changed_hint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_check_updates_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(checkedNow)
    }

    @Test
    fun appUpdateDialog_showsPrereleaseBadgeOnlyForPrerelease() {
        val prerelease = ReleaseInfo(
            tagName = "v1.1.0-beta.1",
            versionName = "1.1.0-beta.1",
            title = "Beta 1",
            releaseNotes = "Testing",
            htmlUrl = "https://github.com/LaCroixRus/SavageBuilder/releases/tag/v1.1.0-beta.1",
            publishedAt = "2026-12-24T10:00:00Z",
            isPrerelease = true,
            apkAsset = null
        )
        composeRule.setContent {
            SavageBuilderTheme {
                AppUpdateDialog(
                    state = UpdateUiState.UpdateAvailable(prerelease, currentVersion = "1.0.7"),
                    onStartDownload = {},
                    onRemindLater = {},
                    onCancelDownload = {},
                    onOpenPermissionSettings = {},
                    onInstallNow = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("update_prerelease_badge").assertIsDisplayed()
    }

    @Test
    fun firstLaunchDataFolderDialog_triggersAllThreeChoices() {
        var defaultClicked = false
        var customClicked = false
        var skipClicked = false
        composeRule.setContent {
            SavageBuilderTheme {
                FirstLaunchDataFolderDialog(
                    onCreateDefaultFolder = { defaultClicked = true },
                    onChooseCustomFolder = { customClicked = true },
                    onSkipForNow = { skipClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("data_folder_create_default_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("data_folder_choose_custom_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("data_folder_skip_btn").assertIsDisplayed().performClick()
        assertTrue(defaultClicked)
        assertTrue(customClicked)
        assertTrue(skipClicked)
    }

    @Test
    fun dataFolderConflictDialog_returnsSelectedMode() {
        var selectedMode: DataFolderConflictMode? = null
        composeRule.setContent {
            SavageBuilderTheme {
                DataFolderConflictDialog(
                    folderLabel = "SavageBuilder",
                    inspection = DataFolderInspection(2, 3, 1, 2),
                    onChooseMode = { selectedMode = it },
                    onCancel = {}
                )
            }
        }

        composeRule.onNodeWithTag("data_folder_conflict_merge_btn").assertIsDisplayed().performClick()
        assertEquals(DataFolderConflictMode.MERGE_NEWEST, selectedMode)
    }

    @Test
    fun manualReinstallDialog_hidesUninstallBeforeSaveAndShowsSaveToDownloads() {
        var savedAssetName: String? = null
        val release = ReleaseInfo(
            tagName = "v1.0.8",
            versionName = "1.0.8",
            title = "Release 1.0.8",
            releaseNotes = "Notes",
            htmlUrl = "https://github.com/LaCroixRus/SavageBuilder/releases/tag/v1.0.8",
            publishedAt = "2026-12-24T10:00:00Z",
            isPrerelease = false,
            apkAsset = null
        )
        composeRule.setContent {
            SavageBuilderTheme {
                AppUpdateDialog(
                    state = UpdateUiState.ManualReinstallRequired(
                        release = release,
                        internalApkFile = File("dummy.apk"),
                        assetName = "SavageBuilder.v.1.0.8.apk",
                        hasExternalFolderConfigured = false,
                        savedLocation = null,
                        isSaving = false,
                        saveError = null
                    ),
                    onStartDownload = {},
                    onRemindLater = {},
                    onCancelDownload = {},
                    onOpenPermissionSettings = {},
                    onInstallNow = {},
                    onSaveApkToDownloads = { savedAssetName = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("update_uninstall_current_button").assertDoesNotExist()
        composeRule.onNodeWithTag("update_save_to_downloads_button").assertIsDisplayed().performClick()
        assertEquals("SavageBuilder.v.1.0.8.apk", savedAssetName)
    }

    @Test
    fun manualReinstallDialog_showsSavedBannerAndUninstallAfterSave() {
        var uninstallClicked = false
        val release = ReleaseInfo(
            tagName = "v1.0.8",
            versionName = "1.0.8",
            title = "Release 1.0.8",
            releaseNotes = "Notes",
            htmlUrl = "https://github.com/LaCroixRus/SavageBuilder/releases/tag/v1.0.8",
            publishedAt = "2026-12-24T10:00:00Z",
            isPrerelease = false,
            apkAsset = null
        )
        composeRule.setContent {
            SavageBuilderTheme {
                AppUpdateDialog(
                    state = UpdateUiState.ManualReinstallRequired(
                        release = release,
                        internalApkFile = null,
                        assetName = "SavageBuilder.v.1.0.8.apk",
                        hasExternalFolderConfigured = true,
                        savedLocation = SavedApkLocation.ExternalDataFolder(
                            folderLabel = "SavageBuilder",
                            fileName = "SavageBuilder.v.1.0.8.apk"
                        ),
                        isSaving = false,
                        saveError = null
                    ),
                    onStartDownload = {},
                    onRemindLater = {},
                    onCancelDownload = {},
                    onOpenPermissionSettings = {},
                    onInstallNow = {},
                    onUninstallCurrentApp = { uninstallClicked = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("update_manual_reinstall_saved_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("update_uninstall_current_button").assertIsDisplayed().performClick()
        assertTrue(uninstallClicked)
    }

    @Test
    fun apkVerificationFailed_defaultsCanSaveForManualReinstallToFalse() {
        val failed = ApkVerificationResult.Failed(UpdateErrorKind.SIGNATURE_MISMATCH)
        assertFalse(failed.canSaveForManualReinstall)
    }
}
