/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component.shimmer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.metrolist.music.R
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.ui.theme.SpotifyColors
import com.valentinilk.shimmer.shimmer

@Composable
fun CoverArtSkeletonPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(ThumbnailCornerRadius),
    shimmerEnabled: Boolean = true,
    iconFraction: Float = 0.42f,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(SpotifyColors.SurfaceElevated),
    ) {
        if (shimmerEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shimmer()
                    .background(Color.White.copy(alpha = 0.14f)),
            )
        }
        Icon(
            painter = painterResource(R.drawable.small_icon),
            contentDescription = null,
            tint = Color.White.copy(alpha = if (shimmerEnabled) 0.55f else 0.35f),
            modifier = Modifier
                .fillMaxSize(iconFraction)
                .let { if (shimmerEnabled) it.shimmer() else it },
        )
    }
}

@Composable
fun CoverArtImage(
    model: Any?,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = RoundedCornerShape(ThumbnailCornerRadius),
    modifier: Modifier = Modifier,
) {
    val placeholderPainter = painterResource(R.drawable.cover_art_placeholder)
    var isLoading by remember(model) { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(SpotifyColors.SurfaceElevated),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(model)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .build(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            placeholder = placeholderPainter,
            error = placeholderPainter,
            fallback = placeholderPainter,
            onLoading = { isLoading = true },
            onSuccess = { isLoading = false },
            onError = { isLoading = false },
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
        )
        if (isLoading) {
            CoverArtSkeletonPlaceholder(
                shape = shape,
                shimmerEnabled = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
