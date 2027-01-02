package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun AllyDeleteConfirmDialog(
    allyName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ally_delete_dialog"),
        title = { Text(stringResource(R.string.ally_delete_title)) },
        text = { Text(stringResource(R.string.ally_delete_desc, allyName)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("ally_delete_confirm_btn")
            ) {
                Text(stringResource(R.string.ally_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllyIdentityDialog(
    ally: SwadeAlly,
    onSave: (name: String, concept: String, isWildCard: Boolean) -> Unit,
    onPickAncestry: () -> Unit,
    onSelectHeritage: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    val ancestry = remember(
        catalogState.revision,
        ally.character.ancestryId,
        ally.character.ancestrySnapshot?.contentHash,
        ally.character.useEmbeddedAncestrySnapshot
    ) {
        SwadeCatalog.resolveAncestry(ally.character)
    }
    val ancestryName = remember(ancestry, lang) { ancestry.name(lang) }
    var name by remember(ally.id) { mutableStateOf(ally.character.name) }
    var concept by remember(ally.id) { mutableStateOf(ally.character.concept) }
    var isWildCard by remember(ally.id) { mutableStateOf(ally.isWildCard) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ally_identity_dialog"),
        title = { Text(stringResource(R.string.ally_edit_identity_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.ally_constructor_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ally_identity_name_input")
                )
                OutlinedTextField(
                    value = concept,
                    onValueChange = { concept = it.take(80) },
                    label = { Text(stringResource(R.string.ally_constructor_concept_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ally_identity_concept_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = !isWildCard,
                        onClick = { isWildCard = false },
                        label = { Text(stringResource(R.string.ally_role_extra)) },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = isWildCard,
                        onClick = { isWildCard = true },
                        label = { Text(stringResource(R.string.ally_role_wild_card)) },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                    )
                }
                OutlinedButton(
                    onClick = onPickAncestry,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("${stringResource(R.string.ally_ancestry_label)}: $ancestryName")
                }
                if (ancestry.hasHeritageChoice) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.ally_heritage_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = ally.character.halfElfHeritage != "elven",
                                onClick = { onSelectHeritage("human") },
                                label = { Text(stringResource(R.string.ally_heritage_human)) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                            FilterChip(
                                selected = ally.character.halfElfHeritage == "elven",
                                onClick = { onSelectHeritage("elven") },
                                label = { Text(stringResource(R.string.ally_heritage_elven)) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), concept.trim(), isWildCard) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("ally_identity_save_btn")
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
fun AllyAncestryPickerDialog(
    currentAncestryId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ally_ancestry_picker_title)) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                items(catalogState.ancestries, key = { it.id }, contentType = { "ally_ancestry_card" }) { anc ->
                    val selected = anc.id == currentAncestryId
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(anc.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = anc.name(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        }
    )
}
