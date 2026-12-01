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

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

private val NoteberryLightColorScheme = lightColorScheme(
    primary = BerryViolet,
    onPrimary = Color.White,
    primaryContainer = BerryLavenderSoft,
    onPrimaryContainer = BerryVioletDeep,
    secondary = StrawberryRose,
    onSecondary = Color.White,
    secondaryContainer = StrawberryBlush,
    onSecondaryContainer = Color(0xFF881337),
    tertiary = LeafMint,
    onTertiary = Color.White,
    tertiaryContainer = LeafMintSoft,
    onTertiaryContainer = Color(0xFF065F46),
    background = PaperCream,
    onBackground = InkCharcoal,
    surface = PaperCream,
    onSurface = InkCharcoal,
    surfaceVariant = PaperTinted,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = PaperWarmWhite,
    surfaceContainerLow = Color(0xFFFAF6FF),
    surfaceContainer = PaperTinted,
    surfaceContainerHigh = PaperContainerHigh,
    surfaceContainerHighest = Color(0xFFE5DCF5),
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val NoteberryDarkColorScheme = darkColorScheme(
    primary = BerryLavender,
    onPrimary = Color(0xFF28104F),
    primaryContainer = Color(0xFF3E2270),
    onPrimaryContainer = Color(0xFFEDE2FF),
    secondary = StrawberryGlow,
    onSecondary = Color(0xFF4A0A1D),
    secondaryContainer = Color(0xFF5C1A2E),
    onSecondaryContainer = Color(0xFFFFD9E3),
    tertiary = LeafMintLight,
    onTertiary = Color(0xFF023827),
    tertiaryContainer = Color(0xFF0B4635),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = NightBlackberry,
    onBackground = NightInk,
    surface = NightBlackberry,
    onSurface = NightInk,
    surfaceVariant = NightCard,
    onSurfaceVariant = NightInkMuted,
    surfaceContainerLowest = Color(0xFF0C0A14),
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightCard,
    surfaceContainerHigh = NightCardHigh,
    surfaceContainerHighest = Color(0xFF362F50),
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFECACA)
)

val NoteberryShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NoteberryTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) NoteberryDarkColorScheme else NoteberryLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NoteberryTypography,
        shapes = NoteberryShapes,
        content = content
    )
}
