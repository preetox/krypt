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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.core.common.BookmarkItem
import dev.krypt.core.common.HistoryItem
import dev.krypt.core.common.displayHost
import dev.krypt.core.designsystem.components.KryptDialog
import dev.krypt.core.designsystem.components.KryptDivider
import dev.krypt.core.designsystem.components.KryptIconButton
import dev.krypt.core.designsystem.components.KryptSearchField
import dev.krypt.core.designsystem.components.KryptSectionHeader
import dev.krypt.core.designsystem.components.KryptSegmentedControl
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.core.designsystem.theme.tabularNums
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class LibraryTab {
    BOOKMARKS,
    HISTORY,
}

private enum class BookmarkSort {
    RECENT,
    TITLE,
}

private enum class HistoryBucket(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    EARLIER("Earlier"),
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
    var searchQuery by remember { mutableStateOf("") }
    var bookmarkSort by remember { mutableStateOf(BookmarkSort.RECENT) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val filteredBookmarks = remember(bookmarks, searchQuery, bookmarkSort) {
        val q = searchQuery.trim().lowercase()
        val matched = if (q.isEmpty()) {
            bookmarks
        } else {
            bookmarks.filter { item ->
                item.title.lowercase().contains(q) || item.url.lowercase().contains(q)
            }
        }
        when (bookmarkSort) {
            BookmarkSort.RECENT -> matched.sortedByDescending { it.createdAtMs }
            BookmarkSort.TITLE -> matched.sortedBy {
                it.title.ifBlank { displayHost(it.url) }.lowercase()
            }
        }
    }

    val groupedHistory = remember(history, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val matched = if (q.isEmpty()) {
            history
        } else {
            history.filter { item ->
                item.title.lowercase().contains(q) || item.url.lowercase().contains(q)
            }
        }.sortedByDescending { it.visitedAtMs }

        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfToday = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val startOfYesterday = cal.timeInMillis

        matched.groupBy { item ->
            when {
                item.visitedAtMs >= startOfToday -> HistoryBucket.TODAY
                item.visitedAtMs >= startOfYesterday -> HistoryBucket.YESTERDAY
                else -> HistoryBucket.EARLIER
            }
        }.let { map ->
            HistoryBucket.entries.mapNotNull { bucket ->
                val list = map[bucket]
                if (list.isNullOrEmpty()) null else bucket to list
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KryptPureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        KryptOverlayHeader(
            title = "Library",
            subtitle = when (activeTab) {
                LibraryTab.BOOKMARKS -> "${bookmarks.size} saved"
                LibraryTab.HISTORY -> "${history.size} visited"
            },
            onDismiss = onDismiss,
            trailing = {
                if (activeTab == LibraryTab.HISTORY && history.isNotEmpty()) {
                    KryptIconButton(
                        onClick = { showClearHistoryDialog = true },
                        icon = KryptIcons.Trash,
                        contentDescription = "Clear all history",
                        size = 38.dp,
                        tint = colors.danger,
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KryptSegmentedControl(
                options = LibraryTab.entries,
                selected = activeTab,
                label = { tab ->
                    when (tab) {
                        LibraryTab.BOOKMARKS -> "Bookmarks"
                        LibraryTab.HISTORY -> "History"
                    }
                },
                onSelect = { activeTab = it },
            )

            KryptSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                onSubmit = {},
                placeholder = when (activeTab) {
                    LibraryTab.BOOKMARKS -> "Filter bookmarks"
                    LibraryTab.HISTORY -> "Filter history"
                },
                leadingIcon = KryptIcons.Search,
                onClear = if (searchQuery.isNotEmpty()) {
                    { searchQuery = "" }
                } else {
                    null
                },
            )

            if (activeTab == LibraryTab.BOOKMARKS && bookmarks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "SORT",
                        style = KryptTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                        ),
                        color = colors.mutedText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SortPill(
                            label = "Recent",
                            selected = bookmarkSort == BookmarkSort.RECENT,
                            onClick = { bookmarkSort = BookmarkSort.RECENT },
                        )
                        SortPill(
                            label = "Title",
                            selected = bookmarkSort == BookmarkSort.TITLE,
                            onClick = { bookmarkSort = BookmarkSort.TITLE },
                        )
                    }
                }
            }

            if (activeTab == LibraryTab.HISTORY) {
                DisclosureNote(
                    text = "Private tab visits are never recorded in history.",
                )
            }
        }

        when (activeTab) {
            LibraryTab.BOOKMARKS -> {
                if (bookmarks.isEmpty()) {
                    EmptyLibraryState(
                        icon = KryptIcons.Bookmark,
                        title = "No bookmarks yet",
                        message = "Tap the bookmark icon in the toolbar to save pages locally on this device.",
                        modifier = Modifier.weight(1f),
                    )
                } else if (filteredBookmarks.isEmpty()) {
                    EmptyLibraryState(
                        icon = KryptIcons.Search,
                        title = "No matching bookmarks",
                        message = "Try a different title or domain filter.",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        itemsIndexed(filteredBookmarks, key = { _, item -> item.id }) { index, item ->
                            if (index > 0) {
                                KryptDivider()
                            }
                            LibraryItemRow(
                                title = item.title.ifBlank { displayHost(item.url) },
                                subtitle = displayHost(item.url),
                                meta = formatDate(item.createdAtMs),
                                onOpen = { onOpenUrl(item.url) },
                                onRemove = { onRemoveBookmark(item.id) },
                                removeContentDescription = "Remove bookmark ${item.title}",
                            )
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
                } else if (groupedHistory.isEmpty()) {
                    EmptyLibraryState(
                        icon = KryptIcons.Search,
                        title = "No matching history",
                        message = "Try a different title or domain filter.",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    ) {
                        groupedHistory.forEach { (bucket, items) ->
                            item(key = "header_${bucket.name}") {
                                KryptSectionHeader(title = bucket.label)
                            }
                            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                                if (index > 0) {
                                    KryptDivider()
                                }
                                LibraryItemRow(
                                    title = item.title.ifBlank { displayHost(item.url) },
                                    subtitle = displayHost(item.url),
                                    meta = if (bucket == HistoryBucket.TODAY || bucket == HistoryBucket.YESTERDAY) {
                                        formatTime(item.visitedAtMs)
                                    } else {
                                        formatDateTime(item.visitedAtMs)
                                    },
                                    onOpen = { onOpenUrl(item.url) },
                                    onRemove = { onRemoveHistoryItem(item.id) },
                                    removeContentDescription = "Remove history entry ${item.title}",
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        KryptDialog(
            title = "Clear browsing history?",
            message = "This removes all saved standard-tab history entries from this device. Bookmarks will not be affected.",
            confirmText = "Clear history",
            dismissText = "Cancel",
            destructive = true,
            onDismiss = { showClearHistoryDialog = false },
            onConfirm = {
                showClearHistoryDialog = false
                onClearHistory()
            },
        )
    }
}

@Composable
private fun SortPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = KryptTheme.colors
    Box(
        modifier = Modifier
            .clip(KryptShapes.pill)
            .background(if (selected) Color(0xFF1A1A22) else Color.Transparent, KryptShapes.pill)
            .border(
                BorderStroke(0.75.dp, if (selected) Color(0xFF34343F) else KryptHairline),
                KryptShapes.pill,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = KryptTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) colors.primaryText else colors.mutedText,
            maxLines = 1,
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
            .clickable(onClick = onOpen)
            .padding(start = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
                text = if (meta.isNotBlank()) "$subtitle · $meta" else subtitle,
                style = KryptTheme.typography.bodySmall.tabularNums().copy(fontSize = 12.sp),
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        KryptIconButton(
            onClick = onRemove,
            icon = KryptIcons.Trash,
            contentDescription = removeContentDescription,
            size = 34.dp,
            tint = colors.mutedText,
        )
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
            .padding(horizontal = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(KryptGroupSurface, CircleShape)
                    .border(BorderStroke(0.75.dp, KryptGroupBorder), CircleShape),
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
                style = KryptTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.primaryText,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = KryptTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                ),
                color = colors.mutedText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
}

private fun formatTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMs))
}

private fun formatDateTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestampMs))
}
