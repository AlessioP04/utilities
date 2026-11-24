package io.github.alessiop04.utilities.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Indaco profondo come colore dell'app; ogni strumento ha poi il suo gradiente (vedi Catalog).
private val Light = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E3FF),
    onPrimaryContainer = Color(0xFF1A1466),
    secondary = Color(0xFF5C5E73),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E2F5),
    onSecondaryContainer = Color(0xFF1A1B2C),
    tertiary = Color(0xFFE0456A),
    background = Color(0xFFF6F6FA),
    onBackground = Color(0xFF15161D),
    surface = Color(0xFFF6F6FA),
    onSurface = Color(0xFF15161D),
    surfaceVariant = Color(0xFFE7E7F0),
    onSurfaceVariant = Color(0xFF5F6172),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFBFE),
    surfaceContainer = Color(0xFFF0F0F6),
    surfaceContainerHigh = Color(0xFFEAEAF2),
    surfaceContainerHighest = Color(0xFFE4E4EE),
    outline = Color(0xFF8F91A3),
    outlineVariant = Color(0xFFE0E0EA),
    error = Color(0xFFD7364B),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB7B3FF),
    onPrimary = Color(0xFF23198F),
    primaryContainer = Color(0xFF3B33B9),
    onPrimaryContainer = Color(0xFFE5E3FF),
    secondary = Color(0xFFC5C5DC),
    onSecondary = Color(0xFF2E3042),
    secondaryContainer = Color(0xFF2C2D3B),
    onSecondaryContainer = Color(0xFFE3E2F5),
    tertiary = Color(0xFFFF8FA6),
    background = Color(0xFF0F1015),
    onBackground = Color(0xFFE7E7EF),
    surface = Color(0xFF0F1015),
    onSurface = Color(0xFFE7E7EF),
    surfaceVariant = Color(0xFF2A2B36),
    onSurfaceVariant = Color(0xFFA8A9BB),
    surfaceContainerLowest = Color(0xFF17181F),
    surfaceContainerLow = Color(0xFF15161C),
    surfaceContainer = Color(0xFF1C1D25),
    surfaceContainerHigh = Color(0xFF23242D),
    surfaceContainerHighest = Color(0xFF2B2C36),
    outline = Color(0xFF75778C),
    outlineVariant = Color(0xFF2C2D38),
    error = Color(0xFFFF8A97),
)

private val base = Typography()
private val AppTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun UtilitiesTheme(content: @Composable () -> Unit) {
    // Niente colori dinamici di sistema: l'app ha una sua identità e ogni strumento il suo colore.
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
