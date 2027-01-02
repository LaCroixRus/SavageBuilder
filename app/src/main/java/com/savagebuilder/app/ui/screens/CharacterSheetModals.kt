package com.savagebuilder.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.model.AdvanceRecord
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.MissingEmbeddedBundle
import com.savagebuilder.app.model.SwadeAncestry
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeMagicRules
import com.savagebuilder.app.ui.components.AddContainerDialog
import com.savagebuilder.app.ui.components.AdvanceInfoDialog
import com.savagebuilder.app.ui.components.AdvancementRewardModal
import com.savagebuilder.app.ui.components.AncestryDetailsDialog
import com.savagebuilder.app.ui.components.ConfirmAdvanceDialog
import com.savagebuilder.app.ui.components.CustomGearDialog
import com.savagebuilder.app.ui.components.FullscreenGearShopDialog
import com.savagebuilder.app.ui.components.ItemActionsDialog
import com.savagebuilder.app.ui.components.ItemModifierDialog
import com.savagebuilder.app.ui.components.PlayerNotesEditorDialog
import com.savagebuilder.app.ui.components.PortraitCropDialog
import com.savagebuilder.app.ui.components.PortraitPreviewDialog
import com.savagebuilder.app.ui.components.PowerPointsManageDialog
import com.savagebuilder.app.ui.components.PowerShopDialog
import com.savagebuilder.app.ui.components.PurseManageDialog
import com.savagebuilder.app.ui.components.RenameCharacterDialog
import com.savagebuilder.app.ui.components.RevertAdvanceDialog
import com.savagebuilder.app.ui.components.SaveAncestryAsModuleDialog
import com.savagebuilder.app.ui.components.SaveBundleAsModuleDialog
import com.savagebuilder.app.ui.components.TraitDetailDialog
import com.savagebuilder.app.ui.components.TraitDetailInfo
import com.savagebuilder.app.ui.theme.stringResource
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Centralized modal state holder for [CharacterSheetScreen], replacing 20 loose
 * `remember { mutableStateOf(...) }` properties with a single cohesive state object.
 */
@Stable
internal class CharacterSheetModalState {
    var showPurseDialog by mutableStateOf(false)
    var showAddContainerDialog by mutableStateOf(false)
    var showCatalogPicker by mutableStateOf(false)
    var showCustomItemDialog by mutableStateOf(false)
    var pendingConfirmStepIndex by mutableStateOf<Int?>(null)
    var activeRewardStepIndex by mutableStateOf<Int?>(null)
    var pendingRevertRecord by mutableStateOf<AdvanceRecord?>(null)
    var selectedInfoRecord by mutableStateOf<AdvanceRecord?>(null)
    var showPowerShopDialog by mutableStateOf(false)
    var showPowerPointsDialog by mutableStateOf(false)
    var showPortraitPreview by mutableStateOf(false)
    var showRenameDialog by mutableStateOf(false)
    var showAncestryDialog by mutableStateOf(false)
    var showSaveAncestryModuleDialog by mutableStateOf(false)
    var activeSaveBundle by mutableStateOf<MissingEmbeddedBundle?>(null)
    var pendingCropBitmap by mutableStateOf<Bitmap?>(null)
    var selectedItemForActions by mutableStateOf<InventoryEntry?>(null)
    var modifyingItemEntry by mutableStateOf<InventoryEntry?>(null)
    var selectedTraitForDetails by mutableStateOf<TraitDetailInfo?>(null)
    var showNotesEditor by mutableStateOf(false)

    val hasOpenModal: Boolean
        get() = showPurseDialog ||
            showAddContainerDialog ||
            showCatalogPicker ||
            showCustomItemDialog ||
            pendingConfirmStepIndex != null ||
            activeRewardStepIndex != null ||
            pendingRevertRecord != null ||
            selectedInfoRecord != null ||
            showPowerShopDialog ||
            showPowerPointsDialog ||
            showPortraitPreview ||
            showRenameDialog ||
            showAncestryDialog ||
            showSaveAncestryModuleDialog ||
            activeSaveBundle != null ||
            pendingCropBitmap != null ||
            selectedItemForActions != null ||
            modifyingItemEntry != null ||
            selectedTraitForDetails != null ||
            showNotesEditor

