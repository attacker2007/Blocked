package com.blocked.app.engine

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.blocked.app.MainActivity
import com.blocked.app.R
import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import com.blocked.app.data.repository.AnalyticsRepository
import com.blocked.app.data.repository.RuleRepository
import com.blocked.app.ui.InterventionActivity
import com.blocked.engine.evaluator.BlockingEngine
import com.blocked.engine.evaluator.TimerMilestone
import com.blocked.engine.evaluator.TimerMilestoneHelper
import com.blocked.engine.model.BlockDecision
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DetectionMatch
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.EvaluationContext
import com.blocked.engine.model.OverrideGrant
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiNodeSnapshot
import com.blocked.engine.model.UiTreeSnapshot
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@AndroidEntryPoint
class BlockedAccessibilityService : AccessibilityService() {

    @Inject lateinit var blockingEngine: BlockingEngine
    @Inject lateinit var ruleRepository: RuleRepository
    @Inject lateinit var analyticsRepository: AnalyticsRepository
    @Inject lateinit var preferencesRepository: BlockedPreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var overlayController: BlockingOverlayController

    @Volatile private var cachedRules: List<BlockingRule> = emptyList()
    @Volatile private var cachedOverrides: List<OverrideGrant> = emptyList()
    @Volatile private var masterEnabled: Boolean = true
    @Volatile private var estimatedMinutesPerShort: Int = 5

    @Volatile private var currentForegroundPackage: String? = null
    @Volatile private var lastEvaluatedAtMs: Long = 0L
    @Volatile private var lastEnforcedAtMs: Long = 0L
    @Volatile private var lastEnforcedRuleId: String? = null

    @Volatile private var activeTimerJob: Job? = null
    @Volatile private var activeTimerRuleId: String? = null
    @Volatile private var activeTimerPackage: String? = null
    @Volatile private var lastTimerEntryToastRuleId: String? = null
    @Volatile private var lastTimerEntryToastAtMs: Long = 0L

    private var activeToast: Toast? = null
    private var lastToastText: String? = null
    private var lastToastAtMs: Long = 0L

    private val isEvaluating = AtomicBoolean(false)

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayController = BlockingOverlayController(applicationContext)
        promoteToForegroundService()
        _isConnected.value = true

