/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.playlist

import android.widget.Toast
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.ListThumbnailSize
import com.metrolist.music.constants.SpotifyPlaylistSortDescendingKey
import com.metrolist.music.constants.SpotifyPlaylistSortTypeKey
import com.metrolist.music.constants.SpotifySortType
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.playback.queues.SpotifyPlaylistQueue
import coil3.compose.AsyncImage
import com.metrolist.music.ui.component.DraggableScrollbar
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.ItemThumbnail
import com.metrolist.music.ui.component.ListItem
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.SpotifyCircularBackButton
import com.metrolist.music.ui.component.SpotifyDetailActionRow
import com.metrolist.music.ui.component.SpotifyErrorState
import com.metrolist.music.ui.component.SpotifyPlaylistSearchSortRow
import com.metrolist.music.ui.component.SpotifyPlaylistSortSheet
import com.metrolist.music.ui.component.StickyPlaylistSearchOverlay
import com.metrolist.music.ui.component.isOfflineErrorText
import com.metrolist.music.ui.component.rememberPullDownSearchConnection
import com.metrolist.music.ui.component.rememberSpotifyHeaderColor
import com.metrolist.music.ui.component.spotifyHeaderGradient
import com.metrolist.music.ui.menu.SpotifyTrackMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.LocalDatabase
import com.metrolist.music.constants.SwipeToRemoveSongKey
import com.metrolist.music.extensions.move
import com.metrolist.music.playback.SpotifyYouTubeMapper
import com.metrolist.music.viewmodels.SpotifyPlaylistViewModel
import com.metrolist.spotify.SpotifyMapper
import com.metrolist.spotify.models.SpotifyPlaylistTrack

