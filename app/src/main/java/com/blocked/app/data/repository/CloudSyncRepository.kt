package com.blocked.app.data.repository

import com.blocked.app.data.local.db.RuleDao
import com.blocked.app.data.local.db.RuleEntityMapper
import com.blocked.app.data.local.db.SyncQueueDao
import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SyncRuleDto(
    val id: String,
    val name: String,
    val targetPackage: String? = null,
    val targetFeature: String,
    val blockingMethod: String,
    val enforcementBehaviour: String,
    val isEnabled: Boolean,
    val priority: Int,
    val dailyAllowanceSeconds: Int? = null,
    val customMessage: String = "",
    val domainPatterns: List<String> = emptyList(),
    val urlPatterns: List<String> = emptyList(),
    val subredditPatterns: List<String> = emptyList(),
    val allowTemporaryOverride: Boolean = true,
    val overrideDurationMinutes: Int = 5,
    val maxOverridesPerDay: Int = 2,
    val updatedAtEpochMs: Long,
    val deleted: Boolean = false,
)

@Serializable
private data class SyncRequestDto(
    val sinceEpochMs: Long,
    val mutations: List<SyncRuleDto>,
)

@Serializable
private data class SyncResponseDto(
    val serverEpochMs: Long,
    val changes: List<SyncRuleDto> = emptyList(),
)

sealed interface SyncResult {
    data object NotConfigured : SyncResult
    data class Success(val pushedCount: Int, val pulledCount: Int) : SyncResult
    data class OfflineOrFailed(val message: String) : SyncResult
}

/**
 * Optional HTTPS sync client targeting the server-side Sync API backed by Neon PostgreSQL.
 *
 * Security & offline-first guarantees:
 * - Never embeds PostgreSQL credentials or privileged keys.
 * - Requires HTTPS endpoint (rejects plain HTTP except localhost dev checks).
 * - Failure never affects local rule enforcement.
 */
@Singleton
class CloudSyncRepository @Inject constructor(
    private val ruleDao: RuleDao,
    private val syncQueueDao: SyncQueueDao,
    private val preferencesRepository: BlockedPreferencesRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun syncNow(): SyncResult = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.current()
        if (!prefs.cloudSyncEnabled || prefs.cloudSyncBaseUrl.isBlank() || prefs.cloudSyncBearerToken.isBlank()) {
            return@withContext SyncResult.NotConfigured
        }
        val baseUrl = prefs.cloudSyncBaseUrl.trimEnd('/')
        if (!baseUrl.startsWith("https://")) {
            return@withContext SyncResult.OfflineOrFailed("Sync endpoint must use HTTPS.")
        }

        val queued = syncQueueDao.peekBatch(100)
        val ruleIds = queued.map { it.ruleId }.distinct()
        val entities = if (ruleIds.isNotEmpty()) ruleDao.getByIdsIncludingDeleted(ruleIds) else emptyList()

        val mutations = entities.map { entity ->
            val domain = RuleEntityMapper.toDomain(entity)
            SyncRuleDto(
                id = domain.id,
                name = domain.name,
                targetPackage = domain.targetPackage,
                targetFeature = domain.targetFeature.name,
                blockingMethod = domain.blockingMethod.name,
                enforcementBehaviour = domain.enforcementBehaviour.name,
                isEnabled = domain.isEnabled,
                priority = domain.priority,
                dailyAllowanceSeconds = domain.dailyAllowance.limitSeconds.takeIf { domain.dailyAllowance.enabled },
                customMessage = domain.customMessage,
                domainPatterns = domain.domainPatterns,
                urlPatterns = domain.urlPatterns,
                subredditPatterns = domain.subredditPatterns,
                allowTemporaryOverride = domain.overridePolicy.allowTemporaryOverride,
                overrideDurationMinutes = domain.overridePolicy.durationMinutes,
                maxOverridesPerDay = domain.overridePolicy.maxOverridesPerDay,
                updatedAtEpochMs = domain.updatedAtEpochMs,
                deleted = entity.deletedAtEpochMs != null,
            )
        }

        return@withContext try {
            val url = URL("$baseUrl/v1/sync/rules")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 8_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${prefs.cloudSyncBearerToken}")
            }
            val body = json.encodeToString(SyncRequestDto(sinceEpochMs = prefs.lastSyncEpochMs, mutations = mutations))
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext SyncResult.OfflineOrFailed("Server returned HTTP $code")
            }
            val responseText = conn.inputStream.bufferedReader().use { it.readText() }
            val response = json.decodeFromString<SyncResponseDto>(responseText)

            if (queued.isNotEmpty()) {
                syncQueueDao.deleteByIds(queued.map { it.id })
            }
            preferencesRepository.setLastSyncEpochMs(response.serverEpochMs)
            SyncResult.Success(pushedCount = mutations.size, pulledCount = response.changes.size)
        } catch (ex: Exception) {
            SyncResult.OfflineOrFailed(ex.message ?: "Network unavailable")
        }
    }
}
