package com.adanahava.weather.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val AdanaNavyDeep = Color(0xFF071322)
val AdanaNavySurface = Color(0xFF0E1F35)
val AdanaNavyCard = Color(0xFF152A45)
val AdanaNavyElevated = Color(0xFF1D3859)
val SeyhanCyan = Color(0xFF38BDF8)
val CukurovaAmber = Color(0xFFFFB703)
val CitrusOrange = Color(0xFFFB8500)
val MintEmerald = Color(0xFF34D399)
val CoralAlert = Color(0xFFF87171)
val LavenderModel = Color(0xFFA78BFA)

private val DarkColorScheme = darkColorScheme(
    primary = SeyhanCyan,
    onPrimary = Color(0xFF041C2C),
    primaryContainer = Color(0xFF0E476A),
    onPrimaryContainer = Color(0xFFD5F0FF),
    secondary = CukurovaAmber,
    onSecondary = Color(0xFF281900),
    secondaryContainer = Color(0xFF4A3100),
    onSecondaryContainer = Color(0xFFFFE5A3),
    tertiary = MintEmerald,
    onTertiary = Color(0xFF022C22),
    background = AdanaNavyDeep,
    onBackground = Color(0xFFEAF2FA),
    surface = AdanaNavySurface,
    onSurface = Color(0xFFEAF2FA),
    surfaceVariant = AdanaNavyCard,
    onSurfaceVariant = Color(0xFF9FB6CE),
    outline = Color(0xFF2D4A6B),
    error = CoralAlert
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF026AA7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EEFF),
    onPrimaryContainer = Color(0xFF00243D),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = Color(0xFFF3F7FB),
    onBackground = Color(0xFF0F1F33),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1F33),
    surfaceVariant = Color(0xFFE6EEF7),
    onSurfaceVariant = Color(0xFF475E75),
    outline = Color(0xFFBFD0E2),
    error = Color(0xFFDC2626)
)

private val AdanaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-1.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun AdanaHavaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AdanaTypography,
        content = content
    )
}
