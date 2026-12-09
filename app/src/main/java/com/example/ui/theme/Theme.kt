package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

object SiamColors {
    val DeepNavy = Color(0xFF050A1F)
    val SurfaceNavy = Color(0xFF0A1128)
    val CardNavy = Color(0xFF0F1938)
    val ConsoleBlack = Color(0xFF020510)
    val NeonBlue = Color(0xFF00D4FF)
    val NeonGreen = Color(0xFF00FF88)
    val NeonRed = Color(0xFFFF1E4D)
    val CrimsonGlow = Color(0xFF990F2D)
    val NeonPurple = Color(0xFFA855F7)
    val WarmGold = Color(0xFFFFB800)
    val SlateGrey = Color(0xFF94A3B8)
    val MutedBorder = Color(0xFF1F3256)
    val PureWhite = Color(0xFFFFFFFF)
    val SoftWhite = Color(0xFFE6F0FF)

    val BrandRingBrush: Brush
        get() = Brush.linearGradient(listOf(NeonRed, NeonBlue))

    val BrandSurfaceBrush: Brush
        get() = Brush.verticalGradient(listOf(CardNavy, SurfaceNavy))
}

val OrbitronFontFamily = FontFamily(
    Font(R.font.orbitron, FontWeight.Normal),
    Font(R.font.orbitron, FontWeight.Bold)
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val SiamDarkColorScheme = darkColorScheme(
    primary = SiamColors.NeonBlue,
    onPrimary = SiamColors.DeepNavy,
    primaryContainer = Color(0xFF092A47),
    onPrimaryContainer = SiamColors.NeonBlue,
    secondary = SiamColors.NeonGreen,
    onSecondary = SiamColors.DeepNavy,
    secondaryContainer = Color(0xFF08342A),
    onSecondaryContainer = SiamColors.NeonGreen,
    tertiary = SiamColors.NeonRed,
    onTertiary = SiamColors.PureWhite,
    background = SiamColors.DeepNavy,
    onBackground = SiamColors.PureWhite,
    surface = SiamColors.SurfaceNavy,
    onSurface = SiamColors.SoftWhite,
    surfaceVariant = SiamColors.CardNavy,
    onSurfaceVariant = SiamColors.SlateGrey,
    outline = SiamColors.NeonBlue,
    outlineVariant = SiamColors.MutedBorder,
    error = SiamColors.NeonRed,
    onError = SiamColors.PureWhite
)

val SiamTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = OrbitronFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 1.6.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OrbitronFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = 1.2.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.6.sp
    ),
    titleSmall = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.9.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 1.0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.6.sp
    )
)

val SiamShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun SiamCodexGloryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SiamDarkColorScheme,
        typography = SiamTypography,
        shapes = SiamShapes,
        content = content
    )
}
