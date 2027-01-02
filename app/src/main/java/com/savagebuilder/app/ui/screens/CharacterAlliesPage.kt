package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AllyNaturalWeapon
import com.savagebuilder.app.model.AmmoVariantOption
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.NaturalWeaponDef
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeAllyTemplates
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.components.AllyDeleteConfirmDialog
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.ArtDecoFramedCard
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun CharacterAlliesPage(
    allies: List<SwadeAlly>,
    onAddAlly: () -> Unit,
    onOpenAlly: (String) -> Unit,
    onDuplicateAlly: (String) -> Unit,
    onDeleteAlly: (String) -> Unit,
    onUpdateAllyWounds: (String, Long) -> Unit,
    onToggleAllyShaken: (String, Boolean) -> Unit,
    onToggleAllyDistracted: (String, Boolean) -> Unit = { _, _ -> },
    onToggleAllyVulnerable: (String, Boolean) -> Unit = { _, _ -> },
    onRollWeaponAttack: (String, InventoryEntry, CombatRangeBand, Boolean) -> Unit = { _, _, _, _ -> },
    onRollWeaponDamage: (String, InventoryEntry, Boolean, CombatRangeBand?, Boolean) -> Unit = { _, _, _, _, _ -> },
    onReloadWeapon: (String, InventoryEntry) -> Unit = { _, _ -> },
    onSwitchShotgunAmmo: (String, InventoryEntry) -> Unit = { _, _ -> },
    onSelectAmmoVariant: (String, InventoryEntry, AmmoVariantOption) -> Unit = { _, _, _ -> },
    onRollRacialNaturalAttack: (String, NaturalWeaponDef) -> Unit = { _, _ -> },
    onRollRacialNaturalDamage: (String, NaturalWeaponDef, Boolean) -> Unit = { _, _, _ -> },
    onRollCustomNaturalAttack: (String, AllyNaturalWeapon) -> Unit = { _, _ -> },
    onRollCustomNaturalDamage: (String, AllyNaturalWeapon, Boolean) -> Unit = { _, _, _ -> },
    listState: LazyListState = rememberLazyListState()
) {
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<SwadeAlly?>(null) }

    pendingDelete?.let { target ->
        AllyDeleteConfirmDialog(
            allyName = target.character.name,
            onConfirm = {
                onDeleteAlly(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    if (allies.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag("sheet_page_allies")
        ) {
            ArtDecoFramedCard(
                showSunburst = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("allies_empty_card")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = stringResource(R.string.ally_empty_title),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = stringResource(R.string.ally_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    ArtDecoChevronDivider()
                    Text(
                        text = stringResource(R.string.ally_empty_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onAddAlly,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.height(48.dp).testTag("allies_add_empty_btn")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.ally_add_btn))
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("sheet_page_allies")
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${stringResource(R.string.ally_tab_title)} (${allies.size}/${SwadeAllyTemplates.MAX_ALLIES})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Button(
                    onClick = onAddAlly,
                    enabled = allies.size < SwadeAllyTemplates.MAX_ALLIES,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier.height(48.dp).testTag("allies_add_btn")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ally_add_btn))
                }
            }
        }

        items(allies, key = { it.id }, contentType = { "ally_summary_card" }) { ally ->
            AllySummaryCard(
                ally = ally,
                onOpen = { onOpenAlly(ally.id) },
                onDuplicate = { onDuplicateAlly(ally.id) },
                onDelete = { pendingDelete = ally },
                onUpdateWounds = { next -> onUpdateAllyWounds(ally.id, next) },
                onToggleShaken = { shaken -> onToggleAllyShaken(ally.id, shaken) },
                onToggleDistracted = { distracted -> onToggleAllyDistracted(ally.id, distracted) },
                onToggleVulnerable = { vulnerable -> onToggleAllyVulnerable(ally.id, vulnerable) },
                onRollWeaponAttack = { entry, band, doubleBarrel ->
                    onRollWeaponAttack(ally.id, entry, band, doubleBarrel)
                },
                onRollWeaponDamage = { entry, raise, rangeOverride, doubleBarrel ->
                    onRollWeaponDamage(ally.id, entry, raise, rangeOverride, doubleBarrel)
                },
                onReloadWeapon = { entry -> onReloadWeapon(ally.id, entry) },
                onSwitchShotgunAmmo = { entry -> onSwitchShotgunAmmo(ally.id, entry) },
                onSelectAmmoVariant = { entry, opt -> onSelectAmmoVariant(ally.id, entry, opt) },
                onRollRacialNaturalAttack = { nw -> onRollRacialNaturalAttack(ally.id, nw) },
                onRollRacialNaturalDamage = { nw, raise -> onRollRacialNaturalDamage(ally.id, nw, raise) },
                onRollCustomNaturalAttack = { nw -> onRollCustomNaturalAttack(ally.id, nw) },
                onRollCustomNaturalDamage = { nw, raise -> onRollCustomNaturalDamage(ally.id, nw, raise) },
                catalogState = catalogState
            )
        }
    }
}
