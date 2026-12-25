package com.blocked.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayDisabled
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.engine.PermissionHealth
import com.blocked.app.ui.components.BlockedCard
import com.blocked.app.ui.components.StatusPill
import com.blocked.app.ui.theme.LocalBlockedColors

@Composable
fun OnboardingScreen(
    health: PermissionHealth,
    onAcceptDisclosures: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onEnableYouTubeShorts: () -> Unit,
    onFinish: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var consentChecked by remember { mutableStateOf(false) }
    var ytRuleEnabled by remember { mutableStateOf(false) }
    val semantic = LocalBlockedColors.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Progress dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(4) { idx ->
                    val active = idx == step
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(if (active) 24.dp else 8.dp)
                            .background(
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape,
                            ),
                    )
                }
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                label = "onboarding_step",
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    when (currentStep) {
                        0 -> {
                            IconBadge(Icons.Rounded.Shield)
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = stringResource(R.string.onb_step1_title),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.onb_step1_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        1 -> {
                            IconBadge(Icons.Rounded.Lock)
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = stringResource(R.string.onb_step2_title),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.onb_step2_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        2 -> {
                            Text(
                                text = stringResource(R.string.onb_step3_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.onb_step3_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            DisclosureCard(
                                icon = Icons.Rounded.AccessibilityNew,
                                title = stringResource(R.string.onb_disclosure_accessibility_title),
                                body = stringResource(R.string.onb_disclosure_accessibility_body),
                                granted = health.accessibilityEnabled,
                                actionEnabled = consentChecked,
                                onGrant = {
                                    onAcceptDisclosures()
                                    onRequestAccessibility()
                                },
                            )
                            Spacer(Modifier.height(10.dp))
                            DisclosureCard(
                                icon = Icons.Rounded.BarChart,
                                title = stringResource(R.string.onb_disclosure_usage_title),
                                body = stringResource(R.string.onb_disclosure_usage_body),
                                granted = health.usageAccessGranted,
                                actionEnabled = consentChecked,
                                onGrant = {
                                    onAcceptDisclosures()
                                    onRequestUsageAccess()
                                },
                            )
                            Spacer(Modifier.height(10.dp))
                            DisclosureCard(
                                icon = Icons.Rounded.VpnKey,
                                title = stringResource(R.string.onb_disclosure_vpn_title),
                                body = stringResource(R.string.onb_disclosure_vpn_body),
                                granted = health.vpnConsentGranted,
                                actionEnabled = false,
                                showAction = false,
                                onGrant = {},
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Checkbox(
                                    checked = consentChecked,
                                    onCheckedChange = {
                                        consentChecked = it
                                        if (it) onAcceptDisclosures()
                                    },
                                )
                                Text(
                                    text = stringResource(R.string.onb_disclosure_consent),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }

                        else -> {
                            IconBadge(Icons.Rounded.PlayDisabled)
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = stringResource(R.string.onb_step4_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.onb_step4_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(20.dp))
                            if (ytRuleEnabled) {
                                BlockedCard(containerColor = semantic.successContainer) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = semantic.onSuccessContainer,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.onb_yt_rule_added),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = semantic.onSuccessContainer,
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        onEnableYouTubeShorts()
                                        ytRuleEnabled = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.onb_create_yt_rule))
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    TextButton(onClick = { step-- }) {
                        Text(stringResource(R.string.action_back))
                    }
                } else {
                    TextButton(onClick = onFinish) {
                        Text(stringResource(R.string.action_skip))
                    }
                }

                Button(
                    onClick = {
                        if (step < 3) step++ else onFinish()
                    },
                    enabled = step != 2 || consentChecked,
                ) {
                    Text(
                        stringResource(
                            if (step < 3) R.string.action_continue else R.string.action_get_started,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(20.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(34.dp),
        )
    }
}

@Composable
private fun DisclosureCard(
    icon: ImageVector,
    title: String,
    body: String,
    granted: Boolean,
    actionEnabled: Boolean,
    showAction: Boolean = true,
    onGrant: () -> Unit,
) {
    val semantic = LocalBlockedColors.current
    BlockedCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            StatusPill(
                text = stringResource(if (granted) R.string.status_granted else R.string.status_missing),
                containerColor = if (granted) semantic.successContainer else semantic.warningContainer,
                contentColor = if (granted) semantic.onSuccessContainer else semantic.onWarningContainer,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (showAction && !granted) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onGrant, enabled = actionEnabled) {
                Text(stringResource(R.string.action_grant))
            }
        }
    }
}
