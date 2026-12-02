package com.metrolist.music.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.music.R
import com.metrolist.music.ui.theme.PlayerColorExtractor
import com.metrolist.music.ui.theme.SpotifyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberSpotifyHeaderColor(
    thumbnailUrl: String?,
    fallback: Color = SpotifyColors.SurfaceHigh,
): Color {
    val context = LocalContext.current
    var extractedColor by remember(thumbnailUrl) { mutableStateOf(fallback) }

    LaunchedEffect(thumbnailUrl) {
        if (thumbnailUrl.isNullOrBlank()) {
            extractedColor = fallback
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(thumbnailUrl)
                .size(100, 100)
                .allowHardware(false)
                .build()
            val bitmap = runCatching { context.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
            if (bitmap != null) {
                val palette = Palette.from(bitmap)
                    .maximumColorCount(8)
                    .resizeBitmapArea(100 * 100)
                    .generate()
                val tinted = PlayerColorExtractor.extractMiniPlayerColor(palette, fallbackColor = fallback)
                withContext(Dispatchers.Main) {
                    extractedColor = tinted
                }
            }
        }
    }

    val animated by animateColorAsState(targetValue = extractedColor, label = "detailHeaderTint")
    return animated
}

fun spotifyHeaderGradient(topColor: Color, baseColor: Color = SpotifyColors.Background): Brush =
    Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to topColor.copy(alpha = 0.85f),
            0.55f to topColor.copy(alpha = 0.35f),
            1.0f to baseColor,
        ),
    )

fun spotifyLikedHeaderGradient(baseColor: Color = SpotifyColors.Background): Brush =
    Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFF233D6E),
            0.55f to Color(0xFF141D33),
            1.0f to baseColor,
        ),
    )

@Composable
fun SpotifyCircularBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: () -> Unit = {},
    containerColor: Color = Color.Black.copy(alpha = 0.36f),
    contentColor: Color = Color.White,
) {
    IconButton(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(containerColor),
        ) {
            Icon(
                painter = painterResource(R.drawable.arrow_back),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun SpotifyPlayCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (enabled) SpotifyColors.Green else SpotifyColors.SurfaceHighest)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_widget_play),
            contentDescription = stringResource(R.string.play),
            tint = Color.Black,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
fun SpotifyDetailActionRow(
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    onShuffleClick: (() -> Unit)? = null,
    playEnabled: Boolean = true,
    fillMaxWidth: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    leadingActions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
            .padding(contentPadding),
    ) {
        if (fillMaxWidth) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = leadingActions,
            )

            Spacer(modifier = Modifier.weight(1f))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onShuffleClick != null) {
                androidx.compose.material3.IconButton(
                    onClick = onShuffleClick,
                    enabled = playEnabled,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.shuffle),
                        contentDescription = stringResource(R.string.shuffle),
                        tint = SpotifyColors.TextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            SpotifyPlayCircleButton(
                onClick = onPlayClick,
                enabled = playEnabled,
            )
        }
    }
}
