package dev.krypt.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.krypt.core.designsystem.icons.KryptIcons
import dev.krypt.core.designsystem.theme.KryptColors
import dev.krypt.core.designsystem.theme.KryptShapes
import dev.krypt.core.designsystem.theme.KryptSpacing
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.core.designsystem.theme.tabularNums
import kotlin.math.min

/**
 * Optical prismatic circular ring rendered with cached shaders and strokes.
 * Draws a subtle outer chromatic dispersion bleed, recessed obsidian channel,
 * asymmetric sweep spectrum, counter-glint, and sharp top-left / bottom-left
 * specular rim arcs.
 */
@Composable
fun KryptHoloRing(
    modifier: Modifier = Modifier,
    ringWidth: Dp = 2.dp,
    intensity: Float = 1f,
    rotationDegrees: Float = 0f,
    content: (@Composable BoxScope.() -> Unit)? = null,
) {
    val clampedIntensity = intensity.coerceIn(0f, 1.5f)
    Box(
        modifier = modifier.drawWithCache {
            val minDim = min(size.width, size.height)
            val strokePx = ringWidth.toPx().coerceAtLeast(1f)
            val radius = (minDim - strokePx * 1.4f) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            val sweepBrush = Brush.sweepGradient(
                colorStops = KryptColors.HoloRingHighlightStops,
                center = center,
            )
            val glowSweepBrush = Brush.sweepGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.26f to Color.Transparent,
                    0.34f to KryptColors.HoloTangerine.copy(alpha = 0.24f),
                    0.41f to KryptColors.HoloGold.copy(alpha = 0.28f),
                    0.46f to KryptColors.HoloCyan.copy(alpha = 0.22f),
                    0.54f to Color.Transparent,
                    0.62f to KryptColors.HoloBlue.copy(alpha = 0.24f),
                    0.68f to KryptColors.HoloCyan.copy(alpha = 0.34f),
                    0.75f to KryptColors.HoloGold.copy(alpha = 0.22f),
                    0.82f to KryptColors.HoloMagenta.copy(alpha = 0.20f),
                    0.90f to Color.Transparent,
                    1.00f to Color.Transparent,
                ),
                center = center,
            )
            val chromeBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFF454552), Color(0xFF17171E), Color(0xFF2B2B34)),
                startY = center.y - radius,
                endY = center.y + radius,
            )
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            val glowStroke = Stroke(width = strokePx * 2.4f)
            val channelStroke = Stroke(width = strokePx * 1.65f)
            val chromeStroke = Stroke(width = strokePx)
            val primaryStroke = Stroke(width = strokePx * 0.92f)
            val innerGlintStroke = Stroke(width = (strokePx * 0.42f).coerceAtLeast(0.75f))
            val specularStroke = Stroke(width = (strokePx * 0.52f).coerceAtLeast(0.9f), cap = StrokeCap.Round)

            onDrawBehind {
                if (radius <= 1f) return@onDrawBehind
                val alphaScale = clampedIntensity.coerceIn(0f, 1.35f)
                // Soft outer dispersion bleed
                rotate(degrees = rotationDegrees, pivot = center) {
                    drawCircle(
                        brush = glowSweepBrush,
                        radius = radius + strokePx * 0.25f,
                        center = center,
                        alpha = (0.75f * alphaScale).coerceIn(0f, 1f),
                        style = glowStroke,
                    )
                }
                // Dark obsidian recessed channel
                drawCircle(
                    color = Color(0xFF07070A),
                    radius = radius,
                    center = center,
                    style = channelStroke,
                )
                // Dark chrome base ring
                drawCircle(
                    brush = chromeBrush,
                    radius = radius,
                    center = center,
                    style = chromeStroke,
                )
                // Primary asymmetric chromatic prism sweep
                rotate(degrees = rotationDegrees, pivot = center) {
                    drawCircle(
                        brush = sweepBrush,
                        radius = radius,
                        center = center,
                        alpha = (0.94f * alphaScale).coerceIn(0f, 1f),
                        style = primaryStroke,
                    )
                }
                // Counter-offset secondary inner dispersion glint
                rotate(degrees = -rotationDegrees * 0.4f + 12f, pivot = center) {
                    drawCircle(
                        brush = sweepBrush,
                        radius = (radius - strokePx * 0.34f).coerceAtLeast(1f),
                        center = center,
                        alpha = (0.34f * alphaScale).coerceIn(0f, 1f),
                        style = innerGlintStroke,
                    )
                }
                // Crisp top-left white specular rim arc
                drawArc(
                    color = Color.White,
                    startAngle = 208f,
                    sweepAngle = 52f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    alpha = (0.78f * alphaScale).coerceIn(0f, 1f),
                    style = specularStroke,
                )
                // Delicate bottom-left warm specular glint
                drawArc(
                    color = Color(0xFFFFF4DC),
                    startAngle = 118f,
                    sweepAngle = 36f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    alpha = (0.58f * alphaScale).coerceIn(0f, 1f),
                    style = specularStroke,
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        content?.invoke(this)
    }
}

