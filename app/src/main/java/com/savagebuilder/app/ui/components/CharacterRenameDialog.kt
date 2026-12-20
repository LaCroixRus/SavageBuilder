package com.savagebuilder.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun RenameCharacterDialog(
    currentName: String,
    currentConcept: String = "",
    currentBackground: String = "",
    onConfirm: (String) -> Unit = {},
    onConfirmIdentity: ((name: String, concept: String, background: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var nameInput by remember(currentName) { mutableStateOf(currentName.take(60)) }
    var conceptInput by remember(currentConcept) { mutableStateOf(currentConcept.take(80)) }
    var backgroundInput by remember(currentBackground) { mutableStateOf(currentBackground.take(1000)) }
    var attemptedEmptySubmit by remember { mutableStateOf(false) }
    val trimmedName = nameInput.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("rename_character_dialog"),
        title = {
            Text(text = stringResource(R.string.sheet_edit_identity_dialog_title))
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { raw ->
                        nameInput = raw.take(60)
                        if (raw.trim().isNotEmpty()) attemptedEmptySubmit = false
                    },
                    label = { Text(stringResource(R.string.sheet_rename_input_label)) },
                    placeholder = { Text(stringResource(R.string.builder_name_placeholder)) },
                    singleLine = true,
                    isError = attemptedEmptySubmit && trimmedName.isEmpty(),
                    supportingText = if (attemptedEmptySubmit && trimmedName.isEmpty()) {
                        {
                            Text(
                                text = stringResource(R.string.sheet_rename_empty_error),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        null
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_character_input")
                )

                OutlinedTextField(
                    value = conceptInput,
                    onValueChange = { raw -> conceptInput = raw.take(80) },
                    label = { Text(stringResource(R.string.builder_concept_label)) },
                    placeholder = { Text(stringResource(R.string.builder_concept_placeholder)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_character_concept_input")
                )

                OutlinedTextField(
                    value = backgroundInput,
                    onValueChange = { raw -> backgroundInput = raw.take(1000) },
                    label = { Text(stringResource(R.string.builder_background_label)) },
                    placeholder = { Text(stringResource(R.string.builder_background_placeholder)) },
                    minLines = 3,
                    maxLines = 7,
                    supportingText = {
                        Text(
                            text = "${backgroundInput.length} / 1000",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 104.dp)
                        .testTag("edit_character_background_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (trimmedName.isEmpty()) {
                        attemptedEmptySubmit = true
                    } else if (onConfirmIdentity != null) {
                        onConfirmIdentity(
                            trimmedName,
                            conceptInput.trim().take(80),
                            backgroundInput.trim().take(1000)
                        )
                    } else {
                        onConfirm(trimmedName)
                    }
                },
                enabled = trimmedName.isNotEmpty(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("rename_character_save_btn")
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("rename_character_cancel_btn")
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
