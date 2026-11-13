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
    // Dialogs and menus read these; without them they fall back to M3's default grey-purple.
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF7FD),
    surfaceContainer = Color(0xFFF4EFF9),
    surfaceContainerHigh = Color(0xFFEFE8F5),
    surfaceContainerHighest = Color(0xFFEAE2F1),
    onSurfaceVariant = Color(0xFF81788B),
    outline = Color(0xFFDDD2E7),
    outlineVariant = Color(0xFFE6DDEC),
    error = Color(0xFFC84C60),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB7A4E8),
    onPrimary = Color(0xFF2A1F45),
    primaryContainer = Color(0xFF2E2547),
    onPrimaryContainer = Color(0xFFEEE7F6),
    secondary = Color(0xFFCFC3E0),
    onSecondary = Color(0xFF2A1F45),
    secondaryContainer = Color(0xFF3A2F55),
    onSecondaryContainer = Color(0xFFEEE7F6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDE7F3),
    surface = Color(0xFF0C0A10),
    onSurface = Color(0xFFEDE7F3),
    surfaceVariant = Color(0xFF171320),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E0B13),
    surfaceContainer = Color(0xFF110E16),
    surfaceContainerHigh = Color(0xFF191520),
    surfaceContainerHighest = Color(0xFF211C29),
    onSurfaceVariant = Color(0xFFA79DB3),
    outline = Color(0xFF3A3248),
    outlineVariant = Color(0xFF241F2E),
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
