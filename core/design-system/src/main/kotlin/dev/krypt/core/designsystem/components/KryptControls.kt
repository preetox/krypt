package dev.krypt.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptColors
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptSpacing
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.core.designsystem.theme.tabularNums
import kotlin.math.roundToInt

private val HairlineWidth = 0.75.dp
private val DividerColor = Color(0xFF1F1F26)
private val TrackOffColor = Color(0xFF141419)
private val TrackOnColor = Color(0xFF1E1E26)
private val TrackOffBorder = Color(0xFF292931)
private val RecessedTrackColor = Color(0xFF0B0B0F)
private val RecessedTrackBorder = Color(0xFF23232B)
private val SegmentActiveColor = Color(0xFF1E1E25)
private val PillInactiveBg = Color(0xFF101014)
private val PillInactiveBorder = Color(0xFF26262E)
private val RadioInactiveRing = Color(0xFF32323C)
private val DialogSurfaceColor = Color(0xFF111116)
private val DialogBorderColor = Color(0xFF2E2E38)

/**
 * Uppercase micro-tracked section label with an optional descriptor line and
 * delicate hairline rule below.
 */
@Composable
fun KryptSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = KryptSpacing.lg, bottom = KryptSpacing.xs),
    ) {
        Text(
            text = title.uppercase(),
            style = KryptTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
            ),
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = KryptTheme.typography.bodySmall,
                color = colors.secondaryText.copy(alpha = 0.78f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(KryptSpacing.sm))
        KryptDivider()
    }
}

/**
 * Ultra-subtle 0.75dp hairline divider for inside grouped setting sections.
 */
@Composable
fun KryptDivider(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HairlineWidth)
            .background(DividerColor),
    )
}

/**
 * Custom metallic capsule switch with a restrained iridescent border and rim glow
 * when checked. Enforces a 48dp minimum accessible touch target.
 */
@Composable
fun KryptToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .sizeIn(
                minWidth = KryptSpacing.MinTouchTarget,
                minHeight = KryptSpacing.MinTouchTarget,
            )
            .clip(KryptShapes.pill)
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        KryptToggleVisual(
            checked = checked,
            enabled = enabled,
        )
    }
}

/**
 * Pure visual rendering of [KryptToggle] so [KryptToggleRow] can expose a single
 * unified `Role.Switch` accessibility node without nested interactive targets.
 */
