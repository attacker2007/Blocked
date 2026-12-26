package com.blocked.app.engine

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class PermissionHealth(
    val accessibilityEnabled: Boolean,
    val accessibilityServiceConnected: Boolean = accessibilityEnabled,
    val usageAccessGranted: Boolean,
    val vpnConsentGranted: Boolean,
    val notificationsGranted: Boolean,
    val batteryOptimizationIgnored: Boolean,
) {
    val accessibilityNeedsReconnect: Boolean get() = accessibilityEnabled && !accessibilityServiceConnected
    val coreBlockingReady: Boolean get() = accessibilityEnabled && accessibilityServiceConnected
}

@Singleton
class PermissionHealthMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun check(): PermissionHealth {
        val enabled = isAccessibilityServiceEnabled()
        val connected = enabled && isAccessibilityServiceConnected()
        return PermissionHealth(
            accessibilityEnabled = enabled,
            accessibilityServiceConnected = connected,
            usageAccessGranted = isUsageAccessGranted(),
            vpnConsentGranted = isVpnPrepared(),
            notificationsGranted = areNotificationsGranted(),
            batteryOptimizationIgnored = isBatteryOptimizationIgnored(),
        )
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(context, BlockedAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    /**
     * Distinguishes "toggled ON in Settings" from "actually bound & alive" — critical on
     * OEMs like Xiaomi HyperOS/MIUI that may kill the service process and leave it crashed/unbound.
     */
    fun isAccessibilityServiceConnected(): Boolean {
        if (BlockedAccessibilityService.isConnected.value) return true
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        val running = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return running.any { info ->
            val svc = info.resolveInfo?.serviceInfo ?: return@any false
            svc.packageName == context.packageName &&
                svc.name == BlockedAccessibilityService::class.java.name
        }
    }

    fun isUsageAccessGranted(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isVpnPrepared(): Boolean = VpnService.prepare(context) == null

    fun areNotificationsGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun usageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun batteryOptimizationIntent(): Intent =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsIntent(): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
