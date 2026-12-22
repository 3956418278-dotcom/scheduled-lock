package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppRuleItem
import com.example.data.model.LockMode
import com.example.data.model.TimeWindow
import com.example.domain.LockWindowPolicy
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditorSheet(
    appItem: AppRuleItem,
    canModify: Boolean,
    countdownToUnlockMillis: Long,
    loadIcon: suspend (String) -> Bitmap?,
    onSave: (mode: LockMode, dailyLimitMinutes: Int, windows: List<TimeWindow>, armImmediately: Boolean) -> Unit,
    onDelete: () -> Unit,
    onPreviewShield: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = ZhiLvThemeTokens.colors

    var mode by remember(appItem.packageName) { mutableStateOf(appItem.mode) }
    var limitMinutes by remember(appItem.packageName) {
        mutableIntStateOf(if (appItem.hasRule) appItem.dailyLimitMinutes else 30)
    }
    val windows = remember(appItem.packageName) {
        mutableStateListOf<TimeWindow>().apply {
            if (appItem.timeWindows.isNotEmpty()) {
                addAll(appItem.timeWindows)
            } else {
                add(TimeWindow(12 * 60, 13 * 60))
                add(TimeWindow(20 * 60, 21 * 60 + 30))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 34.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(ext.hairline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconBadge(
                    packageName = appItem.packageName,
                    appLabel = appItem.appLabel,
                    loadIcon = loadIcon,
                    size = 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appItem.appLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = LockWindowPolicy.formatDurationCompact(appItem.usedTodayMillis),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onPreviewShield,
                    modifier = Modifier.testTag("preview_shield_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = stringResource(R.string.cd_preview_shield),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (!canModify) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(0.75.dp, ext.hairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = ext.amber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "08–09 可改",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = LockWindowPolicy.formatCountdownHms(countdownToUnlockMillis),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = TabularMono),
                            color = ext.amber
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            SegmentedChoiceRow(
                items = listOf(LockMode.DURATION.label, LockMode.SCHEDULE.label),
                selectedIndex = if (mode == LockMode.DURATION) 0 else 1,
                onSelect = { idx ->
                    if (canModify) mode = if (idx == 0) LockMode.DURATION else LockMode.SCHEDULE
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "editor_mode"
            ) { activeMode ->
                if (activeMode == LockMode.DURATION) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DurationWheelPicker(
                            selectedMinutes = limitMinutes,
                            enabled = canModify,
                            onMinutesChange = { limitMinutes = it }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 30, 45, 60, 90, 120).forEach { preset ->
                                val selected = limitMinutes == preset
                                val label = if (preset >= 60 && preset % 60 == 0) "${preset / 60}h" else "${preset}m"
                                Surface(
                                    onClick = { if (canModify) limitMinutes = preset },
                                    shape = CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        0.75.dp,
                                        if (selected) MaterialTheme.colorScheme.onSurface else ext.hairline
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = TabularMono),
                                        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    MultiSegmentWindowEditor(
                        windows = windows,
                        enabled = canModify,
                        accentColor = ext.accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (canModify) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (appItem.hasRule) {
                        OutlinedButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("delete_rule_button"),
                            shape = CircleShape,
                            border = BorderStroke(0.75.dp, ext.danger.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "移除",
                                tint = ext.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { onSave(mode, limitMinutes, windows.toList(), true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_lock_rule_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "锁定",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "关闭",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class WheelDialogTarget(
    val index: Int?, // null = adding new window
    val initialWindow: TimeWindow,
    val focusEnd: Boolean
)

/**
 * Multi-segment time window editor using tactile scroll-wheel picker dialog instead of steppers.
 */
@Composable
fun MultiSegmentWindowEditor(
    windows: MutableList<TimeWindow>,
    enabled: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    var wheelTarget by remember { mutableStateOf<WheelDialogTarget?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        ScheduleTimelineBar(
            windows = windows,
            accentColor = accentColor
        )
        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            windows.forEachIndexed { index, segment ->
                TimeSegmentWheelRow(
                    segment = segment,
                    enabled = enabled,
                    canRemove = enabled && windows.size > 1,
                    accentColor = accentColor,
                    onTapStart = {
                        wheelTarget = WheelDialogTarget(index, segment, focusEnd = false)
                    },
                    onTapEnd = {
                        wheelTarget = WheelDialogTarget(index, segment, focusEnd = true)
                    },
                    onRemove = { windows.removeAt(index) }
                )
            }
        }

        if (enabled && windows.size < 6) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val lastEnd = windows.lastOrNull()?.endMinute ?: 9 * 60
                    val suggestedStart = (lastEnd + 60) % 1440
                    val suggestedEnd = (suggestedStart + 60) % 1440
                    wheelTarget = WheelDialogTarget(
                        index = null,
                        initialWindow = TimeWindow(suggestedStart, suggestedEnd),
                        focusEnd = false
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_time_segment_button"),
                shape = CircleShape,
                border = BorderStroke(0.75.dp, ext.hairline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_add_window),
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "时段",
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor
                )
            }
        }
    }

    val target = wheelTarget
    if (target != null) {
        WheelTimeWindowDialog(
            initialWindow = target.initialWindow,
            initialFocusEnd = target.focusEnd,
            onConfirm = { updated ->
                if (target.index == null) {
                    windows.add(updated)
                } else if (target.index in windows.indices) {
                    windows[target.index] = updated
                }
                wheelTarget = null
            },
            onDismiss = { wheelTarget = null }
        )
    }
}

@Composable
private fun TimeSegmentWheelRow(
    segment: TimeWindow,
    enabled: Boolean,
    canRemove: Boolean,
    accentColor: Color,
    onTapStart: () -> Unit,
    onTapEnd: () -> Unit,
    onRemove: () -> Unit
) {
    val ext = ZhiLvThemeTokens.colors
    val durationMins = remember(segment) {
        val diff = segment.endMinute - segment.startMinute
        if (diff > 0) diff else 1440 + diff
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(0.75.dp, ext.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = if (canRemove) 2.dp else 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onTapStart,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, ext.hairline),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("time_segment_start_pill")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = LockWindowPolicy.formatMinuteOfDay(segment.startMinute),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = TabularMono,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "–",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    onClick = onTapEnd,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, ext.hairline),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("time_segment_end_pill")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = LockWindowPolicy.formatMinuteOfDay(segment.endMinute),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = TabularMono,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Text(
                text = LockWindowPolicy.formatDurationShort(durationMins * 60_000L),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                color = accentColor,
                modifier = Modifier.padding(end = 6.dp)
            )

            if (canRemove) {
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_remove_window),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
