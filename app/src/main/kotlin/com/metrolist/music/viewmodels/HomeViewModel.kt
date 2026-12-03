/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.SongItem
import kotlinx.coroutines.flow.combine
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.models.filterExplicit
import com.metrolist.innertube.models.filterVideoSongs
import com.metrolist.innertube.models.filterYoutubeShorts
import com.metrolist.innertube.pages.ExplorePage
import com.metrolist.innertube.pages.HomePage
import com.metrolist.innertube.utils.completed
import com.metrolist.music.constants.EnableSpotifyKey
import com.metrolist.music.constants.SpotifyHomeOnlyKey
import com.metrolist.music.constants.HideExplicitKey
import com.metrolist.music.constants.HideVideoSongsKey
import com.metrolist.music.constants.HideYoutubeShortsKey
import com.metrolist.music.constants.InnerTubeCookieKey
import com.metrolist.music.constants.QuickPicks
import com.metrolist.music.constants.QuickPicksKey
import com.metrolist.music.constants.ShowWrappedCardKey
import com.metrolist.music.constants.SpotifyAccessTokenKey
import com.metrolist.music.constants.SpotifyAvatarUrlKey
import com.metrolist.music.utils.SpotifyTokenManager
import com.metrolist.music.constants.SpotifyTokenExpiryKey
import com.metrolist.music.constants.SpotifyUserIdKey
import com.metrolist.music.constants.SpotifyUsernameKey
import com.metrolist.music.constants.UseSpotifyHomeKey
import com.metrolist.music.constants.WrappedSeenKey
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.Album
import com.metrolist.music.db.entities.LocalItem
import com.metrolist.music.db.entities.Song
import com.metrolist.music.db.entities.SpeedDialItem
import com.metrolist.spotify.NewReleasesResponse
import com.metrolist.spotify.models.SpotifyAlbum
import com.metrolist.spotify.models.SpotifyArtist
import com.metrolist.spotify.models.SpotifyHomeFeedItem
import com.metrolist.spotify.models.SpotifyHomeFeedSection
import com.metrolist.spotify.models.SpotifyImage
import com.metrolist.spotify.models.SpotifyPlaylist
import com.metrolist.spotify.models.SpotifyPlaylistOwner
import com.metrolist.spotify.models.SpotifyPlaylistTracksRef
import com.metrolist.spotify.models.SpotifyTrack
import com.metrolist.music.extensions.filterVideoSongs
import com.metrolist.music.extensions.toEnum
import com.metrolist.music.models.SectionType
import com.metrolist.music.models.SimilarRecommendation
import com.metrolist.music.models.SpotifyHomeSection
import com.metrolist.music.models.toMediaMetadata
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.playback.SpotifyYouTubeMapper
import com.metrolist.music.playback.queues.ListQueue
import com.metrolist.music.playback.queues.SpotifyPlaylistQueue
import com.metrolist.music.playback.queues.SpotifyQueue
import com.metrolist.music.playback.queues.YouTubeQueue
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.ui.screens.wrapped.WrappedAudioService
import com.metrolist.music.ui.screens.wrapped.WrappedManager
import com.metrolist.music.utils.NetworkConnectivityObserver
import com.metrolist.music.utils.SyncUtils
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.safeDataStoreEdit
import com.metrolist.music.utils.get
import com.metrolist.music.playback.SpotifyProfileCache
import com.metrolist.music.utils.reportException
import com.metrolist.spotify.Spotify
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.serialization.json.Json
import com.metrolist.music.constants.AccountNameKey

data class DailyDiscoverItem(
    val seed: Song,
    val recommendation: YTItem,
    val relatedEndpoint: BrowseEndpoint?
)

data class CommunityPlaylistItem(
    val playlist: PlaylistItem,
    val songs: List<SongItem>
)

