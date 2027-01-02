package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.DerivedStats
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.SwadeAmmoRules
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NaturalWeaponCombatCard(
    nat: NaturalWeaponDef,
    character: SwadeCharacter,
    derived: DerivedStats,
    onRollNaturalAttack: (NaturalWeaponDef) -> Unit,
    onRollNaturalDamage: (NaturalWeaponDef, Boolean) -> Unit,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    val lang = LocalAppLanguage.current

    val fightingId = "swade_core:skill_fighting"
    val fightingDef = SwadeCatalog.skillById(fightingId)
    val fightingName = fightingDef?.name(lang) ?: stringResource(R.string.combat_skill_default_name)
    val fightingDie = character.skillDie(fightingId)
    val fightingMod = derived.skillModifiers[fightingId] ?: 0
    val fightingText = if (fightingDie < 4) {
        stringResource(R.string.combat_skill_untrained_label, fightingName)
    } else {
        val modStr = when {
            fightingMod > 0 -> " +$fightingMod"
            fightingMod < 0 -> " $fightingMod"
            else -> ""
        }
        "$fightingName: ${SwadeDie.formatSides(fightingDie)}$modStr"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weapon_row_${nat.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            val natBadge = catalogState.itemBadges[character.ancestryId]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = nat.name(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (natBadge != null) {
                        ModuleSourceBadge(badge = natBadge)
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = CutCornerShape(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.combat_natural_weapon_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = fightingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.combat_inline_damage, nat.damage(lang)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onRollNaturalAttack(nat) },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("weapon_attack_${nat.id}")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.combat_attack_button),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                var natDamageMenuExpanded by remember(nat.id) { mutableStateOf(false) }
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.primary,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { onRollNaturalDamage(nat, false) }
                                    .padding(start = 10.dp, end = 4.dp)
                                    .testTag("weapon_damage_${nat.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.combat_damage_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            VerticalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .padding(vertical = 10.dp)
                                    .width(1.dp)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .fillMaxHeight()
                                    .clickable { natDamageMenuExpanded = true }
                                    .testTag("weapon_damage_menu_${nat.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.combat_damage_menu_cd),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    DropdownMenu(
                        expanded = natDamageMenuExpanded,
                        onDismissRequest = { natDamageMenuExpanded = false },
                        modifier = Modifier.testTag("weapon_damage_dropdown_${nat.id}")
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.combat_damage_raise_option),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            onClick = {
                                natDamageMenuExpanded = false
                                onRollNaturalDamage(nat, true)
                            },
                            modifier = Modifier.testTag("weapon_damage_raise_${nat.id}")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CombatAmmoSummarySection(
    ownedAmmoSummary: List<Pair<String, Int>>,
    missingCalibers: List<String>
) {
    val lang = LocalAppLanguage.current
    if (ownedAmmoSummary.isEmpty() && missingCalibers.isEmpty()) return

    HorizontalDivider(modifier = Modifier.padding(top = 2.dp))
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("combat_ammo_summary_section")
    ) {
        Text(
            text = stringResource(R.string.combat_ammo_available_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ownedAmmoSummary.forEach { (ammoId, count) ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = CutCornerShape(5.dp),
                    modifier = Modifier.testTag("combat_ammo_$ammoId")
                ) {
                    Text(
                        text = stringResource(
                            R.string.combat_ammo_chip_pcs,
                            SwadeAmmoRules.ammoShortLabel(ammoId, lang),
                            count
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            missingCalibers.forEach { caliber ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    shape = CutCornerShape(5.dp),
                    modifier = Modifier.testTag("combat_ammo_missing_$caliber")
                ) {
                    Text(
                        text = stringResource(R.string.combat_ammo_chip_pcs, caliber, 0),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
