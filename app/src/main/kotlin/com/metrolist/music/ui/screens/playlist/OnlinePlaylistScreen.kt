/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalNavController
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.LocalSyncUtils
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.HideExplicitKey
import com.metrolist.music.constants.SpotifySortType
import com.metrolist.music.db.entities.Playlist
import com.metrolist.music.db.entities.PlaylistEntity
import com.metrolist.music.db.entities.PlaylistSongMap
import com.metrolist.music.models.toMediaMetadata
import com.metrolist.music.playback.queues.YouTubePlaylistQueue
import com.metrolist.music.ui.component.EmptyPlaceholder
import com.metrolist.music.ui.component.ExpandableText
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.SpotifyCircularBackButton
import com.metrolist.music.ui.component.SpotifyCircularDownloadButton
import com.metrolist.music.ui.component.SpotifyDetailActionRow
import com.metrolist.music.ui.component.SpotifyErrorState
import com.metrolist.music.ui.component.SpotifyLibrarySaveButton
import com.metrolist.music.ui.component.SpotifyPlaylistSearchSortRow
import com.metrolist.music.ui.component.SpotifyPlaylistSortSheet
import com.metrolist.music.ui.component.StickyPlaylistSearchOverlay
import com.metrolist.music.ui.component.YouTubeListItem
import com.metrolist.music.ui.component.isOfflineErrorText
import com.metrolist.music.ui.component.rememberPullDownSearchConnection
import com.metrolist.music.ui.component.rememberSpotifyHeaderColor
import com.metrolist.music.ui.component.spotifyHeaderGradient
import com.metrolist.music.ui.menu.YouTubePlaylistMenu
import com.metrolist.music.ui.menu.YouTubeSelectionSongMenu
import com.metrolist.music.ui.menu.YouTubeSongMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.ui.utils.resize
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.OnlinePlaylistViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.listSaver

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnlinePlaylistScreen(
    navController: NavController,
    viewModel: OnlinePlaylistViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val context = LocalContext.current
    val database = LocalDatabase.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val listenTogetherManager = LocalListenTogetherManager.current
    val isListenTogetherGuest = listenTogetherManager?.let { it.isInRoom && !it.isHost } ?: false
    val coroutineScope = rememberCoroutineScope()

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val songs by viewModel.playlistSongs.collectAsStateWithLifecycle()
    val dbPlaylist by viewModel.dbPlaylist.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val isPodcastPlaylist = viewModel.isPodcastPlaylist

    val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)

    val lazyListState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var isSearchBarRevealed by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var sortType by rememberSaveable { mutableStateOf(SpotifySortType.ORIGINAL) }
    var sortDescending by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val showSearchSortRow = isSearchBarRevealed || query.text.isNotEmpty()

    val sortedSongs =
        remember(songs, sortType, sortDescending) {
            val sorted =
                when (sortType) {
                    SpotifySortType.ORIGINAL -> songs
                    SpotifySortType.NAME -> songs.sortedBy { it.title.lowercase() }
                    SpotifySortType.ARTIST -> songs.sortedBy { it.artists.firstOrNull()?.name?.lowercase().orEmpty() }
                    SpotifySortType.DURATION -> songs.sortedBy { it.duration ?: 0 }
                }
            if (sortDescending) sorted.reversed() else sorted
        }

    val filteredSongs =
        remember(sortedSongs, query) {
            if (query.text.isEmpty()) {
                sortedSongs
            } else {
                sortedSongs.filter {
                    it.title.contains(query.text, true) ||
                        it.artists.fastAny { a -> a.name.contains(query.text, true) }
                }
            }
        }

    var inSelectMode by remember { mutableStateOf(false) }
    val selection =
        rememberSaveable(
            saver =
                listSaver<MutableList<String>, String>(
                    save = { it.toList() },
                    restore = { it.toMutableStateList() },
                ),
        ) { mutableStateListOf() }
    var selectionAnchorSongId by rememberSaveable { mutableStateOf<String?>(null) }
    val onExitSelectionMode = {
        inSelectMode = false
        selection.clear()
    }

    LaunchedEffect(filteredSongs) {
        selection.fastForEachReversed { songId ->
            if (filteredSongs.find { it.id == songId } == null) {
                selection.remove(songId)
            }
        }
    }

    if (query.text.isNotEmpty()) {
        BackHandler {
            query = TextFieldValue()
            focusManager.clearFocus()
        }
    } else if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    }

    val density = LocalDensity.current
    val headerScrollThresholdPx = remember(density, showSearchSortRow) {
        with(density) { (if (showSearchSortRow) 240.dp else 184.dp).roundToPx() }
    }
    val isScrolledPastHeader by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > headerScrollThresholdPx
        }
    }
    val showSolidTopBar = inSelectMode || isScrolledPastHeader || playlist == null || songs.isEmpty()
    val topAppBarContainerColor by animateColorAsState(
        targetValue = if (showSolidTopBar) {
            SpotifyColors.Background.copy(alpha = 0.96f)
        } else {
            Color.Transparent
        },
        label = "topAppBarContainerColor",
    )
    val topAppBarContentColor by animateColorAsState(
        targetValue = if (showSolidTopBar) MaterialTheme.colorScheme.onSurface else Color.White,
        label = "topAppBarContentColor",
    )
    val backButtonContainerColor by animateColorAsState(
        targetValue = if (showSolidTopBar) Color.Transparent else Color.Black.copy(alpha = 0.36f),
        label = "onlineBackButtonColor",
    )
    val revealNestedScrollConnection = rememberPullDownSearchConnection(
        lazyListState = lazyListState,
        isSearchRowVisible = showSearchSortRow,
        onReveal = { isSearchBarRevealed = true },
    )

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                .union(WindowInsets.ime)
                .asPaddingValues(),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(revealNestedScrollConnection),
        ) {
            if (playlist == null || songs.isEmpty()) {
                if (isLoading) {
                    item(key = "loading_placeholder") {
                        Box(
                            modifier =
                                Modifier
                                    .fillParentMaxSize()
                                    .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = SpotifyColors.Green)
                        }
                    }
                } else if (error != null) {
                    item(key = "error_placeholder") {
                        SpotifyErrorState(
                            isOffline = isOfflineErrorText(context, error),
                            onRetry = { viewModel.retry() },
                            modifier = Modifier.fillParentMaxSize(),
                        )
                    }
                } else if (!isLoading && songs.isEmpty()) {
                    item(key = "empty_placeholder") {
                        Box(
                            modifier =
                                Modifier
                                    .fillParentMaxSize()
                                    .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.playlist_is_empty),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            } else {
                playlist?.let { playlist ->
                    item(key = "playlist_header") {
                        OnlinePlaylistHeader(
                            playlist = playlist,
                            songs = sortedSongs,
                            dbPlaylist = dbPlaylist,
                            coroutineScope = coroutineScope,
                            continuation = viewModel.continuation,
                            isPodcastPlaylist = isPodcastPlaylist,
                            showSearchSortRow = showSearchSortRow,
                            query = query,
                            onQueryChange = { query = it },
                            onClearQuery = { query = TextFieldValue() },
                            onSortClick = {
                                focusManager.clearFocus()
                                showSortSheet = true
                            },
                            onImeSearch = { keyboardController?.hide() },
                            modifier = Modifier.animateItem(),
                        )
                    }

                    if (filteredSongs.isEmpty()) {
                        item(key = "no_results") {
                            EmptyPlaceholder(
                                icon = R.drawable.search,
                                text = stringResource(R.string.no_results_found),
                                modifier = Modifier.animateItem(),
                            )
                        }
                    } else {
                        itemsIndexed(filteredSongs) { index, songItem ->
                            val onCheckedChange: (Boolean) -> Unit = {
                                if (it) {
                                    selection.add(songItem.id)
                                } else {
                                    selection.remove(songItem.id)
                                }
                            }

                            YouTubeListItem(
                                item = songItem,
                                isActive = mediaMetadata?.id == songItem.id,
                                isPlaying = isPlaying,
                                isSelected = inSelectMode && songItem.id in selection,
                                modifier =
                                    Modifier
                                        .combinedClickable(
                                            enabled = !hideExplicit || !songItem.explicit,
                                            onClick = {
                                                if (inSelectMode) {
                                                    onCheckedChange(songItem.id !in selection)
                                                } else if (songItem.id == mediaMetadata?.id) {
                                                    playerConnection.togglePlayPause()
                                                } else {
                                                    playerConnection.playQueue(
                                                        YouTubePlaylistQueue(
                                                            playlistId = playlist.id,
                                                            playlistTitle = playlist.title,
                                                            initialSongs = filteredSongs,
                                                            initialContinuation = viewModel.continuation,
                                                            startIndex = index,
                                                        ),
                                                    )
                                                }
                                            },
                                            onLongClick = {
                                                if (!inSelectMode) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    inSelectMode = true
                                                    onCheckedChange(true)
                                                }
                                            },
                                        ).animateItem(),
                                trailingContent = {
                                    if (inSelectMode) {
                                        Checkbox(
                                            checked = songItem.id in selection,
                                            onCheckedChange = onCheckedChange,
                                        )
                                    } else {
                                        IconButton(onClick = {
                                            menuState.show {
                                                YouTubeSongMenu(songItem, menuState::dismiss)
                                            }
                                        }) {
                                            Icon(painterResource(R.drawable.more_vert), null)
                                        }
                                    }
                                },
                            )
                        }
                    }

                    if (isLoadingMore) {
                        item(key = "loading_more") {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = SpotifyColors.Green)
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        ) {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = topAppBarContainerColor,
                    navigationIconContentColor = topAppBarContentColor,
                    actionIconContentColor = topAppBarContentColor,
                    titleContentColor = topAppBarContentColor,
                ),
                title = {
                    if (inSelectMode) {
                        Text(
                            text =
                                if (isPodcastPlaylist) {
                                    pluralStringResource(R.plurals.n_episode, selection.size, selection.size)
                                } else {
                                    pluralStringResource(R.plurals.n_song, selection.size, selection.size)
                                },
                            style = MaterialTheme.typography.titleLarge,
                        )
                    } else if (isScrolledPastHeader) {
                        Text(
                            text = playlist?.title ?: "",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    if (inSelectMode) {
                        IconButton(onClick = onExitSelectionMode) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = null,
                            )
                        }
                    } else {
                        SpotifyCircularBackButton(
                            onClick = { navController.navigateUp() },
                            onLongClick = { navController.backToMain() },
                            containerColor = backButtonContainerColor,
                            contentColor = topAppBarContentColor,
                        )
                    }
                },
                actions = {
                    if (inSelectMode) {
                        Checkbox(
                            checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
                            onCheckedChange = {
                                if (selection.size == filteredSongs.size) {
                                    selection.clear()
                                } else {
                                    selection.clear()
                                    selection.addAll(filteredSongs.map { it.id })
                                }
                            },
                        )
                        IconButton(
                            enabled = selection.isNotEmpty(),
                            onClick = {
                                menuState.show {
                                    YouTubeSelectionSongMenu(
                                        songSelection = filteredSongs.filter { it.id in selection },
                                        onDismiss = menuState::dismiss,
                                        clearAction = onExitSelectionMode,
                                    )
                                }
                            },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.more_vert),
                                contentDescription = null,
                            )
                        }
                    }
                },
            )

            StickyPlaylistSearchOverlay(
                visible = isScrolledPastHeader && query.text.isNotEmpty() && !inSelectMode,
                query = query,
                onQueryChange = { query = it },
                onClearQuery = { query = TextFieldValue() },
                onSortClick = {
                    focusManager.clearFocus()
                    showSortSheet = true
                },
                onImeSearch = { keyboardController?.hide() },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    SpotifyPlaylistSortSheet(
        visible = showSortSheet,
        onDismiss = { showSortSheet = false },
        options = listOf(
            SpotifySortType.ORIGINAL to R.string.sort_by_original,
            SpotifySortType.NAME to R.string.sort_by_name,
            SpotifySortType.ARTIST to R.string.sort_by_artist,
            SpotifySortType.DURATION to R.string.sort_by_duration,
        ),
        selectedOption = sortType,
        onSelectOption = { sortType = it },
        sortDescending = sortDescending,
        onToggleSortDescending = { sortDescending = !sortDescending },
    )
}

