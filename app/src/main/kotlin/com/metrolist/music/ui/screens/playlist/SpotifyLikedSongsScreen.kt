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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberBottomSheetState as rememberMaterialBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.ListThumbnailSize
import com.metrolist.music.constants.SpotifyLikedSortTypeKey
import com.metrolist.music.constants.SpotifySortType
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.playback.SpotifyYouTubeMapper
import com.metrolist.music.playback.queues.SpotifyLikedSongsQueue
import com.metrolist.music.ui.component.DefaultDialog
import com.metrolist.music.ui.component.DraggableScrollbar
import com.metrolist.music.ui.component.EmptyPlaceholder
import com.metrolist.music.ui.component.ItemThumbnail
import com.metrolist.music.ui.component.ListItem
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.SpotifyCircularBackButton
import com.metrolist.music.ui.component.SpotifyCircularDownloadButton
import com.metrolist.music.ui.component.SpotifyDetailActionRow
import com.metrolist.music.ui.component.SpotifyErrorState
import com.metrolist.music.ui.component.cancelSpotifyPendingDownloads
import com.metrolist.music.ui.component.computeSpotifyTracksDownloadState
import com.metrolist.music.ui.component.isOfflineErrorText
import com.metrolist.music.ui.component.removeCompletedSpotifyDownloads
import com.metrolist.music.ui.component.spotifyLikedHeaderGradient
import com.metrolist.music.ui.menu.SpotifyTrackMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.SpotifyLikedSongsViewModel
import com.metrolist.spotify.SpotifyMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import androidx.compose.material3.TextButton

private enum class LikedSongsSortOption(val labelRes: Int) {
    TITLE(R.string.sort_by_title),
    ARTIST(R.string.sort_by_artist),
    ALBUM(R.string.sort_by_album),
    RECENTLY_ADDED(R.string.recently_added),
    ;

