package com.blocked.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.data.local.prefs.AppLanguage
import com.blocked.app.data.local.prefs.BlockedPreferences
import com.blocked.app.data.local.prefs.ParentalModeRole
import com.blocked.app.data.local.prefs.ThemeMode
import com.blocked.app.engine.PermissionHealth
import com.blocked.app.ui.components.BlockedCard
import com.blocked.app.ui.components.HelpInfoButton
import com.blocked.app.ui.components.LabelWithHelp
import com.blocked.app.ui.components.StatusPill
import com.blocked.app.ui.theme.LocalBlockedColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: BlockedPreferences,
    health: PermissionHealth,
    vpnRunning: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onToggleVpn: (Boolean) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetEstimatedMinutes: (Int) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (String) -> Unit,
    onWipeAllData: () -> Unit,
    onConfigureParentalMode: (ParentalModeRole, String) -> Unit,
    onSaveCloudConfig: (Boolean, String, String) -> Unit,
    onSyncCloudNow: () -> Unit,
) {
    val semantic = LocalBlockedColors.current
    var showWipeDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    var parentalRole by remember(prefs.parentalModeRole) { mutableStateOf(prefs.parentalModeRole) }
    var pinInput by remember { mutableStateOf("") }

    var cloudEnabled by remember(prefs.cloudSyncEnabled) { mutableStateOf(prefs.cloudSyncEnabled) }
    var cloudUrl by remember(prefs.cloudSyncBaseUrl) { mutableStateOf(prefs.cloudSyncBaseUrl) }
    var cloudToken by remember(prefs.cloudSyncBearerToken) { mutableStateOf(prefs.cloudSyncBearerToken) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        // Engine & Permissions
        item {
            Text(stringResource(R.string.settings_section_engine), style = MaterialTheme.typography.titleMedium)
        }
        item {
            BlockedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.settings_master_toggle), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = prefs.masterBlockingEnabled, onCheckedChange = onToggleMaster)
                }
                Spacer(Modifier.height(10.dp))
                PermissionRow(
                    label = stringResource(R.string.settings_perm_accessibility),
                    granted = health.coreBlockingReady,
                    statusOverride = if (health.accessibilityNeedsReconnect) stringResource(R.string.status_reconnect) else null,
                    helpTitle = stringResource(R.string.help_perm_accessibility_title),
                    helpDescription = stringResource(R.string.help_perm_accessibility_body),
                    onClick = onOpenAccessibilitySettings,
                )
                PermissionRow(
                    label = stringResource(R.string.settings_perm_usage),
                    granted = health.usageAccessGranted,
                    helpTitle = stringResource(R.string.help_perm_usage_title),
                    helpDescription = stringResource(R.string.help_perm_usage_body),
                    onClick = onOpenUsageSettings,
                )
                PermissionRow(
                    label = stringResource(R.string.settings_perm_battery),
                    granted = health.batteryOptimizationIgnored,
                    helpTitle = stringResource(R.string.help_perm_battery_title),
                    helpDescription = stringResource(R.string.help_perm_battery_body),
                    onClick = onOpenBatterySettings,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        LabelWithHelp(
                            text = stringResource(R.string.settings_vpn_toggle),
                            helpTitle = stringResource(R.string.help_perm_vpn_title),
                            helpDescription = stringResource(R.string.help_perm_vpn_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(if (vpnRunning) R.string.settings_vpn_active else R.string.settings_vpn_stopped),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = vpnRunning, onCheckedChange = onToggleVpn)
                }
            }
        }

        // Appearance & Language
        item {
            Text(stringResource(R.string.settings_section_appearance), style = MaterialTheme.typography.titleMedium)
        }
        item {
            BlockedCard {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemeMode.SYSTEM to R.string.theme_system,
                        ThemeMode.LIGHT to R.string.theme_light,
                        ThemeMode.DARK to R.string.theme_dark,
                    ).forEach { (mode, res) ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onSetTheme(mode) },
                            label = { Text(stringResource(res)) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AppLanguage.SYSTEM to R.string.lang_system,
                        AppLanguage.ENGLISH to R.string.lang_english,
                        AppLanguage.ARABIC to R.string.lang_arabic,
                    ).forEach { (lang, res) ->
                        FilterChip(
                            selected = prefs.appLanguage == lang,
                            onClick = { onSetLanguage(lang) },
                            label = { Text(stringResource(res)) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LabelWithHelp(
                    text = "${stringResource(R.string.settings_est_minutes)}: ${prefs.estimatedMinutesPerShortBlock}",
                    helpTitle = stringResource(R.string.help_time_saved_title),
                    helpDescription = stringResource(R.string.help_time_saved_body),
                    style = MaterialTheme.typography.bodySmall,
                )
                Slider(
                    value = prefs.estimatedMinutesPerShortBlock.toFloat(),
                    onValueChange = { onSetEstimatedMinutes(it.roundToInt()) },
                    valueRange = 1f..20f,
                )
            }
        }

        // Privacy & Data
        item {
            Text(stringResource(R.string.settings_section_privacy), style = MaterialTheme.typography.titleMedium)
        }
        item {
            BlockedCard {
                Text(
                    text = stringResource(R.string.settings_privacy_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onExportBackup, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_export_backup))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showImportDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_import_backup))
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { showWipeDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_wipe_data))
                }
            }
        }

        // Parental-Control Mode (Opt-in)
        item {
            LabelWithHelp(
                text = stringResource(R.string.settings_section_parental),
                helpTitle = stringResource(R.string.help_parental_title),
                helpDescription = stringResource(R.string.help_parental_body),
            )
        }
        item {
            BlockedCard {
                Text(
                    text = stringResource(R.string.settings_parental_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ParentalModeRole.SELF_CONTROL to R.string.role_self,
                        ParentalModeRole.PARENT to R.string.role_parent,
                        ParentalModeRole.CHILD to R.string.role_child,
                    ).forEach { (role, res) ->
                        FilterChip(
                            selected = parentalRole == role,
                            onClick = { parentalRole = role },
                            label = { Text(stringResource(res)) },
                        )
                    }
                }
                if (prefs.parentalDeviceCode.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    StatusPill(
                        text = stringResource(R.string.settings_parental_code, prefs.parentalDeviceCode),
                        containerColor = semantic.infoContainer,
                        contentColor = semantic.onInfoContainer,
                    )
                }
                if (parentalRole != ParentalModeRole.SELF_CONTROL) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter(Char::isDigit).take(12) },
                        label = { Text(stringResource(R.string.settings_pin_hint)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        onConfigureParentalMode(parentalRole, pinInput)
                        pinInput = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }

        // Cloud Sync (Optional Neon HTTPS API)
        item {
            LabelWithHelp(
                text = stringResource(R.string.settings_section_cloud),
                helpTitle = stringResource(R.string.help_cloud_title),
                helpDescription = stringResource(R.string.help_cloud_body),
            )
        }
        item {
            BlockedCard {
                Text(
                    text = stringResource(R.string.settings_cloud_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.settings_cloud_enable), modifier = Modifier.weight(1f))
                    Switch(checked = cloudEnabled, onCheckedChange = { cloudEnabled = it })
                }
                if (cloudEnabled) {
                    OutlinedTextField(
                        value = cloudUrl,
                        onValueChange = { cloudUrl = it },
                        label = { Text(stringResource(R.string.settings_cloud_url)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cloudToken,
                        onValueChange = { cloudToken = it },
                        label = { Text(stringResource(R.string.settings_cloud_token)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveCloudConfig(cloudEnabled, cloudUrl, cloudToken) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                    Button(onClick = onSyncCloudNow, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_cloud_sync_now))
                    }
                }
            }
        }

        // Troubleshooting
        item {
            Text(stringResource(R.string.settings_section_troubleshooting), style = MaterialTheme.typography.titleMedium)
        }
        item {
            BlockedCard {
                Text(
                    text = stringResource(R.string.settings_trouble_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onOpenAppInfo) {
                    Text(stringResource(R.string.settings_open_app_info))
                }
            }
        }
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text(stringResource(R.string.settings_wipe_confirm_title)) },
            text = { Text(stringResource(R.string.settings_wipe_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeDialog = false
                        onWipeAllData()
                    },
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(stringResource(R.string.settings_import_backup)) },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onImportBackup(importText)
                        importText = ""
                        showImportDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    statusOverride: String? = null,
    helpTitle: String? = null,
    helpDescription: String? = null,
    onClick: () -> Unit,
) {
    val semantic = LocalBlockedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = label, style = MaterialTheme.typography.bodyMedium)
                if (helpTitle != null && helpDescription != null) {
                    HelpInfoButton(title = helpTitle, description = helpDescription)
                }
            }
            StatusPill(
                text = statusOverride ?: stringResource(if (granted) R.string.status_granted else R.string.status_missing),
                containerColor = if (granted) semantic.successContainer else semantic.warningContainer,
                contentColor = if (granted) semantic.onSuccessContainer else semantic.onWarningContainer,
            )
        }
        TextButton(onClick = onClick) {
            Text(stringResource(R.string.action_open_settings))
        }
    }
}
