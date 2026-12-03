package com.scc.engicalc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val SlateNavy = Color(0xFF102A43)
val SteelBlue = Color(0xFF243B53)
val AccentTeal = Color(0xFF0E7490)
val OnlineGreen = Color(0xFF0E9F6E)
val OfflineAmber = Color(0xFFD97706)
val OfflineAmberBg = Color(0xFFFEF3C7)
val SurfaceLight = Color(0xFFF8FAFC)
val CardSurface = Color(0xFFFFFFFF)

private val EngiCalcLightColors = lightColorScheme(
    primary = SlateNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E2EC),
    onPrimaryContainer = SlateNavy,
    secondary = AccentTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    background = SurfaceLight,
    onBackground = Color(0xFF0F172A),
    surface = CardSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = SteelBlue,
    error = Color(0xFFB91C1C),
)

private val EngiCalcTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
    ),
)

@Composable
fun EngiCalcTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EngiCalcLightColors,
        typography = EngiCalcTypography,
        content = content,
    )
}
