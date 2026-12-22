package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppRuleItem
import com.example.data.model.LockMode
import com.example.data.model.RuleDraft
import com.example.data.model.TimeWindow
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchScheduleSheet(
    selectedApps: List<AppRuleItem>,
    loadIcon: suspend (String) -> Bitmap?,
    onApplyBatch: (List<RuleDraft>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = ZhiLvThemeTokens.colors

    var applyScope by remember { mutableIntStateOf(0) } // 0 = 统一, 1 = 逐个
    var sharedMode by remember { mutableStateOf(LockMode.SCHEDULE) }
    var sharedLimit by remember { mutableIntStateOf(30) }
    val sharedWindows = remember {
        mutableStateListOf(
            TimeWindow(12 * 60, 13 * 60),
            TimeWindow(20 * 60, 21 * 60)
        )
    }

    val perAppModes = remember(selectedApps) {
        mutableStateMapOf<String, LockMode>().apply {
            selectedApps.forEach { put(it.packageName, if (it.hasRule) it.mode else LockMode.SCHEDULE) }
        }
    }
    val perAppLimits = remember(selectedApps) {
        mutableStateMapOf<String, Int>().apply {
            selectedApps.forEach { put(it.packageName, if (it.hasRule) it.dailyLimitMinutes else 30) }
        }
    }
    val perAppWindows = remember(selectedApps) {
        mutableStateMapOf<String, MutableList<TimeWindow>>().apply {
            selectedApps.forEach { app ->
                val list = mutableStateListOf<TimeWindow>()
                if (app.timeWindows.isNotEmpty()) {
                    list.addAll(app.timeWindows)
                } else {
                    list.add(TimeWindow(12 * 60, 13 * 60))
                    list.add(TimeWindow(20 * 60, 21 * 60))
                }
                put(app.packageName, list)
            }
        }
    }
    var expandedPkg by remember { mutableStateOf(selectedApps.firstOrNull()?.packageName) }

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "批量 · ${selectedApps.size}",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = TabularMono),
                color = MaterialTheme.colorScheme.onSurface
            )

            SegmentedChoiceRow(
                items = listOf("统一", "逐个"),
                selectedIndex = applyScope,
                onSelect = { applyScope = it }
            )

            if (applyScope == 0) {
                SegmentedChoiceRow(
                    items = listOf(LockMode.SCHEDULE.label, LockMode.DURATION.label),
                    selectedIndex = if (sharedMode == LockMode.SCHEDULE) 0 else 1,
                    onSelect = { sharedMode = if (it == 0) LockMode.SCHEDULE else LockMode.DURATION }
                )

                if (sharedMode == LockMode.SCHEDULE) {
                    MultiSegmentWindowEditor(
                        windows = sharedWindows,
                        enabled = true,
                        accentColor = ext.accent
                    )
                } else {
                    DurationWheelPicker(
                        selectedMinutes = sharedLimit,
                        enabled = true,
                        onMinutesChange = { sharedLimit = it }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    selectedApps.forEach { app ->
                        val isExpanded = expandedPkg == app.packageName
                        val appMode = perAppModes[app.packageName] ?: LockMode.SCHEDULE
                        val appLimit = perAppLimits[app.packageName] ?: 30
                        val appWins = perAppWindows.getOrPut(app.packageName) {
                            mutableStateListOf(TimeWindow(12 * 60, 13 * 60))
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                0.75.dp,
                                if (isExpanded) ext.accent.copy(alpha = 0.5f) else ext.hairline
                            )
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedPkg = if (isExpanded) null else app.packageName
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AppIconBadge(
                                        packageName = app.packageName,
                                        appLabel = app.appLabel,
                                        loadIcon = loadIcon,
                                        size = 34.dp
                                    )
                                    Text(
                                        text = app.appLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (appMode == LockMode.DURATION) "${appLimit}m" else "${appWins.size}段",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                                        color = ext.accent
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp)
                                            .padding(bottom = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        SegmentedChoiceRow(
                                            items = listOf(LockMode.SCHEDULE.label, LockMode.DURATION.label),
                                            selectedIndex = if (appMode == LockMode.SCHEDULE) 0 else 1,
                                            onSelect = { idx ->
                                                perAppModes[app.packageName] =
                                                    if (idx == 0) LockMode.SCHEDULE else LockMode.DURATION
                                            }
                                        )
                                        if (appMode == LockMode.SCHEDULE) {
                                            MultiSegmentWindowEditor(
                                                windows = appWins,
                                                enabled = true,
                                                accentColor = ext.accent
                                            )
                                        } else {
                                            DurationWheelPicker(
                                                selectedMinutes = appLimit,
                                                enabled = true,
                                                onMinutesChange = { perAppLimits[app.packageName] = it }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val drafts = selectedApps.map { app ->
                        if (applyScope == 0) {
                            RuleDraft(
                                packageName = app.packageName,
                                appLabel = app.appLabel,
                                mode = sharedMode,
                                dailyLimitMinutes = sharedLimit,
                                timeWindows = sharedWindows.toList()
                            )
                        } else {
                            RuleDraft(
                                packageName = app.packageName,
                                appLabel = app.appLabel,
                                mode = perAppModes[app.packageName] ?: LockMode.SCHEDULE,
                                dailyLimitMinutes = perAppLimits[app.packageName] ?: 30,
                                timeWindows = perAppWindows[app.packageName]?.toList().orEmpty()
                            )
                        }
                    }
                    onApplyBatch(drafts)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("apply_batch_lock_button"),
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
                    text = "锁定 ${selectedApps.size}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = TabularMono,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}
