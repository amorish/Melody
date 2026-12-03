/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.menu

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalSyncUtils
import com.metrolist.music.R
import com.metrolist.music.constants.AddToPlaylistPosition
import com.metrolist.music.constants.AddToPlaylistPositionKey
import com.metrolist.music.constants.AddToPlaylistSortDescendingKey
import com.metrolist.music.constants.AddToPlaylistSortTypeKey
import com.metrolist.music.constants.PlaylistSortType
import com.metrolist.music.constants.SpotifyUserIdKey
import com.metrolist.music.db.DatabaseDao
import com.metrolist.music.db.entities.Playlist
import com.metrolist.music.playback.SpotifyYouTubeMapper
import com.metrolist.music.ui.component.CreatePlaylistDialog
import com.metrolist.music.ui.component.PlaylistThumbnail
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.PlaylistsViewModel
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.models.SpotifyPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SpotifyTrackLookup(
    val spotifyUri: String? = null,
    val youtubeId: String,
    val title: String,
    val artist: String,
    val durationSec: Int = -1,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistDialog(
    isVisible: Boolean,
    allowSyncing: Boolean = true,
    initialTextFieldValue: String? = null,
    onGetSong: suspend () -> List<String>,
    onGetSongIds: (suspend () -> List<String>)? = null,
    spotifyTracks: List<SpotifyTrackLookup> = emptyList(),
    onDismiss: () -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    if (!isVisible) return

    val context = LocalContext.current
    val database = LocalDatabase.current
    val syncUtils = LocalSyncUtils.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val (addToPlaylistPosition) = rememberEnumPreference(
        AddToPlaylistPositionKey,
        AddToPlaylistPosition.BEGINNING,
    )
    val (sortType, onSortTypeChange) = rememberEnumPreference(
        AddToPlaylistSortTypeKey,
        PlaylistSortType.NAME,
    )
    val (sortDescending, onSortDescendingChange) = rememberPreference(
        AddToPlaylistSortDescendingKey,
        false,
    )
    val spotifyUserId by rememberPreference(SpotifyUserIdKey, "")
    val playlists by viewModel.allPlaylists.collectAsStateWithLifecycle()

    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var songIds by remember { mutableStateOf<List<String>?>(null) }
    var initialLocalIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedLocalIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var spotifyPlaylists by remember { mutableStateOf<List<SpotifyPlaylist>>(emptyList()) }
    var selectedSpotifyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadingSpotify by remember { mutableStateOf(Spotify.isAuthenticated()) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(isVisible) {
        if (Spotify.isAuthenticated()) {
            loadingSpotify = true
            withContext(Dispatchers.IO) {
                Spotify.myPlaylists(limit = 50).onSuccess { paging ->
                    val writable = paging.items.filter { pl ->
                        spotifyUserId.isBlank() || pl.owner?.id.isNullOrBlank() || pl.owner?.id == spotifyUserId
                    }
                    spotifyPlaylists = writable
                }
            }
            loadingSpotify = false
        } else {
            spotifyPlaylists = emptyList()
            loadingSpotify = false
        }
    }

    LaunchedEffect(isVisible, playlists) {
        withContext(Dispatchers.IO) {
            val resolvedIds = songIds ?: (onGetSongIds?.invoke() ?: emptyList()).also {
                if (it.isNotEmpty()) songIds = it
            }
            if (resolvedIds.isNotEmpty()) {
                val existing = playlists
                    .filter { database.playlistDuplicatesBatched(it.id, resolvedIds).isNotEmpty() }
                    .map { it.id }
                    .toSet()
                initialLocalIds = existing
                selectedLocalIds = existing + (selectedLocalIds - initialLocalIds)
            }
        }
    }

    val filteredLocalPlaylists = remember(playlists, searchQuery, sortType, sortDescending) {
        val filtered = if (searchQuery.isBlank()) {
            playlists
        } else {
            playlists.filter { it.playlist.name.contains(searchQuery.trim(), ignoreCase = true) }
        }
        val sorted = when (sortType) {
            PlaylistSortType.CREATE_DATE -> filtered.sortedBy { it.playlist.createdAt }
            PlaylistSortType.NAME -> filtered.sortedBy { it.playlist.name.lowercase() }
            PlaylistSortType.SONG_COUNT -> filtered.sortedBy { it.songCount }
            PlaylistSortType.LAST_UPDATED -> filtered.sortedBy { it.playlist.lastUpdateTime }
        }
        if (sortDescending) sorted.reversed() else sorted
    }

    val filteredSpotifyPlaylists = remember(spotifyPlaylists, searchQuery, sortType, sortDescending) {
        val filtered = if (searchQuery.isBlank()) {
            spotifyPlaylists
        } else {
            spotifyPlaylists.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
        }
        val sorted = when (sortType) {
            PlaylistSortType.NAME -> filtered.sortedBy { it.name.lowercase() }
            PlaylistSortType.SONG_COUNT -> filtered.sortedBy { it.tracks?.total ?: 0 }
            else -> filtered
        }
        if (sortDescending && sortType != PlaylistSortType.CREATE_DATE && sortType != PlaylistSortType.LAST_UPDATED) {
            sorted.reversed()
        } else {
            sorted
        }
    }

    fun commitSelections() {
        if (isSaving) return
        isSaving = true
        coroutineScope.launch {
            var addedCount = 0
            var removedCount = 0
            var spotifyFailed = false

            withContext(Dispatchers.IO) {
                val targetLocalAdds = playlists.filter { it.id in (selectedLocalIds - initialLocalIds) }
                val targetLocalRemovals = playlists.filter { it.id in (initialLocalIds - selectedLocalIds) }

                if (targetLocalAdds.isNotEmpty() || targetLocalRemovals.isNotEmpty()) {
                    val finalSongIds = songIds?.takeIf { it.isNotEmpty() } ?: onGetSong()
                    songIds = finalSongIds

                    targetLocalAdds.forEach { target ->
                        val existingDuplicates = database.playlistDuplicatesBatched(target.id, finalSongIds).toSet()
                        val idsToAdd = finalSongIds.filterNot { it in existingDuplicates }
                        if (idsToAdd.isNotEmpty()) {
                            database.addSongsToPlaylist(
                                target,
                                idsToAdd.map { it to null },
                                prepend = addToPlaylistPosition.prepend,
                            )
                            target.playlist.browseId?.let { browseId ->
                                syncUtils.scheduleAddToPlaylist(browseId, target.id, idsToAdd)
                            }
                            addedCount++
                        }
                    }

                    targetLocalRemovals.forEach { target ->
                        finalSongIds.forEach { sId ->
                            database.playlistSongMaps(sId)
                                .filter { it.playlistId == target.id }
                                .forEach { database.delete(it) }
                        }
                        removedCount++
                    }
                }

                if (selectedSpotifyIds.isNotEmpty()) {
                    val mapper = SpotifyYouTubeMapper(database)
                    val uris = if (spotifyTracks.isNotEmpty()) {
                        spotifyTracks.mapNotNull { entry ->
                            entry.spotifyUri ?: mapper.resolveToSpotifyUri(
                                youtubeId = entry.youtubeId,
                                title = entry.title,
                                artist = entry.artist,
                                durationSec = entry.durationSec,
                            )
                        }
                    } else {
                        val finalSongIds = songIds?.takeIf { it.isNotEmpty() } ?: onGetSong()
                        finalSongIds.mapNotNull { sId ->
                            val songEntity = database.getSongByIdBlocking(sId) ?: return@mapNotNull null
                            mapper.resolveToSpotifyUri(
                                youtubeId = sId,
                                title = songEntity.song.title,
                                artist = songEntity.artists.firstOrNull()?.name.orEmpty(),
                                durationSec = songEntity.song.duration,
                            )
                        }
                    }.distinct()

                    if (uris.isEmpty()) {
                        spotifyFailed = true
                    } else {
                        selectedSpotifyIds.forEach { spId ->
                            Spotify.addTracksToPlaylist(spId, uris)
                                .onSuccess { addedCount++ }
                                .onFailure { spotifyFailed = true }
                        }
                    }
                }
            }

            isSaving = false
            when {
                spotifyFailed && addedCount == 0 -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.spotify_add_to_playlist_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                addedCount > 0 -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.added_to_playlists),
                        Toast.LENGTH_SHORT,
                    ).show()
                    onDismiss()
                }
                removedCount > 0 -> {
                    onDismiss()
                }
                else -> onDismiss()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotifyColors.SurfaceCard,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(SpotifyColors.TextMuted.copy(alpha = 0.55f)),
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 640.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header: Cancel | Save in | New playlist
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(android.R.string.cancel),
                            color = SpotifyColors.TextSecondary,
                            fontSize = 14.sp,
                        )
                    }
                    Text(
                        text = stringResource(R.string.save_in),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        ),
                        color = Color.White,
                    )
                    TextButton(onClick = { showCreatePlaylistDialog = true }) {
                        Text(
                            text = stringResource(R.string.new_playlist),
                            color = SpotifyColors.Green,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }
                }

                // Search bar + Sort button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SpotifyColors.SurfaceElevated)
                            .padding(horizontal = 12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.search),
                            contentDescription = null,
                            tint = SpotifyColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.find_playlist),
                                    color = SpotifyColors.TextSecondary,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = Color.White,
                                    fontSize = 14.sp,
                                ),
                                cursorBrush = SolidColor(SpotifyColors.Green),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = null,
                                tint = SpotifyColors.TextSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { searchQuery = "" },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SpotifyColors.SurfaceElevated)
                                .clickable { showSortMenu = true }
                                .padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.sort),
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            PlaylistSortType.entries.forEach { type ->
                                val labelRes = when (type) {
                                    PlaylistSortType.CREATE_DATE -> R.string.sort_by_create_date
                                    PlaylistSortType.NAME -> R.string.sort_by_name
                                    PlaylistSortType.SONG_COUNT -> R.string.sort_by_song_count
                                    PlaylistSortType.LAST_UPDATED -> R.string.sort_by_last_updated
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(labelRes),
                                            color = if (sortType == type) SpotifyColors.Green else Color.Unspecified,
                                            fontWeight = if (sortType == type) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        if (sortType == type) {
                                            onSortDescendingChange(!sortDescending)
                                        } else {
                                            onSortTypeChange(type)
                                        }
                                        showSortMenu = false
                                    },
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (filteredSpotifyPlaylists.isNotEmpty()) {
                        items(
                            items = filteredSpotifyPlaylists,
                            key = { "sp_${it.id}" },
                        ) { spPlaylist ->
                            val isSelected = spPlaylist.id in selectedSpotifyIds
                            val songCount = spPlaylist.tracks?.total ?: 0
                            val subtitle = buildString {
                                append(stringResource(R.string.playlist_label))
                                if (songCount > 0) {
                                    append(" • ")
                                    append(pluralStringResource(R.plurals.n_song, songCount, songCount))
                                }
                            }
                            SaveInPlaylistRow(
                                title = spPlaylist.name,
                                subtitle = subtitle,
                                thumbnailContent = {
                                    AsyncImage(
                                        model = spPlaylist.images.firstOrNull()?.url,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(SpotifyColors.SurfaceElevated),
                                    )
                                },
                                isSelected = isSelected,
                                onToggle = {
                                    selectedSpotifyIds = if (isSelected) {
                                        selectedSpotifyIds - spPlaylist.id
                                    } else {
                                        selectedSpotifyIds + spPlaylist.id
                                    }
                                },
                            )
                        }
                    } else if (loadingSpotify) {
                        item(key = "sp_loading") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SpotifyColors.Green,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    items(
                        items = filteredLocalPlaylists,
                        key = { "local_${it.id}" },
                    ) { playlist ->
                        val isSelected = playlist.id in selectedLocalIds
                        val subtitle = buildString {
                            append(stringResource(R.string.playlist_label))
                            append(" • ")
                            append(pluralStringResource(R.plurals.n_song, playlist.songCount, playlist.songCount))
                        }
                        SaveInPlaylistRow(
                            title = playlist.playlist.name,
                            subtitle = subtitle,
                            thumbnailContent = {
                                PlaylistThumbnail(
                                    thumbnails = playlist.thumbnails,
                                    size = 50.dp,
                                    placeHolder = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .background(SpotifyColors.SurfaceElevated),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.queue_music),
                                                contentDescription = null,
                                                tint = SpotifyColors.TextSecondary,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                )
                            },
                            isSelected = isSelected,
                            onToggle = {
                                selectedLocalIds = if (isSelected) {
                                    selectedLocalIds - playlist.id
                                } else {
                                    selectedLocalIds + playlist.id
                                }
                            },
                        )
                    }
                }
            }

            // Floating bottom Done pill
            Button(
                onClick = ::commitSelections,
                enabled = !isSaving,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SpotifyColors.Green,
                    contentColor = Color.Black,
                    disabledContainerColor = SpotifyColors.Green.copy(alpha = 0.6f),
                    disabledContentColor = Color.Black,
                ),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.done_button),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            initialTextFieldValue = initialTextFieldValue,
            allowSyncing = allowSyncing,
            onPlaylistCreated = { createdId ->
                selectedLocalIds = selectedLocalIds + createdId
            },
        )
    }
}

