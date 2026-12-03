/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.utils.parseCookieString
import com.metrolist.lastfm.LastFmPeriod
import com.metrolist.listenbrainz.ListenBrainzRange
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.CONTENT_TYPE_ARTIST
import com.metrolist.music.constants.GridThumbnailHeight
import com.metrolist.music.constants.InnerTubeCookieKey
import com.metrolist.music.constants.ListThumbnailSize
import com.metrolist.music.constants.StatPeriod
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.models.toMediaMetadata
import com.metrolist.music.playback.queues.ListQueue
import com.metrolist.music.playback.queues.YouTubeQueue
import com.metrolist.music.ui.component.ArtistListItem
import com.metrolist.music.ui.component.ChoiceChipsRow
import com.metrolist.music.ui.component.EmptyPlaceholder
import com.metrolist.music.ui.component.HideOnScrollFAB
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.LocalAlbumsGrid
import com.metrolist.music.ui.component.LocalArtistsGrid
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.LocalSongsGrid
import com.metrolist.music.ui.component.NavigationTitle
import com.metrolist.music.ui.component.PlaylistGridItem
import com.metrolist.music.ui.component.SpotifyErrorState
import com.metrolist.music.ui.component.TimeTransfer
import com.metrolist.music.ui.component.isDeviceOffline
import com.metrolist.music.ui.menu.AlbumMenu
import com.metrolist.music.ui.menu.ArtistMenu
import com.metrolist.music.ui.menu.SongMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.SearchRoutes
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.StatsTab
import com.metrolist.music.viewmodels.StatsViewModel
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.compose.ui.focus.focusRequester

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    navController: NavController,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val sArtists = viewModel.selectedArtists // SnapshotStateList<Artist>