/**
 * Signature KRYPT recessed dark dome button framed by an optical holographic prism ring.
 * Enforces a minimum 48dp accessible touch target regardless of visual dome diameter.
 */
@Composable
fun KryptHoloButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    enabled: Boolean = true,
    selected: Boolean = false,
    loading: Boolean = false,
    ringIntensity: Float = 1f,
    badgeText: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = KryptTheme.reducedMotion

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.93f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "holoButtonScale",
    )
    val dynamicIntensity by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.32f
            isPressed -> ringIntensity * 1.28f
            selected -> ringIntensity * 1.18f
            else -> ringIntensity
        },
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 120),
        label = "holoButtonIntensity",
    )
    val rotationDeg = if (loading && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "holoLoading")
        val angle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "holoLoadingAngle",
        )
        angle
    } else {
        0f
    }

    Box(
        modifier = modifier
            .sizeIn(
                minWidth = KryptSpacing.MinTouchTarget,
                minHeight = KryptSpacing.MinTouchTarget,
            )
            .clip(KryptShapes.pill)
            .semantics {
                this.contentDescription = contentDescription
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        KryptHoloEmblem(
            icon = icon,
            size = size,
            enabled = enabled,
            ringIntensity = dynamicIntensity,
            rotationDegrees = rotationDeg,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        )
        if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp)
                    .clip(KryptShapes.pill)
                    .background(KryptColors.ElevatedSurface, KryptShapes.pill)
                    .border(0.75.dp, KryptColors.SubtleBorder, KryptShapes.pill)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeText,
                    style = KryptTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                    ).tabularNums(),
                    color = KryptColors.PrimaryText,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Pure visual circular dome + chromatic prism ring + silver-white gradient icon.
 * Shared by [KryptHoloButton] and [KryptNavigationButton] so nested clickable controls
 * are avoided and accessibility focus stays unified.
 */
