package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.LockBlockActivity
import com.example.MainActivity
import com.example.R
import com.example.ZhiLvApplication
import com.example.data.model.LockReason
import com.example.domain.LockWindowPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class UsageMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var lastAlertPackage: String? = null
    private var lastAlertTimeMillis: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopMonitoring()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildForegroundNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID_MONITOR,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIF_ID_MONITOR, notification)
            }
        }

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        if (monitorJob?.isActive == true) return
        val app = application as ZhiLvApplication
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager

        monitorJob = serviceScope.launch {
            while (isActive) {
                val interactive = powerManager?.isInteractive ?: true
                if (interactive && app.usageStatsRepository.hasUsageAccessPermission()) {
                    checkForegroundApp(app)
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun checkForegroundApp(app: ZhiLvApplication) {
        val foregroundPkg = app.usageStatsRepository.getCurrentForegroundPackage() ?: return
        if (foregroundPkg == packageName) return

        val armedRules = runCatching { app.database.lockDao().getArmedRulesOnce() }.getOrNull().orEmpty()
        val rule = armedRules.firstOrNull { it.packageName == foregroundPkg } ?: return

        val now = System.currentTimeMillis()
        val usedToday = app.usageStatsRepository.querySingleAppTodayMillis(foregroundPkg)
        val status = LockWindowPolicy.evaluateAppLock(rule, usedToday, now)

        if (status.isBlocked) {
            val reason = status.reason ?: LockReason.OUTSIDE_SCHEDULE
            if (status.shouldPersistUntilTomorrow) {
                val until = LockWindowPolicy.nextMorningEightMillis(now)
                app.database.lockDao().markLockedUntil(rule.packageName, until, now)
            }

            // Throttle repeated alerts for the same package within 4 seconds
            if (lastAlertPackage != foregroundPkg || now - lastAlertTimeMillis > 4_000L) {
                lastAlertPackage = foregroundPkg
                lastAlertTimeMillis = now
                triggerLockShield(rule.packageName, rule.appLabel, reason)
            }
        }
    }

    private fun triggerLockShield(targetPkg: String, appLabel: String, reason: LockReason) {
        val shieldIntent = Intent(this, LockBlockActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(LockBlockActivity.EXTRA_PACKAGE_NAME, targetPkg)
            putExtra(LockBlockActivity.EXTRA_APP_LABEL, appLabel)
            putExtra(LockBlockActivity.EXTRA_REASON, reason.name)
        }

        // High-priority notification with action targeting the lock shield
        val pendingIntent = PendingIntent.getActivity(
            this,
            targetPkg.hashCode(),
            shieldIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alertNotification = NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$appLabel 已锁定")
            .setContentText("${reason.title}，将在明日 08:00 解锁")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID_ALERT_BASE + (targetPkg.hashCode() and 0x0FFF), alertNotification)

        runCatching { startActivity(shieldIntent) }
    }

    private fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
    }

    private fun buildForegroundNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_MONITOR)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("lock")
            .setContentText("守护中")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            getString(R.string.monitor_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.monitor_channel_desc)
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERT,
            getString(R.string.alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.alert_channel_desc)
        }

        nm.createNotificationChannel(monitorChannel)
        nm.createNotificationChannel(alertChannel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopMonitoring()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.service.ACTION_START"
        const val ACTION_STOP = "com.example.service.ACTION_STOP"
        private const val CHANNEL_MONITOR = "zhilv_monitor_channel"
        private const val CHANNEL_ALERT = "zhilv_alert_channel"
        private const val NOTIF_ID_MONITOR = 1001
        private const val NOTIF_ID_ALERT_BASE = 2000
        private const val POLL_INTERVAL_MS = 2_000L

        fun start(context: Context) {
            val intent = Intent(context, UsageMonitorService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, UsageMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
