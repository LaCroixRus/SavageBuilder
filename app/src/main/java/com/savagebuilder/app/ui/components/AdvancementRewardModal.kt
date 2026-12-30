package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AdvanceRewardAction
import com.savagebuilder.app.model.AdvanceSlotStatus
import com.savagebuilder.app.model.EdgeRequirement
import com.savagebuilder.app.model.SwadeAdvancementEngine
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeEdgeDef
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancementRewardModal(
    character: SwadeCharacter,
    targetStepIndex: Int,
    onDefer: () -> Unit,
    onCancelDeferred: () -> Unit,
    onConfirmReward: (AdvanceRewardAction) -> Unit,
    onDismiss: () -> Unit,
    isWildCard: Boolean = true
) {
    val lang = LocalAppLanguage.current
    val evalChar = remember(character, targetStepIndex) {
        SwadeAdvancementEngine.characterForStepSelection(character, targetStepIndex)
    }
    val evalRank = remember(evalChar.rank) { SwadeRank.fromId(evalChar.rank) }
    val isNewStep = remember(character.advanceHistory, targetStepIndex) {
        character.advanceHistory.none { it.stepIndex == targetStepIndex }
    }
    val isRightmostDeferred = remember(character.advanceHistory, targetStepIndex) {
        character.advanceHistory.lastOrNull()?.let {
            it.stepIndex == targetStepIndex && it.status == AdvanceSlotStatus.DEFERRED
        } == true
    }

    var selectedTab by remember(targetStepIndex) { mutableIntStateOf(0) }
    var selectedEdgeId by remember(targetStepIndex) { mutableStateOf<String?>(null) }
    var selectedHighSkillId by remember(targetStepIndex) { mutableStateOf<String?>(null) }
    var selectedLowSkillIds by remember(targetStepIndex) { mutableStateOf<List<String>>(emptyList()) }
    var selectedAttr by remember(targetStepIndex) { mutableStateOf<SwadeAttribute?>(null) }
    var selectedHindranceAction by remember(targetStepIndex) { mutableStateOf<AdvanceRewardAction?>(null) }

    val pendingAction: AdvanceRewardAction? = when (selectedTab) {
        0 -> selectedEdgeId?.let { AdvanceRewardAction.TakeEdge(it) }
        1 -> selectedHighSkillId?.let { AdvanceRewardAction.RaiseHighSkill(it) }
        2 -> if (selectedLowSkillIds.size == 2) {
            AdvanceRewardAction.RaiseTwoLowSkills(selectedLowSkillIds[0], selectedLowSkillIds[1])
        } else null
        3 -> selectedAttr?.let { AdvanceRewardAction.RaiseAttribute(it) }
        4 -> selectedHindranceAction
        else -> null
    }

    val tabTitles = listOf(
        stringResource(R.string.adv_tab_edge),
        stringResource(R.string.adv_tab_high_skill),
        stringResource(R.string.adv_tab_two_low_skills),
        stringResource(R.string.adv_tab_attribute),
        stringResource(R.string.adv_tab_hindrance)
    )

    val bottomOverlayInsets = WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .union(WindowInsets.displayCutout)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("advancement_reward_modal")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .artDecoSunburst(
                            lineColor = MaterialTheme.colorScheme.primary,
                            originXFraction = 0.5f,
                            originYFraction = 0.0f,
                            rayAlpha = 0.11f,
                            archAlpha = 0.13f,
                            rayCount = 12
                        )
                ) {
                    TopAppBar(
                        windowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("adv_modal_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.common_close)
                                )
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(
                                    R.string.adv_modal_title,
                                    targetStepIndex,
                                    evalRank.title(lang)
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            if (isNewStep) {
                                TextButton(
                                    onClick = onDefer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("adv_modal_defer_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.adv_modal_defer),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else if (isRightmostDeferred) {
                                TextButton(
                                    onClick = onCancelDeferred,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("adv_modal_cancel_step_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.adv_modal_cancel_step),
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                    )

                    PrimaryScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.Transparent,
                        edgePadding = 12.dp,
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                        )
                    ) {
                        tabTitles.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = {
                                    Text(
                                        text = title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("adv_tab_$index")
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        when (selectedTab) {
                            0 -> EdgeRewardTab(
                                evalChar = evalChar,
                                targetStepIndex = targetStepIndex,
                                selectedEdgeId = selectedEdgeId,
                                onSelectEdge = { selectedEdgeId = it },
                                isWildCard = isWildCard
                            )
                            1 -> HighSkillRewardTab(
                                evalChar = evalChar,
                                selectedSkillId = selectedHighSkillId,
                                onSelectSkill = { selectedHighSkillId = it }
                            )
                            2 -> TwoLowSkillsRewardTab(
                                evalChar = evalChar,
                                selectedSkillIds = selectedLowSkillIds,
                                onToggleSkill = { skillId ->
                                    selectedLowSkillIds = when {
                                        skillId in selectedLowSkillIds -> selectedLowSkillIds - skillId
                                        selectedLowSkillIds.size < 2 -> selectedLowSkillIds + skillId
                                        else -> listOf(selectedLowSkillIds.last(), skillId)
                                    }
                                }
                            )
                            3 -> AttributeRewardTab(
                                evalChar = evalChar,
                                targetStepIndex = targetStepIndex,
                                selectedAttr = selectedAttr,
                                onSelectAttr = { selectedAttr = it }
                            )
                            else -> HindranceRewardTab(
                                character = character,
                                evalChar = evalChar,
                                targetStepIndex = targetStepIndex,
                                isNewStep = isNewStep,
                                selectedAction = selectedHindranceAction,
                                onSelectAction = { selectedHindranceAction = it }
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = pendingAction != null,
                        enter = fadeIn(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) + scaleIn(
                            initialScale = 0.8f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ),
                        exit = fadeOut(
                            animationSpec = spring(stiffness = Spring.StiffnessMedium)
                        ) + scaleOut(
                            targetScale = 0.8f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium)
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .windowInsetsPadding(
                                bottomOverlayInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.End)
                            )
                            .padding(end = 20.dp, bottom = 36.dp)
                    ) {
                        FloatingActionButton(
                            onClick = { pendingAction?.let(onConfirmReward) },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(
                                defaultElevation = 6.dp,
                                pressedElevation = 10.dp
                            ),
                            modifier = Modifier
                                .size(56.dp)
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .testTag("adv_modal_confirm_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.adv_modal_confirm),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SelectableOptionCard(
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        enabled -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, borderColor),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                content()
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = stringResource(R.string.builder_selected_cd),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun LockReasonRow(reason: String) {
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = reason,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
internal fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.common_clear_search)
                    )
                }
            }
        } else null,
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

internal fun edgeMinRank(edge: SwadeEdgeDef): SwadeRank =
    edge.requirements.filterIsInstance<EdgeRequirement.RankReq>().firstOrNull()?.minRank
        ?: SwadeRank.NOVICE
