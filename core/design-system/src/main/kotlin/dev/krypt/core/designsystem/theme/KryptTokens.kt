package dev.krypt.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class KryptPalette(
    val background: Color,
    val primarySurface: Color,
    val secondarySurface: Color,
    val elevatedSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val subtleBorder: Color,
    val glassHighlight: Color,
    val glassShadow: Color,
    val domeCenter: Color,
    val domeHighlight: Color,
    val domeEdge: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val secure: Color,
    val warning: Color,
    val danger: Color,
    val privateAccent: Color,
    val holoCyan: Color,
    val holoBlue: Color,
    val holoGold: Color,
    val holoTangerine: Color,
    val holoSpecular: Color,
    val holoMagenta: Color,
    val isAmoled: Boolean,
)

object KryptColors {
    val Background = Color(0xFF050507)
    val PrimarySurface = Color(0xFF101014)
    val SecondarySurface = Color(0xFF17171D)
    val ElevatedSurface = Color(0xFF202027)

    val PrimaryText = Color(0xFFF5F5F7)
    val SecondaryText = Color(0xFFA1A1AA)
    val MutedText = Color(0xFF71717A)

    val SubtleBorder = Color(0xFF292931)
    val GlassHighlight = Color(0x1FFFFFFF)
    val GlassShadow = Color(0x99000000)

    val DomeCenter = Color(0xFF23232A)
    val DomeHighlight = Color(0xFF3E3E47)
    val DomeEdge = Color(0xFF0D0D11)

    val BezelOuter = Color(0xFF1B1B21)
    val BezelInner = Color(0xFF0B0B0F)

    val Secure = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val PrivateAccent = Color(0xFFA78BFA)

    // Chromatic prism dispersion anchors
    val HoloGap = Color(0xFF15151B)
    val HoloCyan = Color(0xFF38E8FF)
    val HoloBlue = Color(0xFF4F6BFF)
    val HoloGold = Color(0xFFFFD36E)
    val HoloTangerine = Color(0xFFFF7A3D)
    val HoloSpecular = Color(0xFFFFFFFF)
    val HoloMagenta = Color(0xFFE066FF)

    /**
     * Ordered spectral palette for optical chromatic accents and glows.
     */
    val HoloSpectrumColors: List<Color> = listOf(
        HoloCyan,
        HoloBlue,
        HoloMagenta,
        HoloTangerine,
        HoloGold,
        HoloSpecular,
        HoloCyan,
    )

    /**
     * Asymmetric sweep stops calibrated for Compose's clockwise gradient angles:
     * 0.00 = 3 o'clock, 0.25 = 6 o'clock, 0.50 = 9 o'clock, 0.75 = 12 o'clock.
     * Clusters bright optical dispersion around top/top-left and bottom-left
     * separated by deep obsidian gaps for authentic glass refraction.
     */
    val HoloRingHighlightStops: Array<Pair<Float, Color>> = arrayOf(
        0.00f to HoloGap,
        0.16f to Color(0xFF1B1B24),
        0.24f to Color(0xFF2E2238),
        0.30f to HoloMagenta,
        0.35f to HoloTangerine,
        0.40f to HoloGold,
        0.43f to HoloSpecular,
        0.46f to HoloCyan,
        0.50f to Color(0xFF192230),
        0.55f to HoloGap,
        0.60f to HoloBlue,
        0.65f to HoloCyan,
        0.70f to HoloSpecular,
        0.74f to HoloGold,
        0.78f to HoloTangerine,
        0.82f to HoloMagenta,
        0.87f to HoloBlue,
        0.92f to Color(0xFF181A24),
        1.00f to HoloGap,
    )

    /**
     * Restrained spectrum stops for elongated pill borders and focused inputs.
     */
    val HoloBorderStops: List<Color> = listOf(
        HoloCyan.copy(alpha = 0.78f),
        HoloBlue.copy(alpha = 0.65f),
        HoloGap.copy(alpha = 0.35f),
        HoloMagenta.copy(alpha = 0.58f),
        HoloTangerine.copy(alpha = 0.68f),
        HoloGold.copy(alpha = 0.75f),
        HoloSpecular.copy(alpha = 0.85f),
        HoloCyan.copy(alpha = 0.78f),
    )

    val DarkAmoled = KryptPalette(
        background = Background,
        primarySurface = PrimarySurface,
        secondarySurface = SecondarySurface,
        elevatedSurface = ElevatedSurface,
        primaryText = PrimaryText,
        secondaryText = SecondaryText,
        mutedText = MutedText,
        subtleBorder = SubtleBorder,
        glassHighlight = GlassHighlight,
        glassShadow = GlassShadow,
        domeCenter = DomeCenter,
        domeHighlight = DomeHighlight,
        domeEdge = DomeEdge,
        bezelOuter = BezelOuter,
        bezelInner = BezelInner,
        secure = Secure,
        warning = Warning,
        danger = Danger,
        privateAccent = PrivateAccent,
        holoCyan = HoloCyan,
        holoBlue = HoloBlue,
        holoGold = HoloGold,
        holoTangerine = HoloTangerine,
        holoSpecular = HoloSpecular,
        holoMagenta = HoloMagenta,
        isAmoled = true,
    )

    val DarkCharcoal = DarkAmoled.copy(
        background = Color(0xFF0C0C10),
        primarySurface = Color(0xFF141419),
        secondarySurface = Color(0xFF1B1B22),
        elevatedSurface = Color(0xFF25252E),
        isAmoled = false,
    )
}

object KryptSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val MinTouchTarget = 48.dp
}

/**
 * Shared geometric & ergonomic constants derived from a 4dp grid,
 * concentric corner math (`R_inner = max(0, R_outer - padding)`),
 * Fitts's Law hit spacing, and optical icon-to-dome ratios (~0.45).
 */
object KryptMath {
    const val GoldenRatio = 1.618f
    const val IconToDomeRatio = 0.45f

    // Dock pill geometry: outer H=60dp (R=30dp), padding=8dp -> inner dome D=44dp (R=22dp).
    val DockOuterHeight = 60.dp
    val DockPadding = 8.dp
    val DockButtonSize = 44.dp
    val DockGap = 8.dp

    // Ring hierarchy: active control leads at 1.0; sibling controls share the same optical family.
    const val DockActiveRingIntensity = 1.0f
    const val DockSiblingRingIntensity = 0.56f
    const val DockPrivateActiveIntensity = 0.92f

    // Responsive tablet caps so shortcut tiles stay balanced on wide screens.
    val HomeContentMaxWidth = 560.dp
    val ShortcutMaxTileSize = 76.dp
    val ShortcutCornerRadius = 19.dp

    fun concentricRadius(outer: androidx.compose.ui.unit.Dp, padding: androidx.compose.ui.unit.Dp) =
        (outer - padding).coerceAtLeast(0.dp)
}

object KryptShapes {
    val pill = CircleShape
    val panel = RoundedCornerShape(24.dp)
    val card = RoundedCornerShape(18.dp)
    val field = RoundedCornerShape(24.dp)
    val button = RoundedCornerShape(14.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    val MaterialShapes = Shapes(
        small = button,
        medium = card,
        large = panel,
        extraLarge = RoundedCornerShape(28.dp),
    )
}

fun TextStyle.tabularNums(): TextStyle = copy(fontFeatureSettings = "tnum")

val KryptTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-2.0).sp,
        fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1.2).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp,
    ),
)
