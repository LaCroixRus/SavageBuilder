package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeMagicRules
import com.savagebuilder.app.ui.components.ArmorBodyDiagramCard
import com.savagebuilder.app.ui.components.CombatHubCallbacks
import com.savagebuilder.app.ui.components.LearnedPowerCard
import com.savagebuilder.app.ui.components.MagicHeaderCard
import com.savagebuilder.app.ui.components.MagicLockedCard
import com.savagebuilder.app.ui.components.WeaponsCombatCard
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel

@Composable
fun CharacterCombatPage(
    character: SwadeCharacter,
    derived: DerivedStats,
    containers: List<InventoryContainer>,
    viewModel: CharacterSheetViewModel,
    onModifyWeapon: (InventoryEntry) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val hubCallbacks = remember(viewModel, character.wounds, character.fatigue) {
        CombatHubCallbacks(
            onToggleShaken = { viewModel.updateTracker(shaken = it) },
            onToggleDistracted = { viewModel.updateTracker(distracted = it) },
            onToggleVulnerable = { viewModel.updateTracker(vulnerable = it) },
            onIncrementWounds = { viewModel.updateTracker(wounds = character.wounds + 1L) },
            onDecrementWounds = { viewModel.updateTracker(wounds = (character.wounds - 1L).coerceAtLeast(0L)) },
            onIncrementFatigue = { viewModel.updateTracker(fatigue = character.fatigue + 1L) },
            onDecrementFatigue = { viewModel.updateTracker(fatigue = (character.fatigue - 1L).coerceAtLeast(0L)) },
            onStowItem = { entry -> viewModel.stowItemToBelt(entry.uid) }
        )
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("sheet_page_combat")
    ) {
        // 1. Unified Status, Armor Silhouette & Hands Hub
        item(key = "combat_hub") {
            ArmorBodyDiagramCard(
                character = character,
                derived = derived,
                hubCallbacks = hubCallbacks,
                catalogState = catalogState
            )
        }

        // 2. Weapons & Combat Rolls
        item(key = "weapons_combat") {
            WeaponsCombatCard(
                character = character,
                derived = derived,
                containers = containers,
                onRollDualAttack = { viewModel.rollDualAttack() },
                onEquipToHand = { entry, hand -> viewModel.equipItemToHand(entry.uid, hand) },
                onStowToBelt = { entry -> viewModel.stowItemToBelt(entry.uid) },
                onRollAttack = { entry, rangeBand, doubleBarrel ->
                    viewModel.rollWeaponAttack(entry, rangeBand, doubleBarrel)
                },
                onRollDamage = { entry, withRaise, rangeOverride, doubleBarrel ->
                    viewModel.rollWeaponDamage(entry, withRaise, rangeOverride, doubleBarrel)
                },
                onRollNaturalAttack = viewModel::rollNaturalWeaponAttack,
                onRollNaturalDamage = { nat, withRaise -> viewModel.rollNaturalWeaponDamage(nat, withRaise) },
                onReloadWeapon = viewModel::reloadWeapon,
                onSwitchShotgunAmmo = viewModel::switchShotgunAmmo,
                onSelectAmmoVariant = viewModel::switchWeaponAmmoVariant,
                onModifyWeapon = onModifyWeapon,
                catalogState = catalogState
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun CharacterMagicPage(
    character: SwadeCharacter,
    derived: DerivedStats,
    viewModel: CharacterSheetViewModel,
    onOpenPowerShop: () -> Unit,
    onOpenPpDialog: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val hasArcane = remember(character.ancestryId, character.edgeIds, catalogState.revision) {
        SwadeMagicRules.hasArcaneBackground(character)
    }
    val traditions = remember(character.ancestryId, character.edgeIds, catalogState.revision) {
        SwadeMagicRules.arcaneTraditions(character)
    }
    var selectedSkillId by remember(character.id, traditions) {
        mutableStateOf(SwadeMagicRules.primaryArcaneTradition(character)?.skillId)
    }
    val activeTradition = traditions.firstOrNull { it.skillId == selectedSkillId }
        ?: traditions.firstOrNull()
    val availablePp = SwadeMagicRules.availablePowerPoints(character, derived.maxPowerPoints)
    val powerLimit = remember(character.ancestryId, character.edgeIds, catalogState.revision) {
        SwadeMagicRules.powerLimit(character)
    }
    val learnedPowers = remember(
        character.ancestryId,
        character.powerIds,
        character.traitSnapshots?.contentHash,
        character.traitSnapshots?.useEmbeddedIds,
        catalogState.revision
    ) {
        SwadeMagicRules.effectivePowerIds(character).mapNotNull { SwadeCatalog.resolvePower(character, it) }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("sheet_page_magic")
    ) {
        if (!hasArcane || activeTradition == null) {
            item {
                MagicLockedCard()
                Spacer(modifier = Modifier.height(16.dp))
            }
        } else {
            item {
                MagicHeaderCard(
                    availablePp = availablePp,
                    maxPp = derived.maxPowerPoints,
                    learnedCount = learnedPowers.size,
                    powerLimit = powerLimit,
                    traditions = traditions,
                    activeTradition = activeTradition,
                    onSelectTradition = { selectedSkillId = it },
                    onDecrementPp = { viewModel.subtractPowerPoints(1L) },
                    onIncrementPp = { viewModel.addPowerPoints(1L) },
                    onRestoreWithBenny = { viewModel.restorePowerPointsWithBenny() },
                    onOpenPpDialog = onOpenPpDialog,
                    onOpenPowerShop = onOpenPowerShop
                )
            }

            item {
                Text(
                    text = stringResource(R.string.magic_learned_section_title, learnedPowers.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (learnedPowers.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("magic_learned_empty_card")
                    ) {
                        Text(
                            text = stringResource(R.string.magic_learned_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(learnedPowers, key = { it.id }, contentType = { "magic_power_card" }) { power ->
                    val skillId = activeTradition.skillId
                    val skillDie = character.skillDie(skillId)
                    val skillMod = derived.skillModifiers[skillId] ?: 0

                    LearnedPowerCard(
                        power = power,
                        sourceBadge = SwadeCatalog.badgeForCharacterItem(character, power.id),
                        isEmbedded = SwadeCatalog.isUsingEmbeddedPower(character, power.id),
                        arcaneSkillName = activeTradition.skillName(lang),
                        arcaneSkillDie = skillDie,
                        arcaneSkillMod = skillMod,
                        availablePp = availablePp,
                        onCast = { cost, optionLabel ->
                            viewModel.castPower(
                                power = power,
                                castCost = cost,
                                optionLabel = optionLabel,
                                skillIdOverride = skillId
                            )
                        },
                        onRollDamage = { damageOverride, optionLabel, withRaise ->
                            viewModel.rollPowerDamage(
                                power = power,
                                damageSpecOverride = damageOverride,
                                optionLabel = optionLabel,
                                withRaise = withRaise
                            )
                        },
                        onRemovePower = { viewModel.togglePowerSelection(power) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
