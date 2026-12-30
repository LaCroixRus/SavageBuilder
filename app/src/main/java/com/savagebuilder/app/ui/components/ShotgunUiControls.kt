package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ResolvedGearProfile
import com.savagebuilder.app.model.ShotgunAmmoType
import com.savagebuilder.app.model.SwadeShotgunRules
import com.savagebuilder.app.model.parseRangeTriple
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

/**
 * Compact icon-only button for switching shotgun ammo type (Buckshot ↔ Slugs).
 * Keeps a full 48.dp minimum touch target while displaying only the icon.
 */
@Composable
internal fun ShotgunAmmoSwitchButton(
    entry: InventoryEntry,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val currentAmmoLabel = SwadeShotgunRules.effectiveAmmoType(entry).shortLabel(lang)
    IconButton(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Default.SwapHoriz,
            contentDescription = stringResource(R.string.shotgun_switch_ammo_cd, currentAmmoLabel),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Compact badge displaying the currently selected shotgun ammo type (and +2 for buckshot).
 */
@Composable
internal fun ShotgunAmmoBadge(
    entry: InventoryEntry,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val ammoType = SwadeShotgunRules.effectiveAmmoType(entry)
    val isBuckshot = ammoType == ShotgunAmmoType.BUCKSHOT
    val label = if (isBuckshot) "${ammoType.shortLabel(lang)} +2" else ammoType.shortLabel(lang)
    Surface(
        color = if (isBuckshot) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        },
        shape = CutCornerShape(4.dp),
        modifier = modifier.testTag("weapon_shotgun_ammo_badge_${entry.uid}")
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isBuckshot) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/**
 * Shared Reload button that replaces the Attack button when magazine reaches 0/N.
 */
@Composable
internal fun EmptyMagazineReloadButton(
    entry: InventoryEntry,
    currentMag: Int,
    maxShots: Int,
    canReload: Boolean,
    hasReserveAmmo: Boolean,
    onReload: () -> Unit,
    reloadTag: String,
    modifier: Modifier = Modifier,
    magTextTag: String? = null,
    compact: Boolean = false
) {
    val lang = LocalAppLanguage.current
    val borderColor = MaterialTheme.colorScheme.error.copy(alpha = if (canReload) 0.9f else 0.55f)
    val text = if (hasReserveAmmo) {
        stringResource(R.string.weapon_reload_empty_btn, currentMag, maxShots)
    } else {
        stringResource(R.string.weapon_reload_no_ammo)
    }
    OutlinedButton(
        onClick = onReload,
        enabled = canReload,
        shape = CutCornerShape(if (compact) 6.dp else 8.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.error,
            disabledContentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = if (compact) 8.dp else 10.dp),
        modifier = modifier
            .height(48.dp)
            .testTag(reloadTag)
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = stringResource(R.string.combat_weapon_reload_cd, entry.displayName(lang)),
            modifier = Modifier.size(if (compact) 16.dp else 18.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (magTextTag != null) Modifier.testTag(magTextTag) else Modifier
        )
    }
}

/**
 * Shared dropdown items for ranged attack menu: range bands (filtered for buckshot)
 * plus double-barrel fire option when both barrels are loaded.
 */
@Composable
internal fun WeaponAttackRangeMenuItems(
    entry: InventoryEntry,
    profile: ResolvedGearProfile,
    tagPrefix: String,
    onDismiss: () -> Unit,
    onSelectAttack: (CombatRangeBand, Boolean) -> Unit
) {
    val lang = LocalAppLanguage.current
    val parsedRanges = remember(profile.range) { parseRangeTriple(profile.range) }
    val allowedBands = remember(entry.catalogGearId, entry.loadedAmmoTypeId) {
        SwadeShotgunRules.allowedRangeBands(entry)
    }
    val canDoubleBarrel = SwadeShotgunRules.canFireDoubleBarrel(entry)

    allowedBands.forEach { band ->
        val distHint = parsedRanges?.let { (s, m, l) ->
            when (band) {
                CombatRangeBand.SHORT -> stringResource(R.string.combat_range_short_hint, s)
                CombatRangeBand.MEDIUM -> stringResource(R.string.combat_range_medium_hint, s + 1, m)
                CombatRangeBand.LONG -> stringResource(R.string.combat_range_long_hint, m + 1, l)
                CombatRangeBand.EXTREME -> stringResource(R.string.combat_range_extreme_hint, l)
            }
        }
        val penStr = if (band.penalty == 0) "0" else "−${-band.penalty}"
        val itemTitle = if (distHint != null) {
            "${band.title(lang)} ($distHint) • $penStr"
        } else {
            "${band.title(lang)} ($penStr)"
        }
        DropdownMenuItem(
            text = {
                Text(
                    text = itemTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (band == CombatRangeBand.SHORT) FontWeight.Medium else FontWeight.SemiBold
                )
            },
            onClick = {
                onDismiss()
                onSelectAttack(band, false)
            },
            modifier = Modifier.testTag("${tagPrefix}_range_${band.id}_${entry.uid}")
        )
    }

    if (canDoubleBarrel) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.shotgun_double_barrel_attack),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            onClick = {
                onDismiss()
                onSelectAttack(CombatRangeBand.SHORT, true)
            },
            modifier = Modifier.testTag("${tagPrefix}_double_barrel_${entry.uid}")
        )
    }
}

