package com.kiberzapis.app.presentation.theme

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

val KiberzapisYellow = Color(0xFFFFD500)
val KiberzapisGold = Color(0xFF795C00)
val KiberzapisBlack = Color(0xFF17181C)
val KiberzapisOrange = Color(0xFFB84A00)
val KiberzapisBackground = Color(0xFFF7F8FA)
val KiberzapisMuted = Color(0xFF555B66)
val KiberzapisGreen = Color(0xFF16865B)
val KiberzapisRed = Color(0xFFD43D51)
val KiberzapisPurple = Color(0xFF6656D9)

private val lightColors = lightColorScheme(
    primary = KiberzapisGold,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFF4A3),
    onPrimaryContainer = Color(0xFF261F00),
    secondary = KiberzapisOrange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3D3),
    onSecondaryContainer = Color(0xFF371500),
    background = KiberzapisBackground,
    onBackground = KiberzapisBlack,
    surface = Color.White,
    onSurface = KiberzapisBlack,
    surfaceVariant = Color(0xFFF0F1F4),
    onSurfaceVariant = KiberzapisMuted,
    error = KiberzapisRed,
    onError = Color.White,
    errorContainer = Color(0xFFFFE9EC),
    onErrorContainer = Color(0xFF65001B),
    outline = Color(0xFFDDE0E5),
    outlineVariant = Color(0xFFE9EBEF),
)

private val darkColors = darkColorScheme(
    primary = Color(0xFFFFE765),
    onPrimary = Color(0xFF393000),
    primaryContainer = Color(0xFF534600),
    onPrimaryContainer = Color(0xFFFFF4A3),
    secondary = Color(0xFFFFB68E),
    onSecondary = Color(0xFF552000),
    secondaryContainer = Color(0xFF713510),
    onSecondaryContainer = Color(0xFFFFDBCA),
    background = Color(0xFF111214),
    onBackground = Color(0xFFF4F4F6),
    surface = Color(0xFF1B1D21),
    onSurface = Color(0xFFF4F4F6),
    surfaceVariant = Color(0xFF2A2D33),
    onSurfaceVariant = Color(0xFFB9BEC8),
    error = Color(0xFFFFB3BD),
    onError = Color(0xFF680022),
    errorContainer = Color(0xFF7F2436),
    onErrorContainer = Color(0xFFFFD9DE),
    outline = Color(0xFF4B505A),
    outlineVariant = Color(0xFF363A42),
)

private val typography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 31.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp),
)

@Composable
fun KiberzapisTheme(themeMode: String = "SYSTEM", content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) darkColors else lightColors,
        typography = typography,
        content = content,
    )
}
