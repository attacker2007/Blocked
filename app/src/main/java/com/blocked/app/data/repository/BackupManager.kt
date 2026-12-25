package com.blocked.app.data.repository

import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import com.blocked.engine.model.BlockingRule
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BlockedBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val rules: List<BlockingRule>,
    val estimatedMinutesPerShortBlock: Int = 5,
)

@Singleton
class BackupManager @Inject constructor(
    private val ruleRepository: RuleRepository,
    private val analyticsRepository: AnalyticsRepository,
    private val preferencesRepository: BlockedPreferencesRepository,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(): String {
        val rules = ruleRepository.allRules.first()
        val prefs = preferencesRepository.current()
        val payload = BlockedBackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = System.currentTimeMillis(),
            rules = rules,
            estimatedMinutesPerShortBlock = prefs.estimatedMinutesPerShortBlock,
        )
        return json.encodeToString(payload)
    }

    suspend fun importJson(rawJson: String): Result<Int> = runCatching {
        val payload = json.decodeFromString<BlockedBackupPayload>(rawJson)
        require(payload.schemaVersion <= 1) {
            "Unsupported backup schema version: ${payload.schemaVersion}"
        }
        ruleRepository.replaceAllFromBackup(payload.rules)
        preferencesRepository.setEstimatedMinutesPerShort(payload.estimatedMinutesPerShortBlock)
        payload.rules.size
    }

    suspend fun wipeAllLocalData() {
        ruleRepository.clearAllLocal()
        analyticsRepository.clearAllLocal()
        preferencesRepository.clearAll()
    }
}
