package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomHindranceDraft
import com.savagebuilder.app.model.StatEffect
import com.savagebuilder.app.ui.theme.stringResource

private enum class HindranceSeverityChoice {
    MINOR_ONLY,
    MAJOR_ONLY,
    BOTH
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomHindranceEditorDialog(
    initialDraft: CustomHindranceDraft? = null,
    onConfirm: (CustomHindranceDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val isEditing = initialDraft?.moduleId != null

    var name by remember(initialDraft?.moduleId) { mutableStateOf(initialDraft?.name.orEmpty()) }
    var severityChoice by remember(initialDraft?.moduleId) {
        mutableStateOf(
            when {
                initialDraft == null -> HindranceSeverityChoice.MINOR_ONLY
                initialDraft.includeMinor && initialDraft.includeMajor -> HindranceSeverityChoice.BOTH
                initialDraft.includeMajor -> HindranceSeverityChoice.MAJOR_ONLY
                else -> HindranceSeverityChoice.MINOR_ONLY
            }
        )
    }
    var primaryDescription by remember(initialDraft?.moduleId) {
        mutableStateOf(
            initialDraft?.minorDescription?.ifBlank { initialDraft.majorDescription }.orEmpty()
        )
    }
    var majorDescription by remember(initialDraft?.moduleId) {
        mutableStateOf(initialDraft?.majorDescription.orEmpty())
    }
    val minorEffects = remember(initialDraft?.moduleId) {
        mutableStateListOf<StatEffect>().apply {
            initialDraft?.minorEffects?.let { addAll(it) }
        }
    }
    val majorEffects = remember(initialDraft?.moduleId) {
        mutableStateListOf<StatEffect>().apply {
            initialDraft?.majorEffects?.let { addAll(it) }
        }
    }

    val canSave = name.trim().isNotBlank() && (
        primaryDescription.trim().isNotBlank() ||
            (severityChoice == HindranceSeverityChoice.BOTH && majorDescription.trim().isNotBlank())
        )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CutCornerShape(14.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .heightIn(max = 720.dp)
                .testTag("custom_hindrance_editor_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                ThirdPartyBadgePreviewRow(
                    title = stringResource(
                        if (isEditing) R.string.custom_hindrance_dialog_edit_title
                        else R.string.custom_hindrance_dialog_create_title
                    )
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text(stringResource(R.string.custom_hindrance_name_label)) },
                        placeholder = { Text(stringResource(R.string.custom_hindrance_name_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_hindrance_name_input")
                    )

                    Text(
                        text = stringResource(R.string.custom_hindrance_severity_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = severityChoice == HindranceSeverityChoice.MINOR_ONLY,
                            onClick = { severityChoice = HindranceSeverityChoice.MINOR_ONLY },
                            label = { Text(stringResource(R.string.custom_hindrance_sev_minor)) },
                            modifier = Modifier.testTag("custom_hindrance_sev_minor")
                        )
                        FilterChip(
                            selected = severityChoice == HindranceSeverityChoice.MAJOR_ONLY,
                            onClick = { severityChoice = HindranceSeverityChoice.MAJOR_ONLY },
                            label = { Text(stringResource(R.string.custom_hindrance_sev_major)) },
                            modifier = Modifier.testTag("custom_hindrance_sev_major")
                        )
                        FilterChip(
                            selected = severityChoice == HindranceSeverityChoice.BOTH,
                            onClick = { severityChoice = HindranceSeverityChoice.BOTH },
                            label = { Text(stringResource(R.string.custom_hindrance_sev_both)) },
                            modifier = Modifier.testTag("custom_hindrance_sev_both")
                        )
                    }

                    when (severityChoice) {
                        HindranceSeverityChoice.BOTH -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = CutCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = primaryDescription,
                                        onValueChange = { primaryDescription = it.take(400) },
                                        label = { Text(stringResource(R.string.custom_hindrance_desc_minor_label)) },
                                        placeholder = { Text(stringResource(R.string.custom_hindrance_desc_hint)) },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("custom_hindrance_desc_minor_input")
                                    )
                                    StatEffectsEditorSection(
                                        effects = minorEffects,
                                        defaultDelta = -1,
                                        tagPrefix = "custom_hindrance_minor",
                                        labelText = stringResource(R.string.custom_hindrance_effects_minor_label),
                                        showTopDivider = false
                                    )
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = CutCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = majorDescription,
                                        onValueChange = { majorDescription = it.take(400) },
                                        label = { Text(stringResource(R.string.custom_hindrance_desc_major_label)) },
                                        placeholder = { Text(stringResource(R.string.custom_hindrance_desc_hint)) },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("custom_hindrance_desc_major_input")
                                    )
                                    StatEffectsEditorSection(
                                        effects = majorEffects,
                                        defaultDelta = -1,
                                        tagPrefix = "custom_hindrance_major",
                                        labelText = stringResource(R.string.custom_hindrance_effects_major_label),
                                        showTopDivider = false
                                    )
                                }
                            }
                        }

                        HindranceSeverityChoice.MINOR_ONLY -> {
                            OutlinedTextField(
                                value = primaryDescription,
                                onValueChange = { primaryDescription = it.take(500) },
                                label = { Text(stringResource(R.string.custom_hindrance_desc_label)) },
                                placeholder = { Text(stringResource(R.string.custom_hindrance_desc_hint)) },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_hindrance_desc_input")
                            )
                            StatEffectsEditorSection(
                                effects = minorEffects,
                                defaultDelta = -1,
                                tagPrefix = "custom_hindrance_minor"
                            )
                        }

                        HindranceSeverityChoice.MAJOR_ONLY -> {
                            OutlinedTextField(
                                value = primaryDescription,
                                onValueChange = { primaryDescription = it.take(500) },
                                label = { Text(stringResource(R.string.custom_hindrance_desc_label)) },
                                placeholder = { Text(stringResource(R.string.custom_hindrance_desc_hint)) },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_hindrance_desc_input")
                            )
                            StatEffectsEditorSection(
                                effects = majorEffects,
                                defaultDelta = -1,
                                tagPrefix = "custom_hindrance_major"
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_hindrance_cancel_btn")
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val includeMinor = severityChoice != HindranceSeverityChoice.MAJOR_ONLY
                            val includeMajor = severityChoice != HindranceSeverityChoice.MINOR_ONLY
                            val minorText = if (includeMinor) primaryDescription.trim() else ""
                            val majorText = when (severityChoice) {
                                HindranceSeverityChoice.MINOR_ONLY -> ""
                                HindranceSeverityChoice.MAJOR_ONLY -> primaryDescription.trim()
                                HindranceSeverityChoice.BOTH -> majorDescription.trim().ifBlank { primaryDescription.trim() }
                            }
                            onConfirm(
                                CustomHindranceDraft(
                                    moduleId = initialDraft?.moduleId,
                                    name = name.trim(),
                                    includeMinor = includeMinor,
                                    includeMajor = includeMajor,
                                    minorDescription = minorText,
                                    majorDescription = majorText,
                                    minorEffects = if (includeMinor) minorEffects.toList() else emptyList(),
                                    majorEffects = if (includeMajor) majorEffects.toList() else emptyList()
                                )
                            )
                        },
                        enabled = canSave,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_hindrance_save_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }
}
