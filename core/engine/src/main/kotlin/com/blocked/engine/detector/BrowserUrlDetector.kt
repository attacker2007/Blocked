package com.blocked.engine.detector

import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DetectionMatch
import com.blocked.engine.model.DetectionResult
import com.blocked.engine.model.DetectionSource
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiTreeSnapshot

/**
 * Extracts the active address bar URL from supported Android browsers ONLY when
 * active URL-pattern rules exist. Whitelist exceptions always take precedence.
 */
class BrowserUrlDetector : FeatureDetector {

    override val feature: TargetFeature = TargetFeature.BROWSER_URL_PATTERN
    override val supportedPackages: Set<String> = BROWSER_ADDRESS_BAR_IDS.keys

    override fun detect(snapshot: UiTreeSnapshot, rule: BlockingRule): DetectionResult {
        val barIds = BROWSER_ADDRESS_BAR_IDS[snapshot.packageName] ?: return DetectionResult.NotMatched
        if (rule.targetPackage != null && rule.targetPackage != snapshot.packageName) {
            return DetectionResult.NotMatched
        }
        val patterns = rule.urlPatterns.map { it.trim() }.filter { it.isNotEmpty() }
        if (patterns.isEmpty()) return DetectionResult.NotMatched

        val urlNode = snapshot.visibleNodes.firstOrNull { node ->
            node.shortViewId in barIds && !node.text.isNullOrBlank()
        } ?: return DetectionResult.NotMatched

        val rawUrl = urlNode.text!!.trim()
        val normalizedUrl = normalizeUrl(rawUrl)

        val whitelisted = rule.exceptions
            .filter {
                it.type == ExceptionType.WHITELIST_URL_PATTERN ||
                    it.type == ExceptionType.WHITELIST_DOMAIN
            }
            .any { matchesUrlPattern(normalizedUrl, it.pattern) }

        if (whitelisted) return DetectionResult.NotMatched

        val matchedPattern = patterns.firstOrNull { matchesUrlPattern(normalizedUrl, it) }
            ?: return DetectionResult.NotMatched

        return DetectionResult.Matched(
            DetectionMatch(
                feature = TargetFeature.BROWSER_URL_PATTERN,
                confidence = 0.94f,
                source = DetectionSource.URL_BAR,
                detail = "Matched URL pattern '$matchedPattern' against '$normalizedUrl'",
                matchedValue = normalizedUrl,
                matchedPackage = snapshot.packageName,
            ),
        )
    }

    companion object {
        val BROWSER_ADDRESS_BAR_IDS: Map<String, Set<String>> = mapOf(
            "com.android.chrome" to setOf("url_bar"),
            "com.chrome.beta" to setOf("url_bar"),
            "com.chrome.dev" to setOf("url_bar"),
            "com.brave.browser" to setOf("url_bar"),
            "com.microsoft.emmx" to setOf("url_bar"),
            "org.mozilla.firefox" to setOf("mozac_browser_toolbar_url_view", "url_bar_title"),
            "org.mozilla.firefox_beta" to setOf("mozac_browser_toolbar_url_view", "url_bar_title"),
            "com.sec.android.app.sbrowser" to setOf("location_bar_edit_text"),
            "com.opera.browser" to setOf("url_field"),
            "com.duckduckgo.mobile.android" to setOf("omnibarTextInput"),
        )

        fun normalizeUrl(raw: String): String {
            return raw.trim()
                .lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .removePrefix("m.")
        }

        fun matchesUrlPattern(normalizedUrl: String, rawPattern: String): Boolean {
            val pattern = normalizeUrl(rawPattern).trimEnd('/')
            if (pattern.isEmpty()) return false
            val regexStr = buildString {
                append("^")
                val hasWildcard = pattern.contains('*')
                var i = 0
                while (i < pattern.length) {
                    val ch = pattern[i]
                    if (ch == '*') {
                        append(".*")
                    } else if (ch in ".+?^\${}()|[]\\") {
                        append('\\').append(ch)
                    } else {
                        append(ch)
                    }
                    i++
                }
                if (!hasWildcard) {
                    append("(/.*|\\?.*|#.*)?$")
                } else {
                    append("$")
                }
            }
            val urlHost = normalizedUrl.substringBefore('/').substringBefore('?')
            val patternHost = pattern.substringBefore('/').substringBefore('?')
            if (Regex(regexStr).matches(normalizedUrl)) return true
            // Allow subdomain match when pattern has a specific host (e.g. "youtube.com/shorts/*")
            if (!patternHost.contains('*') && urlHost.endsWith(".$patternHost")) {
                val stripped = normalizedUrl.replaceFirst(Regex("^[^/]+\\.$patternHost"), patternHost)
                return Regex(regexStr).matches(stripped)
            }
            return false
        }
    }
}
