package dev.krypt.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.browser.engine.ClearDataType
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptTheme

@Composable
internal fun OverlayTopBar(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(KryptShapes.pill)
                .background(colors.primarySurface)
                .border(0.75.dp, colors.subtleBorder, KryptShapes.pill)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = KryptIcons.Back,
                contentDescription = "Back",
                tint = colors.primaryText,
                modifier = Modifier.size(18.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.primaryText,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.mutedText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
internal fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        color = KryptTheme.colors.mutedText,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = KryptTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(KryptShapes.card)
            .background(colors.primarySurface)
            .border(0.75.dp, colors.subtleBorder, KryptShapes.card)
            .padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
internal fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.primaryText,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.background,
                checkedTrackColor = colors.holoCyan,
                uncheckedThumbColor = colors.secondaryText,
                uncheckedTrackColor = colors.secondarySurface,
                uncheckedBorderColor = colors.subtleBorder,
            ),
        )
    }
}

@Composable
internal fun StatusPill(
    label: String,
    tint: Color = KryptTheme.colors.holoCyan,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.30f)),
    ) {
        Text(
            text = label,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChipSelector(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                modifier = Modifier.clickable { onSelect(option) },
                color = if (isSelected) colors.holoCyan.copy(alpha = 0.16f) else colors.secondarySurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = 0.75.dp,
                    color = if (isSelected) colors.holoCyan else colors.subtleBorder,
                ),
            ) {
                Text(
                    text = labelOf(option),
                    color = if (isSelected) colors.holoCyan else colors.secondaryText,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
internal fun DisclosureBanner(
    text: String,
    tint: Color = KryptTheme.colors.secondaryText,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.secondarySurface)
            .border(0.75.dp, colors.subtleBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = KryptIcons.Info,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp),
        )
        Text(
            text = text,
            color = colors.secondaryText,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
    }
}

@Composable
internal fun ClearBrowsingDataDialog(
    onConfirm: (Set<ClearDataType>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KryptTheme.colors
    val entries = remember {
        listOf(
            ClearDataType.CACHE to ("Cache" to "Temporary images and page resources"),
            ClearDataType.COOKIES to ("Cookies" to "Signs you out of most websites"),
            ClearDataType.SITE_STORAGE to ("Site storage" to "Local storage, IndexedDB, and service workers"),
            ClearDataType.HISTORY to ("History" to "Saved browsing history entries"),
            ClearDataType.PERMISSIONS to ("Permissions" to "Granted camera, mic, location, and notification choices"),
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.primarySurface,
        titleContentColor = colors.primaryText,
        textContentColor = colors.secondaryText,
        title = {
            Text(
                text = "Clear browsing data",
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Select what to remove from this device. This cannot be undone.",
                    color = colors.secondaryText,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                entries.forEach { (type, copy) ->
                    val (label, detail) = copy
                    val isChecked = type in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selected = if (isChecked) selected - type else selected + type
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + type else selected - type
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.holoCyan,
                                checkmarkColor = colors.background,
                                uncheckedColor = colors.mutedText,
                            ),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                color = colors.primaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = detail,
                                color = colors.mutedText,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.secondaryText)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.danger,
                    contentColor = Color.White,
                    disabledContainerColor = colors.secondarySurface,
                    disabledContentColor = colors.mutedText,
                ),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("Clear selected", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
