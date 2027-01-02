package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AmmoPresetDef
import com.savagebuilder.app.model.AmmoPresetGroup
import com.savagebuilder.app.model.SwadeAmmoPresets
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

/**
 * Shared Art Deco dropdown selector for all 17 Tactical SWADE - Modern Gun Options ammo presets.
 * Used in both ItemModifierParamsTab (inventory ammo stacks) and GearConstructorSections (new ammo).
 * Keeps DropdownMenu mounted in a persistent Box to prevent popup window teardown artifacts.
 */
@Composable
internal fun AmmoPresetDropdown(
    selectedPresetId: String?,
    catalogGearId: String? = null,
    isShotgun12G: Boolean = false,
    onSelectPreset: (AmmoPresetDef?) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    var expanded by remember { mutableStateOf(false) }
    val selectedPreset = remember(selectedPresetId) { SwadeAmmoPresets.byId(selectedPresetId) }
    val summaryLabel = selectedPreset?.let {
        "${it.name(lang)} (${it.costMultiplierLabel(lang)})"
    } ?: stringResource(R.string.ammo_preset_standard)
    val cd = stringResource(R.string.ammo_preset_dropdown_cd)
    val shape = CutCornerShape(8.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.ammo_preset_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.ammo_preset_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = shape,
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        expanded -> MaterialTheme.colorScheme.primary
                        selectedPreset != null -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.8f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .semantics { contentDescription = cd }
                    .testTag("${testTagPrefix}_dropdown")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = summaryLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedPreset != null) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selectedPreset != null) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .widthIn(min = 280.dp, max = 400.dp)
                    .heightIn(max = 420.dp)
                    .testTag("${testTagPrefix}_menu")
            ) {
                val isStandard = selectedPreset == null
                DropdownMenuItem(
                    leadingIcon = {
                        if (isStandard) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Spacer(modifier = Modifier.size(18.dp))
                        }
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.ammo_preset_standard),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isStandard) FontWeight.Bold else FontWeight.Medium,
                            color = if (isStandard) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectPreset(null)
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_opt_standard")
                )

                listOf(AmmoPresetGroup.FIREARM, AmmoPresetGroup.SHOT_SHELL).forEach { group ->
                    val groupPresets = if (group == AmmoPresetGroup.FIREARM) {
                        SwadeAmmoPresets.firearmPresets
                    } else {
                        SwadeAmmoPresets.shotShellPresets
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = group.title(lang),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        enabled = false,
                        onClick = {}
                    )
                    groupPresets.forEach { preset ->
                        val allowed = SwadeAmmoPresets.isPresetAllowedForAmmo(preset, catalogGearId)
                        val isSelected = selectedPreset?.id == preset.id
                        val modSummary = remember(preset.id, isShotgun12G, lang) {
                            preset.summaryText(isShotgun12G, lang)
                        }
                        DropdownMenuItem(
                            enabled = allowed,
                            leadingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(18.dp))
                                }
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = preset.name(lang),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                !allowed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                                isSelected -> MaterialTheme.colorScheme.tertiary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Text(
                                            text = preset.costMultiplierLabel(lang),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (allowed) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            },
                                            maxLines = 1
                                        )
                                    }
                                    val subLine = when {
                                        !allowed -> stringResource(R.string.ammo_preset_sabot_blocked_hint)
                                        modSummary.isNotBlank() -> modSummary
                                        else -> preset.notes(lang)
                                    }
                                    Text(
                                        text = subLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (allowed && modSummary.isNotBlank()) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            onClick = {
                                expanded = false
                                onSelectPreset(preset)
                            },
                            modifier = Modifier.testTag("${testTagPrefix}_opt_${preset.id}")
                        )
                    }
                }
            }
        }

        if (selectedPreset?.group == AmmoPresetGroup.SHOT_SHELL) {
            Text(
                text = stringResource(R.string.ammo_preset_shot_shell_extra_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
