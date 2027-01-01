package dev.krypt.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.browser.engine.ClearDataType
import dev.krypt.core.designsystem.components.KryptDialog
import dev.krypt.core.designsystem.components.KryptDivider
import dev.krypt.core.designsystem.components.KryptIconButton
import dev.krypt.core.designsystem.components.KryptToggleRow
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptTheme

internal val KryptGroupSurface = Color(0xFF0C0C10)
internal val KryptGroupBorder = Color(0xFF1D1D24)
internal val KryptHairline = Color(0xFF1F1F26)
internal val KryptPureBlack = Color(0xFF050507)

/**
 * Minimal architectural overlay header with crisp title/subtitle, optional trailing
 * slot, and a close [KryptIconButton].
 */
@Composable
internal fun KryptOverlayHeader(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = KryptTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = KryptTheme.typography.headlineMedium.copy(
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = KryptTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            letterSpacing = 0.1.sp,
                        ),
                        color = colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (trailing != null) {
                trailing()
            }

            KryptIconButton(
                onClick = onDismiss,
                icon = KryptIcons.Close,
                contentDescription = "Close $title",
                size = 38.dp,
                tint = colors.secondaryText,
            )
        }
        KryptDivider()
    }
}

/**
 * Ultra-clean subtle container used sparingly to group related rows separated by
 * hairline [KryptDivider] rules.
 */
@Composable
internal fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KryptGroupSurface, shape)
            .border(BorderStroke(0.75.dp, KryptGroupBorder), shape)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        content = content,
    )
}

/**
 * Quiet inline informational note with a muted info glyph.
 */
@Composable
internal fun DisclosureNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = KryptIcons.Info,
            contentDescription = null,
            tint = colors.mutedText,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(14.dp),
        )
        Text(
            text = text,
            style = KryptTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                lineHeight = 17.sp,
            ),
            color = colors.mutedText,
        )
    }
}

/**
 * Custom KRYPT modal dialog for clearing selected browsing data categories.
 */
@Composable
internal fun ClearBrowsingDataDialog(
    onDismiss: () -> Unit,
    onConfirm: (Set<ClearDataType>) -> Unit,
) {
    val colors = KryptTheme.colors
    val entries = remember {
        listOf(
            ClearDataType.CACHE to ("Cache" to "Temporary images and page resources"),
            ClearDataType.COOKIES to ("Cookies" to "Signs you out of most websites"),
            ClearDataType.SITE_STORAGE to ("Site storage" to "Local storage, IndexedDB, and service workers"),
            ClearDataType.HISTORY to ("History" to "Saved browsing history entries"),
            ClearDataType.PERMISSIONS to ("Permissions" to "Camera, mic, location, and notification choices"),
        )
    }
    var selected by remember {
        mutableStateOf(
            setOf(
                ClearDataType.CACHE,
                ClearDataType.COOKIES,
                ClearDataType.SITE_STORAGE,
                ClearDataType.HISTORY,
            ),
        )
    }

    KryptDialog(
        title = "Clear browsing data",
        message = "Choose what to remove from this device. This cannot be undone.",
        confirmText = if (selected.isEmpty()) "Select items" else "Clear selected",
        dismissText = "Cancel",
        destructive = selected.isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = {
            if (selected.isNotEmpty()) {
                onConfirm(selected)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            entries.forEachIndexed { index, (type, copy) ->
                val (label, detail) = copy
                val isChecked = type in selected
                if (index > 0) {
                    KryptDivider()
                }
                KryptToggleRow(
                    title = label,
                    description = detail,
                    checked = isChecked,
                    onCheckedChange = { checked ->
                        selected = if (checked) selected + type else selected - type
                    },
                )
            }
            if (selected.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enable at least one category to clear.",
                    style = KryptTheme.typography.bodySmall,
                    color = colors.warning,
                )
            }
        }
    }
}
