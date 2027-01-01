package dev.krypt.features.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.krypt.core.common.HistoryItem
import dev.krypt.core.common.ParsedInput
import dev.krypt.core.common.SearchEngine
import dev.krypt.core.common.ShortcutItem
import dev.krypt.core.common.displayHost
import dev.krypt.core.common.looksLikeUrl
import dev.krypt.core.common.parseInput
import dev.krypt.core.designsystem.components.KryptActionButton
import dev.krypt.core.designsystem.components.KryptGlassSurface
import dev.krypt.core.designsystem.components.KryptHoloButton
import dev.krypt.core.designsystem.components.KryptIconButton
import dev.krypt.core.designsystem.components.KryptSearchField
import dev.krypt.core.designsystem.components.KryptToolbarButton
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptColors
import dev.krypt.core.designsystem.theme.KryptMath
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptSpacing
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.core.designsystem.theme.tabularNums
import dev.krypt.privacy.TrackingProtectionLevel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

data class HomeUiState(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
    val totalBlocked: Int = 0,
    val shortcuts: List<ShortcutItem> = emptyList(),
    val recentlyVisited: List<HistoryItem> = emptyList(),
    val tabCount: Int = 1,
    val privateTabCount: Int = 0,
    val isPrivateMode: Boolean = false,
    val showClock: Boolean = true,
    val showRecentlyVisited: Boolean = true,
    val clipboardUrl: String? = null,
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onSubmitInput: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenTabs: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenNewPrivateTab: () -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onRemoveShortcut: (id: String) -> Unit,
    onClearClipboardHint: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val keyboardController = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var editingShortcuts by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val submitQuery: () -> Unit = {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            keyboardController?.hide()
            onSubmitInput(trimmed)
            query = ""
        }
    }

    val ambientBrush = remember(state.isPrivateMode, colors.privateAccent) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to if (state.isPrivateMode) {
                    colors.privateAccent.copy(alpha = 0.08f)
                } else {
                    Color(0xFF0D0D14)
                },
                0.38f to Color.Transparent,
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = KryptSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(KryptSpacing.sm))

            HomeTopBar(
                isPrivateMode = state.isPrivateMode,
                trackingProtectionLevel = state.trackingProtectionLevel,
                totalBlocked = state.totalBlocked,
                onOpenPrivacy = onOpenPrivacy,
            )

            Spacer(modifier = Modifier.height(if (state.showClock) KryptSpacing.xxl else KryptSpacing.xl))

            if (state.showClock) {
                HomeClockHeader(isPrivateMode = state.isPrivateMode)
                Spacer(modifier = Modifier.height(KryptSpacing.xl))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                KryptSearchField(
                    value = query,
                    onValueChange = { query = it },
                    onSubmit = submitQuery,
                    placeholder = "Search ${state.searchEngine.displayName} or enter address",
                    isPrivate = state.isPrivateMode,
                    onClear = if (query.isNotEmpty()) ({ query = "" }) else null,
                    trailingContent = if (query.isNotBlank()) {
                        {
                            KryptIconButton(
                                onClick = submitQuery,
                                icon = KryptIcons.ArrowUpRight,
                                contentDescription = "Go",
                                size = 32.dp,
                                tint = if (state.isPrivateMode) colors.privateAccent else colors.primaryText,
                            )
                        }
                    } else {
                        null
                    },
                )

                val clipboardUrl = state.clipboardUrl?.takeIf { it.isNotBlank() }
                AnimatedVisibility(
                    visible = clipboardUrl != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    if (clipboardUrl != null) {
                        ClipboardLinkChip(
                            url = clipboardUrl,
                            isPrivateMode = state.isPrivateMode,
                            onOpen = {
                                onClearClipboardHint()
                                onOpenUrl(clipboardUrl)
                            },
                            onDismiss = onClearClipboardHint,
                            modifier = Modifier.padding(top = KryptSpacing.md),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(KryptSpacing.xl))

                ShortcutsSection(
                    shortcuts = state.shortcuts,
                    isEditing = editingShortcuts,
                    isPrivateMode = state.isPrivateMode,
                    onToggleEdit = { editingShortcuts = !editingShortcuts },
                    onOpenShortcut = { shortcut ->
                        if (editingShortcuts) {
                            editingShortcuts = false
                        } else {
                            onOpenUrl(shortcut.url)
                        }
                    },
                    onRemoveShortcut = onRemoveShortcut,
                    onAddClick = {
                        editingShortcuts = false
                        showAddShortcutDialog = true
                    },
                )

                if (state.showRecentlyVisited && state.recentlyVisited.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(KryptSpacing.xl))
                    RecentlyVisitedSection(
                        items = state.recentlyVisited.take(4),
                        onOpenItem = { onOpenUrl(it.url) },
                    )
                }
            }

            // Bottom breathing room so scrolled content clears the floating holographic dock
            Spacer(modifier = Modifier.height(108.dp))
        }

        HomeDock(
            tabCount = if (state.isPrivateMode) {
                state.privateTabCount.coerceAtLeast(1)
            } else {
                state.tabCount.coerceAtLeast(1)
            },
            isPrivateMode = state.isPrivateMode,
            onHomeClick = {
                editingShortcuts = false
                query = ""
            },
            onOpenTabs = onOpenTabs,
            onOpenNewPrivateTab = onOpenNewPrivateTab,
            onOpenBookmarks = onOpenBookmarks,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = KryptSpacing.lg, vertical = KryptSpacing.md),
        )
    }

    if (showAddShortcutDialog) {
        AddShortcutDialog(
            onDismiss = { showAddShortcutDialog = false },
            onAdd = { title, url ->
                onAddShortcut(title, url)
                showAddShortcutDialog = false
            },
        )
    }
}

