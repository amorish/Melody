/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.pages.MoodAndGenres
import com.metrolist.music.constants.EnableSpotifyKey
import com.metrolist.music.constants.SpotifyAccessTokenKey
import com.metrolist.music.constants.UseSpotifySearchKey
import com.metrolist.music.utils.SpotifyTokenManager
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.reportException
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.SpotifyMapper
import com.metrolist.spotify.models.SpotifyHomeFeedItem
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import javax.inject.Inject
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

sealed interface BrowseCategoryDestination {
    data class Spotify(val categoryId: String, val title: String) : BrowseCategoryDestination
    data class YouTube(val endpoint: BrowseEndpoint) : BrowseCategoryDestination
}

data class BrowseCategoryItem(
    val key: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val colorHex: Long? = null,
    val destination: BrowseCategoryDestination,
)

data class BrowseCategorySection(
    val title: String,
    val items: List<BrowseCategoryItem>,
)

@HiltViewModel
class MoodAndGenresViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val browseSections = MutableStateFlow<List<BrowseCategorySection>?>(null)
    val categoryThumbnails = MutableStateFlow<Map<String, String>>(emptyMap())
    val isSpotifyBrowse = MutableStateFlow(false)

    private data class CuratedCategory(
        val id: String,
        val title: String,
        val colorHex: Long,
    )

    companion object {
        fun categoryKey(endpoint: BrowseEndpoint): String =
            "${endpoint.browseId}|${endpoint.params.orEmpty()}"

        private val NON_MUSIC_CATEGORY_IDS = setOf(
            "podcasts",
            "audiobooks",
            "live-events",
            "merch",
            "episodes",
        )

        private val CURATED_SPOTIFY_CATEGORIES = listOf(
            CuratedCategory("made-for-you", "Made For You", 0xFF1E3264),
            CuratedCategory("pop", "Pop", 0xFF148A08),
            CuratedCategory("hiphop", "Hip-Hop", 0xFFBA5D07),
            CuratedCategory("curated:indian-pop", "Indian Pop", 0xFFE8115B),
            CuratedCategory("curated:bollywood", "Bollywood", 0xFFE13300),
            CuratedCategory("curated:punjabi", "Punjabi", 0xFF7358FF),
            CuratedCategory("indie", "Indie", 0xFF0D73EC),
            CuratedCategory("rock", "Rock", 0xFF056952),
            CuratedCategory("chill", "Chill", 0xFFD84000),
            CuratedCategory("workout", "Workout", 0xFF477D95),
            CuratedCategory("mood", "Mood", 0xFFAF2896),
            CuratedCategory("party", "Party", 0xFF8D67AB),
            CuratedCategory("focus", "Focus", 0xFF503750),
            CuratedCategory("edm_dance", "Dance/Electronic", 0xFF0D73EC),
            CuratedCategory("rnb", "R&B", 0xFFE8115B),
            CuratedCategory("kpop", "K-Pop", 0xFF148A08),
            CuratedCategory("romance", "Love", 0xFFE13300),
            CuratedCategory("sleep", "Sleep", 0xFF1E3264),
            CuratedCategory("decades", "Decades", 0xFFBA5D07),
            CuratedCategory("soul", "Soul", 0xFFB02897),
            CuratedCategory("jazz", "Jazz", 0xFF477D95),
            CuratedCategory("classical", "Classical", 0xFF7D4B32),
            CuratedCategory("metal", "Metal", 0xFF2D46B9),
            CuratedCategory("instrumental", "Instrumental", 0xFF509BF5),
        )
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { prefs ->
                    val enabled = prefs[EnableSpotifyKey] ?: false
                    val useForSearch = prefs[UseSpotifySearchKey] ?: false
                    val hasToken = (prefs[SpotifyAccessTokenKey] ?: "").isNotEmpty()
                    enabled && useForSearch && hasToken
                }
                .distinctUntilChanged()
                .collectLatest { spotifySearchActive ->
                    loadBrowseData(spotifySearchActive)
                }
        }
    }

    fun reload() {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = context.dataStore.data.first()
            val enabled = prefs[EnableSpotifyKey] ?: false
            val useForSearch = prefs[UseSpotifySearchKey] ?: false
            val hasToken = (prefs[SpotifyAccessTokenKey] ?: "").isNotEmpty()
            loadBrowseData(enabled && useForSearch && hasToken)
        }
    }

    private suspend fun loadBrowseData(spotifySearchActive: Boolean) {
        browseSections.value = null
        categoryThumbnails.value = emptyMap()
        if (spotifySearchActive && SpotifyTokenManager.ensureAuthenticated()) {
            isSpotifyBrowse.value = true
            loadSpotifyBrowse()
        } else {
            isSpotifyBrowse.value = false
            loadYouTubeBrowse()
        }
    }

    private suspend fun loadSpotifyBrowse() = coroutineScope {
        launch { loadFeaturedCardThumbnails(useSpotify = true) }

        val remoteCategories = Spotify.browseCategories(limit = 50)
            .onFailure { Timber.w(it, "MoodAndGenresVM: Spotify browseCategories failed, using curated categories") }
            .getOrNull()
            ?.items
            .orEmpty()
            .filter { cat ->
                val lowerId = cat.id.lowercase()
                lowerId !in NON_MUSIC_CATEGORY_IDS &&
                    !cat.name.equals("Podcasts", ignoreCase = true) &&
                    !cat.name.equals("Audiobooks", ignoreCase = true) &&
                    !cat.name.equals("Live Events", ignoreCase = true) &&
                    !cat.name.equals("Merch", ignoreCase = true)
            }

        val items = if (remoteCategories.isNotEmpty()) {
            remoteCategories.map { cat ->
                val iconUrl = cat.icons.firstOrNull { (it.width ?: 0) in 200..400 }?.url
                    ?: cat.icons.firstOrNull()?.url
                BrowseCategoryItem(
                    key = "spotify_cat_${cat.id}",
                    title = cat.name,
                    thumbnailUrl = iconUrl,
                    destination = BrowseCategoryDestination.Spotify(
                        categoryId = cat.id,
                        title = cat.name,
                    ),
                )
            }
        } else {
            CURATED_SPOTIFY_CATEGORIES.map { cat ->
                BrowseCategoryItem(
                    key = "spotify_cat_${cat.id}",
                    title = cat.title,
                    colorHex = cat.colorHex,
                    destination = BrowseCategoryDestination.Spotify(
                        categoryId = cat.id,
                        title = cat.title,
                    ),
                )
            }
        }

        val initialThumbs = items.mapNotNull { item ->
            item.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { item.key to it }
        }.toMap()
        if (initialThumbs.isNotEmpty()) {
            categoryThumbnails.update { it + initialThumbs }
        }

        browseSections.value = listOf(BrowseCategorySection(title = "", items = items))

        val missingThumbItems = items.filter { item ->
            item.thumbnailUrl.isNullOrBlank() && !categoryThumbnails.value.containsKey(item.key)
        }
        if (missingThumbItems.isNotEmpty()) {
            loadSpotifyCategoryThumbnails(missingThumbItems)
        }
    }

    private suspend fun loadYouTubeBrowse() = coroutineScope {
        launch { loadFeaturedCardThumbnails(useSpotify = false) }

        YouTube
            .moodAndGenres()
            .onSuccess { ytSections ->
                val mapped = ytSections.map { section ->
                    BrowseCategorySection(
                        title = section.title,
                        items = section.items.map { item ->
                            BrowseCategoryItem(
                                key = categoryKey(item.endpoint),
                                title = item.title,
                                destination = BrowseCategoryDestination.YouTube(item.endpoint),
                            )
                        },
                    )
                }
                browseSections.value = mapped
                loadYouTubeCategoryThumbnails(ytSections)
            }.onFailure {
                reportException(it)
                browseSections.value = emptyList()
            }
    }

    private suspend fun loadFeaturedCardThumbnails(useSpotify: Boolean) = coroutineScope {
        launch {
            val spotifyThumb = if (useSpotify) {
                Spotify.newReleases(limit = 5).getOrNull()
                    ?.albums
                    ?.items
                    ?.firstNotNullOfOrNull { album ->
                        album.images.firstOrNull { (it.width ?: 0) in 200..400 }?.url
                            ?: album.images.firstOrNull()?.url
                    }
            } else {
                null
            }
            val thumb = spotifyThumb ?: YouTube.newReleaseAlbums().getOrNull()
                ?.firstOrNull { !it.thumbnail.isNullOrBlank() }
                ?.thumbnail
            if (!thumb.isNullOrBlank()) {
                categoryThumbnails.update { it + ("new_release" to thumb) }
            }
        }
        launch {
            val spotifyChartsThumb = if (useSpotify) {
                Spotify.categoryPlaylists("toplists", "Top 50", limit = 3).getOrNull()
                    ?.playlists
                    ?.firstNotNullOfOrNull { SpotifyMapper.getPlaylistThumbnail(it) }
            } else {
                null
            }
            val chartsThumb = spotifyChartsThumb
                ?: YouTube.getChartsPage().getOrNull()
                    ?.sections
                    ?.asSequence()
                    ?.flatMap { it.items }
                    ?.firstOrNull { !it.thumbnail.isNullOrBlank() }
                    ?.thumbnail
                ?: YouTube.browse("FEmusic_charts", null).getOrNull()
                    ?.items
                    ?.asSequence()
                    ?.flatMap { it.items }
                    ?.firstOrNull { !it.thumbnail.isNullOrBlank() }
                    ?.thumbnail
            if (!chartsThumb.isNullOrBlank()) {
                categoryThumbnails.update { it + ("charts_screen" to chartsThumb) }
            }
        }
    }

    private suspend fun loadSpotifyCategoryThumbnails(items: List<BrowseCategoryItem>) {
        val homeFeed = Spotify.home(sectionItemsLimit = 5).getOrNull()
        val homeMixThumb = homeFeed?.sections
            ?.asSequence()
            ?.filter { section ->
                val t = section.title.orEmpty()
                t.contains("Made for", ignoreCase = true) ||
                    t.contains("Mix", ignoreCase = true) ||
                    t.contains("Discover", ignoreCase = true)
            }
            ?.flatMap { it.items }
            ?.mapNotNull { item ->
                when (item) {
                    is SpotifyHomeFeedItem.Playlist -> item.imageUrl
                    is SpotifyHomeFeedItem.Album -> item.imageUrl
                    is SpotifyHomeFeedItem.Artist -> item.imageUrl
                }
            }
            ?.firstOrNull { it.isNotBlank() }

        if (!homeMixThumb.isNullOrBlank()) {
            items.firstOrNull {
                val dest = it.destination as? BrowseCategoryDestination.Spotify
                dest?.categoryId == "made-for-you" || it.title.equals("Made For You", ignoreCase = true)
            }?.let { madeForItem ->
                categoryThumbnails.update { it + (madeForItem.key to homeMixThumb) }
            }
        }

        val semaphore = Semaphore(4)
        coroutineScope {
            items.map { item ->
                async {
                    if (categoryThumbnails.value.containsKey(item.key)) return@async
                    val dest = item.destination as? BrowseCategoryDestination.Spotify ?: return@async
                    semaphore.withPermit {
                        Spotify.categoryPlaylists(
                            categoryId = dest.categoryId,
                            categoryTitle = dest.title,
                            limit = 1,
                        ).onSuccess { result ->
                            val thumb = result.playlists
                                .firstNotNullOfOrNull { SpotifyMapper.getPlaylistThumbnail(it) }
                                ?: result.albums.firstNotNullOfOrNull { album ->
                                    album.images.firstOrNull { (it.width ?: 0) in 200..400 }?.url
                                        ?: album.images.firstOrNull()?.url
                                }
                            if (!thumb.isNullOrBlank()) {
                                categoryThumbnails.update { it + (item.key to thumb) }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun loadYouTubeCategoryThumbnails(sections: List<MoodAndGenres>) {
        val semaphore = Semaphore(4)
        val distinctEndpoints = sections
            .flatMap { it.items }
            .map { it.endpoint }
            .distinctBy { categoryKey(it) }

        coroutineScope {
            distinctEndpoints.map { endpoint ->
                async {
                    val key = categoryKey(endpoint)
                    if (categoryThumbnails.value.containsKey(key)) return@async
                    semaphore.withPermit {
                        YouTube.browse(endpoint.browseId, endpoint.params).onSuccess { result ->
                            val thumb = result.items
                                .asSequence()
                                .flatMap { it.items }
                                .firstOrNull { !it.thumbnail.isNullOrBlank() }
                                ?.thumbnail
                            if (!thumb.isNullOrBlank()) {
                                categoryThumbnails.update { it + (key to thumb) }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
    }
}