@Composable
internal fun KryptHoloEmblem(
    icon: ImageVector,
    size: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ringIntensity: Float = 1f,
    rotationDegrees: Float = 0f,
) {
    val colors = KryptTheme.colors
    val iconPainter = rememberVectorPainter(image = icon)
    val iconSize = size * 0.46f

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val outerRadius = min(this.size.width, this.size.height) / 2f
                val ringStrokePx = (outerRadius * 0.11f).coerceIn(1.5.dp.toPx(), 2.8.dp.toPx())
                val bezelThickness = outerRadius * 0.10f
                val ringRadius = outerRadius - bezelThickness - ringStrokePx * 0.35f
                val domeRadius = (ringRadius - ringStrokePx * 0.65f).coerceAtLeast(1f)

                val dropShadowBrush = Brush.radialGradient(
                    colors = listOf(Color(0xB8000000), Color.Transparent),
                    center = Offset(center.x, center.y + outerRadius * 0.12f),
                    radius = outerRadius * 1.04f,
                )
                val housingBrush = Brush.verticalGradient(
                    colors = listOf(colors.bezelOuter, colors.bezelInner),
                    startY = center.y - outerRadius,
                    endY = center.y + outerRadius,
                )
                val housingRimBrush = Brush.verticalGradient(
                    colors = listOf(Color(0x38FFFFFF), Color(0x0AFFFFFF), Color(0x20000000)),
                    startY = center.y - outerRadius,
                    endY = center.y + outerRadius,
                )
                val domeBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to colors.domeHighlight,
                        0.42f to colors.domeCenter,
                        0.86f to colors.domeEdge,
                        1.00f to Color(0xFF070709),
                    ),
                    center = Offset(center.x - domeRadius * 0.30f, center.y - domeRadius * 0.34f),
                    radius = domeRadius * 1.48f,
                )
                val domeCapSheen = Brush.verticalGradient(
                    colors = listOf(Color(0x26FFFFFF), Color.Transparent),
                    startY = center.y - domeRadius,
                    endY = center.y + domeRadius * 0.05f,
                )
                val domeRimBrush = Brush.verticalGradient(
                    colors = listOf(Color(0x28FFFFFF), Color(0x00000000), Color(0x88000000)),
                    startY = center.y - domeRadius,
                    endY = center.y + domeRadius,
                )
                val sweepBrush = Brush.sweepGradient(
                    colorStops = KryptColors.HoloRingHighlightStops,
                    center = center,
                )
                val glowSweepBrush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.26f to Color.Transparent,
                        0.34f to KryptColors.HoloTangerine.copy(alpha = 0.28f),
                        0.41f to KryptColors.HoloGold.copy(alpha = 0.30f),
                        0.46f to KryptColors.HoloCyan.copy(alpha = 0.26f),
                        0.55f to Color.Transparent,
                        0.61f to KryptColors.HoloBlue.copy(alpha = 0.26f),
                        0.68f to KryptColors.HoloCyan.copy(alpha = 0.38f),
                        0.75f to KryptColors.HoloGold.copy(alpha = 0.24f),
                        0.82f to KryptColors.HoloMagenta.copy(alpha = 0.22f),
                        0.90f to Color.Transparent,
                        1.00f to Color.Transparent,
                    ),
                    center = center,
                )
                val ringChromeBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF42424F), Color(0xFF15151B), Color(0xFF282832)),
                    startY = center.y - ringRadius,
                    endY = center.y + ringRadius,
                )
                val ringArcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                val ringArcSize = Size(ringRadius * 2f, ringRadius * 2f)

                val glowStroke = Stroke(width = ringStrokePx * 2.5f)
                val channelStroke = Stroke(width = ringStrokePx * 1.55f)
                val primaryRingStroke = Stroke(width = ringStrokePx * 0.92f)
                val innerGlintStroke = Stroke(width = (ringStrokePx * 0.38f).coerceAtLeast(0.7f))
                val specularStroke = Stroke(width = (ringStrokePx * 0.50f).coerceAtLeast(0.9f), cap = StrokeCap.Round)
                val hairlineStroke = Stroke(width = 0.85.dp.toPx())
                val domeEdgeStroke = Stroke(width = 1.dp.toPx())

                onDrawBehind {
                    val intensity = ringIntensity.coerceIn(0f, 1.35f)
                    // Ambient drop shadow
                    drawCircle(
                        brush = dropShadowBrush,
                        radius = outerRadius,
                        center = Offset(center.x, center.y + outerRadius * 0.08f),
                    )
                    // Outer dark obsidian housing
                    drawCircle(
                        brush = housingBrush,
                        radius = outerRadius,
                        center = center,
                    )
                    // Hairline outer housing rim
                    drawCircle(
                        brush = housingRimBrush,
                        radius = outerRadius - 0.5.dp.toPx(),
                        center = center,
                        style = hairlineStroke,
                    )
                    // Soft optical dispersion glow in bezel groove
                    rotate(degrees = rotationDegrees, pivot = center) {
                        drawCircle(
                            brush = glowSweepBrush,
                            radius = ringRadius,
                            center = center,
                            alpha = (0.85f * intensity).coerceIn(0f, 1f),
                            style = glowStroke,
                        )
                    }
                    // Dark recessed prism channel
                    drawCircle(
                        color = Color(0xFF060608),
                        radius = ringRadius,
                        center = center,
                        style = channelStroke,
                    )
                    // Dark metallic chrome base ring
                    drawCircle(
                        brush = ringChromeBrush,
                        radius = ringRadius,
                        center = center,
                        style = primaryRingStroke,
                    )
                    // Crisp prismatic sweep ring
                    rotate(degrees = rotationDegrees, pivot = center) {
                        drawCircle(
                            brush = sweepBrush,
                            radius = ringRadius,
                            center = center,
                            alpha = (0.96f * intensity).coerceIn(0f, 1f),
                            style = primaryRingStroke,
                        )
                    }
                    // Secondary counter-offset dispersion glint
                    rotate(degrees = -rotationDegrees * 0.4f + 14f, pivot = center) {
                        drawCircle(
                            brush = sweepBrush,
                            radius = (ringRadius - ringStrokePx * 0.32f).coerceAtLeast(1f),
                            center = center,
                            alpha = (0.36f * intensity).coerceIn(0f, 1f),
                            style = innerGlintStroke,
                        )
                    }
                    // Asymmetric bright white specular arcs
                    drawArc(
                        color = Color.White,
                        startAngle = 205f,
                        sweepAngle = 54f,
                        useCenter = false,
                        topLeft = ringArcTopLeft,
                        size = ringArcSize,
                        alpha = (0.82f * intensity).coerceIn(0f, 1f),
                        style = specularStroke,
                    )
                    drawArc(
                        color = Color(0xFFFFF4DC),
                        startAngle = 116f,
                        sweepAngle = 38f,
                        useCenter = false,
                        topLeft = ringArcTopLeft,
                        size = ringArcSize,
                        alpha = (0.62f * intensity).coerceIn(0f, 1f),
                        style = specularStroke,
                    )
                    // Inner glossy metallic dome
                    drawCircle(
                        brush = domeBrush,
                        radius = domeRadius,
                        center = center,
                    )
                    // Subtle upper-dome glass sheen
                    drawCircle(
                        brush = domeCapSheen,
                        radius = domeRadius * 0.94f,
                        center = Offset(center.x, center.y - domeRadius * 0.04f),
                    )
                    // Darker lower rim for depth
                    drawCircle(
                        brush = domeRimBrush,
                        radius = domeRadius - 0.5.dp.toPx(),
                        center = center,
                        style = domeEdgeStroke,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        KryptGradientIcon(
            painter = iconPainter,
            size = iconSize,
            enabled = enabled,
        )
    }
}

