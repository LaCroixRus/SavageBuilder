package com.savagebuilder.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R

@Composable
fun RenameCharacterDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember(currentName) { mutableStateOf(currentName.take(60)) }
    var attemptedEmptySubmit by remember { mutableStateOf(false) }
    val trimmed = nameInput.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("rename_character_dialog"),
        title = {
            Text(text = stringResource(R.string.sheet_rename_dialog_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { raw ->
                        nameInput = raw.take(60)
                        if (raw.trim().isNotEmpty()) attemptedEmptySubmit = false
                    },
                    label = { Text(stringResource(R.string.sheet_rename_input_label)) },
                    placeholder = { Text(stringResource(R.string.builder_name_placeholder)) },
                    singleLine = true,
                    isError = attemptedEmptySubmit && trimmed.isEmpty(),
                    supportingText = if (attemptedEmptySubmit && trimmed.isEmpty()) {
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (trimmed.isEmpty()) {
                        attemptedEmptySubmit = true
                    } else {
                        onConfirm(trimmed)
                    }
                },
                enabled = trimmed.isNotEmpty(),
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
