package com.blocked.app.ui.viewmodel

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.blocked.app.R
import com.blocked.app.data.local.db.BlockEventEntity
import com.blocked.app.data.local.db.DailyBlockCountTuple
import com.blocked.app.data.local.db.FeatureUsageDailyEntity
import com.blocked.app.data.local.prefs.AppLanguage
import com.blocked.app.data.local.prefs.BlockedPreferences
import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import com.blocked.app.data.local.prefs.ParentalModeRole
import com.blocked.app.data.local.prefs.ThemeMode
import com.blocked.app.data.repository.AnalyticsRepository
import com.blocked.app.data.repository.BackupManager
import com.blocked.app.data.repository.CloudSyncRepository
import com.blocked.app.data.repository.InstalledAppInfo
import com.blocked.app.data.repository.InstalledAppsRepository
import com.blocked.app.data.repository.ParentalAuthManager
import com.blocked.app.data.repository.RuleRepository
import com.blocked.app.data.repository.SyncResult
import com.blocked.app.engine.BlockedAccessibilityService
import com.blocked.app.engine.BlockedVpnService
import com.blocked.app.engine.PermissionHealth
import com.blocked.app.engine.PermissionHealthMonitor
import com.blocked.app.engine.UsageQueryResult
import com.blocked.app.engine.UsageStatsMonitor
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.templates.BlockingTemplate
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val preferences: BlockedPreferences = BlockedPreferences(),
    val rules: List<BlockingRule> = emptyList(),
    val activeRulesCount: Int = 0,
    val blockedToday: Int = 0,
    val estimatedMinutesSavedToday: Int = 0,
    val youtubeShortsRule: BlockingRule? = null,
    val sevenDayTrend: List<DailyBlockCountTuple> = emptyList(),
    val recentEvents: List<BlockEventEntity> = emptyList(),
    val todayFeatureUsage: List<FeatureUsageDailyEntity> = emptyList(),
)

