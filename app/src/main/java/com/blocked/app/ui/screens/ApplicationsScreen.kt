package com.blocked.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.data.repository.InstalledAppInfo
import com.blocked.app.data.repository.InstalledAppsRepository
import com.blocked.app.ui.components.BlockedCard
import com.blocked.app.ui.components.EmptyStatePanel
import com.blocked.app.ui.components.StatusPill
import com.blocked.app.ui.components.label
import com.blocked.app.ui.theme.LocalBlockedColors
import com.blocked.engine.evaluator.TimerMilestoneHelper
import com.blocked.engine.model.BlockingRule
import kotlin.math.roundToInt

@Composable
fun ApplicationsScreen(
    apps: List<InstalledAppInfo>,
    loading: Boolean,
    rules: List<BlockingRule>,
    appsRepository: InstalledAppsRepository,
    onToggleIncludeSystem: (Boolean) -> Unit,
    onOpenYouTubeConfig: () -> Unit,
    onOpenAppConfig: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=Supported, 2=Configured, 3=System
    val rulesByPackage = remember(rules) { rules.groupBy { it.targetPackage } }
    val semantic = LocalBlockedColors.current

    val filtered = remember(apps, query, filterIndex, rulesByPackage) {
        apps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val matchesFilter = when (filterIndex) {
                1 -> app.supportsFeatureBlocking || app.isBrowser
                2 -> !rulesByPackage[app.packageName].isNullOrEmpty()
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.apps_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.apps_search_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(
                0 to R.string.apps_filter_all,
                1 to R.string.apps_filter_supported,
                2 to R.string.apps_filter_configured,
                3 to R.string.apps_filter_system,
            )
            items(filters) { (index, labelRes) ->
                FilterChip(
                    selected = filterIndex == index,
                    onClick = {
                        filterIndex = index
                        onToggleIncludeSystem(index == 3)
                    },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            filtered.isEmpty() -> {
                EmptyStatePanel(
                    icon = Icons.Rounded.Apps,
                    title = stringResource(R.string.apps_empty),
                    body = "",
                )
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val count = rulesByPackage[app.packageName]?.size ?: 0
                        BlockedCard(
                            modifier = Modifier.clickable {
                                if (app.packageName == "com.google.android.youtube") {
                                    onOpenYouTubeConfig()
                                } else {
                                    onOpenAppConfig(app.packageName)
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIconBitmap(
                                    packageName = app.packageName,
                                    repository = appsRepository,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (app.versionName.isNotBlank()) {
                                            "${app.packageName} • ${stringResource(R.string.apps_version_fmt, app.versionName)}"
                                        } else {
                                            app.packageName
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (app.supportsFeatureBlocking) {
                                            StatusPill(
                                                text = stringResource(R.string.apps_badge_feature_ready),
                                                containerColor = semantic.successContainer,
                                                contentColor = semantic.onSuccessContainer,
                                            )
                                        }
                                        if (count > 0) {
                                            StatusPill(
                                                text = stringResource(R.string.apps_badge_rules_count, count),
                                                containerColor = semantic.infoContainer,
                                                contentColor = semantic.onInfoContainer,
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppConfigScreen(
    packageName: String,
    appInfo: InstalledAppInfo?,
    rules: List<BlockingRule>,
    usedSecondsByRuleId: Map<String, Int>,
    onQuickSetTimer: (String, String, Int) -> Unit,
    onQuickBlockApp: (String, String) -> Unit,
    onResetTimerToday: (String) -> Unit,
    onEditRule: (String) -> Unit,
    onCreateRuleForApp: (String, String) -> Unit,
    onBack: () -> Unit,
) {
    val label = appInfo?.label ?: packageName
    val semantic = LocalBlockedColors.current
    var timerMinutes by remember { mutableIntStateOf(15) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(label) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (appInfo?.isBrowser == true) {
                item {
                    BlockedCard(containerColor = semantic.infoContainer) {
                        Text(
                            text = stringResource(R.string.app_cfg_browser_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onInfoContainer,
                        )
                    }
                }
            }
            item {
                BlockedCard {
                    Text(
                        text = stringResource(R.string.app_cfg_quick_timer_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.app_cfg_quick_timer_sub, label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(5, 15, 30, 45, 60)) { preset ->
                            FilterChip(
                                selected = timerMinutes == preset,
                                onClick = { timerMinutes = preset },
                                label = { Text(stringResource(R.string.minutes_short, preset)) },
                            )
                        }
                    }
                    Slider(
                        value = timerMinutes.toFloat(),
                        onValueChange = { timerMinutes = it.roundToInt() },
                        valueRange = 1f..120f,
                    )
                    Button(
                        onClick = { onQuickSetTimer(packageName, label, timerMinutes) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_cfg_set_timer_btn, timerMinutes))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onQuickBlockApp(packageName, label) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_cfg_block_app_btn))
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { onCreateRuleForApp(packageName, label) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.app_cfg_add_rule, label))
                }
            }
            item {
                Text(
                    text = stringResource(R.string.app_cfg_existing_rules),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (rules.isEmpty()) {
                item {
                    BlockedCard {
                        Text(
                            text = stringResource(R.string.app_cfg_no_rules),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(rules, key = { it.id }) { rule ->
                    val usedSec = usedSecondsByRuleId[rule.id] ?: 0
                    BlockedCard(modifier = Modifier.clickable { onEditRule(rule.id) }) {
                        Text(rule.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            rule.targetFeature.label(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (rule.dailyAllowance.enabled && rule.dailyAllowance.limitSeconds > 0) {
                            val remaining = (rule.dailyAllowance.limitSeconds - usedSec).coerceAtLeast(0)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.timer_used_of_limit,
                                    TimerMilestoneHelper.formatDuration(usedSec),
                                    TimerMilestoneHelper.formatDuration(rule.dailyAllowance.limitSeconds),
                                    TimerMilestoneHelper.formatDuration(remaining),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (usedSec > 0) {
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(onClick = { onResetTimerToday(rule.id) }) {
                                    Text(stringResource(R.string.timer_reset_today))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconBitmap(
    packageName: String,
    repository: InstalledAppsRepository,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(packageName) {
        repository.loadAppIcon(packageName)?.let { drawableToBitmap(it, 96) }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = modifier,
        )
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bmp
}