// Helper actions:
    val toggleArtistSelection: (Artist) -> Unit = { artist ->
        if (sArtists.any { it.id == artist.id }) {
            sArtists.removeAll { it.id == artist.id }
        } else {
            sArtists.add(artist)
        }
    }

    val clearArtistSelection: () -> Unit = {
        sArtists.clear()
    }
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection =
        rememberSaveable(
            saver =
                listSaver<MutableList<Long>, Long>(
                    save = { it.toList() },
                    restore = { it.toMutableStateList() },
                ),
        ) { mutableStateListOf() }
    val onExitSelectionMode = {
        inSelectMode = false
        selection.clear()
    }

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isSearching) {
        if (isSearching) {
            focusRequester.requestFocus()
        }
    }
    if (isSearching) {
        BackHandler {
            isSearching = false
            query = TextFieldValue()
        }
    } else if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    }

    val indexChips by viewModel.indexChips.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val listenbrainzRange by viewModel.listenbrainzRange.collectAsStateWithLifecycle()
    val listenbrainzReport by viewModel.listenbrainzReport.collectAsStateWithLifecycle()
    val lastfmPeriod by viewModel.lastfmPeriod.collectAsStateWithLifecycle()
    val lastfmReport by viewModel.lastfmReport.collectAsStateWithLifecycle()
    val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsStateWithLifecycle()
    val mostPlayedSongsStats by viewModel.filteredSongs.collectAsStateWithLifecycle()
    val mostPlayedArtists by viewModel.filteredArtists.collectAsStateWithLifecycle()
    val mostPlayedAlbums by viewModel.filteredAlbums.collectAsStateWithLifecycle()
    val allArtists by viewModel.mostPlayedArtists.collectAsStateWithLifecycle()
    val firstEvent by viewModel.firstEvent.collectAsStateWithLifecycle()
    val weeklyMostPlaylist by viewModel.weeklyMostPlaylist.collectAsStateWithLifecycle()
    val monthlyMostPlaylist by viewModel.monthlyMostPlaylist.collectAsStateWithLifecycle()
    val recapPlaylists by viewModel.recapPlaylists.collectAsStateWithLifecycle()
    val currentDate = LocalDateTime.now()
    val orderedMostPlayedSongs =
        remember(mostPlayedSongsStats, mostPlayedSongs) {
            val songsById = mostPlayedSongs.associateBy { it.song.id }
            mostPlayedSongsStats.mapNotNull { statsSong -> songsById[statsSong.id] }
        }
    val mostPeriodPlaylists = listOfNotNull(weeklyMostPlaylist, monthlyMostPlaylist)
    val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
    val isLoggedIn =
        remember(innerTubeCookie) {
            "SAPISID" in parseCookieString(innerTubeCookie)
        }
    val visibleStatsPlaylists =
        remember(mostPeriodPlaylists, recapPlaylists, isLoggedIn) {
            if (isLoggedIn) {
                (mostPeriodPlaylists + recapPlaylists).distinctBy { it.id }
            } else {
                mostPeriodPlaylists
            }
        }

    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val selectedOption by viewModel.selectedOption.collectAsStateWithLifecycle()

    var showTimeTransfer by rememberSaveable { mutableStateOf(false) }
    var prevOptionOrdinal by rememberSaveable { mutableStateOf<OptionStats?>(null) }
    var prevIndexChips by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(showTimeTransfer) {
        if (showTimeTransfer) {
            if (prevOptionOrdinal == null) prevOptionOrdinal = selectedOption
            if (prevIndexChips == null) prevIndexChips = indexChips
            viewModel.selectedOption.value = OptionStats.CONTINUOUS // "throughout time" in your VM
            viewModel.indexChips.value = StatPeriod.ALL.ordinal // optional: ensure it’s actually “now -> throughout time”
        }
    }

    if (showTimeTransfer) {
        TimeTransfer(
            onDismiss = {
                showTimeTransfer = false
                prevOptionOrdinal?.let { viewModel.selectedOption.value = it }
                prevIndexChips?.let { viewModel.indexChips.value = it }

                // Clear snapshots for the next open
                prevOptionOrdinal = null
                prevIndexChips = null
            },
        )
    }

    LaunchedEffect(Unit) {
        viewModel.syncMostPlaylistsIfNeeded()
    }

    val weeklyDates =
        if (currentDate != null && firstEvent != null) {
            generateSequence(currentDate) { it.minusWeeks(1) }
                .takeWhile { it.isAfter(firstEvent?.event?.timestamp?.minusWeeks(1)) }
                .mapIndexed { index, date ->
                    val endDate = date.plusWeeks(1).minusDays(1).coerceAtMost(currentDate)
                    val formatter = DateTimeFormatter.ofPattern("dd MMM")

                    val startDateFormatted = formatter.format(date)
                    val endDateFormatted = formatter.format(endDate)

                    val startMonth = date.month
                    val endMonth = endDate.month
                    val startYear = date.year
                    val endYear = endDate.year

                    val text =
                        when {
                            startYear != currentDate.year -> "$startDateFormatted, $startYear - $endDateFormatted, $endYear"
                            startMonth != endMonth -> "$startDateFormatted - $endDateFormatted"
                            else -> "${date.dayOfMonth} - $endDateFormatted"
                        }
                    Pair(index, text)
                }.toList()
        } else {
            emptyList()
        }

    val monthlyDates =
        if (currentDate != null && firstEvent != null) {
            generateSequence(
                currentDate.plusMonths(1).withDayOfMonth(1).minusDays(1),
            ) { it.minusMonths(1) }
                .takeWhile {
                    it.isAfter(
                        firstEvent
                            ?.event
                            ?.timestamp
                            ?.withDayOfMonth(1),
                    )
                }.mapIndexed { index, date ->
                    val formatter = DateTimeFormatter.ofPattern("MMM")
                    val formattedDate = formatter.format(date)
                    val text =
                        if (date.year != currentDate.year) {
                            "$formattedDate ${date.year}"
                        } else {
                            formattedDate
                        }
                    Pair(index, text)
                }.toList()
        } else {
            emptyList()
        }

    val yearlyDates =
        if (currentDate != null && firstEvent != null) {
            generateSequence(
                currentDate
                    .plusYears(1)
                    .withDayOfYear(1)
                    .minusDays(1),
            ) { it.minusYears(1) }
                .takeWhile {
                    it.isAfter(
                        firstEvent
                            ?.event
                            ?.timestamp,
                    )
                }.mapIndexed { index, date ->
                    Pair(index, "${date.year}")
                }.toList()
        } else {
            emptyList()
        }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = lazyListState,
            contentPadding =
                LocalPlayerAwareWindowInsets.current
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    .asPaddingValues(),
            modifier =
                Modifier.windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
                ),
        ) {
            val filteredArtists =
                allArtists
                    .map { artistWrapper ->
                        Artist(
                            id = artistWrapper.artist.id,
                            name = artistWrapper.artist.name,
                        )
                    }.filter { artist ->
                        artist.name.contains(query.text, ignoreCase = true)
                    }

            if (!isSearching) {
                item(key = "stats_tab_switcher") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        val tabs = listOf(
                            StatsTab.LOCAL to (R.string.local_stats to R.drawable.trending_up),
                            StatsTab.LISTENBRAINZ to (R.string.listenbrainz_reports to R.drawable.listenbrainz),
                            StatsTab.LASTFM to (R.string.lastfm_reports to R.drawable.lastfm),
                        )
                        tabs.forEach { (tab, labelAndIcon) ->
                            val selected = activeTab == tab
                            Surface(
                                shape = CircleShape,
                                color = if (selected) SpotifyColors.Green else SpotifyColors.SurfaceElevated,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.selectTab(tab) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(labelAndIcon.second),
                                        contentDescription = null,
                                        tint = if (selected) Color.Black else Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(labelAndIcon.first),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color.Black else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == StatsTab.LISTENBRAINZ && !isSearching) {
                item(key = "listenbrainz_period_chips") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        val ranges = listOf(
                            ListenBrainzRange.WEEK to pluralStringResource(R.plurals.n_week, 1, 1),
                            ListenBrainzRange.MONTH to pluralStringResource(R.plurals.n_month, 1, 1),
                            ListenBrainzRange.QUARTER to pluralStringResource(R.plurals.n_month, 3, 3),
                            ListenBrainzRange.HALF_YEAR to pluralStringResource(R.plurals.n_month, 6, 6),
                            ListenBrainzRange.YEAR to pluralStringResource(R.plurals.n_year, 1, 1),
                            ListenBrainzRange.ALL to stringResource(R.string.all_time),
                        )
                        ranges.forEach { (range, label) ->
                            FilterChip(
                                selected = listenbrainzRange == range,
                                onClick = { viewModel.loadListenBrainzReports(range) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SpotifyColors.Green,
                                    selectedLabelColor = Color.Black,
                                ),
                            )
                        }
                    }
                }

                if (listenbrainzReport.isLoading &&
                    listenbrainzReport.topArtists.isEmpty() &&
                    listenbrainzReport.topTracks.isEmpty() &&
                    listenbrainzReport.recentListens.isEmpty()
                ) {
                    item(key = "listenbrainz_loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                        ) {
                            CircularProgressIndicator(color = SpotifyColors.Green)
                        }
                    }
                } else if (listenbrainzReport.hasError) {
                    item(key = "listenbrainz_error") {
                        SpotifyErrorState(
                            isOffline = listenbrainzReport.isOffline || isDeviceOffline(context),
                            onRetry = { viewModel.loadListenBrainzReports() },
                        )
                    }
                } else {
                    if (!listenbrainzReport.isConnected) {
                        item(key = "listenbrainz_connect_card") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SpotifyColors.SurfaceCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(16.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.listenbrainz),
                                        contentDescription = null,
                                        tint = Color(0xFFEB743B),
                                        modifier = Modifier.size(30.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.listenbrainz_reports),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(R.string.listenbrainz_connect_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SpotifyColors.TextSecondary,
                                        )
                                    }
                                    Button(
                                        onClick = { navController.navigate("settings/integrations/listenbrainz") },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color.Black,
                                        ),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.login),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        if (listenbrainzReport.topArtists.isNotEmpty() ||
                            listenbrainzReport.topTracks.isNotEmpty() ||
                            listenbrainzReport.topAlbums.isNotEmpty()
                        ) {
                            item(key = "listenbrainz_global_label") {
                                Text(
                                    text = stringResource(R.string.listenbrainz_global_charts),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SpotifyColors.Green,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }
                    } else {
                        item(key = "listenbrainz_summary_card") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SpotifyColors.SurfaceCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.padding(16.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEB743B).copy(alpha = 0.16f)),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.listenbrainz),
                                            contentDescription = null,
                                            tint = Color(0xFFEB743B),
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@${listenbrainzReport.username}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        val countValue = listenbrainzReport.listenCount ?: 0L
                                        Text(
                                            text = "${NumberFormat.getIntegerInstance().format(countValue)} ${stringResource(R.string.listenbrainz_listens)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SpotifyColors.Green,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        val breakdown = joinByBullet(
                                            listenbrainzReport.artistCount?.takeIf { it > 0L }?.let {
                                                "${NumberFormat.getIntegerInstance().format(it)} ${stringResource(R.string.artists)}"
                                            },
                                            listenbrainzReport.releaseCount?.takeIf { it > 0L }?.let {
                                                "${NumberFormat.getIntegerInstance().format(it)} ${stringResource(R.string.albums)}"
                                            },
                                        )
                                        if (!breakdown.isNullOrBlank()) {
                                            Text(
                                                text = breakdown,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SpotifyColors.TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (listenbrainzReport.topArtists.isEmpty() &&
                            listenbrainzReport.topTracks.isEmpty() &&
                            listenbrainzReport.topAlbums.isEmpty()
                        ) {
                            item(key = "listenbrainz_stats_pending") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SpotifyColors.SurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.listenbrainz_stats_pending),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpotifyColors.TextSecondary,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        }
                    }

                    statsArtistsSection(
                        keyPrefix = "lb",
                        titleRes = R.string.lastfm_top_artists,
                        countUnitRes = R.string.listenbrainz_listens,
                        artists = listenbrainzReport.topArtists.map {
                            StatsChartArtistItem(
                                name = it.name,
                                count = it.listenCount,
                                imageUrl = null,
                            )
                        },
                        navController = navController,
                    )

                    statsTracksSection(
                        keyPrefix = "lb",
                        titleRes = R.string.lastfm_top_tracks,
                        countUnitRes = R.string.listenbrainz_listens,
                        tracks = listenbrainzReport.topTracks.map {
                            StatsChartTrackItem(
                                name = it.name,
                                artistName = it.artistName,
                                count = it.listenCount,
                                imageUrl = it.imageUrl,
                            )
                        },
                        navController = navController,
                    )

                    statsAlbumsSection(
                        keyPrefix = "lb",
                        titleRes = R.string.lastfm_top_albums,
                        albums = listenbrainzReport.topAlbums.map {
                            StatsChartAlbumItem(
                                name = it.name,
                                artistName = it.artistName,
                                count = it.listenCount,
                                imageUrl = it.imageUrl,
                            )
                        },
                        navController = navController,
                    )

                    if (listenbrainzReport.isConnected && listenbrainzReport.recentListens.isNotEmpty()) {
                        item(key = "lb_recent_listens_title") {
                            NavigationTitle(
                                title = stringResource(R.string.listenbrainz_recent_listens),
                            )
                        }
                        itemsIndexed(
                            items = listenbrainzReport.recentListens,
                            key = { index, item -> "lb_recent_${index}_${item.listenedAt}_${item.trackName}" },
                        ) { _, recent ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val q = listOf(recent.artistName, recent.trackName)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" ")
                                        navController.navigate(SearchRoutes.resultRoute(q))
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                AsyncImage(
                                    model = recent.imageUrl,
                                    contentDescription = recent.trackName,
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(R.drawable.cover_art_placeholder),
                                    error = painterResource(R.drawable.cover_art_placeholder),
                                    modifier = Modifier
                                        .size(ListThumbnailSize)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(SpotifyColors.SurfaceElevated),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = recent.trackName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val relativeTime = recent.listenedAt.takeIf { it > 0L }?.let { ts ->
                                        DateUtils.getRelativeTimeSpanString(
                                            ts * 1000L,
                                            System.currentTimeMillis(),
                                            DateUtils.MINUTE_IN_MILLIS,
                                        ).toString()
                                    }
                                    val subtitle = joinByBullet(
                                        recent.artistName.takeIf { it.isNotBlank() },
                                        relativeTime,
                                    )
                                    if (!subtitle.isNullOrBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SpotifyColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (activeTab == StatsTab.LASTFM && !isSearching) {
                if (lastfmReport.isConnected && !lastfmReport.missingCredentials) {
                    item(key = "lastfm_period_chips") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            val periods = listOf(
                                LastFmPeriod.WEEK_1 to pluralStringResource(R.plurals.n_week, 1, 1),
                                LastFmPeriod.MONTH_1 to pluralStringResource(R.plurals.n_month, 1, 1),
                                LastFmPeriod.MONTH_3 to pluralStringResource(R.plurals.n_month, 3, 3),
                                LastFmPeriod.MONTH_6 to pluralStringResource(R.plurals.n_month, 6, 6),
                                LastFmPeriod.YEAR_1 to pluralStringResource(R.plurals.n_year, 1, 1),
                                LastFmPeriod.ALL to stringResource(R.string.all_time),
                            )
                            periods.forEach { (period, label) ->
                                val selected = lastfmPeriod == period
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.loadLastFmReports(period) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SpotifyColors.Green,
                                        selectedLabelColor = Color.Black,
                                    ),
                                )
                            }
                        }
                    }
                }

                if (lastfmReport.isLoading &&
                    lastfmReport.topArtists.isEmpty() &&
                    lastfmReport.topTracks.isEmpty()
                ) {
                    item(key = "lastfm_loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                        ) {
                            CircularProgressIndicator(color = SpotifyColors.Green)
                        }
                    }
                } else if (lastfmReport.hasError) {
                    item(key = "lastfm_error") {
                        SpotifyErrorState(
                            isOffline = lastfmReport.isOffline || isDeviceOffline(context),
                            onRetry = { viewModel.loadLastFmReports() },
                        )
                    }
                } else {
                    if (!lastfmReport.isConnected || lastfmReport.missingCredentials) {
                        item(key = "lastfm_connect_card") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SpotifyColors.SurfaceCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.lastfm),
                                            contentDescription = null,
                                            tint = Color(0xFFD51007),
                                            modifier = Modifier.size(30.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.lastfm_reports),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = if (lastfmReport.missingCredentials) {
                                                    stringResource(R.string.lastfm_api_credentials_hint)
                                                } else {
                                                    stringResource(R.string.lastfm_connect_hint)
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SpotifyColors.TextSecondary,
                                            )
                                        }
                                        Button(
                                            onClick = { navController.navigate("settings/integrations/lastfm") },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = Color.Black,
                                            ),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.login),
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    if (lastfmReport.missingCredentials) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Button(
                                            onClick = { viewModel.selectTab(StatsTab.LISTENBRAINZ) },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SpotifyColors.Green,
                                                contentColor = Color.Black,
                                            ),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.use_free_listenbrainz),
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        lastfmReport.userSummary?.let { summary ->
                            item(key = "lastfm_summary_card") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SpotifyColors.SurfaceCard,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.padding(16.dp),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFD51007).copy(alpha = 0.16f)),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.lastfm),
                                                contentDescription = null,
                                                tint = Color(0xFFD51007),
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "@${summary.name.ifBlank { lastfmReport.username }}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${NumberFormat.getIntegerInstance().format(summary.playcount)} ${stringResource(R.string.lastfm_scrobbles)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SpotifyColors.Green,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    statsArtistsSection(
                        keyPrefix = "lfm",
                        titleRes = R.string.lastfm_top_artists,
                        countUnitRes = R.string.lastfm_scrobbles,
                        artists = lastfmReport.topArtists.map {
                            StatsChartArtistItem(
                                name = it.name,
                                count = it.playcount,
                                imageUrl = it.imageUrl,
                            )
                        },
                        navController = navController,
                    )

                    statsTracksSection(
                        keyPrefix = "lfm",
                        titleRes = R.string.lastfm_top_tracks,
                        countUnitRes = R.string.lastfm_scrobbles,
                        tracks = lastfmReport.topTracks.map {
                            StatsChartTrackItem(
                                name = it.name,
                                artistName = it.artistName,
                                count = it.playcount,
                                imageUrl = it.imageUrl,
                            )
                        },
                        navController = navController,
                    )

                    statsAlbumsSection(
                        keyPrefix = "lfm",
                        titleRes = R.string.lastfm_top_albums,
                        albums = lastfmReport.topAlbums.map {
                            StatsChartAlbumItem(
                                name = it.name,
                                artistName = it.artistName,
                                count = it.playcount,
                                imageUrl = it.imageUrl,
                            )
                        },
                        navController = navController,
                    )
                }
            } else {
            item(key = "choice_chips") {
                ChoiceChipsRow(
                    chips =
                        when (selectedOption) {
                            OptionStats.WEEKS -> {
                                weeklyDates
                            }

                            OptionStats.MONTHS -> {
                                monthlyDates
                            }

                            OptionStats.YEARS -> {
                                yearlyDates
                            }

                            OptionStats.CONTINUOUS -> {
                                listOf(
                                    StatPeriod.WEEK_1.ordinal to
                                        pluralStringResource(
                                            R.plurals.n_week,
                                            1,
                                            1,
                                        ),
                                    StatPeriod.MONTH_1.ordinal to
                                        pluralStringResource(
                                            R.plurals.n_month,
                                            1,
                                            1,
                                        ),
                                    StatPeriod.MONTH_3.ordinal to
                                        pluralStringResource(
                                            R.plurals.n_month,
                                            3,
                                            3,
                                        ),
                                    StatPeriod.MONTH_6.ordinal to
                                        pluralStringResource(
                                            R.plurals.n_month,
                                            6,
                                            6,
                                        ),
                                    StatPeriod.YEAR_1.ordinal to
                                        pluralStringResource(
                                            R.plurals.n_year,
                                            1,
                                            1,
                                        ),
                                    StatPeriod.ALL.ordinal to stringResource(R.string.filter_all),
                                )
                            }
                        },
                    options =
                        listOf(
                            OptionStats.CONTINUOUS to stringResource(id = R.string.continuous),
                            OptionStats.WEEKS to stringResource(R.string.weeks),
                            OptionStats.MONTHS to stringResource(R.string.months),
                            OptionStats.YEARS to stringResource(R.string.years),
                        ),
                    selectedOption = selectedOption,
                    onSelectionChange = {
                        viewModel.selectedOption.value = it
                        viewModel.indexChips.value = 0
                    },
                    currentValue = indexChips,
                    onValueUpdate = { viewModel.indexChips.value = it },
                )
            }

            if (visibleStatsPlaylists.isNotEmpty() && !isSearching && sArtists.isEmpty()) {
                item(key = "mostPeriodPlaylistsTitle") {
                    NavigationTitle(
                        title =
                            pluralStringResource(
                                R.plurals.n_playlist,
                                visibleStatsPlaylists.size,
                                visibleStatsPlaylists.size,
                            ),
                        modifier = Modifier.animateItem(),
                    )
                }

                item(key = "mostPeriodPlaylists") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier.animateItem(),
                    ) {
                        itemsIndexed(
                            items = visibleStatsPlaylists,
                            key = { _, playlist -> playlist.id },
                        ) { _, playlist ->
                            PlaylistGridItem(
                                playlist = playlist,
                                autoPlaylist = true,
                                modifier =
                                    Modifier
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("local_playlist/${playlist.id}")
                                            },
                                        ).animateItem(),
                            )
                        }
                    }
                }
            }

            if (!isSearching) {
                item(key = "mostPlayedSongs") {
                    NavigationTitle(
                        title = "${mostPlayedSongsStats.size} ${stringResource(id = R.string.songs)}",
                        onPlayAllClick =
                            if (orderedMostPlayedSongs.isNotEmpty()) {
                                {
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = context.getString(R.string.most_played_songs),
                                            items = orderedMostPlayedSongs.map { it.toMediaMetadata().toMediaItem() },
                                        ),
                                    )
                                }
                            } else {
                                null
                            },
                        modifier = Modifier.animateItem(),
                    )

                    LazyRow(
                        modifier = Modifier.animateItem(),
                    ) {
                        itemsIndexed(
                            items = mostPlayedSongsStats,
                            key = { index, song -> "${song.id}_$index" },
                        ) { index, song ->
                            LocalSongsGrid(
                                title = "${index + 1}. ${song.title}",
                                subtitle =
                                    joinByBullet(
                                        pluralStringResource(
                                            R.plurals.n_time,
                                            song.songCountListened,
                                            song.songCountListened,
                                        ),
                                        makeTimeString(song.timeListened),
                                    ),
                                thumbnailUrl = song.thumbnailUrl,
                                isActive = song.id == mediaMetadata?.id,
                                isPlaying = isPlaying,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (song.id == mediaMetadata?.id) {
                                                    playerConnection.togglePlayPause()
                                                } else {
                                                    val targetSong = mostPlayedSongs.find { it.id == song.id }
                                                    if (targetSong != null) {
                                                        playerConnection.playQueue(
                                                            YouTubeQueue(
                                                                endpoint = WatchEndpoint(song.id),
                                                                preloadItem = targetSong.toMediaMetadata(),
                                                            ),
                                                        )
                                                    }
                                                }
                                            },
                                            onLongClick = {
                                                val targetSong = mostPlayedSongs.find { it.id == song.id }
                                                if (targetSong != null) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        SongMenu(
                                                            originalSong = targetSong,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                }
                                            },
                                        ).animateItem(),
                            )
                        }

                    }
                }
            }

            if (!isSearching) {
                item(key = "mostPlayedArtists") {
                    NavigationTitle(
                        title = "${mostPlayedArtists.size} ${stringResource(id = R.string.artists)}",
                        modifier = Modifier.animateItem(),
                    )

                    LazyRow(
                        modifier = Modifier.animateItem(),
                    ) {
                        itemsIndexed(
                            items = mostPlayedArtists,
                            key = { _, artist -> artist.id },
                        ) { index, artist ->
                            LocalArtistsGrid(
                                title = "${index + 1}. ${artist.artist.name}",
                                subtitle =
                                    joinByBullet(
                                        pluralStringResource(
                                            R.plurals.n_time,
                                            artist.songCount,
                                            artist.songCount,
                                        ),
                                        makeTimeString(artist.timeListened?.toLong()),
                                    ),
                                thumbnailUrl = artist.artist.thumbnailUrl,
                                modifier =
                                    Modifier
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("artist/${artist.id}")
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    ArtistMenu(
                                                        originalArtist = artist,
                                                        coroutineScope = coroutineScope,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ).animateItem(),
                            )
                        }
                    }
                }
            }

            if (!isSearching) {
                item(key = "mostPlayedAlbums") {
                    NavigationTitle(
                        title = "${mostPlayedAlbums.size} ${stringResource(id = R.string.albums)}",
                        modifier = Modifier.animateItem(),
                    )

                    if (mostPlayedAlbums.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.animateItem(),
                        ) {
                            itemsIndexed(
                                items = mostPlayedAlbums,
                                key = { _, album -> album.id },
                            ) { index, album ->
                                LocalAlbumsGrid(
                                    title = "${index + 1}. ${album.album.title}",
                                    subtitle =
                                        joinByBullet(
                                            pluralStringResource(
                                                R.plurals.n_time,
                                                album.songCountListened ?: 0,
                                                album.songCountListened ?: 0,
                                            ),
                                            makeTimeString(album.timeListened),
                                        ),
                                    thumbnailUrl = album.album.thumbnailUrl,
                                    isActive = album.id == mediaMetadata?.album?.id,
                                    isPlaying = isPlaying,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("album/${album.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = album,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ).animateItem(),
                                )
                            }
                        }
                    }
                }
            }

            if (isSearching) {
                items(
                    items =
                        allArtists.filter { artist ->
                            artist.artist.name.contains(query.text, ignoreCase = true)
                        },
                    key = { "stats_artist_${it.id}" },
                    contentType = { CONTENT_TYPE_ARTIST },
                ) { artist ->
                    val uiArtist = Artist(name = artist.artist.name, id = artist.id)
                    val isChecked = sArtists.any { it.id == uiArtist.id }
                    Row( // Use a row to arrange the checkbox and ArtistListItem horizontally
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    toggleArtistSelection(uiArtist)
                                }.padding(8.dp),
                    ) {
                        ArtistListItem(
                            artist = artist,
                            modifier = Modifier.weight(1f), // Allow ArtistListItem to take remaining space
                        )

                        Checkbox(
                            checked = sArtists.contains(Artist(name = artist.artist.name, id = artist.id)), // Get the current checked state
                            onCheckedChange = {
                                toggleArtistSelection(uiArtist)
                            },
                        )
                    }
                }
            }
            if (query.text.isNotEmpty() && filteredArtists.isEmpty()) {
                item(key = "no_result") {
                    EmptyPlaceholder(
                        icon = R.drawable.search,
                        text = stringResource(R.string.no_results_found),
                    )
                }
            }
            }
        }
        // FAB to shuffle most played songs
        val mostPlayedSongsTitle = stringResource(R.string.most_played_songs)
        if (activeTab == StatsTab.LOCAL && mostPlayedSongsStats.isNotEmpty() && !isSearching) {
            HideOnScrollFAB(
                visible = true,
                lazyListState = lazyListState,
                icon = R.drawable.shuffle,
                onClick = {
                    playerConnection.playQueue(
                        ListQueue(
                            title = mostPlayedSongsTitle,
                            items = mostPlayedSongs.map { it.toMediaMetadata().toMediaItem() }.shuffled(),
                        ),
                    )
                },
            )
        }
    }

    TopAppBar(
        title = {
            if (inSelectMode) {
                Text(pluralStringResource(R.plurals.n_selected, selection.size, selection.size))
            } else if (isSearching) {
                Row {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        colors =
                            TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                            ),
                        modifier =
                            Modifier
                                .weight(1f)
                                .focusRequester(focusRequester),
                    )

                    if (sArtists.isNotEmpty()) {
                        androidx.compose.material3.IconButton(onClick = clearArtistSelection) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = "Clear Artists",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            } else {
                Text(stringResource(R.string.stats))
            }
        },
        navigationIcon = {
            if (inSelectMode) {
                androidx.compose.material3.IconButton(onClick = onExitSelectionMode) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = "Select Button",
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        if (isSearching) {
                            isSearching = false
                            query = TextFieldValue()
                        } else {
                            navController.navigateUp()
                        }
                    },
                    onLongClick = {
                        if (!isSearching) {
                            navController.backToMain()
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back),
                        contentDescription = "Back Button",
                    )
                }
            }
        },
        actions = {
            if (inSelectMode) {
                Checkbox(
                    checked = true,
                    onCheckedChange = {
                    },
                )
                androidx.compose.material3.IconButton(
                    enabled = selection.isNotEmpty(),
                    onClick = {
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = "More Button",
                    )
                }
            } else if (!isSearching) {
                when (activeTab) {
                    StatsTab.LOCAL -> {
                        androidx.compose.material3.IconButton(
                            onClick = { isSearching = true },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.search),
                                contentDescription = "Search Button",
                            )
                        }
                        IconButton(
                            onClick = { showTimeTransfer = true },
                            onLongClick = { showTimeTransfer = true },
                        ) {
                            Icon(
                                painterResource(R.drawable.sync),
                                contentDescription = "Time Transfer",
                            )
                        }
                    }
                    StatsTab.LISTENBRAINZ -> {
                        androidx.compose.material3.IconButton(
                            onClick = { viewModel.loadListenBrainzReports() },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.refresh),
                                contentDescription = null,
                            )
                        }
                    }
                    StatsTab.LASTFM -> {
                        androidx.compose.material3.IconButton(
                            onClick = { viewModel.loadLastFmReports() },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.refresh),
                                contentDescription = null,
                            )
                        }
                    }
                }
            }
        },
    )
}

