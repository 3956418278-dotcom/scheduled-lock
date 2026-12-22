package com.example.data.model

enum class LockMode(val label: String) {
    SCHEDULE("定时"),
    DURATION("时长")
}

enum class ThemePreference(val label: String) {
    SYSTEM("系统"),
    LIGHT("浅色"),
    DARK("深色")
}

enum class LockReason(val title: String) {
    OUTSIDE_SCHEDULE("非开放时段"),
    QUOTA_EXCEEDED("已达上限")
}

enum class RuleFilter(val label: String) {
    ALL("全部"),
    LOCKED("已锁"),
    SCHEDULE("定时"),
    DURATION("时长")
}

enum class InsightPeriod(val label: String) {
    TODAY("今日"),
    WEEK("七日")
}

enum class RingMode(val label: String) {
    QUOTA("受限"),
    DEVICE("整机")
}

data class TimeWindow(
    val startMinute: Int, // 0..1439
    val endMinute: Int    // 0..1439
) {
    fun format(): String = "${formatMin(startMinute)}–${formatMin(endMinute)}"

    companion object {
        private fun formatMin(m: Int): String {
            val safe = ((m % 1440) + 1440) % 1440
            return String.format(java.util.Locale.US, "%02d:%02d", safe / 60, safe % 60)
        }

        fun serialize(windows: List<TimeWindow>): String {
            return windows
                .filter { it.startMinute != it.endMinute }
                .joinToString(",") { "${it.startMinute.coerceIn(0, 1439)}-${it.endMinute.coerceIn(0, 1439)}" }
        }

        fun parse(raw: String): List<TimeWindow> {
            if (raw.isBlank()) return emptyList()
            return raw.split(",").mapNotNull { token ->
                val parts = token.trim().split("-")
                if (parts.size != 2) return@mapNotNull null
                val s = parts[0].toIntOrNull() ?: return@mapNotNull null
                val e = parts[1].toIntOrNull() ?: return@mapNotNull null
                if (s == e) return@mapNotNull null
                TimeWindow(s.coerceIn(0, 1439), e.coerceIn(0, 1439))
            }
        }
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val appLabel: String
)

data class HourlyUsagePoint(
    val hour: Int,
    val durationMillis: Long
)

data class DailyTrendPoint(
    val dateKey: String,
    val dayLabel: String,
    val totalMillis: Long,
    val isToday: Boolean
)

data class AppUsageSummary(
    val packageName: String,
    val appLabel: String,
    val durationMillis: Long,
    val launchCount: Int = 0
)

data class LockWindowState(
    val isEditableNow: Boolean,
    val countdownMillis: Long,
    val currentHour: Int,
    val currentMinute: Int,
    val hasAnyArmedRule: Boolean
) {
    val canModifyRules: Boolean
        get() = isEditableNow || !hasAnyArmedRule
}

data class AppRuleItem(
    val packageName: String,
    val appLabel: String,
    val usedTodayMillis: Long,
    val launchCountToday: Int,
    val hasRule: Boolean,
    val mode: LockMode,
    val dailyLimitMinutes: Int,
    val timeWindows: List<TimeWindow>,
    val isArmed: Boolean,
    val lockedUntilEpochMillis: Long,
    val isCurrentlyBlocked: Boolean,
    val lockReason: LockReason?
) {
    fun shortRuleSummary(): String {
        return when (mode) {
            LockMode.DURATION -> "${dailyLimitMinutes}m"
            LockMode.SCHEDULE -> when (timeWindows.size) {
                0 -> "全天锁"
                1 -> timeWindows[0].format()
                else -> "${timeWindows.size}段"
            }
        }
    }
}

data class AppEnforcementStatus(
    val isBlocked: Boolean,
    val reason: LockReason?,
    val shouldPersistUntilTomorrow: Boolean
)

data class RuleDraft(
    val packageName: String,
    val appLabel: String,
    val mode: LockMode,
    val dailyLimitMinutes: Int,
    val timeWindows: List<TimeWindow>
)
