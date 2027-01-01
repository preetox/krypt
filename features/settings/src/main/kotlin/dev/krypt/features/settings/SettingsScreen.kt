package dev.krypt.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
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
import dev.krypt.core.common.SearchEngine
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptTheme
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

    val backgroundColor = if (preferences.amoledMode) Color.Black else colors.background

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        OverlayTopBar(
            title = "Settings",
            subtitle = "KRYPT preferences",
            onDismiss = onDismiss,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // ── Appearance ───────────────────────────────────────────────
            SectionHeader("Appearance")
            SettingsCard {
                ToggleRow(
                    title = "AMOLED black background",
                    subtitle = "Pure #000000 canvas for OLED contrast and power savings",
                    checked = preferences.amoledMode,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(amoledMode = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Reduced motion",
                    subtitle = "Tone down decorative animations across chrome and overlays",
                    checked = preferences.reducedMotion,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(reducedMotion = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Bottom toolbar",
                    subtitle = "Keep the omnibox and navigation bar within thumb reach",
                    checked = preferences.bottomToolbar,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(bottomToolbar = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Home clock",
                    subtitle = "Show the minimal clock on the new tab screen",
                    checked = preferences.showClockOnHome,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(showClockOnHome = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Recently visited on home",
                    subtitle = "Display recent non-private pages beneath shortcuts",
                    checked = preferences.showRecentlyVisitedOnHome,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(showRecentlyVisitedOnHome = enabled) }
                    },
                )
            }

            // ── Privacy ──────────────────────────────────────────────────
            SectionHeader("Privacy")
            SettingsCard {
                // Tracking protection level
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Tracking protection level",
                        color = colors.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    ChipSelector(
                        options = TrackingProtectionLevel.entries,
                        selected = privacy.trackingProtectionLevel,
                        labelOf = {
                            when (it) {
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

                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))

                // Cookie policy
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Cookie policy",
                        color = colors.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    ChipSelector(
                        options = CookiePolicy.entries,
                        selected = privacy.cookiePolicy,
                        labelOf = {
                            when (it) {
                                CookiePolicy.ISOLATE_CROSS_SITE -> "Isolate cross-site"
                                CookiePolicy.BLOCK_THIRD_PARTY -> "Block 3rd-party"
                                CookiePolicy.BLOCK_TRACKERS_ONLY -> "Trackers only"
                                CookiePolicy.ALLOW_ALL -> "Allow all"
                            }
                        },
                        onSelect = { policy ->
                            onUpdatePrivacy { it.copy(cookiePolicy = policy) }
                        },
                    )
                }

                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))

                // HTTPS-only mode
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "HTTPS-only mode",
                        color = colors.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    ChipSelector(
                        options = HttpsOnlyMode.entries,
                        selected = privacy.httpsOnlyMode,
                        labelOf = {
                            when (it) {
                                HttpsOnlyMode.HTTPS_ONLY -> "All tabs"
                                HttpsOnlyMode.HTTPS_ONLY_PRIVATE -> "Private only"
                                HttpsOnlyMode.OFF -> "Off"
                            }
                        },
                        onSelect = { mode ->
                            onUpdatePrivacy { it.copy(httpsOnlyMode = mode) }
                        },
                    )
                }

                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Block fingerprinters",
                    subtitle = "Limit known browser fingerprinting scripts",
                    checked = privacy.blockFingerprinting,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(blockFingerprinting = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Block cryptominers",
                    subtitle = "Stop background proof-of-work mining scripts",
                    checked = privacy.blockCryptominers,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(blockCryptominers = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Block social trackers",
                    subtitle = "Prevent cross-site tracking from embedded social widgets",
                    checked = privacy.blockSocialTrackers,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(blockSocialTrackers = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Clear data on exit",
                    subtitle = "Automatically wipe session data when closing KRYPT",
                    checked = privacy.clearOnExit,
                    onCheckedChange = { enabled ->
                        onUpdatePrivacy { it.copy(clearOnExit = enabled) }
                    },
                )
            }

            // DNS over HTTPS
            SettingsCard {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "DNS over HTTPS",
                        color = colors.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    ChipSelector(
                        options = DnsMode.entries,
                        selected = privacy.dnsMode,
                        labelOf = {
                            when (it) {
                                DnsMode.SYSTEM -> "System"
                                DnsMode.QUAD9_DOH -> "Quad9 DoH"
                                DnsMode.CLOUDFLARE_DOH -> "Cloudflare DoH"
                                DnsMode.MULLVAD_DOH -> "Mullvad DoH"
                                DnsMode.CUSTOM -> "Custom"
                            }
                        },
                        onSelect = { mode ->
                            onUpdatePrivacy { it.copy(dnsMode = mode) }
                        },
                    )

                    if (privacy.dnsMode == DnsMode.CUSTOM) {
                        OutlinedTextField(
                            value = customDnsDraft,
                            onValueChange = { value ->
                                customDnsDraft = value
                                onUpdatePrivacy { it.copy(customDnsUrl = value.trim()) }
                            },
                            label = { Text("Custom DoH HTTPS endpoint") },
                            placeholder = { Text("https://resolver.example/dns-query") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText,
                                focusedBorderColor = colors.holoCyan,
                                unfocusedBorderColor = colors.subtleBorder,
                                focusedLabelColor = colors.holoCyan,
                                unfocusedLabelColor = colors.mutedText,
                                focusedPlaceholderColor = colors.mutedText,
                                unfocusedPlaceholderColor = colors.mutedText,
                                cursorColor = colors.holoCyan,
                            ),
                        )
                    }

                    DisclosureBanner(
                        text = "${privacy.dnsMode.disclosure} Encrypted DNS protects domain lookups only — it does not hide your IP address or replace a VPN.",
                        tint = colors.holoCyan,
                    )
                }
            }

            // Site exceptions
            SettingsCard {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Site exceptions",
                        color = colors.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (privacy.siteExceptions.isEmpty()) {
                        Text(
                            text = "No sites paused. Tracking protection runs on every site.",
                            color = colors.mutedText,
                            fontSize = 12.5.sp,
                        )
                    } else {
                        privacy.siteExceptions.sorted().forEach { host ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.secondarySurface)
                                    .border(0.75.dp, colors.subtleBorder, RoundedCornerShape(10.dp))
                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = host,
                                    color = colors.primaryText,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onRemoveSiteException(host) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = KryptIcons.Close,
                                        contentDescription = "Remove exception for $host",
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Link to Privacy Dashboard
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPrivacyDashboard)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = KryptIcons.ShieldCheck,
                        contentDescription = null,
                        tint = colors.holoCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Open Privacy Dashboard",
                            color = colors.primaryText,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Inspect real block counts and recent activity",
                            color = colors.mutedText,
                            fontSize = 12.sp,
                        )
                    }
                    Icon(
                        imageVector = KryptIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // ── Browser ──────────────────────────────────────────────────
            SectionHeader("Browser")
            SettingsCard {
                Column(
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Default search engine",
                        color = colors.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    SearchEngine.entries.forEach { engine ->
                        val isSelected = engine == preferences.searchEngine
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateSearchEngine(engine) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onUpdateSearchEngine(engine) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.holoCyan,
                                    unselectedColor = colors.mutedText,
                                ),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = engine.displayName,
                                    color = if (isSelected) colors.holoCyan else colors.primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = engine.description,
                                    color = colors.mutedText,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleRow(
                    title = "Desktop site by default",
                    subtitle = "Request desktop user agent for newly opened tabs",
                    checked = preferences.desktopSiteDefault,
                    onCheckedChange = { enabled ->
                        onUpdateAppearance { it.copy(desktopSiteDefault = enabled) }
                    },
                )
                HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClearDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = KryptIcons.Trash,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clear browsing data",
                            color = colors.danger,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Remove cache, cookies, site storage, history, or permissions",
                            color = colors.mutedText,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            // ── About ────────────────────────────────────────────────────
            SectionHeader("About")
            SettingsCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "KRYPT",
                            color = colors.primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        )
                        Surface(
                            color = colors.holoCyan.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.75.dp, colors.holoCyan.copy(alpha = 0.30f)),
                        ) {
                            Text(
                                text = "v$appVersion",
                                color = colors.holoCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Text(
                        text = if (engineVersion.isNotBlank()) {
                            "Rendering engine: Mozilla GeckoView ($engineVersion)"
                        } else {
                            "Rendering engine: Mozilla GeckoView"
                        },
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                    )

                    Text(
                        text = "Open-source license: Apache-2.0 (KRYPT app) / MPL-2.0 (Mozilla GeckoView).",
                        color = colors.mutedText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )

                    HorizontalDivider(color = colors.subtleBorder, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 2.dp))

                    Text(
                        text = "No account, no ads, no application telemetry.",
                        color = colors.secure,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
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
