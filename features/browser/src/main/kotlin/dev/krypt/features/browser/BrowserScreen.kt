package dev.krypt.features.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.browser.engine.BrowserTab
import dev.krypt.browser.engine.LoadError
import dev.krypt.browser.engine.LoadErrorKind
import dev.krypt.browser.engine.SecurityLevel
import dev.krypt.core.common.SearchEngine
import dev.krypt.core.common.displayHost
import dev.krypt.core.common.isInternalUrl
import dev.krypt.core.common.isSecureUrl
import dev.krypt.core.designsystem.components.KryptGlassSurface
import dev.krypt.core.designsystem.components.KryptHoloButton
import dev.krypt.core.designsystem.components.KryptSearchField
import dev.krypt.core.designsystem.components.KryptToolbarButton
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptColors
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.privacy.TrackingProtectionLevel

data class BrowserChromeState(
    val activeTab: BrowserTab,
    val tabCount: Int,
    val isBookmarked: Boolean,
    val siteBlockedCount: Int,
    val isSiteExcepted: Boolean,
    val searchEngine: SearchEngine,
    val bottomToolbar: Boolean = true,
    val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    state: BrowserChromeState,
    webContent: @Composable (Modifier) -> Unit,
    onSubmitInput: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onHome: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onNewTab: (Boolean) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onShareUrl: (String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onDismissErrorAndBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val activeTab = state.activeTab
    var isEditingOmnibox by remember { mutableStateOf(false) }
    var omniboxText by remember(activeTab.id) { mutableStateOf(activeTab.url) }
    var showMenuSheet by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(activeTab.url, isEditingOmnibox) {
        if (!isEditingOmnibox) {
            omniboxText = activeTab.url
        }
    }

    LaunchedEffect(isEditingOmnibox) {
        if (isEditingOmnibox) {
            omniboxText = activeTab.url
            focusRequester.requestFocus()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        if (!state.bottomToolbar) {
            BrowserToolbar(
                state = state,
                isEditing = isEditingOmnibox,
                editText = omniboxText,
                focusRequester = focusRequester,
                onEditTextChange = { omniboxText = it },
                onStartEditing = { isEditingOmnibox = true },
                onCancelEditing = {
                    omniboxText = activeTab.url
                    isEditingOmnibox = false
                },
                onSubmit = { raw ->
                    isEditingOmnibox = false
                    if (raw.isNotBlank()) onSubmitInput(raw.trim())
                },
                onBack = onBack,
                onForward = onForward,
                onReload = onReload,
                onStop = onStop,
                onHome = onHome,
                onToggleBookmark = onToggleBookmark,
                onOpenTabs = onOpenTabs,
                onOpenPrivacy = onOpenPrivacy,
                onOpenMenu = { showMenuSheet = true },
            )
            PrismaticProgressBar(
                isLoading = activeTab.isLoading,
                progress = activeTab.progress,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.background),
        ) {
            webContent(Modifier.fillMaxSize())

            val error = activeTab.error
            if (error != null) {
                InternalErrorScreen(
                    error = error,
                    onRetry = onReload,
                    onGoBack = onDismissErrorAndBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (isEditingOmnibox) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            omniboxText = activeTab.url
                            isEditingOmnibox = false
                        },
                )
            }
        }

        if (state.bottomToolbar) {
            PrismaticProgressBar(
                isLoading = activeTab.isLoading,
                progress = activeTab.progress,
            )
            BrowserToolbar(
                state = state,
                isEditing = isEditingOmnibox,
                editText = omniboxText,
                focusRequester = focusRequester,
                onEditTextChange = { omniboxText = it },
                onStartEditing = { isEditingOmnibox = true },
                onCancelEditing = {
                    omniboxText = activeTab.url
                    isEditingOmnibox = false
                },
                onSubmit = { raw ->
                    isEditingOmnibox = false
                    if (raw.isNotBlank()) onSubmitInput(raw.trim())
                },
                onBack = onBack,
                onForward = onForward,
                onReload = onReload,
                onStop = onStop,
                onHome = onHome,
                onToggleBookmark = onToggleBookmark,
                onOpenTabs = onOpenTabs,
                onOpenPrivacy = onOpenPrivacy,
                onOpenMenu = { showMenuSheet = true },
            )
        }
    }

    if (showMenuSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val hasShareableUrl = activeTab.url.isNotBlank() && !isInternalUrl(activeTab.url)

        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            sheetState = sheetState,
            containerColor = colors.primarySurface,
            contentColor = colors.primaryText,
            shape = KryptShapes.sheet,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp, bottom = 6.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(colors.subtleBorder),
                )
            },
        ) {
            BrowserMenuContent(
                state = state,
                hasShareableUrl = hasShareableUrl,
                onNewTab = {
                    showMenuSheet = false
                    onNewTab(false)
                },
                onNewPrivateTab = {
                    showMenuSheet = false
                    onNewTab(true)
                },
                onOpenPrivacy = {
                    showMenuSheet = false
                    onOpenPrivacy()
                },
                onToggleDesktopMode = {
                    showMenuSheet = false
                    onToggleDesktopMode()
                },
                onOpenBookmarks = {
                    showMenuSheet = false
                    onOpenBookmarks()
                },
                onOpenHistory = {
                    showMenuSheet = false
                    onOpenHistory()
                },
                onShare = {
                    showMenuSheet = false
                    onShareUrl(activeTab.url)
                },
                onOpenExternal = {
                    showMenuSheet = false
                    onOpenExternal(activeTab.url)
                },
                onOpenSettings = {
                    showMenuSheet = false
                    onOpenSettings()
                },
            )
        }
    }
}