@Composable
private fun KryptToggleVisual(
    checked: Boolean,
    enabled: Boolean,
) {
    val reducedMotion = KryptTheme.reducedMotion
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "kryptToggleProgress",
    )

    val trackColor by animateColorAsState(
        targetValue = if (checked) TrackOnColor else TrackOffColor,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 160),
        label = "kryptToggleTrack",
    )

    val contentAlpha = if (enabled) 1f else 0.42f

    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 26.dp)
            .alpha(contentAlpha)
            .drawWithCache {
                val corner = size.height / 2f
                val cornerRadius = CornerRadius(corner, corner)
                val borderWidth = HairlineWidth.toPx()
                val inset = borderWidth / 2f
                val borderSize = Size(size.width - borderWidth, size.height - borderWidth)
                val borderTopLeft = Offset(inset, inset)
                val borderStroke = Stroke(width = borderWidth)

                val prismaticTrackBrush = Brush.horizontalGradient(
                    colors = listOf(
                        KryptColors.HoloCyan.copy(alpha = 0.52f),
                        Color(0xFF9EA5B8).copy(alpha = 0.55f),
                        KryptColors.HoloGold.copy(alpha = 0.48f),
                        KryptColors.HoloSpecular.copy(alpha = 0.62f),
                    ),
                )
                val innerSheenBrush = Brush.verticalGradient(
                    colors = listOf(Color(0x16FFFFFF), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.52f,
                )

                val thumbDiameter = 20.dp.toPx()
                val thumbRadius = thumbDiameter / 2f
                val thumbPad = (size.height - thumbDiameter) / 2f
                val minThumbX = thumbPad + thumbRadius
                val maxThumbX = size.width - thumbPad - thumbRadius

                val thumbOffBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF6B6B76), Color(0xFF3E3E47)),
                )
                val thumbOnBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFCFCFD9)),
                )
                val thumbRimBrush = Brush.sweepGradient(
                    colors = listOf(
                        KryptColors.HoloSpecular.copy(alpha = 0.92f),
                        KryptColors.HoloCyan.copy(alpha = 0.65f),
                        Color(0xFFD4D4DC),
                        KryptColors.HoloGold.copy(alpha = 0.55f),
                        KryptColors.HoloSpecular.copy(alpha = 0.92f),
                    ),
                )
                val rimStroke = Stroke(width = 1.dp.toPx())
                val glowStroke = Stroke(width = 2.4.dp.toPx())

                onDrawBehind {
                    val p = progress.coerceIn(0f, 1f)
                    // Recessed capsule track
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = cornerRadius,
                    )
                    // Tiny crisp inner upper sheen when active
                    if (p > 0.01f) {
                        drawRoundRect(
                            brush = innerSheenBrush,
                            cornerRadius = cornerRadius,
                            alpha = p,
                        )
                    }
                    // Off hairline border
                    drawRoundRect(
                        color = TrackOffBorder,
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = cornerRadius,
                        alpha = 1f - p * 0.7f,
                        style = borderStroke,
                    )
                    // Active subtle prismatic hairline border
                    if (p > 0.01f) {
                        drawRoundRect(
                            brush = prismaticTrackBrush,
                            topLeft = borderTopLeft,
                            size = borderSize,
                            cornerRadius = cornerRadius,
                            alpha = p,
                            style = borderStroke,
                        )
                    }

                    // Sliding metallic thumb
                    val thumbCenter = Offset(
                        x = minThumbX + (maxThumbX - minThumbX) * p,
                        y = size.height / 2f,
                    )
                    // Soft drop shadow
                    drawCircle(
                        color = Color(0x66000000),
                        radius = thumbRadius,
                        center = Offset(thumbCenter.x, thumbCenter.y + 1.dp.toPx()),
                    )
                    // Subtle rim glow when active
                    if (p > 0.01f) {
                        drawCircle(
                            brush = thumbRimBrush,
                            radius = thumbRadius + 0.5.dp.toPx(),
                            center = thumbCenter,
                            alpha = p * 0.28f,
                            style = glowStroke,
                        )
                    }
                    // Thumb body
                    drawCircle(
                        brush = thumbOffBrush,
                        radius = thumbRadius,
                        center = thumbCenter,
                    )
                    if (p > 0.01f) {
                        drawCircle(
                            brush = thumbOnBrush,
                            radius = thumbRadius,
                            center = thumbCenter,
                            alpha = p,
                        )
                        // Sharp thin silver/iridescent rim on active thumb
                        drawCircle(
                            brush = thumbRimBrush,
                            radius = thumbRadius - 0.5.dp.toPx(),
                            center = thumbCenter,
                            alpha = p * 0.9f,
                            style = rimStroke,
                        )
                    } else {
                        drawCircle(
                            color = Color(0x28FFFFFF),
                            radius = thumbRadius - 0.5.dp.toPx(),
                            center = thumbCenter,
                            style = Stroke(width = HairlineWidth.toPx()),
                        )
                    }
                }
            },
    )
}

/**
 * Full-row tappable setting row with optional leading icon, title, short description,
 * optional micro status badge, and trailing [KryptToggle].
 */
@Composable
fun KryptToggleRow(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    badge: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val contentAlpha = if (enabled) 1f else 0.45f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .background(if (isPressed && enabled) Color(0x0AFFFFFF) else Color.Transparent)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = KryptSpacing.xs, vertical = KryptSpacing.sm)
            .alpha(contentAlpha),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) colors.primaryText else colors.mutedText,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(KryptSpacing.md))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KryptSpacing.sm),
            ) {
                Text(
                    text = title,
                    style = KryptTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!badge.isNullOrBlank()) {
                    KryptMicroBadge(text = badge)
                }
            }
            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = KryptTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(KryptSpacing.md))
        KryptToggleVisual(
            checked = checked,
            enabled = enabled,
        )
    }
}

