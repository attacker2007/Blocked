package com.blocked.app.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.blocked.app.MainActivity
import com.blocked.app.R
import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import com.blocked.app.data.repository.CloudSyncRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            EngineWatchdogWorker.schedule(context)
        }
    }
}

@HiltWorker
class EngineWatchdogWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val permissionHealthMonitor: PermissionHealthMonitor,
    private val preferencesRepository: BlockedPreferencesRepository,
    private val cloudSyncRepository: CloudSyncRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = preferencesRepository.current()
        if (prefs.onboardingCompleted && prefs.masterBlockingEnabled) {
            val health = permissionHealthMonitor.check()
            if (!health.accessibilityEnabled && health.notificationsGranted) {
                notifyPermissionRevoked()
            }
        }
        // Optional cloud sync never causes Worker failure or impacts offline blocking.
        if (prefs.cloudSyncEnabled) {
            runCatching { cloudSyncRepository.syncNow() }
        }
        return Result.success()
    }

    private fun notifyPermissionRevoked() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            ALERT_CHANNEL_ID,
            context.getString(R.string.alert_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        nm.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(context.getString(R.string.alert_accessibility_off_title))
            .setContentText(context.getString(R.string.alert_accessibility_off_body))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        nm.notify(ALERT_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val WORK_NAME = "blocked_engine_watchdog"
        private const val ALERT_CHANNEL_ID = "blocked_health_alerts"
        private const val ALERT_NOTIFICATION_ID = 4109

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<EngineWatchdogWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }
    }
}
