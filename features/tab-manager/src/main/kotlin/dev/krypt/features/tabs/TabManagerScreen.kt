package dev.krypt.features.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.krypt.browser.engine.BrowserTab
import dev.krypt.browser.engine.SecurityLevel
import dev.krypt.browser.tabs.ClosedTabEntry
import dev.krypt.browser.tabs.TabsState
import dev.krypt.core.common.displayHost
import dev.krypt.core.common.isInternalUrl
import dev.krypt.core.designsystem.components.KryptActionButton
import dev.krypt.core.designsystem.components.KryptGlassSurface
import dev.krypt.core.designsystem.components.KryptHoloButton
import dev.krypt.core.designsystem.components.KryptIconButton
import dev.krypt.core.designsystem.components.KryptSearchField
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptColors
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptSpacing
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.core.designsystem.theme.tabularNums

@Composable
fun TabManagerScreen(
    tabsState: TabsState,
    initialPrivateOnly: Boolean = false,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: (isPrivate: Boolean) -> Unit,
    onReopenClosed: () -> Unit,
    onCloseAll: (privateOnly: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    var showPrivateOnly by rememberSaveable(initialPrivateOnly) { mutableStateOf(initialPrivateOnly) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showCloseAllDialog by remember { mutableStateOf(false) }

    val baseTabs = if (showPrivateOnly) tabsState.privateTabs else tabsState.normalTabs
    val filteredTabs = remember(baseTabs, searchQuery) {
        val needle = searchQuery.trim().lowercase()
        if (needle.isEmpty()) {
            baseTabs
        } else {
            baseTabs.filter { tab ->
                tab.title.lowercase().contains(needle) || tab.url.lowercase().contains(needle)
            }
        }
    }

    val ambientBrush = remember(showPrivateOnly, colors.privateAccent) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to if (showPrivateOnly) {
                    colors.privateAccent.copy(alpha = 0.08f)
                } else {
                    Color(0xFF0C0C12)
                },
                0.35f to Color.Transparent,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .background(ambientBrush)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabManagerHeader(
                normalCount = tabsState.normalCount,
                privateCount = tabsState.privateCount,
                showPrivateOnly = showPrivateOnly,
                onSelectMode = { showPrivateOnly = it },
                onDismiss = onDismiss,
                modifier = Modifier.padding(
                    start = KryptSpacing.lg,
                    end = KryptSpacing.sm,
                    top = KryptSpacing.sm,
                ),
            )

            Spacer(modifier = Modifier.height(KryptSpacing.md))

            KryptSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                onSubmit = {},
                placeholder = "Search open tabs...",
                isPrivate = showPrivateOnly,
                onClear = if (searchQuery.isNotEmpty()) ({ searchQuery = "" }) else null,
                modifier = Modifier.padding(horizontal = KryptSpacing.lg),
            )

            AnimatedVisibility(
                visible = !showPrivateOnly && tabsState.recentlyClosed.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val lastClosed = tabsState.recentlyClosed.lastOrNull()
                if (lastClosed != null) {
                    RecentlyClosedBar(
                        entry = lastClosed,
                        onReopen = onReopenClosed,
                        modifier = Modifier.padding(
                            start = KryptSpacing.lg,
                            end = KryptSpacing.lg,
                            top = KryptSpacing.md,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(KryptSpacing.md))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    baseTabs.isEmpty() && showPrivateOnly -> {
                        PrivateTabsEmptyState(
                            onCreatePrivateTab = { onCreateTab(true) },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = KryptSpacing.xl)
                                .padding(bottom = 72.dp),
                        )
                    }
                    baseTabs.isEmpty() -> {
                        NormalTabsEmptyState(
                            onCreateTab = { onCreateTab(false) },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = KryptSpacing.xl)
                                .padding(bottom = 72.dp),
                        )
                    }
                    filteredTabs.isEmpty() -> {
                        SearchTabsEmptyState(
                            onClear = { searchQuery = "" },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = KryptSpacing.xl)
                                .padding(bottom = 72.dp),
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = KryptSpacing.lg,
                                end = KryptSpacing.lg,
                                top = KryptSpacing.xs,
                                bottom = 104.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(KryptSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(KryptSpacing.md),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(
                                items = filteredTabs,
                                key = { it.id },
                            ) { tab ->
                                TabGridCard(
                                    tab = tab,
                                    isActive = tab.id == tabsState.activeTabId,
                                    onSelect = { onSelectTab(tab.id) },
                                    onClose = { onCloseTab(tab.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        TabManagerDock(
            isPrivateMode = showPrivateOnly,
            canCloseAll = baseTabs.isNotEmpty(),
            onNewTab = { onCreateTab(showPrivateOnly) },
            onCloseAll = {
                if (baseTabs.size > 1) {
                    showCloseAllDialog = true
                } else if (baseTabs.isNotEmpty()) {
                    onCloseAll(showPrivateOnly)
                }
            },
            onDone = onDismiss,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = KryptSpacing.lg, vertical = KryptSpacing.md),
        )
    }

    if (showCloseAllDialog) {
        CloseAllTabsDialog(
            privateOnly = showPrivateOnly,
            count = baseTabs.size,
            onDismiss = { showCloseAllDialog = false },
            onConfirm = {
                showCloseAllDialog = false
                onCloseAll(showPrivateOnly)
            },
        )
    }
}

@Composable
private fun TabManagerHeader(
    normalCount: Int,
    privateCount: Int,
    showPrivateOnly: Boolean,
    onSelectMode: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        KryptGlassSurface(shape = KryptShapes.pill) {
            Row(
                modifier = Modifier.padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedTabPill(
                    label = "Tabs ($normalCount)",
                    selected = !showPrivateOnly,
                    accentColor = colors.primaryText,
                    onClick = { onSelectMode(false) },
                )
                SegmentedTabPill(
                    label = "Private ($privateCount)",
                    selected = showPrivateOnly,
                    accentColor = colors.privateAccent,
                    onClick = { onSelectMode(true) },
                )
            }
        }

        KryptIconButton(
            onClick = onDismiss,
            icon = KryptIcons.Close,
            contentDescription = "Done",
            size = 38.dp,
            tint = colors.secondaryText,
        )
    }
}

@Composable
private fun SegmentedTabPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val colors = KryptTheme.colors
    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(KryptShapes.pill)
            .background(
                color = if (selected) {
                    if (accentColor == colors.privateAccent) {
                        colors.privateAccent.copy(alpha = 0.16f)
                    } else {
                        colors.elevatedSurface
                    }
                } else {
                    Color.Transparent
                },
                shape = KryptShapes.pill,
            )
            .then(
                if (selected) {
                    Modifier.border(
                        BorderStroke(0.8.dp, accentColor.copy(alpha = 0.32f)),
                        KryptShapes.pill,
                    )
                } else {
                    Modifier
                },
            )
            .semantics {
                this.selected = selected
            }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = KryptSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = KryptTheme.typography.labelMedium.tabularNums().copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) accentColor else colors.mutedText,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentlyClosedBar(
    entry: ClosedTabEntry,
    onReopen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val label = remember(entry.title, entry.url) {
        entry.title.ifBlank { displayHost(entry.url).ifBlank { "Closed tab" } }
    }

    KryptGlassSurface(
        shape = KryptShapes.card,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KryptSpacing.MinTouchTarget)
                .padding(start = KryptSpacing.md, end = KryptSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = KryptIcons.History,
                contentDescription = null,
                tint = colors.mutedText,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(KryptSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recently closed",
                    style = KryptTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp),
                    color = colors.mutedText,
                    maxLines = 1,
                )
                Text(
                    text = label,
                    style = KryptTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = KryptSpacing.MinTouchTarget)
                    .clip(KryptShapes.pill)
                    .clickable(role = Role.Button, onClick = onReopen)
                    .padding(horizontal = KryptSpacing.md),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Reopen",
                    style = KryptTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = KryptColors.HoloCyan,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TabGridCard(
    tab: BrowserTab,
    isActive: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = KryptTheme.colors
    val isBlankOrInternal = tab.url.isBlank() || isInternalUrl(tab.url)
    val hostText = remember(tab.url) {
        if (isBlankOrInternal) "New tab" else displayHost(tab.url).ifBlank { "New tab" }
    }
    val displayTitle = tab.title.ifBlank { hostText }
    val monogram = remember(displayTitle, hostText, isBlankOrInternal) {
        if (isBlankOrInternal) {
            null
        } else {
            hostText.firstOrNull { it.isLetterOrDigit() }?.uppercase()
                ?: displayTitle.firstOrNull { it.isLetterOrDigit() }?.uppercase()
        }
    }

    val (securityIcon, securityTint) = when {
        tab.error != null || tab.securityState.level == SecurityLevel.ERROR ->
            KryptIcons.Warning to colors.danger
        tab.isPrivate && isBlankOrInternal ->
            KryptIcons.Private to colors.privateAccent
        isBlankOrInternal || tab.securityState.level == SecurityLevel.INTERNAL ->
            KryptIcons.Home to colors.mutedText
        tab.securityState.level == SecurityLevel.SECURE_HTTPS ->
            KryptIcons.Lock to colors.secure
        tab.securityState.level == SecurityLevel.INSECURE_HTTP ->
            KryptIcons.Unlock to colors.warning
        else ->
            KryptIcons.Globe to colors.mutedText
    }

    val cardModifier = Modifier
        .fillMaxWidth()
        .aspectRatio(0.86f)
        .clip(KryptShapes.card)
        .semantics {
            this.selected = isActive
            contentDescription = "${displayTitle}${if (tab.isPrivate) ", private tab" else ""}"
        }
        .clickable(role = Role.Button, onClick = onSelect)

    KryptGlassSurface(
        shape = KryptShapes.card,
        elevated = isActive,
        holoBorder = isActive,
        modifier = cardModifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (tab.isPrivate) {
                        Modifier.background(
                            colors.privateAccent.copy(alpha = if (isActive) 0.09f else 0.04f),
                        )
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (tab.isPrivate && !isActive) {
                        Modifier.border(
                            BorderStroke(1.dp, colors.privateAccent.copy(alpha = 0.34f)),
                            KryptShapes.card,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header strip: security icon + host + accessible 48dp close button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = KryptSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = securityIcon,
                        contentDescription = null,
                        tint = securityTint,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = hostText,
                        style = KryptTheme.typography.labelSmall.copy(
                            letterSpacing = 0.2.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (tab.isPrivate) {
                            colors.privateAccent.copy(alpha = 0.9f)
                        } else {
                            colors.secondaryText
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    KryptIconButton(
                        onClick = onClose,
                        icon = KryptIcons.Close,
                        contentDescription = "Close $displayTitle",
                        size = 26.dp,
                        tint = colors.mutedText,
                    )
                }

                if (tab.isLoading) {
                    LinearProgressIndicator(
                        progress = { (tab.progress / 100f).coerceIn(0.08f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = if (tab.isPrivate) colors.privateAccent else KryptColors.HoloCyan,
                        trackColor = Color.Transparent,
                    )
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Clean monogram emblem (no fake screenshots)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(KryptShapes.pill)
                            .background(
                                color = if (tab.isPrivate) {
                                    colors.privateAccent.copy(alpha = 0.12f)
                                } else {
                                    colors.secondarySurface
                                },
                                shape = KryptShapes.pill,
                            )
                            .border(
                                BorderStroke(
                                    0.8.dp,
                                    if (tab.isPrivate) {
                                        colors.privateAccent.copy(alpha = 0.3f)
                                    } else {
                                        colors.subtleBorder
                                    },
                                ),
                                KryptShapes.pill,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (monogram != null) {
                            Text(
                                text = monogram,
                                style = KryptTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = colors.primaryText,
                                maxLines = 1,
                            )
                        } else {
                            Icon(
                                imageVector = if (tab.isPrivate) KryptIcons.Private else KryptIcons.Home,
                                contentDescription = null,
                                tint = if (tab.isPrivate) colors.privateAccent else colors.secondaryText,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Crisp 2-line title footer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KryptSpacing.md)
                        .padding(bottom = KryptSpacing.md),
                ) {
                    Text(
                        text = displayTitle,
                        style = KryptTheme.typography.bodyMedium.copy(
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            lineHeight = 17.sp,
                        ),
                        color = colors.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivateTabsEmptyState(
    onCreatePrivateTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    KryptGlassSurface(
        shape = KryptShapes.panel,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.privateAccent.copy(alpha = 0.04f))
                .padding(KryptSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(colors.privateAccent.copy(alpha = 0.12f), KryptShapes.pill)
                    .border(
                        BorderStroke(0.9.dp, colors.privateAccent.copy(alpha = 0.35f)),
                        KryptShapes.pill,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = KryptIcons.Private,
                    contentDescription = null,
                    tint = colors.privateAccent,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(KryptSpacing.lg))
            Text(
                text = "No private tabs",
                style = KryptTheme.typography.headlineMedium,
                color = colors.primaryText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(KryptSpacing.sm))
            Text(
                text = "Private tabs don't save history, cookies, or site data after you close them. Your network, ISP, and visited websites can still see your connection.",
                style = KryptTheme.typography.bodyMedium,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(KryptSpacing.xl))
            KryptActionButton(
                text = "New private tab",
                icon = KryptIcons.Plus,
                primary = true,
                onClick = onCreatePrivateTab,
            )
        }
    }
}

@Composable
private fun NormalTabsEmptyState(
    onCreateTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = KryptIcons.Tabs,
            contentDescription = null,
            tint = colors.mutedText,
            modifier = Modifier.size(36.dp),
        )
        Spacer(modifier = Modifier.height(KryptSpacing.md))
        Text(
            text = "No open tabs",
            style = KryptTheme.typography.headlineMedium,
            color = colors.primaryText,
        )
        Spacer(modifier = Modifier.height(KryptSpacing.lg))
        KryptActionButton(
            text = "New tab",
            icon = KryptIcons.Plus,
            primary = true,
            onClick = onCreateTab,
        )
    }
}

@Composable
private fun SearchTabsEmptyState(
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No matching tabs",
            style = KryptTheme.typography.titleMedium,
            color = colors.primaryText,
        )
        Spacer(modifier = Modifier.height(KryptSpacing.md))
        KryptActionButton(
            text = "Clear search",
            onClick = onClear,
        )
    }
}

@Composable
private fun TabManagerDock(
    isPrivateMode: Boolean,
    canCloseAll: Boolean,
    onNewTab: () -> Unit,
    onCloseAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val newTabDescription = if (isPrivateMode) "New private tab" else "New tab"

    KryptGlassSurface(
        shape = KryptShapes.pill,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(
                start = KryptSpacing.xs,
                end = KryptSpacing.md,
                top = 6.dp,
                bottom = 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KryptSpacing.sm),
        ) {
            KryptHoloButton(
                onClick = onNewTab,
                icon = KryptIcons.Plus,
                contentDescription = newTabDescription,
                size = 44.dp,
            )

            Box(
                modifier = Modifier
                    .heightIn(min = KryptSpacing.MinTouchTarget)
                    .clip(KryptShapes.pill)
                    .clickable(
                        enabled = canCloseAll,
                        role = Role.Button,
                        onClick = onCloseAll,
                    )
                    .padding(horizontal = KryptSpacing.md),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Close all",
                    style = KryptTheme.typography.labelLarge,
                    color = if (canCloseAll) colors.secondaryText else colors.mutedText.copy(alpha = 0.45f),
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .heightIn(min = KryptSpacing.MinTouchTarget)
                    .clip(KryptShapes.pill)
                    .background(colors.elevatedSurface, KryptShapes.pill)
                    .border(BorderStroke(0.8.dp, colors.subtleBorder), KryptShapes.pill)
                    .clickable(role = Role.Button, onClick = onDone)
                    .padding(horizontal = KryptSpacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Done",
                    style = KryptTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CloseAllTabsDialog(
    privateOnly: Boolean,
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = KryptTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        KryptGlassSurface(
            shape = KryptShapes.panel,
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KryptSpacing.xl)
                .widthIn(max = 400.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(KryptSpacing.xl),
            ) {
                Text(
                    text = if (privateOnly) {
                        "Close $count private tabs?"
                    } else {
                        "Close $count tabs?"
                    },
                    style = KryptTheme.typography.headlineMedium,
                    color = colors.primaryText,
                )
                Spacer(modifier = Modifier.height(KryptSpacing.sm))
                Text(
                    text = if (privateOnly) {
                        "Private tabs and their session data will be cleared immediately and cannot be reopened."
                    } else {
                        "You can reopen the most recently closed tab from the tab manager."
                    },
                    style = KryptTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
                Spacer(modifier = Modifier.height(KryptSpacing.xl))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    KryptActionButton(
                        text = "Cancel",
                        onClick = onDismiss,
                    )
                    Spacer(modifier = Modifier.width(KryptSpacing.sm))
                    KryptActionButton(
                        text = "Close all",
                        icon = KryptIcons.Trash,
                        primary = true,
                        onClick = onConfirm,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF050507, widthDp = 390, heightDp = 844)
@Composable
private fun TabManagerScreenPreview() {
    KryptTheme {
        TabManagerScreen(
            tabsState = TabsState(
                tabs = listOf(
                    BrowserTab(
                        id = "1",
                        title = "DuckDuckGo — Privacy, simplified.",
                        url = "https://duckduckgo.com",
                        securityState = dev.krypt.browser.engine.SecurityState(
                            level = SecurityLevel.SECURE_HTTPS,
                            host = "duckduckgo.com",
                            isVerified = true,
                        ),
                    ),
                    BrowserTab(
                        id = "2",
                        title = "Kotlin Programming Language",
                        url = "https://kotlinlang.org",
                        isLoading = true,
                        progress = 62,
                        securityState = dev.krypt.browser.engine.SecurityState(
                            level = SecurityLevel.SECURE_HTTPS,
                            host = "kotlinlang.org",
                            isVerified = true,
                        ),
                    ),
                    BrowserTab(
                        id = "3",
                        title = "New tab",
                        url = "",
                    ),
                ),
                activeTabId = "1",
                recentlyClosed = listOf(
                    ClosedTabEntry(
                        url = "https://www.wikipedia.org",
                        title = "Wikipedia",
                        groupId = null,
                        closedAtMs = 0L,
                    ),
                ),
            ),
            onSelectTab = {},
            onCloseTab = {},
            onCreateTab = {},
            onReopenClosed = {},
            onCloseAll = {},
            onDismiss = {},
        )
    }
}