/**
 * Clean navigation setting row with optional leading icon, title, current value,
 * optional status badge pill, and trailing [KryptIcons.ChevronRight].
 */
@Composable
fun KryptNavigationRow(
    title: String,
    value: String? = null,
    description: String? = null,
    icon: ImageVector? = null,
    badge: String? = null,
    badgeColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .background(if (isPressed) Color(0x0AFFFFFF) else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = KryptSpacing.xs, vertical = KryptSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(KryptSpacing.md))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KryptSpacing.sm),
            ) {
                Text(
                    text = title,
                    style = KryptTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!badge.isNullOrBlank()) {
                    KryptMicroBadge(
                        text = badge,
                        accentColor = badgeColor,
                    )
                }
            }
            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = KryptTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(KryptSpacing.sm))
            Text(
                text = value,
                style = KryptTheme.typography.bodyMedium,
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(KryptSpacing.xs))
        Icon(
            imageVector = KryptIcons.ChevronRight,
            contentDescription = null,
            tint = colors.mutedText,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun KryptMicroBadge(
    text: String,
    accentColor: Color? = null,
) {
    val colors = KryptTheme.colors
    val tint = accentColor ?: colors.secondaryText
    val bg = accentColor?.copy(alpha = 0.12f) ?: Color(0xFF1A1A22)
    val borderColor = accentColor?.copy(alpha = 0.34f) ?: Color(0xFF2B2B35)

    Box(
        modifier = Modifier
            .clip(KryptShapes.pill)
            .background(bg, KryptShapes.pill)
            .border(BorderStroke(HairlineWidth, borderColor), KryptShapes.pill)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = KryptTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

/**
 * Recessed dark segmented control with a sliding elevated charcoal capsule
 * carrying a subtle hairline top sheen and thin iridescent bottom accent line.
 */
@Composable
fun <T> KryptSegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val colors = KryptTheme.colors
    val reducedMotion = KryptTheme.reducedMotion
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val trackShape = RoundedCornerShape(14.dp)
    val segmentShape = RoundedCornerShape(11.dp)
    val trackPadding = 3.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(trackShape)
            .background(RecessedTrackColor, trackShape)
            .border(BorderStroke(HairlineWidth, RecessedTrackBorder), trackShape)
            .padding(trackPadding),
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = if (reducedMotion) snap() else spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "segmentIndicatorOffset",
        )

        // Sliding elevated active capsule
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(segmentShape)
                .drawWithCache {
                    val corner = 11.dp.toPx()
                    val cornerRadius = CornerRadius(corner, corner)
                    val topSheenBrush = Brush.verticalGradient(
                        colors = listOf(Color(0x1CFFFFFF), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.48f,
                    )
                    val accentBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            KryptColors.HoloCyan.copy(alpha = 0.72f),
                            KryptColors.HoloSpecular.copy(alpha = 0.88f),
                            KryptColors.HoloGold.copy(alpha = 0.65f),
                            Color.Transparent,
                        ),
                    )
                    val borderStroke = Stroke(width = HairlineWidth.toPx())
                    val accentHeight = 1.5.dp.toPx()
                    val accentInset = corner * 0.7f

                    onDrawBehind {
                        drawRoundRect(
                            color = SegmentActiveColor,
                            cornerRadius = cornerRadius,
                        )
                        drawRoundRect(
                            brush = topSheenBrush,
                            cornerRadius = cornerRadius,
                        )
                        drawRoundRect(
                            color = Color(0x1FFFFFFF),
                            cornerRadius = cornerRadius,
                            style = borderStroke,
                        )
                        // Thin restrained iridescent bottom accent line
                        drawLine(
                            brush = accentBrush,
                            start = Offset(accentInset, size.height - accentHeight * 0.5f),
                            end = Offset(size.width - accentInset, size.height - accentHeight * 0.5f),
                            strokeWidth = accentHeight,
                            cap = StrokeCap.Round,
                        )
                    }
                },
        )

        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) colors.primaryText else colors.mutedText,
                    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 140),
                    label = "segmentTextColor",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(segmentShape)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(option) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label(option),
                        style = KryptTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Custom radio row with a circular optical ring indicator: quiet thin ring when
 * unselected, concentric dark core framed by a prismatic/silver ring when selected.
 */
