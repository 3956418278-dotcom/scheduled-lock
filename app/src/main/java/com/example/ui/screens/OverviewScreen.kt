package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppRuleItem
import com.example.data.model.AppUsageSummary
import com.example.data.model.LockMode
import com.example.data.model.LockWindowState
import com.example.data.model.RingMode
import com.example.domain.LockWindowPolicy
import com.example.ui.components.AppIconBadge
import com.example.ui.components.HeroQuotaRing
import com.example.ui.components.MinimalCard
import com.example.ui.components.PermissionPromptCard
import com.example.ui.components.RingSegment
import com.example.ui.components.ScheduleTimelineBar
import com.example.ui.components.SegmentedChoiceRow
import com.example.ui.components.UnlockWindowPill
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens

@Composable
fun OverviewScreen(
    totalTodayMillis: Long,
    dailyTargetMinutes: Int,
    hasUsagePermission: Boolean,
    monitoringEnabled: Boolean,
    windowState: LockWindowState,
    guardedApps: List<AppRuleItem>,
    topApps: List<AppUsageSummary>,
    loadIcon: suspend (String) -> Bitmap?,
    onOpenSettings: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onOpenRulesTab: () -> Unit,
    onSelectApp: (AppRuleItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    val durationApps = remember(guardedApps) { guardedApps.filter { it.mode == LockMode.DURATION } }
    var ringMode by remember(durationApps.isNotEmpty()) {
        mutableStateOf(if (durationApps.isNotEmpty()) RingMode.QUOTA else RingMode.DEVICE)
    }

    val ringPalette = listOf(
        ext.accent,
        MaterialTheme.colorScheme.onSurface,
        ext.amber,
        ext.danger
    )

    val blockedCount = guardedApps.count { it.isCurrentlyBlocked }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimal Header: lock + window pill + settings
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = TabularMono,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        UnlockWindowPill(windowState = windowState)
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            // Hero Ring Card — crystal clear toggle between 受限 (locked quota sum) vs 整机 (total device screen time)
            item {
                MinimalCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SegmentedChoiceRow(
                            items = listOf(RingMode.QUOTA.label, RingMode.DEVICE.label),
                            selectedIndex = if (ringMode == RingMode.QUOTA) 0 else 1,
                            onSelect = { ringMode = if (it == 0) RingMode.QUOTA else RingMode.DEVICE },
                            modifier = Modifier.widthIn(max = 200.dp)
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        if (ringMode == RingMode.QUOTA) {
                            val totalUsed = durationApps.sumOf { it.usedTodayMillis }
                            val totalLimit = durationApps.sumOf { it.dailyLimitMinutes * 60_000L }
                            val progress = if (totalLimit > 0L) (totalUsed.toFloat() / totalLimit.toFloat()) else 0f
                            val segments = durationApps.take(4).mapIndexed { idx, app ->
                                RingSegment(
                                    label = app.appLabel.take(4),
                                    usedMillis = app.usedTodayMillis,
                                    limitMillis = app.dailyLimitMinutes * 60_000L,
                                    color = ringPalette.getOrElse(idx) { ext.accent }
                                )
                            }
                            HeroQuotaRing(
                                centerTitle = if (durationApps.isEmpty()) "无时长锁" else "受限总计",
                                primaryValue = if (durationApps.isEmpty()) {
                                    "0m"
                                } else {
                                    LockWindowPolicy.formatDurationCompact(totalUsed)
                                },
                                secondaryValue = if (totalLimit > 0L) {
                                    "/ ${LockWindowPolicy.formatDurationShort(totalLimit)}"
                                } else {
                                    ""
                                },
                                progressFraction = progress,
                                segments = segments,
                                isWarning = totalLimit > 0L && totalUsed >= totalLimit,
                                showEmptyTrack = durationApps.isEmpty()
                            )
                        } else {
                            val targetMs = dailyTargetMinutes * 60_000L
                            val progress = if (targetMs > 0L) (totalTodayMillis.toFloat() / targetMs.toFloat()) else 0f
                            val segments = topApps.take(4).mapIndexed { idx, app ->
                                RingSegment(
                                    label = app.appLabel.take(4),
                                    usedMillis = app.durationMillis,
                                    limitMillis = 0L,
                                    color = ringPalette.getOrElse(idx) { ext.accent }
                                )
                            }
                            HeroQuotaRing(
                                centerTitle = if (hasUsagePermission) "整机今日" else "待授权",
                                primaryValue = if (hasUsagePermission) {
                                    LockWindowPolicy.formatDurationCompact(totalTodayMillis)
                                } else {
                                    "—"
                                },
                                secondaryValue = "/ ${LockWindowPolicy.formatDurationShort(targetMs)}",
                                progressFraction = progress,
                                segments = segments,
                                isWarning = hasUsagePermission && totalTodayMillis >= targetMs,
                                showEmptyTrack = !hasUsagePermission
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniStat("已锁", "${guardedApps.size}", MaterialTheme.colorScheme.onSurface)
                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 22.dp)
                                    .background(ext.hairline)
                            )
                            MiniStat("受限", "$blockedCount", if (blockedCount > 0) ext.danger else MaterialTheme.colorScheme.onSurface)
                            Box(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 22.dp)
                                    .background(ext.hairline)
                            )
                            MiniStat(
                                "守护",
                                if (monitoringEnabled && hasUsagePermission) "开" else "关",
                                if (monitoringEnabled && hasUsagePermission) ext.accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!hasUsagePermission) {
                item {
                    PermissionPromptCard(
                        onGrantClick = onGrantUsageAccess,
                        modifier = Modifier.testTag("overview_permission_card")
                    )
                }
            }

            // Guarded apps list
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "守护",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        onClick = onOpenRulesTab,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier.testTag("overview_manage_rules_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = ext.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "管理",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.accent
                            )
                        }
                    }
                }
            }

            if (guardedApps.isEmpty()) {
                item {
                    MinimalCard(onClick = onOpenRulesTab) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "添加锁定应用",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(guardedApps, key = { it.packageName }) { item ->
                    GuardedAppRowCard(
                        item = item,
                        loadIcon = loadIcon,
                        onClick = { onSelectApp(item) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = TabularMono,
                fontWeight = FontWeight.SemiBold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GuardedAppRowCard(
    item: AppRuleItem,
    loadIcon: suspend (String) -> Bitmap?,
    onClick: () -> Unit
) {
    val ext = ZhiLvThemeTokens.colors
    val statusColor = if (item.isCurrentlyBlocked) ext.danger else ext.accent

    MinimalCard(onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconBadge(
                    packageName = item.packageName,
                    appLabel = item.appLabel,
                    loadIcon = loadIcon,
                    size = 40.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = if (item.mode == LockMode.DURATION) {
                        "${LockWindowPolicy.formatDurationCompact(item.usedTodayMillis)} / ${item.dailyLimitMinutes}m"
                    } else {
                        item.shortRuleSummary()
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (item.isCurrentlyBlocked) ext.dangerContainer else ext.accentContainer)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (item.isCurrentlyBlocked) "锁" else "开",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            if (item.mode == LockMode.DURATION) {
                val limitMs = (item.dailyLimitMinutes * 60_000L).coerceAtLeast(1L)
                val progress = (item.usedTodayMillis.toFloat() / limitMs.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = if (item.isCurrentlyBlocked) ext.danger else ext.accent,
                    trackColor = ext.surfaceSubtle,
                    strokeCap = StrokeCap.Round
                )
            } else {
                ScheduleTimelineBar(
                    windows = item.timeWindows,
                    accentColor = if (item.isCurrentlyBlocked) ext.danger else ext.accent
                )
            }
        }
    }
}