@Composable
private fun PrismaticProgressBar(
    isLoading: Boolean,
    progress: Int,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = KryptTheme.reducedMotion
    val clamped = progress.coerceIn(0, 100) / 100f
    val animatedFraction by animateFloatAsState(
        targetValue = if (isLoading) clamped else 0f,
        animationSpec = if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "pageLoadProgress",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Color.Transparent),
    ) {
        AnimatedVisibility(
            visible = isLoading,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color(0x14FFFFFF)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = animatedFraction)
                        .fillMaxHeight()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    KryptColors.HoloCyan,
                                    KryptColors.HoloBlue,
                                    KryptColors.HoloMagenta,
                                    KryptColors.HoloTangerine,
                                    KryptColors.HoloGold,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun BrowserToolbar(
    state: BrowserChromeState,
    isEditing: Boolean,
    editText: String,
    focusRequester: FocusRequester,
    onEditTextChange: (String) -> Unit,
    onStartEditing: () -> Unit,
    onCancelEditing: () -> Unit,
    onSubmit: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onHome: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    val colors = KryptTheme.colors
    val activeTab = state.activeTab

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = 0.96f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Row 1: Compact omnibox strip inside a KryptGlassSurface pill
        KryptGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = KryptShapes.field,
            holoBorder = isEditing,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                KryptHoloButton(
                    icon = KryptIcons.HomeFilled,
                    contentDescription = "Home",
                    onClick = onHome,
                    size = 38.dp,
                )

                if (isEditing) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        KryptSearchField(
                            value = editText,
                            onValueChange = onEditTextChange,
                            onSubmit = { onSubmit(editText) },
                            placeholder = "Search ${state.searchEngine.displayName} or enter URL",
                            isPrivate = activeTab.isPrivate,
                            onClear = { onEditTextChange("") },
                            focusRequester = focusRequester,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onSubmit(editText) },
                            modifier = Modifier.height(36.dp),
                        ) {
                            Text(
                                text = "Go",
                                color = colors.holoCyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        TextButton(
                            onClick = onCancelEditing,
                            modifier = Modifier.height(36.dp),
                        ) {
                            Text(
                                text = "Cancel",
                                color = colors.secondaryText,
                                fontSize = 12.sp,
                            )
                        }
                    }
                } else {
                    AddressBarPill(
                        tab = activeTab,
                        siteBlockedCount = state.siteBlockedCount,
                        isSiteExcepted = state.isSiteExcepted,
                        trackingProtectionLevel = state.trackingProtectionLevel,
                        onTapAddress = onStartEditing,
                        onTapShield = onOpenPrivacy,
                        modifier = Modifier.weight(1f),
                    )

                    KryptToolbarButton(
                        icon = if (activeTab.isLoading) KryptIcons.Stop else KryptIcons.Reload,
                        contentDescription = if (activeTab.isLoading) "Stop loading" else "Reload page",
                        onClick = if (activeTab.isLoading) onStop else onReload,
                    )
                }
            }
        }

        // Row 2: Compact action strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KryptToolbarButton(
                icon = KryptIcons.Back,
                contentDescription = "Back",
                enabled = activeTab.canGoBack,
                onClick = onBack,
            )

            KryptToolbarButton(
                icon = KryptIcons.Forward,
                contentDescription = "Forward",
                enabled = activeTab.canGoForward,
                onClick = onForward,
            )

            KryptToolbarButton(
                icon = if (state.isBookmarked) KryptIcons.BookmarkFilled else KryptIcons.Bookmark,
                contentDescription = if (state.isBookmarked) "Remove bookmark" else "Add bookmark",
                enabled = activeTab.url.isNotBlank() && !isInternalUrl(activeTab.url),
                selected = state.isBookmarked,
                onClick = onToggleBookmark,
            )

            KryptToolbarButton(
                icon = KryptIcons.Tabs,
                badgeText = state.tabCount.toString(),
                contentDescription = "Tabs (${state.tabCount})",
                onClick = onOpenTabs,
            )

            KryptToolbarButton(
                icon = KryptIcons.Menu,
                contentDescription = "Menu",
                onClick = onOpenMenu,
            )
        }
    }
}

