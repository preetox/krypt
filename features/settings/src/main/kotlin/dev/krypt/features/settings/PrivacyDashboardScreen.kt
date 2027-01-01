package dev.krypt.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.browser.engine.ClearDataType
import dev.krypt.core.common.displayHost
import dev.krypt.core.common.extractHost
import dev.krypt.core.common.isInternalUrl
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.privacy.BlockCategory
import dev.krypt.privacy.BlockedEvent
import dev.krypt.privacy.CookiePolicy
import dev.krypt.privacy.HttpsOnlyMode
import dev.krypt.privacy.PrivacySettings
import dev.krypt.privacy.PrivacyTotals
import dev.krypt.privacy.SitePrivacyStats
import dev.krypt.privacy.TrackingProtectionLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyDashboardScreen(
    settings: PrivacySettings,
    totals: PrivacyTotals,
    currentSiteUrl: String? = null,
    currentSiteStats: SitePrivacyStats? = null,
    isPrivateTab: Boolean = false,
    onToggleSiteException: (String) -> Unit,
    onClearBrowsingData: (Set<ClearDataType>) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    var showClearDialog by remember { mutableStateOf(false) }

    val hasActiveSite = !currentSiteUrl.isNullOrBlank() && !isInternalUrl(currentSiteUrl)
    val siteHost = remember(currentSiteUrl) {
        if (hasActiveSite) displayHost(currentSiteUrl.orEmpty()) else ""
    }
    val siteKey = remember(currentSiteUrl) {
        if (hasActiveSite) {
            extractHost(currentSiteUrl.orEmpty()).orEmpty().lowercase()
        } else {
            ""
        }
    }
    val resolvedSiteStats = remember(currentSiteStats, totals.perSite, siteKey) {
        currentSiteStats ?: totals.perSite[siteKey] ?: SitePrivacyStats(host = siteKey)
    }
    val isSiteExcepted = remember(settings.siteExceptions, currentSiteUrl) {
        hasActiveSite && settings.isSiteExcepted(currentSiteUrl.orEmpty())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OverlayTopBar(
            title = "Privacy Dashboard",
            subtitle = if (isPrivateTab) "Ephemeral private session stats" else "Live counts reported by GeckoView",
            onDismiss = onDismiss,
            trailing = {
                Text(
                    text = "Settings",
                    color = colors.holoCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero total card (real counters only)
            SettingsCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = totals.totalBlocked.toString(),
                                color = colors.primaryText,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isPrivateTab) "Blocked in private session" else "Total requests blocked",
                                color = colors.secondaryText,
                                fontSize = 13.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.holoCyan.copy(alpha = 0.14f))
                                .border(0.75.dp, colors.holoCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = KryptIcons.ShieldCheck,
                                contentDescription = null,
                                tint = colors.holoCyan,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    HorizontalDivider(color = colors.subtleBorder, thickness = 0.75.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CounterTile(
                            label = "Trackers",
                            count = totals.trackersBlocked,
                            accent = colors.holoCyan,
                            modifier = Modifier.weight(1f),
                        )
                        CounterTile(
                            label = "Ads",
                            count = totals.adsBlocked,
                            accent = colors.privateAccent,
                            modifier = Modifier.weight(1f),
                        )
                        CounterTile(
                            label = "Cookies",
                            count = totals.cookiesBlocked,
                            accent = colors.warning,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CounterTile(
                            label = "Fingerprinters",
                            count = totals.fingerprintersBlocked,
                            accent = colors.secure,
                            modifier = Modifier.weight(1f),
                        )
                        CounterTile(
                            label = "Cryptominers",
                            count = totals.cryptominersBlocked,
                            accent = colors.danger,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Protection summary pills
            SectionHeader("Active policy")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(
                    label = when (settings.trackingProtectionLevel) {
                        TrackingProtectionLevel.STRICT -> "Tracking: Strict"
                        TrackingProtectionLevel.STANDARD -> "Tracking: Standard"
                        TrackingProtectionLevel.OFF -> "Tracking: Off"
                    },
                    tint = if (settings.trackingProtectionLevel == TrackingProtectionLevel.OFF) {
                        colors.warning
                    } else {
                        colors.holoCyan
                    },
                )
                StatusPill(
                    label = when (settings.cookiePolicy) {
                        CookiePolicy.ISOLATE_CROSS_SITE -> "Cookies: Isolated"
                        CookiePolicy.BLOCK_THIRD_PARTY -> "Cookies: No 3rd-party"
                        CookiePolicy.BLOCK_TRACKERS_ONLY -> "Cookies: Block trackers"
                        CookiePolicy.ALLOW_ALL -> "Cookies: Allow all"
                    },
                    tint = if (settings.cookiePolicy == CookiePolicy.ALLOW_ALL) {
                        colors.warning
                    } else {
                        colors.privateAccent
                    },
                )
                StatusPill(
                    label = when (settings.httpsOnlyMode) {
                        HttpsOnlyMode.HTTPS_ONLY -> "HTTPS-only"
                        HttpsOnlyMode.HTTPS_ONLY_PRIVATE -> "HTTPS-only (private)"
                        HttpsOnlyMode.OFF -> "HTTPS-only: Off"
                    },
                    tint = if (settings.httpsOnlyMode == HttpsOnlyMode.OFF) {
                        colors.warning
                    } else {
                        colors.secure
                    },
                )
                StatusPill(
                    label = "DNS: ${settings.dnsMode.displayName}",
                    tint = colors.secondaryText,
                )
            }

            // Current site section
            if (hasActiveSite && currentSiteUrl != null) {
                SectionHeader("Current site")
                SettingsCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = siteHost,
                                    color = colors.primaryText,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isSiteExcepted) "Paused for this site" else "Active",
                                    color = if (isSiteExcepted) colors.warning else colors.secure,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Switch(
                                checked = !isSiteExcepted,
                                onCheckedChange = { onToggleSiteException(currentSiteUrl) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.background,
                                    checkedTrackColor = colors.secure,
                                    uncheckedThumbColor = colors.secondaryText,
                                    uncheckedTrackColor = colors.secondarySurface,
                                    uncheckedBorderColor = colors.subtleBorder,
                                ),
                            )
                        }

                        HorizontalDivider(color = colors.subtleBorder, thickness = 0.75.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Blocked on this site",
                                color = colors.secondaryText,
                                fontSize = 13.sp,
                            )
                            Text(
                                text = resolvedSiteStats.totalBlocked.toString(),
                                color = colors.holoCyan,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (resolvedSiteStats.recentDomains.isEmpty()) {
                            Text(
                                text = "No requests blocked on this site yet.",
                                color = colors.mutedText,
                                fontSize = 12.5.sp,
                            )
                        } else {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                resolvedSiteStats.recentDomains.take(12).forEach { domain ->
                                    Surface(
                                        color = colors.secondarySurface,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(0.75.dp, colors.subtleBorder),
                                    ) {
                                        Text(
                                            text = domain,
                                            color = colors.secondaryText,
                                            fontSize = 11.5.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent blocked activity
            SectionHeader("Recent blocked activity")
            SettingsCard {
                if (totals.recentEvents.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Nothing blocked yet. Counters only update when GeckoView blocks a request.",
                            color = colors.secondaryText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                } else {
                    val events = totals.recentEvents.take(30)
                    events.forEachIndexed { index, event ->
                        BlockedEventRow(event = event)
                        if (index < events.lastIndex) {
                            HorizontalDivider(
                                color = colors.subtleBorder,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }

            // Clear browsing data
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { showClearDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger.copy(alpha = 0.16f),
                        contentColor = colors.danger,
                    ),
                ) {
                    Icon(
                        imageVector = KryptIcons.Trash,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = "Clear browsing data",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                    )
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, colors.subtleBorder),
                ) {
                    Text(
                        text = "Tune policy",
                        color = colors.primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // Honest disclosure note
            DisclosureBanner(
                text = "Private browsing keeps history, cookies, and private block counts off disk after tabs close, but it does not hide your IP address or traffic from websites, your ISP, or your network. Fingerprinting defenses reduce identifying signals inside the browser without guaranteeing complete anonymity.",
                tint = colors.holoCyan,
            )
        }
    }

    if (showClearDialog) {
        ClearBrowsingDataDialog(
            onConfirm = { types ->
                showClearDialog = false
                onClearBrowsingData(types)
            },
            onDismiss = { showClearDialog = false },
        )
    }
}

@Composable
private fun CounterTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.secondarySurface)
            .border(0.75.dp, colors.subtleBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = count.toString(),
            color = accent,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            color = colors.mutedText,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BlockedEventRow(event: BlockedEvent) {
    val colors = KryptTheme.colors
    val formatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val timeText = remember(event.timestampMs) {
        formatter.format(Date(event.timestampMs))
    }
    val categoryLabel = when (event.category) {
        BlockCategory.AD -> "Ad"
        BlockCategory.TRACKER -> "Tracker"
        BlockCategory.ANALYTICS -> "Analytics"
        BlockCategory.SOCIAL -> "Social"
        BlockCategory.FINGERPRINTER -> "Fingerprinter"
        BlockCategory.CRYPTOMINER -> "Cryptominer"
        BlockCategory.COOKIE -> "Cookie"
        BlockCategory.SAFE_BROWSING -> "Safe Browsing"
        BlockCategory.OTHER -> "Blocked"
    }
    val categoryTint = when (event.category) {
        BlockCategory.AD -> colors.privateAccent
        BlockCategory.FINGERPRINTER -> colors.secure
        BlockCategory.CRYPTOMINER, BlockCategory.SAFE_BROWSING -> colors.danger
        BlockCategory.COOKIE -> colors.warning
        else -> colors.holoCyan
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.blockedDomain.ifBlank { event.blockedUri },
                color = colors.primaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (event.pageHost.isNotBlank()) "on ${event.pageHost} • $timeText" else timeText,
                color = colors.mutedText,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Surface(
            color = categoryTint.copy(alpha = 0.14f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(0.5.dp, categoryTint.copy(alpha = 0.30f)),
        ) {
            Text(
                text = categoryLabel,
                color = categoryTint,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
    }
}
