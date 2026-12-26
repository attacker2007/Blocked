package com.blocked.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.ui.components.BlockedCard
import com.blocked.app.ui.components.EmptyStatePanel
import com.blocked.app.ui.components.HelpInfoButton
import com.blocked.app.ui.components.LabelWithHelp
import com.blocked.app.ui.components.StatusPill
import com.blocked.app.ui.components.label
import com.blocked.app.ui.theme.LocalBlockedColors
import com.blocked.engine.evaluator.TimerMilestoneHelper
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleException
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun RulesScreen(
    rules: List<BlockingRule>,
    usedSecondsByRuleId: Map<String, Int>,
    onToggleRule: (String, Boolean) -> Unit,
    onEditRule: (String) -> Unit,
    onCreateRule: () -> Unit,
) {
    val semantic = LocalBlockedColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateRule,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_rule))
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.rules_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(12.dp))

            if (rules.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.Rule,
                    title = stringResource(R.string.rules_empty_title),
                    body = stringResource(R.string.rules_empty_body),
                    action = {
                        Button(onClick = onCreateRule) {
                            Text(stringResource(R.string.action_add_rule))
                        }
                    },
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    items(rules, key = { it.id }) { rule ->
                        BlockedCard(modifier = Modifier.clickable { onEditRule(rule.id) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${rule.targetFeature.label()} • ${rule.blockingMethod.label()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = rule.isEnabled,
                                    onCheckedChange = { onToggleRule(rule.id, it) },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = stringResource(R.string.rules_priority_fmt, rule.priority),
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val scheduleText = if (rule.schedule.alwaysActive) {
                                    stringResource(R.string.rules_schedule_always)
                                } else {
                                    stringResource(
                                        R.string.rules_schedule_window,
                                        rule.schedule.startMinute / 60,
                                        rule.schedule.startMinute % 60,
                                        rule.schedule.endMinute / 60,
                                        rule.schedule.endMinute % 60,
                                    )
                                }
                                StatusPill(
                                    text = scheduleText,
                                    containerColor = semantic.infoContainer,
                                    contentColor = semantic.onInfoContainer,
                                )
                                if (rule.dailyAllowance.enabled && rule.dailyAllowance.limitSeconds > 0) {
                                    val used = usedSecondsByRuleId[rule.id] ?: 0
                                    val remaining = (rule.dailyAllowance.limitSeconds - used).coerceAtLeast(0)
                                    StatusPill(
                                        text = stringResource(
                                            R.string.home_timer_pill_fmt,
                                            TimerMilestoneHelper.formatDuration(remaining),
                                        ),
                                        containerColor = semantic.warningContainer,
                                        contentColor = semantic.onWarningContainer,
                                    )
                                }
                                if (rule.isParentManaged) {
                                    StatusPill(
                                        text = stringResource(R.string.rules_parent_managed),
                                        containerColor = semantic.successContainer,
                                        contentColor = semantic.onSuccessContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditorScreen(
    existingRule: BlockingRule?,
    prefillPackage: String? = null,
    prefillName: String? = null,
    newRuleId: String,
    onSave: (BlockingRule) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
) {
    val isEditing = existingRule != null

    var name by remember(existingRule, prefillName) {
        mutableStateOf(existingRule?.name ?: prefillName.orEmpty())
    }
    var targetPackage by remember(existingRule, prefillPackage) {
        mutableStateOf(existingRule?.targetPackage ?: prefillPackage.orEmpty())
    }
    var feature by remember(existingRule) {
        mutableStateOf(existingRule?.targetFeature ?: TargetFeature.WHOLE_APP)
    }
    var method by remember(existingRule) {
        mutableStateOf(existingRule?.blockingMethod ?: BlockingMethod.ACCESSIBILITY_APP)
    }
    var enforcement by remember(existingRule) {
        mutableStateOf(existingRule?.enforcementBehaviour ?: EnforcementBehaviour.BLOCK_OVERLAY)
    }
    var priority by remember(existingRule) {
        mutableStateOf((existingRule?.priority ?: 100).toString())
    }
    var domainsText by remember(existingRule) {
        mutableStateOf(existingRule?.domainPatterns?.joinToString(", ").orEmpty())
    }
    var urlsText by remember(existingRule) {
        mutableStateOf(existingRule?.urlPatterns?.joinToString(", ").orEmpty())
    }
    var subredditsText by remember(existingRule) {
        mutableStateOf(existingRule?.subredditPatterns?.joinToString(", ").orEmpty())
    }
    var exceptionsText by remember(existingRule) {
        mutableStateOf(existingRule?.exceptions?.joinToString(", ") { it.pattern }.orEmpty())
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
    var allowanceEnabled by remember(existingRule) {
        mutableStateOf(existingRule?.dailyAllowance?.enabled ?: false)
    }
    var allowanceMinutes by remember(existingRule) {
        mutableStateOf(((existingRule?.dailyAllowance?.limitSeconds ?: 1800) / 60).coerceAtLeast(1).toString())
    }
    var allowOverride by remember(existingRule) {
        mutableStateOf(existingRule?.overridePolicy?.allowTemporaryOverride ?: true)
    }
    var overrideMinutes by remember(existingRule) {
        mutableStateOf((existingRule?.overridePolicy?.durationMinutes ?: 5).toString())
    }
    var maxOverrides by remember(existingRule) {
        mutableStateOf((existingRule?.overridePolicy?.maxOverridesPerDay ?: 2).toString())
    }
    var customMessage by remember(existingRule) {
        mutableStateOf(existingRule?.customMessage.orEmpty())
    }
    var validationError by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (isEditing) R.string.editor_title_edit else R.string.editor_title_new))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(
                            onClick = {
                                onDelete(existingRule.id)
                                onBack()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                BlockedCard {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            validationError = null
                        },
                        label = { Text(stringResource(R.string.editor_name)) },
                        isError = validationError == R.string.editor_validation_name,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = targetPackage,
                        onValueChange = { targetPackage = it },
                        label = { Text(stringResource(R.string.editor_package)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = priority,
                        onValueChange = { priority = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.editor_priority)) },
                        trailingIcon = {
                            HelpInfoButton(
                                title = stringResource(R.string.help_priority_title),
                                description = stringResource(R.string.help_priority_body),
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                BlockedCard {
                    LabelWithHelp(
                        text = stringResource(R.string.yt_mode_title),
                        helpTitle = stringResource(R.string.help_mode_title),
                        helpDescription = stringResource(R.string.help_mode_body),
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !allowanceEnabled,
                            onClick = { allowanceEnabled = false },
                            label = { Text(stringResource(R.string.yt_mode_block_all)) },
                        )
                        FilterChip(
                            selected = allowanceEnabled,
                            onClick = { allowanceEnabled = true },
                            label = { Text(stringResource(R.string.timer_mode_daily)) },
                        )
                    }
                    if (allowanceEnabled) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 15, 30, 60).forEach { preset ->
                                FilterChip(
                                    selected = allowanceMinutes == preset.toString(),
                                    onClick = { allowanceMinutes = preset.toString() },
                                    label = { Text(stringResource(R.string.minutes_short, preset)) },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = allowanceMinutes,
                            onValueChange = { allowanceMinutes = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.editor_allowance_minutes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item {
                BlockedCard {
                    LabelWithHelp(
                        text = stringResource(R.string.editor_feature),
                        helpTitle = stringResource(R.string.help_feature_title),
                        helpDescription = stringResource(R.string.help_feature_body),
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TargetFeature.entries.forEach { f ->
                            FilterChip(
                                selected = feature == f,
                                onClick = {
                                    feature = f
                                    if (f.defaultPackage != null && targetPackage.isBlank()) {
                                        targetPackage = f.defaultPackage.orEmpty()
                                    }
                                    method = when (f) {
                                        TargetFeature.NETWORK_DOMAIN -> BlockingMethod.VPN_LOCAL_DNS
                                        TargetFeature.WHOLE_APP -> BlockingMethod.ACCESSIBILITY_APP
                                        else -> BlockingMethod.ACCESSIBILITY_FEATURE
                                    }
                                    enforcement = when (f) {
                                        TargetFeature.NETWORK_DOMAIN -> EnforcementBehaviour.VPN_NXDOMAIN
                                        TargetFeature.WHOLE_APP -> EnforcementBehaviour.BLOCK_OVERLAY
                                        TargetFeature.YOUTUBE_SHORTS,
                                        TargetFeature.INSTAGRAM_REELS,
                                        TargetFeature.TIKTOK_FOR_YOU,
                                        -> EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER
                                        else -> EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER
                                    }
                                },
                                label = { Text(f.label()) },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    LabelWithHelp(
                        text = stringResource(R.string.editor_method),
                        helpTitle = stringResource(R.string.help_method_title),
                        helpDescription = stringResource(R.string.help_method_body),
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlockingMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.label()) },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    LabelWithHelp(
                        text = stringResource(R.string.editor_enforcement),
                        helpTitle = stringResource(R.string.help_enforcement_title),
                        helpDescription = stringResource(R.string.help_enforcement_body),
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EnforcementBehaviour.entries.forEach { e ->
                            FilterChip(
                                selected = enforcement == e,
                                onClick = { enforcement = e },
                                label = { Text(e.label()) },
                            )
                        }
                    }
                }
            }

            if (feature == TargetFeature.NETWORK_DOMAIN ||
                feature == TargetFeature.BROWSER_URL_PATTERN ||
                feature == TargetFeature.REDDIT_FEEDS
            ) {
                item {
                    BlockedCard {
                        if (feature == TargetFeature.NETWORK_DOMAIN) {
                            OutlinedTextField(
                                value = domainsText,
                                onValueChange = { domainsText = it; validationError = null },
                                label = { Text(stringResource(R.string.editor_domains)) },
                                isError = validationError == R.string.editor_validation_domain,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (feature == TargetFeature.BROWSER_URL_PATTERN) {
                            OutlinedTextField(
                                value = urlsText,
                                onValueChange = { urlsText = it; validationError = null },
                                label = { Text(stringResource(R.string.editor_urls)) },
                                isError = validationError == R.string.editor_validation_url,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (feature == TargetFeature.REDDIT_FEEDS) {
                            OutlinedTextField(
                                value = subredditsText,
                                onValueChange = { subredditsText = it },
                                label = { Text(stringResource(R.string.editor_subreddits)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item {
                BlockedCard {
                    OutlinedTextField(
                        value = exceptionsText,
                        onValueChange = { exceptionsText = it },
                        label = { Text(stringResource(R.string.editor_exceptions)) },
                        trailingIcon = {
                            HelpInfoButton(
                                title = stringResource(R.string.help_exceptions_title),
                                description = stringResource(R.string.help_exceptions_body),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customMessage,
                        onValueChange = { customMessage = it },
                        label = { Text(stringResource(R.string.editor_custom_message)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                    )
                }
            }

            item {
                BlockedCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LabelWithHelp(
                            text = stringResource(R.string.editor_schedule_always),
                            helpTitle = stringResource(R.string.help_schedule_title),
                            helpDescription = stringResource(R.string.help_schedule_body),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = alwaysActive, onCheckedChange = { alwaysActive = it })
                    }
                    if (!alwaysActive) {
                        Text("${stringResource(R.string.editor_start_hour)}: %02d:00".format(startHour), style = MaterialTheme.typography.bodySmall)
                        Slider(value = startHour.toFloat(), onValueChange = { startHour = it.roundToInt() }, valueRange = 0f..23f)
                        Text("${stringResource(R.string.editor_end_hour)}: %02d:00".format(endHour), style = MaterialTheme.typography.bodySmall)
                        Slider(value = endHour.toFloat(), onValueChange = { endHour = it.roundToInt() }, valueRange = 0f..23f)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.editor_allowance_toggle), modifier = Modifier.weight(1f))
                        Switch(checked = allowanceEnabled, onCheckedChange = { allowanceEnabled = it })
                    }
                    if (allowanceEnabled) {
                        OutlinedTextField(
                            value = allowanceMinutes,
                            onValueChange = { allowanceMinutes = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.editor_allowance_minutes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LabelWithHelp(
                            text = stringResource(R.string.editor_override_toggle),
                            helpTitle = stringResource(R.string.help_override_title),
                            helpDescription = stringResource(R.string.help_override_body),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = allowOverride, onCheckedChange = { allowOverride = it })
                    }
                    if (allowOverride) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = overrideMinutes,
                                onValueChange = { overrideMinutes = it.filter(Char::isDigit) },
                                label = { Text(stringResource(R.string.editor_override_minutes)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = maxOverrides,
                                onValueChange = { maxOverrides = it.filter(Char::isDigit) },
                                label = { Text(stringResource(R.string.editor_override_max)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            if (validationError != null) {
                item {
                    Text(
                        text = stringResource(validationError!!),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        val domains = domainsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        val urls = urlsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        val subs = subredditsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        val excType = when (feature) {
                            TargetFeature.NETWORK_DOMAIN -> ExceptionType.WHITELIST_DOMAIN
                            TargetFeature.BROWSER_URL_PATTERN -> ExceptionType.WHITELIST_URL_PATTERN
                            TargetFeature.YOUTUBE_SHORTS -> ExceptionType.WHITELIST_CHANNEL
                            else -> ExceptionType.WHITELIST_PACKAGE
                        }
                        val exceptions = exceptionsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                            .map { RuleException(UUID.randomUUID().toString(), excType, it) }

                        when {
                            trimmedName.isEmpty() -> validationError = R.string.editor_validation_name
                            feature == TargetFeature.NETWORK_DOMAIN && domains.isEmpty() ->
                                validationError = R.string.editor_validation_domain
                            feature == TargetFeature.BROWSER_URL_PATTERN && urls.isEmpty() ->
                                validationError = R.string.editor_validation_url
                            else -> {
                                val rule = BlockingRule(
                                    id = existingRule?.id ?: newRuleId,
                                    name = trimmedName,
                                    targetPackage = targetPackage.trim().ifBlank { null },
                                    targetFeature = feature,
                                    blockingMethod = method,
                                    enforcementBehaviour = enforcement,
                                    isEnabled = existingRule?.isEnabled ?: true,
                                    schedule = RuleSchedule(
                                        alwaysActive = alwaysActive,
                                        daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                                        startMinute = startHour * 60,
                                        endMinute = endHour * 60,
                                    ),
                                    dailyAllowance = DailyAllowance(
                                        enabled = allowanceEnabled,
                                        limitSeconds = if (allowanceEnabled) (allowanceMinutes.toIntOrNull() ?: 30) * 60 else 0,
                                    ),
                                    exceptions = exceptions,
                                    overridePolicy = OverridePolicy(
                                        allowTemporaryOverride = allowOverride,
                                        durationMinutes = (overrideMinutes.toIntOrNull() ?: 5).coerceIn(1, 120),
                                        maxOverridesPerDay = (maxOverrides.toIntOrNull() ?: 2).coerceIn(0, 20),
                                    ),
                                    customMessage = customMessage.trim(),
                                    priority = (priority.toIntOrNull() ?: 100).coerceIn(0, 1000),
                                    domainPatterns = domains,
                                    urlPatterns = urls,
                                    subredditPatterns = subs,
                                    isParentManaged = existingRule?.isParentManaged ?: false,
                                )
                                onSave(rule)
                                onBack()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