@Composable
fun KryptRadioRow(
    title: String,
    description: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val reducedMotion = KryptTheme.reducedMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val selectionProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "radioSelectionProgress",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KryptSpacing.MinTouchTarget)
            .background(if (isPressed) Color(0x0AFFFFFF) else Color.Transparent)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = KryptSpacing.xs, vertical = KryptSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerStrokePx = 1.4.dp.toPx()
                    val outerRadius = size.minDimension / 2f - outerStrokePx / 2f
                    val prismBrush = Brush.sweepGradient(
                        colors = listOf(
                            KryptColors.HoloSpecular.copy(alpha = 0.92f),
                            KryptColors.HoloCyan.copy(alpha = 0.78f),
                            KryptColors.HoloBlue.copy(alpha = 0.62f),
                            KryptColors.HoloGold.copy(alpha = 0.68f),
                            KryptColors.HoloSpecular.copy(alpha = 0.92f),
                        ),
                        center = center,
                    )
                    val inactiveStroke = Stroke(width = 1.25.dp.toPx())
                    val activeStroke = Stroke(width = 1.65.dp.toPx())
                    val innerRingRadius = outerRadius * 0.56f

                    onDrawBehind {
                        val p = selectionProgress.coerceIn(0f, 1f)
                        // Base quiet outer ring
                        drawCircle(
                            color = RadioInactiveRing,
                            radius = outerRadius,
                            center = center,
                            alpha = 1f - p * 0.5f,
                            style = inactiveStroke,
                        )
                        if (p > 0.01f) {
                            // Prismatic / silver outer ring
                            drawCircle(
                                brush = prismBrush,
                                radius = outerRadius,
                                center = center,
                                alpha = p,
                                style = activeStroke,
                            )
                            // Concentric dark core with crisp silver edge
                            drawCircle(
                                color = Color(0xFF0B0B0F),
                                radius = innerRingRadius * (0.4f + 0.6f * p),
                                center = center,
                                alpha = p,
                            )
                            drawCircle(
                                color = Color(0xFFDCDCE6),
                                radius = innerRingRadius * (0.4f + 0.6f * p),
                                center = center,
                                alpha = p * 0.85f,
                                style = Stroke(width = HairlineWidth.toPx()),
                            )
                        }
                    }
                },
        )
        Spacer(modifier = Modifier.width(KryptSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = KryptTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) colors.primaryText else colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = KryptTheme.typography.bodySmall,
                    color = colors.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Clean horizontal wrapping selector row of compact dark pills. The active pill
 * receives a restrained thin iridescent border (`HoloBorderStops`) and crisp primary text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> KryptHoloSelector(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val reducedMotion = KryptTheme.reducedMotion
    val activeBorderBrush = remember {
        Brush.sweepGradient(colors = KryptColors.HoloBorderStops)
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KryptSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(KryptSpacing.sm),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()

            val scale by animateFloatAsState(
                targetValue = if (isPressed) 0.96f else 1f,
                animationSpec = if (reducedMotion) snap() else spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "holoSelectorScale",
            )
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) Color(0xFF191920) else PillInactiveBg,
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 140),
                label = "holoSelectorBg",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) colors.primaryText else colors.secondaryText,
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 140),
                label = "holoSelectorText",
            )

            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(KryptShapes.pill)
                    .background(bgColor, KryptShapes.pill)
                    .border(
                        border = if (isSelected) {
                            BorderStroke(1.dp, activeBorderBrush)
                        } else {
                            BorderStroke(HairlineWidth, PillInactiveBorder)
                        },
                        shape = KryptShapes.pill,
                    )
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(option) },
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(option),
                    style = KryptTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Custom Compose Canvas/pointer-input slider featuring a 3dp dark groove, restrained
 * iridescent-silver active fill, and an 18dp dark metallic thumb with a hairline silver rim.
 */
