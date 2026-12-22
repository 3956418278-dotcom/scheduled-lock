package com.example.data.local

import androidx.room.Entity

@Entity(
    tableName = "usage_records",
    primaryKeys = ["dateKey", "packageName"]
)
data class UsageRecordEntity(
    val dateKey: String,
    val packageName: String,
    val appLabel: String,
    val durationMillis: Long,
    val launchCount: Int,
    val updatedAt: Long = System.currentTimeMillis()
)