@Composable
private fun AddressBarPill(
    tab: BrowserTab,
    siteBlockedCount: Int,
    isSiteExcepted: Boolean,
    trackingProtectionLevel: TrackingProtectionLevel,
    onTapAddress: () -> Unit,
    onTapShield: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val security = tab.securityState
    val hasError = tab.error != null || security.level == SecurityLevel.ERROR
    val isInternal = tab.url.isBlank() || isInternalUrl(tab.url)
    val isVerifiedHttps =
        (security.level == SecurityLevel.SECURE_HTTPS && security.isVerified) ||
            (security.level == SecurityLevel.UNKNOWN && isSecureUrl(tab.url))
    val isInsecureHttp =
        security.level == SecurityLevel.INSECURE_HTTP ||
            (security.level == SecurityLevel.UNKNOWN && tab.url.startsWith("http://", ignoreCase = true))

    val securityIcon: ImageVector = when {
        hasError -> KryptIcons.Warning
        isVerifiedHttps -> KryptIcons.Lock
        isInsecureHttp -> KryptIcons.Unlock
        tab.isPrivate -> KryptIcons.Private
        else -> KryptIcons.Globe
    }
    val securityTint: Color = when {
        hasError -> colors.danger
        isVerifiedHttps -> colors.secure
        isInsecureHttp -> colors.warning
        tab.isPrivate -> colors.privateAccent
        else -> colors.mutedText
    }
    val hostText = remember(tab.url) {
        if (tab.url.isBlank()) "Search or enter address" else displayHost(tab.url)
    }

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(if (tab.isPrivate) colors.privateAccent.copy(alpha = 0.12f) else colors.secondarySurface)
            .border(
                width = 0.75.dp,
                color = if (tab.isPrivate) colors.privateAccent.copy(alpha = 0.35f) else colors.subtleBorder,
                shape = RoundedCornerShape(19.dp),
            )
            .clickable(onClick = onTapAddress)
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = securityIcon,
            contentDescription = when {
                hasError -> "Connection error"
                isVerifiedHttps -> "Verified HTTPS"
                isInsecureHttp -> "Insecure HTTP"
                else -> "Address"
            },
            tint = securityTint,
            modifier = Modifier.size(15.dp),
        )

        Text(
            text = hostText,
            color = if (isInternal && tab.url.isBlank()) colors.mutedText else colors.primaryText,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (tab.isPrivate) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.privateAccent),
            )
        }

        val showBlockedPill = siteBlockedCount > 0 && !isSiteExcepted
        val showMutedShield = isSiteExcepted || trackingProtectionLevel == TrackingProtectionLevel.OFF
        if (showBlockedPill || showMutedShield) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (showBlockedPill) colors.holoCyan.copy(alpha = 0.14f) else colors.elevatedSurface,
                    )
                    .border(
                        width = 0.75.dp,
                        color = if (showBlockedPill) colors.holoCyan.copy(alpha = 0.35f) else colors.subtleBorder,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable(onClick = onTapShield)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = if (showMutedShield && !showBlockedPill) KryptIcons.ShieldOff else KryptIcons.ShieldCheck,
                    contentDescription = if (isSiteExcepted) "Protection paused for this site" else "Blocked requests",
                    tint = if (showBlockedPill) colors.holoCyan else colors.mutedText,
                    modifier = Modifier.size(12.dp),
                )
                if (showBlockedPill) {
                    Text(
                        text = siteBlockedCount.toString(),
                        color = colors.holoCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun InternalErrorScreen(
    error: LoadError,
    onRetry: () -> Unit,
    onGoBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val isTlsError = error.kind == LoadErrorKind.TLS_CERTIFICATE
    val badgeText = when {
        isTlsError -> "TLS CERTIFICATE ERROR"
        error.isEngineError -> "ENGINE ERROR"
        error.kind == LoadErrorKind.BLOCKED_BY_POLICY -> "BLOCKED BY POLICY"
        else -> "NETWORK ERROR"
    }
    val accentColor = when {
        isTlsError -> colors.danger
        error.isEngineError -> colors.warning
        else -> colors.holoCyan
    }
    val host = remember(error.url) {
        displayHost(error.url).ifBlank { error.url }
    }

    Box(
        modifier = modifier
            .background(colors.background)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(KryptShapes.panel)
                .background(colors.primarySurface)
                .border(1.dp, colors.subtleBorder, KryptShapes.panel)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = KryptIcons.Warning,
                    contentDescription = badgeText,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp),
                )
            }

            Surface(
                color = accentColor.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.3f)),
            ) {
                Text(
                    text = badgeText,
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            Text(
                text = error.title,
                color = colors.primaryText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )

            if (host.isNotBlank()) {
                Text(
                    text = host,
                    color = colors.holoCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = error.message,
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )

            if (isTlsError) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.danger.copy(alpha = 0.10f))
                        .border(0.75.dp, colors.danger.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = KryptIcons.Lock,
                        contentDescription = "TLS protection",
                        tint = colors.danger,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = "KRYPT never bypasses invalid, expired, or untrusted TLS certificates. Your connection was stopped to protect against interception.",
                        color = colors.primaryText.copy(alpha = 0.9f),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onGoBack,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = KryptShapes.button,
                    border = BorderStroke(1.dp, colors.subtleBorder),
                ) {
                    Text(
                        text = "Go back",
                        color = colors.primaryText,
                        fontWeight = FontWeight.Medium,
                    )
                }

                if (error.canRetry) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = KryptShapes.button,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.holoCyan,
                            contentColor = colors.background,
                        ),
                    ) {
                        Text(
                            text = "Retry",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserMenuContent(
    state: BrowserChromeState,
    hasShareableUrl: Boolean,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = KryptTheme.colors
    val activeTab = state.activeTab
    val hostLabel = if (activeTab.url.isBlank()) {
        if (activeTab.isPrivate) "Private tab" else "New tab"
    } else {
        displayHost(activeTab.url)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = hostLabel,
                    color = colors.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (activeTab.isPrivate) "Private session" else "Standard session",
                    color = if (activeTab.isPrivate) colors.privateAccent else colors.mutedText,
                    fontSize = 12.sp,
                )
            }

            if (activeTab.isDesktopMode) {
                Surface(
                    color = colors.holoCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.75.dp, colors.holoCyan.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = "Desktop",
                        color = colors.holoCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        HorizontalDivider(color = colors.subtleBorder, thickness = 0.75.dp)

        MenuRow(
            icon = KryptIcons.Plus,
            label = "New tab",
            onClick = onNewTab,
        )
        MenuRow(
            icon = KryptIcons.Private,
            label = "New private tab",
            iconTint = colors.privateAccent,
            onClick = onNewPrivateTab,
        )
        MenuRow(
            icon = if (state.isSiteExcepted) KryptIcons.ShieldOff else KryptIcons.ShieldCheck,
            label = "Privacy dashboard",
            iconTint = if (state.isSiteExcepted) colors.mutedText else colors.holoCyan,
            trailingBadge = when {
                state.isSiteExcepted -> "Paused"
                state.siteBlockedCount > 0 -> "${state.siteBlockedCount} blocked"
                else -> null
            },
            trailingTint = if (state.isSiteExcepted) colors.warning else colors.holoCyan,
            onClick = onOpenPrivacy,
        )
        MenuRow(
            icon = KryptIcons.Desktop,
            label = if (activeTab.isDesktopMode) "Switch to mobile site" else "Request desktop site",
            iconTint = if (activeTab.isDesktopMode) colors.holoCyan else colors.secondaryText,
            trailingBadge = if (activeTab.isDesktopMode) "On" else null,
            onClick = onToggleDesktopMode,
        )

        HorizontalDivider(
            color = colors.subtleBorder,
            thickness = 0.75.dp,
            modifier = Modifier.padding(vertical = 4.dp),
        )

        MenuRow(
            icon = KryptIcons.Bookmark,
            label = "Bookmarks",
            onClick = onOpenBookmarks,
        )
        MenuRow(
            icon = KryptIcons.History,
            label = "History",
            onClick = onOpenHistory,
        )
        MenuRow(
            icon = KryptIcons.Share,
            label = "Share page",
            enabled = hasShareableUrl,
            onClick = onShare,
        )
        MenuRow(
            icon = KryptIcons.ExternalLink,
            label = "Open in external app",
            enabled = hasShareableUrl,
            onClick = onOpenExternal,
        )

        HorizontalDivider(
            color = colors.subtleBorder,
            thickness = 0.75.dp,
            modifier = Modifier.padding(vertical = 4.dp),
        )

        MenuRow(
            icon = KryptIcons.Settings,
            label = "Settings",
            onClick = onOpenSettings,
        )
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconTint: Color = KryptTheme.colors.secondaryText,
    trailingBadge: String? = null,
    trailingTint: Color = KryptTheme.colors.holoCyan,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) iconTint else colors.mutedText.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            color = if (enabled) colors.primaryText else colors.mutedText.copy(alpha = 0.55f),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (trailingBadge != null) {
            Surface(
                color = trailingTint.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.75.dp, trailingTint.copy(alpha = 0.30f)),
            ) {
                Text(
                    text = trailingBadge,
                    color = trailingTint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}
