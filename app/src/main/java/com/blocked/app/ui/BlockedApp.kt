package com.blocked.app.ui

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.blocked.app.R
import com.blocked.app.ui.screens.AnalyticsScreen
import com.blocked.app.ui.screens.AppConfigScreen
import com.blocked.app.ui.screens.ApplicationsScreen
import com.blocked.app.ui.screens.HomeDashboardScreen
import com.blocked.app.ui.screens.OnboardingScreen
import com.blocked.app.ui.screens.RuleEditorScreen
import com.blocked.app.ui.screens.RulesScreen
import com.blocked.app.ui.screens.SettingsScreen
import com.blocked.app.ui.screens.TemplatesScreen
import com.blocked.app.ui.screens.YouTubeConfigScreen
import com.blocked.app.ui.theme.BlockedTheme
import com.blocked.app.ui.viewmodel.BlockedViewModel
import com.blocked.engine.model.TargetFeature
import java.net.URLDecoder
import java.net.URLEncoder

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

private val bottomTabs = listOf(
    NavTab("home", R.string.nav_home, Icons.Rounded.Dashboard),
    NavTab("apps", R.string.nav_apps, Icons.Rounded.Apps),
    NavTab("rules", R.string.nav_rules, Icons.Rounded.Rule),
    NavTab("templates", R.string.nav_templates, Icons.Rounded.Style),
    NavTab("analytics", R.string.nav_analytics, Icons.Rounded.BarChart),
    NavTab("settings", R.string.nav_settings, Icons.Rounded.Settings),
)

