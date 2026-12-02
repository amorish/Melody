/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.R
import com.metrolist.music.constants.CONTENT_TYPE_HEADER
import com.metrolist.music.constants.CONTENT_TYPE_PLAYLIST
import com.metrolist.music.constants.LibraryViewType
import com.metrolist.music.constants.PlaylistSortDescendingKey
import com.metrolist.music.constants.PlaylistSortType
import com.metrolist.music.constants.PlaylistSortTypeKey
import com.metrolist.music.constants.ShowCachedPlaylistKey
import com.metrolist.music.constants.ShowDownloadedPlaylistKey
import com.metrolist.music.constants.ShowLikedPlaylistKey
import com.metrolist.music.constants.HideYtmLikedSongsKey
import com.metrolist.music.constants.SpotifySyncLikesKey
import com.metrolist.music.constants.ShowTopPlaylistKey
import com.metrolist.music.constants.ShowUploadedPlaylistKey
import com.metrolist.music.constants.YtmSyncKey
import com.metrolist.music.db.entities.Playlist
import com.metrolist.music.db.entities.PlaylistEntity
import com.metrolist.music.extensions.matchesNormalizedQuery
import com.metrolist.music.extensions.normalizeForSearch
import com.metrolist.music.extensions.reversed
import com.metrolist.music.ui.component.CreatePlaylistDialog
import com.metrolist.music.ui.component.HideOnScrollFAB
import com.metrolist.music.ui.component.LibrarySearchEmptyPlaceholder
import com.metrolist.music.ui.component.LibrarySortAndSearchBar
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.PlaylistDownloadBadge
import com.metrolist.music.ui.component.SpotifyLibraryGridItem
import com.metrolist.music.ui.component.SpotifyLibraryListItem
import com.metrolist.music.ui.component.SpotifyLibraryPlaceholderType
import com.metrolist.music.ui.component.rememberPinnedSpeedDialIds
import com.metrolist.music.ui.menu.PlaylistMenu
import com.metrolist.music.ui.menu.SpotifyPlaylistMenu
import com.metrolist.music.ui.menu.YouTubePlaylistMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.LibraryPlaylistsViewModel
import com.metrolist.music.viewmodels.SpotifyViewModel
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.spotify.SpotifyMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.UUID

