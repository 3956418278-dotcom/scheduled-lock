package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DailyTrendPoint
import com.example.data.model.HourlyUsagePoint
import com.example.data.model.TimeWindow
import com.example.domain.LockWindowPolicy
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens
import kotlin.math.max

data class RingSegment(
    val label: String,
    val usedMillis: Long,
    val limitMillis: Long,
    val color: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeroQuotaRing(
    centerTitle: String,
    primaryValue: String,
    secondaryValue: String,
    progressFraction: Float,
    segments: List<RingSegment>,
    isWarning: Boolean,
    showEmptyTrack: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 216.dp
) {
    val ext = ZhiLvThemeTokens.colors
    val trackColor = ext.surfaceSubtle
    val fallbackAccent = if (isWarning) ext.danger else ext.accent

    val animatedProgress by animateFloatAsState(
        targetValue = if (showEmptyTrack) 0f else progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "ring_progress"
    )
    val ringDesc = stringResource(R.string.cd_usage_ring)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .semantics { contentDescription = ringDesc },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 11.dp.toPx()
                val inset = strokePx / 2f + 2.dp.toPx()
                val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                // Clean single hairline track
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                if (!showEmptyTrack && animatedProgress > 0.004f) {
                    val totalSweep = animatedProgress * 360f
                    val totalUsed = segments.sumOf { it.usedMillis }.toFloat()
                    if (segments.size >= 2 && totalUsed > 0f) {
                        var startAngle = -90f
                        val gap = 4.5f
                        segments.forEach { seg ->
                            if (seg.usedMillis > 0L) {
                                val sweep = (seg.usedMillis.toFloat() / totalUsed) * totalSweep
                                val drawSweep = (sweep - gap).coerceAtLeast(2f)
                                drawArc(
                                    color = seg.color,
                                    startAngle = startAngle,
                                    sweepAngle = drawSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                startAngle += sweep
                            }
                        }
                    } else {
                        drawArc(
                            color = fallbackAccent,
                            startAngle = -90f,
                            sweepAngle = totalSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = primaryValue,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = TabularMono,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1.0).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (secondaryValue.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = secondaryValue,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                        color = if (isWarning) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Crisp inline dot legend showing EXACTLY what each arc slice is
        if (segments.isNotEmpty() && !showEmptyTrack) {
            Spacer(modifier = Modifier.height(18.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                segments.take(4).forEach { seg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(seg.color)
                        )
                        val labelText = if (seg.limitMillis > 0L) {
                            "${seg.label} ${LockWindowPolicy.formatDurationCompact(seg.usedMillis)}/${LockWindowPolicy.formatDurationCompact(seg.limitMillis)}"
                        } else {
                            "${seg.label} ${LockWindowPolicy.formatDurationCompact(seg.usedMillis)}"
                        }
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact 24-hour horizontal strip visualizing multi-segment allowed windows at a glance.
 */
@Composable
fun ScheduleTimelineBar(
    windows: List<TimeWindow>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    val track = ext.surfaceSubtle
    val unlockTint = ext.amber.copy(alpha = 0.28f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = track,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f)
            )
            // Subtle 08:00-09:00 unlock marker
            drawRect(
                color = unlockTint,
                topLeft = Offset((8f / 24f) * w, 0f),
                size = Size((1f / 24f) * w, h)
            )
            windows.forEach { seg ->
                if (seg.startMinute < seg.endMinute) {
                    val x1 = (seg.startMinute / 1440f) * w
                    val x2 = (seg.endMinute / 1440f) * w
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(x1, 0f),
                        size = Size((x2 - x1).coerceAtLeast(4.dp.toPx()), h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f)
                    )
                } else {
                    // Overnight segment split into two bars
                    val x1 = (seg.startMinute / 1440f) * w
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(x1, 0f),
                        size = Size((w - x1).coerceAtLeast(4.dp.toPx()), h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f)
                    )
                    val x2 = (seg.endMinute / 1440f) * w
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(0f, 0f),
                        size = Size(x2.coerceAtLeast(4.dp.toPx()), h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00", "08", "16", "24").forEach { t ->
                Text(
                    text = t,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = TabularMono,
                        fontSize = 10.sp
                    ),
                    color = if (t == "08") ext.amber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun HourlyDistributionChart(
    points: List<HourlyUsagePoint>,
    selectedHour: Int?,
    onSelectHour: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    val maxMillis = max(points.maxOfOrNull { it.durationMillis } ?: 0L, 10 * 60_000L)
    val trackColor = ext.surfaceSubtle
    val barColor = ext.accent
    val activeBarColor = MaterialTheme.colorScheme.onSurface
    val windowTint = ext.amberContainer.copy(alpha = if (ext.isDark) 0.65f else 0.9f)

    Column(modifier = modifier.fillMaxWidth()) {
        val activePoint = selectedHour?.let { h -> points.find { it.hour == h } }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "24h",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = TabularMono),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (activePoint != null) {
                    String.format(
                        java.util.Locale.US,
                        "%02d:00  %s",
                        activePoint.hour,
                        LockWindowPolicy.formatDurationCompact(activePoint.durationMillis)
                    )
                } else {
                    "08–09"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                color = if (activePoint != null) ext.accent else ext.amber
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val slot = (offset.x / (size.width / 24f)).toInt().coerceIn(0, 23)
                        onSelectHour(if (selectedHour == slot) null else slot)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = 24
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.50f).coerceAtLeast(3.dp.toPx())
                val chartHeight = size.height - 6.dp.toPx()

                drawRoundRect(
                    color = windowTint,
                    topLeft = Offset(slotWidth * 8f, 0f),
                    size = Size(slotWidth, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                drawLine(
                    color = trackColor,
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 1.dp.toPx()
                )

                for (i in 0 until count) {
                    val value = points.getOrNull(i)?.durationMillis ?: 0L
                    val fraction = (value.toFloat() / maxMillis.toFloat()).coerceIn(0f, 1f)
                    val barH = if (value > 0L) (fraction * (chartHeight - 10.dp.toPx())).coerceAtLeast(5.dp.toPx()) else 2.5.dp.toPx()
                    val x = i * slotWidth + (slotWidth - barWidth) / 2f
                    val y = chartHeight - barH

                    val fill = when {
                        selectedHour == i -> activeBarColor
                        value <= 0L -> trackColor
                        i == 8 -> ext.amber
                        else -> barColor.copy(alpha = if (selectedHour == null) 0.9f else 0.28f)
                    }

                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00", "06", "08", "12", "18", "23").forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                    color = if (label == "08") ext.amber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SevenDayTrendChart(
    points: List<DailyTrendPoint>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    val maxMillis = max(points.maxOfOrNull { it.totalMillis } ?: 0L, 60 * 60_000L)
    val avgMillis = if (points.isNotEmpty()) {
        val nonZero = points.filter { it.totalMillis > 0L }
        if (nonZero.isNotEmpty()) nonZero.sumOf { it.totalMillis } / nonZero.size else 0L
    } else 0L

    val activeIdx = selectedIndex ?: (points.lastIndex.takeIf { it >= 0 } ?: 0)
    val activePoint = points.getOrNull(activeIdx)
    val barColor = MaterialTheme.colorScheme.onSurface
    val todayColor = ext.accent
    val trackColor = ext.surfaceSubtle
    val avgLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "7d",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = TabularMono),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (avgMillis > 0L) {
                    Text(
                        text = "均 ${LockWindowPolicy.formatDurationCompact(avgMillis)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (activePoint != null) {
                Text(
                    text = LockWindowPolicy.formatDurationCompact(activePoint.totalMillis),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = TabularMono),
                    color = if (activePoint.isToday) todayColor else barColor
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty()) {
                            val idx = (offset.x / (size.width / points.size.toFloat()))
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
                }
        ) {
            val animFactor by animateFloatAsState(
                targetValue = 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "trend_anim"
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (points.isEmpty()) return@Canvas
                val slotWidth = size.width / points.size
                val barWidth = (slotWidth * 0.42f).coerceAtMost(24.dp.toPx())
                val chartHeight = size.height - 6.dp.toPx()

                drawLine(
                    color = trackColor,
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 1.dp.toPx()
                )

                if (avgMillis > 0L) {
                    val avgFraction = (avgMillis.toFloat() / maxMillis.toFloat()).coerceIn(0.05f, 0.95f)
                    val avgY = chartHeight - avgFraction * (chartHeight - 14.dp.toPx())
                    drawLine(
                        color = avgLineColor,
                        start = Offset(0f, avgY),
                        end = Offset(size.width, avgY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                points.forEachIndexed { index, point ->
                    val fraction = (point.totalMillis.toFloat() / maxMillis.toFloat()).coerceIn(0f, 1f)
                    val barH = if (point.totalMillis > 0L) {
                        (fraction * (chartHeight - 14.dp.toPx()) * animFactor).coerceAtLeast(6.dp.toPx())
                    } else {
                        3.dp.toPx()
                    }
                    val x = index * slotWidth + (slotWidth - barWidth) / 2f
                    val y = chartHeight - barH

                    val isSelected = index == activeIdx
                    val fill = when {
                        point.totalMillis <= 0L -> trackColor
                        isSelected && point.isToday -> todayColor
                        isSelected -> barColor
                        point.isToday -> todayColor.copy(alpha = 0.45f)
                        else -> barColor.copy(alpha = 0.22f)
                    }

                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { index, point ->
                val isSelected = index == activeIdx
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = point.dayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}
