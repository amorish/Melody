/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score

object SpotifyColors {
    val Green = Color(0xFF1ED760)
    val ClassicGreen = Color(0xFF1DB954)
    val PressedGreen = Color(0xFF1AA34A)
    val Background = Color(0xFF121212)
    val Surface = Color(0xFF121212)
    val SurfaceCard = Color(0xFF181818)
    val SurfaceElevated = Color(0xFF242424)
    val SurfaceHigh = Color(0xFF282828)
    val SurfaceHighest = Color(0xFF333333)
    val NavBarBottom = Color(0xFF0A0A0A)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB3B3B3)
    val TextMuted = Color(0xFF727272)
    val Divider = Color(0xFF2A2A2A)
    val Outline = Color(0xFF535353)
    val Error = Color(0xFFE91429)
    val LikedGradientStart = Color(0xFF450AF5)
    val LikedGradientMid = Color(0xFF8E8EE5)
    val LikedGradientEnd = Color(0xFFC4EFD9)
}

val DefaultThemeColor = SpotifyColors.ClassicGreen

val SpotifyDarkColorScheme = darkColorScheme(
    primary = SpotifyColors.Green,
    onPrimary = Color.Black,
    primaryContainer = SpotifyColors.Green,
    onPrimaryContainer = Color.Black,
    inversePrimary = SpotifyColors.ClassicGreen,
    secondary = SpotifyColors.TextSecondary,
    onSecondary = Color.Black,
    secondaryContainer = SpotifyColors.SurfaceHigh,
    onSecondaryContainer = SpotifyColors.TextPrimary,
    tertiary = SpotifyColors.ClassicGreen,
    onTertiary = Color.Black,
    tertiaryContainer = SpotifyColors.SurfaceElevated,
    onTertiaryContainer = SpotifyColors.TextPrimary,
    background = SpotifyColors.Background,
    onBackground = SpotifyColors.TextPrimary,
    surface = SpotifyColors.Surface,
    onSurface = SpotifyColors.TextPrimary,
    surfaceVariant = SpotifyColors.SurfaceHigh,
    onSurfaceVariant = SpotifyColors.TextSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = Color.White,
    inverseOnSurface = Color.Black,
    surfaceContainerLowest = SpotifyColors.NavBarBottom,
    surfaceContainerLow = SpotifyColors.Background,
    surfaceContainer = SpotifyColors.SurfaceCard,
    surfaceContainerHigh = SpotifyColors.SurfaceElevated,
    surfaceContainerHighest = SpotifyColors.SurfaceHigh,
    outline = SpotifyColors.Outline,
    outlineVariant = SpotifyColors.Divider,
    error = SpotifyColors.Error,
    onError = Color.White,
    errorContainer = Color(0xFF5C0A12),
    onErrorContainer = Color.White,
)

val SpotifyLightColorScheme = lightColorScheme(
    primary = SpotifyColors.ClassicGreen,
    onPrimary = Color.White,
    primaryContainer = SpotifyColors.Green,
    onPrimaryContainer = Color.Black,
    inversePrimary = SpotifyColors.Green,
    secondary = Color(0xFF535353),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAEAEA),
    onSecondaryContainer = Color(0xFF121212),
    tertiary = SpotifyColors.PressedGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE8F8EE),
    onTertiaryContainer = Color(0xFF0A3D1D),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF121212),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121212),
    surfaceVariant = Color(0xFFF0F0F0),
    onSurfaceVariant = Color(0xFF535353),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F8F8),
    surfaceContainer = Color(0xFFF2F2F2),
    surfaceContainerHigh = Color(0xFFEAEAEA),
    surfaceContainerHighest = Color(0xFFE0E0E0),
    outline = Color(0xFFB3B3B3),
    outlineVariant = Color(0xFFE0E0E0),
    error = SpotifyColors.Error,
    onError = Color.White,
)

val SpotifyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-1.0).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = (-0.9).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    ),
)

val SpotifyShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun MetrolistTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    themeColor: Color = DefaultThemeColor,
    content: @Composable () -> Unit,
) {
    val baseColorScheme = if (themeColor == DefaultThemeColor) {
        if (darkTheme) SpotifyDarkColorScheme else SpotifyLightColorScheme
    } else {
        val dynamicScheme = rememberDynamicColorScheme(
            seedColor = themeColor,
            isDark = darkTheme,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            style = PaletteStyle.TonalSpot
        )
        if (darkTheme) {
            dynamicScheme.copy(
                background = SpotifyColors.Background,
                surface = SpotifyColors.Surface,
                surfaceContainer = SpotifyColors.SurfaceCard,
                surfaceContainerHigh = SpotifyColors.SurfaceElevated,
                surfaceContainerHighest = SpotifyColors.SurfaceHigh,
                surfaceTint = Color.Transparent,
            )
        } else {
            dynamicScheme
        }
    }

    val colorScheme = remember(baseColorScheme, pureBlack, darkTheme) {
        if (darkTheme && pureBlack) {
            baseColorScheme.pureBlack(true)
        } else {
            baseColorScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SpotifyTypography,
        shapes = SpotifyShapes,
        content = content,
    )
}

fun Bitmap.extractThemeColor(): Color = Color(
    Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .rankedColors(1, DefaultThemeColor.toArgb())
        .first()
)

internal fun Palette.rankedColors(
    desiredColorCount: Int,
    fallbackColor: Int,
): List<Int> = Score.score(
    swatches.associate { it.rgb to it.population },
    desiredColorCount,
    fallbackColor,
    true,
)

fun ColorScheme.pureBlack(apply: Boolean) =
    if (apply) copy(
        surface = Color.Black,
        background = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color.Black,
        surfaceContainer = Color(0xFF0A0A0A),
    ) else this

val ColorSaver = object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)
    override fun SaverScope.save(value: Color): Int = value.toArgb()
}