    companion object {
        fun fromStored(value: String): LikedSongsSortOption =
            when (value) {
                TITLE.name, SpotifySortType.NAME.name -> TITLE
                ARTIST.name, SpotifySortType.ARTIST.name -> ARTIST
                ALBUM.name -> ALBUM
                RECENTLY_ADDED.name,
                SpotifySortType.ORIGINAL.name,
                SpotifySortType.DURATION.name,
                -> RECENTLY_ADDED
                else -> RECENTLY_ADDED
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SpotifyLikedSongsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: SpotifyLikedSongsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val tracks by viewModel.tracks.collectAsState()
    val total by viewModel.total.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val error by viewModel.error.collectAsState()

    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
    val spotifyMatches by database.getAllSpotifyMatchesFlow().collectAsStateWithLifecycle(initialValue = emptyList())
    val spotifyToYtMap = remember(spotifyMatches) {
        spotifyMatches.associate { it.spotifyId to it.youtubeId }
    }
    val likedSongsTitleStr = stringResource(R.string.liked_songs_title)
    val currentSpotifyId by produceState<String?>(initialValue = null, mediaMetadata?.id) {
        val ytId = mediaMetadata?.id
        value = if (ytId != null) {
            withContext(Dispatchers.IO) { database.getSpotifyMatchByYouTubeId(ytId)?.spotifyId }
        } else {
            null
        }
    }

    val (storedSortType, onStoredSortTypeChange) = rememberPreference(
        SpotifyLikedSortTypeKey,
        LikedSongsSortOption.RECENTLY_ADDED.name,
    )
    val sortOption = remember(storedSortType) { LikedSongsSortOption.fromStored(storedSortType) }

    val lazyListState = rememberLazyListState()
    val pullRefreshState = rememberPullToRefreshState()

    val mapper = remember { SpotifyYouTubeMapper(database) }

    var isSearchBarRevealed by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var resolvingTrackIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showRemoveDownloadDialog by remember { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val showSearchSortRow = isSearchBarRevealed || query.text.isNotEmpty()

    val sortedTracks = remember(tracks, sortOption) {
        when (sortOption) {
            LikedSongsSortOption.RECENTLY_ADDED -> tracks
            LikedSongsSortOption.TITLE -> tracks.sortedBy { it.name.lowercase() }
            LikedSongsSortOption.ARTIST -> tracks.sortedBy {
                it.artists.firstOrNull()?.name?.lowercase().orEmpty()
            }
            LikedSongsSortOption.ALBUM -> tracks.sortedBy {
                it.album?.name?.lowercase().orEmpty()
            }
        }
    }

    if (showRemoveDownloadDialog) {
        DefaultDialog(
            onDismiss = { showRemoveDownloadDialog = false },
            content = {
                Text(
                    text = stringResource(R.string.remove_download_playlist_confirm, likedSongsTitleStr),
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
                        removeCompletedSpotifyDownloads(context, sortedTracks, spotifyToYtMap)
                    },
                ) {
                    Text(text = stringResource(android.R.string.ok))
                }
            },
        )
    }

    val filteredTracks = remember(sortedTracks, query) {
        val trimmedQuery = query.text.trim()
        if (trimmedQuery.isEmpty()) {
            sortedTracks
        } else {
            sortedTracks.filter { track ->
                track.name.contains(trimmedQuery, ignoreCase = true) ||
                    track.artists.any { it.name.contains(trimmedQuery, ignoreCase = true) } ||
                    (track.album?.name?.contains(trimmedQuery, ignoreCase = true) == true)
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
        with(density) { (if (showSearchSortRow) 168.dp else 112.dp).roundToPx() }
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
        label = "topAppBarContainerColor",
    )
    val backButtonContainerColor by animateColorAsState(
        targetValue = if (isScrolledPastHeader) {
            Color.Transparent
        } else {
            Color.Black.copy(alpha = 0.36f)
        },
        label = "backButtonContainerColor",
    )

    val revealThresholdPx = remember(density) { with(density) { 24.dp.toPx() } }
    val currentShowSearchSortRow by rememberUpdatedState(showSearchSortRow)
    var pullDownAccumulator by remember { mutableFloatStateOf(0f) }
    var justRevealedInCurrentDrag by remember { mutableStateOf(false) }
    val revealNestedScrollConnection = remember(lazyListState, revealThresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    if (justRevealedInCurrentDrag) {
                        return Offset(0f, available.y)
                    }
                    if (!currentShowSearchSortRow &&
                        lazyListState.firstVisibleItemIndex == 0 &&
                        lazyListState.firstVisibleItemScrollOffset == 0
                    ) {
                        pullDownAccumulator += available.y
                        if (pullDownAccumulator >= revealThresholdPx) {
                            isSearchBarRevealed = true
                            justRevealedInCurrentDrag = true
                            pullDownAccumulator = 0f
                        }
                        return Offset(0f, available.y)
                    }
                } else if (available.y < 0f) {
                    pullDownAccumulator = 0f
                    justRevealedInCurrentDrag = false
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pullDownAccumulator = 0f
                justRevealedInCurrentDrag = false
                return Velocity.Zero
            }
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
            // Header
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(spotifyLikedHeaderGradient())
                        .padding(top = systemBarsTopPadding + AppBarHeight + 8.dp, bottom = 12.dp),
                ) {
                    AnimatedVisibility(
                        visible = showSearchSortRow,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column {
                            SpotifyLikedSearchSortRow(
                                query = query,
                                onQueryChange = { query = it },
                                onClearQuery = { query = TextFieldValue() },
                                onSortClick = {
                                    focusManager.clearFocus()
                                    showSortSheet = true
                                },
                                onImeSearch = { keyboardController?.hide() },
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    Text(
                        text = stringResource(R.string.liked_songs_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    val displayCount = if (total > 0) total else tracks.size
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = pluralStringResource(R.plurals.n_song, displayCount, displayCount),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = SpotifyColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    if (!isLoading && tracks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val likedDownloadState = remember(sortedTracks, resolvingTrackIds, spotifyToYtMap, downloads) {
                            computeSpotifyTracksDownloadState(sortedTracks, resolvingTrackIds, spotifyToYtMap, downloads)
                        }
                        val isLikedQueueShuffled = shuffleModeEnabled && (
                            queueTitle == likedSongsTitleStr ||
                                (currentSpotifyId != null && tracks.any { it.id == currentSpotifyId })
                            )
                        SpotifyDetailActionRow(
                            fillMaxWidth = true,
                            shuffleActive = isLikedQueueShuffled,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            onPlayClick = {
                                val queueTracks = if (query.text.isNotBlank()) filteredTracks else sortedTracks
                                if (queueTracks.isNotEmpty()) {
                                    playerConnection.playQueue(
                                        SpotifyLikedSongsQueue(
                                            startIndex = 0,
                                            mapper = viewModel.mapper,
                                            tracks = queueTracks,
                                        ),
                                    )
                                }
                            },
                            onShuffleClick = {
                                val queueTracks = if (query.text.isNotBlank()) filteredTracks else sortedTracks
                                if (queueTracks.isNotEmpty()) {
                                    playerConnection.playQueue(
                                        SpotifyLikedSongsQueue(
                                            startIndex = 0,
                                            mapper = viewModel.mapper,
                                            tracks = queueTracks.shuffled(),
                                        ),
                                        startShuffled = true,
                                    )
                                }
                            },
                            leadingActions = {
                                SpotifyCircularDownloadButton(
                                    downloadState = likedDownloadState,
                                    onDownloadClick = {
                                        downloadJob?.cancel()
                                        downloadJob = coroutineScope.launch {
                                            var resolved = 0
                                            var skipped = 0
                                            try {
                                                sortedTracks.forEach { track ->
                                                    resolvingTrackIds = resolvingTrackIds + track.id
                                                    try {
                                                        val metadata = mapper.mapToYouTube(track)
                                                        if (metadata == null) {
                                                            skipped++
                                                            return@forEach
                                                        }
                                                        resolved++
                                                        downloadUtil.download(metadata)
                                                    } finally {
                                                        resolvingTrackIds = resolvingTrackIds - track.id
                                                    }
                                                }
                                                Timber.d("SpotifyLikedDownload: done — $resolved queued, $skipped skipped")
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
                                        cancelSpotifyPendingDownloads(context, sortedTracks, spotifyToYtMap, downloads)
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

            if (!isLoading && error == null && tracks.isNotEmpty() && filteredTracks.isEmpty()) {
                item(key = "no_search_results") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.no_results_found),
                            color = SpotifyColors.TextSecondary,
                        )
                    }
                }
            }

            // Track list
            itemsIndexed(
                items = filteredTracks,
                key = { index, track -> "liked_${track.id}_$index" },
            ) { index, track ->
                val thumbnailUrl = SpotifyMapper.getTrackThumbnail(track)
                val originalIndex = if (query.text.isNotBlank()) {
                    sortedTracks.indexOf(track).coerceAtLeast(0)
                } else {
                    index
                }

                val isActive = currentSpotifyId != null && currentSpotifyId == track.id
                val trackDownloadState = if (track.id in resolvingTrackIds) {
                    Download.STATE_DOWNLOADING
                } else {
                    spotifyToYtMap[track.id]?.let { downloads[it]?.state }
                }
                val openTrackMenu = {
                    menuState.show {
                        SpotifyTrackMenu(
                            track = track,
                            mapper = mapper,
                            onDismiss = menuState::dismiss,
                            navController = navController,
                        )
                    }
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
                    trailingContent = {
                        androidx.compose.material3.IconButton(
                            onClick = openTrackMenu,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.more_vert),
                                contentDescription = null,
                                tint = SpotifyColors.TextSecondary,
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                playerConnection.playQueue(
                                    SpotifyLikedSongsQueue(
                                        startIndex = originalIndex,
                                        mapper = viewModel.mapper,
                                        tracks = sortedTracks,
                                    ),
                                )
                            },
                            onLongClick = openTrackMenu,
                        )
                        .animateItem(),
                )
            }
        }

        DraggableScrollbar(
            modifier = Modifier
                .padding(LocalPlayerAwareWindowInsets.current.asPaddingValues())
                .align(Alignment.CenterEnd),
            scrollState = lazyListState,
            headerItems = 1,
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
                            text = stringResource(R.string.liked_songs_title),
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

            AnimatedVisibility(
                visible = isScrolledPastHeader && query.text.isNotEmpty(),
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SpotifyColors.Background.copy(alpha = 0.96f))
                        .padding(bottom = 10.dp),
                ) {
                    SpotifyLikedSearchSortRow(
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
            }
        }
    }

    val sortSheetState = rememberMaterialBottomSheetState(initialValue = SheetValue.Hidden)
    LaunchedEffect(showSortSheet) {
        if (showSortSheet) {
            sortSheetState.show()
        } else if (sortSheetState.isVisible) {
            sortSheetState.hide()
        }
    }

    if (showSortSheet || sortSheetState.isVisible) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState = sortSheetState,
            containerColor = SpotifyColors.SurfaceElevated,
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(SpotifyColors.Outline),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.sort_by),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )

                LikedSongsSortOption.entries.forEach { option ->
                    val isSelected = option == sortOption
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onStoredSortTypeChange(option.name)
                                showSortSheet = false
                            }
                            .padding(horizontal = 20.dp, vertical = 15.dp),
                    ) {
                        Text(
                            text = stringResource(option.labelRes),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isSelected) SpotifyColors.Green else Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                painter = painterResource(R.drawable.check),
                                contentDescription = null,
                                tint = SpotifyColors.Green,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyLikedSearchSortRow(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClearQuery: () -> Unit,
    onSortClick: () -> Unit,
    onImeSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .height(38.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.search),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.weight(1f),
            ) {
                if (query.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.find_in_playlist),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(SpotifyColors.Green),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onImeSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.text.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = stringResource(R.string.close),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(role = Role.Button, onClick = onClearQuery),
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(role = Role.Button, onClick = onSortClick)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.sort),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color.White,
            )
        }
    }
}
