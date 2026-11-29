/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette

object PlayerColorExtractor {
    fun extractGradientColors(
        palette: Palette,
        fallbackColor: Int,
    ): List<Color> {
        val rawColor = Color(palette.rankedColors(1, fallbackColor).first())
        val topColor = clampColorForSpotifyPlayer(rawColor, minValue = 0.20f, maxValue = 0.56f)
        val midColor = Color(
            red = (topColor.red * 0.45f).coerceIn(0.04f, 1f),
            green = (topColor.green * 0.45f).coerceIn(0.04f, 1f),
            blue = (topColor.blue * 0.45f).coerceIn(0.04f, 1f),
            alpha = 1f,
        )
        return listOf(
            topColor,
            midColor,
            SpotifyColors.Background,
        )
    }

    fun extractMiniPlayerColor(
        palette: Palette,
        fallbackColor: Color = SpotifyColors.SurfaceHigh,
    ): Color {
        val rawRgb = palette.getDarkVibrantColor(
            palette.getVibrantColor(
                palette.getMutedColor(
                    palette.getDominantColor(fallbackColor.toArgb())
                )
            )
        )
        return clampColorForSpotifyPlayer(Color(rawRgb), minValue = 0.16f, maxValue = 0.34f)
    }

    private fun clampColorForSpotifyPlayer(
        color: Color,
        minValue: Float,
        maxValue: Float,
    ): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        // Slightly boost muted colors while capping brightness so white Spotify text always pops.
        if (hsv[1] > 0.08f) {
            hsv[1] = hsv[1].coerceIn(0.28f, 0.78f)
        }
        hsv[2] = hsv[2].coerceIn(minValue, maxValue)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
