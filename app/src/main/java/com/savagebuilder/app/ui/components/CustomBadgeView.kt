package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.ModuleBadgeInfo
import com.savagebuilder.app.ui.theme.LocalAppLanguage

@Composable
fun ModuleSourceBadge(
    badge: ModuleBadgeInfo,
    modifier: Modifier = Modifier
) {
    val bgColor = Color(CustomBadgeColors.parseColorLong(badge.badgeColorHex))
    val inkColor = Color(CustomBadgeColors.contrastInkLong(badge.badgeColorHex))
    val cdText = stringResource(R.string.module_source_tooltip, badge.moduleName)
    Surface(
        color = bgColor,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.dp, inkColor.copy(alpha = 0.28f)),
        modifier = modifier
            .semantics { contentDescription = cdText }
            .testTag("module_badge_${badge.moduleId}")
    ) {
        Text(
            text = badge.badgeText,
            color = inkColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.4.sp
            ),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun DisabledModuleBadge(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = modifier.testTag("module_disabled_badge")
    ) {
        Text(
            text = stringResource(R.string.module_item_missing_badge),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EmbeddedAncestryBadge(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = modifier.testTag("ancestry_embedded_badge")
    ) {
        Text(
            text = stringResource(R.string.ancestry_embedded_badge),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EmbeddedTraitBadge(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CutCornerShape(4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = modifier.testTag("trait_embedded_badge")
    ) {
        Text(
            text = stringResource(R.string.trait_embedded_badge),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgeColorPalettePicker(
    selectedHex: String,
    hexInput: String,
    onSelectHex: (String) -> Unit,
    onHexInputChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val normalizedSelected = CustomBadgeColors.normalizeHexColor(selectedHex)
        ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
    val parsedInput = CustomBadgeColors.normalizeHexColor(hexInput)
    val isHexInvalid = hexInput.isNotBlank() && parsedInput == null

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.modules_badge_color_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CustomBadgeColors.PALETTE.forEach { preset ->
                val isSelected = normalizedSelected.equals(preset.hex, ignoreCase = true)
                val bgColor = Color(CustomBadgeColors.parseColorLong(preset.hex))
                val checkInk = Color(CustomBadgeColors.contrastInkLong(preset.hex))
                val presetName = preset.name(lang)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CutCornerShape(7.dp))
                        .background(bgColor)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            },
                            shape = CutCornerShape(7.dp)
                        )
                        .clickable { onSelectHex(preset.hex) }
                        .semantics { contentDescription = presetName }
                        .testTag("badge_palette_${preset.hex.removePrefix("#")}")
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = checkInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = hexInput,
            onValueChange = onHexInputChange,
            label = { Text(stringResource(R.string.modules_hex_label)) },
            singleLine = true,
            isError = isHexInvalid,
            supportingText = if (isHexInvalid) {
                { Text(stringResource(R.string.modules_hex_invalid)) }
            } else null,
            leadingIcon = {
                val previewHex = parsedInput ?: normalizedSelected
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CutCornerShape(4.dp))
                        .background(Color(CustomBadgeColors.parseColorLong(previewHex)))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            CutCornerShape(4.dp)
                        )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("module_hex_input")
        )
    }
}

@Composable
fun ModuleBadgeLivePreview(
    moduleName: String,
    badgeText: String,
    badgeColorHex: String,
    modifier: Modifier = Modifier
) {
    val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
        .ifBlank { "Mod" }
    val normalizedColor = CustomBadgeColors.normalizeHexColor(badgeColorHex)
        ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
    val previewBadge = ModuleBadgeInfo(
        moduleId = "preview",
        moduleName = moduleName.ifBlank { "Module" },
        badgeText = cleanBadge,
        badgeColorHex = normalizedColor
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.modules_preview_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CutCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.modules_preview_sample_item),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    ModuleSourceBadge(badge = previewBadge)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = moduleName.trim().ifBlank { "Module" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
