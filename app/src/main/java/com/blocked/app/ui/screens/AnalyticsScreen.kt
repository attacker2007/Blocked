package com.blocked.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.data.local.db.DailyBlockCountTuple
import com.blocked.app.engine.UsageQueryResult
import com.blocked.app.ui.components.BlockedCard
import com.blocked.app.ui.components.LabelWithHelp
import com.blocked.app.ui.components.SectionHeader
import com.blocked.app.ui.components.StatusPill
import com.blocked.app.ui.theme.LocalBlockedColors
import com.blocked.app.ui.viewmodel.DashboardUiState

@Composable
fun AnalyticsScreen(
    state: DashboardUiState,
    usageResult: UsageQueryResult,
    onRequestUsageAccess: () -> Unit,
) {
    val semantic = LocalBlockedColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.analytics_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        // MEASURED section
        item {
            SectionHeader(
                title = stringResource(R.string.analytics_measured_section),
                badge = {
                    StatusPill(
                        text = stringResource(R.string.badge_measured),
                        containerColor = semantic.infoContainer,
                        contentColor = semantic.onInfoContainer,
                    )
                },
            )
        }

        item {
            BlockedCard {
                Text(
                    text = stringResource(R.string.analytics_attempts_today),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = state.blockedToday.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        item {
            BlockedCard {
                Text(
                    text = stringResource(R.string.analytics_trend_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(14.dp))
                SevenDayBarChart(
                    trend = state.sevenDayTrend,
                    barColor = primaryColor,
                    trackColor = trackColor,
                )
            }
        }

        if (state.todayFeatureUsage.isNotEmpty()) {
            item {
                BlockedCard {
                    Text(
                        text = stringResource(R.string.analytics_feature_usage_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    state.todayFeatureUsage.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = entry.featureType,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = if (entry.measuredSeconds >= 60) {
                                    stringResource(R.string.minutes_short, entry.measuredSeconds / 60)
                                } else {
                                    stringResource(R.string.seconds_short, entry.measuredSeconds)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Foreground app usage from UsageStatsManager
        item {
            Text(
                text = stringResource(R.string.analytics_app_usage_title),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        when (usageResult) {
            UsageQueryResult.PermissionRequired -> {
                item {
                    BlockedCard(containerColor = semantic.warningContainer) {
                        Text(
                            text = stringResource(R.string.analytics_usage_perm_needed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.onWarningContainer,
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onRequestUsageAccess) {
                            Text(stringResource(R.string.action_grant))
                        }
                    }
                }
            }
            is UsageQueryResult.Success -> {
                if (usageResult.items.isEmpty()) {
                    item {
                        BlockedCard {
                            Text(
                                text = stringResource(R.string.analytics_no_usage),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(usageResult.items, key = { it.packageName }) { item ->
                        BlockedCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.packageName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = stringResource(R.string.minutes_short, (item.totalForegroundMillis / 60_000L).toInt()),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ESTIMATED section (clearly separated)
        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(
                title = stringResource(R.string.analytics_estimated_section),
                badge = {
                    StatusPill(
                        text = stringResource(R.string.badge_estimated),
                        containerColor = semantic.warningContainer,
                        contentColor = semantic.onWarningContainer,
                    )
                },
            )
        }

        item {
            BlockedCard(containerColor = semantic.subtleSurface) {
                LabelWithHelp(
                    text = stringResource(R.string.analytics_est_saved_label),
                    helpTitle = stringResource(R.string.help_time_saved_title),
                    helpDescription = stringResource(R.string.help_time_saved_body),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = stringResource(R.string.minutes_short, state.estimatedMinutesSavedToday),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.analytics_est_explanation,
                        state.preferences.estimatedMinutesPerShortBlock,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SevenDayBarChart(
    trend: List<DailyBlockCountTuple>,
    barColor: androidx.compose.ui.graphics.Color,
    trackColor: androidx.compose.ui.graphics.Color,
) {
    val maxVal = (trend.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
    val bars = if (trend.isEmpty()) List(7) { 0 } else trend.takeLast(7).map { it.count }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
    ) {
        val count = bars.size.coerceAtLeast(1)
        val gap = 16.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8.dp.toPx())
        bars.forEachIndexed { idx, value ->
            val left = idx * (barWidth + gap)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(10f, 10f),
            )
            if (value > 0) {
                val barHeight = (value.toFloat() / maxVal.toFloat()) * size.height
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10f, 10f),
                )
            }
        }
    }
}