@Composable
private fun HomeTopBar(
    isPrivateMode: Boolean,
    trackingProtectionLevel: TrackingProtectionLevel,
    totalBlocked: Int,
    onOpenPrivacy: () -> Unit,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KryptSpacing.MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KryptSpacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Image(
                painter = painterResource(id = R.drawable.krypt_symbol_silver),
                contentDescription = "KRYPT",
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(KryptSpacing.sm))
            Text(
                text = "KRYPT",
                style = KryptTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.6.sp,
                ),
                color = colors.primaryText,
                maxLines = 1,
            )
            if (isPrivateMode) {
                Spacer(modifier = Modifier.width(KryptSpacing.sm))
                Row(
                    modifier = Modifier
                        .clip(KryptShapes.pill)
                        .background(colors.privateAccent.copy(alpha = 0.14f), KryptShapes.pill)
                        .border(
                            BorderStroke(0.8.dp, colors.privateAccent.copy(alpha = 0.42f)),
                            KryptShapes.pill,
                        )
                        .padding(horizontal = KryptSpacing.sm, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = KryptIcons.Private,
                        contentDescription = null,
                        tint = colors.privateAccent,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Private",
                        style = KryptTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp),
                        color = colors.privateAccent,
                        maxLines = 1,
                    )
                }
            }
        }

        val (shieldIcon, shieldTint, statusLabel) = when (trackingProtectionLevel) {
            TrackingProtectionLevel.STRICT -> Triple(
                KryptIcons.ShieldCheck,
                colors.secure,
                "Strict · ${formatCompactCount(totalBlocked)} blocked",
            )
            TrackingProtectionLevel.STANDARD -> Triple(
                KryptIcons.Shield,
                colors.warning,
                "Standard · ${formatCompactCount(totalBlocked)} blocked",
            )
            TrackingProtectionLevel.OFF -> Triple(
                KryptIcons.ShieldOff,
                colors.mutedText,
                "Shield off",
            )
        }

        Box(
            modifier = Modifier
                .heightIn(min = KryptSpacing.MinTouchTarget)
                .clip(KryptShapes.pill)
                .clickable(
                    role = Role.Button,
                    onClick = onOpenPrivacy,
                )
                .semantics {
                    contentDescription = "Privacy dashboard: $statusLabel"
                },
            contentAlignment = Alignment.Center,
        ) {
            KryptGlassSurface(
                shape = KryptShapes.pill,
                elevated = false,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = KryptSpacing.md, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = shieldIcon,
                        contentDescription = null,
                        tint = shieldTint,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusLabel,
                        style = KryptTheme.typography.labelMedium.tabularNums(),
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeClockHeader(
    isPrivateMode: Boolean,
) {
    val colors = KryptTheme.colors
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()) }

    // Update strictly at the next minute boundary to avoid unnecessary wakeups.
    LaunchedEffect(Unit) {
        while (true) {
            val currentMillis = System.currentTimeMillis()
            val delayMillis = (60_000L - (currentMillis % 60_000L)).coerceAtLeast(250L)
            delay(delayMillis)
            now = LocalDateTime.now()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = now.format(timeFormatter),
            style = KryptTheme.typography.displayLarge.tabularNums().copy(
                fontSize = 62.sp,
                lineHeight = 66.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-2.2).sp,
            ),
            color = colors.primaryText,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(KryptSpacing.xs))
        Text(
            text = now.format(dateFormatter),
            style = KryptTheme.typography.bodyMedium.copy(
                letterSpacing = 0.6.sp,
            ),
            color = if (isPrivateMode) colors.privateAccent.copy(alpha = 0.85f) else colors.mutedText,
            maxLines = 1,
        )
    }
}

