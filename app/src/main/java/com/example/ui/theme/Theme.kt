package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val panelBg: Color,
    val panelBgElevated: Color,
    val panelBorder: Color,
    val specularTop: Color,
    val navBg: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val backdropTop: Color,
    val backdropBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val DarkGlassTokens = GlassTokens(
    isDark = true,
    panelBg = FeltSurface.copy(alpha = 0.78f),
    panelBgElevated = FeltSurfaceElevated.copy(alpha = 0.86f),
    panelBorder = ChampagneGold.copy(alpha = 0.28f),
    specularTop = Color.White.copy(alpha = 0.14f),
    navBg = Color(0xFF0A1612).copy(alpha = 0.90f),
    shimmerBase = Color(0xFF14241E),
    shimmerHighlight = Color(0xFF233B31),
    backdropTop = Color(0xFF0D281F),
    backdropBottom = VoidObsidian,
    textPrimary = IvoryText,
    textSecondary = MutedSage
)

private val LightGlassTokens = GlassTokens(
    isDark = false,
    panelBg = LightSurface.copy(alpha = 0.84f),
    panelBgElevated = Color(0xFFFDFBF4).copy(alpha = 0.94f),
    panelBorder = LightPrimaryGold.copy(alpha = 0.28f),
    specularTop = Color.White.copy(alpha = 0.75f),
    navBg = LightSurface.copy(alpha = 0.92f),
    shimmerBase = Color(0xFFDDE7E2),
    shimmerHighlight = Color(0xFFF3F7F5),
    backdropTop = Color(0xFFE3EFE9),
    backdropBottom = LightBackground,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary
)

val LocalGlassTokens = staticCompositionLocalOf { DarkGlassTokens }

private val RoyalFeltDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = VoidObsidian,
    primaryContainer = GoldContainer,
    onPrimaryContainer = ChampagneGoldBright,
    secondary = TableEmerald,
    onSecondary = VoidObsidian,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = TableEmeraldBright,
    tertiary = RoyalRuby,
    onTertiary = IvoryText,
    tertiaryContainer = RubyContainer,
    onTertiaryContainer = IvoryText,
    background = FeltBackground,
    onBackground = IvoryText,
    surface = FeltSurface,
    onSurface = IvoryText,
    surfaceVariant = FeltSurfaceElevated,
    onSurfaceVariant = MutedSage,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = FeltBackground,
    surfaceContainer = FeltSurface,
    surfaceContainerHigh = FeltSurfaceElevated,
    surfaceContainerHighest = FeltSurfaceHigh,
    outline = FeltBorder,
    outlineVariant = FeltBorder.copy(alpha = 0.5f),
    error = RoyalRuby,
    onError = IvoryText,
    errorContainer = RubyContainer,
    onErrorContainer = IvoryText
)

private val RoyalFeltLightColorScheme = lightColorScheme(
    primary = LightPrimaryGold,
    onPrimary = Color.White,
    primaryContainer = LightGoldContainer,
    onPrimaryContainer = Color(0xFF4A3700),
    secondary = LightEmerald,
    onSecondary = Color.White,
    secondaryContainer = LightEmeraldContainer,
    onSecondaryContainer = Color(0xFF023D2C),
    tertiary = RoyalRuby,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE7ED),
    onTertiaryContainer = Color(0xFF5D0820),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceElevated,
    surfaceContainerHighest = LightSurfaceHigh,
    outline = LightBorder,
    outlineVariant = LightBorder.copy(alpha = 0.55f),
    error = RoyalRuby,
    onError = Color.White,
    errorContainer = Color(0xFFFCE7ED),
    onErrorContainer = Color(0xFF5D0820)
)

val RoyalFeltShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RoyalFeltTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RoyalFeltDarkColorScheme else RoyalFeltLightColorScheme
    val glass = if (darkTheme) DarkGlassTokens else LightGlassTokens
    CompositionLocalProvider(LocalGlassTokens provides glass) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RoyalFeltTypography,
            shapes = RoyalFeltShapes,
            content = content
        )
    }
}