    fun dismissTopModal() {
        when {
            pendingCropBitmap != null -> pendingCropBitmap = null
            modifyingItemEntry != null -> modifyingItemEntry = null
            selectedItemForActions != null -> selectedItemForActions = null
            selectedTraitForDetails != null -> selectedTraitForDetails = null
            activeSaveBundle != null -> activeSaveBundle = null
            showSaveAncestryModuleDialog -> showSaveAncestryModuleDialog = false
            showAncestryDialog -> showAncestryDialog = false
            showNotesEditor -> showNotesEditor = false
            showPortraitPreview -> showPortraitPreview = false
            showRenameDialog -> showRenameDialog = false
            showCatalogPicker -> showCatalogPicker = false
            showCustomItemDialog -> showCustomItemDialog = false
            showPurseDialog -> showPurseDialog = false
            showAddContainerDialog -> showAddContainerDialog = false
            pendingConfirmStepIndex != null -> pendingConfirmStepIndex = null
            activeRewardStepIndex != null -> activeRewardStepIndex = null
            pendingRevertRecord != null -> pendingRevertRecord = null
            selectedInfoRecord != null -> selectedInfoRecord = null
            showPowerShopDialog -> showPowerShopDialog = false
            showPowerPointsDialog -> showPowerPointsDialog = false
        }
    }
}

@Composable
internal fun rememberCharacterSheetModalState(): CharacterSheetModalState =
    remember { CharacterSheetModalState() }

