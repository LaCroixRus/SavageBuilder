package com.savagebuilder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var fieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = notes,
                selection = TextRange(notes.length)
            )
        )
    }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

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

    val headingColor = MaterialTheme.colorScheme.primary
    val markerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
    val checkboxColor = MaterialTheme.colorScheme.primary
    val checkedTaskColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val numberedPrefixColor = MaterialTheme.colorScheme.primary

    // Re-create transformation whenever selection, IME composition, or theme colors change
    // so BasicTextField always reveals/hides markers accurately as the cursor moves.
    val livePreviewTransformation = remember(
        fieldValue.selection,
        fieldValue.composition,
        headingColor,
        markerColor,
        checkboxColor,
        checkedTaskColor,
        numberedPrefixColor
    ) {
        MarkdownLivePreviewTransformation(
            selection = fieldValue.selection,
            composition = fieldValue.composition,
            headingColor = headingColor,
            markerColor = markerColor,
            checkboxColor = checkboxColor,
            checkedTaskColor = checkedTaskColor,
            numberedPrefixColor = numberedPrefixColor
        )
    }

    val latestValue by rememberUpdatedState(fieldValue)
    val latestTransformation by rememberUpdatedState(livePreviewTransformation)
    val latestLayout by rememberUpdatedState(textLayoutResult)
    val latestOnNotesChange by rememberUpdatedState(onNotesChange)
    val density = LocalDensity.current
    val hitPadPx = remember(density) { with(density) { 12.dp.toPx() } }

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
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                }

                val editScrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .align(Alignment.CenterHorizontally)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                        )
                        .windowInsetsPadding(bottomOverlayInsets.only(WindowInsetsSides.Bottom))
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(editScrollState)
                            .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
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
                            onValueChange = { next ->
                                applyValue(NotesMarkdownCodec.handleNewlineContinuation(fieldValue, next))
                            },
                            visualTransformation = livePreviewTransformation,
                            onTextLayout = { layout -> textLayoutResult = layout },
                            textStyle = LocalTextStyle.current.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 260.dp)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(
                                            requireUnconsumed = false,
                                            pass = PointerEventPass.Initial
                                        )
                                        val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
                                            ?: return@awaitEachGesture
                                        val moveDist = (up.position - down.position).getDistance()
                                        if (moveDist > viewConfiguration.touchSlop) return@awaitEachGesture

                                        val layout = latestLayout ?: return@awaitEachGesture
                                        val currentVal = latestValue
                                        val rawText = currentVal.text
                                        if (rawText.isEmpty()) return@awaitEachGesture

                                        val mapping = latestTransformation.buildOffsetMapping(rawText)
                                        val tappedLine = layout.getLineForVerticalPosition(up.position.y)
                                        val transOffset = layout.getOffsetForPosition(up.position)
                                        val origOffset = mapping.transformedToOriginal(transOffset)
                                        val lineIndex = NotesMarkdownCodec.lineIndexAtOffset(rawText, origOffset)
                                        val cbRange = NotesMarkdownCodec.findCheckboxPrefixRange(rawText, lineIndex)
                                            ?: return@awaitEachGesture

                                        val transStart = mapping.originalToTransformed(cbRange.first)
                                        val transEnd = mapping.originalToTransformed(
                                            (cbRange.last + 1).coerceAtMost(rawText.length)
                                        )
                                        if (tappedLine != layout.getLineForOffset(transStart)) {
                                            return@awaitEachGesture
                                        }
                                        val left = layout.getHorizontalPosition(transStart, usePrimaryDirection = true)
                                        val right = layout.getHorizontalPosition(transEnd, usePrimaryDirection = true)
                                        val hitMin = minOf(left, right) - hitPadPx
                                        val hitMax = maxOf(left, right) + hitPadPx
                                        if (up.position.x in hitMin..hitMax) {
                                            up.consume()
                                            val toggled = NotesMarkdownCodec.toggleCheckboxAtLine(rawText, lineIndex)
                                            if (toggled != rawText) {
                                                val safeStart = currentVal.selection.start.coerceIn(0, toggled.length)
                                                val safeEnd = currentVal.selection.end.coerceIn(0, toggled.length)
                                                fieldValue = currentVal.copy(
                                                    text = toggled,
                                                    selection = TextRange(safeStart, safeEnd)
                                                )
                                                latestOnNotesChange(toggled)
                                            }
                                        }
                                    }
                                }
                                .testTag("notes_editor_input")
                        )
                    }

                    VerticalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                    NotesFormattingToolbar(
                        onBold = {
                            applyValue(
                                NotesMarkdownCodec.applyInlineFormat(fieldValue, InlineNoteStyle.BOLD)
                            )
                        },
                        onItalic = {
                            applyValue(
                                NotesMarkdownCodec.applyInlineFormat(fieldValue, InlineNoteStyle.ITALIC)
                            )
                        },
                        onUnderline = {
                            applyValue(
                                NotesMarkdownCodec.applyInlineFormat(fieldValue, InlineNoteStyle.UNDERLINE)
                            )
                        },
                        onStrikethrough = {
                            applyValue(
                                NotesMarkdownCodec.applyInlineFormat(fieldValue, InlineNoteStyle.STRIKETHROUGH)
                            )
                        },
                        onHeading = { level ->
                            applyValue(NotesMarkdownCodec.toggleHeadingLevel(fieldValue, level))
                        },
                        onNumberedList = {
                            applyValue(NotesMarkdownCodec.insertNumberedListLine(fieldValue))
                        },
                        onAddCheckbox = {
                            applyValue(NotesMarkdownCodec.insertCheckboxLine(fieldValue))
                        }
                    )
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
    onHeading: (Int) -> Unit,
    onNumberedList: () -> Unit,
    onAddCheckbox: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier
            .width(52.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp)
            .testTag("notes_formatting_toolbar")
    ) {
        NotesFormatIconButton(
            icon = Icons.Default.FormatBold,
            contentDescription = stringResource(R.string.notes_fmt_bold),
            tag = "notes_fmt_bold_btn",
            onClick = onBold
        )
        NotesFormatIconButton(
            icon = Icons.Default.FormatItalic,
            contentDescription = stringResource(R.string.notes_fmt_italic),
            tag = "notes_fmt_italic_btn",
            onClick = onItalic
        )
        NotesFormatIconButton(
            icon = Icons.Default.FormatUnderlined,
            contentDescription = stringResource(R.string.notes_fmt_underline),
            tag = "notes_fmt_underline_btn",
            onClick = onUnderline
        )
        NotesFormatIconButton(
            icon = Icons.Default.FormatStrikethrough,
            contentDescription = stringResource(R.string.notes_fmt_strikethrough),
            tag = "notes_fmt_strike_btn",
            onClick = onStrikethrough
        )
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            modifier = Modifier
                .width(24.dp)
                .padding(vertical = 2.dp)
        )
        NotesFormatLabelButton(
            label = "H1",
            contentDescription = stringResource(R.string.notes_fmt_h1),
            tag = "notes_fmt_h1_btn",
            onClick = { onHeading(1) }
        )
        NotesFormatLabelButton(
            label = "H2",
            contentDescription = stringResource(R.string.notes_fmt_h2),
            tag = "notes_fmt_h2_btn",
            onClick = { onHeading(2) }
        )
        NotesFormatLabelButton(
            label = "H3",
            contentDescription = stringResource(R.string.notes_fmt_h3),
            tag = "notes_fmt_h3_btn",
            onClick = { onHeading(3) }
        )
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            modifier = Modifier
                .width(24.dp)
                .padding(vertical = 2.dp)
        )
        NotesFormatIconButton(
            icon = Icons.Default.FormatListNumbered,
            contentDescription = stringResource(R.string.notes_fmt_numbered_list),
            tag = "notes_fmt_numbered_btn",
            onClick = onNumberedList
        )
        NotesFormatIconButton(
            icon = Icons.Default.CheckBox,
            contentDescription = stringResource(R.string.notes_fmt_checkbox_list),
            tag = "notes_fmt_checkbox_btn",
            onClick = onAddCheckbox
        )
    }
}

@Composable
private fun NotesFormatIconButton(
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
private fun NotesFormatLabelButton(
    label: String,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .semantics { this.contentDescription = contentDescription }
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
internal fun NoteBlockView(
    block: NoteBlock,
    onToggleCheckbox: (Int) -> Unit,
    testTagPrefix: String
) {
    when (block) {
        is NoteBlock.Blank -> Spacer(modifier = Modifier.height(6.dp))
        is NoteBlock.Heading -> {
            val formatted = remember(block.rawText) {
                NotesMarkdownCodec.parseInlineSpans(block.rawText)
            }
            val (fontSize, color) = when (block.level) {
                1 -> 20.sp to MaterialTheme.colorScheme.primary
                2 -> 18.sp to MaterialTheme.colorScheme.primary
                else -> 16.sp to MaterialTheme.colorScheme.onSurface
            }
            Text(
                text = formatted,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold
                ),
                color = color,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 3.dp)
                    .testTag("${testTagPrefix}_heading_${block.level}_${block.lineIndex}")
            )
        }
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
