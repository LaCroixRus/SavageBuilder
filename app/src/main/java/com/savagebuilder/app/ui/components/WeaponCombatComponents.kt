package com.savagebuilder.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeAmmoVariantEngine
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.model.SwadeNaturalWeapons
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun WeaponsCombatCard(
    character: SwadeCharacter,
    derived: DerivedStats,
    containers: List<InventoryContainer>,
    onRollDualAttack: () -> Unit = {},
    onEquipToHand: (InventoryEntry, EquippedHandState?) -> Unit = { _, _ -> },
    onStowToBelt: (InventoryEntry) -> Unit = {},
    onRollAttack: (InventoryEntry, CombatRangeBand, Boolean) -> Unit,
    onRollDamage: (InventoryEntry, Boolean, CombatRangeBand?, Boolean) -> Unit,
    onRollNaturalAttack: (NaturalWeaponDef) -> Unit = {},
    onRollNaturalDamage: (NaturalWeaponDef, Boolean) -> Unit = { _, _ -> },
    onReloadWeapon: (InventoryEntry) -> Unit = {},
    onSwitchShotgunAmmo: (InventoryEntry) -> Unit = {},
    onSelectAmmoVariant: (InventoryEntry, AmmoVariantOption) -> Unit = { _, _ -> },
    onModifyWeapon: ((InventoryEntry) -> Unit)? = null,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val combatEntries = remember(character.inventoryItems) {
        character.inventoryItems.filter { it.quantity > 0 && it.isCombatGear() }
    }
    val weaponEntries = remember(combatEntries) {
        combatEntries.filter { it.isWeapon() }
    }
    val inHandEntries = remember(combatEntries) {
        combatEntries
            .filter { it.isHeldInHand() }
            .sortedBy {
                when (it.handState) {
                    EquippedHandState.MAIN_HAND, EquippedHandState.BOTH_HANDS -> 0
                    EquippedHandState.OFF_HAND -> 1
                    EquippedHandState.ON_BELT -> 2
                }
            }
    }
    val onBeltEntries = remember(combatEntries) {
        combatEntries.filter { !it.isHeldInHand() }
    }
    val naturalWeapons = remember(character.ancestryId, catalogState.revision) {
        SwadeNaturalWeapons.forCharacter(character)
    }
    val containerNameMap = remember(containers, lang, langCode, locRev) {
        containers.associate { it.id to InventoryContainers.containerDisplayName(it, lang) }
    }
    val oneArm = remember(
        character.hindrances,
        character.ancestryId,
        character.advanceHistory,
        catalogState.revision
    ) {
        SwadeHandRules.hasOneArm(character)
    }
    val ambidextrous = remember(
        character.edgeIds,
        character.ancestryId,
        character.advanceHistory,
        character.halfElfHeritage,
        catalogState.revision
    ) {
        SwadeHandRules.hasAmbidextrous(character)
    }
    val hasDualEdge = remember(
        character.edgeIds,
        character.ancestryId,
        character.advanceHistory,
        character.halfElfHeritage,
        catalogState.revision
    ) {
        SwadeHandRules.hasDualAttackEdge(character)
    }

    ArtDecoFramedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weapons_combat_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ArtDecoSectionHeader(
                title = stringResource(R.string.combat_weapons_title)
            )

            if (combatEntries.isEmpty() && naturalWeapons.isEmpty()) {
                Text(
                    text = stringResource(R.string.combat_weapons_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (combatEntries.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.combat_in_hands_section),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("combat_in_hands_header")
                    )

                    if (hasDualEdge && !oneArm) {
                        DualAttackActionCard(
                            character = character,
                            onRollDualAttack = onRollDualAttack,
                            catalogState = catalogState
                        )
                    }

                    if (inHandEntries.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("combat_in_hands_empty")
                        ) {
                            Text(
                                text = stringResource(R.string.combat_in_hands_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                inHandEntries.forEach { entry ->
                    key(entry.uid) {
                        EquippedWeaponCombatCard(
                            entry = entry,
                            character = character,
                            derived = derived,
                            containerNameMap = containerNameMap,
                            oneArm = oneArm,
                            ambidextrous = ambidextrous,
                            onEquipToHand = onEquipToHand,
                            onStowToBelt = onStowToBelt,
                            onRollAttack = onRollAttack,
                            onRollDamage = onRollDamage,
                            onReloadWeapon = onReloadWeapon,
                            onSwitchShotgunAmmo = onSwitchShotgunAmmo,
                            onSelectAmmoVariant = onSelectAmmoVariant,
                            onModifyWeapon = onModifyWeapon,
                            catalogState = catalogState
                        )
                    }
                }

                naturalWeapons.forEach { nat ->
                    NaturalWeaponCombatCard(
                        nat = nat,
                        character = character,
                        derived = derived,
                        onRollNaturalAttack = onRollNaturalAttack,
                        onRollNaturalDamage = onRollNaturalDamage,
                        catalogState = catalogState
                    )
                }

                if (combatEntries.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    Text(
                        text = stringResource(R.string.combat_on_belt_section, onBeltEntries.size),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("combat_on_belt_header")
                    )
                    if (onBeltEntries.isEmpty()) {
                        Text(
                            text = stringResource(R.string.combat_on_belt_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("combat_on_belt_empty")
                        )
                    } else {
                        onBeltEntries.forEach { beltEntry ->
                            key("belt_${beltEntry.uid}") {
                                val beltContainerName = containerNameMap[beltEntry.containerId]
                                    ?: containerNameMap[InventoryContainers.WORN_ID]
                                    ?: InventoryContainers.WORN_NAME
                                OnBeltGearCard(
                                    entry = beltEntry,
                                    containerName = beltContainerName,
                                    character = character,
                                    oneArmActive = oneArm,
                                    onEquipToHand = onEquipToHand,
                                    catalogState = catalogState
                                )
                            }
                        }
                    }
                }
            }

            val ownedAmmoSummary = remember(character.inventoryItems) {
                character.inventoryItems
                    .filter { it.quantity > 0 && it.resolvedCategory() == GearCategory.AMMO }
                    .mapNotNull { entry -> entry.catalogGearId?.let { id -> id to entry } }
                    .groupBy({ it.first }, { it.second })
                    .map { (ammoId, entries) ->
                        val totalRounds = entries.sumOf {
                            if (it.isAmmoNormalized) it.quantity else it.quantity * SwadeAmmoRules.ammoPackSize(ammoId)
                        }
                        ammoId to totalRounds
                    }
            }

            val missingCalibers = remember(weaponEntries, character.inventoryItems, lang, langCode, locRev, catalogState.revision) {
                weaponEntries
                    .mapNotNull { w ->
                        val req = SwadeAmmoRules.requirementForWeaponEntry(w, lang, character) ?: return@mapNotNull null
                        val variants = SwadeAmmoVariantEngine.availableVariantsForWeapon(character.inventoryItems, w, lang, character)
                        if (variants.isEmpty()) req.caliberLabel else null
                    }
                    .distinct()
            }

            CombatAmmoSummarySection(
                ownedAmmoSummary = ownedAmmoSummary,
                missingCalibers = missingCalibers
            )
        }
    }
}
