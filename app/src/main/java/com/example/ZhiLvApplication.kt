package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.ZhiLvRepository
import com.example.data.system.UsageStatsRepository

class ZhiLvApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val usageStatsRepository: UsageStatsRepository by lazy { UsageStatsRepository(this) }
    val repository: ZhiLvRepository by lazy {
        ZhiLvRepository(
            lockDao = database.lockDao(),
            preferences = preferences,
            usageStatsRepository = usageStatsRepository
        )
    }
}