private data class StatsChartArtistItem(
    val name: String,
    val count: Long,
    val imageUrl: String?,
)

private data class StatsChartTrackItem(
    val name: String,
    val artistName: String,
    val count: Long,
    val imageUrl: String?,
)

private data class StatsChartAlbumItem(
    val name: String,
    val artistName: String,
    val count: Long,
    val imageUrl: String?,
)

private fun LazyListScope.statsArtistsSection(
    keyPrefix: String,
    @StringRes titleRes: Int,
    @StringRes countUnitRes: Int,
    artists: List<StatsChartArtistItem>,
    navController: NavController,
) {
    if (artists.isEmpty()) return
    item(key = "${keyPrefix}_top_artists_title") {
        NavigationTitle(title = stringResource(titleRes))
    }
    item(key = "${keyPrefix}_top_artists_row") {
        val countUnit = stringResource(countUnitRes)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = artists,
                key = { index, artist -> "${keyPrefix}_artist_${index}_${artist.name}" },
            ) { index, artist ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(GridThumbnailHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            navController.navigate(SearchRoutes.resultRoute(artist.name))
                        }
                        .padding(4.dp),
                ) {
                    AsyncImage(
                        model = artist.imageUrl,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.artist),
                        error = painterResource(R.drawable.artist),
                        modifier = Modifier
                            .size(GridThumbnailHeight - 16.dp)
                            .clip(CircleShape)
                            .background(SpotifyColors.SurfaceElevated),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${index + 1}. ${artist.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    if (artist.count > 0L) {
                        Text(
                            text = "${NumberFormat.getIntegerInstance().format(artist.count)} $countUnit",
                            style = MaterialTheme.typography.labelSmall,
                            color = SpotifyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.statsTracksSection(
    keyPrefix: String,
    @StringRes titleRes: Int,
    @StringRes countUnitRes: Int,
    tracks: List<StatsChartTrackItem>,
    navController: NavController,
) {
    if (tracks.isEmpty()) return
    item(key = "${keyPrefix}_top_tracks_title") {
        NavigationTitle(title = stringResource(titleRes))
    }
    itemsIndexed(
        items = tracks,
        key = { index, track -> "${keyPrefix}_track_${index}_${track.name}_${track.artistName}" },
    ) { index, track ->
        val countUnit = stringResource(countUnitRes)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val q = listOf(track.artistName, track.name)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    navController.navigate(SearchRoutes.resultRoute(q))
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (index < 3) SpotifyColors.Green else SpotifyColors.TextSecondary,
                modifier = Modifier.width(28.dp),
            )
            AsyncImage(
                model = track.imageUrl,
                contentDescription = track.name,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.cover_art_placeholder),
                error = painterResource(R.drawable.cover_art_placeholder),
                modifier = Modifier
                    .size(ListThumbnailSize)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SpotifyColors.SurfaceElevated),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = joinByBullet(
                    track.artistName.takeIf { it.isNotBlank() },
                    track.count.takeIf { it > 0L }?.let {
                        "${NumberFormat.getIntegerInstance().format(it)} $countUnit"
                    },
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SpotifyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.statsAlbumsSection(
    keyPrefix: String,
    @StringRes titleRes: Int,
    albums: List<StatsChartAlbumItem>,
    navController: NavController,
) {
    if (albums.isEmpty()) return
    item(key = "${keyPrefix}_top_albums_title") {
        NavigationTitle(title = stringResource(titleRes))
    }
    item(key = "${keyPrefix}_top_albums_row") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = albums,
                key = { index, album -> "${keyPrefix}_album_${index}_${album.name}" },
            ) { index, album ->
                Column(
                    modifier = Modifier
                        .width(GridThumbnailHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val q = listOf(album.artistName, album.name)
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                            navController.navigate(SearchRoutes.resultRoute(q))
                        }
                        .padding(4.dp),
                ) {
                    AsyncImage(
                        model = album.imageUrl,
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.cover_art_placeholder),
                        error = painterResource(R.drawable.cover_art_placeholder),
                        modifier = Modifier
                            .size(GridThumbnailHeight - 16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SpotifyColors.SurfaceElevated),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${index + 1}. ${album.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val albumSub = joinByBullet(
                        album.artistName.takeIf { it.isNotBlank() },
                        album.count.takeIf { it > 0L }?.let {
                            NumberFormat.getIntegerInstance().format(it)
                        },
                    )
                    if (!albumSub.isNullOrBlank()) {
                        Text(
                            text = albumSub,
                            style = MaterialTheme.typography.labelSmall,
                            color = SpotifyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

enum class OptionStats { WEEKS, MONTHS, YEARS, CONTINUOUS }
