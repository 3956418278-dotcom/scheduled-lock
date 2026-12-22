package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppUsageSummary
import com.example.data.model.DailyTrendPoint
import com.example.data.model.HourlyUsagePoint
import com.example.data.model.InsightPeriod
import com.example.domain.LockWindowPolicy
import com.example.ui.components.AppIconBadge
import com.example.ui.components.EmptyUsageStateCard
import com.example.ui.components.HourlyDistributionChart
import com.example.ui.components.MinimalCard
import com.example.ui.components.SegmentedChoiceRow
import com.example.ui.components.SevenDayTrendChart
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens

@Composable
fun InsightsScreen(
    hasUsagePermission: Boolean,
    totalTodayMillis: Long,
    hourlyBuckets: List<HourlyUsagePoint>,
    weeklyTrend: List<DailyTrendPoint>,
    topApps: List<AppUsageSummary>,
    loadIcon: suspend (String) -> Bitmap?,
    onGrantUsageAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    var period by remember { mutableStateOf(InsightPeriod.TODAY) }
    var selectedHour by remember { mutableStateOf<Int?>(null) }
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }

    val totalLaunches = remember(topApps) { topApps.sumOf { it.launchCount } }
    val weeklyTotal = remember(weeklyTrend) { weeklyTrend.sumOf { it.totalMillis } }
    val maxAppDuration = remember(topApps) { (topApps.maxOfOrNull { it.durationMillis } ?: 1L).coerceAtLeast(1L) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_insights),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (!hasUsagePermission) {
                item {
                    EmptyUsageStateCard(onGrantClick = onGrantUsageAccess)
                }
            } else {
                item {
                    SegmentedChoiceRow(
                        items = listOf(InsightPeriod.TODAY.label, InsightPeriod.WEEK.label),
                        selectedIndex = if (period == InsightPeriod.TODAY) 0 else 1,
                        onSelect = { period = if (it == 0) InsightPeriod.TODAY else InsightPeriod.WEEK }
                    )
                }

                item {
                    MinimalCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = LockWindowPolicy.formatDurationCompact(
                                    if (period == InsightPeriod.TODAY) totalTodayMillis else weeklyTotal
                                ),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = TabularMono,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (period == InsightPeriod.TODAY) "$totalLaunches 次" else "${weeklyTrend.count { it.totalMillis > 0L }}/7 天",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = TabularMono),
                                color = ext.accent
                            )
                        }
                    }
                }

                item {
                    MinimalCard {
                        Box(modifier = Modifier.padding(18.dp)) {
                            if (period == InsightPeriod.TODAY) {
                                HourlyDistributionChart(
                                    points = hourlyBuckets,
                                    selectedHour = selectedHour,
                                    onSelectHour = { selectedHour = it }
                                )
                            } else {
                                SevenDayTrendChart(
                                    points = weeklyTrend,
                                    selectedIndex = selectedDayIndex,
                                    onSelectIndex = { selectedDayIndex = it }
                                )
                            }
                        }
                    }
                }

                item {
                    MinimalCard {
                        Box(modifier = Modifier.padding(18.dp)) {
                            if (period == InsightPeriod.TODAY) {
                                SevenDayTrendChart(
                                    points = weeklyTrend,
                                    selectedIndex = selectedDayIndex,
                                    onSelectIndex = { selectedDayIndex = it }
                                )
                            } else {
                                HourlyDistributionChart(
                                    points = hourlyBuckets,
                                    selectedHour = selectedHour,
                                    onSelectHour = { selectedHour = it }
                                )
                            }
                        }
                    }
                }

                if (topApps.isNotEmpty()) {
                    itemsIndexed(topApps, key = { _, app -> app.packageName }) { index, summary ->
                        val barColor = if (index == 0) ext.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f - (index * 0.08f).coerceAtMost(0.45f))
                        val fraction = (summary.durationMillis.toFloat() / maxAppDuration.toFloat()).coerceIn(0.03f, 1f)
                        MinimalCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIconBadge(
                                    packageName = summary.packageName,
                                    appLabel = summary.appLabel,
                                    loadIcon = loadIcon,
                                    size = 38.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = summary.appLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = LockWindowPolicy.formatDurationCompact(summary.durationMillis),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = TabularMono),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.5.dp)
                                            .clip(CircleShape),
                                        color = barColor,
                                        trackColor = ext.surfaceSubtle,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}
