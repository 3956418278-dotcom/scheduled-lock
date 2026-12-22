package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LockDao {
    @Query("SELECT * FROM lock_rules ORDER BY isArmed DESC, appLabel ASC")
    fun observeAllRules(): Flow<List<LockRuleEntity>>

    @Query("SELECT * FROM lock_rules WHERE isArmed = 1")
    suspend fun getArmedRulesOnce(): List<LockRuleEntity>

    @Query("SELECT * FROM lock_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRule(packageName: String): LockRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: LockRuleEntity)

    @Query("UPDATE lock_rules SET lockedUntilEpochMillis = :untilMillis, updatedAt = :now WHERE packageName = :packageName")
    suspend fun markLockedUntil(packageName: String, untilMillis: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM lock_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)

    @Query("SELECT * FROM usage_records WHERE dateKey = :dateKey ORDER BY durationMillis DESC")
    fun observeUsageForDate(dateKey: String): Flow<List<UsageRecordEntity>>

    @Query("SELECT dateKey, SUM(durationMillis) as totalMillis FROM usage_records WHERE dateKey >= :sinceDateKey GROUP BY dateKey ORDER BY dateKey ASC")
    fun observeDailyTotalsSince(sinceDateKey: String): Flow<List<DailyTotalProjection>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsageRecords(records: List<UsageRecordEntity>)
}

data class DailyTotalProjection(
    val dateKey: String,
    val totalMillis: Long
)