private data class VisiblePlaylistItem(
    val key: String,
    val playlist: Playlist,
    val autoPlaylist: Boolean,
    val placeholderType: SpotifyLibraryPlaceholderType = SpotifyLibraryPlaceholderType.PLAYLIST,
    val route: String? = null,
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibraryPlaylistsScreen(
    navController: NavController,
    filterContent: @Composable () -> Unit,
    viewType: LibraryViewType,
    onViewTypeChange: (LibraryViewType) -> Unit,
    viewModel: LibraryPlaylistsViewModel = hiltViewModel(),
    spotifyViewModel: SpotifyViewModel = hiltViewModel(),
    initialTextFieldValue: String? = null,
    allowSyncing: Boolean = true,
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val coroutineScope = rememberCoroutineScope()

    val (sortType, onSortTypeChange) = rememberEnumPreference(
        PlaylistSortTypeKey,
        PlaylistSortType.CREATE_DATE
    )
    val (sortDescending, onSortDescendingChange) = rememberPreference(
        PlaylistSortDescendingKey,
        true
    )

    val playlists by viewModel.allPlaylists.collectAsState()

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    val searchQuery by viewModel.searchQuery.collectAsState()
    val normalizedQuery = remember(searchQuery) { searchQuery.normalizeForSearch() }
    val filteredPlaylists = remember(playlists, normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            playlists
        } else {
            playlists.filter { playlist ->
                matchesNormalizedQuery(normalizedQuery, playlist.playlist.name)
            }
        }
    }

    val topSize by viewModel.topValue.collectAsState(initial = 50)

    // Spotify integration - when active, Spotify is the PRIMARY source
    val isSpotifyActive by spotifyViewModel.isSpotifyActive.collectAsState()
    // Faithful hierarchical view: folders + only the playlists at the library
    // root. Playlists nested in folders are reachable via SpotifyFolderScreen.
    val spotifyFolders by spotifyViewModel.spotifyRootFolders.collectAsState()
    val spotifyRootPlaylists by spotifyViewModel.spotifyRootPlaylists.collectAsState()
    val allSpotifyPlaylists by spotifyViewModel.spotifyPlaylists.collectAsState()
    val spotifyPlaylists = remember(spotifyFolders, spotifyRootPlaylists, allSpotifyPlaylists) {
        if (spotifyFolders.isEmpty() && spotifyRootPlaylists.isEmpty()) {
            allSpotifyPlaylists
        } else {
            spotifyRootPlaylists
        }
    }
    val spotifyLikedSongsTotal by spotifyViewModel.likedSongsTotal.collectAsState()
    val isUsingFallback by spotifyViewModel.isUsingFallback.collectAsState()
    val needsSpotifyReLogin by spotifyViewModel.needsReLogin.collectAsState()

    val pinnedIds = rememberPinnedSpeedDialIds()
    val likedSongsTitle = stringResource(R.string.liked_songs_title)
    val playlistLabel = stringResource(R.string.playlist_label)
    val locale = LocalLocale.current.platformLocale
    val collator = remember(locale) {
        Collator.getInstance(locale).apply {
            strength = Collator.PRIMARY
        }
    }
    val showSpotifyLikedSongs = isSpotifyActive && spotifyLikedSongsTotal > 0 &&
        matchesNormalizedQuery(normalizedQuery, likedSongsTitle)
    val filteredSpotifyFolders = remember(spotifyFolders, normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            spotifyFolders
        } else {
            spotifyFolders.filter { matchesNormalizedQuery(normalizedQuery, it.name) }
        }
    }
    val filteredSpotifyPlaylists = remember(
        spotifyPlaylists,
        normalizedQuery,
        sortType,
        sortDescending,
        pinnedIds,
        collator,
    ) {
        val matched = if (normalizedQuery.isBlank()) {
            spotifyPlaylists
        } else {
            spotifyPlaylists.filter { pl ->
                matchesNormalizedQuery(
                    normalizedQuery,
                    pl.name,
                    pl.owner?.displayName.orEmpty(),
                )
            }
        }
        val sorted = when (sortType) {
            PlaylistSortType.NAME -> matched.sortedWith(compareBy(collator) { it.name }).reversed(sortDescending)
            PlaylistSortType.SONG_COUNT -> matched.sortedBy { it.tracks?.total ?: 0 }.reversed(sortDescending)
            else -> if (sortDescending) matched else matched.reversed()
        }
        val (pinned, unpinned) = sorted.partition { "spotify:${it.id}" in pinnedIds }
        pinned + unpinned
    }

    LaunchedEffect(isSpotifyActive) {
        if (isSpotifyActive) {
            spotifyViewModel.loadAll()
        }
    }

    val likedPlaylist =
        Playlist(
            playlist = PlaylistEntity(
                id = UUID.randomUUID().toString(),
                name = stringResource(R.string.liked)
            ),
            songCount = 0,
            songThumbnails = emptyList(),
        )

    val downloadPlaylist =
        Playlist(
            playlist = PlaylistEntity(
                id = UUID.randomUUID().toString(),
                name = stringResource(R.string.offline)
            ),
            songCount = 0,
            songThumbnails = emptyList(),
        )

    val topPlaylist =
        Playlist(
            playlist = PlaylistEntity(
                id = UUID.randomUUID().toString(),
                name = stringResource(R.string.my_top) + " $topSize"
            ),
            songCount = 0,
            songThumbnails = emptyList(),
        )


    val uploadedPlaylist =
        Playlist(
            playlist = PlaylistEntity(
                id = UUID.randomUUID().toString(),
                name = stringResource(R.string.uploaded_playlist)
            ),
            songCount = 0,
            songThumbnails = emptyList(),
        )

    val cachedPlaylist =
        Playlist(
            playlist = PlaylistEntity(
                id = UUID.randomUUID().toString(),
                name = stringResource(R.string.cached_playlist)
            ),
            songCount = 0,
            songThumbnails = emptyList(),
        )

    val (showLiked) = rememberPreference(ShowLikedPlaylistKey, true)
    val (spotifySyncLikes) = rememberPreference(SpotifySyncLikesKey, false)
    val (hideYtmLikedSongs) = rememberPreference(HideYtmLikedSongsKey, true)
    val hideYtmLiked = spotifySyncLikes && hideYtmLikedSongs
    val (showDownloaded) = rememberPreference(ShowDownloadedPlaylistKey, true)
    val (showTop) = rememberPreference(ShowTopPlaylistKey, true)
    val (showUploaded) = rememberPreference(ShowUploadedPlaylistKey, true)
    val (showCached) = rememberPreference(ShowCachedPlaylistKey, true)
    val showLikedPlaylist = showLiked && !hideYtmLiked && matchesNormalizedQuery(normalizedQuery, likedPlaylist.playlist.name)
    val showDownloadedPlaylist =
        showDownloaded && matchesNormalizedQuery(normalizedQuery, downloadPlaylist.playlist.name)
    val showCachedPlaylists = showCached && matchesNormalizedQuery(normalizedQuery, cachedPlaylist.playlist.name)
    val showTopPlaylists = showTop && matchesNormalizedQuery(normalizedQuery, topPlaylist.playlist.name)
    val showUploadedPlaylists =
        showUploaded && matchesNormalizedQuery(normalizedQuery, uploadedPlaylist.playlist.name)

    val visibleResults = remember(
        filteredPlaylists,
        showLikedPlaylist,
        showDownloadedPlaylist,
        showCachedPlaylists,
        showTopPlaylists,
        showUploadedPlaylists,
        topSize,
    ) {
        buildList {
            if (showLikedPlaylist) {
                add(
                    VisiblePlaylistItem(
                        key = "likedPlaylist",
                        playlist = likedPlaylist,
                        autoPlaylist = true,
                        placeholderType = SpotifyLibraryPlaceholderType.LIKED,
                        route = "auto_playlist/liked",
                    ),
                )
            }
            if (showDownloadedPlaylist) {
                add(
                    VisiblePlaylistItem(
                        key = "downloadedPlaylist",
                        playlist = downloadPlaylist,
                        autoPlaylist = true,
                        placeholderType = SpotifyLibraryPlaceholderType.DOWNLOADED,
                        route = "auto_playlist/downloaded",
                    ),
                )
            }
            if (showCachedPlaylists) {
                add(
                    VisiblePlaylistItem(
                        key = "cachedPlaylist",
                        playlist = cachedPlaylist,
                        autoPlaylist = true,
                        placeholderType = SpotifyLibraryPlaceholderType.CACHED,
                        route = "cache_playlist/cached",
                    ),
                )
            }
            if (showTopPlaylists) {
                add(
                    VisiblePlaylistItem(
                        key = "TopPlaylist",
                        playlist = topPlaylist,
                        autoPlaylist = true,
                        placeholderType = SpotifyLibraryPlaceholderType.TOP,
                        route = "top_playlist/$topSize",
                    ),
                )
            }
            if (showUploadedPlaylists) {
                add(
                    VisiblePlaylistItem(
                        key = "uploadedPlaylist",
                        playlist = uploadedPlaylist,
                        autoPlaylist = true,
                        placeholderType = SpotifyLibraryPlaceholderType.UPLOADED,
                        route = "auto_playlist/uploaded",
                    ),
                )
            }

            filteredPlaylists
                .distinctBy { it.id }
                .forEach { playlist ->
                    add(
                        VisiblePlaylistItem(
                            key = playlist.id,
                            playlist = playlist,
                            autoPlaylist = false,
                        ),
                    )
                }
        }
    }

    val lazyListState = rememberLazyListState()
    val lazyGridState = rememberLazyGridState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop =
        backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

    val (ytmSync) = rememberPreference(YtmSyncKey, true)

    LaunchedEffect(Unit) {
        if (ytmSync) {
            withContext(Dispatchers.IO) {
                viewModel.sync()
            }
        }
    }

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            when (viewType) {
                LibraryViewType.LIST -> lazyListState.animateScrollToItem(0)
                LibraryViewType.GRID -> lazyGridState.animateScrollToItem(0)
            }
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            initialTextFieldValue = initialTextFieldValue,
            allowSyncing = allowSyncing,
            onPlaylistCreated = { playlistId ->
                showCreatePlaylistDialog = false
                navController.navigate("local_playlist/$playlistId")
            }
        )
    }

    val headerContent: @Composable (Modifier) -> Unit = { headerModifier ->
        LibrarySortAndSearchBar(
            sortType = sortType,
            sortDescending = sortDescending,
            onSortTypeChange = onSortTypeChange,
            onSortDescendingChange = onSortDescendingChange,
            sortTypeText = { type ->
                when (type) {
                    PlaylistSortType.CREATE_DATE -> R.string.sort_by_create_date
                    PlaylistSortType.NAME -> R.string.sort_by_name
                    PlaylistSortType.SONG_COUNT -> R.string.sort_by_song_count
                    PlaylistSortType.LAST_UPDATED -> R.string.sort_by_last_updated
                }
            },
            viewType = viewType,
            onViewTypeChange = onViewTypeChange,
            isSearchActive = isSearchActive,
            searchQuery = searchQuery,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSearchOpen = { isSearchActive = true },
            onSearchClose = {
                isSearchActive = false
                viewModel.updateSearchQuery("")
            },
            keyboardController = keyboardController,
            modifier = headerModifier,
        )
    }

    val isCompletelyEmpty = visibleResults.isEmpty() &&
        !showSpotifyLikedSongs &&
        (!isSpotifyActive || (filteredSpotifyFolders.isEmpty() && filteredSpotifyPlaylists.isEmpty()))

    val showPlaylistMenu: (Playlist) -> Unit = { playlist ->
        menuState.show {
            if (playlist.playlist.isEditable || playlist.songCount != 0) {
                PlaylistMenu(
                    playlist = playlist,
                    coroutineScope = coroutineScope,
                    onDismiss = menuState::dismiss,
                )
            } else {
                playlist.playlist.browseId?.let { browseId ->
                    YouTubePlaylistMenu(
                        playlist = PlaylistItem(
                            id = browseId,
                            title = playlist.playlist.name,
                            author = null,
                            songCountText = null,
                            thumbnail = playlist.thumbnails.getOrNull(0) ?: "",
                            playEndpoint = WatchEndpoint(
                                playlistId = browseId,
                                params = playlist.playlist.playEndpointParams,
                            ),
                            shuffleEndpoint = WatchEndpoint(
                                playlistId = browseId,
                                params = playlist.playlist.shuffleEndpointParams,
                            ),
                            radioEndpoint = WatchEndpoint(
                                playlistId = "RDAMPL$browseId",
                                params = playlist.playlist.radioEndpointParams,
                            ),
                            isEditable = false,
                        ),
                        coroutineScope = coroutineScope,
                        onDismiss = menuState::dismiss,
                    )
                }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        when (viewType) {
            LibraryViewType.LIST -> {
                LazyColumn(
                    state = lazyListState,
                    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
                ) {
                    item(
                        key = "filter",
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            filterContent()
                        }
                    }

                    item(
                        key = "header",
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        headerContent(Modifier.padding(horizontal = 16.dp))
                    }

                    if (isCompletelyEmpty) {
                        item(key = "empty_placeholder") {
                            if (searchQuery.isNotBlank()) {
                                LibrarySearchEmptyPlaceholder(modifier = Modifier.animateItem())
                            } else {
                                LibrarySearchEmptyPlaceholder(
                                    modifier = Modifier.animateItem(),
                                    icon = R.drawable.playlist_play,
                                    text = stringResource(R.string.library_playlist_empty),
                                )
                            }
                        }
                    }

                    items(
                        items = visibleResults,
                        key = { it.key },
                        contentType = { CONTENT_TYPE_PLAYLIST },
                    ) { item ->
                        if (item.autoPlaylist) {
                            SpotifyLibraryListItem(
                                title = item.playlist.playlist.name,
                                subtitle = playlistLabel,
                                thumbnails = emptyList(),
                                placeholderType = item.placeholderType,
                                titleColor = if (item.placeholderType == SpotifyLibraryPlaceholderType.LIKED) {
                                    SpotifyColors.Green
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        item.route?.let(navController::navigate)
                                    }
                                    .animateItem(),
                            )
                        } else {
                            val pl = item.playlist
                            val songCount = if (pl.songCount == 0 && pl.playlist.remoteSongCount != null) {
                                pl.playlist.remoteSongCount
                            } else {
                                pl.songCount
                            }
                            val subtitle = joinByBullet(
                                playlistLabel,
                                pluralStringResource(R.plurals.n_song, songCount, songCount),
                            )
                            SpotifyLibraryListItem(
                                title = pl.playlist.name,
                                subtitle = subtitle,
                                thumbnails = pl.thumbnails,
                                isPinned = pl.id in pinnedIds,
                                leadingBadge = { PlaylistDownloadBadge(pl.id) },
                                trailingContent = {
                                    IconButton(onClick = { showPlaylistMenu(pl) }) {
                                        Icon(
                                            painter = painterResource(R.drawable.more_vert),
                                            contentDescription = null,
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (!pl.playlist.isEditable && pl.songCount == 0 && pl.playlist.browseId != null) {
                                                navController.navigate("online_playlist/${pl.playlist.browseId}")
                                            } else {
                                                navController.navigate("local_playlist/${pl.id}")
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showPlaylistMenu(pl)
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }

                    // Spotify session expired banner
                    if (needsSpotifyReLogin) {
                        item(key = "spotify_relogin_banner") {
                            androidx.compose.material3.Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = androidx.compose.material3.CardDefaults.cardColors(
                                    containerColor = SpotifyColors.SurfaceElevated,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painterResource(R.drawable.spotify),
                                        contentDescription = null,
                                        tint = SpotifyColors.Green,
                                    )
                                    Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                                    Text(
                                        text = stringResource(R.string.spotify_session_expired),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SpotifyColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    androidx.compose.material3.TextButton(
                                        onClick = {
                                            navController.navigate("settings/spotify/login")
                                        },
                                    ) {
                                        Text(
                                            text = stringResource(R.string.spotify_relogin),
                                            color = SpotifyColors.Green,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Spotify playlists failed to load banner
                    if (isSpotifyActive && !needsSpotifyReLogin && isUsingFallback && spotifyPlaylists.isEmpty()) {
                        item(key = "spotify_load_error_banner") {
                            androidx.compose.material3.Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = androidx.compose.material3.CardDefaults.cardColors(
                                    containerColor = SpotifyColors.SurfaceElevated,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painterResource(R.drawable.spotify),
                                        contentDescription = null,
                                        tint = SpotifyColors.Green,
                                    )
                                    Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                                    Text(
                                        text = stringResource(R.string.spotify_playlists_load_error),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SpotifyColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    androidx.compose.material3.TextButton(
                                        onClick = { spotifyViewModel.loadPlaylists() },
                                    ) {
                                        Text(
                                            text = stringResource(R.string.retry),
                                            color = SpotifyColors.Green,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Spotify Liked Songs as a special playlist entry
                    if (showSpotifyLikedSongs) {
                        item(key = "spotify_liked_songs") {
                            val likedSongsSubtitle = joinByBullet(
                                playlistLabel,
                                pluralStringResource(R.plurals.n_song, spotifyLikedSongsTotal, spotifyLikedSongsTotal),
                            )
                            SpotifyLibraryListItem(
                                title = likedSongsTitle,
                                subtitle = likedSongsSubtitle,
                                thumbnails = emptyList(),
                                placeholderType = SpotifyLibraryPlaceholderType.LIKED,
                                titleColor = SpotifyColors.Green,
                                isPinned = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            navController.navigate("spotify_liked_songs")
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuState.show {
                                                SpotifyPlaylistMenu(
                                                    spotifyId = "spotify:liked_songs",
                                                    title = likedSongsTitle,
                                                    onNavigate = { navController.navigate("spotify_liked_songs") },
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }

                    // Spotify folders rendered above playlists, mirroring the user's
                    // organization. Tapping a folder opens its contents in a dedicated
                    // screen instead of inlining them here, so the root view stays
                    // close to what the user sees on Spotify itself (issue #78).
                    if (isSpotifyActive && filteredSpotifyFolders.isNotEmpty()) {
                        items(
                            items = filteredSpotifyFolders,
                            key = { "spotify_folder_${it.uri}" },
                            contentType = { CONTENT_TYPE_PLAYLIST },
                        ) { folder ->
                            val encodedUri = java.net.URLEncoder.encode(folder.uri, Charsets.UTF_8.name())
                            val encodedName = java.net.URLEncoder.encode(folder.name, Charsets.UTF_8.name())
                            SpotifyLibraryListItem(
                                title = folder.name,
                                subtitle = folder.totalChildren.takeIf { it > 0 }?.let {
                                    pluralStringResource(R.plurals.n_playlist, it, it)
                                },
                                thumbnails = emptyList(),
                                placeholderType = SpotifyLibraryPlaceholderType.FOLDER,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        navController.navigate("spotify_folder/$encodedUri?name=$encodedName")
                                    }
                                    .animateItem(),
                            )
                        }
                    }

                    // Spotify playlists rendered as regular playlist items
                    if (isSpotifyActive && filteredSpotifyPlaylists.isNotEmpty()) {
                        items(
                            items = filteredSpotifyPlaylists,
                            key = { "spotify_${it.id}" },
                            contentType = { CONTENT_TYPE_PLAYLIST },
                        ) { spotifyPlaylist ->
                            val thumbnailUrl = SpotifyMapper.getPlaylistThumbnail(spotifyPlaylist)
                            val totalTracks = spotifyPlaylist.tracks?.total ?: 0
                            val ownerOrCount = spotifyPlaylist.owner?.displayName?.takeIf { it.isNotBlank() }
                                ?: totalTracks.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.n_song, it, it) }
                            val subtitle = joinByBullet(playlistLabel, ownerOrCount)
                            SpotifyLibraryListItem(
                                title = spotifyPlaylist.name,
                                subtitle = subtitle,
                                thumbnails = listOfNotNull(thumbnailUrl),
                                isPinned = "spotify:${spotifyPlaylist.id}" in pinnedIds,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            navController.navigate("spotify_playlist/${spotifyPlaylist.id}")
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuState.show {
                                                SpotifyPlaylistMenu(
                                                    playlist = spotifyPlaylist,
                                                    onNavigate = { navController.navigate("spotify_playlist/${spotifyPlaylist.id}") },
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }
                }

                HideOnScrollFAB(
                    lazyListState = lazyListState,
                    icon = R.drawable.add,
                    onClick = {
                        showCreatePlaylistDialog = true
                    },
                )
            }

            LibraryViewType.GRID -> {
                LazyVerticalGrid(
                    state = lazyGridState,
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) {
                    item(
                        key = "filter",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        filterContent()
                    }

                    item(
                        key = "header",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        headerContent(Modifier)
                    }

                    if (isCompletelyEmpty) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            if (searchQuery.isNotBlank()) {
                                LibrarySearchEmptyPlaceholder(modifier = Modifier.animateItem())
                            } else {
                                LibrarySearchEmptyPlaceholder(
                                    modifier = Modifier.animateItem(),
                                    icon = R.drawable.playlist_play,
                                    text = stringResource(R.string.library_playlist_empty),
                                )
                            }
                        }
                    }

                    items(
                        items = visibleResults,
                        key = { it.key },
                        contentType = { CONTENT_TYPE_PLAYLIST },
                    ) { item ->
                        if (item.autoPlaylist) {
                            SpotifyLibraryGridItem(
                                title = item.playlist.playlist.name,
                                subtitle = playlistLabel,
                                thumbnails = emptyList(),
                                placeholderType = item.placeholderType,
                                titleColor = if (item.placeholderType == SpotifyLibraryPlaceholderType.LIKED) {
                                    SpotifyColors.Green
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            item.route?.let(navController::navigate)
                                        },
                                    )
                                    .animateItem(),
                            )
                        } else {
                            val pl = item.playlist
                            val songCount = if (pl.songCount == 0 && pl.playlist.remoteSongCount != null) {
                                pl.playlist.remoteSongCount
                            } else {
                                pl.songCount
                            }
                            val subtitle = joinByBullet(
                                playlistLabel,
                                pluralStringResource(R.plurals.n_song, songCount, songCount),
                            )
                            SpotifyLibraryGridItem(
                                title = pl.playlist.name,
                                subtitle = subtitle,
                                thumbnails = pl.thumbnails,
                                isPinned = pl.id in pinnedIds,
                                leadingBadge = { PlaylistDownloadBadge(pl.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (!pl.playlist.isEditable && pl.songCount == 0 && pl.playlist.browseId != null) {
                                                navController.navigate("online_playlist/${pl.playlist.browseId}")
                                            } else {
                                                navController.navigate("local_playlist/${pl.id}")
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showPlaylistMenu(pl)
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }

                    if (needsSpotifyReLogin) {
                        item(
                            key = "spotify_relogin_banner",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            androidx.compose.material3.Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = androidx.compose.material3.CardDefaults.cardColors(
                                    containerColor = SpotifyColors.SurfaceElevated,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painterResource(R.drawable.spotify),
                                        contentDescription = null,
                                        tint = SpotifyColors.Green,
                                    )
                                    Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                                    Text(
                                        text = stringResource(R.string.spotify_session_expired),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SpotifyColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    androidx.compose.material3.TextButton(
                                        onClick = {
                                            navController.navigate("settings/spotify/login")
                                        },
                                    ) {
                                        Text(
                                            text = stringResource(R.string.spotify_relogin),
                                            color = SpotifyColors.Green,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Spotify playlists failed to load banner (grid)
                    if (isSpotifyActive && !needsSpotifyReLogin && isUsingFallback && spotifyPlaylists.isEmpty()) {
                        item(
                            key = "spotify_load_error_banner",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            androidx.compose.material3.Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = androidx.compose.material3.CardDefaults.cardColors(
                                    containerColor = SpotifyColors.SurfaceElevated,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painterResource(R.drawable.spotify),
                                        contentDescription = null,
                                        tint = SpotifyColors.Green,
                                    )
                                    Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                                    Text(
                                        text = stringResource(R.string.spotify_playlists_load_error),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SpotifyColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    androidx.compose.material3.TextButton(
                                        onClick = { spotifyViewModel.loadPlaylists() },
                                    ) {
                                        Text(
                                            text = stringResource(R.string.retry),
                                            color = SpotifyColors.Green,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Spotify Liked Songs as a special playlist entry (grid)
                    if (showSpotifyLikedSongs) {
                        item(key = "spotify_liked_songs") {
                            val likedSongsSubtitle = joinByBullet(
                                playlistLabel,
                                pluralStringResource(R.plurals.n_song, spotifyLikedSongsTotal, spotifyLikedSongsTotal),
                            )
                            SpotifyLibraryGridItem(
                                title = likedSongsTitle,
                                subtitle = likedSongsSubtitle,
                                thumbnails = emptyList(),
                                placeholderType = SpotifyLibraryPlaceholderType.LIKED,
                                titleColor = SpotifyColors.Green,
                                isPinned = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            navController.navigate("spotify_liked_songs")
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuState.show {
                                                SpotifyPlaylistMenu(
                                                    spotifyId = "spotify:liked_songs",
                                                    title = likedSongsTitle,
                                                    onNavigate = { navController.navigate("spotify_liked_songs") },
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }

                    // Spotify folders rendered above playlists in grid view
                    if (isSpotifyActive && filteredSpotifyFolders.isNotEmpty()) {
                        items(
                            items = filteredSpotifyFolders,
                            key = { "spotify_folder_${it.uri}" },
                            contentType = { CONTENT_TYPE_PLAYLIST },
                        ) { folder ->
                            val encodedUri = java.net.URLEncoder.encode(folder.uri, Charsets.UTF_8.name())
                            val encodedName = java.net.URLEncoder.encode(folder.name, Charsets.UTF_8.name())
                            SpotifyLibraryGridItem(
                                title = folder.name,
                                subtitle = folder.totalChildren.takeIf { it > 0 }?.let {
                                    pluralStringResource(R.plurals.n_playlist, it, it)
                                },
                                thumbnails = emptyList(),
                                placeholderType = SpotifyLibraryPlaceholderType.FOLDER,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        navController.navigate("spotify_folder/$encodedUri?name=$encodedName")
                                    }
                                    .animateItem(),
                            )
                        }
                    }

                    // Spotify playlists in grid view
                    if (isSpotifyActive && filteredSpotifyPlaylists.isNotEmpty()) {
                        items(
                            items = filteredSpotifyPlaylists,
                            key = { "spotify_${it.id}" },
                            contentType = { CONTENT_TYPE_PLAYLIST },
                        ) { spotifyPlaylist ->
                            val thumbnailUrl = SpotifyMapper.getPlaylistThumbnail(spotifyPlaylist)
                            val totalTracks = spotifyPlaylist.tracks?.total ?: 0
                            val ownerOrCount = spotifyPlaylist.owner?.displayName?.takeIf { it.isNotBlank() }
                                ?: totalTracks.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.n_song, it, it) }
                            val subtitle = joinByBullet(playlistLabel, ownerOrCount)
                            SpotifyLibraryGridItem(
                                title = spotifyPlaylist.name,
                                subtitle = subtitle,
                                thumbnails = listOfNotNull(thumbnailUrl),
                                isPinned = "spotify:${spotifyPlaylist.id}" in pinnedIds,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            navController.navigate("spotify_playlist/${spotifyPlaylist.id}")
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuState.show {
                                                SpotifyPlaylistMenu(
                                                    playlist = spotifyPlaylist,
                                                    onNavigate = { navController.navigate("spotify_playlist/${spotifyPlaylist.id}") },
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }
                }

                HideOnScrollFAB(
                    lazyListState = lazyGridState,
                    icon = R.drawable.add,
                    onClick = {
                        showCreatePlaylistDialog = true
                    },
                )
            }
        }
    }
}
