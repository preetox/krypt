package dev.krypt.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import dev.krypt.core.designsystem.components.KryptActionButton
import dev.krypt.core.designsystem.components.KryptDivider
import dev.krypt.core.designsystem.components.KryptSectionHeader
import dev.krypt.core.designsystem.components.KryptToggleRow
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.core.designsystem.theme.tabularNums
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

    val activeUrl = currentSiteUrl?.takeIf { it.isNotBlank() && !isInternalUrl(it) }
    val siteHost = remember(activeUrl) {
        if (activeUrl != null) displayHost(activeUrl) else ""
    }
    val siteKey = remember(activeUrl) {
        if (activeUrl != null) extractHost(activeUrl).orEmpty().lowercase() else ""
    }
    val resolvedSiteStats = remember(currentSiteStats, totals.perSite, siteKey) {
        currentSiteStats ?: totals.perSite[siteKey] ?: SitePrivacyStats(host = siteKey)
    }
    val isSiteExcepted = remember(settings.siteExceptions, activeUrl) {
        activeUrl != null && settings.isSiteExcepted(activeUrl)
    }

    val safeOtherCount = remember(totals) {
        (
            totals.totalBlocked -
                totals.trackersBlocked -
                totals.adsBlocked -
                totals.cookiesBlocked -
                totals.fingerprintersBlocked -
                totals.cryptominersBlocked
            ).coerceAtLeast(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KryptPureBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        KryptOverlayHeader(
            title = "Privacy Dashboard",
            subtitle = if (isPrivateTab) {
                "Ephemeral private session counters"
            } else {
                "Live counts reported by GeckoView"
            },
            onDismiss = onDismiss,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            // ── Hero Stat Readout ────────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusBadge(
                        label = when (settings.trackingProtectionLevel) {
                            TrackingProtectionLevel.STRICT -> "Strict active"
                            TrackingProtectionLevel.STANDARD -> "Standard active"
                            TrackingProtectionLevel.OFF -> "Protection off"
                        },
                        dotColor = if (settings.trackingProtectionLevel == TrackingProtectionLevel.OFF) {
                            colors.warning
                        } else {
                            colors.secure
                        },
                    )
                    if (isPrivateTab) {
                        StatusBadge(
                            label = "Private session",
                            dotColor = colors.privateAccent,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = totals.totalBlocked.toString(),
                        style = KryptTheme.typography.displayLarge.tabularNums().copy(
                            fontSize = 54.sp,
                            lineHeight = 58.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-2.0).sp,
                        ),
                        color = colors.primaryText,
                    )
                    Text(
                        text = "REQUESTS BLOCKED",
                        style = KryptTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.6.sp,
                        ),
                        color = colors.mutedText,
                    )
                }
            }

            // ── Compact 2×3 Hairline Metric Grid ─────────────────────────
            MetricGrid(
                trackers = totals.trackersBlocked,
                ads = totals.adsBlocked,
                cookies = totals.cookiesBlocked,
                fingerprinters = totals.fingerprintersBlocked,
                cryptominers = totals.cryptominersBlocked,
                safeAndOther = safeOtherCount,
            )

            // ── Current Site ─────────────────────────────────────────────
            if (activeUrl != null) {
                KryptSectionHeader(title = "Current site")
                Spacer(modifier = Modifier.height(8.dp))
                SettingsGroup {
                    KryptToggleRow(
                        title = siteHost,
                        description = if (isSiteExcepted) "Paused for this site" else "Protection active",
                        checked = !isSiteExcepted,
                        onCheckedChange = { onToggleSiteException(activeUrl) },
                    )
                    KryptDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Blocked on this site",
                            style = KryptTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                        )
                        Text(
                            text = resolvedSiteStats.totalBlocked.toString(),
                            style = KryptTheme.typography.titleSmall.tabularNums().copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.primaryText,
                        )
                    }
                    KryptDivider()
                    if (resolvedSiteStats.recentDomains.isEmpty()) {
                        Text(
                            text = "No requests blocked on this site yet.",
                            style = KryptTheme.typography.bodySmall,
                            color = colors.mutedText,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            resolvedSiteStats.recentDomains.take(12).forEach { domain ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF141419))
                                        .border(BorderStroke(0.75.dp, KryptHairline), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = domain,
                                        style = KryptTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = colors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Active Policy ────────────────────────────────────────────
            KryptSectionHeader(title = "Active policy")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                PolicySummaryRow(
                    label = "Tracking protection",
                    value = when (settings.trackingProtectionLevel) {
                        TrackingProtectionLevel.STRICT -> "Strict"
                        TrackingProtectionLevel.STANDARD -> "Standard"
                        TrackingProtectionLevel.OFF -> "Off"
                    },
                )
                KryptDivider()
                PolicySummaryRow(
                    label = "Cookie policy",
                    value = when (settings.cookiePolicy) {
                        CookiePolicy.ISOLATE_CROSS_SITE -> "Isolate cross-site"
                        CookiePolicy.BLOCK_THIRD_PARTY -> "Block 3rd-party"
                        CookiePolicy.BLOCK_TRACKERS_ONLY -> "Trackers only"
                        CookiePolicy.ALLOW_ALL -> "Allow all"
                    },
                )
                KryptDivider()
                PolicySummaryRow(
                    label = "HTTPS-only mode",
                    value = when (settings.httpsOnlyMode) {
                        HttpsOnlyMode.HTTPS_ONLY -> "All tabs"
                        HttpsOnlyMode.HTTPS_ONLY_PRIVATE -> "Private only"
                        HttpsOnlyMode.OFF -> "Off"
                    },
                )
                KryptDivider()
                PolicySummaryRow(
                    label = "DNS resolver",
                    value = settings.dnsMode.displayName,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            DisclosureNote(
                text = "GeckoView enforces Enhanced Tracking Protection, cookie partitioning, and HTTPS-only upgrades inside the engine. Private browsing keeps history, cookies, and private block counts off disk after tabs close, but does not hide your IP address or traffic from websites, your ISP, or your network.",
            )

            // ── Recent Blocked Activity ──────────────────────────────────
            KryptSectionHeader(title = "Recent activity")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                if (totals.recentEvents.isEmpty()) {
                    Text(
                        text = "Nothing blocked yet. Counters update only when GeckoView reports a blocked request.",
                        style = KryptTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = colors.mutedText,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 18.dp),
                    )
                } else {
                    val events = totals.recentEvents.take(30)
                    events.forEachIndexed { index, event ->
                        if (index > 0) {
                            KryptDivider()
                        }
                        BlockedEventRow(event = event)
                    }
                }
            }

            // ── Filter-List Status ───────────────────────────────────────
            Spacer(modifier = Modifier.height(10.dp))
            SettingsGroup {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Filter lists",
                        style = KryptTheme.typography.titleSmall.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.primaryText,
                    )
                    Text(
                        text = "Mozilla ETP lists active · Custom EasyList sync planned",
                        style = KryptTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
            }

            // ── Bottom Actions ───────────────────────────────────────────
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KryptActionButton(
                    text = "Clear browsing data",
                    icon = KryptIcons.Trash,
                    onClick = { showClearDialog = true },
                    modifier = Modifier.weight(1f),
                )
                KryptActionButton(
                    text = "Privacy settings",
                    onClick = onOpenSettings,
                    primary = true,
                )
            }
        }
    }

    if (showClearDialog) {
        ClearBrowsingDataDialog(
            onDismiss = { showClearDialog = false },
            onConfirm = { types ->
                showClearDialog = false
                onClearBrowsingData(types)
            },
        )
    }
}

