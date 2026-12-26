package com.blocked.app.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.data.repository.InstalledAppInfo
import com.blocked.app.data.repository.RuleRepository
import com.blocked.app.ui.components.BlockedCard
import com.blocked.app.ui.components.CompatibilityBadge
import com.blocked.app.ui.components.LabelWithHelp
import com.blocked.app.ui.theme.LocalBlockedColors
import com.blocked.engine.evaluator.TimerMilestoneHelper
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.CompatibilityTier
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeConfigScreen(
    existingRule: BlockingRule?,
    youtubeAppInfo: InstalledAppInfo?,
    usedSecondsToday: Int,
    onResetTimerToday: (String) -> Unit,
    onSave: (BlockingRule) -> Unit,
    onBack: () -> Unit,
) {
    val defaultName = stringResource(R.string.yt_default_rule_name)
    val defaultMsg = stringResource(R.string.yt_default_message)
    val semantic = LocalBlockedColors.current

    var enabled by remember(existingRule) { mutableStateOf(existingRule?.isEnabled ?: true) }
    var useAllowance by remember(existingRule) {
        mutableStateOf(existingRule?.dailyAllowance?.enabled ?: false)
    }
    var allowanceMinutes by remember(existingRule) {
        mutableIntStateOf(((existingRule?.dailyAllowance?.limitSeconds ?: 600) / 60).coerceIn(1, 60))
    }
    var alwaysActive by remember(existingRule) {
        mutableStateOf(existingRule?.schedule?.alwaysActive ?: true)
    }
    var startHour by remember(existingRule) {
        mutableIntStateOf(((existingRule?.schedule?.startMinute ?: 540) / 60).coerceIn(0, 23))
    }
    var endHour by remember(existingRule) {
        mutableIntStateOf(((existingRule?.schedule?.endMinute ?: 1320) / 60).coerceIn(0, 23))
    }
    var allowOverride by remember(existingRule) {
        mutableStateOf(existingRule?.overridePolicy?.allowTemporaryOverride ?: true)
    }
    var overrideMinutes by remember(existingRule) {
        mutableIntStateOf((existingRule?.overridePolicy?.durationMinutes ?: 5).coerceIn(1, 30))
    }
    var customMessage by remember(existingRule) {
        mutableStateOf(existingRule?.customMessage?.ifBlank { defaultMsg } ?: defaultMsg)
    }

    LaunchedEffect(existingRule?.id) {
        if (existingRule != null && existingRule.customMessage.isBlank()) {
            customMessage = defaultMsg
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.yt_title)) },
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Version & Compatibility header
            item {
                BlockedCard(
                    containerColor = if (youtubeAppInfo != null) semantic.successContainer else semantic.warningContainer,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (youtubeAppInfo != null) {
                                stringResource(R.string.yt_installed_ver, youtubeAppInfo.versionName)
                            } else {
                                stringResource(R.string.yt_not_installed)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (youtubeAppInfo != null) semantic.onSuccessContainer else semantic.onWarningContainer,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        CompatibilityBadge(CompatibilityTier.TESTED_PRIMARY)
                    }
                }
            }

            // Main Enable Switch
            item {
                BlockedCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.yt_enable_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.yt_enable_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
            }

            // Mode Selection (Block All vs Daily Allowance)
            item {
                BlockedCard {
                    LabelWithHelp(
                        text = stringResource(R.string.yt_mode_title),
                        helpTitle = stringResource(R.string.help_mode_title),
                        helpDescription = stringResource(R.string.help_mode_body),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = !useAllowance,
                            onClick = { useAllowance = false },
                            label = { Text(stringResource(R.string.yt_mode_block_all)) },
                        )
                        FilterChip(
                            selected = useAllowance,
                            onClick = { useAllowance = true },
                            label = { Text(stringResource(R.string.timer_mode_daily)) },
                        )
                    }
                    if (useAllowance) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.timer_presets_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 20, 30).forEach { preset ->
                                FilterChip(
                                    selected = allowanceMinutes == preset,
                                    onClick = { allowanceMinutes = preset },
                                    label = { Text(stringResource(R.string.minutes_short, preset)) },
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.yt_allowance_label, allowanceMinutes),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Slider(
                            value = allowanceMinutes.toFloat(),
                            onValueChange = { allowanceMinutes = it.roundToInt() },
                            valueRange = 1f..60f,
                        )
                        val limitSec = allowanceMinutes * 60
                        val remainingSec = (limitSec - usedSecondsToday).coerceAtLeast(0)
                        Text(
                            text = stringResource(
                                R.string.timer_used_of_limit,
                                TimerMilestoneHelper.formatDuration(usedSecondsToday),
                                TimerMilestoneHelper.formatDuration(limitSec),
                                TimerMilestoneHelper.formatDuration(remainingSec),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (existingRule != null && usedSecondsToday > 0) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { onResetTimerToday(existingRule.id) }) {
                                Text(stringResource(R.string.timer_reset_today))
                            }
                        }
                    }
                }
            }

            // Always Preserved checklist
            item {
                BlockedCard {
                    Text(
                        text = stringResource(R.string.yt_preserved_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    listOf(
                        R.string.yt_preserved_videos,
                        R.string.yt_preserved_fullscreen,
                        R.string.yt_preserved_subs,
                        R.string.yt_preserved_search,
                        R.string.yt_preserved_audio,
                    ).forEach { resId ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = semantic.success,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(resId),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Schedule
            item {
                BlockedCard {
                    LabelWithHelp(
                        text = stringResource(R.string.yt_schedule_title),
                        helpTitle = stringResource(R.string.help_schedule_title),
                        helpDescription = stringResource(R.string.help_schedule_body),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = alwaysActive,
                            onClick = { alwaysActive = true },
                            label = { Text(stringResource(R.string.yt_schedule_always)) },
                        )
                        FilterChip(
                            selected = !alwaysActive,
                            onClick = { alwaysActive = false },
                            label = { Text(stringResource(R.string.yt_schedule_custom)) },
                        )
                    }
                    if (!alwaysActive) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${stringResource(R.string.editor_start_hour)}: %02d:00".format(startHour),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Slider(
                            value = startHour.toFloat(),
                            onValueChange = { startHour = it.roundToInt() },
                            valueRange = 0f..23f,
                        )
                        Text(
                            text = "${stringResource(R.string.editor_end_hour)}: %02d:00".format(endHour),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Slider(
                            value = endHour.toFloat(),
                            onValueChange = { endHour = it.roundToInt() },
                            valueRange = 0f..23f,
                        )
                    }
                }
            }

            // Temporary Override & Custom Message
            item {
                BlockedCard {
                    LabelWithHelp(
                        text = stringResource(R.string.yt_override_title),
                        helpTitle = stringResource(R.string.help_override_title),
                        helpDescription = stringResource(R.string.help_override_body),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.yt_override_allow),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = allowOverride, onCheckedChange = { allowOverride = it })
                    }
                    if (allowOverride) {
                        Text(
                            text = stringResource(R.string.yt_override_duration, overrideMinutes),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Slider(
                            value = overrideMinutes.toFloat(),
                            onValueChange = { overrideMinutes = it.roundToInt() },
                            valueRange = 1f..30f,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customMessage,
                        onValueChange = { customMessage = it },
                        label = { Text(stringResource(R.string.yt_message_label)) },
                        placeholder = { Text(stringResource(R.string.yt_message_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                    )
                }
            }

            // Compatibility & Honesty note
            item {
                BlockedCard(containerColor = semantic.infoContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = semantic.onInfoContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.yt_compat_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = semantic.onInfoContainer,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.yt_compat_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onInfoContainer,
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        val rule = (existingRule ?: BlockingRule(
                            id = RuleRepository.YOUTUBE_SHORTS_DEFAULT_ID,
                            name = defaultName,
                            targetPackage = "com.google.android.youtube",
                            targetFeature = TargetFeature.YOUTUBE_SHORTS,
                            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
                            enforcementBehaviour = EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER,
                            priority = 200,
                        )).copy(
                            isEnabled = enabled,
                            dailyAllowance = DailyAllowance(
                                enabled = useAllowance,
                                limitSeconds = if (useAllowance) allowanceMinutes * 60 else 0,
                            ),
                            schedule = RuleSchedule(
                                alwaysActive = alwaysActive,
                                daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                                startMinute = startHour * 60,
                                endMinute = endHour * 60,
                            ),
                            overridePolicy = OverridePolicy(
                                allowTemporaryOverride = allowOverride,
                                durationMinutes = overrideMinutes,
                                maxOverridesPerDay = existingRule?.overridePolicy?.maxOverridesPerDay ?: 2,
                            ),
                            customMessage = customMessage.trim(),
                        )
                        onSave(rule)
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
