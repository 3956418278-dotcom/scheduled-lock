package com.example.data.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.util.LruCache
import com.example.data.model.AppUsageSummary
import com.example.data.model.DailyTrendPoint
import com.example.data.model.HourlyUsagePoint
import com.example.data.model.InstalledAppInfo
import com.example.domain.LockWindowPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class TodayUsageSnapshot(
    val totalMillis: Long,
    val appSummaries: Map<String, AppUsageSummary>,
    val hourlyBuckets: List<HourlyUsagePoint>,
    val weeklyTrend: List<DailyTrendPoint>
)

class UsageStatsRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private val iconCache = object : LruCache<String, Bitmap>(64) {}

    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun getLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolves = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        val myPkg = context.packageName
        resolves
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == myPkg) return@mapNotNull null
                val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                if (label.isEmpty()) return@mapNotNull null
                InstalledAppInfo(packageName = pkg, appLabel = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appLabel.lowercase() }
    }

    suspend fun loadAppIcon(packageName: String, sizePx: Int = 128): Bitmap? = withContext(Dispatchers.IO) {
        iconCache.get(packageName)?.let { return@withContext it }
        runCatching {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bitmap = drawableToBitmap(drawable, sizePx)
            iconCache.put(packageName, bitmap)
            bitmap
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun getCurrentForegroundPackage(windowMs: Long = 12_000L): String? {
        if (!hasUsageAccessPermission()) return null
        val usm = usageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(now - windowMs, now) }.getOrNull() ?: return null
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        var lastTime = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            val isResumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            if (isResumed && event.timeStamp >= lastTime && !event.packageName.isNullOrBlank()) {
                lastTime = event.timeStamp
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    suspend fun queryTodayUsageSnapshot(installedApps: List<InstalledAppInfo>): TodayUsageSnapshot =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val emptyHourly = (0..23).map { HourlyUsagePoint(it, 0L) }
            val emptyWeekly = buildEmptySevenDays(now)

            if (!hasUsageAccessPermission() || usageStatsManager == null) {
                return@withContext TodayUsageSnapshot(
                    totalMillis = 0L,
                    appSummaries = emptyMap(),
                    hourlyBuckets = emptyHourly,
                    weeklyTrend = emptyWeekly
                )
            }

            val labelMap = installedApps.associate { it.packageName to it.appLabel }
            val allowedPackages = labelMap.keys
            val dayStart = LockWindowPolicy.startOfDayMillis(now)

            val hourlyArray = LongArray(24)
            val perAppDuration = mutableMapOf<String, Long>()
            val perAppLaunches = mutableMapOf<String, Int>()

            // Precise event-based calculation for today (duration + launches + hourly buckets)
            val activeStartByPkg = mutableMapOf<String, Long>()
            val events = runCatching { usageStatsManager.queryEvents(dayStart, now) }.getOrNull()
            if (events != null) {
                val event = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    val pkg = event.packageName ?: continue
                    if (pkg == context.packageName) continue
                    if (allowedPackages.isNotEmpty() && pkg !in allowedPackages) continue

                    val ts = event.timeStamp.coerceIn(dayStart, now)
                    @Suppress("DEPRECATION")
                    val isStart = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
                    @Suppress("DEPRECATION")
                    val isStop = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && event.eventType == UsageEvents.Event.ACTIVITY_PAUSED)

                    if (isStart) {
                        if (!activeStartByPkg.containsKey(pkg)) {
                            activeStartByPkg[pkg] = ts
                            perAppLaunches[pkg] = (perAppLaunches[pkg] ?: 0) + 1
                        }
                    } else if (isStop) {
                        val started = activeStartByPkg.remove(pkg) ?: continue
                        val delta = (ts - started).coerceAtLeast(0L)
                        if (delta in 1..6 * 3_600_000L) {
                            perAppDuration[pkg] = (perAppDuration[pkg] ?: 0L) + delta
                            distributeAcrossHours(started, ts, hourlyArray)
                        }
                    }
                }
                // Close any currently active app session up to now (capped reasonably)
                activeStartByPkg.forEach { (pkg, started) ->
                    val delta = (now - started).coerceAtLeast(0L)
                    if (delta in 1..2 * 3_600_000L) {
                        perAppDuration[pkg] = (perAppDuration[pkg] ?: 0L) + delta
                        distributeAcrossHours(started, now, hourlyArray)
                    }
                }
            }

            // Fallback/supplement with aggregate stats if event stream returned nothing today
            if (perAppDuration.isEmpty()) {
                val stats = runCatching {
                    usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStart, now)
                }.getOrNull().orEmpty()
                stats.forEach { stat ->
                    val pkg = stat.packageName ?: return@forEach
                    if (pkg == context.packageName) return@forEach
                    if (allowedPackages.isNotEmpty() && pkg !in allowedPackages) return@forEach
                    val fg = stat.totalTimeInForeground
                    if (fg > 0L) {
                        perAppDuration[pkg] = maxOf(perAppDuration[pkg] ?: 0L, fg)
                    }
                }
            }

            val summaries = perAppDuration.mapValues { (pkg, duration) ->
                AppUsageSummary(
                    packageName = pkg,
                    appLabel = labelMap[pkg] ?: pkg.substringAfterLast('.'),
                    durationMillis = duration,
                    launchCount = perAppLaunches[pkg] ?: 0
                )
            }
            val totalToday = summaries.values.sumOf { it.durationMillis }
            val hourlyBuckets = (0..23).map { hour -> HourlyUsagePoint(hour, hourlyArray[hour]) }

            // Build 7-day trend using UsageStatsManager
            val weeklyTrend = mutableListOf<DailyTrendPoint>()
            for (offset in 6 downTo 0) {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = dayStart
                    add(Calendar.DAY_OF_YEAR, -offset)
                }
                val start = cal.timeInMillis
                val end = if (offset == 0) now else start + 86_400_000L - 1L
                val isToday = offset == 0
                val dayTotal = if (isToday) {
                    totalToday
                } else {
                    val dailyStats = runCatching {
                        usageStatsManager.queryUsageStats(
                            UsageStatsManager.INTERVAL_DAILY,
                            start,
                            end
                        )
                    }.getOrNull().orEmpty()
                    val filtered = dailyStats.filter { stat ->
                        val pkg = stat.packageName ?: return@filter false
                        pkg != context.packageName && (allowedPackages.isEmpty() || pkg in allowedPackages)
                    }
                    // Aggregate per package taking max to prevent bucket overlap inflation
                    filtered.groupBy { it.packageName }
                        .values
                        .sumOf { entries -> entries.maxOfOrNull { it.totalTimeInForeground } ?: 0L }
                }
                weeklyTrend.add(
                    DailyTrendPoint(
                        dateKey = LockWindowPolicy.dateKeyForMillis(start),
                        dayLabel = LockWindowPolicy.shortWeekdayLabel(start, isToday),
                        totalMillis = dayTotal,
                        isToday = isToday
                    )
                )
            }

            TodayUsageSnapshot(
                totalMillis = totalToday,
                appSummaries = summaries,
                hourlyBuckets = hourlyBuckets,
                weeklyTrend = weeklyTrend
            )
        }

    fun querySingleAppTodayMillis(packageName: String): Long {
        if (!hasUsageAccessPermission()) return 0L
        val usm = usageStatsManager ?: return 0L
        val now = System.currentTimeMillis()
        val dayStart = LockWindowPolicy.startOfDayMillis(now)
        val events = runCatching { usm.queryEvents(dayStart, now) }.getOrNull() ?: return 0L
        val event = UsageEvents.Event()
        var startedAt: Long? = null
        var total = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != packageName) continue
            val ts = event.timeStamp.coerceIn(dayStart, now)
            @Suppress("DEPRECATION")
            val isStart = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            @Suppress("DEPRECATION")
            val isStop = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && event.eventType == UsageEvents.Event.ACTIVITY_PAUSED)
            if (isStart && startedAt == null) {
                startedAt = ts
            } else if (isStop && startedAt != null) {
                total += (ts - startedAt).coerceAtLeast(0L)
                startedAt = null
            }
        }
        if (startedAt != null) {
            total += (now - startedAt).coerceIn(0L, 2 * 3_600_000L)
        }
        return total
    }

    private fun distributeAcrossHours(startMillis: Long, endMillis: Long, buckets: LongArray) {
        var cursor = startMillis
        val cal = Calendar.getInstance()
        while (cursor < endMillis) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val endOfHour = minOf(endMillis, cal.timeInMillis + 1L)
            buckets[hour] += (endOfHour - cursor).coerceAtLeast(0L)
            cursor = endOfHour
        }
    }

    private fun buildEmptySevenDays(now: Long): List<DailyTrendPoint> {
        val dayStart = LockWindowPolicy.startOfDayMillis(now)
        return (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = dayStart
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val start = cal.timeInMillis
            DailyTrendPoint(
                dateKey = LockWindowPolicy.dateKeyForMillis(start),
                dayLabel = LockWindowPolicy.shortWeekdayLabel(start, offset == 0),
                totalMillis = 0L,
                isToday = offset == 0
            )
        }
    }
}