@Composable
fun KryptSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    label: String? = null,
    valueLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = KryptTheme.colors
    val rangeSpan = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val clampedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clampedValue - valueRange.start) / rangeSpan).coerceIn(0f, 1f)

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    fun snapValue(rawFraction: Float): Float {
        val f = rawFraction.coerceIn(0f, 1f)
        val stepped = if (steps > 0) {
            val intervals = steps + 1
            (f * intervals).roundToInt().toFloat() / intervals.toFloat()
        } else {
            f
        }
        return (valueRange.start + stepped * rangeSpan)
            .coerceIn(valueRange.start, valueRange.endInclusive)
    }

    val activeFillBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF8892A6),
                KryptColors.HoloCyan.copy(alpha = 0.78f),
                Color(0xFFF0F0F5),
            ),
        )
    }
    val thumbBodyBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF34343F), Color(0xFF14141A)),
        )
    }
    val thumbRimBrush = remember {
        Brush.sweepGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                KryptColors.HoloCyan.copy(alpha = 0.65f),
                Color(0xFF9EA0AC),
                KryptColors.HoloGold.copy(alpha = 0.55f),
                Color(0xFFFFFFFF),
            ),
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank() || !valueLabel.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!label.isNullOrBlank()) {
                    Text(
                        text = label,
                        style = KryptTheme.typography.titleSmall,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (!valueLabel.isNullOrBlank()) {
                    Text(
                        text = valueLabel,
                        style = KryptTheme.typography.bodyMedium.tabularNums(),
                        color = colors.secondaryText,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.height(KryptSpacing.xs))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(KryptSpacing.MinTouchTarget)
                .semantics {
                    if (!label.isNullOrBlank()) {
                        contentDescription = label
                    }
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = clampedValue,
                        range = valueRange,
                        steps = steps,
                    )
                    setProgress { target ->
                        val next = target.coerceIn(valueRange.start, valueRange.endInclusive)
                        currentOnValueChange(next)
                        true
                    }
                }
                .onSizeChanged { size -> trackWidthPx = size.width.toFloat() }
                .pointerInput(valueRange, steps) {
                    detectTapGestures { offset ->
                        val thumbRadiusPx = 9.dp.toPx()
                        val usable = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
                        val f = (offset.x - thumbRadiusPx) / usable
                        currentOnValueChange(snapValue(f))
                    }
                }
                .pointerInput(valueRange, steps) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val thumbRadiusPx = 9.dp.toPx()
                        val usable = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
                        val f = (change.position.x - thumbRadiusPx) / usable
                        currentOnValueChange(snapValue(f))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
            ) {
                val trackHeightPx = 3.dp.toPx()
                val thumbRadiusPx = 9.dp.toPx()
                val centerY = size.height / 2f
                val startX = thumbRadiusPx
                val endX = (size.width - thumbRadiusPx).coerceAtLeast(startX)
                val usableWidth = endX - startX
                val thumbX = startX + usableWidth * fraction

                // Inactive dark groove
                drawLine(
                    color = Color(0xFF1F1F28),
                    start = Offset(startX, centerY),
                    end = Offset(endX, centerY),
                    strokeWidth = trackHeightPx,
                    cap = StrokeCap.Round,
                )

                // Subtle discrete step ticks
                if (steps > 0) {
                    val intervals = steps + 1
                    for (i in 1 until intervals) {
                        val tickX = startX + usableWidth * (i.toFloat() / intervals)
                        drawCircle(
                            color = if (tickX <= thumbX) Color(0x88FFFFFF) else Color(0xFF333340),
                            radius = 1.5.dp.toPx(),
                            center = Offset(tickX, centerY),
                        )
                    }
                }

                // Active iridescent-silver fill
                if (fraction > 0.002f) {
                    drawLine(
                        brush = activeFillBrush,
                        start = Offset(startX, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = trackHeightPx,
                        cap = StrokeCap.Round,
                    )
                }

                val thumbCenter = Offset(thumbX, centerY)
                // Soft contact shadow
                drawCircle(
                    color = Color(0x88000000),
                    radius = thumbRadiusPx,
                    center = Offset(thumbX, centerY + 1.2.dp.toPx()),
                )
                // Dark metallic thumb body
                drawCircle(
                    brush = thumbBodyBrush,
                    radius = thumbRadiusPx,
                    center = thumbCenter,
                )
                // Hairline silver/iridescent rim
                drawCircle(
                    brush = thumbRimBrush,
                    radius = thumbRadiusPx - 0.5.dp.toPx(),
                    center = thumbCenter,
                    style = Stroke(width = 1.dp.toPx()),
                )
                // Tiny specular core dot
                drawCircle(
                    color = Color(0xFFEAEAF2),
                    radius = 2.dp.toPx(),
                    center = thumbCenter,
                    alpha = 0.85f,
                )
            }
        }
    }
}

