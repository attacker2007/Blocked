package com.blocked.app.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.blockedDataStore: DataStore<Preferences> by preferencesDataStore(name = "blocked_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AppLanguage(val tag: String) { SYSTEM(""), ENGLISH("en"), ARABIC("ar") }
enum class ParentalModeRole { SELF_CONTROL, PARENT, CHILD }

data class BlockedPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val onboardingCompleted: Boolean = false,
    val masterBlockingEnabled: Boolean = true,
    val vpnBlockingEnabled: Boolean = false,
    val estimatedMinutesPerShortBlock: Int = 5,
    val parentalModeRole: ParentalModeRole = ParentalModeRole.SELF_CONTROL,
    val parentalPinHash: String = "",
    val parentalPinSalt: String = "",
    val parentalDeviceCode: String = "",
    val cloudSyncEnabled: Boolean = false,
    val cloudSyncBaseUrl: String = "",
    val cloudSyncBearerToken: String = "",
    val lastSyncEpochMs: Long = 0L,
    val accessibilityDisclosureAccepted: Boolean = false,
    val vpnDisclosureAccepted: Boolean = false,
    val usageDisclosureAccepted: Boolean = false,
)

@Singleton
class BlockedPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MASTER_BLOCKING_ENABLED = booleanPreferencesKey("master_blocking_enabled")
        val VPN_BLOCKING_ENABLED = booleanPreferencesKey("vpn_blocking_enabled")
        val ESTIMATED_MINUTES_PER_SHORT = intPreferencesKey("estimated_minutes_per_short_block")
        val PARENTAL_ROLE = stringPreferencesKey("parental_mode_role")
        val PARENTAL_PIN_HASH = stringPreferencesKey("parental_pin_hash")
        val PARENTAL_PIN_SALT = stringPreferencesKey("parental_pin_salt")
        val PARENTAL_DEVICE_CODE = stringPreferencesKey("parental_device_code")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val CLOUD_SYNC_BASE_URL = stringPreferencesKey("cloud_sync_base_url")
        val CLOUD_SYNC_TOKEN = stringPreferencesKey("cloud_sync_bearer_token")
        val LAST_SYNC_EPOCH_MS = longPreferencesKey("last_sync_epoch_ms")
        val ACCESSIBILITY_DISCLOSURE = booleanPreferencesKey("accessibility_disclosure_accepted")
        val VPN_DISCLOSURE = booleanPreferencesKey("vpn_disclosure_accepted")
        val USAGE_DISCLOSURE = booleanPreferencesKey("usage_disclosure_accepted")
    }

    val preferences: Flow<BlockedPreferences> = context.blockedDataStore.data.map { p ->
        BlockedPreferences(
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            appLanguage = p[Keys.APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM,
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            masterBlockingEnabled = p[Keys.MASTER_BLOCKING_ENABLED] ?: true,
            vpnBlockingEnabled = p[Keys.VPN_BLOCKING_ENABLED] ?: false,
            estimatedMinutesPerShortBlock = (p[Keys.ESTIMATED_MINUTES_PER_SHORT] ?: 5).coerceIn(1, 30),
            parentalModeRole = p[Keys.PARENTAL_ROLE]?.let {
                runCatching { ParentalModeRole.valueOf(it) }.getOrNull()
            } ?: ParentalModeRole.SELF_CONTROL,
            parentalPinHash = p[Keys.PARENTAL_PIN_HASH].orEmpty(),
            parentalPinSalt = p[Keys.PARENTAL_PIN_SALT].orEmpty(),
            parentalDeviceCode = p[Keys.PARENTAL_DEVICE_CODE].orEmpty(),
            cloudSyncEnabled = p[Keys.CLOUD_SYNC_ENABLED] ?: false,
            cloudSyncBaseUrl = p[Keys.CLOUD_SYNC_BASE_URL].orEmpty(),
            cloudSyncBearerToken = p[Keys.CLOUD_SYNC_TOKEN].orEmpty(),
            lastSyncEpochMs = p[Keys.LAST_SYNC_EPOCH_MS] ?: 0L,
            accessibilityDisclosureAccepted = p[Keys.ACCESSIBILITY_DISCLOSURE] ?: false,
            vpnDisclosureAccepted = p[Keys.VPN_DISCLOSURE] ?: false,
            usageDisclosureAccepted = p[Keys.USAGE_DISCLOSURE] ?: false,
        )
    }

    suspend fun current(): BlockedPreferences = preferences.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.blockedDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.blockedDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.blockedDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setMasterBlockingEnabled(enabled: Boolean) {
        context.blockedDataStore.edit { it[Keys.MASTER_BLOCKING_ENABLED] = enabled }
    }

    suspend fun setVpnBlockingEnabled(enabled: Boolean) {
        context.blockedDataStore.edit { it[Keys.VPN_BLOCKING_ENABLED] = enabled }
    }

    suspend fun setEstimatedMinutesPerShort(minutes: Int) {
        context.blockedDataStore.edit { it[Keys.ESTIMATED_MINUTES_PER_SHORT] = minutes.coerceIn(1, 30) }
    }

    suspend fun setDisclosureAccepted(accessibility: Boolean? = null, vpn: Boolean? = null, usage: Boolean? = null) {
        context.blockedDataStore.edit { prefs ->
            accessibility?.let { prefs[Keys.ACCESSIBILITY_DISCLOSURE] = it }
            vpn?.let { prefs[Keys.VPN_DISCLOSURE] = it }
            usage?.let { prefs[Keys.USAGE_DISCLOSURE] = it }
        }
    }

    suspend fun setParentalMode(role: ParentalModeRole, deviceCode: String) {
        context.blockedDataStore.edit {
            it[Keys.PARENTAL_ROLE] = role.name
            it[Keys.PARENTAL_DEVICE_CODE] = deviceCode
        }
    }

    suspend fun setParentalPin(hashBase64: String, saltBase64: String) {
        context.blockedDataStore.edit {
            it[Keys.PARENTAL_PIN_HASH] = hashBase64
            it[Keys.PARENTAL_PIN_SALT] = saltBase64
        }
    }

    suspend fun setCloudSyncConfig(enabled: Boolean, baseUrl: String, bearerToken: String) {
        context.blockedDataStore.edit {
            it[Keys.CLOUD_SYNC_ENABLED] = enabled
            it[Keys.CLOUD_SYNC_BASE_URL] = baseUrl.trim().trimEnd('/')
            it[Keys.CLOUD_SYNC_TOKEN] = bearerToken.trim()
        }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        context.blockedDataStore.edit { it[Keys.LAST_SYNC_EPOCH_MS] = epochMs }
    }

    suspend fun clearAll() {
        context.blockedDataStore.edit { it.clear() }
    }
}