@Composable
private fun KryptGradientIcon(
    painter: Painter,
    size: Dp,
    enabled: Boolean,
) {
    val topColor = if (enabled) Color(0xFFFFFFFF) else Color(0xFF7D7D87)
    val midColor = if (enabled) Color(0xFFE6E6EC) else Color(0xFF64646E)
    val bottomColor = if (enabled) Color(0xFFB5B5C0) else Color(0xFF4F4F58)
    Box(modifier = Modifier.size(size)) {
        // Subtle dark drop shadow beneath glyph, kept separate from the offscreen SrcIn pass
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val shadowOffsetY = 1.2.dp.toPx()
                    val shadowAlpha = if (enabled) 0.55f else 0.25f
                    val shadowFilter = ColorFilter.tint(Color.Black)
                    onDrawBehind {
                        translate(top = shadowOffsetY) {
                            with(painter) {
                                draw(
                                    size = this@onDrawBehind.size,
                                    alpha = shadowAlpha,
                                    colorFilter = shadowFilter,
                                )
                            }
                        }
                    }
                },
        )
        // Foreground glyph masked with silver-white vertical gradient
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithCache {
                    val gradientBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to topColor,
                            0.55f to midColor,
                            1.0f to bottomColor,
                        ),
                        startY = 0f,
                        endY = this.size.height,
                    )
                    onDrawBehind {
                        drawMetallicVector(painter = painter, brush = gradientBrush)
                    }
                },
        )
    }
}

