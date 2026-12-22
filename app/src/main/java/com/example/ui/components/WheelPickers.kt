package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.TimeWindow
import com.example.domain.LockWindowPolicy
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private val WHEEL_ITEM_HEIGHT: Dp = 44.dp
private const val WHEEL_VISIBLE_COUNT = 5

/**
 * Tactile vertical snap wheel selector with haptic tick feedback, smooth alpha/scale falloff,
 * and tap-to-center interaction.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> SnapWheelPicker(
    items: List<T>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    itemLabel: (T) -> String,
    modifier: Modifier = Modifier,
    itemHeight: Dp = WHEEL_ITEM_HEIGHT,
    visibleCount: Int = WHEEL_VISIBLE_COUNT,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val safeInitial = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitial)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val sidePaddingCount = visibleCount / 2
    val wheelHeight = itemHeight * visibleCount

    // Determine currently centered index smoothly from layout geometry
    val centeredIndex by remember(items.size) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            val closest = layoutInfo.visibleItemsInfo.minByOrNull { info ->
                abs((info.offset + info.size / 2) - viewportCenter)
            }
            (closest?.index ?: safeInitial).coerceIn(0, (items.size - 1).coerceAtLeast(0))
        }
    }

    // Fire haptic tick & notify parent when scrolling past a new slot
    LaunchedEffect(listState, items.size) {
        var first = true
        snapshotFlow { centeredIndex }
            .distinctUntilChanged()
            .collect { idx ->
                if (!first) {
                    if (listState.isScrollInProgress) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelectedIndexChange(idx)
                }
                first = false
            }
    }

    // Sync external programmatic changes (e.g., switching Start/End tab or quick chip tap)
    LaunchedEffect(selectedIndex) {
        val target = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (!listState.isScrollInProgress && centeredIndex != target) {
            listState.scrollToItem(target)
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier.height(wheelHeight),
        contentAlignment = Alignment.Center
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight * sidePaddingCount),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(count = items.size, key = { it }) { index ->
                val isCentered = index == centeredIndex
                val distance = abs(index - centeredIndex).coerceAtMost(3)
                val alpha = when (distance) {
                    0 -> 1f
                    1 -> 0.45f
                    2 -> 0.22f
                    else -> 0.1f
                }
                val scale = when (distance) {
                    0 -> 1f
                    1 -> 0.90f
                    else -> 0.80f
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .alpha(alpha),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        onClick = {
                            if (!isCentered) {
                                scope.launch { listState.animateScrollToItem(index) }
                            }
                        },
                        color = Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = itemLabel(items[index]),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = TabularMono,
                                    fontSize = 23.sp,
                                    fontWeight = if (isCentered) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = textColor
                            )
                        }
                    }
                }
            }
        }

        // Top & bottom subtle edge fade for optical depth
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.15f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(surfaceColor, Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.15f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, surfaceColor)
                    )
                )
        )
    }
}

/**
 * Dual-wheel Hour : Minute selector dialog allowing effortless switching between Start & End time.
 */
@Composable
fun WheelTimeWindowDialog(
    initialWindow: TimeWindow,
    initialFocusEnd: Boolean = false,
    onConfirm: (TimeWindow) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = ZhiLvThemeTokens.colors
    val hours = remember { (0..23).toList() }
    val minutes = remember { (0..59).toList() }

    var editingEnd by remember { mutableIntStateOf(if (initialFocusEnd) 1 else 0) }
    var startHour by remember { mutableIntStateOf((initialWindow.startMinute / 60).coerceIn(0, 23)) }
    var startMin by remember { mutableIntStateOf((initialWindow.startMinute % 60).coerceIn(0, 59)) }
    var endHour by remember { mutableIntStateOf((initialWindow.endMinute / 60).coerceIn(0, 23)) }
    var endMin by remember { mutableIntStateOf((initialWindow.endMinute % 60).coerceAtLeast(0).coerceAtMost(59)) }

    val startTotal = startHour * 60 + startMin
    val endTotal = endHour * 60 + endMin
    val durationMinutes = remember(startTotal, endTotal) {
        val diff = endTotal - startTotal
        when {
            diff > 0 -> diff
            diff < 0 -> 1440 + diff
            else -> 0
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, ext.hairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Start | End switcher displaying live selected times
                val startText = "开始 ${String.format(Locale.US, "%02d:%02d", startHour, startMin)}"
                val endText = "结束 ${String.format(Locale.US, "%02d:%02d", endHour, endMin)}"
                SegmentedChoiceRow(
                    items = listOf(startText, endText),
                    selectedIndex = editingEnd,
                    onSelect = { editingEnd = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (durationMinutes > 0) {
                        LockWindowPolicy.formatDurationShort(durationMinutes * 60_000L)
                    } else {
                        "请选择不同起止时间"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                    color = if (durationMinutes > 0) ext.accent else ext.danger
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Wheel container with center selection capsule highlight
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(WHEEL_ITEM_HEIGHT)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SnapWheelPicker(
                            items = hours,
                            selectedIndex = if (editingEnd == 0) startHour else endHour,
                            onSelectedIndexChange = { idx ->
                                if (editingEnd == 0) startHour = hours[idx] else endHour = hours[idx]
                            },
                            itemLabel = { String.format(Locale.US, "%02d", it) },
                            modifier = Modifier.width(88.dp),
                            textColor = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = TabularMono,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = ext.accent,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        SnapWheelPicker(
                            items = minutes,
                            selectedIndex = if (editingEnd == 0) startMin else endMin,
                            onSelectedIndexChange = { idx ->
                                if (editingEnd == 0) startMin = minutes[idx] else endMin = minutes[idx]
                            },
                            itemLabel = { String.format(Locale.US, "%02d", it) },
                            modifier = Modifier.width(88.dp),
                            textColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "取消",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            if (startTotal != endTotal) {
                                onConfirm(TimeWindow(startTotal, endTotal))
                            }
                        },
                        enabled = startTotal != endTotal,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wheel_time_confirm_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Text(
                            text = "确定",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact dual-column snap wheel for picking daily duration limits (5m..240m, step 5m).
 */
@Composable
fun DurationWheelPicker(
    selectedMinutes: Int,
    enabled: Boolean,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    val options = remember { (5..240 step 5).toList() }
    val selectedIndex = remember(selectedMinutes) {
        options.indexOfFirst { it >= selectedMinutes }.takeIf { it >= 0 } ?: 5
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_ITEM_HEIGHT)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )

        if (enabled) {
            SnapWheelPicker(
                items = options,
                selectedIndex = selectedIndex,
                onSelectedIndexChange = { idx -> onMinutesChange(options[idx]) },
                itemLabel = { mins ->
                    if (mins >= 60 && mins % 60 == 0) {
                        "${mins / 60}h"
                    } else if (mins > 60) {
                        "${mins / 60}h ${mins % 60}m"
                    } else {
                        "${mins}m"
                    }
                },
                textColor = ext.accent,
                modifier = Modifier.width(160.dp)
            )
        } else {
            Text(
                text = "${selectedMinutes}m",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = TabularMono,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
