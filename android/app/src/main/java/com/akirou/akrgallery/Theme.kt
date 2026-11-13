package com.akirou.akrgallery

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFFA48DDB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEE7F6),
    onPrimaryContainer = Color(0xFF59486A),
    secondary = Color(0xFF5F5071),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEEE7F6),
    onSecondaryContainer = Color(0xFF59486A),
    background = Color(0xFFF7F4FA),
    onBackground = Color(0xFF241F29),
    surface = Color.White,
    onSurface = Color(0xFF241F29),
    surfaceVariant = Color(0xFFF0EAF5),
    onSurfaceVariant = Color(0xFF81788B),
    outline = Color(0xFFDDD2E7),
    outlineVariant = Color(0xFFE6DDEC),
    error = Color(0xFFC84C60),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB7A4E8),
    onPrimary = Color(0xFF2A1F45),
    primaryContainer = Color(0xFF3A2F55),
    onPrimaryContainer = Color(0xFFEEE7F6),
    secondary = Color(0xFFCFC3E0),
    onSecondary = Color(0xFF2A1F45),
    secondaryContainer = Color(0xFF3A2F55),
    onSecondaryContainer = Color(0xFFEEE7F6),
    background = Color(0xFF17131C),
    onBackground = Color(0xFFEDE7F3),
    surface = Color(0xFF211B28),
    onSurface = Color(0xFFEDE7F3),
    surfaceVariant = Color(0xFF2A2332),
    onSurfaceVariant = Color(0xFFA79DB3),
    outline = Color(0xFF4A4056),
    outlineVariant = Color(0xFF362E40),
    error = Color(0xFFE5788A),
    onError = Color(0xFF2A0E14),
)

@Composable
fun GalleryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