private fun DrawScope.drawMetallicVector(
    painter: Painter,
    brush: Brush,
) {
    with(painter) {
        draw(size = this@drawMetallicVector.size)
    }
    drawRect(
        brush = brush,
        blendMode = BlendMode.SrcIn,
    )
}

/**
 * Minimal secondary circular icon button with subtle obsidian hover/press fill.
 */
@Composable
fun KryptIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    enabled: Boolean = true,
    selected: Boolean = false,
    tint: Color = KryptTheme.colors.primaryText,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = KryptTheme.reducedMotion

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "iconButtonScale",
    )

    val containerColor = when {
        selected -> colors.elevatedSurface
        isPressed && enabled -> colors.secondarySurface
        else -> Color.Transparent
    }
    val resolvedTint = if (enabled) tint else colors.mutedText

    Box(
        modifier = modifier
            .sizeIn(
                minWidth = KryptSpacing.MinTouchTarget,
                minHeight = KryptSpacing.MinTouchTarget,
            )
            .clip(KryptShapes.pill)
            .semantics {
                this.contentDescription = contentDescription
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .background(containerColor, KryptShapes.pill)
                .then(
                    if (selected) {
                        Modifier.border(0.8.dp, colors.subtleBorder, KryptShapes.pill)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

/**
 * Dark frosted obsidian surface with a hairline metallic highlight border
 * and an optional restrained holographic prism rim.
 */
@Composable
fun KryptGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = KryptShapes.card,
    elevated: Boolean = false,
    holoBorder: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = KryptTheme.colors
    val baseColor = if (elevated) colors.elevatedSurface else colors.primarySurface
    val borderBrush = remember(holoBorder, colors) {
        if (holoBorder) {
            Brush.sweepGradient(colors = KryptColors.HoloBorderStops)
        } else {
            Brush.verticalGradient(
                colors = listOf(Color(0x2EFFFFFF), Color(0x10FFFFFF), Color(0x18FFFFFF)),
            )
        }
    }
    val sheenBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0x12FFFFFF),
                0.28f to Color(0x04FFFFFF),
                1.0f to Color.Transparent,
            ),
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseColor, shape)
            .background(sheenBrush, shape)
            .border(BorderStroke(0.9.dp, borderBrush), shape),
        content = content,
    )
}

/**
 * Signature pill housing directly inspired by the KRYPT reference control:
 * dark obsidian bezel wrapping a circular prismatic dome emblem on the left
 * and clean primary label text on the right.
 */
