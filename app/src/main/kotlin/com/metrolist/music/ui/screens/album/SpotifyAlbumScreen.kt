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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.ListThumbnailSize
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.playback.queues.SpotifyPlaylistQueue
import com.metrolist.music.ui.component.DefaultDialog
import com.metrolist.music.ui.component.EmptyPlaceholder
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.ItemThumbnail
import com.metrolist.music.ui.component.ListItem
import com.metrolist.music.ui.component.SpotifyCircularDownloadButton
import com.metrolist.music.ui.component.SpotifyDetailActionRow
import com.metrolist.music.ui.component.SpotifyErrorState
import com.metrolist.music.ui.component.SpotifyLibrarySaveButton
import com.metrolist.music.ui.component.cancelSpotifyPendingDownloads
import com.metrolist.music.ui.component.computeSpotifyTracksDownloadState
import com.metrolist.music.ui.component.isOfflineErrorText
import com.metrolist.music.ui.component.rememberSpotifyHeaderColor
import com.metrolist.music.ui.component.removeCompletedSpotifyDownloads
import com.metrolist.music.ui.component.spotifyHeaderGradient
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.LocalDatabase
import com.metrolist.music.viewmodels.SpotifyAlbumViewModel
import com.metrolist.spotify.SpotifyMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyAlbumScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: SpotifyAlbumViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current

    val album by viewModel.album.collectAsState()
    val tracks by viewModel.tracks.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val isInLibrary by viewModel.isInLibrary.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
    val spotifyMatches by database.getAllSpotifyMatchesFlow().collectAsStateWithLifecycle(initialValue = emptyList())
    val spotifyToYtMap = remember(spotifyMatches) {
        spotifyMatches.associate { it.spotifyId to it.youtubeId }
    }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var resolvingTrackIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showRemoveDownloadDialog by remember { mutableStateOf(false) }

    if (showRemoveDownloadDialog) {
        DefaultDialog(
            onDismiss = { showRemoveDownloadDialog = false },
            content = {
                Text(
                    text = stringResource(R.string.remove_download_playlist_confirm, album?.name.orEmpty()),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            },
            buttons = {
                TextButton(onClick = { showRemoveDownloadDialog = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
                TextButton(
                    onClick = {
                        showRemoveDownloadDialog = false
                        removeCompletedSpotifyDownloads(context, tracks, spotifyToYtMap)
                    },
                ) {
                    Text(text = stringResource(android.R.string.ok))
                }
            },
        )
    }

    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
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

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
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
                        Spacer(modifier = Modifier.height(6.dp))
                        val albumDownloadState = remember(tracks, resolvingTrackIds, spotifyToYtMap, downloads) {
                            computeSpotifyTracksDownloadState(tracks, resolvingTrackIds, spotifyToYtMap, downloads)
                        }
                        val isAlbumQueueShuffled = shuffleModeEnabled && (
                            (queueTitle != null && queueTitle == album?.name) ||
                                (currentSpotifyId != null && tracks.any { it.id == currentSpotifyId })
                            )
                        SpotifyDetailActionRow(
                            shuffleActive = isAlbumQueueShuffled,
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
                                    ),
                                    startShuffled = true,
                                )
                            },
                            leadingActions = {
                                SpotifyLibrarySaveButton(
                                    isSaved = isInLibrary,
                                    onClick = viewModel::toggleLibraryMembership,
                                )
                                SpotifyCircularDownloadButton(
                                    downloadState = albumDownloadState,
                                    onDownloadClick = {
                                        downloadJob?.cancel()
                                        downloadJob = coroutineScope.launch {
                                            try {
                                                tracks.forEach { track ->
                                                    resolvingTrackIds = resolvingTrackIds + track.id
                                                    try {
                                                        val metadata = viewModel.mapper.mapToYouTube(track) ?: return@forEach
                                                        downloadUtil.download(metadata)
                                                    } finally {
                                                        resolvingTrackIds = resolvingTrackIds - track.id
                                                    }
                                                }
                                            } catch (_: CancellationException) {
                                                resolvingTrackIds = emptySet()
                                            } finally {
                                                resolvingTrackIds = emptySet()
                                            }
                                        }
                                    },
                                    onStopClick = {
                                        downloadJob?.cancel()
                                        downloadJob = null
                                        resolvingTrackIds = emptySet()
                                        cancelSpotifyPendingDownloads(context, tracks, spotifyToYtMap, downloads)
                                    },
                                    onRemoveClick = { showRemoveDownloadDialog = true },
                                )
                            },
                        )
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
                    SpotifyErrorState(
                        isOffline = isOfflineErrorText(context, error),
                        onRetry = { viewModel.retry() },
                    )
                }
            }

            if (!isLoading && error == null && tracks.isEmpty()) {
                item(key = "empty") {
                    EmptyPlaceholder(
                        icon = R.drawable.melody_logo_mark,
                        text = stringResource(R.string.spotify_no_tracks),
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }

            itemsIndexed(
                items = tracks,
                key = { index, track -> "track_${track.id}_$index" },
            ) { index, track ->
                val thumbnailUrl = SpotifyMapper.getTrackThumbnail(track)

                val isActive = currentSpotifyId != null && currentSpotifyId == track.id
                val trackDownloadState = if (track.id in resolvingTrackIds) {
                    Download.STATE_DOWNLOADING
                } else {
                    spotifyToYtMap[track.id]?.let { downloads[it]?.state }
                }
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
                    badges = {
                        com.metrolist.music.ui.component.Icon.Download(trackDownloadState)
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
