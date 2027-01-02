package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AvailableLanguageOption
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCatalogState
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.CharacterRosterCard
import com.savagebuilder.app.ui.components.artDecoSunburst
import com.savagebuilder.app.ui.theme.BrandHeaderTextStyle
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RosterTopAppBar(
    availableLanguages: List<AvailableLanguageOption>,
    activeCode: String,
    langMenuExpanded: Boolean,
    onLangMenuExpandedChange: (Boolean) -> Unit,
    onSelectLanguageCode: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .artDecoSunburst(
                lineColor = MaterialTheme.colorScheme.primary,
                originXFraction = 0.5f,
                originYFraction = 0.0f,
                rayAlpha = 0.14f,
                archAlpha = 0.16f,
                rayCount = 16
            )
    ) {
        val toggleLangCd = stringResource(R.string.roster_lang_toggle_cd)
        val activeOption = availableLanguages.firstOrNull {
            it.code.equals(activeCode, ignoreCase = true)
        } ?: availableLanguages.first()
        CenterAlignedTopAppBar(
            navigationIcon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CutCornerShape(7.dp))
                            .clickable(enabled = availableLanguages.size > 1) {
                                if (availableLanguages.size == 2) {
                                    val next = availableLanguages.firstOrNull {
                                        !it.code.equals(activeCode, ignoreCase = true)
                                    } ?: availableLanguages.first()
                                    onSelectLanguageCode(next.code)
                                } else if (availableLanguages.size > 2) {
                                    onLangMenuExpandedChange(true)
                                }
                            }
                            .semantics { contentDescription = toggleLangCd }
                            .testTag("roster_lang_toggle")
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CutCornerShape(7.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(3.dp)
                            ) {
                                if (availableLanguages.size <= 2) {
                                    availableLanguages.forEach { option ->
                                        val isActive = activeCode.equals(option.code, ignoreCase = true)
                                        Surface(
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            shape = CutCornerShape(5.dp)
                                        ) {
                                            Text(
                                                text = option.shortCode,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isActive) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = activeOption.shortCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = langMenuExpanded,
                        onDismissRequest = { onLangMenuExpandedChange(false) },
                        modifier = Modifier.testTag("roster_lang_dropdown")
                    ) {
                        availableLanguages.forEach { option ->
                            val isActive = activeCode.equals(option.code, ignoreCase = true)
                            DropdownMenuItem(
                                text = { Text("${option.shortCode} • ${option.displayName}") },
                                trailingIcon = if (isActive) {
                                    { Icon(Icons.Default.Check, contentDescription = null) }
                                } else null,
                                onClick = {
                                    onLangMenuExpandedChange(false)
                                    onSelectLanguageCode(option.code)
                                },
                                modifier = Modifier.testTag("roster_lang_menu_item_${option.code}")
                            )
                        }
                    }
                }
            },
            title = {
                Text(
                    text = stringResource(R.string.roster_brand_title),
                    style = BrandHeaderTextStyle,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("roster_brand_title")
                )
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = Color.Transparent
            )
        )
        ArtDecoChevronDivider(
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

@Composable
internal fun RosterBottomActionBar(
    fabMenuExpanded: Boolean,
    onFabMenuExpandedChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onNewHero: () -> Unit,
    onNewFolder: () -> Unit,
    onImportJson: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenConstructor: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        FloatingActionButton(
            onClick = onOpenSettings,
            shape = CutCornerShape(10.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                    CutCornerShape(10.dp)
                )
                .testTag("roster_settings_button")
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.settings_open_cd)
            )
        }

        Box {
            FloatingActionButton(
                onClick = { onFabMenuExpandedChange(true) },
                shape = CutCornerShape(10.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
                        CutCornerShape(10.dp)
                    )
                    .testTag("roster_actions_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.roster_fab_menu_cd)
                )
            }

            DropdownMenu(
                expanded = fabMenuExpanded,
                onDismissRequest = { onFabMenuExpandedChange(false) },
                modifier = Modifier.testTag("roster_actions_menu")
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.roster_new_hero)) },
                    leadingIcon = {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                    },
                    onClick = {
                        onFabMenuExpandedChange(false)
                        onNewHero()
                    },
                    modifier = Modifier.testTag("roster_menu_new_hero")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.folder_menu_create)) },
                    leadingIcon = {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                    },
                    onClick = {
                        onFabMenuExpandedChange(false)
                        onNewFolder()
                    },
                    modifier = Modifier.testTag("roster_menu_new_folder")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.roster_import)) },
                    leadingIcon = {
                        Icon(Icons.Default.FileOpen, contentDescription = null)
                    },
                    onClick = {
                        onFabMenuExpandedChange(false)
                        onImportJson()
                    },
                    modifier = Modifier.testTag("roster_menu_import")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.roster_menu_modules)) },
                    leadingIcon = {
                        Icon(Icons.Default.Extension, contentDescription = null)
                    },
                    onClick = {
                        onFabMenuExpandedChange(false)
                        onOpenModules()
                    },
                    modifier = Modifier.testTag("roster_menu_modules")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.roster_menu_constructor)) },
                    leadingIcon = {
                        Icon(Icons.Default.Build, contentDescription = null)
                    },
                    onClick = {
                        onFabMenuExpandedChange(false)
                        onOpenConstructor()
                    },
                    modifier = Modifier.testTag("roster_menu_constructor")
                )
            }
        }
    }
}

@Composable
internal fun RosterHeroGridCard(
    character: SwadeCharacter,
    folder: CharacterFolder?,
    onOpenSheet: () -> Unit,
    onShareJson: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveToFolder: () -> Unit,
    catalogState: SwadeCatalogState = SwadeCatalog.catalogState.value
) {
    CharacterRosterCard(
        character = character,
        onOpenSheet = onOpenSheet,
        onShareJson = onShareJson,
        onDuplicate = onDuplicate,
        onDelete = onDelete,
        folder = folder,
        onMoveToFolder = onMoveToFolder,
        catalogState = catalogState
    )
}
