package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.savagebuilder.app.R
import com.savagebuilder.app.model.InlineNoteStyle
import com.savagebuilder.app.model.NoteBlock
import com.savagebuilder.app.model.NotesMarkdownCodec
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun PlayerNotesPreviewCard(
    notes: String,
    onNotesChange: (String) -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allBlocks = remember(notes) { NotesMarkdownCodec.parseBlocks(notes) }
    val previewMaxBlocks = 8
    val visibleBlocks = remember(allBlocks) { allBlocks.take(previewMaxBlocks) }
    val hasMoreBlocks = allBlocks.size > previewMaxBlocks

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(CutCornerShape(8.dp))
            .clickable(onClick = onOpenEditor)
            .testTag("notes_preview_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.traits_notes_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onOpenEditor,
                    modifier = Modifier.testTag("notes_open_editor_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = stringResource(R.string.notes_open_editor_cd),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (notes.isBlank()) {
                Text(
                    text = stringResource(R.string.notes_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .testTag("notes_empty_hint")
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    visibleBlocks.forEach { block ->
                        NoteBlockView(
                            block = block,
                            onToggleCheckbox = { lineIndex ->
                                onNotesChange(NotesMarkdownCodec.toggleCheckboxAtLine(notes, lineIndex))
                            },
                            testTagPrefix = "notes_preview"
                        )
                    }
                    if (hasMoreBlocks) {
                        Text(
                            text = stringResource(R.string.notes_preview_more_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerNotesEditorDialog(
    characterName: String,
    notes: String,
    onNotesChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var fieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = notes,
                selection = TextRange(notes.length)
            )
        )
    }

    // Keep editor synchronized when external updates happen (e.g., checkbox toggled from Preview tab).
    LaunchedEffect(notes) {
        if (notes != fieldValue.text) {
            val safeStart = fieldValue.selection.start.coerceIn(0, notes.length)
            val safeEnd = fieldValue.selection.end.coerceIn(0, notes.length)
            fieldValue = fieldValue.copy(text = notes, selection = TextRange(safeStart, safeEnd))
        }
    }

    fun applyValue(updated: TextFieldValue) {
        val textChanged = updated.text != fieldValue.text
        fieldValue = updated
        if (textChanged) {
            onNotesChange(updated.text)
        }
    }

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
                .testTag("notes_editor_dialog")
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
                                modifier = Modifier.testTag("notes_editor_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.common_close)
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.traits_notes_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (characterName.isNotBlank()) {
                                    Text(
                                        text = characterName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                    )

                    PrimaryTabRow(
                        selectedTabIndex = activeTab,
                        containerColor = Color.Transparent,
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                        )
                    ) {
                        Tab(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            text = { Text(stringResource(R.string.notes_tab_edit), maxLines = 1) },
                            modifier = Modifier.testTag("notes_tab_edit")
                        )
                        Tab(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            text = { Text(stringResource(R.string.notes_tab_preview), maxLines = 1) },
                            modifier = Modifier.testTag("notes_tab_preview")
                        )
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
                    if (activeTab == 0) {
                        val editScrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(bottomOverlayInsets.only(WindowInsetsSides.Bottom))
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(editScrollState)
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                if (fieldValue.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.notes_editor_placeholder),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                }
                                BasicTextField(
                                    value = fieldValue,
                                    onValueChange = { next -> applyValue(next) },
                                    textStyle = LocalTextStyle.current.copy(
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                                        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 240.dp)
                                        .testTag("notes_editor_input")
                                )
                            }

                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            )
                            NotesFormattingToolbar(
                                onBold = {
                                    applyValue(
                                        NotesMarkdownCodec.applyInlineFormat(
                                            fieldValue,
                                            InlineNoteStyle.BOLD
                                        )
                                    )
                                },
                                onItalic = {
                                    applyValue(
                                        NotesMarkdownCodec.applyInlineFormat(
                                            fieldValue,
                                            InlineNoteStyle.ITALIC
                                        )
                                    )
                                },
                                onUnderline = {
                                    applyValue(
                                        NotesMarkdownCodec.applyInlineFormat(
                                            fieldValue,
                                            InlineNoteStyle.UNDERLINE
                                        )
                                    )
                                },
                                onStrikethrough = {
                                    applyValue(
                                        NotesMarkdownCodec.applyInlineFormat(
                                            fieldValue,
                                            InlineNoteStyle.STRIKETHROUGH
                                        )
                                    )
                                },
                                onNumberedList = {
                                    applyValue(NotesMarkdownCodec.insertNumberedListLine(fieldValue))
                                },
                                onCheckboxList = {
                                    applyValue(NotesMarkdownCodec.insertCheckboxLine(fieldValue))
                                }
                            )
                        }
                    } else {
                        val previewBlocks = remember(fieldValue.text) {
                            NotesMarkdownCodec.parseBlocks(fieldValue.text)
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                                .align(Alignment.TopCenter)
                                .verticalScroll(rememberScrollState())
                                .windowInsetsPadding(
                                    WindowInsets.navigationBars
                                        .union(WindowInsets.displayCutout)
                                        .only(WindowInsetsSides.Bottom)
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("notes_editor_preview")
                        ) {
                            if (fieldValue.text.isBlank()) {
                                Text(
                                    text = stringResource(R.string.notes_empty_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                previewBlocks.forEach { block ->
                                    NoteBlockView(
                                        block = block,
                                        onToggleCheckbox = { lineIndex ->
                                            val toggled = NotesMarkdownCodec.toggleCheckboxAtLine(
                                                fieldValue.text,
                                                lineIndex
                                            )
                                            fieldValue = fieldValue.copy(
                                                text = toggled,
                                                selection = TextRange(
                                                    fieldValue.selection.start.coerceIn(0, toggled.length),
                                                    fieldValue.selection.end.coerceIn(0, toggled.length)
                                                )
                                            )
                                            onNotesChange(toggled)
                                        },
                                        testTagPrefix = "notes_editor_preview"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesFormattingToolbar(
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onStrikethrough: () -> Unit,
    onNumberedList: () -> Unit,
    onCheckboxList: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("notes_formatting_toolbar")
    ) {
        NotesFormatButton(
            icon = Icons.Default.FormatBold,
            contentDescription = stringResource(R.string.notes_fmt_bold),
            tag = "notes_fmt_bold_btn",
            onClick = onBold
        )
        NotesFormatButton(
            icon = Icons.Default.FormatItalic,
            contentDescription = stringResource(R.string.notes_fmt_italic),
            tag = "notes_fmt_italic_btn",
            onClick = onItalic
        )
        NotesFormatButton(
            icon = Icons.Default.FormatUnderlined,
            contentDescription = stringResource(R.string.notes_fmt_underline),
            tag = "notes_fmt_underline_btn",
            onClick = onUnderline
        )
        NotesFormatButton(
            icon = Icons.Default.FormatStrikethrough,
            contentDescription = stringResource(R.string.notes_fmt_strikethrough),
            tag = "notes_fmt_strike_btn",
            onClick = onStrikethrough
        )
        NotesFormatButton(
            icon = Icons.Default.FormatListNumbered,
            contentDescription = stringResource(R.string.notes_fmt_numbered_list),
            tag = "notes_fmt_numbered_btn",
            onClick = onNumberedList
        )
        NotesFormatButton(
            icon = Icons.Default.CheckBox,
            contentDescription = stringResource(R.string.notes_fmt_checkbox_list),
            tag = "notes_fmt_checkbox_btn",
            onClick = onCheckboxList
        )
    }
}

@Composable
private fun NotesFormatButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun NoteBlockView(
    block: NoteBlock,
    onToggleCheckbox: (Int) -> Unit,
    testTagPrefix: String
) {
    when (block) {
        is NoteBlock.Blank -> Spacer(modifier = Modifier.height(6.dp))
        is NoteBlock.Checkbox -> {
            val formatted = remember(block.rawText) {
                NotesMarkdownCodec.parseInlineSpans(block.rawText)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(4.dp))
                    .clickable { onToggleCheckbox(block.lineIndex) }
                    .testTag("${testTagPrefix}_checkbox_row_${block.lineIndex}")
            ) {
                Checkbox(
                    checked = block.checked,
                    onCheckedChange = { onToggleCheckbox(block.lineIndex) },
                    modifier = Modifier.testTag("${testTagPrefix}_checkbox_${block.lineIndex}")
                )
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (block.checked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
            }
        }
        is NoteBlock.Numbered -> {
            val formatted = remember(block.rawText) {
                NotesMarkdownCodec.parseInlineSpans(block.rawText)
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${block.number}.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is NoteBlock.Paragraph -> {
            val formatted = remember(block.rawText) {
                NotesMarkdownCodec.parseInlineSpans(block.rawText)
            }
            Text(
                text = formatted,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}