@Composable
private fun StatusBadge(
    label: String,
    dotColor: Color,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .clip(KryptShapes.pill)
            .background(Color(0xFF0E0E12), KryptShapes.pill)
            .border(BorderStroke(0.75.dp, KryptHairline), KryptShapes.pill)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = KryptTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = colors.secondaryText,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetricGrid(
    trackers: Int,
    ads: Int,
    cookies: Int,
    fingerprinters: Int,
    cryptominers: Int,
    safeAndOther: Int,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KryptGroupSurface, shape)
            .border(BorderStroke(0.75.dp, KryptGroupBorder), shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            MetricCell(label = "Trackers", count = trackers, modifier = Modifier.weight(1f))
            VerticalHairline()
            MetricCell(label = "Ads", count = ads, modifier = Modifier.weight(1f))
            VerticalHairline()
            MetricCell(label = "Cookies", count = cookies, modifier = Modifier.weight(1f))
        }
        KryptDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            MetricCell(label = "Fingerprinters", count = fingerprinters, modifier = Modifier.weight(1f))
            VerticalHairline()
            MetricCell(label = "Cryptominers", count = cryptominers, modifier = Modifier.weight(1f))
            VerticalHairline()
            MetricCell(label = "Safe / Other", count = safeAndOther, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = count.toString(),
            style = KryptTheme.typography.headlineMedium.tabularNums().copy(
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (count > 0) colors.primaryText else colors.secondaryText.copy(alpha = 0.72f),
        )
        Text(
            text = label,
            style = KryptTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
            ),
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VerticalHairline() {
    Box(
        modifier = Modifier
            .width(0.75.dp)
            .fillMaxHeight()
            .background(KryptHairline),
    )
}

@Composable
private fun PolicySummaryRow(
    label: String,
    value: String,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = KryptTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = colors.secondaryText,
        )
        Text(
            text = value,
            style = KryptTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = colors.primaryText,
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
        BlockCategory.FINGERPRINTER -> "Fingerprint"
        BlockCategory.CRYPTOMINER -> "Miner"
        BlockCategory.COOKIE -> "Cookie"
        BlockCategory.SAFE_BROWSING -> "Safe Browsing"
        BlockCategory.OTHER -> "Other"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.blockedDomain.ifBlank { event.blockedUri },
                style = KryptTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (event.pageHost.isNotBlank()) "on ${event.pageHost} · $timeText" else timeText,
                style = KryptTheme.typography.bodySmall.tabularNums().copy(fontSize = 11.5.sp),
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF141419))
                .border(BorderStroke(0.75.dp, KryptHairline), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = categoryLabel,
                style = KryptTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.secondaryText,
                maxLines = 1,
            )
        }
    }
}
