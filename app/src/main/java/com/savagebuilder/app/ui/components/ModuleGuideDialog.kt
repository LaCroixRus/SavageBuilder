package com.savagebuilder.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.savagebuilder.app.R
import com.savagebuilder.app.data.CharacterFileActions
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.model.CustomModuleParser
import com.savagebuilder.app.model.CustomModuleTemplates
import com.savagebuilder.app.model.LocalizationParser
import com.savagebuilder.app.ui.theme.LocalAppLanguage
import com.savagebuilder.app.ui.theme.LocalAppLanguageCode
import com.savagebuilder.app.ui.theme.LocalLocalizationRevision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ModuleGuideDialog(
    onMessage: (String) -> Unit = {},
    onSampleInstalled: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val langCode = LocalAppLanguageCode.current
    val locRev = LocalLocalizationRevision.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val moduleRepo = remember(context) { CustomModuleRepository.getInstance(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val exportSampleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val sample = CustomModuleTemplates.sampleModuleJsonc()
                CharacterFileActions.writeJsonToUri(context, uri, sample)
                    .onSuccess {
                        val msg = context.getString(R.string.modules_sample_saved)
                        statusNotice = msg
                        onMessage(msg)
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: context.getString(R.string.roster_error_save_json)
                        statusNotice = msg
                        onMessage(msg)
                    }
            }
        }
    }

    val exportEnTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val templateJson = withContext(Dispatchers.IO) {
                    LocalizationParser.exportEnglishTemplateJson(context)
                }
                CharacterFileActions.writeJsonToUri(context, uri, templateJson)
                    .onSuccess {
                        val msg = context.getString(R.string.modules_loc_template_saved)
                        statusNotice = msg
                        onMessage(msg)
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: context.getString(R.string.roster_error_save_json)
                        statusNotice = msg
                        onMessage(msg)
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
                .testTag("module_guide_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                ArtDecoSectionHeader(title = stringResource(R.string.modules_guide_title))
                Spacer(modifier = Modifier.height(10.dp))

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                text = stringResource(R.string.modules_guide_tab_user),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("module_guide_tab_user")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = stringResource(R.string.modules_guide_tab_ai),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("module_guide_tab_ai")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Text(
                                text = stringResource(R.string.modules_guide_tab_loc),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = { Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("module_guide_tab_localization")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (statusNotice != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = statusNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                val contentText = remember(selectedTab, lang, langCode, locRev) {
                    when (selectedTab) {
                        0 -> CustomModuleTemplates.userGuideText(lang)
                        1 -> CustomModuleTemplates.aiPromptAndSchema(lang)
                        else -> LocalizationParser.localizationGuideText(lang)
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 200.dp, max = 420.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = contentText,
                            style = if (selectedTab == 1) {
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 17.sp
                                )
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (selectedTab == 1) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(CustomModuleTemplates.aiPromptAndSchema(lang)))
                            val msg = context.getString(R.string.modules_prompt_copied)
                            statusNotice = msg
                            onMessage(msg)
                        },
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("module_copy_ai_prompt_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.modules_copy_prompt_btn))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (selectedTab == 2) {
                    Button(
                        onClick = {
                            exportEnTemplateLauncher.launch("savage_builder_en_template.json")
                        },
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("module_export_loc_template_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.modules_export_loc_template_btn))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(LocalizationParser.localizationAiPrompt(lang)))
                            val msg = context.getString(R.string.modules_loc_prompt_copied)
                            statusNotice = msg
                            onMessage(msg)
                        },
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("module_copy_loc_prompt_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.modules_copy_loc_prompt_btn))
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportSampleLauncher.launch("test_world_sample_module.jsonc")
                            },
                            shape = CutCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("module_export_sample_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.modules_export_sample_btn),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val preview = CustomModuleParser.parsePreview(
                                        rawSource = CustomModuleTemplates.sampleModuleJsonc(),
                                        fileNameHint = "test_world_sample_module.jsonc",
                                        lang = lang
                                    )
                                    val pkg = preview.pkg
                                    if (pkg != null) {
                                        moduleRepo.importModule(
                                            parsedPackage = pkg,
                                            name = preview.suggestedName,
                                            badgeText = preview.suggestedBadgeText,
                                            badgeColorHex = preview.suggestedBadgeColorHex
                                        ).onSuccess { meta ->
                                            val msg = context.getString(R.string.modules_imported_msg, meta.name)
                                            statusNotice = msg
                                            onMessage(msg)
                                            onSampleInstalled()
                                        }
                                    }
                                }
                            },
                            shape = CutCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("module_install_sample_button")
                        ) {
                            Text(
                                text = stringResource(R.string.modules_install_sample_btn),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("module_guide_close_button")
                    ) {
                        Text(stringResource(R.string.common_close))
                    }
                }
            }
        }
    }
}
