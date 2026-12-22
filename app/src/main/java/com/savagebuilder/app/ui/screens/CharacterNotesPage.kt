package com.savagebuilder.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import com.savagebuilder.app.model.NoteBlock
import com.savagebuilder.app.model.NotesMarkdownCodec
import com.savagebuilder.app.ui.components.ArtDecoChevronDivider
import com.savagebuilder.app.ui.components.ArtDecoFramedCard
import com.savagebuilder.app.ui.components.NoteBlockView
import com.savagebuilder.app.ui.theme.stringResource

@Composable
fun CharacterNotesPage(
    notes: String,
    onNotesChange: (String) -> Unit,
    onOpenEditor: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val allBlocks = remember(notes) { NotesMarkdownCodec.parseBlocks(notes) }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("sheet_page_notes")
    ) {
        ArtDecoFramedCard(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.traits_notes_label),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.notes_page_tap_to_edit_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenEditor,
                        modifier = Modifier.testTag("notes_open_editor_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.notes_open_editor_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                ArtDecoChevronDivider()
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("notes_page_scroll")
                ) {
                    if (notes.isBlank()) {
                        item(key = "notes_empty_state") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillParentMaxSize()
                                    .clip(CutCornerShape(6.dp))
                                    .clickable(onClick = onOpenEditor)
                                    .padding(horizontal = 16.dp, vertical = 24.dp)
                                    .testTag("notes_page_body")
                            ) {
                                Text(
                                    text = stringResource(R.string.notes_empty_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("notes_empty_hint")
                                )
                            }
                        }
                    } else {
                        items(
                            items = allBlocks,
                            key = { block -> block.lineIndex }
                        ) { block ->
                            val isInteractiveCheckbox = block is NoteBlock.Checkbox
                            val itemModifier = if (isInteractiveCheckbox) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .clickable(onClick = onOpenEditor)
                            }
                            Box(modifier = itemModifier) {
                                NoteBlockView(
                                    block = block,
                                    onToggleCheckbox = { lineIndex ->
                                        onNotesChange(
                                            NotesMarkdownCodec.toggleCheckboxAtLine(notes, lineIndex)
                                        )
                                    },
                                    testTagPrefix = "notes_page"
                                )
                            }
                        }
                        item(key = "notes_tap_tail") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp)
                                    .clip(CutCornerShape(6.dp))
                                    .clickable(onClick = onOpenEditor)
                                    .testTag("notes_page_body")
                            )
                        }
                    }
                }
            }
        }
    }
}
