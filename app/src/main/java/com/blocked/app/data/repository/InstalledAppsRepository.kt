package com.blocked.app.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val isBrowser: Boolean,
    val supportsFeatureBlocking: Boolean,
)

@Singleton
class InstalledAppsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val pm: PackageManager get() = context.packageManager

    /**
     * Queries user-launchable applications via scoped `<queries>` launcher intent
     * (no `QUERY_ALL_PACKAGES` permission required).
     */
    suspend fun loadInstalledApps(includeSystem: Boolean = false): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val seenPackages = LinkedHashMap<String, ApplicationInfo>()
            for (resolveInfo in resolved) {
                val appInfo = resolveInfo.activityInfo?.applicationInfo ?: continue
                if (appInfo.packageName == context.packageName) continue
                seenPackages.putIfAbsent(appInfo.packageName, appInfo)
            }

            // Ensure flagship supported apps remain discoverable even if launcher category differs.
            for (pkg in FEATURE_SUPPORTED_PACKAGES) {
                if (pkg !in seenPackages) {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                        } else {
                            @Suppress("DEPRECATION")
                            pm.getApplicationInfo(pkg, 0)
                        }
                    }.getOrNull()?.let { seenPackages[pkg] = it }
                }
            }

            seenPackages.values
                .asSequence()
                .filter {
                    includeSystem ||
                        (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 ||
                        it.packageName in FEATURE_SUPPORTED_PACKAGES ||
                        it.packageName in KNOWN_BROWSERS
                }
                .map { info -> toInstalledAppInfo(info) }
                .sortedWith(
                    compareByDescending<InstalledAppInfo> { it.supportsFeatureBlocking }
                        .thenBy { it.label.lowercase() },
                )
                .toList()
        }

    suspend fun getAppInfo(packageName: String): InstalledAppInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            toInstalledAppInfo(info)
        }.getOrNull()
    }

    fun loadAppIcon(packageName: String): Drawable? = runCatching {
        pm.getApplicationIcon(packageName)
    }.getOrNull()

    private fun toInstalledAppInfo(info: ApplicationInfo): InstalledAppInfo {
        val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(info.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(info.packageName, 0)
            }
        }.getOrNull()

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo?.longVersionCode ?: 0L
        } else {
            @Suppress("DEPRECATION")
            pkgInfo?.versionCode?.toLong() ?: 0L
        }

        return InstalledAppInfo(
            packageName = info.packageName,
            label = label,
            versionName = pkgInfo?.versionName.orEmpty(),
            versionCode = versionCode,
            isSystemApp = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            isBrowser = info.packageName in KNOWN_BROWSERS,
            supportsFeatureBlocking = info.packageName in FEATURE_SUPPORTED_PACKAGES,
        )
    }

    companion object {
        val FEATURE_SUPPORTED_PACKAGES = setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.reddit.frontpage",
        )
        val KNOWN_BROWSERS = setOf(
            "com.android.chrome",
            "com.brave.browser",
            "org.mozilla.firefox",
            "com.microsoft.emmx",
            "com.sec.android.app.sbrowser",
            "com.opera.browser",
            "com.duckduckgo.mobile.android",
        )
    }
}