        serviceScope.launch {
            ruleRepository.enabledRules.collectLatest { rules -> cachedRules = rules }
        }
        serviceScope.launch {
            preferencesRepository.preferences.collectLatest { prefs ->
                masterEnabled = prefs.masterBlockingEnabled
                estimatedMinutesPerShort = prefs.estimatedMinutesPerShortBlock
                if (!masterEnabled) stopActiveTimer()
            }
        }
        serviceScope.launch {
            analyticsRepository.observeActiveOverrides().collectLatest { grants ->
                cachedOverrides = grants
            }
        }
    }

    private fun promoteToForegroundService() {
        runCatching {
            val nm = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                PROTECTION_CHANNEL_ID,
                getString(R.string.protection_channel_name),
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = getString(R.string.protection_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)

            val openIntent = PendingIntent.getActivity(
                this,
                10,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(this, PROTECTION_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle(getString(R.string.protection_notification_title))
                .setContentText(getString(R.string.protection_notification_body))
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    PROTECTION_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(PROTECTION_NOTIFICATION_ID, notification)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !masterEnabled) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg in IGNORED_PACKAGES) return

        currentForegroundPackage = pkg
        if (activeTimerPackage != null && activeTimerPackage != pkg) {
            stopActiveTimer()
        }

        val rules = cachedRules
        if (rules.isEmpty() || !blockingEngine.shouldInspectPackage(pkg, rules)) {
            stopActiveTimer()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastEvaluatedAtMs < EVENT_THROTTLE_MS) return
        lastEvaluatedAtMs = now

        if (!isEvaluating.compareAndSet(false, true)) return

        val root = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        }

        val hasWholeAppRule = rules.any {
            it.isEnabled && it.targetFeature == TargetFeature.WHOLE_APP && it.targetPackage == pkg
        }
        if (root == null && !hasWholeAppRule) {
            isEvaluating.set(false)
            return
        }

        val nodeMap = HashMap<String, AccessibilityNodeInfo>(64)
        val snapshot = if (root != null) {
            buildSnapshot(root, pkg, now, nodeMap)
        } else {
            val pm = getSystemService(POWER_SERVICE) as? PowerManager
            UiTreeSnapshot(
                packageName = pkg,
                timestampEpochMs = now,
                nodes = emptyList(),
                isPictureInPicture = false,
                isScreenInteractive = pm?.isInteractive ?: true,
            )
        }

        serviceScope.launch {
            try {
                val nowLocal = LocalDateTime.now()
                val context = EvaluationContext(
                    nowEpochMs = now,
                    localDayOfWeek = nowLocal.dayOfWeek.value,
                    localMinuteOfDay = nowLocal.hour * 60 + nowLocal.minute,
                    usedSecondsByRuleId = analyticsRepository.getTodayUsedSecondsMap(),
                    overridesUsedTodayByRuleId = analyticsRepository.getTodayOverrideCountsMap(),
                    activeOverrides = cachedOverrides,
                )

                when (val decision = blockingEngine.evaluate(rules, snapshot, context)) {
                    BlockDecision.Allow -> stopActiveTimer()

                    is BlockDecision.AllowTemporarily -> stopActiveTimer()

                    is BlockDecision.AllowAndTrackUsage -> {
                        ensureTimerRunning(
                            rule = decision.rule,
                            pkg = pkg,
                            match = decision.match,
                            initialUsedSeconds = decision.usedSeconds,
                            initialRemainingSeconds = decision.remainingSeconds,
                        )
                    }

                    is BlockDecision.Block -> {
                        stopActiveTimer()
                        if (now - lastEnforcedAtMs >= ENFORCEMENT_COOLDOWN_MS || lastEnforcedRuleId != decision.rule.id) {
                            lastEnforcedAtMs = now
                            lastEnforcedRuleId = decision.rule.id
                            enforceBlock(decision, nodeMap, isTimerExpiry = decision.rule.dailyAllowance.enabled)
                        }
                    }
                }
            } finally {
                isEvaluating.set(false)
            }
        }
    }

    private fun ensureTimerRunning(
        rule: BlockingRule,
        pkg: String,
        match: DetectionMatch,
        initialUsedSeconds: Int,
        initialRemainingSeconds: Int,
    ) {
        if (activeTimerRuleId == rule.id && activeTimerPackage == pkg && activeTimerJob?.isActive == true) {
            return
        }
        stopActiveTimer()
        activeTimerRuleId = rule.id
        activeTimerPackage = pkg

        val now = System.currentTimeMillis()
        if (lastTimerEntryToastRuleId != rule.id || now - lastTimerEntryToastAtMs >= TIMER_ENTRY_TOAST_COOLDOWN_MS) {
            lastTimerEntryToastRuleId = rule.id
            lastTimerEntryToastAtMs = now
            showToast(
                getString(
                    R.string.toast_timer_remaining_fmt,
                    rule.name,
                    TimerMilestoneHelper.formatDuration(initialRemainingSeconds),
                ),
            )
        }

        activeTimerJob = serviceScope.launch {
            var remaining = initialRemainingSeconds
            var used = initialUsedSeconds
            val pm = getSystemService(POWER_SERVICE) as? PowerManager

            while (isActive && masterEnabled && currentForegroundPackage == pkg) {
                delay(1_000L)
                if (!masterEnabled || currentForegroundPackage != pkg) break
                if (pm?.isInteractive == false) break

                val latestRule = cachedRules.firstOrNull { it.id == rule.id } ?: break
                if (!latestRule.isEnabled || !latestRule.dailyAllowance.enabled) break

                // Check if user granted an override while timer was running
                val nowMs = System.currentTimeMillis()
                if (cachedOverrides.any { it.ruleId == rule.id && it.isActiveAt(nowMs) }) break

                analyticsRepository.incrementMeasuredFeatureSeconds(
                    ruleId = rule.id,
                    packageName = pkg,
                    feature = latestRule.targetFeature,
                    deltaSeconds = 1,
                )

                used += 1
                val previousRemaining = remaining
                remaining = latestRule.dailyAllowance.limitSeconds - used

                when (TimerMilestoneHelper.milestoneFor(previousRemaining, remaining)) {
                    TimerMilestone.ONE_MINUTE_LEFT -> showToast(
                        getString(R.string.toast_timer_warning_min, latestRule.name),
                    )
                    TimerMilestone.FIFTEEN_SECONDS_LEFT -> showToast(
                        getString(R.string.toast_timer_warning_sec, latestRule.name),
                    )
                    TimerMilestone.EXPIRED -> {
                        val overridesUsed = analyticsRepository.getTodayOverrideCountsMap()[latestRule.id] ?: 0
                        val remainingOverrides = (latestRule.overridePolicy.maxOverridesPerDay - overridesUsed).coerceAtLeast(0)
                        val blockDecision = BlockDecision.Block(
                            rule = latestRule,
                            match = match,
                            enforcement = latestRule.enforcementBehaviour,
                            customMessage = latestRule.customMessage,
                            canTemporaryOverride = latestRule.overridePolicy.allowTemporaryOverride && remainingOverrides > 0,
                            remainingOverridesToday = remainingOverrides,
                            reason = getString(R.string.toast_timer_expired_fmt, latestRule.name),
                        )
                        lastEnforcedAtMs = nowMs
                        lastEnforcedRuleId = latestRule.id
                        enforceBlock(blockDecision, emptyMap(), isTimerExpiry = true)
                        break
                    }
                    TimerMilestone.NONE -> Unit
                }
            }

            if (activeTimerRuleId == rule.id) {
                activeTimerRuleId = null
                activeTimerPackage = null
                activeTimerJob = null
            }
        }
    }

    private fun stopActiveTimer() {
        activeTimerJob?.cancel()
        activeTimerJob = null
        activeTimerRuleId = null
        activeTimerPackage = null
    }

    private suspend fun enforceBlock(
        decision: BlockDecision.Block,
        nodeMap: Map<String, AccessibilityNodeInfo>,
        isTimerExpiry: Boolean = false,
    ) {
        val rule = decision.rule
        val estMinutes = if (rule.targetFeature == TargetFeature.YOUTUBE_SHORTS ||
            rule.targetFeature == TargetFeature.INSTAGRAM_REELS ||
            rule.targetFeature == TargetFeature.TIKTOK_FOR_YOU
        ) {
            estimatedMinutesPerShort
        } else {
            0
        }

        analyticsRepository.recordBlockEvent(
            ruleId = rule.id,
            ruleName = rule.name,
            packageName = decision.match.matchedPackage ?: rule.targetPackage,
            feature = decision.match.feature,
            actionTaken = decision.enforcement.name,
            estimatedMinutesSaved = estMinutes,
        )

        val message = decision.customMessage.ifBlank {
            getString(R.string.intervention_default_message)
        }

        val toastText = if (isTimerExpiry) {
            getString(R.string.toast_timer_expired_fmt, rule.name)
        } else {
            getString(R.string.toast_blocked_fmt, rule.name, message)
        }
        showToast(toastText)

        when (decision.enforcement) {
            EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER -> {
                val safeTabNode = decision.match.safeTabNodeId?.let { nodeMap[it] }
                val clickedSafeTab = safeTabNode?.let {
                    runCatching { it.performAction(AccessibilityNodeInfo.ACTION_CLICK) }.getOrDefault(false)
                } ?: false
                if (!clickedSafeTab) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                showBanner(rule, message, decision.canTemporaryOverride)
            }

            EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER -> {
                performGlobalAction(GLOBAL_ACTION_BACK)
                showBanner(rule, message, decision.canTemporaryOverride)
            }

            EnforcementBehaviour.BLOCK_OVERLAY -> {
                // Always exit the restricted app first so blocking works reliably even when
                // Android 14+/HyperOS restricts background Activity launches.
                performGlobalAction(GLOBAL_ACTION_HOME)
                showBanner(rule, message, decision.canTemporaryOverride)
                val intent = Intent(this, InterventionActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(InterventionActivity.EXTRA_RULE_ID, rule.id)
                    putExtra(InterventionActivity.EXTRA_RULE_NAME, rule.name)
                    putExtra(InterventionActivity.EXTRA_REASON, decision.reason)
                    putExtra(InterventionActivity.EXTRA_MESSAGE, message)
                    putExtra(InterventionActivity.EXTRA_CAN_OVERRIDE, decision.canTemporaryOverride)
                    putExtra(InterventionActivity.EXTRA_OVERRIDE_MINUTES, rule.overridePolicy.durationMinutes)
                }
                runCatching { startActivity(intent) }
            }

            EnforcementBehaviour.VPN_NXDOMAIN -> Unit
        }
    }

    private fun showBanner(rule: BlockingRule, message: String, canOverride: Boolean) {
        val overrideLabel = getString(R.string.intervention_override_minutes, rule.overridePolicy.durationMinutes)
        overlayController.showBanner(
            title = rule.name,
            message = message,
            canOverride = canOverride,
            overrideLabel = overrideLabel,
            onReturnSafe = { /* Already navigated to safe content */ },
            onOverride = {
                serviceScope.launch {
                    val grant = analyticsRepository.grantTemporaryOverride(
                        ruleId = rule.id,
                        durationMinutes = rule.overridePolicy.durationMinutes,
                    )
                    cachedOverrides = cachedOverrides + grant
                    showToast(
                        getString(
                            R.string.toast_override_granted_fmt,
                            rule.name,
                            rule.overridePolicy.durationMinutes,
                        ),
                    )
                }
            },
        )
    }

    private fun showToast(text: String) {
        mainHandler.post {
            val now = System.currentTimeMillis()
            if (text == lastToastText && now - lastToastAtMs < TOAST_DEDUP_MS) return@post
            lastToastText = text
            lastToastAtMs = now
            activeToast?.cancel()
            activeToast = Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).also {
                it.show()
            }
        }
    }

    private fun buildSnapshot(
        root: AccessibilityNodeInfo,
        packageName: String,
        timestampMs: Long,
        nodeMap: MutableMap<String, AccessibilityNodeInfo>,
    ): UiTreeSnapshot {
        val nodes = ArrayList<UiNodeSnapshot>(64)
        val pm = getSystemService(POWER_SERVICE) as? PowerManager
        val isInteractive = pm?.isInteractive ?: true

        var counter = 0
        fun traverse(node: AccessibilityNodeInfo, depth: Int, parentId: String?) {
            if (depth > MAX_TREE_DEPTH || counter >= MAX_TREE_NODES) return
            val isPassword = node.isPassword
            val nodeId = "n$counter"
            counter++
            if (node.isClickable) {
                nodeMap[nodeId] = node
            }
            // Never extract text or content descriptions from password fields.
            nodes.add(
                UiNodeSnapshot(
                    nodeId = nodeId,
                    viewIdResourceName = node.viewIdResourceName,
                    className = node.className?.toString(),
                    text = if (isPassword) null else node.text?.toString()?.take(160),
                    contentDescription = if (isPassword) null else node.contentDescription?.toString()?.take(160),
                    isVisibleToUser = node.isVisibleToUser,
                    isSelected = node.isSelected,
                    isClickable = node.isClickable,
                    isScrollable = node.isScrollable,
                    isEditable = node.isEditable,
                    isPassword = isPassword,
                    depth = depth,
                    parentId = parentId,
                ),
            )
            val childCount = node.childCount
            for (i in 0 until childCount) {
                if (counter >= MAX_TREE_NODES) break
                val child = node.getChild(i) ?: continue
                traverse(child, depth + 1, nodeId)
            }
        }

        traverse(root, depth = 0, parentId = null)
        return UiTreeSnapshot(
            packageName = packageName,
            timestampEpochMs = timestampMs,
            nodes = nodes,
            isPictureInPicture = false,
            isScreenInteractive = isInteractive,
        )
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopActiveTimer()
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {
        stopActiveTimer()
        overlayController.dismiss()
    }

    override fun onDestroy() {
        stopActiveTimer()
        _isConnected.value = false
        mainHandler.post { activeToast?.cancel() }
        if (::overlayController.isInitialized) {
            overlayController.dismiss()
        }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private const val PROTECTION_CHANNEL_ID = "blocked_protection_channel"
        private const val PROTECTION_NOTIFICATION_ID = 4101
        private const val EVENT_THROTTLE_MS = 120L
        private const val ENFORCEMENT_COOLDOWN_MS = 1_200L
        private const val TIMER_ENTRY_TOAST_COOLDOWN_MS = 20_000L
        private const val TOAST_DEDUP_MS = 2_500L
        private const val MAX_TREE_DEPTH = 18
        private const val MAX_TREE_NODES = 250

        private val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
        )
    }
}
