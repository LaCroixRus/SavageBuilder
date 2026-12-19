package com.savagebuilder.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.R
import com.savagebuilder.app.model.CustomAbilityDraft
import com.savagebuilder.app.model.CustomRaceAbilitySpec
import com.savagebuilder.app.model.RaceAbilitySelection
import com.savagebuilder.app.model.RaceBudgetSummary
import com.savagebuilder.app.ui.theme.stringResource
import java.util.UUID

@Composable
fun CustomRacialAbilityDialog(
    editingSelection: RaceAbilitySelection?,
    onConfirm: (CustomRaceAbilitySpec) -> Unit,
    onDismiss: () -> Unit
) {
    val existingSpec = editingSelection?.customSpec
    val initialDraft = remember(editingSelection?.uid) {
        existingSpec?.let {
            CustomAbilityDraft(
                moduleId = null,
                name = it.name,
                description = it.description,
                polarity = it.polarity,
                costMagnitude = it.costMagnitude,
                maxRepeats = it.maxRepeats,
                effects = it.effects
            )
        }
    }
    CustomAbilityModuleEditorDialog(
        initialDraft = initialDraft,
        forceEditTitle = existingSpec != null,
        onConfirm = { draft ->
            val customId = existingSpec?.customId ?: "custom_ab_${UUID.randomUUID().toString().take(6)}"
            onConfirm(
                CustomRaceAbilitySpec(
                    customId = customId,
                    name = draft.name,
                    description = draft.description,
                    polarity = draft.polarity,
                    costMagnitude = draft.costMagnitude,
                    maxRepeats = draft.maxRepeats,
                    effects = draft.effects
                )
            )
        },
        onDismiss = onDismiss
    )
}

@Composable
fun RaceBalanceWarningDialog(
    budget: RaceBudgetSummary,
    onConfirmSaveAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("race_balance_warning_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(stringResource(R.string.race_ctor_imbalance_title)) },
        text = {
            Text(
                stringResource(
                    R.string.race_ctor_imbalance_body,
                    budget.netCost,
                    budget.startingBudget,
                    budget.positivePointsSpent,
                    budget.negativePointsGained
                )
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmSaveAnyway,
                modifier = Modifier.testTag("race_imbalance_save_anyway_btn")
            ) {
                Text(stringResource(R.string.race_ctor_imbalance_save_anyway))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.race_ctor_imbalance_go_back))
            }
        }
    )
}