@Composable
fun KryptNavigationButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = KryptTheme.reducedMotion

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "navButtonScale",
    )
    val ringIntensity by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.35f
            isPressed -> 1.28f
            selected -> 1.16f
            else -> 1f
        },
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 120),
        label = "navButtonRing",
    )

    val bezelBrush = remember(selected, colors) {
        Brush.verticalGradient(
            colors = if (selected) {
                listOf(Color(0xFF23232C), Color(0xFF131318))
            } else {
                listOf(Color(0xFF1C1C23), Color(0xFF0E0E12))
            },
        )
    }
    val bezelBorder = remember(selected) {
        Brush.verticalGradient(
            colors = if (selected) {
                listOf(Color(0x42FFFFFF), Color(0x18FFFFFF), Color(0x28000000))
            } else {
                listOf(Color(0x28FFFFFF), Color(0x10FFFFFF), Color(0x22000000))
            },
        )
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = KryptSpacing.MinTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(KryptShapes.pill)
            .background(bezelBrush, KryptShapes.pill)
            .border(BorderStroke(0.9.dp, bezelBorder), KryptShapes.pill)
            .semantics {
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(start = 4.dp, end = 20.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        KryptHoloEmblem(
            icon = icon,
            size = 40.dp,
            enabled = enabled,
            ringIntensity = ringIntensity,
        )
        Spacer(modifier = Modifier.width(KryptSpacing.md))
        Text(
            text = label,
            style = KryptTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.1).sp,
            ),
            color = if (enabled) colors.primaryText else colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Compact accessible browser toolbar button with an optional crisp bordered
 * tab-count badge (e.g. "1", "12", "99+", or "∞").
 */
@Composable
fun KryptToolbarButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    badgeText: String? = null,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = KryptTheme.reducedMotion

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "toolbarButtonScale",
    )

    val tint = when {
        !enabled -> colors.mutedText.copy(alpha = 0.45f)
        selected -> colors.primaryText
        isPressed -> colors.primaryText
        else -> colors.secondaryText
    }
    val containerColor = when {
        selected -> colors.elevatedSurface
        isPressed && enabled -> colors.secondarySurface
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .sizeIn(
                minWidth = KryptSpacing.MinTouchTarget,
                minHeight = KryptSpacing.MinTouchTarget,
            )
            .clip(KryptShapes.pill)
            .semantics {
                this.contentDescription = contentDescription
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .background(containerColor, KryptShapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            if (badgeText != null) {
                val badgeShape = RoundedCornerShape(6.dp)
                Box(
                    modifier = Modifier
                        .size(21.dp)
                        .border(BorderStroke(1.6.dp, tint), badgeShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        style = KryptTheme.typography.labelSmall.tabularNums().copy(
                            fontSize = if (badgeText.length > 2) 8.sp else 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp,
                        ),
                        color = tint,
                        maxLines = 1,
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

/**
 * Clean pill action button with optional restrained holographic rim for primary actions.
 */
@Composable
fun KryptActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = KryptTheme.reducedMotion

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "actionButtonScale",
    )

    val backgroundBrush = remember(primary, colors) {
        if (primary) {
            Brush.verticalGradient(colors = listOf(colors.domeHighlight, colors.domeCenter, colors.domeEdge))
        } else {
            Brush.verticalGradient(colors = listOf(colors.secondarySurface, colors.primarySurface))
        }
    }
    val borderBrush = remember(primary, colors) {
        if (primary) {
            Brush.sweepGradient(colors = KryptColors.HoloBorderStops)
        } else {
            SolidColor(colors.subtleBorder)
        }
    }
    val contentAlpha = if (enabled) 1f else 0.45f
    val paddingValues = PaddingValues(horizontal = KryptSpacing.lg, vertical = KryptSpacing.sm)

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = KryptSpacing.MinTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(KryptShapes.pill)
            .background(backgroundBrush, KryptShapes.pill)
            .border(BorderStroke(if (primary) 1.dp else 0.9.dp, borderBrush), KryptShapes.pill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(paddingValues)
            .alpha(contentAlpha),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primaryText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(KryptSpacing.sm))
        }
        Text(
            text = text,
            style = KryptTheme.typography.labelLarge,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Clean dark glass omnibox/search field. Illuminates with a restrained optical
 * holographic rim when focused, handles single-line horizontal scroll safely,
 * and supports security/private status indicators and inline clear/trailing slots.
 */
@Composable
fun KryptSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search or enter address",
    isSecure: Boolean? = null,
    isPrivate: Boolean = false,
    leadingIcon: ImageVector? = null,
    onClear: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val colors = KryptTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val reducedMotion = KryptTheme.reducedMotion

    val focusProgress by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
        label = "searchFocusProgress",
    )

    val resolvedLeadingIcon = leadingIcon ?: when {
        isPrivate && value.isEmpty() -> KryptIcons.Private
        isSecure == true -> KryptIcons.Lock
        isSecure == false -> KryptIcons.Warning
        else -> KryptIcons.Search
    }
    val resolvedLeadingTint = when {
        leadingIcon != null -> if (isPrivate) colors.privateAccent else colors.secondaryText
        isPrivate && value.isEmpty() -> colors.privateAccent
        isSecure == true -> colors.secure
        isSecure == false -> colors.warning
        isFocused -> colors.primaryText
        else -> colors.mutedText
    }

    val fieldModifier = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = KryptSpacing.MinTouchTarget)
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .onFocusChanged { state -> onFocusChanged?.invoke(state.isFocused) }

    val baseBorderColor = if (isPrivate) {
        colors.privateAccent.copy(alpha = 0.35f)
    } else {
        colors.subtleBorder
    }

    Row(
        modifier = fieldModifier
            .clip(KryptShapes.field)
            .drawWithCache {
                val corner = size.height / 2f
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        if (isFocused) colors.elevatedSurface else colors.secondarySurface,
                        colors.primarySurface,
                    ),
                )
                val holoBorderBrush = Brush.horizontalGradient(
                    colors = if (isPrivate) {
                        listOf(
                            colors.privateAccent.copy(alpha = 0.85f),
                            KryptColors.HoloCyan.copy(alpha = 0.72f),
                            KryptColors.HoloMagenta.copy(alpha = 0.72f),
                            colors.privateAccent.copy(alpha = 0.85f),
                        )
                    } else {
                        KryptColors.HoloBorderStops
                    },
                )
                val subtleRim = Stroke(width = 0.9.dp.toPx())
                val focusRim = Stroke(width = 1.25.dp.toPx())
                val inset = 0.65.dp.toPx()
                val arcRectTopLeft = Offset(inset, inset)
                val arcRectSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val cornerRadius = CornerRadius(corner, corner)

                onDrawBehind {
                    drawRoundRect(
                        brush = bgBrush,
                        cornerRadius = cornerRadius,
                    )
                    drawRoundRect(
                        color = baseBorderColor,
                        topLeft = arcRectTopLeft,
                        size = arcRectSize,
                        cornerRadius = cornerRadius,
                        style = subtleRim,
                    )
                    if (focusProgress > 0.01f) {
                        drawRoundRect(
                            brush = holoBorderBrush,
                            topLeft = arcRectTopLeft,
                            size = arcRectSize,
                            cornerRadius = cornerRadius,
                            alpha = focusProgress * 0.88f,
                            style = focusRim,
                        )
                    }
                }
            }
            .padding(start = KryptSpacing.md, end = KryptSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = resolvedLeadingIcon,
            contentDescription = null,
            tint = resolvedLeadingTint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(KryptSpacing.sm))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = KryptSpacing.sm),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = KryptTheme.typography.bodyLarge,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        if (value.isEmpty()) {
                            contentDescription = placeholder
                        }
                    },
                singleLine = true,
                textStyle = KryptTheme.typography.bodyLarge.copy(color = colors.primaryText),
                cursorBrush = SolidColor(if (isPrivate) colors.privateAccent else KryptColors.HoloCyan),
                interactionSource = interactionSource,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(
                    onGo = { onSubmit() },
                    onSearch = { onSubmit() },
                    onDone = { onSubmit() },
                ),
            )
        }
        if (onClear != null && value.isNotEmpty()) {
            KryptIconButton(
                onClick = onClear,
                icon = KryptIcons.Close,
                contentDescription = "Clear search",
                size = 30.dp,
                tint = colors.secondaryText,
            )
        }
        if (trailingContent != null) {
            trailingContent()
        } else if (onClear == null || value.isEmpty()) {
            Spacer(modifier = Modifier.width(KryptSpacing.sm))
        }
    }
}
