package com.blocked.app.engine

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.blocked.app.R
import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import com.blocked.app.data.repository.AnalyticsRepository
import com.blocked.app.data.repository.RuleRepository
import com.blocked.app.ui.InterventionActivity
import com.blocked.engine.evaluator.BlockingEngine
import com.blocked.engine.model.BlockDecision
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.EvaluationContext
import com.blocked.engine.model.OverrideGrant
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiNodeSnapshot
import com.blocked.engine.model.UiTreeSnapshot
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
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
    private lateinit var overlayController: BlockingOverlayController

    @Volatile private var cachedRules: List<BlockingRule> = emptyList()
    @Volatile private var cachedOverrides: List<OverrideGrant> = emptyList()
    @Volatile private var masterEnabled: Boolean = true
    @Volatile private var estimatedMinutesPerShort: Int = 5

    @Volatile private var lastEvaluatedAtMs: Long = 0L
    @Volatile private var lastEnforcedAtMs: Long = 0L
    @Volatile private var lastEnforcedRuleId: String? = null
    @Volatile private var lastTrackedRuleId: String? = null
    @Volatile private var lastTrackedAtMs: Long = 0L

    private val isEvaluating = AtomicBoolean(false)

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayController = BlockingOverlayController(applicationContext)
        _isConnected.value = true

        serviceScope.launch {
            ruleRepository.enabledRules.collectLatest { rules -> cachedRules = rules }
        }
        serviceScope.launch {
            preferencesRepository.preferences.collectLatest { prefs ->
                masterEnabled = prefs.masterBlockingEnabled
                estimatedMinutesPerShort = prefs.estimatedMinutesPerShortBlock
            }
        }
        serviceScope.launch {
            analyticsRepository.observeActiveOverrides().collectLatest { grants ->
                cachedOverrides = grants
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !masterEnabled) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg in IGNORED_PACKAGES) return

        val rules = cachedRules
        if (rules.isEmpty() || !blockingEngine.shouldInspectPackage(pkg, rules)) return

        val now = System.currentTimeMillis()
        if (now - lastEvaluatedAtMs < EVENT_THROTTLE_MS) return
        lastEvaluatedAtMs = now

        if (!isEvaluating.compareAndSet(false, true)) return

        val root = try {
            rootInActiveWindow
        } catch (_: Exception) {
            isEvaluating.set(false)
            return
        }

        if (root == null) {
            isEvaluating.set(false)
            return
        }

        val nodeMap = HashMap<String, AccessibilityNodeInfo>(64)
        val snapshot = buildSnapshot(root, pkg, now, nodeMap)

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
                    BlockDecision.Allow -> Unit

                    is BlockDecision.AllowTemporarily -> Unit

                    is BlockDecision.AllowAndTrackUsage -> {
                        trackAllowanceUsage(decision.rule, pkg, now)
                    }

                    is BlockDecision.Block -> {
                        if (now - lastEnforcedAtMs >= ENFORCEMENT_COOLDOWN_MS || lastEnforcedRuleId != decision.rule.id) {
                            lastEnforcedAtMs = now
                            lastEnforcedRuleId = decision.rule.id
                            enforceBlock(decision, nodeMap)
                        }
                    }
                }
            } finally {
                isEvaluating.set(false)
            }
        }
    }

    private suspend fun trackAllowanceUsage(rule: BlockingRule, pkg: String, nowMs: Long) {
        val elapsedSec = if (lastTrackedRuleId == rule.id && nowMs - lastTrackedAtMs in 500L..10_000L) {
            ((nowMs - lastTrackedAtMs) / 1000L).toInt().coerceAtLeast(1)
        } else {
            1
        }
        lastTrackedRuleId = rule.id
        lastTrackedAtMs = nowMs
        analyticsRepository.incrementMeasuredFeatureSeconds(
            ruleId = rule.id,
            packageName = pkg,
            feature = rule.targetFeature,
            deltaSeconds = elapsedSec,
        )
    }

    private suspend fun enforceBlock(
        decision: BlockDecision.Block,
        nodeMap: Map<String, AccessibilityNodeInfo>,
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
                val intent = Intent(this, InterventionActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(InterventionActivity.EXTRA_RULE_ID, rule.id)
                    putExtra(InterventionActivity.EXTRA_RULE_NAME, rule.name)
                    putExtra(InterventionActivity.EXTRA_REASON, decision.reason)
                    putExtra(InterventionActivity.EXTRA_MESSAGE, message)
                    putExtra(InterventionActivity.EXTRA_CAN_OVERRIDE, decision.canTemporaryOverride)
                    putExtra(InterventionActivity.EXTRA_OVERRIDE_MINUTES, rule.overridePolicy.durationMinutes)
                }
                startActivity(intent)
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
                }
            },
        )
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

    override fun onInterrupt() {
        overlayController.dismiss()
    }

    override fun onDestroy() {
        _isConnected.value = false
        if (::overlayController.isInitialized) {
            overlayController.dismiss()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private const val EVENT_THROTTLE_MS = 120L
        private const val ENFORCEMENT_COOLDOWN_MS = 1_200L
        private const val MAX_TREE_DEPTH = 18
        private const val MAX_TREE_NODES = 250

        private val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
        )
    }
}
