package com.savagebuilder.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.savagebuilder.app.ui.theme.stringResource
import androidx.compose.ui.unit.dp
import com.savagebuilder.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max

@Composable
fun CharacterPortraitSlot(
    portraitPath: String?,
    croppedBase64: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, portraitPath, croppedBase64) {
        value = withContext(Dispatchers.IO) {
            PortraitImageProcessor.decodeFileBitmap(portraitPath, maxDimension = 256)
                ?: PortraitImageProcessor.decodeBase64Bitmap(croppedBase64, maxDimension = 256)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = ArtDecoOctagonShape,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
        modifier = modifier
            .size(68.dp)
            .clip(ArtDecoOctagonShape)
            .clickable(onClick = onClick)
            .testTag("character_portrait_slot")
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.portrait_slot_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AddAPhoto,
                    contentDescription = stringResource(R.string.portrait_upload_cd),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.portrait_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CharacterPortraitThumbnail(
    portraitPath: String?,
    croppedBase64: String? = null,
    characterId: String = "",
    modifier: Modifier = Modifier
) {
    val hasPortrait = !portraitPath.isNullOrBlank() || !croppedBase64.isNullOrBlank()
    if (!hasPortrait) return

    val bitmap by produceState<Bitmap?>(initialValue = null, portraitPath, croppedBase64) {
        value = withContext(Dispatchers.IO) {
            PortraitImageProcessor.decodeFileBitmap(portraitPath, maxDimension = 160)
                ?: PortraitImageProcessor.decodeBase64Bitmap(croppedBase64, maxDimension = 160)
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = ArtDecoOctagonShape,
            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
            modifier = modifier
                .size(52.dp)
                .clip(ArtDecoOctagonShape)
                .testTag("roster_portrait_$characterId")
        ) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.portrait_slot_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun PortraitPreviewDialog(
    characterName: String,
    fullPath: String?,
    croppedPath: String?,
    fullBase64: String? = null,
    croppedBase64: String? = null,
    onUploadNew: () -> Unit,
    onUploadFromFiles: (() -> Unit)? = null,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        fullPath,
        croppedPath,
        fullBase64,
        croppedBase64
    ) {
        value = withContext(Dispatchers.IO) {
            PortraitImageProcessor.decodeFileBitmap(fullPath, maxDimension = 1280)
                ?: PortraitImageProcessor.decodeFileBitmap(croppedPath, maxDimension = 1280)
                ?: PortraitImageProcessor.decodeBase64Bitmap(fullBase64 ?: croppedBase64, maxDimension = 1280)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(characterName.ifBlank { stringResource(R.string.portrait_default_title) }) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                val currentBitmap = bitmap
                if (currentBitmap != null) {
                    Image(
                        bitmap = currentBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.portrait_full_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .clip(CutCornerShape(10.dp))
                            .border(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                CutCornerShape(10.dp)
                            )
                    )
                }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val useStacked = maxWidth < 290.dp
                    val replaceButton: @Composable (Modifier) -> Unit = { btnMod ->
                        Button(
                            onClick = onUploadNew,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = btnMod
                                .height(48.dp)
                                .testTag("portrait_upload_new_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.portrait_replace), maxLines = 1)
                        }
                    }
                    val removeButton: @Composable (Modifier) -> Unit = { btnMod ->
                        OutlinedButton(
                            onClick = onRemove,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = btnMod
                                .height(48.dp)
                                .testTag("portrait_remove_btn")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.portrait_remove), maxLines = 1)
                        }
                    }
                    if (useStacked) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            replaceButton(Modifier.fillMaxWidth())
                            removeButton(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            replaceButton(Modifier.weight(1f))
                            removeButton(Modifier.weight(1f))
                        }
                    }
                }
                if (onUploadFromFiles != null) {
                    OutlinedButton(
                        onClick = onUploadFromFiles,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("portrait_upload_file_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.portrait_choose_file), maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        }
    )
}

@Composable
fun PortraitCropDialog(
    sourceBitmap: Bitmap,
    onConfirmCrop: (croppedBytes: ByteArray, fullBytes: ByteArray) -> Unit,
    onCancel: () -> Unit
) {
    var zoom by remember(sourceBitmap) { mutableFloatStateOf(1f) }
    var panFractionX by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var panFractionY by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var isEncoding by remember(sourceBitmap) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val primaryColor = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = { if (!isEncoding) onCancel() },
        title = { Text(stringResource(R.string.portrait_crop_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.portrait_crop_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(CutCornerShape(12.dp))
                        .background(Color.Black)
                ) {
                    val density = LocalDensity.current
                    val boxSizePx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val bmpW = sourceBitmap.width.toFloat().coerceAtLeast(1f)
                    val bmpH = sourceBitmap.height.toFloat().coerceAtLeast(1f)
                    val baseScale = max(boxSizePx / bmpW, boxSizePx / bmpH)
                    val totalScale = baseScale * zoom
                    val dispW = bmpW * totalScale
                    val dispH = bmpH * totalScale
                    val maxPanX = ((dispW - boxSizePx) / 2f).coerceAtLeast(0f)
                    val maxPanY = ((dispH - boxSizePx) / 2f).coerceAtLeast(0f)

                    val offsetX = panFractionX.coerceIn(-1f, 1f) * maxPanX
                    val offsetY = panFractionY.coerceIn(-1f, 1f) * maxPanY

                    val fitScale = kotlin.math.min(boxSizePx / bmpW, boxSizePx / bmpH)
                    val composeScale = totalScale / fitScale

                    Image(
                        bitmap = sourceBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.portrait_crop_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(sourceBitmap, boxSizePx) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                    val nextTotal = baseScale * nextZoom
                                    val nextMaxX = ((bmpW * nextTotal - boxSizePx) / 2f).coerceAtLeast(0f)
                                    val nextMaxY = ((bmpH * nextTotal - boxSizePx) / 2f).coerceAtLeast(0f)
                                    val curOffX = panFractionX * nextMaxX + pan.x
                                    val curOffY = panFractionY * nextMaxY + pan.y
                                    zoom = nextZoom
                                    panFractionX = if (nextMaxX > 0.5f) (curOffX / nextMaxX).coerceIn(-1f, 1f) else 0f
                                    panFractionY = if (nextMaxY > 0.5f) (curOffY / nextMaxY).coerceIn(-1f, 1f) else 0f
                                }
                            }
                            .graphicsLayer {
                                scaleX = composeScale
                                scaleY = composeScale
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val gridColor = Color.White.copy(alpha = 0.35f)
                        drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.dp.toPx())
                        drawLine(gridColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = 1.dp.toPx())
                        drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.dp.toPx())
                        drawLine(gridColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = 1.dp.toPx())
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(2.dp, primaryColor, CutCornerShape(12.dp))
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.portrait_zoom_label),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = zoom,
                        onValueChange = { next ->
                            zoom = next.coerceIn(1f, 4f)
                        },
                        valueRange = 1f..4f,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${"%.1f".format(Locale.US, zoom)}×",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isEncoding,
                onClick = {
                    if (!isEncoding) {
                        isEncoding = true
                        scope.launch {
                            try {
                                val (cropped, full) = withContext(Dispatchers.Default) {
                                    val c = PortraitImageProcessor.cropToJpegBytes(
                                        bitmap = sourceBitmap,
                                        panFractionX = panFractionX,
                                        panFractionY = panFractionY,
                                        zoom = zoom
                                    )
                                    val f = PortraitImageProcessor.encodeFullPortraitJpegBytes(sourceBitmap)
                                    c to f
                                }
                                onConfirmCrop(cropped, full)
                            } finally {
                                isEncoding = false
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("portrait_confirm_crop_btn")
            ) {
                if (isEncoding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(stringResource(R.string.portrait_apply))
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isEncoding,
                onClick = onCancel
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
