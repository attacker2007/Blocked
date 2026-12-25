package com.blocked.app.engine

import android.app.usage.UsageStatsManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

data class AppDailyUsage(
    val packageName: String,
    val totalForegroundMillis: Long,
)

sealed interface UsageQueryResult {
    data object PermissionRequired : UsageQueryResult
    data class Success(val items: List<AppDailyUsage>) : UsageQueryResult
}

@Singleton
class UsageStatsMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionHealthMonitor: PermissionHealthMonitor,
) {
    suspend fun getTodayAppUsage(): UsageQueryResult = withContext(Dispatchers.IO) {
        if (!permissionHealthMonitor.isUsageAccessGranted()) {
            return@withContext UsageQueryResult.PermissionRequired
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext UsageQueryResult.Success(emptyList())

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val endMs = System.currentTimeMillis()

        val aggregated = usm.queryAndAggregateUsageStats(startMs, endMs)
        val items = aggregated.values
            .asSequence()
            .filter { it.totalTimeInForeground >= 60_000L && it.packageName != context.packageName }
            .map { AppDailyUsage(it.packageName, it.totalTimeInForeground) }
            .sortedByDescending { it.totalForegroundMillis }
            .take(15)
            .toList()

        UsageQueryResult.Success(items)
    }

    suspend fun getTodayForegroundSecondsForPackage(packageName: String): Int =
        withContext(Dispatchers.IO) {
            if (!permissionHealthMonitor.isUsageAccessGranted()) return@withContext 0
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext 0
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val stats = usm.queryAndAggregateUsageStats(cal.timeInMillis, System.currentTimeMillis())
            ((stats[packageName]?.totalTimeInForeground ?: 0L) / 1000L).toInt()
        }
}
