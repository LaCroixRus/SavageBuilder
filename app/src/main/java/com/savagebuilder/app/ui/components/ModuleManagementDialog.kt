package com.savagebuilder.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.CharacterFileActions
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.model.CustomAbilityDraft
import com.savagebuilder.app.model.CustomEdgeDraft
import com.savagebuilder.app.model.CustomHindranceDraft
import com.savagebuilder.app.model.CustomModuleFilterType
import com.savagebuilder.app.model.CustomModuleImportFormat
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.model.CustomModuleParsePreview
import com.savagebuilder.app.model.CustomModuleParser
import com.savagebuilder.app.model.CustomSkillDraft
import com.savagebuilder.app.model.CustomTraitModuleBuilder
import com.savagebuilder.app.model.LocalizationParser
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.stringResource
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleManagementDialog(
    onMessage: (String) -> Unit = {},
    onEditCustomRace: (moduleId: String) -> Unit = {},
    onEditCustomGear: (moduleId: String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val moduleRepo = remember(context) { CustomModuleRepository.getInstance(context) }
    val settingsRepo = remember(context) { AppSettingsRepository.getInstance(context) }
    val modules by moduleRepo.modules.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf(CustomModuleFilterType.ALL) }
    var filterMenuExpanded by remember { mutableStateOf(false) }

    val countsByType = remember(modules) {
        mapOf(
            CustomModuleFilterType.ALL to modules.size,
            CustomModuleFilterType.LOCALIZATION to modules.count { it.filterType == CustomModuleFilterType.LOCALIZATION },
            CustomModuleFilterType.RACES to modules.count { it.filterType == CustomModuleFilterType.RACES },
            CustomModuleFilterType.ABILITIES to modules.count { it.filterType == CustomModuleFilterType.ABILITIES },
            CustomModuleFilterType.EDGES to modules.count { it.filterType == CustomModuleFilterType.EDGES },
            CustomModuleFilterType.HINDRANCES to modules.count { it.filterType == CustomModuleFilterType.HINDRANCES },
            CustomModuleFilterType.SKILLS to modules.count { it.filterType == CustomModuleFilterType.SKILLS },
            CustomModuleFilterType.GEAR to modules.count { it.filterType == CustomModuleFilterType.GEAR },
            CustomModuleFilterType.PACKAGES to modules.count { it.filterType == CustomModuleFilterType.PACKAGES }
        )
    }
    val filteredModules = remember(modules, selectedFilter) {
        if (selectedFilter == CustomModuleFilterType.ALL) {
            modules
        } else {
            modules.filter { it.filterType == selectedFilter }
        }
    }

    var showGuideDialog by remember { mutableStateOf(false) }
    var pendingRawImport by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var pendingPreview by remember { mutableStateOf<CustomModuleParsePreview?>(null) }
    var pendingExportModule by remember { mutableStateOf<CustomModuleMetadata?>(null) }
    var moduleToEdit by remember { mutableStateOf<CustomModuleMetadata?>(null) }
    var editingAbilityDraft by remember { mutableStateOf<CustomAbilityDraft?>(null) }
    var editingEdgeDraft by remember { mutableStateOf<CustomEdgeDraft?>(null) }
    var editingHindranceDraft by remember { mutableStateOf<CustomHindranceDraft?>(null) }
    var editingSkillDraft by remember { mutableStateOf<CustomSkillDraft?>(null) }
    var moduleToDelete by remember { mutableStateOf<CustomModuleMetadata?>(null) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    val exportModuleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = pendingExportModule
        pendingExportModule = null
        if (uri != null && target != null) {
            scope.launch {
                val jsonText = moduleRepo.exportModuleJson(target.id)
                if (jsonText == null) {
                    inlineError = context.getString(R.string.roster_error_prepare_json)
                    return@launch
                }
                CharacterFileActions.writeJsonToUri(context, uri, jsonText)
                    .onSuccess {
                        onMessage(context.getString(R.string.modules_item_exported_msg, target.name))
                    }
                    .onFailure { err ->
                        inlineError = err.localizedMessage ?: context.getString(R.string.roster_error_save_json)
                    }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                CharacterFileActions.readJsonFromUri(context, uri)
                    .onSuccess { raw ->
                        val fileNameHint = uri.lastPathSegment
                        val refStrings = LocalizationParser.collectEnglishReferenceStrings(context)
                        val preview = CustomModuleParser.parsePreview(
                            rawSource = raw,
                            fileNameHint = fileNameHint,
                            lang = lang,
                            englishReferenceStrings = refStrings
                        )
                        val rejectDirectly = (preview.format == CustomModuleImportFormat.UNIFIED_PACKAGE ||
                            preview.format == CustomModuleImportFormat.LOCALIZATION_PACKAGE) &&
                            !preview.isValid
                        if (rejectDirectly) {
                            inlineError = preview.errorMessage
                        } else {
                            inlineError = null
                            pendingRawImport = raw to fileNameHint
                            pendingPreview = preview
                        }
                    }
                    .onFailure { err ->
                        inlineError = err.localizedMessage ?: context.getString(R.string.roster_error_read_file)
                    }
            }
        }
    }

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
                .widthIn(max = 620.dp)
                .heightIn(max = 720.dp)
                .testTag("module_management_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                ArtDecoSectionHeader(title = stringResource(R.string.modules_dialog_title))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            inlineError = null
                            importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("modules_import_button")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.modules_import_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = { showGuideDialog = true },
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("modules_guide_button")
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.modules_guide_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (!inlineError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = inlineError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (modules.isEmpty()) {
                    ModulesEmptyState()
                } else {
                    ExposedDropdownMenuBox(
                        expanded = filterMenuExpanded,
                        onExpandedChange = { filterMenuExpanded = !filterMenuExpanded },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("modules_type_filter_dropdown")
                    ) {
                        OutlinedTextField(
                            value = moduleFilterLabel(selectedFilter, countsByType[selectedFilter] ?: 0),
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text(stringResource(R.string.modules_filter_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = filterMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = filterMenuExpanded,
                            onDismissRequest = { filterMenuExpanded = false }
                        ) {
                            CustomModuleFilterType.entries.forEach { filterOption ->
                                val count = countsByType[filterOption] ?: 0
                                DropdownMenuItem(
                                    text = { Text(moduleFilterLabel(filterOption, count)) },
                                    onClick = {
                                        selectedFilter = filterOption
                                        filterMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("modules_filter_opt_${filterOption.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filteredModules.isEmpty()) {
                        ModulesFilterEmptyState()
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 420.dp)
                        ) {
                            items(filteredModules, key = { it.id }) { module ->
                                if (module.isLocalizationModule) {
                                    LocalizationModuleCard(
                                        module = module,
                                        onToggleEnabled = { enabled ->
                                            scope.launch {
                                                moduleRepo.setModuleEnabled(module.id, enabled)
                                                    .onSuccess {
                                                        if (settingsRepo.syncAvailableLanguageOrFallback() != null) {
                                                            onMessage(context.getString(R.string.modules_loc_reset_to_en_msg))
                                                        }
                                                    }
                                            }
                                        },
                                        onEdit = { moduleToEdit = module },
                                        onShareJson = {
                                            scope.launch {
                                                moduleRepo.prepareShareModuleJsonFile(context, module.id)
                                                    .onSuccess { file ->
                                                        CharacterFileActions.launchShareModuleJsonIntent(
                                                            context = context,
                                                            file = file,
                                                            moduleName = module.name
                                                        ).onFailure { err ->
                                                            inlineError = err.localizedMessage
                                                                ?: context.getString(R.string.roster_error_share_menu)
                                                        }
                                                    }
                                                    .onFailure { err ->
                                                        inlineError = err.localizedMessage
                                                            ?: context.getString(R.string.roster_error_prepare_json)
                                                    }
                                            }
                                        },
                                        onExportJson = {
                                            pendingExportModule = module
                                            val codeSlug = module.languageCode.ifBlank { "loc" }
                                            exportModuleLauncher.launch("localization_$codeSlug.json")
                                        },
                                        onDelete = { moduleToDelete = module }
                                    )
                                } else if (module.isStandaloneConstructedModule) {
                                    ConstructedItemModuleCard(
                                        module = module,
                                        onToggleEnabled = { enabled ->
                                            scope.launch {
                                                moduleRepo.setModuleEnabled(module.id, enabled)
                                            }
                                        },
                                        onEdit = {
                                            when (module.origin) {
                                                CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR -> {
                                                    onDismiss()
                                                    onEditCustomRace(module.id)
                                                }
                                                CustomModuleMetadata.MODULE_ORIGIN_ABILITY_CONSTRUCTOR -> {
                                                    scope.launch {
                                                        val pkg = moduleRepo.loadPackageForModule(module.id)
                                                        val draft = pkg?.let(CustomTraitModuleBuilder::extractAbilityDraft)
                                                        if (draft != null) editingAbilityDraft = draft
                                                    }
                                                }
                                                CustomModuleMetadata.MODULE_ORIGIN_EDGE_CONSTRUCTOR -> {
                                                    scope.launch {
                                                        val pkg = moduleRepo.loadPackageForModule(module.id)
                                                        val draft = pkg?.let(CustomTraitModuleBuilder::extractEdgeDraft)
                                                        if (draft != null) editingEdgeDraft = draft
                                                    }
                                                }
                                                CustomModuleMetadata.MODULE_ORIGIN_HINDRANCE_CONSTRUCTOR -> {
                                                    scope.launch {
                                                        val pkg = moduleRepo.loadPackageForModule(module.id)
                                                        val draft = pkg?.let(CustomTraitModuleBuilder::extractHindranceDraft)
                                                        if (draft != null) editingHindranceDraft = draft
                                                    }
                                                }
                                                CustomModuleMetadata.MODULE_ORIGIN_SKILL_CONSTRUCTOR -> {
                                                    scope.launch {
                                                        val pkg = moduleRepo.loadPackageForModule(module.id)
                                                        val draft = pkg?.let(CustomTraitModuleBuilder::extractSkillDraft)
                                                        if (draft != null) editingSkillDraft = draft
                                                    }
                                                }
                                                CustomModuleMetadata.MODULE_ORIGIN_GEAR_CONSTRUCTOR -> {
                                                    onDismiss()
                                                    onEditCustomGear(module.id)
                                                }
                                            }
                                        },
                                        onShareJson = {
                                            scope.launch {
                                                moduleRepo.prepareShareModuleJsonFile(context, module.id)
                                                    .onSuccess { file ->
                                                        CharacterFileActions.launchShareModuleJsonIntent(
                                                            context = context,
                                                            file = file,
                                                            moduleName = module.name
                                                        ).onFailure { err ->
                                                            inlineError = err.localizedMessage
                                                                ?: context.getString(R.string.roster_error_share_menu)
                                                        }
                                                    }
                                                    .onFailure { err ->
                                                        inlineError = err.localizedMessage
                                                            ?: context.getString(R.string.roster_error_prepare_json)
                                                    }
                                            }
                                        },
                                        onExportJson = {
                                            pendingExportModule = module
                                            val safeName = module.name.trim()
                                                .lowercase()
                                                .replace(Regex("[^a-zа-яё0-9_-]+"), "_")
                                                .trim('_')
                                                .ifBlank { "custom_module" }
                                            exportModuleLauncher.launch("$safeName.json")
                                        },
                                        onDelete = { moduleToDelete = module }
                                    )
                                } else {
                                    InstalledModuleCard(
                                        module = module,
                                        onToggleEnabled = { enabled ->
                                            scope.launch {
                                                moduleRepo.setModuleEnabled(module.id, enabled)
                                            }
                                        },
                                        onEdit = { moduleToEdit = module },
                                        onDelete = { moduleToDelete = module }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("modules_close_button")
                    ) {
                        Text(stringResource(R.string.common_done))
                    }
                }
            }
        }
    }

    ModuleOverlayDialogs(
        lang = lang,
        context = context,
        scope = scope,
        moduleRepo = moduleRepo,
        settingsRepo = settingsRepo,
        showGuideDialog = showGuideDialog,
        onDismissGuide = { showGuideDialog = false },
        pendingRawImport = pendingRawImport,
        pendingPreview = pendingPreview,
        onUpdatePreview = { pendingPreview = it },
        onClearPendingImport = {
            pendingRawImport = null
            pendingPreview = null
        },
        moduleToEdit = moduleToEdit,
        onClearModuleToEdit = { moduleToEdit = null },
        editingAbilityDraft = editingAbilityDraft,
        onClearAbilityDraft = { editingAbilityDraft = null },
        editingEdgeDraft = editingEdgeDraft,
        onClearEdgeDraft = { editingEdgeDraft = null },
        editingHindranceDraft = editingHindranceDraft,
        onClearHindranceDraft = { editingHindranceDraft = null },
        editingSkillDraft = editingSkillDraft,
        onClearSkillDraft = { editingSkillDraft = null },
        moduleToDelete = moduleToDelete,
        onClearModuleToDelete = { moduleToDelete = null },
        onMessage = onMessage,
        onInlineError = { inlineError = it }
    )
}
