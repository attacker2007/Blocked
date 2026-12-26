package com.blocked.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blocked.app.R
import com.blocked.app.ui.theme.LocalBlockedColors
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.CompatibilityTier
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.TargetFeature

@Composable
fun BlockedCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val semantic = LocalBlockedColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, semantic.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun CompatibilityBadge(tier: CompatibilityTier, modifier: Modifier = Modifier) {
    val semantic = LocalBlockedColors.current
    val (labelRes, bg, fg) = when (tier) {
        CompatibilityTier.TESTED_PRIMARY ->
            Triple(R.string.badge_primary, semantic.successContainer, semantic.onSuccessContainer)
        CompatibilityTier.BEST_EFFORT_UI ->
            Triple(R.string.badge_best_effort, semantic.warningContainer, semantic.onWarningContainer)
        CompatibilityTier.NETWORK_DNS ->
            Triple(R.string.badge_network_dns, semantic.infoContainer, semantic.onInfoContainer)
        CompatibilityTier.SYSTEM_API ->
            Triple(R.string.badge_system_api, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
    }
    StatusPill(text = stringResource(labelRes), containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    badge: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        badge?.invoke()
    }
}

@Composable
fun TargetFeature.label(): String = stringResource(
    when (this) {
        TargetFeature.YOUTUBE_SHORTS -> R.string.feature_youtube_shorts
        TargetFeature.INSTAGRAM_REELS -> R.string.feature_instagram_reels
        TargetFeature.TIKTOK_FOR_YOU -> R.string.feature_tiktok_for_you
        TargetFeature.REDDIT_FEEDS -> R.string.feature_reddit_feeds
        TargetFeature.BROWSER_URL_PATTERN -> R.string.feature_browser_url_pattern
        TargetFeature.NETWORK_DOMAIN -> R.string.feature_network_domain
        TargetFeature.WHOLE_APP -> R.string.feature_whole_app
    },
)

@Composable
fun BlockingMethod.label(): String = stringResource(
    when (this) {
        BlockingMethod.ACCESSIBILITY_FEATURE -> R.string.method_accessibility_feature
        BlockingMethod.ACCESSIBILITY_APP -> R.string.method_accessibility_app
        BlockingMethod.VPN_LOCAL_DNS -> R.string.method_vpn_local_dns
        BlockingMethod.USAGE_LIMIT -> R.string.method_usage_limit
    },
)

@Composable
fun EnforcementBehaviour.label(): String = stringResource(
    when (this) {
        EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER -> R.string.enforce_back_banner
        EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER -> R.string.enforce_safe_tab
        EnforcementBehaviour.BLOCK_OVERLAY -> R.string.enforce_overlay
        EnforcementBehaviour.VPN_NXDOMAIN -> R.string.enforce_nxdomain
    },
)

@Composable
fun HelpInfoButton(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    IconButton(
        onClick = { open = true },
        modifier = modifier.size(32.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
            contentDescription = stringResource(R.string.help_button_cd, title),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(onClick = { open = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
fun LabelWithHelp(
    text: String,
    helpTitle: String,
    helpDescription: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = text,
            style = style,
            color = MaterialTheme.colorScheme.onSurface,
        )
        HelpInfoButton(title = helpTitle, description = helpDescription)
    }
}

@Composable
fun stringResByKey(key: String): String {
    val context = androidx.compose.ui.platform.LocalContext.current
    val id = context.resources.getIdentifier(key, "string", context.packageName)
    return if (id != 0) stringResource(id) else key
}
