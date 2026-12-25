package com.blocked.app

import com.blocked.app.data.local.db.RuleEntityMapper
import com.blocked.app.data.repository.BlockedBackupPayload
import com.blocked.app.data.repository.ParentalAuthManager
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleException
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDataLayerTest {

    @Test
    fun ruleEntityMapperRoundTripsAllRuleFields() {
        val original = BlockingRule(
            id = "rule-123",
            name = "YouTube Shorts Guard",
            targetPackage = "com.google.android.youtube",
            targetFeature = TargetFeature.YOUTUBE_SHORTS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            enforcementBehaviour = EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER,
            isEnabled = true,
            schedule = RuleSchedule(
                alwaysActive = false,
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                startMinute = 540,
                endMinute = 1020,
                timezoneId = "UTC",
            ),
            dailyAllowance = DailyAllowance(enabled = true, limitSeconds = 600),
            exceptions = listOf(RuleException("e1", ExceptionType.WHITELIST_CHANNEL, "@mitocw")),
            overridePolicy = OverridePolicy(allowTemporaryOverride = true, durationMinutes = 5, maxOverridesPerDay = 2),
            customMessage = "Stay focused!",
            priority = 200,
            domainPatterns = listOf("example.com"),
            urlPatterns = listOf("youtube.com/shorts/*"),
            subredditPatterns = listOf("memes"),
            isParentManaged = false,
            updatedAtEpochMs = 123456789L,
        )

        val entity = RuleEntityMapper.toEntity(original)
        val decoded = RuleEntityMapper.toDomain(entity)

        assertEquals(original, decoded)
    }

    @Test
    fun parentalAuthManagerHashesAndVerifiesWithUniqueSalts() {
        val manager = ParentalAuthManager()
        val first = manager.hashPin("4829")
        val second = manager.hashPin("4829")

        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
        assertTrue(manager.verifyPin("4829", first.hashBase64, first.saltBase64))
        assertFalse(manager.verifyPin("0000", first.hashBase64, first.saltBase64))
        assertFalse(manager.verifyPin("", first.hashBase64, first.saltBase64))

        val code = manager.generateDeviceCode()
        assertEquals(9, code.length)
        assertEquals('-', code[4])
    }

    @Test(expected = IllegalArgumentException::class)
    fun parentalAuthManagerRejectsShortPin() {
        ParentalAuthManager().hashPin("12")
    }

    @Test
    fun backupPayloadRoundTripsJsonCleanly() {
        val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
        val payload = BlockedBackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 999L,
            rules = listOf(
                BlockingRule(
                    id = "b1",
                    name = "Block Domains",
                    targetFeature = TargetFeature.NETWORK_DOMAIN,
                    blockingMethod = BlockingMethod.VPN_LOCAL_DNS,
                    enforcementBehaviour = EnforcementBehaviour.VPN_NXDOMAIN,
                    domainPatterns = listOf("ads.example.com"),
                ),
            ),
            estimatedMinutesPerShortBlock = 7,
        )
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<BlockedBackupPayload>(encoded)

        assertEquals(payload, decoded)
    }
}
