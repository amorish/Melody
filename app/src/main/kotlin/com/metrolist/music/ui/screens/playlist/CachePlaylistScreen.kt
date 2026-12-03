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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.HideExplicitKey
import com.metrolist.music.constants.SongSortDescendingKey
import com.metrolist.music.constants.SongSortType
import com.metrolist.music.constants.SongSortTypeKey
import com.metrolist.music.db.entities.Song
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.playback.queues.ListQueue
import com.metrolist.music.ui.component.DraggableScrollbar
import com.metrolist.music.ui.component.EmptyPlaceholder
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.SongListItem
import com.metrolist.music.ui.component.SpotifyCircularBackButton
import com.metrolist.music.ui.component.SpotifyDetailActionRow
import com.metrolist.music.ui.component.SpotifyPlaylistSearchSortRow
import com.metrolist.music.ui.component.SpotifyPlaylistSortSheet
import com.metrolist.music.ui.component.StickyPlaylistSearchOverlay
import com.metrolist.music.ui.component.rememberPullDownSearchConnection
import com.metrolist.music.ui.component.rememberSpotifyHeaderColor
import com.metrolist.music.ui.component.spotifyHeaderGradient
import com.metrolist.music.ui.menu.CachePlaylistMenu
import com.metrolist.music.ui.menu.SelectionSongMenu
import com.metrolist.music.ui.menu.SongMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.CachePlaylistViewModel
import java.time.LocalDateTime

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CachePlaylistScreen(
    navController: NavController,
    viewModel: CachePlaylistViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val cachedSongs by viewModel.cachedSongs.collectAsStateWithLifecycle()

    val (sortType, onSortTypeChange) = rememberEnumPreference(
        SongSortTypeKey,
        SongSortType.CREATE_DATE
    )
    val (sortDescending, onSortDescendingChange) = rememberPreference(SongSortDescendingKey, true)
    val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)

    val sortedSongs = remember(cachedSongs, sortType, sortDescending) {
        val sorted = when (sortType) {
            SongSortType.CREATE_DATE -> cachedSongs.sortedBy { it.song.dateDownload ?: LocalDateTime.MIN }
            SongSortType.NAME -> cachedSongs.sortedBy { it.song.title }
            SongSortType.ARTIST -> cachedSongs.sortedBy { song ->
                song.artists.joinToString(separator = "") { it.name }
            }
            SongSortType.PLAY_TIME -> cachedSongs.sortedBy { it.song.totalPlayTime }
        }
        if (sortDescending) sorted.reversed() else sorted
    }

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSaveable(
        saver = listSaver<MutableList<String>, String>(
            save = { it.toList() },
            restore = { it.toMutableStateList() }
        )
    ) { mutableStateListOf() }
    var selectionAnchorSongId by rememberSaveable { mutableStateOf<String?>(null) }
    val onExitSelectionMode = {
        inSelectMode = false
        selection.clear()
        selectionAnchorSongId = null
    }

    var isSearchBarRevealed by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val showSearchSortRow = isSearchBarRevealed || query.text.isNotEmpty()
    val lazyListState = rememberLazyListState()

    if (query.text.isNotEmpty()) {
        BackHandler {
            query = TextFieldValue()
            focusManager.clearFocus()
        }
    } else if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    }

    val filteredSongs = remember(sortedSongs, query) {
        if (query.text.isEmpty()) sortedSongs
        else sortedSongs.filter { song ->
            song.title.contains(query.text, true) ||
                song.artists.any { it.name.contains(query.text, true) }
        }
    }

    LaunchedEffect(filteredSongs) {
        selection.fastForEachReversed { songId ->
            if (filteredSongs.find { it.id == songId } == null) {
                selection.remove(songId)
            }
        }

        if (selectionAnchorSongId != null && filteredSongs.none { it.id == selectionAnchorSongId }) {
            selectionAnchorSongId = filteredSongs.firstOrNull { it.id in selection }?.id
        }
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
        targetValue = if (isScrolledPastHeader || inSelectMode) {
            SpotifyColors.Background.copy(alpha = 0.96f)
        } else {
            Color.Transparent
        },
        label = "cachePlaylistTopAppBarColor",
    )
    val backButtonContainerColor by animateColorAsState(
        targetValue = if (isScrolledPastHeader || inSelectMode) {
            Color.Transparent
        } else {
            Color.Black.copy(alpha = 0.36f)
        },
        label = "cachePlaylistBackButtonColor",
    )
    val revealNestedScrollConnection = rememberPullDownSearchConnection(
        lazyListState = lazyListState,
        isSearchRowVisible = showSearchSortRow,
        onReveal = { isSearchBarRevealed = true },
    )

    Box(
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
            if (cachedSongs.isEmpty()) {
                item(key = "empty_placeholder") {
                    EmptyPlaceholder(
                        icon = R.drawable.melody_logo_mark,
                        text = stringResource(R.string.playlist_is_empty),
                        modifier = Modifier
                            .padding(top = systemBarsTopPadding + AppBarHeight)
                            .animateItem(),
                    )
                }
            } else {
                item(key = "playlist_header") {
                    CachePlaylistHeader(
                        songs = cachedSongs,
                        context = context,
                        menuState = menuState,
                        topPadding = systemBarsTopPadding + AppBarHeight + 8.dp,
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
                    itemsIndexed(filteredSongs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                    val onCheckedChange: (Boolean) -> Unit = {
                        if (it) {
                            selection.add(song.id)
                        } else {
                            selection.remove(song.id)
                        }
                    }

                    SongListItem(
                        song = song,
                        isActive = song.id == mediaMetadata?.id,
                        isPlaying = isPlaying,
                        showInLibraryIcon = true,
                        trailingContent = {
                            if (inSelectMode) {
                                Checkbox(
                                    checked = song.id in selection,
                                    onCheckedChange = onCheckedChange
                                )
                            } else {
                                IconButton(onClick = {
                                    menuState.show {
                                        SongMenu(
                                            originalSong = song,
                                            onDismiss = menuState::dismiss,
                                            isFromCache = true,
                                        )
                                    }
                                }) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_vert),
                                        contentDescription = null
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .combinedClickable(
                                onClick = {
                                    if (inSelectMode) {
                                        onCheckedChange(song.id !in selection)
                                    } else if (song.id == mediaMetadata?.id) {
                                        playerConnection.togglePlayPause()
                                    } else {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = "Cache Songs",
                                                items = cachedSongs.map { it.toMediaItem() },
                                                startIndex = cachedSongs.indexOfFirst { it.id == song.id },
                                                route = "cache_playlist/cached",
                                            )
                                        )
                                    }
                                },
                                onLongClick = {
                                    if (!inSelectMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        inSelectMode = true
                                        onCheckedChange(true)
                                        selectionAnchorSongId = song.id
                                    } else {
                                        val anchorIndex = selectionAnchorSongId?.let { anchorSongId ->
                                            filteredSongs.indexOfFirst { it.id == anchorSongId }
                                        } ?: -1

                                        if (anchorIndex == -1) {
                                            onCheckedChange(true)
                                            selectionAnchorSongId = song.id
                                        } else {
                                            val range = if (anchorIndex <= index) anchorIndex..index else index..anchorIndex
                                            for (rangeIndex in range) {
                                                val rangeSongId = filteredSongs[rangeIndex].id
                                                if (rangeSongId !in selection) {
                                                    selection.add(rangeSongId)
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                            .animateItem()
                    )
                    }
                }
            }
        }

        DraggableScrollbar(
            modifier = Modifier
                .padding(
                    LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime)
                        .asPaddingValues()
                )
                .align(Alignment.CenterEnd),
            scrollState = lazyListState,
            headerItems = 1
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
                    when {
                        inSelectMode -> {
                            Text(
                                text = pluralStringResource(R.plurals.n_song, selection.size, selection.size),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        isScrolledPastHeader -> {
                            Text(
                                text = stringResource(R.string.cached_playlist),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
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
                            contentColor = Color.White,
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
                                val selectedSongs = filteredSongs.filter { it.id in selection }
                                menuState.show {
                                    SelectionSongMenu(
                                        songSelection = selectedSongs,
                                        onDismiss = menuState::dismiss,
                                        clearAction = onExitSelectionMode,
                                        onRemoveFromCache = {
                                            viewModel.removeSongsFromCache(selectedSongs.map { it.id })
                                        },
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
    }

    SpotifyPlaylistSortSheet(
        visible = showSortSheet,
        onDismiss = { showSortSheet = false },
        options = listOf(
            SongSortType.CREATE_DATE to R.string.sort_by_create_date,
            SongSortType.NAME to R.string.sort_by_name,
            SongSortType.ARTIST to R.string.sort_by_artist,
            SongSortType.PLAY_TIME to R.string.sort_by_play_time,
        ),
        selectedOption = sortType,
        onSelectOption = onSortTypeChange,
        sortDescending = sortDescending,
        onToggleSortDescending = { onSortDescendingChange(!sortDescending) },
    )
}

@Composable
private fun CachePlaylistHeader(
    songs: List<Song>,
    context: android.content.Context,
    menuState: com.metrolist.music.ui.component.MenuState,
    topPadding: Dp,
    showSearchSortRow: Boolean,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClearQuery: () -> Unit,
    onSortClick: () -> Unit,
    onImeSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val downloadUtil = LocalDownloadUtil.current
    val headerTint = rememberSpotifyHeaderColor(songs.firstOrNull()?.thumbnailUrl)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(spotifyHeaderGradient(headerTint))
            .padding(top = topPadding, bottom = 12.dp),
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = songs.first().thumbnailUrl,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        }

        Text(
            text = stringResource(R.string.cached_playlist),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = pluralStringResource(R.plurals.n_song, songs.size, songs.size),
            style = MaterialTheme.typography.bodySmall,
            color = SpotifyColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(modifier = Modifier.height(4.dp))

        val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
        val queueRoute by playerConnection.queueRoute.collectAsStateWithLifecycle()
        val isCacheShuffled = shuffleModeEnabled && queueRoute == "cache_playlist/cached"

        SpotifyDetailActionRow(
            shuffleActive = isCacheShuffled,
            onPlayClick = {
                playerConnection.playQueue(
                    ListQueue(
                        title = "Cache Songs",
                        items = songs.map { it.toMediaItem() },
                        route = "cache_playlist/cached",
                    ),
                )
            },
            onShuffleClick = {
                playerConnection.playQueue(
                    ListQueue(
                        title = "Cache Songs",
                        items = songs.shuffled().map { it.toMediaItem() },
                        route = "cache_playlist/cached",
                    ),
                    startShuffled = true,
                )
            },
            leadingActions = {
                IconButton(
                    onClick = {
                        menuState.show {
                            CachePlaylistMenu(
                                downloadState = Download.STATE_STOPPED,
                                onQueue = {
                                    playerConnection.addToQueue(
                                        songs.map { it.toMediaItem() },
                                    )
                                },
                                onDownload = {
                                    songs.forEach { downloadUtil.download(it) }
                                },
                                onDismiss = { menuState.dismiss() },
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