import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.metrolist.music.playback.ExoDownloadService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SpotifyPlaylistScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: SpotifyPlaylistViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current

    val playlist by viewModel.playlist.collectAsState()
    val tracks by viewModel.tracks.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val error by viewModel.error.collectAsState()
    val mutationError by viewModel.mutationError.collectAsState()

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

    val (sortType, onSortTypeChange) = rememberEnumPreference(
        SpotifyPlaylistSortTypeKey,
        SpotifySortType.ORIGINAL,
    )
    val (sortDescending, onSortDescendingChange) = rememberPreference(
        SpotifyPlaylistSortDescendingKey,
        true,
    )

    var locked by rememberSaveable { mutableStateOf(true) }

    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val pullRefreshState = rememberPullToRefreshState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val mapper = remember { SpotifyYouTubeMapper(database) }

    var isSearchBarRevealed by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val showSearchSortRow = isSearchBarRevealed || query.text.isNotEmpty()

    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val swipeRemoveEnabled by rememberPreference(SwipeToRemoveSongKey, defaultValue = false)

    LaunchedEffect(mutationError) {
        mutationError?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short,
            )
            viewModel.clearMutationError()
        }
    }

    val playlistItems by viewModel.playlistItems.collectAsState()

    val sortedItems = remember(playlistItems, sortType, sortDescending) {
        val sorted = when (sortType) {
            SpotifySortType.ORIGINAL -> playlistItems
            SpotifySortType.NAME -> playlistItems.sortedBy { it.track?.name?.lowercase() ?: "" }
            SpotifySortType.ARTIST -> playlistItems.sortedBy {
                it.track?.artists?.firstOrNull()?.name?.lowercase() ?: ""
            }
            SpotifySortType.DURATION -> playlistItems.sortedBy { it.track?.durationMs ?: 0 }
        }
        if (sortDescending) sorted.reversed() else sorted
    }

    val mutableItems = remember { mutableStateListOf<SpotifyPlaylistTrack>() }
    LaunchedEffect(sortedItems) {
        if (sortedItems.isEmpty() && mutableItems.isEmpty()) return@LaunchedEffect
        val currentUids = mutableItems.map { it.uid }
        val newUids = sortedItems.map { it.uid }
        if (currentUids != newUids) {
            mutableItems.clear()
            mutableItems.addAll(sortedItems)
        }
    }

    val filteredItems = remember(mutableItems.toList(), query) {
        if (query.text.isEmpty()) {
            mutableItems.toList()
        } else {
            mutableItems.filter { item ->
                val t = item.track ?: return@filter false
                t.name.contains(query.text, ignoreCase = true) ||
                    t.artists.any { it.name.contains(query.text, ignoreCase = true) }
            }
        }
    }

    val headerItems = 1
    var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val reorderableState = rememberReorderableLazyListState(
        lazyListState = lazyListState,
        scrollThresholdPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) { from, to ->
        if (to.index >= headerItems && from.index >= headerItems) {
            val currentDragInfo = dragInfo
            dragInfo = if (currentDragInfo == null) {
                (from.index - headerItems) to (to.index - headerItems)
            } else {
                currentDragInfo.first to (to.index - headerItems)
            }
            mutableItems.move(from.index - headerItems, to.index - headerItems)
        }
    }

    LaunchedEffect(reorderableState.isAnyItemDragging) {
        if (!reorderableState.isAnyItemDragging) {
            dragInfo?.let { (from, to) ->
                viewModel.moveTrack(from, to)
                dragInfo = null
            }
        }
    }

    BackHandler(enabled = query.text.isNotEmpty()) {
        query = TextFieldValue()
        focusManager.clearFocus()
    }

    val density = LocalDensity.current
    val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val headerScrollThresholdPx = remember(density, showSearchSortRow) {
        with(density) { (if (showSearchSortRow) 240.dp else 184.dp).roundToPx() }
    }
    val isScrolledPastHeader by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > headerScrollThresholdPx
        }
    }
    val topAppBarContainerColor by animateColorAsState(
        targetValue = if (isScrolledPastHeader) {
            SpotifyColors.Background.copy(alpha = 0.96f)
        } else {
            Color.Transparent
        },
        label = "spotifyPlaylistTopAppBarColor",
    )
    val backButtonContainerColor by animateColorAsState(
        targetValue = if (isScrolledPastHeader) {
            Color.Transparent
        } else {
            Color.Black.copy(alpha = 0.36f)
        },
        label = "spotifyPlaylistBackButtonColor",
    )
    val revealNestedScrollConnection = rememberPullDownSearchConnection(
        lazyListState = lazyListState,
        isSearchRowVisible = showSearchSortRow,
        onReveal = { isSearchBarRevealed = true },
    )

    val triggerDownloadAll: () -> Unit = {
        Timber.d("SpotifyPlaylistDownload: started, ${tracks.size} tracks")
        coroutineScope.launch {
            var resolved = 0
            var skipped = 0
            tracks.forEach { track ->
                val metadata = mapper.mapToYouTube(track)
                if (metadata == null) {
                    skipped++
                    Timber.w("SpotifyPlaylistDownload: SKIP '${track.name}' — no YouTube match")
                    return@forEach
                }
                resolved++
                Timber.d("SpotifyPlaylistDownload: queuing '${track.name}' -> yt:${metadata.id}")
                val downloadRequest = DownloadRequest
                    .Builder(metadata.id, metadata.id.toUri())
                    .setCustomCacheKey(metadata.id)
                    .setData(metadata.title.toByteArray())
                    .build()
                DownloadService.sendAddDownload(
                    context,
                    ExoDownloadService::class.java,
                    downloadRequest,
                    false,
                )
            }
            Timber.d("SpotifyPlaylistDownload: done — $resolved queued, $skipped skipped")
        }
    }

    PullToRefreshBox(
        state = pullRefreshState,
        isRefreshing = isRefreshing,
        onRefresh = viewModel::refresh,
        indicator = {
            Indicator(
                isRefreshing = isRefreshing,
                state = pullRefreshState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(LocalPlayerAwareWindowInsets.current.asPaddingValues()),
            )
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                .asPaddingValues(),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(revealNestedScrollConnection),
        ) {
            // Playlist header
            item(key = "header") {
                val thumbnailUrl = playlist?.images?.firstOrNull()?.url
                val headerTint = rememberSpotifyHeaderColor(thumbnailUrl)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(spotifyHeaderGradient(headerTint))
                        .padding(top = systemBarsTopPadding + AppBarHeight + 8.dp, bottom = 12.dp),
                ) {
                    AnimatedVisibility(
                        visible = showSearchSortRow,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column {
                            SpotifyPlaylistSearchSortRow(
                                query = query,
                                onQueryChange = { query = it },
                                onClearQuery = { query = TextFieldValue() },
                                onSortClick = {
                                    focusManager.clearFocus()
                                    showSortSheet = true
                                },
                                onImeSearch = { keyboardController?.hide() },
                                trailingContent = {
                                    androidx.compose.material3.IconButton(
                                        onClick = { locked = !locked },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                if (locked) R.drawable.lock else R.drawable.lock_open,
                                            ),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    if (thumbnailUrl != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = thumbnailUrl,
                                contentDescription = playlist?.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(220.dp)
                                    .shadow(16.dp, RoundedCornerShape(4.dp))
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    Text(
                        text = playlist?.name ?: "",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    val ownerName = playlist?.owner?.displayName
                    if (!ownerName.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = ownerName,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pluralStringResource(R.plurals.n_song, tracks.size, tracks.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = SpotifyColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    if (!isLoading && tracks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        SpotifyDetailActionRow(
                            onPlayClick = {
                                playerConnection.playQueue(
                                    SpotifyPlaylistQueue(
                                        playlistId = viewModel.playlistId,
                                        initialTracks = sortedItems.mapNotNull { it.track },
                                        startIndex = 0,
                                        mapper = viewModel.mapper,
                                        title = playlist?.name,
                                    ),
                                )
                            },
                            onShuffleClick = {
                                playerConnection.playQueue(
                                    SpotifyPlaylistQueue(
                                        playlistId = viewModel.playlistId,
                                        initialTracks = sortedItems.mapNotNull { it.track }.shuffled(),
                                        startIndex = 0,
                                        mapper = viewModel.mapper,
                                        title = playlist?.name,
                                    ),
                                )
                            },
                            leadingActions = {
                                androidx.compose.material3.IconButton(onClick = triggerDownloadAll) {
                                    Icon(
                                        painter = painterResource(R.drawable.arrow_downward),
                                        contentDescription = stringResource(R.string.action_download),
                                        tint = SpotifyColors.TextSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Box {
                                    androidx.compose.material3.IconButton(
                                        onClick = { showOverflowMenu = true },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.more_vert),
                                            contentDescription = null,
                                            tint = SpotifyColors.TextSecondary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.spotify_rename_playlist)) },
                                            leadingIcon = {
                                                Icon(
                                                    painterResource(R.drawable.edit),
                                                    contentDescription = null,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showRenameDialog = true
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.action_download)) },
                                            leadingIcon = {
                                                Icon(
                                                    painterResource(R.drawable.download),
                                                    contentDescription = null,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                triggerDownloadAll()
                                            },
                                        )
                                    }
                                }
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

            val displayItems = if (query.text.isNotEmpty()) filteredItems else mutableItems.toList()
            val reorderEnabled = sortType == SpotifySortType.ORIGINAL && !sortDescending && !locked && query.text.isEmpty()
            itemsIndexed(
                items = displayItems,
                key = { index, item -> item.uid ?: "item_${item.track?.id}_$index" },
            ) { index, item ->
                val track = item.track ?: return@itemsIndexed
                ReorderableItem(
                    state = reorderableState,
                    key = item.uid ?: "item_${track.id}_$index",
                ) {
                    val currentTrack by rememberUpdatedState(track)
                    val thumbnailUrl = SpotifyMapper.getTrackThumbnail(track)
                    val originalIndex = if (query.text.isNotEmpty()) {
                        mutableItems.indexOfFirst { it.uid == item.uid }.coerceAtLeast(0)
                    } else {
                        index
                    }

                    val dismissBoxState = rememberSwipeToDismissBoxState(
                        positionalThreshold = { totalDistance -> totalDistance },
                    )
                    var processedDismiss by remember { mutableStateOf(false) }
                    LaunchedEffect(dismissBoxState.currentValue) {
                        val dv = dismissBoxState.currentValue
                        if (swipeRemoveEnabled && !processedDismiss && (
                                dv == SwipeToDismissBoxValue.StartToEnd ||
                                    dv == SwipeToDismissBoxValue.EndToStart
                                )
                        ) {
                            processedDismiss = true
                            viewModel.removeTrack(currentTrack)
                            coroutineScope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = context.getString(R.string.spotify_track_removed),
                                    actionLabel = context.getString(R.string.undo),
                                    duration = SnackbarDuration.Short,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.addTracks(
                                        listOf(currentTrack.uri ?: "spotify:track:${currentTrack.id}"),
                                    )
                                }
                            }
                        }
                        if (dv == SwipeToDismissBoxValue.Settled) {
                            processedDismiss = false
                        }
                    }

                    val isActive = currentSpotifyId != null && currentSpotifyId == track.id
                    val content: @Composable () -> Unit = {
                        ListItem(
                            title = track.name,
                            subtitle = if (track.durationMs > 0) {
                                joinByBullet(
                                    track.artists.joinToString { it.name },
                                    makeTimeString((track.durationMs).toLong()),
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
                            trailingContent = {
                                if (reorderEnabled) {
                                    com.metrolist.music.ui.component.IconButton(
                                        onClick = { },
                                        onLongClick = { },
                                        modifier = Modifier.draggableHandle(),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.drag_handle),
                                            contentDescription = null,
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        playerConnection.playQueue(
                                            SpotifyPlaylistQueue(
                                                playlistId = viewModel.playlistId,
                                                initialTracks = mutableItems.mapNotNull { it.track },
                                                startIndex = originalIndex,
                                                mapper = viewModel.mapper,
                                                title = playlist?.name,
                                            ),
                                        )
                                    },
                                    onLongClick = {
                                        menuState.show {
                                            SpotifyTrackMenu(
                                                track = track,
                                                mapper = mapper,
                                                onDismiss = menuState::dismiss,
                                                navController = navController,
                                                onRemoveFromPlaylist = {
                                                    viewModel.removeTrack(track)
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.spotify_track_removed),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                            )
                                        }
                                    },
                                ),
                        )
                    }

                    if (locked || !swipeRemoveEnabled) {
                        Box(modifier = Modifier.animateItem()) {
                            content()
                        }
                    } else {
                        SwipeToDismissBox(
                            state = dismissBoxState,
                            backgroundContent = {},
                            modifier = Modifier.animateItem(),
                        ) {
                            content()
                        }
                    }
                }
            }
        }

        DraggableScrollbar(
            modifier = Modifier
                .padding(LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues())
                .align(Alignment.CenterEnd),
            scrollState = lazyListState,
            headerItems = headerItems,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        ) {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = topAppBarContainerColor,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                    titleContentColor = Color.White,
                ),
                title = {
                    if (isScrolledPastHeader) {
                        Text(
                            text = playlist?.name ?: stringResource(R.string.playlists),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    SpotifyCircularBackButton(
                        onClick = { navController.navigateUp() },
                        onLongClick = { navController.backToMain() },
                        containerColor = backButtonContainerColor,
                        contentColor = Color.White,
                    )
                },
            )

            StickyPlaylistSearchOverlay(
                visible = isScrolledPastHeader && query.text.isNotEmpty(),
                query = query,
                onQueryChange = { query = it },
                onClearQuery = { query = TextFieldValue() },
                onSortClick = {
                    focusManager.clearFocus()
                    showSortSheet = true
                },
                onImeSearch = { keyboardController?.hide() },
                trailingContent = {
                    androidx.compose.material3.IconButton(
                        onClick = { locked = !locked },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (locked) R.drawable.lock else R.drawable.lock_open,
                            ),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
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
        onSelectOption = onSortTypeChange,
        sortDescending = sortDescending,
        onToggleSortDescending = { onSortDescendingChange(!sortDescending) },
    )

    if (showRenameDialog) {
        RenamePlaylistDialog(
            currentName = playlist?.name ?: "",
            onConfirm = { newName ->
                viewModel.renamePlaylist(newName)
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false },
        )
    }
}

@Composable
private fun RenamePlaylistDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.spotify_rename_playlist)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.spotify_playlist_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank() && name != currentName,
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
