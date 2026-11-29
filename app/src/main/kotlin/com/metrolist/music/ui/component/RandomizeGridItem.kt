package com.metrolist.music.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.music.R
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.ui.theme.SpotifyColors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RandomizeGridItem(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
) {
    val dotOffsetMultiplier by animateFloatAsState(
        targetValue = if (isLoading) 0f else 1f,
        animationSpec = tween(durationMillis = 600),
        label = "dotOffset",
    )

    val loadingAlpha by animateFloatAsState(
        targetValue = if (isLoading) 1f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "loadingAlpha",
    )

    if (compact) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(SpotifyColors.SurfaceElevated)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
                    .background(SpotifyColors.SurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                val dotColor = SpotifyColors.Green
                val dotSize = 5.dp
                val padding = 10.dp

                listOf(
                    -1f to -1f,
                    1f to -1f,
                    0f to 0f,
                    -1f to 1f,
                    1f to 1f,
                ).forEach { (dx, dy) ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset {
                                IntOffset(
                                    (dx * padding.toPx() * dotOffsetMultiplier).toInt(),
                                    (dy * padding.toPx() * dotOffsetMultiplier).toInt(),
                                )
                            }
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }

                Box(modifier = Modifier.alpha(loadingAlpha)) {
                    LoadingIndicator(
                        modifier = Modifier.size(26.dp),
                        color = SpotifyColors.Green,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = stringResource(R.string.shuffle),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
        }
    } else {
        Box(
            modifier =
                modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(ThumbnailCornerRadius))
                    .background(SpotifyColors.SurfaceElevated)
                    .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val dotColor = SpotifyColors.Green
            val dotSize = 14.dp
            val padding = 24.dp

            listOf(
                -1f to -1f,
                1f to -1f,
                0f to 0f,
                -1f to 1f,
                1f to 1f,
            ).forEach { (dx, dy) ->
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset {
                            IntOffset(
                                (dx * padding.toPx() * dotOffsetMultiplier).toInt(),
                                (dy * padding.toPx() * dotOffsetMultiplier).toInt(),
                            )
                        }
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }

            Box(modifier = Modifier.alpha(loadingAlpha)) {
                LoadingIndicator(
                    modifier = Modifier.size(48.dp),
                    color = SpotifyColors.Green,
                )
            }
        }
    }
}
