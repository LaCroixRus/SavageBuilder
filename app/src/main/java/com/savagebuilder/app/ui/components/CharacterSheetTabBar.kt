package com.savagebuilder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val TabColorAnimSpec = tween<Color>(durationMillis = 160)
private val TabScrollAnimSpec = tween<Float>(durationMillis = 180)
private val TabExpandAnimSpec = tween<IntSize>(durationMillis = 160)
private val TabShrinkAnimSpec = tween<IntSize>(durationMillis = 140)
private val TabFadeInAnimSpec = tween<Float>(durationMillis = 140)
private val TabFadeOutAnimSpec = tween<Float>(durationMillis = 100)

data class SheetTabItem(
    val title: String,
    val icon: ImageVector
)

/**
 * Compact Art Deco tab strip for the character sheet.
 * Inactive tabs display only their icon (>= 48dp touch target, accessible contentDescription),
 * while the active tab smoothly expands to display both icon and full title.
 * On narrow screens where 5 icons + a long active title exceed viewport width,
 * the strip scrolls horizontally and auto-scrolls the active tab into view.
 */
@Composable
fun CharacterSheetExpandingTabBar(
    tabs: List<SheetTabItem>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val tabBounds = remember { HashMap<Int, Pair<Float, Float>>() }
    val density = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val containerWidthPx = with(density) { maxWidth.toPx() }
            LaunchedEffect(selectedIndex, containerWidthPx) {
                suspend fun centerSelectedTab() {
                    val bounds = tabBounds[selectedIndex] ?: return
                    val (left, width) = bounds
                    val targetScroll = (left + width / 2f - containerWidthPx / 2f)
                        .roundToInt()
                        .coerceIn(0, scrollState.maxValue)
                    if (targetScroll != scrollState.value) {
                        scrollState.animateScrollTo(targetScroll, animationSpec = TabScrollAnimSpec)
                    }
                }
                withFrameNanos { }
                centerSelectedTab()
                // Re-center once AnimatedVisibility finishes expanding the active tab label.
                delay(180)
                centerSelectedTab()
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .widthIn(min = maxWidth)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                tabs.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = TabColorAnimSpec,
                        label = "tab_bg_$index"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        },
                        animationSpec = TabColorAnimSpec,
                        label = "tab_border_$index"
                    )
                    val contentTint by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = TabColorAnimSpec,
                        label = "tab_tint_$index"
                    )

                    Surface(
                        color = bgColor,
                        shape = CutCornerShape(6.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(CutCornerShape(6.dp))
                            .onGloballyPositioned { coords ->
                                tabBounds[index] = coords.positionInParent().x to coords.size.width.toFloat()
                            }
                            .semantics(mergeDescendants = false) {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = item.title
                            }
                            .clickable(onClick = { onSelectTab(index) })
                            .testTag("sheet_tab_$index")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            modifier = Modifier.padding(horizontal = if (isSelected) 12.dp else 10.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = contentTint,
                                modifier = Modifier.size(22.dp)
                            )
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = expandHorizontally(animationSpec = TabExpandAnimSpec) +
                                    fadeIn(animationSpec = TabFadeInAnimSpec),
                                exit = shrinkHorizontally(animationSpec = TabShrinkAnimSpec) +
                                    fadeOut(animationSpec = TabFadeOutAnimSpec)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("sheet_tab_label_$index")
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    }
}
