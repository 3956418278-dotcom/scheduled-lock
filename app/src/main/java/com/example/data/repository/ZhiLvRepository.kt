package com.example.data.repository

import android.graphics.Bitmap
import com.example.data.local.LockDao
import com.example.data.local.LockRuleEntity
import com.example.data.local.UsageRecordEntity
import com.example.data.model.InstalledAppInfo
import com.example.data.model.LockMode
import com.example.data.model.RuleDraft
import com.example.data.model.ThemePreference
import com.example.data.model.TimeWindow
import com.example.data.preferences.AppPreferences
import com.example.data.system.TodayUsageSnapshot
import com.example.data.system.UsageStatsRepository
import com.example.domain.LockWindowPolicy
import kotlinx.coroutines.flow.Flow

class ZhiLvRepository(
    private val lockDao: LockDao,
    private val preferences: AppPreferences,
    private val usageStatsRepository: UsageStatsRepository
) {
    val allRules: Flow<List<LockRuleEntity>> = lockDao.observeAllRules()
    val themePreference: Flow<ThemePreference> = preferences.themePreference
    val monitoringEnabled: Flow<Boolean> = preferences.monitoringEnabled
    val dailyTargetMinutes: Flow<Int> = preferences.dailyTargetMinutes

    fun hasUsageAccessPermission(): Boolean = usageStatsRepository.hasUsageAccessPermission()

    suspend fun getLaunchableApps(): List<InstalledAppInfo> = usageStatsRepository.getLaunchableApps()

    suspend fun loadAppIcon(packageName: String): Bitmap? = usageStatsRepository.loadAppIcon(packageName)

    suspend fun refreshAndPersistUsage(installedApps: List<InstalledAppInfo>): TodayUsageSnapshot {
        val snapshot = usageStatsRepository.queryTodayUsageSnapshot(installedApps)
        if (snapshot.appSummaries.isNotEmpty()) {
            val todayKey = LockWindowPolicy.dateKeyForMillis(System.currentTimeMillis())
            val entities = snapshot.appSummaries.values.map { summary ->
                UsageRecordEntity(
                    dateKey = todayKey,
                    packageName = summary.packageName,
                    appLabel = summary.appLabel,
                    durationMillis = summary.durationMillis,
                    launchCount = summary.launchCount
                )
            }
            lockDao.upsertUsageRecords(entities)

            val armedRules = lockDao.getArmedRulesOnce()
            val now = System.currentTimeMillis()
            val nextEightAm = LockWindowPolicy.nextMorningEightMillis(now)
            armedRules.forEach { rule ->
                val used = snapshot.appSummaries[rule.packageName]?.durationMillis ?: 0L
                val status = LockWindowPolicy.evaluateAppLock(rule, used, now)
                if (status.shouldPersistUntilTomorrow) {
                    lockDao.markLockedUntil(rule.packageName, nextEightAm, now)
                }
            }
        }
        return snapshot
    }

    suspend fun canModifyRulesNow(): Boolean {
        val armed = lockDao.getArmedRulesOnce()
        return armed.isEmpty() || LockWindowPolicy.isInsideUnlockWindow()
    }

    suspend fun saveRule(
        packageName: String,
        appLabel: String,
        mode: LockMode,
        dailyLimitMinutes: Int,
        timeWindows: List<TimeWindow>,
        armImmediately: Boolean
    ): Result<Unit> {
        if (!canModifyRulesNow()) {
            return Result.failure(IllegalStateException("08:00–09:00 可改"))
        }
        val now = System.currentTimeMillis()
        val existing = lockDao.getRule(packageName)
        val entity = LockRuleEntity(
            packageName = packageName,
            appLabel = appLabel,
            mode = mode.name,
            dailyLimitMinutes = dailyLimitMinutes.coerceIn(5, 360),
            timeWindowsSerialized = TimeWindow.serialize(timeWindows),
            isArmed = armImmediately || (existing?.isArmed == true),
            lockedUntilEpochMillis = existing?.lockedUntilEpochMillis ?: 0L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        lockDao.upsertRule(entity)
        return Result.success(Unit)
    }

    suspend fun saveRulesBatch(drafts: List<RuleDraft>): Result<Int> {
        if (!canModifyRulesNow()) {
            return Result.failure(IllegalStateException("08:00–09:00 可改"))
        }
        val now = System.currentTimeMillis()
        drafts.forEach { draft ->
            val existing = lockDao.getRule(draft.packageName)
            lockDao.upsertRule(
                LockRuleEntity(
                    packageName = draft.packageName,
                    appLabel = draft.appLabel,
                    mode = draft.mode.name,
                    dailyLimitMinutes = draft.dailyLimitMinutes.coerceIn(5, 360),
                    timeWindowsSerialized = TimeWindow.serialize(draft.timeWindows),
                    isArmed = true,
                    lockedUntilEpochMillis = existing?.lockedUntilEpochMillis ?: 0L,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
        }
        return Result.success(drafts.size)
    }

    suspend fun removeRule(packageName: String): Result<Unit> {
        if (!canModifyRulesNow()) {
            return Result.failure(IllegalStateException("08:00–09:00 可改"))
        }
        lockDao.deleteRule(packageName)
        return Result.success(Unit)
    }

    suspend fun setThemePreference(theme: ThemePreference) = preferences.setThemePreference(theme)

    suspend fun setMonitoringEnabled(enabled: Boolean) = preferences.setMonitoringEnabled(enabled)

    suspend fun setDailyTargetMinutes(minutes: Int) = preferences.setDailyTargetMinutes(minutes)
}
