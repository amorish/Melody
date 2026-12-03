/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.menu

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.EnableQobuzKey
import com.metrolist.music.constants.ListItemHeight
import com.metrolist.music.constants.ListThumbnailSize
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.playback.ExoDownloadService
import com.metrolist.music.playback.SpotifyYouTubeMapper
import com.metrolist.music.ui.component.ListDialog
import com.metrolist.music.ui.component.LocalBottomSheetPageState
import com.metrolist.music.ui.component.Material3MenuGroup
import com.metrolist.music.ui.component.Material3MenuItemData
import com.metrolist.music.ui.component.NewAction
import com.metrolist.music.ui.component.NewActionGrid
import com.metrolist.music.ui.component.YouTubeMatchDialog
import com.metrolist.music.ui.utils.ShowMediaInfo
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberPreference
import com.metrolist.spotify.SpotifyMapper
import com.metrolist.spotify.models.SpotifyTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Context menu for Spotify tracks that haven't been resolved to a Room [Song] yet.
 * Provides quick grid actions (play next, add to queue, share, download, details,
 * add to Spotify playlist) and list actions (change YouTube match, view artist,
 * remove from playlist).
 *
 * @param onRemoveFromPlaylist When non-null, shows a "Remove from playlist" action.
 *   The callback is invoked when the user confirms removal.
 */
