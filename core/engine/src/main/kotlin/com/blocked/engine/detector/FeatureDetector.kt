package com.blocked.engine.detector

import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DetectionResult
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiTreeSnapshot

interface FeatureDetector {
    val feature: TargetFeature
    val supportedPackages: Set<String>

    fun supports(packageName: String): Boolean =
        supportedPackages.isEmpty() || packageName in supportedPackages

    fun detect(snapshot: UiTreeSnapshot, rule: BlockingRule): DetectionResult
}

class FeatureDetectorRegistry(
    detectors: List<FeatureDetector> = defaultDetectors(),
) {
    private val byFeature: Map<TargetFeature, FeatureDetector> = detectors.associateBy { it.feature }

    fun detectorFor(feature: TargetFeature): FeatureDetector? = byFeature[feature]

    fun hasDetectorForPackage(packageName: String, activeRules: List<BlockingRule>): Boolean {
        return activeRules.any { rule ->
            if (!rule.isEnabled) return@any false
            when (rule.targetFeature) {
                TargetFeature.WHOLE_APP -> rule.targetPackage == packageName
                TargetFeature.NETWORK_DOMAIN -> false
                TargetFeature.BROWSER_URL_PATTERN ->
                    detectorFor(TargetFeature.BROWSER_URL_PATTERN)?.supports(packageName) == true &&
                        (rule.targetPackage == null || rule.targetPackage == packageName)
                else -> {
                    val detector = detectorFor(rule.targetFeature)
                    detector != null && detector.supports(packageName)
                }
            }
        }
    }

    companion object {
        fun defaultDetectors(): List<FeatureDetector> = listOf(
            YouTubeShortsDetector(),
            InstagramReelsDetector(),
            TikTokForYouDetector(),
            RedditFeedDetector(),
            BrowserUrlDetector(),
        )
    }
}