/**
 * Shared dropdown items for weapon damage menu: buckshot range overrides, raise (+1d6),
 * and double-barrel (+4) options for both double-barrel shotguns.
 */
@Composable
internal fun WeaponDamageMenuItems(
    entry: InventoryEntry,
    tagPrefix: String,
    onDismiss: () -> Unit,
    onSelectDamage: (withRaise: Boolean, rangeBandOverride: CombatRangeBand?, doubleBarrel: Boolean) -> Unit
) {
    val isShotgun = SwadeShotgunRules.isShotgun(entry)
    val isBuckshot = isShotgun && SwadeShotgunRules.effectiveAmmoType(entry) == ShotgunAmmoType.BUCKSHOT
    val isDoubleBarrel = SwadeShotgunRules.isDoubleBarrel(entry)

    if (isBuckshot) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.shotgun_damage_short_opt), style = MaterialTheme.typography.bodyMedium) },
            onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.SHORT, false) },
            modifier = Modifier.testTag("${tagPrefix}_dmg_short_${entry.uid}")
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.shotgun_damage_medium_opt), style = MaterialTheme.typography.bodyMedium) },
            onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.MEDIUM, false) },
            modifier = Modifier.testTag("${tagPrefix}_dmg_medium_${entry.uid}")
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.shotgun_damage_long_opt), style = MaterialTheme.typography.bodyMedium) },
            onClick = { onDismiss(); onSelectDamage(false, CombatRangeBand.LONG, false) },
            modifier = Modifier.testTag("${tagPrefix}_dmg_long_${entry.uid}")
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DropdownMenuItem(
            text = { Text(stringResource(R.string.shotgun_damage_short_raise_opt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
            onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.SHORT, false) },
            modifier = Modifier.testTag("${tagPrefix}_dmg_short_raise_${entry.uid}")
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.shotgun_damage_medium_raise_opt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
            onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.MEDIUM, false) },
            modifier = Modifier.testTag("${tagPrefix}_dmg_medium_raise_${entry.uid}")
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.shotgun_damage_long_raise_opt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
            onClick = { onDismiss(); onSelectDamage(true, CombatRangeBand.LONG, false) },
            modifier = Modifier.testTag("${tagPrefix}_dmg_long_raise_${entry.uid}")
        )
    } else {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.combat_damage_raise_option),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            onClick = { onDismiss(); onSelectDamage(true, null, false) },
            modifier = Modifier.testTag("${tagPrefix}_raise_${entry.uid}")
        )
    }

    if (isDoubleBarrel) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.shotgun_double_barrel_damage),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            onClick = { onDismiss(); onSelectDamage(false, null, true) },
            modifier = Modifier.testTag("${tagPrefix}_double_barrel_dmg_${entry.uid}")
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.shotgun_double_barrel_damage_raise),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            onClick = { onDismiss(); onSelectDamage(true, null, true) },
            modifier = Modifier.testTag("${tagPrefix}_double_barrel_dmg_raise_${entry.uid}")
        )
    }
}