@Composable
internal fun CharacterSheetModalsHost(
    modals: CharacterSheetModalState,
    character: SwadeCharacter,
    ancestry: SwadeAncestry?,
    isAncestryEmbedded: Boolean,
    derived: DerivedStats,
    containers: List<InventoryContainer>,
    lang: AppLanguage,
    context: Context,
    coroutineScope: CoroutineScope,
    viewModel: CharacterSheetViewModel,
    onLaunchPhotoPicker: () -> Unit,
    onLaunchDocumentPicker: () -> Unit
) {
    if (modals.showCatalogPicker) {
        FullscreenGearShopDialog(
            character = character,
            containers = containers,
            onApplyTransaction = { changes, purchase ->
                viewModel.applyGearShopTransaction(
                    changes = changes,
                    purchase = purchase,
                    onApplied = { modals.showCatalogPicker = false }
                )
            },
            onDismiss = { modals.showCatalogPicker = false }
        )
    }

    if (modals.showRenameDialog) {
        RenameCharacterDialog(
            currentName = character.name,
            currentConcept = character.concept,
            currentBackground = character.background,
            onConfirmIdentity = { updatedName, updatedConcept, updatedBackground ->
                viewModel.updateCharacterIdentity(
                    newName = updatedName,
                    newConcept = updatedConcept,
                    newBackground = updatedBackground
                ) {
                    modals.showRenameDialog = false
                }
            },
            onDismiss = { modals.showRenameDialog = false }
        )
    }

    if (modals.showAncestryDialog) {
        AncestryDetailsDialog(
            ancestry = ancestry,
            ancestryId = character.ancestryId,
            halfElfHeritage = character.halfElfHeritage,
            isEmbedded = isAncestryEmbedded,
            snapshot = character.ancestrySnapshot,
            onSaveAsModule = if (isAncestryEmbedded && character.ancestrySnapshot != null) {
                {
                    modals.showAncestryDialog = false
                    modals.showSaveAncestryModuleDialog = true
                }
            } else null,
            onDismiss = { modals.showAncestryDialog = false }
        )
    }

    val embeddedSnapshot = character.ancestrySnapshot
    if (modals.showSaveAncestryModuleDialog && embeddedSnapshot != null) {
        SaveAncestryAsModuleDialog(
            snapshot = embeddedSnapshot,
            onConfirmSave = { modName, badgeText, badgeColorHex ->
                modals.showSaveAncestryModuleDialog = false
                val moduleRepo = CustomModuleRepository.getInstance(context)
                val forceNewIds = SwadeCatalog.ancestryByIdOrNull(character.ancestryId) != null
                coroutineScope.launch {
                    moduleRepo.saveExtractedBundleModule(
                        bundle = MissingEmbeddedBundle(ancestry = embeddedSnapshot),
                        name = modName,
                        badgeText = badgeText,
                        badgeColorHex = badgeColorHex,
                        forceNewIds = forceNewIds
                    ).onSuccess { savedResult ->
                        viewModel.linkExtractedBundleModule(savedResult)
                    }.onFailure { err ->
                        viewModel.showSaveModuleError(err.localizedMessage)
                    }
                }
            },
            onDismiss = { modals.showSaveAncestryModuleDialog = false }
        )
    }

    modals.activeSaveBundle?.let { bundleToSave ->
        val defaultModuleFallback = stringResource(R.string.trait_default_module_name)
        val defaultBundleTitle = remember(bundleToSave, character.name, lang, defaultModuleFallback) {
            if (bundleToSave.totalCount == 1) {
                bundleToSave.ancestry?.let { it.sourceModuleName ?: it.ancestry.name(lang) }
                    ?: bundleToSave.edges.firstOrNull()?.let { it.sourceModuleName ?: it.item.name(lang) }
                    ?: bundleToSave.hindrances.firstOrNull()?.let { it.sourceModuleName ?: it.item.name(lang) }
                    ?: bundleToSave.skills.firstOrNull()?.let { it.sourceModuleName ?: it.item.name(lang) }
                    ?: character.name.ifBlank { defaultModuleFallback }
            } else {
                val hintSource = bundleToSave.ancestry?.sourceModuleName
                    ?: bundleToSave.edges.firstOrNull()?.sourceModuleName
                    ?: bundleToSave.hindrances.firstOrNull()?.sourceModuleName
                    ?: bundleToSave.skills.firstOrNull()?.sourceModuleName
                hintSource?.takeIf { it.isNotBlank() }
                    ?: character.name.takeIf { it.isNotBlank() }
                    ?: defaultModuleFallback
            }
        }
        SaveBundleAsModuleDialog(
            bundle = bundleToSave,
            defaultTitle = defaultBundleTitle,
            onConfirm = { modName, badgeText, badgeColorHex ->
                modals.activeSaveBundle = null
                val moduleRepo = CustomModuleRepository.getInstance(context)
                val hasLocalCollision = (bundleToSave.ancestry != null && SwadeCatalog.ancestryByIdOrNull(bundleToSave.ancestry.ancestry.id) != null) ||
                    bundleToSave.skills.any { SwadeCatalog.skillById(it.item.id) != null } ||
                    bundleToSave.hindrances.any { SwadeCatalog.hindranceById(it.item.id) != null } ||
                    bundleToSave.edges.any { SwadeCatalog.edgeById(it.item.id) != null }
                coroutineScope.launch {
                    moduleRepo.saveExtractedBundleModule(
                        bundle = bundleToSave,
                        name = modName,
                        badgeText = badgeText,
                        badgeColorHex = badgeColorHex,
                        forceNewIds = hasLocalCollision
                    ).onSuccess { savedResult ->
                        viewModel.linkExtractedBundleModule(savedResult)
                    }.onFailure { err ->
                        viewModel.showSaveModuleError(err.localizedMessage)
                    }
                }
            },
            onDismiss = { modals.activeSaveBundle = null }
        )
    }

    if (modals.showPortraitPreview) {
        PortraitPreviewDialog(
            characterName = character.name,
            fullPath = character.portraitFullPath,
            croppedPath = character.portraitCroppedPath,
            fullBase64 = character.portraitFullBase64,
            croppedBase64 = character.portraitCroppedBase64,
            onUploadNew = {
                modals.showPortraitPreview = false
                onLaunchPhotoPicker()
            },
            onUploadFromFiles = {
                modals.showPortraitPreview = false
                onLaunchDocumentPicker()
            },
            onRemove = {
                viewModel.removePortrait()
                modals.showPortraitPreview = false
            },
            onDismiss = { modals.showPortraitPreview = false }
        )
    }

    modals.pendingCropBitmap?.let { cropSrc ->
        DisposableEffect(cropSrc) {
            onDispose {
                if (!cropSrc.isRecycled) {
                    cropSrc.recycle()
                }
            }
        }
        PortraitCropDialog(
            sourceBitmap = cropSrc,
            onConfirmCrop = { croppedBytes, fullBytes ->
                viewModel.updatePortrait(croppedBytes, fullBytes)
                modals.pendingCropBitmap = null
            },
            onCancel = {
                modals.pendingCropBitmap = null
            }
        )
    }

    if (modals.showPurseDialog) {
        PurseManageDialog(
            currentMoney = character.purseMoney ?: 0L,
            onAdd = viewModel::addPurseMoney,
            onSubtract = viewModel::subtractPurseMoney,
            onSet = viewModel::setPurseMoney,
            onDismiss = { modals.showPurseDialog = false }
        )
    }

    if (modals.showAddContainerDialog) {
        AddContainerDialog(
            onCreate = viewModel::addCustomContainer,
            onDismiss = { modals.showAddContainerDialog = false }
        )
    }

    if (modals.showCustomItemDialog) {
        CustomGearDialog(
            purseMoney = character.purseMoney ?: 0L,
            containers = containers,
            onCreateCustomItem = { name, qty, weight, cost, category, containerId, purchase ->
                viewModel.addCustomItem(name, qty, weight, cost, category, containerId, purchase)
            },
            onDismiss = { modals.showCustomItemDialog = false }
        )
    }

    modals.selectedItemForActions?.let { targetEntry ->
        ItemActionsDialog(
            entry = targetEntry,
            containers = containers,
            onSetQuantity = { qty -> viewModel.setItemQuantity(targetEntry.uid, qty) },
            onMoveToContainer = { destId -> viewModel.moveItemToContainer(targetEntry.uid, destId) },
            onDeleteItem = { viewModel.removeItem(targetEntry.uid) },
            onModifyItem = if (targetEntry.isModifiableGear()) {
                { modals.modifyingItemEntry = targetEntry }
            } else null,
            onDismiss = { modals.selectedItemForActions = null }
        )
    }

    val modTarget = modals.modifyingItemEntry?.let { stale ->
        character.inventoryItems.firstOrNull { it.uid == stale.uid } ?: stale
    }
    if (modTarget != null) {
        ItemModifierDialog(
            entry = modTarget,
            trademarkWeaponBonus = SwadeCalculator.trademarkWeaponBonus(character),
            characterInventory = character.inventoryItems,
            character = character,
            onSave = { overrides, upgrades, splitSingle, newCost, newWeight ->
                viewModel.modifyInventoryItem(
                    targetUid = modTarget.uid,
                    overrides = overrides,
                    upgrades = upgrades,
                    splitSingleFromStack = splitSingle,
                    newCost = newCost,
                    newWeightKg = newWeight
                )
                modals.modifyingItemEntry = null
            },
            onReset = {
                viewModel.resetInventoryItemModifications(modTarget.uid)
                modals.modifyingItemEntry = null
            },
            onDismiss = { modals.modifyingItemEntry = null }
        )
    }

    modals.pendingConfirmStepIndex?.let { step ->
        ConfirmAdvanceDialog(
            targetStepIndex = step,
            onConfirm = {
                modals.pendingConfirmStepIndex = null
                modals.activeRewardStepIndex = step
            },
            onDismiss = { modals.pendingConfirmStepIndex = null }
        )
    }

    modals.activeRewardStepIndex?.let { step ->
        AdvancementRewardModal(
            character = character,
            targetStepIndex = step,
            onDefer = {
                viewModel.deferNextAdvance()
                modals.activeRewardStepIndex = null
            },
            onCancelDeferred = {
                viewModel.cancelDeferredLatestAdvance(step) {
                    modals.activeRewardStepIndex = null
                }
            },
            onConfirmReward = { action ->
                viewModel.applyAdvanceReward(step, action) {
                    modals.activeRewardStepIndex = null
                }
            },
            onDismiss = { modals.activeRewardStepIndex = null }
        )
    }

    modals.pendingRevertRecord?.let { rec ->
        RevertAdvanceDialog(
            record = rec,
            onConfirmRevert = {
                viewModel.revertLatestAdvance {
                    modals.pendingRevertRecord = null
                }
            },
            onDismiss = { modals.pendingRevertRecord = null }
        )
    }

    modals.selectedInfoRecord?.let { rec ->
        AdvanceInfoDialog(
            record = rec,
            onDismiss = { modals.selectedInfoRecord = null }
        )
    }

    modals.selectedTraitForDetails?.let { trait ->
        TraitDetailDialog(
            trait = trait,
            onSaveAsModule = { bundle ->
                modals.selectedTraitForDetails = null
                modals.activeSaveBundle = bundle
            },
            onDismiss = { modals.selectedTraitForDetails = null }
        )
    }

    if (modals.showNotesEditor) {
        PlayerNotesEditorDialog(
            characterName = character.name,
            notes = character.notes,
            onNotesChange = viewModel::updateNotes,
            onDismiss = { modals.showNotesEditor = false }
        )
    }

    if (modals.showPowerShopDialog) {
        PowerShopDialog(
            character = character,
            onTogglePower = viewModel::togglePowerSelection,
            onDismiss = { modals.showPowerShopDialog = false }
        )
    }

    if (modals.showPowerPointsDialog) {
        PowerPointsManageDialog(
            availablePp = SwadeMagicRules.availablePowerPoints(character, derived.maxPowerPoints),
            maxPp = derived.maxPowerPoints,
            onAdd = viewModel::addPowerPoints,
            onSubtract = viewModel::subtractPowerPoints,
            onSet = viewModel::setPowerPoints,
            onRestoreFull = viewModel::restoreFullPowerPoints,
            onDismiss = { modals.showPowerPointsDialog = false }
        )
    }
}
