package io.github.mzq1993.mediapicker

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MediaPickerColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val chipSelected: Color,
    val chipSelectedText: Color,
    val noticeSurface: Color,
    val noticeIcon: Color,
    val outline: Color,
    val divider: Color,
    val scrim: Color,
    val disabled: Color,
)

internal val LightMediaPickerColors = MediaPickerColors(
    background = Color(0xFFF3F0E8),
    surface = Color(0xFFFBFAF6),
    surfaceElevated = Color(0xFFFFFFFF),
    primary = Color(0xFF163A30),
    onPrimary = Color(0xFFF8FAF7),
    textPrimary = Color(0xFF25332E),
    textSecondary = Color(0xFF7A8581),
    accent = Color(0xFFF16F47),
    onAccent = Color(0xFFFFFFFF),
    chipSelected = Color(0xFFDDE8DE),
    chipSelectedText = Color(0xFF163A30),
    noticeSurface = Color(0xFFE7EFE7),
    noticeIcon = Color(0xFF2E6655),
    outline = Color(0xFFD8D4CB),
    divider = Color(0xFFE7E3DA),
    scrim = Color(0xB3000000),
    disabled = Color(0xFFB7C0BB),
)

internal val DarkMediaPickerColors = MediaPickerColors(
    background = Color(0xFF111512),
    surface = Color(0xFF181D19),
    surfaceElevated = Color(0xFF202722),
    primary = Color(0xFF8FC9AD),
    onPrimary = Color(0xFF0B2018),
    textPrimary = Color(0xFFF0F3EE),
    textSecondary = Color(0xFFA9B2AC),
    accent = Color(0xFFFF8A66),
    onAccent = Color(0xFF2D1108),
    chipSelected = Color(0xFF263F34),
    chipSelectedText = Color(0xFFD8F2E4),
    noticeSurface = Color(0xFF1F3129),
    noticeIcon = Color(0xFF9AD1B5),
    outline = Color(0xFF3A453F),
    divider = Color(0xFF303A35),
    scrim = Color(0xCC000000),
    disabled = Color(0xFF59635D),
)

internal val LocalMediaPickerColors = staticCompositionLocalOf { LightMediaPickerColors }

@Composable
internal fun MediaPickerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val pickerColors = if (dark) DarkMediaPickerColors else LightMediaPickerColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = pickerColors.primary,
            onPrimary = pickerColors.onPrimary,
            background = pickerColors.background,
            onBackground = pickerColors.textPrimary,
            surface = pickerColors.surface,
            onSurface = pickerColors.textPrimary,
        )
    } else {
        lightColorScheme(
            primary = pickerColors.primary,
            onPrimary = pickerColors.onPrimary,
            background = pickerColors.background,
            onBackground = pickerColors.textPrimary,
            surface = pickerColors.surface,
            onSurface = pickerColors.textPrimary,
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalMediaPickerColors provides pickerColors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
