package com.arise.system.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AriseColors {
    val Background = Color(0xFF080B12)
    val BackgroundElevated = Color(0xFF0B101B)
    val Surface = Color(0xCC0D1320)
    val SurfaceSolid = Color(0xFF0D1320)
    val SurfaceHighlight = Color(0xFF131C2E)
    val ElectricBlue = Color(0xFF42BFFF)
    val ElectricBlueDim = Color(0x2E42BFFF)
    val Violet = Color(0xFF8B5CFF)
    val VioletDim = Color(0x338B5CFF)
    val IcyCyan = Color(0xFF91E8FF)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFD8E6F8)
    val TextMuted = Color(0xFF8B9BB4)
    val BorderSubtle = Color(0x3842BFFF)
    val BorderGlow = Color(0x8842BFFF)
    val AmberWarning = Color(0xFFFBBF24)
    val AmberBg = Color(0x1FFBBF24)
    val Danger = Color(0xFFFB7185)
    val Success = Color(0xFF34D399)
}

object AriseShapes {
    val PanelCut = CutCornerShape(
        topStart = 14.dp,
        topEnd = 4.dp,
        bottomEnd = 14.dp,
        bottomStart = 4.dp
    )
    val SmallCut = CutCornerShape(
        topStart = 9.dp,
        topEnd = 2.dp,
        bottomEnd = 9.dp,
        bottomStart = 2.dp
    )
    val CrestCut = CutCornerShape(10.dp)
}

val AriseTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = 2.5.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.8.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.6.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.4.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.1.sp,
        fontFeatureSettings = "tnum"
    )
)

private val AriseColorScheme = darkColorScheme(
    primary = AriseColors.ElectricBlue,
    onPrimary = AriseColors.Background,
    secondary = AriseColors.Violet,
    onSecondary = AriseColors.TextPrimary,
    tertiary = AriseColors.IcyCyan,
    background = AriseColors.Background,
    surface = AriseColors.SurfaceSolid,
    surfaceVariant = AriseColors.SurfaceHighlight,
    onBackground = AriseColors.TextPrimary,
    onSurface = AriseColors.TextPrimary,
    onSurfaceVariant = AriseColors.TextMuted,
    outline = AriseColors.BorderSubtle
)

@Composable
fun AriseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AriseColorScheme,
        typography = AriseTypography,
        content = content
    )
}
