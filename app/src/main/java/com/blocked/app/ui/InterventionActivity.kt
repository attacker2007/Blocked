package com.blocked.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.blocked.app.R
import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import com.blocked.app.data.local.prefs.ThemeMode
import com.blocked.app.data.repository.AnalyticsRepository
import com.blocked.app.ui.theme.BlockedTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class InterventionActivity : ComponentActivity() {

    @Inject lateinit var analyticsRepository: AnalyticsRepository
    @Inject lateinit var preferencesRepository: BlockedPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val ruleId = intent.getStringExtra(EXTRA_RULE_ID).orEmpty()
        val ruleName = intent.getStringExtra(EXTRA_RULE_NAME).orEmpty().ifBlank { getString(R.string.app_name) }
        val reason = intent.getStringExtra(EXTRA_REASON).orEmpty()
        val message = intent.getStringExtra(EXTRA_MESSAGE).orEmpty()
            .ifBlank { getString(R.string.intervention_default_message) }
        val canOverride = intent.getBooleanExtra(EXTRA_CAN_OVERRIDE, false)
        val overrideMinutes = intent.getIntExtra(EXTRA_OVERRIDE_MINUTES, 5)

        setContent {
            var themeMode by remember { mutableStateOf(ThemeMode.SYSTEM) }
            LaunchedEffect(Unit) {
                themeMode = preferencesRepository.current().themeMode
            }
            BlockedTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp),
                        )
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = ruleName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        if (reason.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.intervention_reason_prefix, reason),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(Modifier.height(36.dp))
                        Button(
                            onClick = { goHome() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.intervention_back_to_safe))
                        }
                        if (canOverride && ruleId.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    lifecycleScope.launch {
                                        analyticsRepository.grantTemporaryOverride(ruleId, overrideMinutes)
                                        finish()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.intervention_override_minutes, overrideMinutes))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    companion object {
        const val EXTRA_RULE_ID = "rule_id"
        const val EXTRA_RULE_NAME = "rule_name"
        const val EXTRA_REASON = "reason"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_CAN_OVERRIDE = "can_override"
        const val EXTRA_OVERRIDE_MINUTES = "override_minutes"
    }
}
