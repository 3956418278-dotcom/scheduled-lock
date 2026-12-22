package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lock_rules")
data class LockRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val mode: String, // "SCHEDULE" or "DURATION"
    val dailyLimitMinutes: Int,
    val timeWindowsSerialized: String, // e.g. "540-630,1140-1260"
    val isArmed: Boolean,
    val lockedUntilEpochMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
