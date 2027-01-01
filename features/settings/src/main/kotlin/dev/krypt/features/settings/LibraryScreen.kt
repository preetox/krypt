package dev.krypt.features.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.core.common.BookmarkItem
import dev.krypt.core.common.HistoryItem
import dev.krypt.core.common.displayHost
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LibraryTab {
    BOOKMARKS,
    HISTORY,
}

@Composable
fun LibraryScreen(
    bookmarks: List<BookmarkItem>,
    history: List<HistoryItem>,
    initialTab: LibraryTab = LibraryTab.BOOKMARKS,
    onOpenUrl: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OverlayTopBar(
            title = "Library",
            subtitle = when (activeTab) {
                LibraryTab.BOOKMARKS -> "${bookmarks.size} saved"
                LibraryTab.HISTORY -> "${history.size} visited"
            },
            onDismiss = onDismiss,
            trailing = {
                if (activeTab == LibraryTab.HISTORY && history.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.clickable { showClearHistoryDialog = true },
                        color = colors.danger.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.75.dp, colors.danger.copy(alpha = 0.30f)),
                    ) {
                        Text(
                            text = "Clear all",
                            color = colors.danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            },
        )

        // Sleek segmented tab switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primarySurface)
                .border(0.75.dp, colors.subtleBorder, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LibraryTabButton(
                label = "Bookmarks",
                selected = activeTab == LibraryTab.BOOKMARKS,
                onClick = { activeTab = LibraryTab.BOOKMARKS },
                modifier = Modifier.weight(1f),
            )
            LibraryTabButton(
                label = "History",
                selected = activeTab == LibraryTab.HISTORY,
                onClick = { activeTab = LibraryTab.HISTORY },
                modifier = Modifier.weight(1f),
            )
        }

        if (activeTab == LibraryTab.HISTORY) {
            DisclosureBanner(
                text = "Private tab visits are never recorded in history.",
                tint = colors.privateAccent,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        when (activeTab) {
            LibraryTab.BOOKMARKS -> {
                if (bookmarks.isEmpty()) {
                    EmptyLibraryState(
                        icon = KryptIcons.Bookmark,
                        title = "No bookmarks yet",
                        message = "Tap the bookmark icon in the browser toolbar to save pages locally on this device.",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        itemsIndexed(bookmarks, key = { _, item -> item.id }) { index, item ->
                            LibraryItemRow(
                                title = item.title.ifBlank { displayHost(item.url) },
                                subtitle = displayHost(item.url),
                                meta = formatDate(item.createdAtMs),
                                onOpen = { onOpenUrl(item.url) },
                                onRemove = { onRemoveBookmark(item.id) },
                                removeContentDescription = "Remove bookmark ${item.title}",
                            )
                            if (index < bookmarks.lastIndex) {
                                HorizontalDivider(
                                    color = colors.subtleBorder,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            LibraryTab.HISTORY -> {
                if (history.isEmpty()) {
                    EmptyLibraryState(
                        icon = KryptIcons.History,
                        title = "No browsing history",
                        message = "Standard tab visits appear here when saved locally. Private tab visits are never recorded.",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        itemsIndexed(history, key = { _, item -> item.id }) { index, item ->
                            LibraryItemRow(
                                title = item.title.ifBlank { displayHost(item.url) },
                                subtitle = displayHost(item.url),
                                meta = formatDateTime(item.visitedAtMs),
                                onOpen = { onOpenUrl(item.url) },
                                onRemove = { onRemoveHistoryItem(item.id) },
                                removeContentDescription = "Remove history entry ${item.title}",
                            )
                            if (index < history.lastIndex) {
                                HorizontalDivider(
                                    color = colors.subtleBorder,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = colors.primarySurface,
            titleContentColor = colors.primaryText,
            textContentColor = colors.secondaryText,
            title = {
                Text(
                    text = "Clear browsing history?",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Text(
                    text = "This removes all saved standard-tab history entries from this device. Bookmarks will not be affected.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = colors.secondaryText)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Clear history", fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
private fun LibraryTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.holoCyan.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.holoCyan else colors.secondaryText,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun LibraryItemRow(
    title: String,
    subtitle: String,
    meta: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    removeContentDescription: String,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.primaryText,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (meta.isNotBlank()) "$subtitle • $meta" else subtitle,
                color = colors.mutedText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = KryptIcons.Trash,
                contentDescription = removeContentDescription,
                tint = colors.mutedText,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun EmptyLibraryState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.primarySurface)
                    .border(0.75.dp, colors.subtleBorder, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                color = colors.primaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                color = colors.mutedText,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
}

private fun formatDateTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestampMs))
}