@Composable
fun SpotifyTrackMenu(
    track: SpotifyTrack,
    mapper: SpotifyYouTubeMapper,
    onDismiss: () -> Unit,
    navController: NavController? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val downloadUtil = LocalDownloadUtil.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val coroutineScope = rememberCoroutineScope()

    var showYouTubeMatchDialog by rememberSaveable { mutableStateOf(false) }
    var showAddToPlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }
    var isResolvingAction by rememberSaveable { mutableStateOf(false) }

    val qobuzEnabled by rememberPreference(EnableQobuzKey, defaultValue = false)
    val isGuest = listenTogetherManager?.isInRoom == true && !listenTogetherManager.isHost

    fun resolveAndNavigateToArtist(artistName: String) {
        coroutineScope.launch {
            val ytArtistId = withContext(Dispatchers.IO) {
                runCatching {
                    YouTube.search(artistName, YouTube.SearchFilter.FILTER_ARTIST)
                        .getOrNull()
                        ?.items
                        ?.firstOrNull { it is ArtistItem }
                        ?.id
                }.getOrNull()
            }
            if (ytArtistId != null) {
                navController?.navigate("artist/$ytArtistId")
                onDismiss()
            } else {
                Toast.makeText(
                    context,
                    context.getString(R.string.spotify_no_tracks),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    if (showSelectArtistDialog) {
        ListDialog(
            onDismiss = { showSelectArtistDialog = false },
        ) {
            items(track.artists) { artist ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(ListItemHeight)
                        .clickable {
                            showSelectArtistDialog = false
                            resolveAndNavigateToArtist(artist.name)
                        }
                        .padding(horizontal = 12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillParentMaxWidth()
                            .height(ListItemHeight)
                            .padding(horizontal = 24.dp),
                    ) {
                        Text(
                            text = artist.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    val currentMatch by produceState<com.metrolist.music.db.entities.SpotifyMatchEntity?>(
        initialValue = null,
        track.id,
    ) {
        withContext(Dispatchers.IO) {
            value = database.getSpotifyMatch(track.id)
        }
    }

    val matchedYoutubeId = currentMatch?.youtubeId
    val downloadFlow = remember(matchedYoutubeId) {
        if (matchedYoutubeId != null) {
            downloadUtil.getDownload(matchedYoutubeId)
        } else {
            flowOf(null)
        }
    }
    val download by downloadFlow.collectAsStateWithLifecycle(initialValue = null)

    if (showYouTubeMatchDialog) {
        YouTubeMatchDialog(
            currentYouTubeId = matchedYoutubeId,
            onConfirm = { result ->
                coroutineScope.launch(Dispatchers.IO) {
                    mapper.overrideMatch(
                        spotifyId = track.id,
                        youtubeId = result.videoId,
                        title = result.title,
                        artist = result.artist,
                    )
                }
            },
            onDismiss = { showYouTubeMatchDialog = false },
        )
    }

    val thumbnailUrl = SpotifyMapper.getTrackThumbnail(track)

    ListItem(
        headlineContent = {
            Text(
                text = track.name,
                modifier = Modifier.basicMarquee(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = joinByBullet(
                    track.artists.joinToString { it.name },
                    makeTimeString(track.durationMs.toLong()),
                ),
            )
        },
        leadingContent = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(ListThumbnailSize)
                    .clip(RoundedCornerShape(ThumbnailCornerRadius)),
            ) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                )
            }
        },
    )

    HorizontalDivider()

    Spacer(modifier = Modifier.height(12.dp))

    LazyColumn(
        contentPadding = PaddingValues(
            start = 0.dp,
            top = 0.dp,
            end = 0.dp,
            bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        item {
            val downloadAction = when (download?.state) {
                Download.STATE_COMPLETED -> NewAction(
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.offline),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    text = stringResource(R.string.remove_download),
                    onClick = {
                        matchedYoutubeId?.let { id ->
                            DownloadService.sendRemoveDownload(
                                context,
                                ExoDownloadService::class.java,
                                id,
                                false,
                            )
                        }
                    },
                )

                Download.STATE_QUEUED, Download.STATE_DOWNLOADING -> NewAction(
                    icon = {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                        )
                    },
                    text = stringResource(R.string.downloading),
                    onClick = {
                        matchedYoutubeId?.let { id ->
                            DownloadService.sendRemoveDownload(
                                context,
                                ExoDownloadService::class.java,
                                id,
                                false,
                            )
                        }
                    },
                )

                else -> NewAction(
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.download),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    text = stringResource(R.string.action_download),
                    onClick = {
                        if (!isResolvingAction) {
                            isResolvingAction = true
                            coroutineScope.launch {
                                try {
                                    val metadata = withContext(Dispatchers.IO) {
                                        mapper.mapToYouTube(track)
                                    }
                                    if (metadata != null) {
                                        downloadUtil.download(metadata)
                                        onDismiss()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.spotify_no_tracks),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                } finally {
                                    isResolvingAction = false
                                }
                            }
                        }
                    },
                )
            }

            val detailsAction = NewAction(
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.info),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                text = stringResource(R.string.details),
                onClick = {
                    if (matchedYoutubeId != null) {
                        onDismiss()
                        bottomSheetPageState.show {
                            ShowMediaInfo(matchedYoutubeId)
                        }
                    } else if (!isResolvingAction) {
                        isResolvingAction = true
                        coroutineScope.launch {
                            try {
                                val metadata = withContext(Dispatchers.IO) {
                                    mapper.mapToYouTube(track)
                                }
                                if (metadata != null) {
                                    onDismiss()
                                    bottomSheetPageState.show {
                                        ShowMediaInfo(metadata.id)
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.spotify_no_tracks),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            } finally {
                                isResolvingAction = false
                            }
                        }
                    }
                },
            )

            NewActionGrid(
                actions = listOfNotNull(
                    if (!isGuest) {
                        NewAction(
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.playlist_play),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = stringResource(R.string.play_next),
                            onClick = {
                                if (!isResolvingAction) {
                                    isResolvingAction = true
                                    coroutineScope.launch {
                                        try {
                                            val mediaItem = withContext(Dispatchers.IO) {
                                                mapper.resolveToMediaItem(track)
                                            }
                                            if (mediaItem != null) {
                                                playerConnection.playNext(mediaItem)
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.added_to_play_next),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                                onDismiss()
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.spotify_no_tracks),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        } finally {
                                            isResolvingAction = false
                                        }
                                    }
                                }
                            },
                        )
                    } else null,
                    if (!isGuest) {
                        NewAction(
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.add_to_queue),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = stringResource(R.string.add_to_queue),
                            onClick = {
                                if (!isResolvingAction) {
                                    isResolvingAction = true
                                    coroutineScope.launch {
                                        try {
                                            val mediaItem = withContext(Dispatchers.IO) {
                                                mapper.resolveToMediaItem(track)
                                            }
                                            if (mediaItem != null) {
                                                playerConnection.addToQueue(mediaItem)
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.added_to_queue),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                                onDismiss()
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.spotify_no_tracks),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        } finally {
                                            isResolvingAction = false
                                        }
                                    }
                                }
                            },
                        )
                    } else null,
                    NewAction(
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.share),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        text = stringResource(R.string.share),
                        onClick = {
                            val shareUrl = "https://open.spotify.com/track/${track.id}"
                            val intent = Intent().apply {
                                action = Intent.ACTION_SEND
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareUrl)
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                            onDismiss()
                        },
                    ),
                    downloadAction,
                    detailsAction,
                    NewAction(
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.playlist_add),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        text = stringResource(R.string.add_to_playlist),
                        onClick = { showAddToPlaylistDialog = true },
                    ),
                ),
                columns = if (isGuest) 2 else 3,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
            )
        }

        val listItems = buildList {
            if (!qobuzEnabled) {
                add(
                    Material3MenuItemData(
                        title = { Text(text = stringResource(R.string.change_youtube_version)) },
                        description = { Text(text = stringResource(R.string.change_youtube_version_desc)) },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.link),
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            showYouTubeMatchDialog = true
                        },
                    ),
                )
            }
            if (navController != null && track.artists.isNotEmpty()) {
                add(
                    Material3MenuItemData(
                        title = { Text(text = stringResource(R.string.view_artist)) },
                        description = { Text(text = track.artists.joinToString { it.name }) },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.artist),
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            if (track.artists.size == 1) {
                                resolveAndNavigateToArtist(track.artists[0].name)
                            } else {
                                showSelectArtistDialog = true
                            }
                        },
                    ),
                )
            }
            if (onRemoveFromPlaylist != null) {
                add(
                    Material3MenuItemData(
                        title = { Text(text = stringResource(R.string.spotify_remove_from_playlist)) },
                        description = { Text(text = stringResource(R.string.spotify_remove_from_playlist_desc)) },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.hide_song),
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            onDismiss()
                            onRemoveFromPlaylist()
                        },
                    ),
                )
            }
        }

        if (listItems.isNotEmpty()) {
            item {
                Material3MenuGroup(items = listItems)
            }
        }
    }

    AddToPlaylistDialog(
        isVisible = showAddToPlaylistDialog,
        onGetSong = {
            val metadata = mapper.mapToYouTube(track)
            if (metadata != null) {
                database.withTransaction {
                    insert(metadata)
                }
                listOf(metadata.id)
            } else {
                emptyList()
            }
        },
        onGetSongIds = {
            listOfNotNull(matchedYoutubeId)
        },
        spotifyTracks = listOf(
            SpotifyTrackLookup(
                spotifyUri = track.uri ?: "spotify:track:${track.id}",
                youtubeId = matchedYoutubeId ?: "",
                title = track.name,
                artist = track.artists.firstOrNull()?.name ?: "",
                durationSec = track.durationMs / 1000,
            ),
        ),
        onDismiss = { showAddToPlaylistDialog = false },
    )
}