@Composable
private fun SaveInPlaylistRow(
    title: String,
    subtitle: String,
    thumbnailContent: @Composable () -> Unit,
    isSelected: Boolean,
    onToggle: () -> Unit,
) {
    val circleColor by animateColorAsState(
        targetValue = if (isSelected) SpotifyColors.Green else Color.Transparent,
        label = "saveInCheckColor",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        thumbnailContent()
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SpotifyColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(circleColor)
                .then(
                    if (!isSelected) {
                        Modifier.border(1.5.dp, SpotifyColors.TextSecondary, CircleShape)
                    } else {
                        Modifier
                    }
                ),
        ) {
            if (isSelected) {
                Icon(
                    painter = painterResource(R.drawable.check),
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

internal const val MAX_PLAYLIST_DUPLICATES_BATCH_SIZE = 500

internal suspend fun DatabaseDao.playlistDuplicatesBatched(
    playlistId: String,
    songIds: List<String>,
): List<String> =
    if (songIds.size <= MAX_PLAYLIST_DUPLICATES_BATCH_SIZE) {
        playlistDuplicates(playlistId, songIds)
    } else {
        songIds
            .distinct()
            .chunked(MAX_PLAYLIST_DUPLICATES_BATCH_SIZE)
            .flatMap { playlistDuplicates(playlistId, it) }
    }
