/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.album

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.ListThumbnailSize
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.playback.queues.SpotifyPlaylistQueue
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.ItemThumbnail
import com.metrolist.music.ui.component.ListItem
import com.metrolist.music.ui.component.SpotifyDetailActionRow
import com.metrolist.music.ui.component.rememberSpotifyHeaderColor
import com.metrolist.music.ui.component.spotifyHeaderGradient
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.LocalDatabase
import com.metrolist.music.viewmodels.SpotifyAlbumViewModel
import com.metrolist.spotify.SpotifyMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyAlbumScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: SpotifyAlbumViewModel = hiltViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current

    val album by viewModel.album.collectAsState()
    val tracks by viewModel.tracks.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()

    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val currentSpotifyId by produceState<String?>(initialValue = null, mediaMetadata?.id) {
        val ytId = mediaMetadata?.id
        value = if (ytId != null) {
            withContext(Dispatchers.IO) { database.getSpotifyMatchByYouTubeId(ytId)?.spotifyId }
        } else {
            null
        }
    }

    val lazyListState = rememberLazyListState()
    val density = LocalDensity.current
    val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val headerScrollThresholdPx = remember(density) { with(density) { 260.dp.roundToPx() } }
    val isScrolledPastHeader by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > headerScrollThresholdPx
        }
    }
    val topAppBarContainerColor by animateColorAsState(
        targetValue = if (isScrolledPastHeader) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
        } else {
            Color.Transparent
        },
        label = "topAppBarContainerColor",
    )
    val topAppBarContentColor by animateColorAsState(
        targetValue = if (isScrolledPastHeader) MaterialTheme.colorScheme.onSurface else Color.White,
        label = "topAppBarContentColor",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                .asPaddingValues(),
        ) {
            item(key = "header") {
                val thumbnailUrl = album?.images
                    ?.firstOrNull { (it.width ?: 0) >= 300 }?.url
                    ?: album?.images?.firstOrNull()?.url
                val headerTint = rememberSpotifyHeaderColor(thumbnailUrl)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(spotifyHeaderGradient(headerTint))
                        .padding(top = systemBarsTopPadding + AppBarHeight + 8.dp, bottom = 8.dp),
                ) {
                    if (thumbnailUrl != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = thumbnailUrl,
                                contentDescription = album?.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(230.dp)
                                    .shadow(16.dp, RoundedCornerShape(4.dp))
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = album?.name ?: "",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = album?.artists?.joinToString { it.name } ?: "",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))

                            val metaInfo = buildList {
                                album?.albumType?.replaceFirstChar { it.uppercase() }?.let { add(it) }
                                album?.releaseDate?.take(4)?.let { add(it) }
                                if (tracks.isNotEmpty()) {
                                    add(pluralStringResource(R.plurals.n_song, tracks.size, tracks.size))
                                }
                            }
                            if (metaInfo.isNotEmpty()) {
                                Text(
                                    text = metaInfo.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpotifyColors.TextSecondary,
                                )
                            }
                        }

                        if (!isLoading && tracks.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(12.dp))
                            SpotifyDetailActionRow(
                                fillMaxWidth = false,
                                contentPadding = PaddingValues(0.dp),
                                onPlayClick = {
                                    val albumId = album?.id ?: return@SpotifyDetailActionRow
                                    if (tracks.isEmpty()) return@SpotifyDetailActionRow
                                    playerConnection.playQueue(
                                        SpotifyPlaylistQueue(
                                            playlistId = "album_$albumId",
                                            initialTracks = tracks,
                                            startIndex = 0,
                                            mapper = viewModel.mapper,
                                            title = album?.name,
                                        )
                                    )
                                },
                                onShuffleClick = {
                                    val albumId = album?.id ?: return@SpotifyDetailActionRow
                                    val shuffled = tracks.shuffled()
                                    if (shuffled.isEmpty()) return@SpotifyDetailActionRow
                                    playerConnection.playQueue(
                                        SpotifyPlaylistQueue(
                                            playlistId = "album_$albumId",
                                            initialTracks = shuffled,
                                            startIndex = 0,
                                            mapper = viewModel.mapper,
                                            title = album?.name,
                                        )
                                    )
                                },
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            if (error != null) {
                item(key = "error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = error ?: "",
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { viewModel.retry() },
                        ) {
                            Text(stringResource(R.string.retry_button))
                        }
                    }
                }
            }

            if (!isLoading && error == null && tracks.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.spotify_no_tracks),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            itemsIndexed(
                items = tracks,
                key = { index, track -> "track_${track.id}_$index" },
            ) { index, track ->
                val thumbnailUrl = SpotifyMapper.getTrackThumbnail(track)

                val isActive = currentSpotifyId != null && currentSpotifyId == track.id
                ListItem(
                    title = track.name,
                    subtitle = if (track.durationMs > 0) {
                        joinByBullet(
                            track.artists.joinToString { it.name },
                            makeTimeString(track.durationMs.toLong()),
                        )
                    } else {
                        track.artists.joinToString { it.name }
                    },
                    isActive = isActive,
                    thumbnailContent = {
                        ItemThumbnail(
                            thumbnailUrl = thumbnailUrl,
                            isActive = isActive,
                            isPlaying = isPlaying,
                            shape = RoundedCornerShape(ThumbnailCornerRadius),
                            modifier = Modifier.size(ListThumbnailSize),
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val albumId = album?.id ?: return@clickable
                            playerConnection.playQueue(
                                SpotifyPlaylistQueue(
                                    playlistId = "album_$albumId",
                                    initialTracks = tracks,
                                    startIndex = index,
                                    mapper = viewModel.mapper,
                                    title = album?.name,
                                )
                            )
                        }
                        .animateItem(),
                )
            }
        }

        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = topAppBarContainerColor,
                navigationIconContentColor = topAppBarContentColor,
                actionIconContentColor = topAppBarContentColor,
                titleContentColor = topAppBarContentColor,
            ),
            title = {
                if (isScrolledPastHeader) {
                    Text(
                        text = album?.name ?: stringResource(R.string.albums),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
        )
    }
}