/**
 * Clean dropdown setting row displaying the current selection and a chevron.
 * Tapping opens a custom KRYPT dark glass modal picker populated with [KryptRadioRow] items.
 */
@Composable
fun <T> KryptDropdownRow(
    title: String,
    description: String? = null,
    selected: T,
    options: List<T>,
    optionLabel: (T) -> String,
    optionDescription: ((T) -> String)? = null,
    onSelect: (T) -> Unit,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    KryptNavigationRow(
        title = title,
        value = optionLabel(selected),
        description = description,
        icon = icon,
        onClick = { expanded = true },
        modifier = modifier,
    )

    if (expanded) {
        KryptDialog(
            title = title,
            onDismiss = { expanded = false },
            confirmText = "Done",
            dismissText = "Cancel",
            onConfirm = { expanded = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEachIndexed { index, option ->
                    if (index > 0) {
                        KryptDivider()
                    }
                    KryptRadioRow(
                        title = optionLabel(option),
                        description = optionDescription?.invoke(option),
                        selected = option == selected,
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

/**
 * Pure dark layered glass modal dialog with hairline border, subtle top highlight,
 * custom [KryptActionButton] confirm action, and quiet dismiss button.
 */
@Composable
fun KryptDialog(
    title: String,
    onDismiss: () -> Unit,
    message: String? = null,
    confirmText: String = "Confirm",
    dismissText: String = "Cancel",
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = KryptTheme.colors
    val dialogShape = RoundedCornerShape(22.dp)
    val topHighlightBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0x14FFFFFF),
                0.24f to Color(0x04FFFFFF),
                1.0f to Color.Transparent,
            ),
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KryptSpacing.xl)
                .clip(dialogShape)
                .background(DialogSurfaceColor, dialogShape)
                .background(topHighlightBrush, dialogShape)
                .border(BorderStroke(HairlineWidth, DialogBorderColor), dialogShape)
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text(
                text = title,
                style = KryptTheme.typography.headlineMedium.copy(
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.primaryText,
            )
            if (!message.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(KryptSpacing.sm))
                Text(
                    text = message,
                    style = KryptTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            }
            if (content != null) {
                Spacer(modifier = Modifier.height(KryptSpacing.md))
                content()
            }
            Spacer(modifier = Modifier.height(KryptSpacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KryptQuietTextButton(
                    text = dismissText,
                    onClick = onDismiss,
                )
                Spacer(modifier = Modifier.width(KryptSpacing.sm))
                if (destructive) {
                    KryptDestructiveButton(
                        text = confirmText,
                        onClick = onConfirm,
                    )
                } else {
                    KryptActionButton(
                        text = confirmText,
                        onClick = onConfirm,
                        primary = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun KryptQuietTextButton(
    text: String,
    onClick: () -> Unit,
) {
    val colors = KryptTheme.colors
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = KryptSpacing.MinTouchTarget)
            .clip(KryptShapes.pill)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = KryptSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = KryptTheme.typography.labelLarge,
            color = colors.secondaryText,
            maxLines = 1,
        )
    }
}

@Composable
private fun KryptDestructiveButton(
    text: String,
    onClick: () -> Unit,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = KryptTheme.reducedMotion
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "destructiveButtonScale",
    )

    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = KryptSpacing.MinTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(KryptShapes.pill)
            .background(colors.danger.copy(alpha = 0.14f), KryptShapes.pill)
            .border(BorderStroke(0.9.dp, colors.danger.copy(alpha = 0.55f)), KryptShapes.pill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = KryptSpacing.lg, vertical = KryptSpacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = KryptTheme.typography.labelLarge,
            color = colors.danger,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