internal fun buildSpeedDialItems(
    pinned: List<YTItem>,
    keepListening: List<YTItem>,
    quickPicks: List<YTItem>,
    home: List<YTItem>,
): List<YTItem> =
    (pinned + keepListening + quickPicks + home)
        .distinctBy { it.id }
        .take(27)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    val database: MusicDatabase,
    val syncUtils: SyncUtils,
    val wrappedManager: WrappedManager,
    private val wrappedAudioService: WrappedAudioService,
    private val networkConnectivity: NetworkConnectivityObserver,
) : ViewModel() {
    val isRefreshing = MutableStateFlow(false)
    val isLoading = MutableStateFlow(false)
    val isRandomizing = MutableStateFlow(false)
    val isNetworkConnected: StateFlow<Boolean> = networkConnectivity.networkStatus
    val homeError = MutableStateFlow(false)
    val homeOfflineError = MutableStateFlow(false)

    private val quickPicksEnum = context.dataStore.data.map {
        it[QuickPicksKey].toEnum(QuickPicks.QUICK_PICKS)
    }.distinctUntilChanged()

    val quickPicks = MutableStateFlow<List<Song>?>(null)
    val recentlyPlayed = MutableStateFlow<List<Song>?>(null)
    val dailyDiscover = MutableStateFlow<List<DailyDiscoverItem>?>(null)
    val forgottenFavorites = MutableStateFlow<List<Song>?>(null)
    val keepListening = MutableStateFlow<List<LocalItem>?>(null)
    val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
    val accountPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
    val homePage = MutableStateFlow<HomePage?>(null)
    val explorePage = MutableStateFlow<ExplorePage?>(null)
    val communityPlaylists = MutableStateFlow<List<CommunityPlaylistItem>?>(null)
    val selectedChip = MutableStateFlow<HomePage.Chip?>(null)
    private val previousHomePage = MutableStateFlow<HomePage?>(null)

    // Official API data for podcast sections
    val savedPodcastShows = MutableStateFlow<List<com.metrolist.innertube.models.PodcastItem>>(emptyList())
    val episodesForLater = MutableStateFlow<List<SongItem>>(emptyList())

    val allLocalItems = MutableStateFlow<List<LocalItem>>(emptyList())
    val allYtItems = MutableStateFlow<List<YTItem>>(emptyList())

    val pinnedSpeedDialItems: StateFlow<List<SpeedDialItem>> =
        database.speedDialDao.getAll()
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val speedDialItems: StateFlow<List<YTItem>> =
        combine(
            database.speedDialDao.getAll(),
            keepListening,
            quickPicks,
            homePage,
        ) { pinned, keepListening, quick, home ->
            buildSpeedDialItems(
                pinned = pinned.map { it.toYTItem() },
                keepListening =
                    keepListening.orEmpty().mapNotNull { item ->
                        when (item) {
                            is Song ->
                                SongItem(
                                    id = item.id,
                                    title = item.title,
                                    artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                    thumbnail = item.thumbnailUrl ?: "",
                                )

                            is Album ->
                                AlbumItem(
                                    browseId = item.id,
                                    playlistId = item.album.playlistId ?: "",
                                    title = item.title,
                                    artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                    year = item.album.year,
                                    thumbnail = item.thumbnailUrl ?: "",
                                )

                            is com.metrolist.music.db.entities.Artist ->
                                ArtistItem(
                                    id = item.id,
                                    title = item.title,
                                    thumbnail = item.thumbnailUrl,
                                    shuffleEndpoint = null,
                                    radioEndpoint = null,
                                )

                            else -> null
                        }
                    },
                quickPicks =
                    quick.orEmpty().map { song ->
                        SongItem(
                            id = song.id,
                            title = song.title,
                            artists = song.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = song.thumbnailUrl ?: "",
                        )
                    },
                home = home?.sections.orEmpty().flatMap { it.items },
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    suspend fun getRandomItem(): YTItem? {
        try {
            isRandomizing.value = true
            // Visual feedback for the animation
            kotlinx.coroutines.delay(1000)

            val userSongs = mutableListOf<YTItem>()
            val otherSources = mutableListOf<YTItem>()

            quickPicks.value?.let { songs ->
                userSongs.addAll(songs.map { song ->
                    SongItem(
                        id = song.id,
                        title = song.title,
                        artists = song.artists.map { Artist(name = it.name, id = it.id) },
                        thumbnail = song.thumbnailUrl ?: "",
                        explicit = false
                    )
                })
            }

            keepListening.value?.let { items ->
                items.forEach { item ->
                    when (item) {
                        is Song -> userSongs.add(SongItem(
                            id = item.id,
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = item.thumbnailUrl ?: "",
                            explicit = false
                        ))
                        is Album -> otherSources.add(AlbumItem(
                            browseId = item.id,
                            playlistId = item.album.playlistId ?: "",
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            year = item.album.year,
                            thumbnail = item.thumbnailUrl ?: ""
                        ))
                        is com.metrolist.music.db.entities.Artist -> otherSources.add(ArtistItem(
                            id = item.id,
                            title = item.title,
                            thumbnail = item.thumbnailUrl,
                            shuffleEndpoint = null,
                            radioEndpoint = null
                        ))
                        else -> {}
                    }
                }
            }

            otherSources.addAll(allYtItems.value)

            // Probability: 80% User Songs, 20% Other Sources
            val item = if (userSongs.isNotEmpty() && (otherSources.isEmpty() || Random.nextFloat() < 0.8f)) {
                userSongs.distinctBy { it.id }.shuffled().firstOrNull()
            } else {
                otherSources.distinctBy { it.id }.shuffled().firstOrNull()
            } ?: userSongs.firstOrNull() ?: otherSources.firstOrNull()

            return item
        } finally {
            isRandomizing.value = false
        }
    }

    val accountName = MutableStateFlow("Guest")
    val accountImageUrl = MutableStateFlow<String?>(null)

    // Spotify home sections: populated when UseSpotifyHomeKey is enabled
    val spotifyHomeSections = MutableStateFlow<List<SpotifyHomeSection>?>(null)
    val useSpotifyHome: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        val enabled = prefs[EnableSpotifyKey] ?: false
        val useForHome = prefs[UseSpotifyHomeKey] ?: false
        val hasToken = (prefs[SpotifyAccessTokenKey] ?: "").isNotEmpty()
        enabled && useForHome && hasToken
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Lazily, false)

    val spotifyHomeOnly: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        val enabled = prefs[EnableSpotifyKey] ?: false
        val useForHome = prefs[UseSpotifyHomeKey] ?: false
        val homeOnly = prefs[SpotifyHomeOnlyKey] ?: false
        val hasToken = (prefs[SpotifyAccessTokenKey] ?: "").isNotEmpty()
        enabled && useForHome && homeOnly && hasToken
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Lazily, false)

    /** Set of speed dial item ids (used to show Pin/Unpin for Spotify playlists in home section). */
    val pinnedSpeedDialIds: StateFlow<Set<String>> = database.speedDialDao.getAll()
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

	val showWrappedCard: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        val showWrappedPref = prefs[ShowWrappedCardKey] ?: false
        val seen = prefs[WrappedSeenKey] ?: false
        val isBeforeDate = LocalDate.now().isBefore(LocalDate.of(2026, 2, 1))

        isBeforeDate && (!seen || showWrappedPref)
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    val wrappedSeen: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[WrappedSeenKey] ?: false
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    fun togglePin(item: YTItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val speedDialItem = SpeedDialItem.fromYTItem(item)
            val isPinned = database.speedDialDao.isPinned(speedDialItem.id).first()
            if (isPinned) {
                database.speedDialDao.delete(speedDialItem.id)
            } else {
                database.speedDialDao.insert(speedDialItem)
            }
        }
    }

    /**
     * Toggles pin state for a Spotify playlist (e.g. Made for You, Discover Weekly).
     * Works when Spotify-only home is enabled so that playlists can be pinned from the Spotify section.
     */
    fun togglePin(spotifyPlaylist: SpotifyPlaylist) {
        viewModelScope.launch(Dispatchers.IO) {
            val speedDialItem = SpeedDialItem.fromSpotifyPlaylist(spotifyPlaylist)
            val isPinned = database.speedDialDao.isPinned(speedDialItem.id).first()
            if (isPinned) {
                database.speedDialDao.delete(speedDialItem.id)
            } else {
                database.speedDialDao.insert(speedDialItem)
            }
        }
    }

    fun markWrappedAsSeen() {
        viewModelScope.launch(Dispatchers.IO) {
            context.safeDataStoreEdit {
                it[WrappedSeenKey] = true
            }
        }
    }
    private suspend fun getDailyDiscover() {
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val likedSongs = database.likedSongsByCreateDateAsc().first()
        if (likedSongs.isEmpty()) return

        val seeds = likedSongs.shuffled().distinctBy { it.id }.take(5)
        
        // Use a synchronized list to collect results safely from concurrent coroutines
        val items = java.util.Collections.synchronizedList(mutableListOf<DailyDiscoverItem>())

        kotlinx.coroutines.coroutineScope {
            seeds.map { seed ->
                launch(Dispatchers.IO) {
                    val endpoint = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
                    if (endpoint != null) {
                        YouTube.related(endpoint).onSuccess { page ->
                            val recommendations = page.songs
                                .filter { item ->
                                    if (hideVideoSongs && item.isVideoSong) return@filter false
                                    if (item.explicit) return@filter false
                                    true
                                }
                                .shuffled()

                            // Simple check to avoid immediate duplicate of seed
                            val recommendation = recommendations.firstOrNull { rec ->
                                rec.id != seed.id
                            }

                            if (recommendation != null) {
                                items.add(
                                    DailyDiscoverItem(
                                        seed = seed,
                                        recommendation = recommendation,
                                        relatedEndpoint = endpoint
                                    )
                                )
                            }
                        }
                    }
                }
            }.forEach { it.join() }
        }
        
        // Final deduplication just in case multiple seeds recommended the same song
        dailyDiscover.value = items.toList().distinctBy { it.recommendation.id }.shuffled()
    }

    private suspend fun getQuickPicks() {
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        when (quickPicksEnum.first()) {
            QuickPicks.QUICK_PICKS -> {
                val relatedSongs = database.quickPicks().first().filterVideoSongs(hideVideoSongs)
                val forgotten = database.forgottenFavorites().first().filterVideoSongs(hideVideoSongs).take(8)

                // Get similar songs from YouTube based on recent listening
                val recentSong = database.latestEvent().first()?.song
                val ytSimilarSongs = mutableListOf<Song>()

                if (recentSong != null) {
                    val endpoint = YouTube.next(WatchEndpoint(videoId = recentSong.id)).getOrNull()?.relatedEndpoint
                    if (endpoint != null) {
                        YouTube.related(endpoint).onSuccess { page ->
                            // Convert YouTube songs to local Song format if they exist in database
                            page.songs.take(10).forEach { ytSong ->
                                database.song(ytSong.id).first()?.let { localSong ->
                                    if (!hideVideoSongs || !localSong.song.isVideo) {
                                        ytSimilarSongs.add(localSong)
                                    }
                                }
                            }
                        }
                    }
                }

                // Combine all sources and remove duplicates
                val combined = (relatedSongs + forgotten + ytSimilarSongs)
                    .distinctBy { it.id }
                    .shuffled()
                    .take(20)

                quickPicks.value = combined.ifEmpty { relatedSongs.shuffled().take(20) }
            }
            QuickPicks.LAST_LISTEN -> {
                val song = database.latestEvent().first()?.song
                if (song != null && database.hasRelatedSongs(song.id)) {
                    quickPicks.value = database.getRelatedSongs(song.id).first().filterVideoSongs(hideVideoSongs).shuffled().take(20)
                }
            }
        }
    }

    private suspend fun getCommunityPlaylists() {
        val fromTimeStamp = LocalDateTime.now().minusWeeks(4)
        val artistSeeds = database.mostPlayedArtists(fromTimeStamp, limit = 10).first()
            .filter { it.artist.isYouTubeArtist }
            .shuffled().take(3)
        val songSeeds = database.mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 5, offset = 0, toTimeStamp = LocalDateTime.now()).first()
            .shuffled().take(2)

        val candidatePlaylists = java.util.Collections.synchronizedList(mutableListOf<PlaylistItem>())

        kotlinx.coroutines.coroutineScope {
            artistSeeds.map { seed ->
                launch(Dispatchers.IO) {
                    YouTube.artist(seed.id).onSuccess { page ->
                        page.sections.forEach { section ->
                            section.items.filterIsInstance<PlaylistItem>().forEach { playlist ->
                                if (playlist.author?.name != "YouTube Music" && 
                                    playlist.author?.name != "YouTube" && 
                                    playlist.author?.name != "Playlist" &&
                                    playlist.author?.name != seed.artist.name &&
                                    !playlist.id.startsWith("RD") &&
                                    !playlist.id.startsWith("OLAK")
                                ) {
                                    candidatePlaylists.add(playlist)
                                }
                            }
                        }
                    }
                }
            }
            
            songSeeds.map { seed ->
                launch(Dispatchers.IO) {
                    val endpoint = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
                    if (endpoint != null) {
                        YouTube.related(endpoint).onSuccess { page ->
                            page.playlists.forEach { playlist ->
                                if (playlist.author?.name != "YouTube Music" && 
                                    playlist.author?.name != "YouTube" && 
                                    playlist.author?.name != "Playlist" &&
                                    !playlist.id.startsWith("RD") &&
                                    !playlist.id.startsWith("OLAK")
                                ) {
                                    candidatePlaylists.add(playlist)
                                }
                            }
                        }
                    }
                }
            }
        }

        val uniqueCandidates = candidatePlaylists.distinctBy { it.id }.shuffled().take(5)

        val playlists = java.util.Collections.synchronizedList(mutableListOf<CommunityPlaylistItem>())

        kotlinx.coroutines.coroutineScope {
            uniqueCandidates.map { playlist ->
                launch(Dispatchers.IO) {
                    YouTube.playlist(playlist.id).onSuccess { page ->
                        val songs = page.songs.take(10)
                        if (songs.isNotEmpty()) {
                            // Use song count from the playlist page if available, otherwise use original
                            val songCountText = page.playlist.songCountText ?: playlist.songCountText
                            val updatedPlaylist = playlist.copy(songCountText = songCountText)
                            playlists.add(CommunityPlaylistItem(updatedPlaylist, songs))
                        }
                    }
                }
            }.forEach { it.join() }
        }

        communityPlaylists.value = playlists.shuffled()
    }

    private suspend fun load() {
        isLoading.value = true
        homeError.value = false
        homeOfflineError.value = false
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
        val fromTimeStamp = LocalDateTime.now().minusWeeks(2)

        // Read Spotify preferences directly from DataStore to avoid StateFlow race condition
        val prefs = context.dataStore.data.first()
        val spotifyEnabled = prefs[EnableSpotifyKey] ?: false
        val spotifyUseForHome = prefs[UseSpotifyHomeKey] ?: false
        val spotifyHomeOnlyPref = prefs[SpotifyHomeOnlyKey] ?: false
        val spotifyHasToken = (prefs[SpotifyAccessTokenKey] ?: "").isNotEmpty()
        val isSpotifyHome = spotifyEnabled && spotifyUseForHome && spotifyHasToken
        val isSpotifyOnly = isSpotifyHome && spotifyHomeOnlyPref

        // Local play history — always loaded regardless of Spotify mode
        recentlyPlayed.value = database.events().first()
            .distinctBy { it.song.id }
            .take(40)
            .map { it.song }
            .filterVideoSongs(hideVideoSongs)

        // When Spotify-only mode is active, skip all YouTube-based content
        if (!isSpotifyOnly) {
            getQuickPicks()
            getDailyDiscover()
            getCommunityPlaylists()
            forgottenFavorites.value = database.forgottenFavorites().first().filterVideoSongs(hideVideoSongs).shuffled().take(20)

            val keepListeningSongs = database.mostPlayedSongs(fromTimeStamp, limit = 15, offset = 5).first().filterVideoSongs(hideVideoSongs).shuffled().take(10)
            val keepListeningAlbums = database.mostPlayedAlbums(fromTimeStamp, limit = 8, offset = 2).first().filter { it.album.thumbnailUrl != null }.shuffled().take(5)
            val keepListeningArtists = database.mostPlayedArtists(fromTimeStamp).first().filter { it.artist.isYouTubeArtist && it.artist.thumbnailUrl != null }.shuffled().take(5)
            keepListening.value = (keepListeningSongs + keepListeningAlbums + keepListeningArtists).shuffled()

            if (YouTube.cookie != null) {
                viewModelScope.launch(Dispatchers.IO) { loadAccountInfo() }
                viewModelScope.launch(Dispatchers.IO) { loadAccountPlaylists() }
            }

            viewModelScope.launch(Dispatchers.IO) {
            val artistRecommendations = database.mostPlayedArtists(fromTimeStamp, limit = 15).first()
                .filter { it.artist.isYouTubeArtist }
                .shuffled().take(4)
                .mapNotNull {
                    val items = mutableListOf<YTItem>()
                    YouTube.artist(it.id).onSuccess { page ->
                        page.sections.takeLast(3).forEach { section ->
                            items += section.items
                        }
                    }
                    SimilarRecommendation(
                        title = it,
                        items = items
                            .distinctBy { item -> item.id }
                            .filterExplicit(hideExplicit)
                            .filterVideoSongs(hideVideoSongs)
                            .shuffled()
                            .take(12)
                            .ifEmpty { return@mapNotNull null }
                    )
                }

            val songRecommendations = database.mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 15, offset = 0, toTimeStamp = LocalDateTime.now()).first()
                .filter { it.album != null }
                .shuffled().take(3)
                .mapNotNull { song ->
                    val endpoint = YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()?.relatedEndpoint ?: return@mapNotNull null
                    val page = YouTube.related(endpoint).getOrNull() ?: return@mapNotNull null
                    SimilarRecommendation(
                        title = song,
                        items = (page.songs.shuffled().take(10) +
                                page.albums.shuffled().take(5) +
                                page.artists.shuffled().take(3) +
                                page.playlists.shuffled().take(3))
                            .distinctBy { it.id }
                            .filterExplicit(hideExplicit)
                            .filterVideoSongs(hideVideoSongs)
                            .shuffled()
                            .ifEmpty { return@mapNotNull null }
                    )
                }

            val albumRecommendations = database.mostPlayedAlbums(fromTimeStamp, limit = 10).first()
                .filter { it.album.thumbnailUrl != null && !it.id.startsWith("spotify:") }
                .shuffled().take(2)
                .mapNotNull { album ->
                    val items = mutableListOf<YTItem>()
                    YouTube.album(album.id).onSuccess { page ->
                        page.otherVersions.let { items += it }
                    }
                    album.artists.firstOrNull()?.id?.let { artistId ->
                        YouTube.artist(artistId).onSuccess { page ->
                            page.sections.lastOrNull()?.items?.let { items += it }
                        }
                    }
                    SimilarRecommendation(
                        title = album,
                        items = items
                            .distinctBy { it.id }
                            .filterExplicit(hideExplicit)
                            .filterVideoSongs(hideVideoSongs)
                            .shuffled()
                            .take(10)
                            .ifEmpty { return@mapNotNull null }
                    )
                }

                similarRecommendations.value = (artistRecommendations + songRecommendations + albumRecommendations).shuffled()
            }
        }

        // Load remote content: Spotify or YouTube depending on preference
        Timber.d("spotifyHome: gate isSpotifyHome=$isSpotifyHome isSpotifyOnly=$isSpotifyOnly")
        val onlineNow = networkConnectivity.isCurrentlyConnected()
        if (isSpotifyHome) {
            if (!onlineNow) {
                Timber.w("spotifyHome: device offline before load")
                spotifyHomeSections.value = null
                homePage.value = null
                explorePage.value = null
                homeOfflineError.value = true
                homeError.value = true
            } else if (SpotifyTokenManager.ensureAuthenticated()) {
                Timber.d("spotifyHome: auth OK, loading Spotify sections")
                loadSpotifyHomeSections(hideExplicit)
            } else if (!isSpotifyOnly) {
                Timber.d("spotifyHome: falling back to YouTube home (auth failed)")
                spotifyHomeSections.value = null
                YouTube.home().onSuccess { page ->
                    homePage.value = page.copy(
                        sections = page.sections.mapNotNull { section ->
                            val filteredItems = section.items.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts)
                            if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
                        }
                    )
                }.onFailure {
                    homeOfflineError.value = !networkConnectivity.isCurrentlyConnected()
                    homeError.value = true
                    reportException(it)
                }
            } else {
                homeOfflineError.value = !networkConnectivity.isCurrentlyConnected()
                homeError.value = true
            }
        } else if (!isSpotifyOnly) {
            Timber.d("spotifyHome: loading YouTube home")
            spotifyHomeSections.value = null

            if (!onlineNow) {
                homePage.value = null
                homeOfflineError.value = true
                homeError.value = true
            } else {
                YouTube.home().onSuccess { page ->
                    homePage.value = page.copy(
                        sections = page.sections.mapNotNull { section ->
                            val filteredItems = section.items.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts)
                            if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
                        }
                    )
                }.onFailure {
                    homeOfflineError.value = !networkConnectivity.isCurrentlyConnected()
                    homeError.value = true
                    reportException(it)
                }
            }
        }

        if (!isSpotifyOnly) {
            allLocalItems.value = (quickPicks.value.orEmpty() + forgottenFavorites.value.orEmpty() + keepListening.value.orEmpty())
                .filter { it is Song || it is Album }
            allYtItems.value = similarRecommendations.value?.flatMap { it.items }.orEmpty() +
                    homePage.value?.sections?.flatMap { it.items }.orEmpty()
        }

        isLoading.value = false

        // Load YouTube explore (mood & genres) in the background — it is also shown
        // alongside Spotify home sections, but never in Spotify-only mode.
        // dailyDiscover, communityPlaylists and similarRecommendations already ran
        // synchronously above (gated by !isSpotifyOnly); they are no longer re-run here.
        if (!isSpotifyOnly) {
            viewModelScope.launch(Dispatchers.IO) {
                YouTube.explore().onSuccess { page ->
                    explorePage.value = page.copy(
                        newReleaseAlbums = page.newReleaseAlbums.filterExplicit(hideExplicit)
                    )
                }.onFailure { reportException(it) }
            }
        }
    }

    private suspend fun loadSpotifyHomeSections(hideExplicit: Boolean) {
        Timber.d("spotifyHome: loadSpotifyHomeSections() START (hideExplicit=$hideExplicit)")
        val sections = mutableListOf<SpotifyHomeSection>()
        var anyRemoteSuccess = false

        try {
            val (profileTracks, profileArtists, likedResult, newReleasesResult, homeResult, userPlaylists) = coroutineScope {
                val topTracksDeferred = async { SpotifyProfileCache.getTopTracks(context, database, limit = 25) }
                val topArtistsDeferred = async { SpotifyProfileCache.getTopArtists(context, database, limit = 10) }
                val likedDeferred = async { Spotify.likedSongs(limit = 25) }
                val newReleasesDeferred = async { Spotify.newReleases(limit = 20) }
                val homeDeferred = async { Spotify.home(sectionItemsLimit = 10) }
                val myPlaylistsDeferred = async {
                    buildList {
                        var offset = 0
                        while (offset < 150) {
                            val page = Spotify.myPlaylists(limit = 50, offset = offset).getOrNull() ?: break
                            addAll(page.items)
                            if (page.items.size < 50 || offset + page.items.size >= page.total) break
                            offset += 50
                        }
                    }.distinctBy { it.id }
                }
                SpotifyHomeFetchBundle(
                    topTracks = topTracksDeferred.await(),
                    topArtists = topArtistsDeferred.await(),
                    likedTracks = likedDeferred.await().getOrNull()?.items.orEmpty().map { it.track },
                    newReleases = newReleasesDeferred.await(),
                    home = homeDeferred.await(),
                    userPlaylists = myPlaylistsDeferred.await(),
                )
            }

            val likedArtById = likedResult
                .filter { !it.album?.images.isNullOrEmpty() }
                .associate { it.id to it.album }

            val rawTopTracks = (if (hideExplicit) profileTracks.filter { !it.explicit } else profileTracks)
                .distinctBy { it.id }
            val topTracks = rawTopTracks.map { track ->
                if (!track.album?.images.isNullOrEmpty()) {
                    track
                } else {
                    likedArtById[track.id]?.let { albumWithArt -> track.copy(album = albumWithArt) } ?: track
                }
            }
            if (topTracks.isNotEmpty()) {
                sections.add(SpotifyHomeSection(
                    title = "spotify_top_tracks",
                    type = SectionType.TRACKS,
                    tracks = topTracks,
                ))
            }

            newReleasesResult.onSuccess { newReleases ->
                anyRemoteSuccess = true
                val albums = newReleases.albums?.items.orEmpty().distinctBy { it.id }
                if (albums.isNotEmpty()) {
                    sections.add(SpotifyHomeSection(
                        title = "spotify_new_releases",
                        type = SectionType.ALBUMS,
                        albums = albums,
                    ))
                }
            }.onFailure { e ->
                Timber.e(e, "spotifyHome: newReleases() FAILED — ${e.javaClass.simpleName}: ${e.message}")
            }

            homeResult.onSuccess { feed ->
                anyRemoteSuccess = true
                Timber.d("spotifyHome: home() OK — greeting='${feed.greeting}' rawSections=${feed.sections.size}")
                val madeForPlaylistIds = feed.sections
                    .flatMap { it.items }
                    .filterIsInstance<SpotifyHomeFeedItem.Playlist>()
                    .filter {
                        !it.madeForUsername.isNullOrBlank() ||
                            it.format.orEmpty().contains("mix", ignoreCase = true) ||
                            it.format.orEmpty().contains("radio", ignoreCase = true)
                    }
                    .map { it.id }
                    .toSet()

                val convertedSections = mergeFeedSectionsByTitle(feed.sections)
                    .mapNotNull(::convertHomeSection)

                val normalizedSections = mergeAndNormalizeSpotifyHomeSections(
                    sections = convertedSections,
                    madeForPlaylistIds = madeForPlaylistIds,
                )
                sections.addAll(normalizedSections)
            }.onFailure { e ->
                Timber.e(e, "spotifyHome: home() FAILED — ${e.javaClass.simpleName}: ${e.message}")
            }

            if (sections.isNotEmpty()) {
                spotifyHomeSections.value = sections.toList()
            }

            // Supplement missing signature Spotify Home shelves (Throwback, Today's biggest hits,
            // Best of artists, Albums featuring songs you like, Charts) when web-player GQL omits them.
            val existingTitles = sections.map { it.title.trim().lowercase() }
            fun hasTitleMatching(vararg needles: String): Boolean =
                existingTitles.any { t -> needles.any { n -> t.contains(n) } }

            val likedTracks = (if (hideExplicit) likedResult.filter { !it.explicit } else likedResult)
                .distinctBy { it.id }
            val seedTracks = (topTracks + likedTracks).distinctBy { it.id }

            val albumsFeaturingLiked =
                if (!hasTitleMatching("albums featuring", "albums you")) {
                    seedTracks.mapNotNull { track ->
                        val simpleAlbum = track.album ?: return@mapNotNull null
                        if (simpleAlbum.id.isBlank() || simpleAlbum.name.isBlank()) return@mapNotNull null
                        SpotifyAlbum(
                            id = simpleAlbum.id,
                            name = simpleAlbum.name,
                            albumType = simpleAlbum.albumType,
                            artists = simpleAlbum.artists.ifEmpty { track.artists },
                            images = simpleAlbum.images,
                            releaseDate = simpleAlbum.releaseDate,
                            uri = simpleAlbum.uri,
                        )
                    }.distinctBy { it.id }.take(15)
                } else {
                    emptyList()
                }

            val seedArtistNames =
                (profileArtists.map { it.name } + seedTracks.flatMap { t -> t.artists.map { it.name } })
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .take(5)

            val (bestOfPlaylists, hitsPlaylists, chartsPlaylists, throwbackPlaylists) = coroutineScope {
                val bestOfDeferred = async {
                    if (hasTitleMatching("best of artists", "this is") || seedArtistNames.isEmpty()) {
                        emptyList()
                    } else {
                        seedArtistNames.map { artistName ->
                            async {
                                val results = Spotify.search(
                                    query = "This Is $artistName",
                                    types = listOf("playlist"),
                                    limit = 3,
                                ).getOrNull()?.playlists?.items.orEmpty()
                                results.firstOrNull {
                                    it.name.contains("this is", ignoreCase = true) &&
                                        it.owner?.displayName.equals("Spotify", ignoreCase = true)
                                } ?: results.firstOrNull {
                                    it.name.contains("this is", ignoreCase = true)
                                } ?: results.firstOrNull()
                            }
                        }.awaitAll().filterNotNull().distinctBy { it.id }
                    }
                }
                val hitsDeferred = async {
                    if (hasTitleMatching("biggest hits", "top hits")) {
                        emptyList()
                    } else {
                        Spotify.editorialPlaylistsByQueries(
                            categoryId = "pop",
                            queries = listOf("Today's Top Hits", "Hot Hits", "Mega Hit Mix", "Pop Rising"),
                            limitPerQuery = 4,
                            maxTotal = 12,
                        ).getOrNull().orEmpty()
                    }
                }
                val chartsDeferred = async {
                    if (hasTitleMatching("chart")) {
                        emptyList()
                    } else {
                        Spotify.spotifyChartsPlaylists(limit = 12).getOrNull().orEmpty()
                    }
                }
                val throwbackDeferred = async {
                    if (hasTitleMatching("throwback")) {
                        emptyList()
                    } else {
                        Spotify.editorialPlaylistsByQueries(
                            categoryId = "decades",
                            queries = listOf("All Out 10s", "All Out 2000s", "Timeless Love Songs", "Throwback"),
                            limitPerQuery = 4,
                            maxTotal = 12,
                        ).getOrNull().orEmpty()
                    }
                }
                listOf(
                    bestOfDeferred.await(),
                    hitsDeferred.await(),
                    chartsDeferred.await(),
                    throwbackDeferred.await(),
                )
            }

            if (bestOfPlaylists.size >= 2) {
                anyRemoteSuccess = true
                sections.add(SpotifyHomeSection(
                    title = "spotify_best_of_artists",
                    type = SectionType.PLAYLISTS,
                    playlists = bestOfPlaylists,
                ))
            }
            if (albumsFeaturingLiked.size >= 2) {
                sections.add(SpotifyHomeSection(
                    title = "spotify_albums_featuring_liked",
                    type = SectionType.ALBUMS,
                    albums = albumsFeaturingLiked,
                ))
            }
            if (hitsPlaylists.size >= 2) {
                anyRemoteSuccess = true
                sections.add(SpotifyHomeSection(
                    title = "spotify_todays_biggest_hits",
                    type = SectionType.PLAYLISTS,
                    playlists = hitsPlaylists,
                ))
            }
            if (chartsPlaylists.size >= 2) {
                anyRemoteSuccess = true
                sections.add(SpotifyHomeSection(
                    title = "spotify_charts",
                    type = SectionType.PLAYLISTS,
                    playlists = chartsPlaylists,
                ))
            }
            if (throwbackPlaylists.size >= 2) {
                anyRemoteSuccess = true
                sections.add(SpotifyHomeSection(
                    title = "spotify_throwback",
                    type = SectionType.PLAYLISTS,
                    playlists = throwbackPlaylists,
                ))
            }

            // Ensure Discover Weekly lives inside a grouped personalized shelf (never single in its own section)
            val hasDiscoverWeekly = sections.any { section ->
                section.playlists.any { it.name.contains("discover weekly", ignoreCase = true) }
            }
            val discoverWeeklyPlaylist = if (!hasDiscoverWeekly) {
                userPlaylists.firstOrNull {
                    it.name.equals("Discover Weekly", ignoreCase = true) ||
                        it.name.contains("discover weekly", ignoreCase = true)
                } ?: Spotify.search("Discover Weekly", types = listOf("playlist"), limit = 5)
                    .getOrNull()
                    ?.playlists
                    ?.items
                    ?.firstOrNull {
                        it.name.equals("Discover Weekly", ignoreCase = true) &&
                            (it.owner?.id == "spotify" || it.owner?.displayName.equals("Spotify", ignoreCase = true))
                    }
            } else {
                null
            }
            if (discoverWeeklyPlaylist != null) {
                anyRemoteSuccess = true
                val madeForIdx = sections.indexOfFirst {
                    it.type == SectionType.PLAYLISTS &&
                        (it.title.contains("made for", ignoreCase = true) ||
                            it.title == "spotify_made_for_you" ||
                            it.title.contains("pick", ignoreCase = true) ||
                            it.title.contains("mix", ignoreCase = true))
                }
                if (madeForIdx >= 0) {
                    val existingSection = sections[madeForIdx]
                    sections[madeForIdx] = existingSection.copy(
                        playlists = (listOf(discoverWeeklyPlaylist) + existingSection.playlists).distinctBy { it.id },
                    )
                } else {
                    val dailyMix = Spotify.search("Daily Mix", types = listOf("playlist"), limit = 4)
                        .getOrNull()
                        ?.playlists
                        ?.items
                        ?.filter { it.owner?.id == "spotify" || it.owner?.displayName.equals("Spotify", ignoreCase = true) }
                        .orEmpty()
                    val grouped = (listOf(discoverWeeklyPlaylist) + dailyMix).distinctBy { it.id }
                    if (grouped.size >= 2) {
                        sections.add(
                            SpotifyHomeSection(
                                title = "spotify_made_for_you",
                                type = SectionType.PLAYLISTS,
                                playlists = grouped,
                            ),
                        )
                    } else if (hitsPlaylists.isNotEmpty()) {
                        val idx = sections.indexOfFirst { it.title == "spotify_todays_biggest_hits" }
                        if (idx >= 0) {
                            sections[idx] = sections[idx].copy(
                                playlists = (listOf(discoverWeeklyPlaylist) + sections[idx].playlists).distinctBy { it.id },
                            )
                        }
                    }
                }
            }

            // Surface user's Wrapped / Your Top Songs (2026, 2025, 2024...) playlists in a section if present
            val wrappedRegex = Regex("""(?i)\b(wrapped|your top songs(\s+of)?|top songs(\s+of)?)\b""")
            val yearRegex = Regex("""\b(20\d{2})\b""")
            val wrappedPlaylists = (userPlaylists + sections.flatMap { it.playlists })
                .distinctBy { it.id }
                .filter { pl ->
                    val name = pl.name
                    wrappedRegex.containsMatchIn(name) &&
                        yearRegex.containsMatchIn(name)
                }
                .sortedByDescending { pl ->
                    yearRegex.find(pl.name)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                }
            if (wrappedPlaylists.isNotEmpty()) {
                anyRemoteSuccess = true
                sections.add(
                    1.coerceAtMost(sections.size),
                    SpotifyHomeSection(
                        title = "spotify_wrapped_top_songs",
                        type = SectionType.PLAYLISTS,
                        playlists = wrappedPlaylists,
                    ),
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "spotifyHome: loadSpotifyHomeSections() threw ${e.javaClass.simpleName}: ${e.message}")
            reportException(e)
        }

        if (sections.isEmpty() && !anyRemoteSuccess) {
            homeOfflineError.value = !networkConnectivity.isCurrentlyConnected()
            homeError.value = true
        }

        Timber.d("spotifyHome: loadSpotifyHomeSections() END — final sections=${sections.size}")
        spotifyHomeSections.value = sections.ifEmpty { null }
        if (sections.isEmpty()) Timber.w("spotifyHome: flow set to NULL — UI will show empty/error state")

        homePage.value = null
        explorePage.value = null
    }

    private data class SpotifyHomeFetchBundle(
        val topTracks: List<SpotifyTrack>,
        val topArtists: List<SpotifyArtist>,
        val likedTracks: List<SpotifyTrack>,
        val newReleases: Result<NewReleasesResponse>,
        val home: Result<com.metrolist.spotify.models.SpotifyHomeFeed>,
        val userPlaylists: List<SpotifyPlaylist> = emptyList(),
    )

    /**
     * Spotify's GQL `home` feed frequently emits multiple separate sections with identical
     * titles (e.g. several "Made for you" radio/mix shelves of 1 card each).
     * Merging by normalized title before type conversion consolidates duplicate rows early.
     */
    private fun mergeFeedSectionsByTitle(
        rawSections: List<SpotifyHomeFeedSection>,
    ): List<SpotifyHomeFeedSection> {
        val grouped = linkedMapOf<String, SpotifyHomeFeedSection>()
        for (raw in rawSections) {
            val trimmedTitle = raw.title?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            if (raw.items.isEmpty()) continue
            val key = trimmedTitle.lowercase()
            val existing = grouped[key]
            grouped[key] = if (existing == null) {
                raw.copy(
                    title = trimmedTitle,
                    items = raw.items.distinctBy { it.uri },
                )
            } else {
                existing.copy(
                    items = (existing.items + raw.items).distinctBy { it.uri },
                    totalCount = existing.totalCount + raw.totalCount,
                )
            }
        }
        return grouped.values.toList()
    }

    private fun mergeAndNormalizeSpotifyHomeSections(
        sections: List<SpotifyHomeSection>,
        madeForPlaylistIds: Set<String> = emptySet(),
    ): List<SpotifyHomeSection> {
        val mergedByTitleAndType = linkedMapOf<Pair<String, SectionType>, SpotifyHomeSection>()
        for (section in sections) {
            val deduped = section.dedupedItems()
            if (deduped.itemCount() == 0) continue
            val key = deduped.title.trim().lowercase() to deduped.type
            val existing = mergedByTitleAndType[key]
            mergedByTitleAndType[key] = existing?.mergeWith(deduped) ?: deduped
        }

        val working = mergedByTitleAndType.values.toMutableList()
        val strayIndices = mutableListOf<Int>()
        val strayPlaylists = mutableListOf<SpotifyPlaylist>()

        working.forEachIndexed { index, section ->
            if (isSingleItemRadioOrMixSection(section, madeForPlaylistIds)) {
                strayIndices.add(index)
                strayPlaylists.addAll(section.playlists)
            }
        }

        if (strayPlaylists.isNotEmpty()) {
            val madeForIndex = working.indexOfFirst {
                it.type == SectionType.PLAYLISTS &&
                    it.title.trim().equals("Made for you", ignoreCase = true)
            }
            if (madeForIndex >= 0) {
                val existingMadeFor = working[madeForIndex]
                working[madeForIndex] = existingMadeFor.copy(
                    playlists = (existingMadeFor.playlists + strayPlaylists).distinctBy { it.id },
                )
                strayIndices.asReversed().forEach { working.removeAt(it) }
            } else if (strayPlaylists.distinctBy { it.id }.size >= 2) {
                val insertAt = strayIndices.first()
                working[insertAt] = SpotifyHomeSection(
                    title = "Made for you",
                    type = SectionType.PLAYLISTS,
                    playlists = strayPlaylists.distinctBy { it.id },
                )
                strayIndices.drop(1).asReversed().forEach { working.removeAt(it) }
            }
        }

        // Drop any stray 1-item rows left after grouping so Home only renders multi-card shelves.
        return working.filter { it.itemCount() >= 2 }
    }

    private fun isSingleItemRadioOrMixSection(
        section: SpotifyHomeSection,
        madeForPlaylistIds: Set<String>,
    ): Boolean {
        if (section.type != SectionType.PLAYLISTS || section.playlists.size != 1) return false
        val normalizedTitle = section.title.trim().lowercase()
        if (normalizedTitle == "made for you") return false
        val playlist = section.playlists.first()
        if (playlist.id in madeForPlaylistIds) return true
        val playlistName = playlist.name.lowercase()
        val ownerName = playlist.owner?.displayName?.trim().orEmpty()
        return normalizedTitle.startsWith("more like") ||
            normalizedTitle.startsWith("because you") ||
            normalizedTitle.startsWith("based on") ||
            normalizedTitle.startsWith("picked for") ||
            normalizedTitle.contains("made for") ||
            normalizedTitle.contains("mix") ||
            normalizedTitle.contains("radio") ||
            (ownerName.equals("Spotify", ignoreCase = true) && (
                playlistName.contains("radio") ||
                    playlistName.contains("mix") ||
                    playlistName.contains("daylist") ||
                    playlistName.contains("discover") ||
                    playlistName.contains("release radar")
                ))
    }

    private fun SpotifyHomeSection.itemCount(): Int =
        when (type) {
            SectionType.TRACKS -> tracks.size
            SectionType.ARTISTS -> artists.size
            SectionType.ALBUMS -> albums.size
            SectionType.PLAYLISTS -> playlists.size
        }

    private fun SpotifyHomeSection.dedupedItems(): SpotifyHomeSection =
        when (type) {
            SectionType.TRACKS -> copy(tracks = tracks.distinctBy { it.id })
            SectionType.ARTISTS -> copy(artists = artists.distinctBy { it.id })
            SectionType.ALBUMS -> copy(albums = albums.distinctBy { it.id })
            SectionType.PLAYLISTS -> copy(playlists = playlists.distinctBy { it.id })
        }

    private fun SpotifyHomeSection.mergeWith(other: SpotifyHomeSection): SpotifyHomeSection =
        when (type) {
            SectionType.TRACKS -> copy(tracks = (tracks + other.tracks).distinctBy { it.id })
            SectionType.ARTISTS -> copy(artists = (artists + other.artists).distinctBy { it.id })
            SectionType.ALBUMS -> copy(albums = (albums + other.albums).distinctBy { it.id })
            SectionType.PLAYLISTS -> copy(playlists = (playlists + other.playlists).distinctBy { it.id })
        }

    /**
     * Converts a Spotify home-feed section (mixed types, Spotify-localized title)
     * into our [SpotifyHomeSection] model. Picks the dominant content type when
     * a section is heterogeneous and filters items to that type — Shorts sections
     * and episode-only sections are skipped (no title / not playable as tracks).
     */
    private fun convertHomeSection(feedSection: SpotifyHomeFeedSection): SpotifyHomeSection? {
        val title = feedSection.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        val playlists = feedSection.items.filterIsInstance<SpotifyHomeFeedItem.Playlist>()
        val albums = feedSection.items.filterIsInstance<SpotifyHomeFeedItem.Album>()
        val artists = feedSection.items.filterIsInstance<SpotifyHomeFeedItem.Artist>()

        val counts = listOf(
            SectionType.PLAYLISTS to playlists.size,
            SectionType.ALBUMS to albums.size,
            SectionType.ARTISTS to artists.size,
        )
        val (dominant, size) = counts.maxByOrNull { it.second } ?: return null
        if (size == 0) return null

        return when (dominant) {
            SectionType.PLAYLISTS -> SpotifyHomeSection(
                title = title,
                type = SectionType.PLAYLISTS,
                playlists = playlists.map(::toSpotifyPlaylist),
            )
            SectionType.ALBUMS -> SpotifyHomeSection(
                title = title,
                type = SectionType.ALBUMS,
                albums = albums.map(::toSpotifyAlbum),
            )
            SectionType.ARTISTS -> SpotifyHomeSection(
                title = title,
                type = SectionType.ARTISTS,
                artists = artists.map(::toSpotifyArtist),
            )
            SectionType.TRACKS -> null
        }
    }

    private fun toSpotifyPlaylist(p: SpotifyHomeFeedItem.Playlist): SpotifyPlaylist =
        SpotifyPlaylist(
            id = p.id,
            name = p.name,
            description = p.description,
            images = p.imageUrl?.let { listOf(SpotifyImage(url = it)) } ?: emptyList(),
            owner = p.ownerName?.let { SpotifyPlaylistOwner(displayName = it) },
            tracks = SpotifyPlaylistTracksRef(total = p.totalCount),
            uri = p.uri,
        )

    private fun toSpotifyAlbum(a: SpotifyHomeFeedItem.Album): SpotifyAlbum =
        SpotifyAlbum(
            id = a.id,
            name = a.name,
            albumType = a.albumType,
            artists = a.artists,
            images = a.imageUrl?.let { listOf(SpotifyImage(url = it)) } ?: emptyList(),
            uri = a.uri,
        )

    private fun toSpotifyArtist(ar: SpotifyHomeFeedItem.Artist): SpotifyArtist =
        SpotifyArtist(
            id = ar.id,
            name = ar.name,
            images = ar.imageUrl?.let { listOf(SpotifyImage(url = it)) } ?: emptyList(),
            uri = ar.uri,
        )

    private val _isLoadingMore = MutableStateFlow(false)
    fun loadMoreYouTubeItems(continuation: String?) {
        if (continuation == null || _isLoadingMore.value) return
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingMore.value = true
            val nextSections = YouTube.home(continuation).getOrNull() ?: run {
                _isLoadingMore.value = false
                return@launch
            }

            homePage.value = nextSections.copy(
                chips = homePage.value?.chips,
                sections = (homePage.value?.sections.orEmpty() + nextSections.sections).mapNotNull { section ->
                    val filteredItems = section.items
                        .filterOutNulls()
                        .filterExplicit(hideExplicit)
                        .filterVideoSongs(hideVideoSongs)
                        .filterYoutubeShorts(hideYoutubeShorts)
                    if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
                }
            )
            _isLoadingMore.value = false
        }
    }

    fun toggleChip(chip: HomePage.Chip?) {
        if (chip == null || chip == selectedChip.value && previousHomePage.value != null) {
            homePage.value = previousHomePage.value
            previousHomePage.value = null
            selectedChip.value = null
            return
        }

        if (selectedChip.value == null) {
            previousHomePage.value = homePage.value
        }

        viewModelScope.launch(Dispatchers.IO) {
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
            val nextSections = YouTube.home(params = chip.endpoint?.params).getOrNull() ?: return@launch

            homePage.value = nextSections.copy(
                chips = homePage.value?.chips,
                sections = nextSections.sections.mapNotNull { section ->
                    section.copy(items = section.items.filterOutNulls().filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts))
                }
            )
            selectedChip.value = chip

            // Fetch podcast-specific data when podcasts chip is selected
            if (chip.title.contains("Podcast", ignoreCase = true)) {
                fetchPodcastData()
            }
        }
    }

    private suspend fun fetchPodcastData() {
        // Fetch saved podcast shows from official API
        YouTube.savedPodcastShows().onSuccess { shows ->
            savedPodcastShows.value = shows.filterOutNulls()
        }.onFailure {
            reportException(it)
        }

        // Fetch episodes for later from official API
        YouTube.episodesForLater().onSuccess { episodes ->
            episodesForLater.value = episodes.filterOutNulls()
        }.onFailure {
            reportException(it)
        }
    }

    private suspend fun loadAccountInfo() {
        val spotifyToken = context.dataStore.get(SpotifyAccessTokenKey, "")
        if (spotifyToken.isNotEmpty()) return
        YouTube.accountInfo().onSuccess { info ->
            accountName.value = info.name
            accountImageUrl.value = info.thumbnailUrl
        }.onFailure {
            reportException(it)
        }
    }

    private val playlistCacheJson = Json { ignoreUnknownKeys = true }
    private val playlistCacheKey = androidx.datastore.preferences.core.stringPreferencesKey("spotify_cached_playlists_json")

    private suspend fun loadCachedPlaylists(): List<SpotifyPlaylist> {
        return try {
            val prefs = context.dataStore.data.first()
            val jsonStr = prefs[playlistCacheKey] ?: return emptyList()
            playlistCacheJson.decodeFromString<List<SpotifyPlaylist>>(jsonStr)
        } catch (e: Exception) {
            Timber.w(e, "HomeVM: failed to load cached playlists")
            emptyList()
        }
    }

    private suspend fun loadAccountPlaylists() {
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
        YouTube.library("FEmusic_liked_playlists").completed().onSuccess {
            accountPlaylists.value = it.items.filterIsInstance<PlaylistItem>()
                .filterOutNulls()
                .filterNot { it.id == "SE" }
                .filterYoutubeShorts(hideYoutubeShorts)
        }.onFailure {
            reportException(it)
        }
    }

    /**
     * Safely filters out null items from a list whose type says non-null
     * but may contain nulls at runtime due to JSON parsing.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> List<T>.filterOutNulls(): List<T> =
        (this as List<T?>).filterNotNull()

    fun refresh() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch(Dispatchers.IO) {
            // If a chip is selected, reload the chip's content instead of the default home
            val currentChip = selectedChip.value
            if (currentChip != null) {
                val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
                val nextSections = YouTube.home(params = currentChip.endpoint?.params).getOrNull()
                if (nextSections != null) {
                    homePage.value = nextSections.copy(
                        chips = homePage.value?.chips,
                        sections = nextSections.sections.mapNotNull { section ->
                            section.copy(items = section.items.filterOutNulls().filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts))
                        }
                    )
                }
            } else {
                load()
            }
            isRefreshing.value = false
        }
        // Run sync when user manually refreshes
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.tryAutoSync()
        }
    }

    fun shuffleHome(playerConnection: PlayerConnection?) {
        if (playerConnection == null || isRandomizing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            isRandomizing.value = true
            try {
                val prefs = context.dataStore.data.first()
                val spotifyActive = (prefs[EnableSpotifyKey] == true) &&
                    !prefs[SpotifyAccessTokenKey].isNullOrEmpty() &&
                    (prefs[UseSpotifyHomeKey] != false)

                if (spotifyActive) {
                    val sectionTracks = spotifyHomeSections.value
                        .orEmpty()
                        .filter { it.type == SectionType.TRACKS }
                        .flatMap { it.tracks }
                    val cachedTop = SpotifyProfileCache.getTopTracks(context, database, limit = 25)
                    val likedFallback = if (sectionTracks.isEmpty() && cachedTop.isEmpty()) {
                        Spotify.likedSongs(limit = 50).getOrNull()?.items.orEmpty().map { it.track }
                    } else {
                        emptyList()
                    }
                    val candidateTracks = (sectionTracks + cachedTop + likedFallback)
                        .distinctBy { it.id }
                        .shuffled()
                    if (candidateTracks.isNotEmpty()) {
                        val mapper = SpotifyYouTubeMapper(database)
                        withContext(Dispatchers.Main) {
                            playerConnection.playQueue(
                                SpotifyPlaylistQueue(
                                    playlistId = "home_shuffle",
                                    initialTracks = candidateTracks,
                                    startIndex = 0,
                                    mapper = mapper,
                                    title = context.getString(com.metrolist.music.R.string.shuffle),
                                ),
                                startShuffled = true,
                            )
                        }
                        return@launch
                    }
                }

                val ytItems = allYtItems.value.filterIsInstance<SongItem>()
                val dbSongs = database.allSongs().first()
                val localSongs = (quickPicks.value.orEmpty() +
                    keepListening.value.orEmpty().filterIsInstance<Song>() +
                    dbSongs)
                    .distinctBy { it.id }

                val queue =
                    when {
                        localSongs.isNotEmpty() -> {
                            ListQueue(
                                title = context.getString(com.metrolist.music.R.string.shuffle),
                                items = localSongs.shuffled().map { it.toMediaItem() },
                            )
                        }
                        ytItems.isNotEmpty() -> {
                            val picked = ytItems.random()
                            YouTubeQueue(
                                picked.endpoint ?: WatchEndpoint(videoId = picked.id),
                                picked.toMediaMetadata(),
                            )
                        }
                        else -> null
                    }
                if (queue != null) {
                    withContext(Dispatchers.Main) {
                        playerConnection.playQueue(queue, startShuffled = true)
                    }
                }
            } finally {
                isRandomizing.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        wrappedManager.dispose()
    }

    init {
        // Run sync in separate coroutine with cooldown to avoid blocking UI
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.tryAutoSync()
        }

        var wasOffline = !networkConnectivity.networkStatus.value
        viewModelScope.launch(Dispatchers.IO) {
            networkConnectivity.networkStatus.collect { isConnected ->
                if (!isConnected) {
                    wasOffline = true
                } else if (wasOffline) {
                    wasOffline = false
                    refresh()
                }
            }
        }

        // Prepare wrapped data in background
        viewModelScope.launch(Dispatchers.IO) {
            showWrappedCard.collect { shouldShow ->
                if (shouldShow && !wrappedManager.state.value.isDataReady) {
                    try {
                        wrappedManager.prepare()
                        val state = wrappedManager.state.first { it.isDataReady }
                        val trackMap = state.trackMap
                        if (trackMap.isNotEmpty()) {
                            val firstTrackId = trackMap.entries.first().value
                            wrappedAudioService.prepareTrack(firstTrackId)
                        }
                    } catch (e: Exception) {
                        reportException(e)
                    }
                }
            }
        }

        // Listen for cookie changes and reload account data
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map {
                    Triple(
                        it[SpotifyAccessTokenKey] ?: "",
                        it[SpotifyUsernameKey] ?: "",
                        it[SpotifyAvatarUrlKey] ?: "",
                    )
                }
                .distinctUntilChanged()
                .collect { (token, username, avatarUrl) ->
                    if (token.isNotEmpty()) {
                        if (username.isNotBlank()) accountName.value = username
                        if (avatarUrl.isNotBlank()) accountImageUrl.value = avatarUrl
                        if (avatarUrl.isBlank() || username.isBlank()) {
                            if (SpotifyTokenManager.ensureAuthenticated()) {
                                Spotify.me().onSuccess { user ->
                                    val fetchedName = user.displayName ?: user.id
                                    val fetchedAvatar = user.images.maxByOrNull { it.width ?: 0 }?.url
                                        ?: user.images.firstOrNull()?.url
                                        ?: ""
                                    accountName.value = fetchedName
                                    accountImageUrl.value = fetchedAvatar.ifBlank { null }
                                    context.safeDataStoreEdit { prefs ->
                                        prefs[SpotifyUsernameKey] = fetchedName
                                        prefs[SpotifyUserIdKey] = user.id
                                        prefs[SpotifyAvatarUrlKey] = fetchedAvatar
                                    }
                                }
                            }
                        }
                    } else if (YouTube.cookie.isNullOrEmpty()) {
                        accountName.value = "Guest"
                        accountImageUrl.value = null
                    }
                }
        }

        // Auto-refresh home sections as soon as Spotify login or integration state changes
        viewModelScope.launch(Dispatchers.IO) {
            var previousActive: Boolean? = null
            context.dataStore.data
                .map {
                    it[SpotifyAccessTokenKey].orEmpty().isNotEmpty() to (it[EnableSpotifyKey] ?: false)
                }
                .distinctUntilChanged()
                .collect { (hasToken, enabled) ->
                    val isActive = hasToken && enabled
                    if (previousActive != null && isActive != previousActive) {
                        if (!isActive) {
                            spotifyHomeSections.value = null
                        }
                        refresh()
                    }
                    previousActive = isActive
                }
        }

        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[InnerTubeCookieKey] to it[AccountNameKey] }
                .distinctUntilChanged()
                .collect { (cookie, savedAccountName) ->
                    val hasSpotify = context.dataStore.get(SpotifyAccessTokenKey, "").isNotEmpty()
                    if (!cookie.isNullOrEmpty()) {
                        YouTube.cookie = cookie
                        if (!hasSpotify) {
                            accountName.value = savedAccountName.orEmpty().ifBlank { "Guest" }
                            loadAccountInfo()
                        }
                    } else {
                        if (!hasSpotify) {
                            accountName.value = "Guest"
                            accountImageUrl.value = null
                        }
                        accountPlaylists.value = null
                    }
                }
        }

        // Listen for HideYoutubeShorts preference changes and reload account playlists instantly
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[HideYoutubeShortsKey] ?: false }
                .distinctUntilChanged()
                .collect {
                    if (YouTube.cookie != null && accountPlaylists.value != null) {
                        loadAccountPlaylists()
                    }
                }
        }

        // Issue #145: Spotify pinned artwork (e.g. Discover Weekly) was captured at
        // pin time and never refreshed, so the speed dial kept showing the old image
        // even after Spotify rotated the playlist cover. Fetch the live playlist on
        // startup and update the cached SpeedDialItem when the thumbnail URL changed.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val enabled = context.dataStore.get(EnableSpotifyKey, false)
                val token = context.dataStore.get(SpotifyAccessTokenKey, "")
                if (!enabled || token.isEmpty()) return@launch
                val pinned = database.speedDialDao.getAll().first()
                pinned.asSequence()
                    .filter { it.id.startsWith("spotify:") }
                    .forEach { item ->
                        val playlistId = item.id.removePrefix("spotify:")
                        Spotify.playlist(playlistId).onSuccess { playlist ->
                            val freshThumb = com.metrolist.spotify.SpotifyMapper
                                .getPlaylistThumbnail(playlist)
                            if (!freshThumb.isNullOrEmpty() && freshThumb != item.thumbnailUrl) {
                                database.speedDialDao.insert(
                                    item.copy(
                                        title = playlist.name.ifEmpty { item.title },
                                        thumbnailUrl = freshThumb,
                                    )
                                )
                            }
                        }
                    }
            } catch (e: Exception) {
                Timber.w(e, "Failed to refresh Spotify pinned thumbnails")
            }
        }
    }

    private var isHomeDataLoaded = false

    fun loadHomeData() {
        if (isHomeDataLoaded) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cookie = context.dataStore.data
                    .map { it[InnerTubeCookieKey] }
                    .distinctUntilChanged()
                    .first()

                if (!cookie.isNullOrEmpty()) {
                    YouTube.cookie = cookie
                }

                isHomeDataLoaded = true
                load()
            } catch (e: Exception) {
                isHomeDataLoaded = false
                Timber.e(e, "Failed to load home data")
            }
        }
    }
}