@Composable
private fun ClipboardLinkChip(
    url: String,
    isPrivateMode: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val host = remember(url) { displayHost(url).ifBlank { url } }

    KryptGlassSurface(
        shape = KryptShapes.pill,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KryptSpacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(start = KryptSpacing.md, end = KryptSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = KryptIcons.ExternalLink,
                contentDescription = null,
                tint = if (isPrivateMode) colors.privateAccent else KryptColors.HoloCyan,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(KryptSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Open copied link",
                    style = KryptTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                    color = colors.mutedText,
                    maxLines = 1,
                )
                Text(
                    text = host,
                    style = KryptTheme.typography.bodyMedium,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            KryptIconButton(
                onClick = onDismiss,
                icon = KryptIcons.Close,
                contentDescription = "Dismiss copied link",
                size = 28.dp,
                tint = colors.mutedText,
            )
        }
    }
}

@Composable
private fun ShortcutsSection(
    shortcuts: List<ShortcutItem>,
    isEditing: Boolean,
    isPrivateMode: Boolean,
    onToggleEdit: () -> Unit,
    onOpenShortcut: (ShortcutItem) -> Unit,
    onRemoveShortcut: (String) -> Unit,
    onAddClick: () -> Unit,
) {
    val colors = KryptTheme.colors
    val columns = 4
    // Build a flat list of slots: shortcuts followed by the trailing '+' add tile.
    val totalSlots = shortcuts.size + 1
    val rows = (totalSlots + columns - 1) / columns

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isEditing || shortcuts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = KryptSpacing.sm, start = KryptSpacing.xs, end = KryptSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "SHORTCUTS",
                    style = KryptTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = colors.mutedText,
                )
                if (isEditing) {
                    Text(
                        text = "Done",
                        style = KryptTheme.typography.labelMedium,
                        color = if (isPrivateMode) colors.privateAccent else colors.primaryText,
                        modifier = Modifier
                            .clip(KryptShapes.pill)
                            .clickable(role = Role.Button, onClick = onToggleEdit)
                            .padding(horizontal = KryptSpacing.sm, vertical = KryptSpacing.xs),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(KryptSpacing.md)) {
            for (rowIndex in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KryptSpacing.sm),
                ) {
                    for (colIndex in 0 until columns) {
                        val slotIndex = rowIndex * columns + colIndex
                        when {
                            slotIndex < shortcuts.size -> {
                                val shortcut = shortcuts[slotIndex]
                                ShortcutTile(
                                    shortcut = shortcut,
                                    isEditing = isEditing,
                                    isPrivateMode = isPrivateMode,
                                    onClick = { onOpenShortcut(shortcut) },
                                    onLongClick = onToggleEdit,
                                    onRemove = { onRemoveShortcut(shortcut.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            slotIndex == shortcuts.size -> {
                                AddShortcutTile(
                                    onClick = onAddClick,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            else -> {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTile(
    shortcut: ShortcutItem,
    isEditing: Boolean,
    isPrivateMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val monogram = remember(shortcut.title, shortcut.url) {
        extractMonogram(shortcut.title, shortcut.url)
    }
    val tileShape = RoundedCornerShape(KryptMath.ShortcutCornerRadius)

    Column(
        modifier = modifier
            .clip(KryptShapes.card)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = KryptSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = KryptMath.ShortcutMaxTileSize)
                .fillMaxWidth(0.80f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            KryptGlassSurface(
                shape = tileShape,
                elevated = isEditing,
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isPrivateMode) {
                                Modifier.background(colors.privateAccent.copy(alpha = 0.04f))
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = monogram,
                        style = KryptTheme.typography.titleMedium.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (isPrivateMode) {
                            colors.primaryText
                        } else {
                            colors.primaryText.copy(alpha = 0.92f)
                        },
                        maxLines = 1,
                    )
                }
            }

            if (isEditing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .clip(KryptShapes.pill)
                        .background(colors.elevatedSurface, KryptShapes.pill)
                        .border(0.9.dp, colors.danger.copy(alpha = 0.7f), KryptShapes.pill)
                        .clickable(role = Role.Button, onClick = onRemove)
                        .semantics { contentDescription = "Remove ${shortcut.title}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = KryptIcons.Close,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(KryptSpacing.xs))
        Text(
            text = shortcut.title.ifBlank { displayHost(shortcut.url) },
            style = KryptTheme.typography.bodySmall,
            color = colors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun AddShortcutTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val tileShape = RoundedCornerShape(KryptMath.ShortcutCornerRadius)

    Column(
        modifier = modifier
            .clip(KryptShapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = KryptSpacing.xs)
            .semantics { contentDescription = "Add shortcut" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = KryptMath.ShortcutMaxTileSize)
                .fillMaxWidth(0.80f)
                .aspectRatio(1f)
                .clip(tileShape)
                .background(colors.primarySurface.copy(alpha = 0.6f), tileShape)
                .border(BorderStroke(0.9.dp, colors.subtleBorder.copy(alpha = 0.75f)), tileShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = KryptIcons.Plus,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(KryptSpacing.xs))
        Text(
            text = "Add",
            style = KryptTheme.typography.bodySmall,
            color = colors.mutedText,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RecentlyVisitedSection(
    items: List<HistoryItem>,
    onOpenItem: (HistoryItem) -> Unit,
) {
    val colors = KryptTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "RECENTLY VISITED",
            style = KryptTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
            color = colors.mutedText,
            modifier = Modifier.padding(
                start = KryptSpacing.xs,
                bottom = KryptSpacing.sm,
            ),
        )

        KryptGlassSurface(
            shape = KryptShapes.card,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { index, item ->
                    val host = remember(item.url) { displayHost(item.url) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = KryptSpacing.MinTouchTarget)
                            .clickable(role = Role.Button, onClick = { onOpenItem(item) })
                            .padding(horizontal = KryptSpacing.md, vertical = KryptSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(colors.secondarySurface, KryptShapes.pill)
                                .border(0.7.dp, colors.subtleBorder, KryptShapes.pill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = KryptIcons.History,
                                contentDescription = null,
                                tint = colors.mutedText,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(KryptSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title.ifBlank { host.ifBlank { item.url } },
                                style = KryptTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (host.isNotBlank()) {
                                Text(
                                    text = host,
                                    style = KryptTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = KryptIcons.ArrowUpRight,
                            contentDescription = null,
                            tint = colors.mutedText,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (index < items.lastIndex) {
                        HorizontalDivider(
                            color = colors.subtleBorder.copy(alpha = 0.5f),
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(horizontal = KryptSpacing.md),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDock(
    tabCount: Int,
    isPrivateMode: Boolean,
    onHomeClick: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenNewPrivateTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badgeText = if (tabCount > 99) "99+" else tabCount.toString()

    KryptGlassSurface(
        shape = KryptShapes.pill,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = KryptMath.DockPadding, vertical = KryptMath.DockPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KryptMath.DockGap),
        ) {
            KryptHoloButton(
                onClick = onHomeClick,
                icon = KryptIcons.HomeFilled,
                contentDescription = "Home",
                size = KryptMath.DockButtonSize,
                selected = true,
                ringIntensity = KryptMath.DockActiveRingIntensity,
            )

            KryptHoloButton(
                onClick = onOpenTabs,
                icon = KryptIcons.Tabs,
                contentDescription = "Tabs ($tabCount)",
                size = KryptMath.DockButtonSize,
                ringIntensity = KryptMath.DockSiblingRingIntensity,
                badgeText = badgeText,
            )

            KryptHoloButton(
                onClick = onOpenNewPrivateTab,
                icon = KryptIcons.Private,
                contentDescription = "New private tab",
                size = KryptMath.DockButtonSize,
                selected = isPrivateMode,
                ringIntensity = if (isPrivateMode) {
                    KryptMath.DockPrivateActiveIntensity
                } else {
                    KryptMath.DockSiblingRingIntensity
                },
            )

            KryptHoloButton(
                onClick = onOpenBookmarks,
                icon = KryptIcons.Bookmark,
                contentDescription = "Bookmarks",
                size = KryptMath.DockButtonSize,
                ringIntensity = KryptMath.DockSiblingRingIntensity,
            )

            KryptHoloButton(
                onClick = onOpenSettings,
                icon = KryptIcons.Settings,
                contentDescription = "Settings",
                size = KryptMath.DockButtonSize,
                ringIntensity = KryptMath.DockSiblingRingIntensity,
            )
        }
    }
}

@Composable
private fun AddShortcutDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, url: String) -> Unit,
) {
    val colors = KryptTheme.colors
    var title by remember { mutableStateOf("") }
    var rawUrl by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val trySubmit: () -> Unit = {
        val candidate = rawUrl.trim()
        if (candidate.isEmpty() || !looksLikeUrl(candidate)) {
            errorMessage = "Enter a valid website address (e.g., example.com)."
        } else {
            val parsed = parseInput(candidate)
            if (parsed is ParsedInput.Navigate) {
                val resolvedTitle = title.trim().ifEmpty { displayHost(parsed.url) }
                onAdd(resolvedTitle, parsed.url)
            } else {
                errorMessage = "Enter a valid HTTP or HTTPS address."
            }
        }
    }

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
                .widthIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(KryptSpacing.xl),
            ) {
                Text(
                    text = "Add shortcut",
                    style = KryptTheme.typography.headlineMedium,
                    color = colors.primaryText,
                )
                Spacer(modifier = Modifier.height(KryptSpacing.lg))

                Text(
                    text = "Title",
                    style = KryptTheme.typography.labelMedium,
                    color = colors.secondaryText,
                )
                Spacer(modifier = Modifier.height(KryptSpacing.xs))
                KryptSearchField(
                    value = title,
                    onValueChange = { title = it },
                    onSubmit = trySubmit,
                    placeholder = "Site name (optional)",
                    leadingIcon = KryptIcons.Bookmark,
                )

                Spacer(modifier = Modifier.height(KryptSpacing.md))

                Text(
                    text = "URL",
                    style = KryptTheme.typography.labelMedium,
                    color = colors.secondaryText,
                )
                Spacer(modifier = Modifier.height(KryptSpacing.xs))
                KryptSearchField(
                    value = rawUrl,
                    onValueChange = {
                        rawUrl = it
                        errorMessage = null
                    },
                    onSubmit = trySubmit,
                    placeholder = "https://example.com",
                    leadingIcon = KryptIcons.Globe,
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(KryptSpacing.sm))
                    Text(
                        text = errorMessage ?: "",
                        style = KryptTheme.typography.bodySmall,
                        color = colors.danger,
                    )
                }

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
                        text = "Add",
                        onClick = trySubmit,
                        primary = true,
                    )
                }
            }
        }
    }
}

private fun extractMonogram(title: String, url: String): String {
    val cleanTitle = title.trim()
    val firstFromTitle = cleanTitle.firstOrNull { it.isLetterOrDigit() }
    if (firstFromTitle != null) return firstFromTitle.uppercase()
    val host = displayHost(url)
    val firstFromHost = host.firstOrNull { it.isLetterOrDigit() }
    return firstFromHost?.uppercase() ?: "•"
}

private fun formatCompactCount(count: Int): String {
    return when {
        count >= 1000 -> "${count / 1000}k"
        else -> count.toString()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF050507, widthDp = 390, heightDp = 844)
@Composable
private fun HomeScreenPreview() {
    KryptTheme {
        HomeScreen(
            state = HomeUiState(
                totalBlocked = 42,
                shortcuts = listOf(
                    ShortcutItem("1", "DuckDuckGo", "https://duckduckgo.com"),
                    ShortcutItem("2", "Wikipedia", "https://wikipedia.org"),
                    ShortcutItem("3", "GitHub", "https://github.com"),
                    ShortcutItem("4", "MDN", "https://developer.mozilla.org"),
                    ShortcutItem("5", "Proton", "https://proton.me"),
                ),
                recentlyVisited = listOf(
                    HistoryItem("h1", "Kotlin Language", "https://kotlinlang.org", 0L),
                    HistoryItem("h2", "Mozilla GeckoView Docs", "https://firefox-source-docs.mozilla.org", 0L),
                ),
                tabCount = 3,
                clipboardUrl = "https://eff.org/privacybadger",
            ),
            onSubmitInput = {},
            onOpenUrl = {},
            onOpenTabs = {},
            onOpenPrivacy = {},
            onOpenSettings = {},
            onOpenBookmarks = {},
            onOpenNewPrivateTab = {},
            onAddShortcut = { _, _ -> },
            onRemoveShortcut = {},
        )
    }
}