@Composable
private fun OnlinePlaylistHeader(
    playlist: PlaylistItem,
    songs: List<SongItem>,
    dbPlaylist: Playlist?,
    coroutineScope: CoroutineScope,
    continuation: String?,
    isPodcastPlaylist: Boolean = false,
    showSearchSortRow: Boolean,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClearQuery: () -> Unit,
    onSortClick: () -> Unit,
    onImeSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = LocalNavController.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val listenTogetherManager = LocalListenTogetherManager.current
    val isListenTogetherGuest = listenTogetherManager?.let { it.isInRoom && !it.isHost } ?: false
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val syncUtils = LocalSyncUtils.current

    val headerTint = rememberSpotifyHeaderColor(playlist.thumbnail)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(spotifyHeaderGradient(headerTint))
                .padding(
                    top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding() + AppBarHeight + 8.dp,
                    bottom = 12.dp,
                ),
    ) {
        AnimatedVisibility(
            visible = showSearchSortRow,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Column {
                SpotifyPlaylistSearchSortRow(
                    query = query,
                    onQueryChange = onQueryChange,
                    onClearQuery = onClearQuery,
                    onSortClick = onSortClick,
                    onImeSearch = onImeSearch,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(playlist.thumbnail?.resize(1080, 1080)).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(230.dp)
                    .shadow(16.dp, RoundedCornerShape(4.dp))
                    .clip(RoundedCornerShape(4.dp)),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = playlist.title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Creator row - channel avatar + name left-aligned
        val author = playlist.author
        if (author != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier =
                    Modifier
                        .padding(horizontal = 16.dp)
                        .combinedClickable(
                            onClick = {
                                if (author.id != null) {
                                    navController.navigate("artist/${author.id}")
                                }
                            },
                        ),
            ) {
                if (playlist.authorAvatarUrl != null) {
                    AsyncImage(
                        model = playlist.authorAvatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape),
                    )
                }
                Text(
                    text = author.name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        // Metadata row - song count, duration
        val totalDuration = songs.sumOf { it.duration ?: 0 }
        val nSongs = pluralStringResource(
            if (isPodcastPlaylist) R.plurals.n_episode else R.plurals.n_song,
            songs.size,
            songs.size,
        )
        val durationText = if (totalDuration > 0) makeTimeString(totalDuration * 1000L) else null
        val metadataText = buildString {
            append(nSongs)
            if (durationText != null) {
                append(" • ")
                append(durationText)
            }
        }
        Text(
            text = metadataText,
            style = MaterialTheme.typography.bodySmall,
            color = SpotifyColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        val description = playlist.description
        if (!description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            ExpandableText(
                text = description,
                modifier = Modifier.padding(horizontal = 16.dp),
                collapsedMaxLines = 3,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        val downloadUtil = com.metrolist.music.LocalDownloadUtil.current
        val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
        val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
        val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val onlineDownloadState = remember(songs, downloads) {
            when {
                songs.isEmpty() -> androidx.media3.exoplayer.offline.Download.STATE_STOPPED
                songs.any {
                    val st = downloads[it.id]?.state
                    st == androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING ||
                        st == androidx.media3.exoplayer.offline.Download.STATE_QUEUED ||
                        st == androidx.media3.exoplayer.offline.Download.STATE_RESTARTING
                } -> androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING
                songs.all { downloads[it.id]?.state == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED } ->
                    androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
                else -> androidx.media3.exoplayer.offline.Download.STATE_STOPPED
            }
        }
        val isOnlinePlaylistShuffled = shuffleModeEnabled && queueTitle == playlist.title

        SpotifyDetailActionRow(
            shuffleActive = isOnlinePlaylistShuffled,
            onPlayClick = {
                if (!isListenTogetherGuest && songs.isNotEmpty()) {
                    playerConnection.playQueue(
                        YouTubePlaylistQueue(
                            playlistId = playlist.id,
                            playlistTitle = playlist.title,
                            initialSongs = songs,
                            initialContinuation = continuation,
                        ),
                    )
                }
            },
            onShuffleClick = {
                if (!isListenTogetherGuest && songs.isNotEmpty()) {
                    playerConnection.playQueue(
                        YouTubePlaylistQueue(
                            playlistId = playlist.id,
                            playlistTitle = playlist.title,
                            initialSongs = songs.shuffled(),
                            initialContinuation = continuation,
                        ),
                        startShuffled = true,
                    )
                }
            },
            leadingActions = {
                val isLiked = dbPlaylist?.playlist?.bookmarkedAt != null
                SpotifyLibrarySaveButton(
                    isSaved = isLiked,
                    onClick = {
                        if (dbPlaylist != null) {
                            database.transaction {
                                val currentPlaylist = dbPlaylist.playlist
                                update(currentPlaylist, playlist)
                                update(currentPlaylist.toggleLike())
                            }
                        } else {
                            coroutineScope.launch(Dispatchers.IO) {
                                val playlistEntity =
                                    PlaylistEntity(
                                        name = playlist.title,
                                        browseId = playlist.id,
                                        thumbnailUrl = playlist.thumbnail,
                                        isEditable = playlist.isEditable,
                                        remoteSongCount =
                                            playlist.songCountText?.let {
                                                Regex("""\d+""").find(it)?.value?.toIntOrNull()
                                            },
                                        playEndpointParams = playlist.playEndpoint?.params,
                                        shuffleEndpointParams = playlist.shuffleEndpoint?.params,
                                        radioEndpointParams = playlist.radioEndpoint?.params,
                                    ).toggleLike()
                                val songMetadata = songs.map { it.toMediaMetadata() }
                                database.withTransaction {
                                    insert(playlistEntity)
                                    songMetadata.onEach { insert(it) }
                                    val songIds = songMetadata.map { it.id to it.setVideoId }
                                    val createdPlaylist =
                                        database.playlistBlocking(playlistEntity.id)
                                            ?: throw IllegalStateException("Failed to create playlist")
                                    database.addSongsToPlaylist(createdPlaylist, songIds)
                                }
                            }
                        }
                    },
                )

                SpotifyCircularDownloadButton(
                    downloadState = onlineDownloadState,
                    onDownloadClick = {
                        songs.forEach { song ->
                            downloadUtil.download(song)
                        }
                    },
                    onStopClick = {
                        songs.forEach { song ->
                            val st = downloads[song.id]?.state
                            if (st == androidx.media3.exoplayer.offline.Download.STATE_QUEUED ||
                                st == androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING ||
                                st == androidx.media3.exoplayer.offline.Download.STATE_RESTARTING
                            ) {
                                androidx.media3.exoplayer.offline.DownloadService.sendRemoveDownload(
                                    context,
                                    com.metrolist.music.playback.ExoDownloadService::class.java,
                                    song.id,
                                    false,
                                )
                            }
                        }
                    },
                    onRemoveClick = {
                        songs.forEach { song ->
                            androidx.media3.exoplayer.offline.DownloadService.sendRemoveDownload(
                                context,
                                com.metrolist.music.playback.ExoDownloadService::class.java,
                                song.id,
                                false,
                            )
                        }
                    },
                )

                IconButton(
                    onClick = {
                        menuState.show {
                            YouTubePlaylistMenu(
                                playlist = playlist,
                                songs = songs,
                                coroutineScope = coroutineScope,
                                onDismiss = menuState::dismiss,
                            )
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = null,
                        tint = SpotifyColors.TextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
        )
    }
}