@Composable
fun BlockedApp(
    viewModel: BlockedViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val health by viewModel.permissionHealth.collectAsStateWithLifecycle()
    val vpnRunning by viewModel.vpnRunning.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val appsLoading by viewModel.appsLoading.collectAsStateWithLifecycle()
    val usageResult by viewModel.usageQueryResult.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEnvironment()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.toggleVpn(true)
        }
    }

    val exportBackupLauncher: (String) -> Unit = { jsonText ->
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "blocked-rules-backup.json")
            putExtra(Intent.EXTRA_TEXT, jsonText)
        }
        context.startActivity(Intent.createChooser(share, context.getString(R.string.settings_export_backup)))
    }

    BlockedTheme(themeMode = state.preferences.themeMode) {
        if (!state.preferences.onboardingCompleted) {
            OnboardingScreen(
                health = health,
                onAcceptDisclosures = viewModel::acceptDisclosures,
                onRequestAccessibility = { context.startActivity(viewModel.healthMonitor.accessibilitySettingsIntent()) },
                onRequestUsageAccess = { context.startActivity(viewModel.healthMonitor.usageAccessSettingsIntent()) },
                onEnableYouTubeShorts = { viewModel.ensureYouTubeShortsRule() },
                onFinish = viewModel::completeOnboarding,
            )
            return@BlockedTheme
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        val showBottomBar = bottomTabs.any { it.route == currentRoute }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        bottomTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeDashboardScreen(
                            state = state,
                            health = health,
                            onToggleMaster = viewModel::setMasterBlockingEnabled,
                            onToggleRule = viewModel::setRuleEnabled,
                            onOpenPermissions = { navController.navigate("settings") },
                            onOpenYouTubeConfig = { navController.navigate("youtube_config") },
                            onOpenRuleEditor = { id ->
                                if (id == null) navController.navigate("rule_editor/new")
                                else navController.navigate("rule_editor/$id")
                            },
                            onOpenTemplates = { navController.navigate("templates") },
                        )
                    }

                    composable("apps") {
                        ApplicationsScreen(
                            apps = installedApps,
                            loading = appsLoading,
                            rules = state.rules,
                            appsRepository = viewModel.appsRepo,
                            onToggleIncludeSystem = { include -> viewModel.loadInstalledApps(include) },
                            onOpenYouTubeConfig = { navController.navigate("youtube_config") },
                            onOpenAppConfig = { pkg ->
                                val encoded = URLEncoder.encode(pkg, "UTF-8")
                                navController.navigate("app_config/$encoded")
                            },
                        )
                    }

                    composable("youtube_config") {
                        val ytApp = installedApps.firstOrNull { it.packageName == "com.google.android.youtube" }
                        val ytRule = state.youtubeShortsRule
                        val usedSec = state.todayFeatureUsage
                            .firstOrNull { it.ruleId == ytRule?.id || it.featureType == TargetFeature.YOUTUBE_SHORTS.name }
                            ?.measuredSeconds ?: 0
                        YouTubeConfigScreen(
                            existingRule = ytRule,
                            youtubeAppInfo = ytApp,
                            usedSecondsToday = usedSec,
                            onResetTimerToday = viewModel::resetRuleTimerToday,
                            onSave = { viewModel.saveRule(it) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(
                        route = "app_config/{pkg}",
                        arguments = listOf(navArgument("pkg") { type = NavType.StringType }),
                    ) { backStack ->
                        val pkg = URLDecoder.decode(backStack.arguments?.getString("pkg").orEmpty(), "UTF-8")
                        val info = installedApps.firstOrNull { it.packageName == pkg }
                        val appRules = state.rules.filter { it.targetPackage == pkg }
                        val usedMap = state.todayFeatureUsage.associate { it.ruleId to it.measuredSeconds }
                        AppConfigScreen(
                            packageName = pkg,
                            appInfo = info,
                            rules = appRules,
                            usedSecondsByRuleId = usedMap,
                            onQuickSetTimer = viewModel::upsertAppQuickTimer,
                            onQuickBlockApp = viewModel::upsertAppWholeBlock,
                            onResetTimerToday = viewModel::resetRuleTimerToday,
                            onEditRule = { id -> navController.navigate("rule_editor/$id") },
                            onCreateRuleForApp = { p, label ->
                                val encPkg = URLEncoder.encode(p, "UTF-8")
                                val encName = URLEncoder.encode(label, "UTF-8")
                                navController.navigate("rule_editor/new?pkg=$encPkg&name=$encName")
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable("rules") {
                        val usedMap = state.todayFeatureUsage.associate { it.ruleId to it.measuredSeconds }
                        RulesScreen(
                            rules = state.rules,
                            usedSecondsByRuleId = usedMap,
                            onToggleRule = viewModel::setRuleEnabled,
                            onEditRule = { id -> navController.navigate("rule_editor/$id") },
                            onCreateRule = { navController.navigate("rule_editor/new") },
                        )
                    }

                    composable(
                        route = "rule_editor/{ruleId}?pkg={pkg}&name={name}",
                        arguments = listOf(
                            navArgument("ruleId") { type = NavType.StringType },
                            navArgument("pkg") { type = NavType.StringType; defaultValue = "" },
                            navArgument("name") { type = NavType.StringType; defaultValue = "" },
                        ),
                    ) { backStack ->
                        val ruleId = backStack.arguments?.getString("ruleId").orEmpty()
                        val pkgArg = backStack.arguments?.getString("pkg").orEmpty()
                            .takeIf { it.isNotBlank() }?.let { URLDecoder.decode(it, "UTF-8") }
                        val nameArg = backStack.arguments?.getString("name").orEmpty()
                            .takeIf { it.isNotBlank() }?.let { URLDecoder.decode(it, "UTF-8") }
                        val existing = if (ruleId == "new") null else state.rules.firstOrNull { it.id == ruleId }
                        val freshId = remember(ruleId) { viewModel.newRuleId() }
                        RuleEditorScreen(
                            existingRule = existing,
                            prefillPackage = pkgArg,
                            prefillName = nameArg,
                            newRuleId = freshId,
                            onSave = { viewModel.saveRule(it) },
                            onDelete = { viewModel.deleteRule(it) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable("templates") {
                        TemplatesScreen(
                            onUseTemplate = { tpl ->
                                val created = viewModel.createFromTemplate(tpl)
                                if (created.targetFeature == TargetFeature.YOUTUBE_SHORTS) {
                                    navController.navigate("youtube_config")
                                } else {
                                    navController.navigate("rule_editor/${created.id}")
                                }
                            },
                        )
                    }

                    composable("analytics") {
                        AnalyticsScreen(
                            state = state,
                            usageResult = usageResult,
                            onRequestUsageAccess = {
                                context.startActivity(viewModel.healthMonitor.usageAccessSettingsIntent())
                            },
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            prefs = state.preferences,
                            health = health,
                            vpnRunning = vpnRunning,
                            onToggleMaster = viewModel::setMasterBlockingEnabled,
                            onOpenAccessibilitySettings = {
                                context.startActivity(viewModel.healthMonitor.accessibilitySettingsIntent())
                            },
                            onOpenUsageSettings = {
                                context.startActivity(viewModel.healthMonitor.usageAccessSettingsIntent())
                            },
                            onOpenBatterySettings = {
                                context.startActivity(viewModel.healthMonitor.batteryOptimizationIntent())
                            },
                            onOpenAppInfo = {
                                context.startActivity(viewModel.healthMonitor.appDetailsIntent())
                            },
                            onToggleVpn = { enable ->
                                if (enable) {
                                    val prepareIntent = VpnService.prepare(context)
                                    if (prepareIntent != null) {
                                        vpnPermissionLauncher.launch(prepareIntent)
                                    } else {
                                        viewModel.toggleVpn(true)
                                    }
                                } else {
                                    viewModel.toggleVpn(false)
                                }
                            },
                            onSetTheme = viewModel::setThemeMode,
                            onSetLanguage = viewModel::setAppLanguage,
                            onSetEstimatedMinutes = viewModel::setEstimatedMinutesPerShort,
                            onExportBackup = { viewModel.exportBackup(exportBackupLauncher) },
                            onImportBackup = viewModel::importBackup,
                            onWipeAllData = viewModel::wipeAllLocalData,
                            onConfigureParentalMode = viewModel::configureParentalMode,
                            onSaveCloudConfig = viewModel::saveCloudSyncConfig,
                            onSyncCloudNow = viewModel::syncCloudNow,
                        )
                    }
                }
            }
        }
    }
}
