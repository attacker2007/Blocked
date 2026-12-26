package com.blocked.app.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayDisabled
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.data.local.prefs.ParentalModeRole
import com.blocked.app.data.local.prefs.ThemeMode
import com.blocked.app.engine.PermissionHealth
import com.blocked.app.ui.components.BlockedCard
import com.blocked.app.ui.components.EmptyStatePanel
import com.blocked.app.ui.components.HelpInfoButton
import com.blocked.app.ui.components.SectionHeader
import com.blocked.app.ui.components.StatusPill
import com.blocked.app.ui.components.label
import com.blocked.app.ui.theme.BlockedTheme
import com.blocked.app.ui.theme.LocalBlockedColors
import com.blocked.app.ui.viewmodel.DashboardUiState
import com.blocked.engine.evaluator.TimerMilestoneHelper
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.TargetFeature

@Composable
fun HomeDashboardScreen(
    state: DashboardUiState,
    health: PermissionHealth,
    onToggleMaster: (Boolean) -> Unit,
    onToggleRule: (String, Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenYouTubeConfig: () -> Unit,
    onOpenRuleEditor: (String?) -> Unit,
    onOpenTemplates: () -> Unit,
) {
    val semantic = LocalBlockedColors.current
    val masterOn = state.preferences.masterBlockingEnabled
    val needsSetup = !health.accessibilityEnabled
    val needsReconnect = health.accessibilityNeedsReconnect

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenRuleEditor(null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_rule))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.preferences.parentalModeRole != ParentalModeRole.SELF_CONTROL) {
                item {
                    val roleLabel = stringResource(
                        when (state.preferences.parentalModeRole) {
                            ParentalModeRole.PARENT -> R.string.role_parent
                            ParentalModeRole.CHILD -> R.string.role_child
                            ParentalModeRole.SELF_CONTROL -> R.string.role_self
                        },
                    )
                    BlockedCard(containerColor = semantic.infoContainer) {
                        Text(
                            text = stringResource(R.string.home_parental_banner, roleLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onInfoContainer,
                        )
                    }
                }
            }

            // Engine Status Hero Card
            item {
                val (bg, fg, title, subtitle, icon) = when {
                    needsSetup -> HeroMeta(
                        semantic.warningContainer,
                        semantic.onWarningContainer,
                        stringResource(R.string.home_engine_needs_setup),
                        stringResource(R.string.home_engine_needs_setup_sub),
                        Icons.Rounded.Warning,
                    )
                    needsReconnect -> HeroMeta(
                        semantic.warningContainer,
                        semantic.onWarningContainer,
                        stringResource(R.string.home_engine_disconnected),
                        stringResource(R.string.home_engine_disconnected_sub),
                        Icons.Rounded.Warning,
                    )
                    masterOn -> HeroMeta(
                        semantic.successContainer,
                        semantic.onSuccessContainer,
                        stringResource(R.string.home_engine_active),
                        stringResource(R.string.home_engine_active_sub, state.activeRulesCount),
                        Icons.Rounded.Shield,
                    )
                    else -> HeroMeta(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        stringResource(R.string.home_engine_paused),
                        stringResource(R.string.home_engine_paused_sub),
                        Icons.Rounded.Shield,
                    )
                }
                BlockedCard(containerColor = bg) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(text = title, style = MaterialTheme.typography.titleMedium, color = fg)
                                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.85f))
                            }
                        }
                        if (!needsSetup && !needsReconnect) {
                            Switch(checked = masterOn, onCheckedChange = onToggleMaster)
                        }
                    }
                    if (needsSetup || needsReconnect) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onOpenPermissions) {
                            Text(
                                stringResource(
                                    if (needsReconnect) R.string.status_reconnect else R.string.action_open_settings,
                                ),
                            )
                        }
                    }
                }
            }

            // Metrics Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricCard(
                        label = stringResource(R.string.home_stat_active_rules),
                        value = state.activeRulesCount.toString(),
                        badge = stringResource(R.string.badge_measured),
                        isEstimated = false,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = stringResource(R.string.home_stat_attempts_today),
                        value = state.blockedToday.toString(),
                        badge = stringResource(R.string.badge_measured),
                        isEstimated = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                MetricCard(
                    label = stringResource(R.string.home_stat_time_saved),
                    value = stringResource(R.string.minutes_short, state.estimatedMinutesSavedToday),
                    badge = stringResource(R.string.badge_estimated),
                    isEstimated = true,
                    footnote = stringResource(R.string.home_est_note, state.preferences.estimatedMinutesPerShortBlock),
                    helpTitle = stringResource(R.string.help_time_saved_title),
                    helpDescription = stringResource(R.string.help_time_saved_body),
                )
            }

            // Flagship YouTube Shorts Card
            item {
                BlockedCard(modifier = Modifier.clickable { onOpenYouTubeConfig() }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.PlayDisabled,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.home_yt_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.home_yt_card_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        val ytActive = state.youtubeShortsRule?.isEnabled == true
                        StatusPill(
                            text = stringResource(if (ytActive) R.string.status_active else R.string.home_yt_configure),
                            containerColor = if (ytActive) semantic.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (ytActive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Active Rules Section
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = stringResource(R.string.home_section_active_rules))
            }

            if (state.rules.isEmpty()) {
                item {
                    BlockedCard {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Shield,
                            title = stringResource(R.string.home_empty_rules_title),
                            body = stringResource(R.string.home_empty_rules_body),
                            action = {
                                OutlinedButton(onClick = onOpenTemplates) {
                                    Text(stringResource(R.string.home_quick_templates))
                                }
                            },
                        )
                    }
                }
            } else {
                items(state.rules.take(5), key = { it.id }) { rule ->
                    BlockedCard(modifier = Modifier.clickable { onOpenRuleEditor(rule.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = rule.targetFeature.label(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (rule.dailyAllowance.enabled && rule.dailyAllowance.limitSeconds > 0) {
                                    val used = state.todayFeatureUsage.firstOrNull { it.ruleId == rule.id }?.measuredSeconds ?: 0
                                    val remaining = (rule.dailyAllowance.limitSeconds - used).coerceAtLeast(0)
                                    Spacer(Modifier.height(4.dp))
                                    StatusPill(
                                        text = stringResource(
                                            R.string.home_timer_pill_fmt,
                                            TimerMilestoneHelper.formatDuration(remaining),
                                        ),
                                        containerColor = semantic.warningContainer,
                                        contentColor = semantic.onWarningContainer,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = rule.isEnabled,
                                    onCheckedChange = { onToggleRule(rule.id, it) },
                                )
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

private data class HeroMeta(
    val bg: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
private fun MetricCard(
    label: String,
    value: String,
    badge: String,
    isEstimated: Boolean,
    modifier: Modifier = Modifier,
    footnote: String? = null,
    helpTitle: String? = null,
    helpDescription: String? = null,
) {
    val semantic = LocalBlockedColors.current
    BlockedCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (helpTitle != null && helpDescription != null) {
                    HelpInfoButton(title = helpTitle, description = helpDescription)
                }
            }
            StatusPill(
                text = badge,
                containerColor = if (isEstimated) semantic.warningContainer else semantic.infoContainer,
                contentColor = if (isEstimated) semantic.onWarningContainer else semantic.onInfoContainer,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!footnote.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = footnote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Home Light", showBackground = true)
@Preview(name = "Home Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeDashboardPreview() {
    val sampleRule = BlockingRule(
        id = "1",
        name = "Block YouTube Shorts",
        targetPackage = "com.google.android.youtube",
        targetFeature = TargetFeature.YOUTUBE_SHORTS,
        blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
    )
    BlockedTheme(themeMode = ThemeMode.SYSTEM) {
        HomeDashboardScreen(
            state = DashboardUiState(
                rules = listOf(sampleRule),
                activeRulesCount = 1,
                blockedToday = 4,
                estimatedMinutesSavedToday = 20,
                youtubeShortsRule = sampleRule,
            ),
            health = PermissionHealth(
                accessibilityEnabled = true,
                usageAccessGranted = true,
                vpnConsentGranted = false,
                notificationsGranted = true,
                batteryOptimizationIgnored = true,
            ),
            onToggleMaster = {},
            onToggleRule = { _, _ -> },
            onOpenPermissions = {},
            onOpenYouTubeConfig = {},
            onOpenRuleEditor = {},
            onOpenTemplates = {},
        )
    }
}
