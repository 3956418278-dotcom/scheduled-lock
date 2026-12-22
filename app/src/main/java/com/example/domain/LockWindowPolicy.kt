package com.example.domain

import com.example.data.local.LockRuleEntity
import com.example.data.model.AppEnforcementStatus
import com.example.data.model.LockMode
import com.example.data.model.LockReason
import com.example.data.model.LockWindowState
import com.example.data.model.TimeWindow
import java.util.Calendar
import java.util.Locale

object LockWindowPolicy {
    const val UNLOCK_START_HOUR = 8
    const val UNLOCK_END_HOUR = 9

    fun isInsideUnlockWindow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return hour in UNLOCK_START_HOUR until UNLOCK_END_HOUR
    }

    fun nextMorningEightMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, UNLOCK_START_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun todayNineAmMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, UNLOCK_END_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun computeWindowState(
        nowMillis: Long = System.currentTimeMillis(),
        hasAnyArmedRule: Boolean
    ): LockWindowState {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val editable = hour in UNLOCK_START_HOUR until UNLOCK_END_HOUR
        val countdown = if (editable) {
            (todayNineAmMillis(nowMillis) - nowMillis).coerceAtLeast(0L)
        } else {
            (nextMorningEightMillis(nowMillis) - nowMillis).coerceAtLeast(0L)
        }
        return LockWindowState(
            isEditableNow = editable,
            countdownMillis = countdown,
            currentHour = hour,
            currentMinute = minute,
            hasAnyArmedRule = hasAnyArmedRule
        )
    }

    fun isInsideAnySchedule(
        windows: List<TimeWindow>,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (windows.isEmpty()) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return windows.any { w ->
            if (w.startMinute <= w.endMinute) {
                currentMinute in w.startMinute until w.endMinute
            } else {
                currentMinute >= w.startMinute || currentMinute < w.endMinute
            }
        }
    }

    fun evaluateAppLock(
        rule: LockRuleEntity,
        usedTodayMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): AppEnforcementStatus {
        if (!rule.isArmed) {
            return AppEnforcementStatus(false, null, false)
        }

        if (rule.lockedUntilEpochMillis > nowMillis) {
            val reason = if (rule.mode == LockMode.DURATION.name) {
                LockReason.QUOTA_EXCEEDED
            } else {
                LockReason.OUTSIDE_SCHEDULE
            }
            return AppEnforcementStatus(true, reason, false)
        }

        return when (rule.mode) {
            LockMode.DURATION.name -> {
                val limitMillis = rule.dailyLimitMinutes * 60_000L
                if (limitMillis > 0 && usedTodayMillis >= limitMillis) {
                    AppEnforcementStatus(true, LockReason.QUOTA_EXCEEDED, true)
                } else {
                    AppEnforcementStatus(false, null, false)
                }
            }
            LockMode.SCHEDULE.name -> {
                val windows = TimeWindow.parse(rule.timeWindowsSerialized)
                val allowed = isInsideAnySchedule(windows, nowMillis)
                if (!allowed) {
                    AppEnforcementStatus(true, LockReason.OUTSIDE_SCHEDULE, false)
                } else {
                    AppEnforcementStatus(false, null, false)
                }
            }
            else -> AppEnforcementStatus(false, null, false)
        }
    }

    fun formatDurationShort(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            totalMinutes > 0 -> "${totalMinutes}m"
            else -> "<1m"
        }
    }

    fun formatDurationCompact(millis: Long): String {
        if (millis <= 0L) return "0m"
        return formatDurationShort(millis)
    }

    fun formatCountdownHms(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val safe = ((minuteOfDay % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
    }

    fun dateKeyForMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun shortWeekdayLabel(millis: Long, isToday: Boolean): String {
        if (isToday) return "今"
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "一"
            Calendar.TUESDAY -> "二"
            Calendar.WEDNESDAY -> "三"
            Calendar.THURSDAY -> "四"
            Calendar.FRIDAY -> "五"
            Calendar.SATURDAY -> "六"
            Calendar.SUNDAY -> "日"
            else -> ""
        }
    }
}
