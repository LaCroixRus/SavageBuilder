package com.savagebuilder.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.savagebuilder.app.model.AdvanceRecord
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel

@Stable
internal class AllyMiniSheetModalState {
    var menuExpanded by mutableStateOf(false)
    var showIdentityDialog by mutableStateOf(false)
    var showAncestryPicker by mutableStateOf(false)
    var showSkillEditor by mutableStateOf(false)
    var showEdgesEditor by mutableStateOf(false)
    var showHindrancesEditor by mutableStateOf(false)
    var showAddNatural by mutableStateOf(false)
    var showManualGear by mutableStateOf(false)
    var showShopOverlay by mutableStateOf(false)
    var showDeleteConfirm by mutableStateOf(false)

    var pendingConfirmStepIndex by mutableStateOf<Int?>(null)
    var activeRewardStepIndex by mutableStateOf<Int?>(null)
    var pendingRevertRecord by mutableStateOf<AdvanceRecord?>(null)
    var selectedInfoRecord by mutableStateOf<AdvanceRecord?>(null)

    val hasAnySubModal: Boolean
        get() = showIdentityDialog || showAncestryPicker || showSkillEditor ||
            showEdgesEditor || showHindrancesEditor || showAddNatural || showManualGear ||
            showShopOverlay || showDeleteConfirm || pendingConfirmStepIndex != null ||
            activeRewardStepIndex != null || pendingRevertRecord != null || selectedInfoRecord != null
}

@Composable
internal fun rememberAllyMiniSheetModalState(allyId: String): AllyMiniSheetModalState =
    remember(allyId) { AllyMiniSheetModalState() }

@Composable
internal fun AllyMiniSheetDialogs(
    ally: SwadeAlly,
    viewModel: CharacterSheetViewModel,
    modals: AllyMiniSheetModalState,
    onDeleted: () -> Unit
) {
    val char = ally.character

    if (modals.showIdentityDialog) {
        AllyIdentityDialog(
            ally = ally,
            onSave = { name, concept, wc ->
                viewModel.updateAllyIdentity(ally.id, name = name, concept = concept, isWildCard = wc)
                modals.showIdentityDialog = false
            },
            onPickAncestry = { modals.showAncestryPicker = true },
            onSelectHeritage = { heritage -> viewModel.updateAllyHalfElfHeritage(ally.id, heritage) },
            onDismiss = { modals.showIdentityDialog = false }
        )
    }
    if (modals.showAncestryPicker) {
        AllyAncestryPickerDialog(
            currentAncestryId = char.ancestryId,
            onSelect = { ancId ->
                viewModel.updateAllyIdentity(ally.id, ancestryId = ancId)
                modals.showAncestryPicker = false
            },
            onDismiss = { modals.showAncestryPicker = false }
        )
    }
    if (modals.showSkillEditor) {
        AllySkillEditorDialog(
            ally = ally,
            onSetSkillDie = { skillId, die -> viewModel.setAllySkillDie(ally.id, skillId, die) },
            onRemoveSkill = { skillId -> viewModel.removeAllySkill(ally.id, skillId) },
            onDismiss = { modals.showSkillEditor = false }
        )
    }
    if (modals.showEdgesEditor) {
        AllyEdgesEditorDialog(
            ally = ally,
            onToggleEdge = { edgeId -> viewModel.toggleAllyEdge(ally.id, edgeId) },
            onDismiss = { modals.showEdgesEditor = false }
        )
    }
    if (modals.showHindrancesEditor) {
        AllyHindrancesEditorDialog(
            ally = ally,
            onToggleHindrance = { hindId -> viewModel.toggleAllyHindrance(ally.id, hindId) },
            onDismiss = { modals.showHindrancesEditor = false }
        )
    }
    if (modals.showAddNatural) {
        AllyAddNaturalWeaponDialog(
            onAdd = { name, dmg, notes, attackType, attr, dieSides, flatBonus ->
                viewModel.addAllyCustomNaturalWeapon(
                    allyId = ally.id,
                    name = name,
                    damage = dmg,
                    notes = notes,
                    attackType = attackType,
                    damageAttribute = attr,
                    damageDieSides = dieSides,
                    damageFlatBonus = flatBonus
                )
                modals.showAddNatural = false
            },
            onDismiss = { modals.showAddNatural = false }
        )
    }
    if (modals.showManualGear) {
        AllyAddManualGearDialog(
            onAdd = { name, cat, qty, weight, dmg, range, ap, rof, shots, armor, parry, notes ->
                viewModel.addAllyCustomGear(ally.id, name, cat, qty, weight, dmg, range, ap, rof, shots, armor, parry, notes)
                modals.showManualGear = false
            },
            onDismiss = { modals.showManualGear = false }
        )
    }
    if (modals.showDeleteConfirm) {
        AllyDeleteConfirmDialog(
            allyName = char.name,
            onConfirm = {
                modals.showDeleteConfirm = false
                viewModel.deleteAlly(ally.id)
                onDeleted()
            },
            onDismiss = { modals.showDeleteConfirm = false }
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
            character = char,
            targetStepIndex = step,
            isWildCard = ally.isWildCard,
            onDefer = {
                viewModel.deferAllyAdvance(ally.id)
                modals.activeRewardStepIndex = null
            },
            onCancelDeferred = {
                viewModel.cancelAllyDeferredAdvance(ally.id)
                modals.activeRewardStepIndex = null
            },
            onConfirmReward = { action ->
                viewModel.applyAllyAdvanceReward(ally.id, step, action)
                modals.activeRewardStepIndex = null
            },
            onDismiss = { modals.activeRewardStepIndex = null }
        )
    }
    modals.pendingRevertRecord?.let { rec ->
        RevertAdvanceDialog(
            record = rec,
            onConfirmRevert = {
                viewModel.revertAllyLatestAdvance(ally.id)
                modals.pendingRevertRecord = null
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
}