@HiltViewModel
class BlockedViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ruleRepository: RuleRepository,
    private val analyticsRepository: AnalyticsRepository,
    private val preferencesRepository: BlockedPreferencesRepository,
    private val installedAppsRepository: InstalledAppsRepository,
    private val permissionHealthMonitor: PermissionHealthMonitor,
    private val usageStatsMonitor: UsageStatsMonitor,
    private val backupManager: BackupManager,
    private val cloudSyncRepository: CloudSyncRepository,
    private val parentalAuthManager: ParentalAuthManager,
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        preferencesRepository.preferences,
        ruleRepository.allRules,
        analyticsRepository.observeTodayBlockCount(),
        analyticsRepository.observeTodayShortFormBlockCount(),
        analyticsRepository.observeSevenDayTrend(),
    ) { prefs, rules, blockedToday, shortFormBlocksToday, trend ->
        DashboardUiState(
            preferences = prefs,
            rules = rules,
            activeRulesCount = rules.count { it.isEnabled },
            blockedToday = blockedToday,
            estimatedMinutesSavedToday = shortFormBlocksToday * prefs.estimatedMinutesPerShortBlock,
            youtubeShortsRule = rules.firstOrNull { it.targetFeature == TargetFeature.YOUTUBE_SHORTS },
            sevenDayTrend = trend,
        )
    }.combine(analyticsRepository.observeRecentEvents(20)) { state, events ->
        state.copy(recentEvents = events)
    }.combine(analyticsRepository.observeTodayFeatureUsage()) { state, usage ->
        state.copy(todayFeatureUsage = usage)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(),
    )

    private val _permissionHealth = MutableStateFlow(permissionHealthMonitor.check())
    val permissionHealth: StateFlow<PermissionHealth> = _permissionHealth.asStateFlow()

    val accessibilityConnected: StateFlow<Boolean> = BlockedAccessibilityService.isConnected
    val vpnRunning: StateFlow<Boolean> = BlockedVpnService.isRunning

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    private val _usageQueryResult = MutableStateFlow<UsageQueryResult>(UsageQueryResult.PermissionRequired)
    val usageQueryResult: StateFlow<UsageQueryResult> = _usageQueryResult.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val healthMonitor: PermissionHealthMonitor get() = permissionHealthMonitor
    val appsRepo: InstalledAppsRepository get() = installedAppsRepository

    init {
        refreshEnvironment()
        loadInstalledApps(includeSystem = false)
    }

    fun refreshEnvironment() {
        _permissionHealth.value = permissionHealthMonitor.check()
        viewModelScope.launch {
            _usageQueryResult.value = usageStatsMonitor.getTodayAppUsage()
        }
    }

    fun loadInstalledApps(includeSystem: Boolean) {
        viewModelScope.launch {
            _appsLoading.value = true
            _installedApps.value = installedAppsRepository.loadInstalledApps(includeSystem)
            _appsLoading.value = false
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun acceptDisclosures() {
        viewModelScope.launch {
            preferencesRepository.setDisclosureAccepted(accessibility = true, vpn = true, usage = true)
        }
    }

    fun setMasterBlockingEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMasterBlockingEnabled(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language)
            val locales = if (language.tag.isEmpty()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(language.tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun setEstimatedMinutesPerShort(minutes: Int) {
        viewModelScope.launch { preferencesRepository.setEstimatedMinutesPerShort(minutes) }
    }

    fun saveRule(rule: BlockingRule, notify: Boolean = true) {
        viewModelScope.launch {
            ruleRepository.upsertRule(rule)
            if (notify) {
                _messages.tryEmit(context.getString(R.string.rule_saved_toast, rule.name))
            }
        }
    }

    fun setRuleEnabled(ruleId: String, enabled: Boolean) {
        viewModelScope.launch { ruleRepository.setRuleEnabled(ruleId, enabled) }
    }

    fun deleteRule(ruleId: String) {
        viewModelScope.launch { ruleRepository.deleteRule(ruleId) }
    }

    fun resetRuleTimerToday(ruleId: String) {
        viewModelScope.launch {
            analyticsRepository.resetDailyUsage(ruleId)
            _messages.tryEmit(context.getString(R.string.timer_reset_done))
        }
    }

    fun upsertAppQuickTimer(packageName: String, appLabel: String, limitMinutes: Int) {
        viewModelScope.launch {
            val existing = uiState.value.rules.firstOrNull {
                it.targetPackage == packageName &&
                    it.targetFeature == TargetFeature.WHOLE_APP &&
                    it.blockingMethod == BlockingMethod.USAGE_LIMIT
            }
            val rule = (existing ?: BlockingRule(
                id = ruleRepository.newRuleId(),
                name = context.getString(R.string.app_cfg_timer_rule_name, appLabel),
                targetPackage = packageName,
                targetFeature = TargetFeature.WHOLE_APP,
                blockingMethod = BlockingMethod.USAGE_LIMIT,
                enforcementBehaviour = EnforcementBehaviour.BLOCK_OVERLAY,
                schedule = RuleSchedule(alwaysActive = true),
                overridePolicy = OverridePolicy(allowTemporaryOverride = true, durationMinutes = 5, maxOverridesPerDay = 2),
                customMessage = context.getString(R.string.app_cfg_timer_default_msg, appLabel),
                priority = 120,
            )).copy(
                isEnabled = true,
                dailyAllowance = DailyAllowance(
                    enabled = true,
                    limitSeconds = limitMinutes.coerceIn(1, 240) * 60,
                ),
            )
            ruleRepository.upsertRule(rule)
            _messages.tryEmit(context.getString(R.string.timer_saved_msg, appLabel, limitMinutes))
        }
    }

    fun upsertAppWholeBlock(packageName: String, appLabel: String) {
        viewModelScope.launch {
            val existing = uiState.value.rules.firstOrNull {
                it.targetPackage == packageName &&
                    it.targetFeature == TargetFeature.WHOLE_APP &&
                    it.blockingMethod == BlockingMethod.ACCESSIBILITY_APP
            }
            val rule = (existing ?: BlockingRule(
                id = ruleRepository.newRuleId(),
                name = context.getString(R.string.app_cfg_block_rule_name, appLabel),
                targetPackage = packageName,
                targetFeature = TargetFeature.WHOLE_APP,
                blockingMethod = BlockingMethod.ACCESSIBILITY_APP,
                enforcementBehaviour = EnforcementBehaviour.BLOCK_OVERLAY,
                schedule = RuleSchedule(alwaysActive = true),
                overridePolicy = OverridePolicy(allowTemporaryOverride = true, durationMinutes = 5, maxOverridesPerDay = 2),
                customMessage = context.getString(R.string.app_cfg_block_default_msg, appLabel),
                priority = 150,
            )).copy(
                isEnabled = true,
                dailyAllowance = DailyAllowance(enabled = false, limitSeconds = 0),
            )
            ruleRepository.upsertRule(rule)
            _messages.tryEmit(context.getString(R.string.rule_saved_toast, rule.name))
        }
    }

    fun ensureYouTubeShortsRule(onCreated: (BlockingRule) -> Unit = {}) {
        viewModelScope.launch {
            val rule = ruleRepository.ensureDefaultYouTubeShortsRule(
                defaultName = context.getString(R.string.yt_default_rule_name),
                defaultMessage = context.getString(R.string.yt_default_message),
            )
            onCreated(rule)
            _messages.tryEmit(context.getString(R.string.onb_yt_rule_added))
        }
    }

    fun createFromTemplate(template: BlockingTemplate): BlockingRule {
        val rule = template.instantiateRule(
            name = resolveTemplateTitle(template.titleKey),
            customMessage = context.getString(R.string.intervention_default_message),
        )
        viewModelScope.launch {
            ruleRepository.upsertRule(rule)
            _messages.tryEmit(context.getString(R.string.tpl_added_msg))
        }
        return rule
    }

    fun newRuleId(): String = ruleRepository.newRuleId()

    fun toggleVpn(enable: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVpnBlockingEnabled(enable)
            if (enable) {
                BlockedVpnService.start(context)
            } else {
                BlockedVpnService.stop(context)
            }
        }
    }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { backupManager.exportJson() }
                .onSuccess { json ->
                    onReady(json)
                    _messages.tryEmit(context.getString(R.string.settings_backup_exported))
                }
                .onFailure { err ->
                    _messages.tryEmit(context.getString(R.string.settings_backup_failed, err.message.orEmpty()))
                }
        }
    }

    fun importBackup(rawJson: String) {
        viewModelScope.launch {
            backupManager.importJson(rawJson)
                .onSuccess { count ->
                    _messages.tryEmit(context.getString(R.string.settings_backup_imported, count))
                }
                .onFailure { err ->
                    _messages.tryEmit(context.getString(R.string.settings_backup_failed, err.message.orEmpty()))
                }
        }
    }

    fun wipeAllLocalData() {
        viewModelScope.launch {
            backupManager.wipeAllLocalData()
            _messages.tryEmit(context.getString(R.string.settings_data_wiped))
        }
    }

    fun configureParentalMode(role: ParentalModeRole, pin: String) {
        viewModelScope.launch {
            if (role == ParentalModeRole.SELF_CONTROL) {
                preferencesRepository.setParentalMode(role, "")
                _messages.tryEmit(context.getString(R.string.settings_pin_saved))
                return@launch
            }
            if (pin.length !in 4..12 || !pin.all { it.isDigit() }) {
                _messages.tryEmit(context.getString(R.string.settings_pin_invalid))
                return@launch
            }
            val hashed = parentalAuthManager.hashPin(pin)
            preferencesRepository.setParentalPin(hashed.hashBase64, hashed.saltBase64)
            val currentCode = preferencesRepository.current().parentalDeviceCode
                .ifBlank { parentalAuthManager.generateDeviceCode() }
            preferencesRepository.setParentalMode(role, currentCode)
            _messages.tryEmit(context.getString(R.string.settings_pin_saved))
        }
    }

    fun saveCloudSyncConfig(enabled: Boolean, baseUrl: String, token: String) {
        viewModelScope.launch {
            preferencesRepository.setCloudSyncConfig(enabled, baseUrl, token)
            _messages.tryEmit(context.getString(R.string.settings_cloud_saved))
        }
    }

    fun syncCloudNow() {
        viewModelScope.launch {
            when (val res = cloudSyncRepository.syncNow()) {
                SyncResult.NotConfigured ->
                    _messages.tryEmit(context.getString(R.string.settings_cloud_not_configured))
                is SyncResult.Success ->
                    _messages.tryEmit(context.getString(R.string.settings_cloud_synced, res.pushedCount, res.pulledCount))
                is SyncResult.OfflineOrFailed ->
                    _messages.tryEmit(context.getString(R.string.settings_cloud_offline, res.message))
            }
        }
    }

    private fun resolveTemplateTitle(key: String): String {
        val resId = context.resources.getIdentifier(key, "string", context.packageName)
        return if (resId != 0) context.getString(resId) else key
    }
}
