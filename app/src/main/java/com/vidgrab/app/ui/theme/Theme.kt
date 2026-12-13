package com.vidgrab.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

val Violet = Color(0xFF7C5CFF)
val Pink = Color(0xFFFF4D8D)
val Mint = Color(0xFF3DDC97)
val Bg = Color(0xFF0E0E12)
val Surface1 = Color(0xFF17171D)
val Surface2 = Color(0xFF20202A)
val TextDim = Color(0xFF9A9AA8)

val BrandGradient = Brush.linearGradient(listOf(Violet, Pink))

private val Scheme = darkColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2350),
    onPrimaryContainer = Color(0xFFD9D0FF),
    secondary = Pink,
    onSecondary = Color.White,
    tertiary = Mint,
    background = Bg,
    onBackground = Color(0xFFF2F2F7),
    surface = Bg,
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Surface2,
    onSurfaceVariant = TextDim,
    surfaceContainerLowest = Bg,
    surfaceContainerLow = Surface1,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Color(0xFF2A2A36),
    outline = Color(0xFF3A3A47),
    outlineVariant = Color(0xFF282832),
    error = Color(0xFFFF6B6B),
)

private val Base = Typography()
private val AppTypography = Base.copy(
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun VidGrabTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = AppTypography, content = content)
}
