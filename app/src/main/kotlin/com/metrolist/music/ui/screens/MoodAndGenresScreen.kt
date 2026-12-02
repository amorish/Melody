/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.R
import com.metrolist.music.ui.component.EmptyPlaceholder
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.NavigationTitle
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.viewmodels.BrowseCategoryDestination
import com.metrolist.music.viewmodels.MoodAndGenresViewModel

val SpotifyCategoryColors = listOf(
    Color(0xFFE8115B),
    Color(0xFF148A08),
    Color(0xFF1E3264),
    Color(0xFF8D67AB),
    Color(0xFFE13300),
    Color(0xFF7358FF),
    Color(0xFFBA5D07),
    Color(0xFF0D73EC),
    Color(0xFFAF2896),
    Color(0xFF056952),
    Color(0xFFD84000),
    Color(0xFF509BF5),
    Color(0xFF477D95),
    Color(0xFFB02897),
    Color(0xFF2D46B9),
    Color(0xFF537AA1),
)

fun NavController.navigateToCategory(destination: BrowseCategoryDestination) {
    when (destination) {
        is BrowseCategoryDestination.Spotify -> {
            navigate(
                "spotify_category/${Uri.encode(destination.categoryId)}?title=${Uri.encode(destination.title)}",
            )
        }
        is BrowseCategoryDestination.YouTube -> {
            val paramsQuery = destination.endpoint.params?.let { "?params=${Uri.encode(it)}" }.orEmpty()
            navigate("youtube_browse/${Uri.encode(destination.endpoint.browseId)}$paramsQuery")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodAndGenresScreen(
    navController: NavController,
    viewModel: MoodAndGenresViewModel = hiltViewModel(),
) {
    val localConfiguration = LocalConfiguration.current
    val layoutDirection = LocalLayoutDirection.current
    val itemsPerRow = if (localConfiguration.orientation == ORIENTATION_LANDSCAPE) 3 else 2

    val browseSections by viewModel.browseSections.collectAsStateWithLifecycle()
    val categoryThumbnails by viewModel.categoryThumbnails.collectAsStateWithLifecycle()

    val baseInsets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    val contentPadding = PaddingValues(
        start = baseInsets.calculateStartPadding(layoutDirection),
        end = baseInsets.calculateEndPadding(layoutDirection),
        top = baseInsets.calculateTopPadding() + 8.dp,
        bottom = baseInsets.calculateBottomPadding() + 16.dp,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyColors.Background),
    ) {
        LazyColumn(
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (browseSections == null) {
                item(key = "mood_and_genres_shimmer") {
                    ShimmerHost(
                        modifier = Modifier
                            .animateItem()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(6) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    repeat(itemsPerRow) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(MoodAndGenresButtonHeight)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.onSurface),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (browseSections!!.all { it.items.isEmpty() }) {
                item(key = "mood_and_genres_empty") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    ) {
                        EmptyPlaceholder(
                            icon = R.drawable.search,
                            text = stringResource(R.string.no_results_found),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.reload() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotifyColors.Green,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text(text = stringResource(R.string.retry), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            var colorCounter = 0
            browseSections?.forEachIndexed { index, section ->
                if (section.items.isNotEmpty()) {
                    item(key = "mood_and_genres_section_$index") {
                        Column(
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp),
                        ) {
                            if (section.title.isNotBlank()) {
                                NavigationTitle(
                                    title = section.title,
                                )
                            } else {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            section.items.chunked(itemsPerRow).forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(bottom = 12.dp),
                                ) {
                                    row.forEach { item ->
                                        val cardColor = item.colorHex?.let { Color(it) }
                                            ?: SpotifyCategoryColors[colorCounter % SpotifyCategoryColors.size]
                                        colorCounter++
                                        SpotifyCategoryCard(
                                            title = item.title,
                                            color = cardColor,
                                            thumbnailUrl = categoryThumbnails[item.key] ?: item.thumbnailUrl,
                                            onClick = { navController.navigateToCategory(item.destination) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    repeat(itemsPerRow - row.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.browse_all),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(
                        painterResource(R.drawable.arrow_back),
                        contentDescription = null,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = SpotifyColors.Background,
                scrolledContainerColor = SpotifyColors.Background,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
            ),
        )
    }
}

@Composable
fun SpotifyCategoryCard(
    title: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailUrl: String? = null,
) {
    Box(
        modifier = modifier
            .height(MoodAndGenresButtonHeight)
            .clip(RoundedCornerShape(6.dp))
            .background(color)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 10.dp, end = 64.dp),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 6.dp)
                .size(62.dp)
                .graphicsLayer { rotationZ = 24f }
                .shadow(6.dp, RoundedCornerShape(4.dp))
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.small_icon),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(28.dp),
            )
            if (!thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}

@Composable
fun MoodAndGenresButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SpotifyCategoryCard(
        title = title,
        color = SpotifyCategoryColors[kotlin.math.abs(title.hashCode()) % SpotifyCategoryColors.size],
        onClick = onClick,
        modifier = modifier,
    )
}

val MoodAndGenresButtonHeight = 84.dp
