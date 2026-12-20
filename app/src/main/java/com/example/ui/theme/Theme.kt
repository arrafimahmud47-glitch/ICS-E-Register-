package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePreference

private val RegisterLightColorScheme = lightColorScheme(
    primary = DeepRoyalBlue,
    onPrimary = Color.White,
    primaryContainer = SoftBlueSurface,
    onPrimaryContainer = DeepRoyalBlueDark,
    secondary = EmeraldAccent,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSoftSurface,
    onSecondaryContainer = EmeraldAccentDark,
    tertiary = DeepRoyalBlueLight,
    onTertiary = Color.White,
    background = NeutralBg,
    onBackground = DarkCharcoal,
    surface = NeutralPaperCard,
    onSurface = DarkCharcoal,
    surfaceVariant = NeutralAlt,
    onSurfaceVariant = MutedCharcoal,
    outline = NeutralOutline,
    error = StatusExpense,
    onError = Color.White
)

private val RegisterDarkColorScheme = darkColorScheme(
    primary = Color(0xFF82B7FF),
    onPrimary = DeepRoyalBlueDark,
    primaryContainer = DeepRoyalBlue,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF4ADE80),
    onSecondary = Color(0xFF052E16),
    secondaryContainer = Color(0xFF123824),
    onSecondaryContainer = Color(0xFFDCFCE7),
    tertiary = Color(0xFF93C5FD),
    onTertiary = DeepRoyalBlueDark,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF283A58),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A)
)

val RegisterShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun IcsRegisterTheme(
    language: AppLanguage = AppLanguage.BENGALI,
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) RegisterDarkColorScheme else RegisterLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = registerTypography(language),
        shapes = RegisterShapes,
        content = content
    )
}
