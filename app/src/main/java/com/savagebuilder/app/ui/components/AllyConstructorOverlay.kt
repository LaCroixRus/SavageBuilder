package com.savagebuilder.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.model.AllyTemplateType
import com.savagebuilder.app.model.EdgeCategory
import com.savagebuilder.app.model.SwadeAllyTemplates
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeDie
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllyConstructorOverlay(
    onCreate: (
        template: AllyTemplateType,
        isWildCard: Boolean,
        name: String,
        concept: String,
        selectedCombatEdgeIds: List<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val catalogState by SwadeCatalog.catalogState.collectAsStateWithLifecycle()

    var selectedTemplate by remember { mutableStateOf(AllyTemplateType.SOLDIER) }
    var isWildCard by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var concept by remember { mutableStateOf("") }
    var selectedCombatEdgeIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var edgeQuery by remember { mutableStateOf("") }
    var showAllCombatEdges by remember { mutableStateOf(false) }

    val templatePreviews = remember(catalogState.revision) {
        AllyTemplateType.entries.associateWith { type ->
            val char = SwadeAllyTemplates.buildBaseCharacter(type)
            char to SwadeCalculator.calculateDerivedStats(char, isWildCard = false)
        }
    }

    val vetBaseChar = remember(catalogState.revision) {
        SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.VETERAN_SOLDIER)
    }

    // Evaluate prerequisites once per catalog/role/language change instead of on every keystroke or toggle.
    val evaluatedCombatEdges = remember(catalogState.revision, isWildCard, lang) {
        catalogState.edges
            .asSequence()
            .filter { it.category == EdgeCategory.COMBAT && it.id != SwadeAllyTemplates.EDGE_SOLDIER_ID }
            .map { edge ->
                val (ok, reason) = SwadeCalculator.checkEdgePrerequisites(edge, vetBaseChar, lang, isWildCard)
                Triple(edge, ok, reason)
            }
            .sortedWith(compareByDescending<Triple<com.savagebuilder.app.model.SwadeEdgeDef, Boolean, String?>> { it.second }.thenBy { it.first.name(lang) })
            .toList()
    }

    val combatEdgeOptions = remember(evaluatedCombatEdges, edgeQuery, showAllCombatEdges, selectedCombatEdgeIds, lang) {
        val q = edgeQuery.trim()
        val selectedSet = selectedCombatEdgeIds.toSet()
        evaluatedCombatEdges.filter { (edge, ok, _) ->
            (showAllCombatEdges || ok || edge.id in selectedSet) &&
                (q.isBlank() || edge.name(lang).contains(q, ignoreCase = true))
        }
    }

    BackHandler(onBack = onDismiss)

    val bottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .union(WindowInsets.displayCutout)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .testTag("ally_constructor_overlay")
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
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
                                modifier = Modifier.testTag("ally_constructor_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.common_close)
                                )
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(R.string.ally_constructor_title),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    )
                }
            },
            bottomBar = {
                Surface(
                    tonalElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                bottomInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = {
                                val edgesToPass = if (selectedTemplate == AllyTemplateType.VETERAN_SOLDIER) {
                                    selectedCombatEdgeIds.take(2)
                                } else {
                                    emptyList()
                                }
                                onCreate(selectedTemplate, isWildCard, name, concept, edgesToPass)
                            },
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .height(48.dp)
                                .testTag("ally_constructor_create_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.ally_constructor_create_btn))
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            ) {
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(60) },
                            label = { Text(stringResource(R.string.ally_constructor_name_label)) },
                            placeholder = { Text(selectedTemplate.title(lang)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ally_constructor_name_input")
                        )
                        OutlinedTextField(
                            value = concept,
                            onValueChange = { concept = it.take(80) },
                            label = { Text(stringResource(R.string.ally_constructor_concept_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ally_constructor_concept_input")
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.ally_constructor_type_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = !isWildCard,
                                onClick = { isWildCard = false },
                                label = { Text(stringResource(R.string.ally_role_extra)) },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("ally_type_extra_chip")
                            )
                            FilterChip(
                                selected = isWildCard,
                                onClick = { isWildCard = true },
                                label = { Text(stringResource(R.string.ally_role_wild_card)) },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("ally_type_wildcard_chip")
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.ally_constructor_template_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                items(AllyTemplateType.entries, key = { it.id }, contentType = { "ally_template_chip" }) { tpl ->
                    val selected = selectedTemplate == tpl
                    val previewPair = templatePreviews[tpl]
                    Surface(
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = CutCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedTemplate = tpl
                                if (tpl != AllyTemplateType.VETERAN_SOLDIER) {
                                    selectedCombatEdgeIds = emptyList()
                                }
                            }
                            .testTag("ally_template_${tpl.id}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = tpl.title(lang),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (previewPair != null) {
                                val (c, d) = previewPair
                                Text(
                                    text = stringResource(
                                        R.string.ally_constructor_template_preview,
                                        SwadeDie.formatSides(c.agilityDie.toInt()),
                                        SwadeDie.formatSides(c.smartsDie.toInt()),
                                        SwadeDie.formatSides(c.spiritDie.toInt()),
                                        SwadeDie.formatSides(c.strengthDie.toInt()),
                                        SwadeDie.formatSides(c.vigorDie.toInt())
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(
                                        R.string.ally_constructor_template_derived,
                                        d.pace,
                                        d.parry,
                                        d.toughness
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (selectedTemplate == AllyTemplateType.VETERAN_SOLDIER) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        ArtDecoChevronDivider()
                        Spacer(modifier = Modifier.height(4.dp))
                        AllyCombatEdgePickerHeader(
                            selectedCount = selectedCombatEdgeIds.size,
                            showAllCombatEdges = showAllCombatEdges,
                            edgeQuery = edgeQuery,
                            onToggleShowAll = { showAllCombatEdges = it },
                            onQueryChange = { edgeQuery = it }
                        )
                    }

                    items(combatEdgeOptions, key = { "vet_edge_${it.first.id}" }, contentType = { "ally_vet_edge" }) { (edge, eligible, reason) ->
                        val isPicked = edge.id in selectedCombatEdgeIds
                        val canPick = isPicked || selectedCombatEdgeIds.size < 2
                        AllyCombatEdgeOptionCard(
                            edge = edge,
                            eligible = eligible,
                            reason = reason,
                            isPicked = isPicked,
                            canPick = canPick,
                            onToggle = {
                                selectedCombatEdgeIds = if (isPicked) {
                                    selectedCombatEdgeIds - edge.id
                                } else if (selectedCombatEdgeIds.size < 2) {
                                    selectedCombatEdgeIds + edge.id
                                } else {
                                    selectedCombatEdgeIds
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
