package dev.krypt.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.browser.engine.ClearDataType
import dev.krypt.core.common.SearchEngine
import dev.krypt.core.designsystem.components.KryptDivider
import dev.krypt.core.designsystem.components.KryptDropdownRow
import dev.krypt.core.designsystem.components.KryptHoloSelector
import dev.krypt.core.designsystem.components.KryptIconButton
import dev.krypt.core.designsystem.components.KryptNavigationRow
import dev.krypt.core.designsystem.components.KryptSearchField
import dev.krypt.core.designsystem.components.KryptSectionHeader
import dev.krypt.core.designsystem.components.KryptSegmentedControl
import dev.krypt.core.designsystem.components.KryptToggleRow
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.core.designsystem.theme.tabularNums
import dev.krypt.core.storage.BrowserPreferences
import dev.krypt.privacy.CookiePolicy
import dev.krypt.privacy.DnsMode
import dev.krypt.privacy.HttpsOnlyMode
import dev.krypt.privacy.PrivacySettings
import dev.krypt.privacy.TrackingProtectionLevel

@Composable
fun SettingsScreen(
    preferences: BrowserPreferences,
    appVersion: String = "0.1.0",
    engineVersion: String = "",
    onUpdateAppearance: ((BrowserPreferences) -> BrowserPreferences) -> Unit,
    onUpdatePrivacy: ((PrivacySettings) -> PrivacySettings) -> Unit,
    onUpdateSearchEngine: (SearchEngine) -> Unit,
    onRemoveSiteException: (String) -> Unit,
    onClearBrowsingData: (Set<ClearDataType>) -> Unit,
    onOpenPrivacyDashboard: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val privacy = preferences.privacy
    var showClearDialog by remember { mutableStateOf(false) }
    var customDnsDraft by remember(privacy.customDnsUrl) { mutableStateOf(privacy.customDnsUrl) }

    val backgroundColor = if (preferences.amoledMode) Color.Black else KryptPureBlack

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        KryptOverlayHeader(
            title = "Settings",
            subtitle = "KRYPT preferences",
            onDismiss = onDismiss,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            // ── APPEARANCE ───────────────────────────────────────────────
            KryptSectionHeader(title = "Appearance")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                KryptToggleRow(
                    title = "AMOLED pure black",
                    description = "Use #000000 canvas for maximum OLED contrast",
                    checked = preferences.amoledMode,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(amoledMode = enabled) }
                    },
                )
                KryptDivider()
                KryptToggleRow(
                    title = "Reduced motion",
                    description = "Minimize transitions and animated chrome effects",
                    checked = preferences.reducedMotion,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(reducedMotion = enabled) }
                    },
                )
                KryptDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Toolbar position",
                        style = KryptTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.primaryText,
                    )
                    KryptSegmentedControl(
                        options = listOf(true, false),
                        selected = preferences.bottomToolbar,
                        label = { isBottom -> if (isBottom) "Bottom" else "Top" },
                        onSelect = { isBottom ->
                            onUpdateAppearance { it.copy(bottomToolbar = isBottom) }
                        },
                    )
                }
                KryptDivider()
                KryptToggleRow(
                    title = "Home clock",
                    description = "Show the minimal clock on the new tab page",
                    checked = preferences.showClockOnHome,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(showClockOnHome = enabled) }
                    },
                )
                KryptDivider()
                KryptToggleRow(
                    title = "Recently visited",
                    description = "Display recent non-private pages on the home screen",
                    checked = preferences.showRecentlyVisitedOnHome,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(showRecentlyVisitedOnHome = enabled) }
                    },
                )
            }

            // ── PRIVACY ──────────────────────────────────────────────────
            KryptSectionHeader(title = "Privacy")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                KryptNavigationRow(
                    title = "Privacy Dashboard",
                    description = "Real block counts, active policy, and recent activity",
                    icon = KryptIcons.ShieldCheck,
                    onClick = onOpenPrivacyDashboard,
                )
                KryptDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Protection level",
                        style = KryptTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.primaryText,
                    )
                    KryptSegmentedControl(
                        options = TrackingProtectionLevel.entries,
                        selected = privacy.trackingProtectionLevel,
                        label = { level ->
                            when (level) {
                                TrackingProtectionLevel.STRICT -> "Strict"
                                TrackingProtectionLevel.STANDARD -> "Standard"
                                TrackingProtectionLevel.OFF -> "Off"
                            }
                        },
                        onSelect = { level ->
                            onUpdatePrivacy { it.copy(trackingProtectionLevel = level) }
                        },
                    )
                }
                KryptDivider()
                KryptToggleRow(
                    title = "Ad filtering",
                    description = "Filter known advertising domains via engine rules",
                    checked = privacy.adFilteringEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(adFilteringEnabled = enabled) }
                    },
                )
                KryptDivider()
                KryptToggleRow(
                    title = "Block fingerprinters",
                    description = "Restrict known browser fingerprinting scripts",
                    checked = privacy.blockFingerprinting,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(blockFingerprinting = enabled) }
                    },
                )
                KryptDivider()
                KryptToggleRow(
                    title = "Block cryptominers",
                    description = "Stop background proof-of-work mining scripts",
                    checked = privacy.blockCryptominers,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(blockCryptominers = enabled) }
                    },
                )
                KryptDivider()
                KryptToggleRow(
                    title = "Block social trackers",
                    description = "Limit cross-site tracking from social embeds",
                    checked = privacy.blockSocialTrackers,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(blockSocialTrackers = enabled) }
                    },
                )
                KryptDivider()
                KryptToggleRow(
                    title = "Clear data on exit",
                    description = "Wipe session browsing data when closing KRYPT",
                    checked = privacy.clearOnExit,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(clearOnExit = enabled) }
                    },
                )
                KryptDivider()
                KryptDropdownRow(
                    title = "Cookie policy",
                    selected = privacy.cookiePolicy,
                    options = CookiePolicy.entries,
                    optionLabel = { policy -> cookiePolicyLabel(policy) },
                    optionDescription = { policy -> cookiePolicyDescription(policy) },
                    onSelect = { policy ->
                        onUpdatePrivacy { it.copy(cookiePolicy = policy) }
                    },
                )
                KryptDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "HTTPS-only mode",
                        style = KryptTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.primaryText,
                    )
                    KryptSegmentedControl(
                        options = HttpsOnlyMode.entries,
                        selected = privacy.httpsOnlyMode,
                        label = { mode ->
                            when (mode) {
                                HttpsOnlyMode.HTTPS_ONLY -> "All tabs"
                                HttpsOnlyMode.HTTPS_ONLY_PRIVATE -> "Private"
                                HttpsOnlyMode.OFF -> "Off"
                            }
                        },
                        onSelect = { mode ->
                            onUpdatePrivacy { it.copy(httpsOnlyMode = mode) }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SettingsGroup {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "DNS over HTTPS",
                        style = KryptTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.primaryText,
                    )
                    KryptHoloSelector(
                        options = DnsMode.entries,
                        selected = privacy.dnsMode,
                        label = { mode ->
                            when (mode) {
                                DnsMode.SYSTEM -> "System"
                                DnsMode.QUAD9_DOH -> "Quad9"
                                DnsMode.CLOUDFLARE_DOH -> "Cloudflare"
                                DnsMode.MULLVAD_DOH -> "Mullvad"
                                DnsMode.CUSTOM -> "Custom"
                            }
                        },
                        onSelect = { mode ->
                            onUpdatePrivacy { it.copy(dnsMode = mode) }
                        },
                    )
                    if (privacy.dnsMode == DnsMode.CUSTOM) {
                        KryptSearchField(
                            value = customDnsDraft,
                            onValueChange = { value ->
                                customDnsDraft = value
                                onUpdatePrivacy { it.copy(customDnsUrl = value.trim()) }
                            },
                            onSubmit = {
                                onUpdatePrivacy { it.copy(customDnsUrl = customDnsDraft.trim()) }
                            },
                            placeholder = "https://resolver.example/dns-query",
                            leadingIcon = KryptIcons.Globe,
                            onClear = if (customDnsDraft.isNotEmpty()) {
                                {
                                    customDnsDraft = ""
                                    onUpdatePrivacy { it.copy(customDnsUrl = "") }
                                }
                            } else {
                                null
                            },
                        )
                    }
                    DisclosureNote(
                        text = "${privacy.dnsMode.disclosure} Encrypted DNS protects domain lookups only — it does not hide your IP address or replace a VPN.",
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SettingsGroup {
                val sortedExceptions = remember(privacy.siteExceptions) {
                    privacy.siteExceptions.sorted()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Site exceptions",
                        style = KryptTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.primaryText,
                    )
                    Text(
                        text = sortedExceptions.size.toString(),
                        style = KryptTheme.typography.labelMedium.tabularNums(),
                        color = colors.mutedText,
                    )
                }
                if (sortedExceptions.isEmpty()) {
                    KryptDivider()
                    Text(
                        text = "No sites paused. Tracking protection runs on every site.",
                        style = KryptTheme.typography.bodySmall,
                        color = colors.mutedText,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                    )
                } else {
                    sortedExceptions.forEach { host ->
                        KryptDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = host,
                                style = KryptTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            KryptIconButton(
                                onClick = { onRemoveSiteException(host) },
                                icon = KryptIcons.Trash,
                                contentDescription = "Remove exception for $host",
                                size = 34.dp,
                                tint = colors.mutedText,
                            )
                        }
                    }
                }
            }

            // ── BROWSER ──────────────────────────────────────────────────
            KryptSectionHeader(title = "Browser")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                KryptDropdownRow(
                    title = "Search engine",
                    selected = preferences.searchEngine,
                    options = SearchEngine.entries,
                    optionLabel = { it.displayName },
                    optionDescription = { it.description },
                    onSelect = onUpdateSearchEngine,
                )
                KryptDivider()
                KryptToggleRow(
                    title = "Desktop site by default",
                    description = "Request desktop user agent for newly opened tabs",
                    checked = preferences.desktopSiteDefault,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(desktopSiteDefault = enabled) }
                    },
                )
            }

            // ── SECURITY ─────────────────────────────────────────────────
            KryptSectionHeader(title = "Security")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                KryptNavigationRow(
                    title = "Clear browsing data",
                    description = "Cache, cookies, site storage, history, or permissions",
                    icon = KryptIcons.Trash,
                    onClick = { showClearDialog = true },
                )
                KryptDivider()
                InfoRow(
                    title = "Baseline protections",
                    detail = "TLS warnings enforced · Dangerous schemes blocked",
                    icon = KryptIcons.Lock,
                )
            }

            // ── ADVANCED ─────────────────────────────────────────────────
            KryptSectionHeader(title = "Advanced")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                InfoRow(
                    title = "Filter-list status",
                    detail = "GeckoView built-in ETP + starter rules",
                    icon = KryptIcons.Shield,
                )
                KryptDivider()
                InfoRow(
                    title = "Diagnostics",
                    detail = "Rust core + GeckoView adapter",
                    icon = KryptIcons.Info,
                )
            }

            // ── ABOUT ────────────────────────────────────────────────────
            KryptSectionHeader(title = "About")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "KRYPT",
                        style = KryptTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.6.sp,
                        ),
                        color = colors.primaryText,
                    )
                    Text(
                        text = "v$appVersion",
                        style = KryptTheme.typography.labelMedium.tabularNums(),
                        color = colors.secondaryText,
                    )
                }
                KryptDivider()
                InfoRow(
                    title = "Rendering engine",
                    detail = if (engineVersion.isNotBlank()) {
                        "Mozilla GeckoView $engineVersion"
                    } else {
                        "Mozilla GeckoView"
                    },
                )
                KryptDivider()
                InfoRow(
                    title = "License",
                    detail = "Apache-2.0 app / MPL-2.0 GeckoView",
                )
                KryptDivider()
                Text(
                    text = "No account, no ads, no application telemetry.",
                    style = KryptTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.secure,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 14.dp),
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
private fun InfoRow(
    title: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.mutedText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = KryptTheme.typography.titleSmall.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                style = KryptTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }
    }
}

private fun cookiePolicyLabel(policy: CookiePolicy): String = when (policy) {
    CookiePolicy.ISOLATE_CROSS_SITE -> "Isolate cross-site"
    CookiePolicy.BLOCK_THIRD_PARTY -> "Block 3rd-party"
    CookiePolicy.BLOCK_TRACKERS_ONLY -> "Trackers only"
    CookiePolicy.ALLOW_ALL -> "Allow all"
}

private fun cookiePolicyDescription(policy: CookiePolicy): String = when (policy) {
    CookiePolicy.ISOLATE_CROSS_SITE -> "Total Cookie Protection — partitions cookies per site"
    CookiePolicy.BLOCK_THIRD_PARTY -> "Reject cookies from domains other than the current site"
    CookiePolicy.BLOCK_TRACKERS_ONLY -> "Block cookies from known tracking domains only"
    CookiePolicy.ALLOW_ALL -> "Allow all first- and third-party cookies"
}
