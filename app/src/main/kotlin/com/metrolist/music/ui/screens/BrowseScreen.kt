/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.YTItem
import com.metrolist.music.LocalArtistNameAliases
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.ui.component.EmptyPlaceholder
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.PlayingIndicatorBox
import com.metrolist.music.ui.component.SpotifyErrorState
import com.metrolist.music.ui.component.isDeviceOffline
import com.metrolist.music.ui.component.isOfflineErrorText
import com.metrolist.music.ui.component.isOfflineThrowable
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.component.shimmer.TextPlaceholder
import com.metrolist.music.ui.menu.SpotifyPlaylistMenu
import com.metrolist.music.ui.menu.YouTubeAlbumMenu
import com.metrolist.music.ui.menu.YouTubeArtistMenu
import com.metrolist.music.ui.menu.YouTubePlaylistMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.ArtistNameAliases
import com.metrolist.music.utils.SpotifyTokenManager
import com.metrolist.music.utils.joinByBullet
import com.metrolist.music.utils.joinToArtistString
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.viewmodels.BrowseViewModel
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.SpotifyCategoryBrowseResult
import com.metrolist.spotify.SpotifyMapper
import com.metrolist.spotify.models.SpotifyHomeFeedItem
import com.metrolist.spotify.models.SpotifyImage
import com.metrolist.spotify.models.SpotifyPlaylist
import com.metrolist.spotify.models.SpotifyPlaylistOwner
import com.metrolist.spotify.models.SpotifyPlaylistTracksRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

private object SpotifyCategoryCache {
    private const val MAX_ENTRIES = 32
    private val cache = object : LinkedHashMap<String, SpotifyCategoryBrowseResult>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SpotifyCategoryBrowseResult>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    operator fun get(key: String): SpotifyCategoryBrowseResult? = cache[key]

    @Synchronized
    operator fun set(key: String, value: SpotifyCategoryBrowseResult) {
        cache[key] = value
    }
}

@Composable
internal fun rememberBrowseGridContentPadding(): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val baseInsets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    return PaddingValues(
        start = baseInsets.calculateStartPadding(layoutDirection) + 16.dp,
        end = baseInsets.calculateEndPadding(layoutDirection) + 16.dp,
        top = baseInsets.calculateTopPadding() + 12.dp,
        bottom = baseInsets.calculateBottomPadding() + 20.dp,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifyBrowseTopAppBar(
    title: String,
    navController: NavController,
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = SpotifyColors.Background,
            scrolledContainerColor = SpotifyColors.Background,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SpotifyBrowseGridCard(
    title: String,
    subtitle: String?,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    isCircular: Boolean = false,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
) {
    val coverShape = if (isCircular) CircleShape else RoundedCornerShape(6.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(coverShape)
                .background(SpotifyColors.SurfaceElevated),
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.cover_art_placeholder),
                error = painterResource(R.drawable.cover_art_placeholder),
                modifier = Modifier.fillMaxSize(),
            )
            PlayingIndicatorBox(
                isActive = isActive,
                playWhenReady = isPlaying,
                color = SpotifyColors.Green,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
            ),
            color = if (isActive) SpotifyColors.Green else Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isCircular) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )

        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                ),
                color = SpotifyColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (isCircular) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun SpotifyBrowseGridPlaceholder(
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.onSurface),
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextPlaceholder(height = 14.dp, shape = RoundedCornerShape(4.dp))
        TextPlaceholder(height = 12.dp, shape = RoundedCornerShape(4.dp))
    }
}

@Composable
internal fun ytBrowseItemTitle(item: YTItem): String =
    if (item is ArtistItem) {
        ArtistNameAliases.resolve(LocalArtistNameAliases.current, item.id, item.title)
    } else {
        item.title
    }

@Composable
internal fun ytBrowseItemSubtitle(item: YTItem): String? {
    val artistNameAliases = LocalArtistNameAliases.current
    val artistSeparator = " ${stringResource(R.string.and)} "
    return when (item) {
        is SongItem -> joinByBullet(
            item.artists.joinToArtistString(artistSeparator) {
                ArtistNameAliases.resolve(artistNameAliases, it.id, it.name)
            },
            makeTimeString(item.duration?.times(1000L)),
        )
        is AlbumItem -> joinByBullet(
            item.artists?.joinToArtistString(artistSeparator) {
                ArtistNameAliases.resolve(artistNameAliases, it.id, it.name)
            },
            item.year?.toString(),
        )
        is ArtistItem -> null
        is PlaylistItem -> joinByBullet(
            item.author?.let { ArtistNameAliases.resolve(artistNameAliases, it.id, it.name) },
            item.songCountText,
        )
        is PodcastItem -> joinByBullet(
            item.author?.let { ArtistNameAliases.resolve(artistNameAliases, it.id, it.name) },
            item.episodeCountText,
        )
        is EpisodeItem -> joinByBullet(
            item.author?.let { ArtistNameAliases.resolve(artistNameAliases, it.id, it.name) },
            makeTimeString(item.duration?.times(1000L)),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    navController: NavController,
    browseId: String?,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val title by viewModel.title.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val browseError by viewModel.error.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val coroutineScope = rememberCoroutineScope()
    val columns = if (LocalConfiguration.current.orientation == ORIENTATION_LANDSCAPE) 3 else 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyColors.Background),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = rememberBrowseGridContentPadding(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (browseError != null && items.isNullOrEmpty()) {
                item(
                    key = "browse_error",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    SpotifyErrorState(
                        isOffline = isDeviceOffline(context) || isOfflineThrowable(browseError),
                        onRetry = { viewModel.load() },
                    )
                }
            } else {
                val itemList = items
                if (itemList == null) {
                    items(8) {
                        ShimmerHost {
                            SpotifyBrowseGridPlaceholder()
                        }
                    }
                } else if (itemList.isEmpty()) {
                    item(
                        key = "browse_empty",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        SpotifyErrorState(
                            isOffline = isDeviceOffline(context),
                            onRetry = { viewModel.load() },
                        )
                    }
                } else {
                    items(
                        items = itemList.distinctBy { it.id },
                        key = { "browse_${it.id}" },
                    ) { item ->
                        SpotifyBrowseGridCard(
                            title = ytBrowseItemTitle(item),
                            subtitle = ytBrowseItemSubtitle(item),
                            thumbnailUrl = item.thumbnail,
                            isCircular = item is ArtistItem,
                            isActive = when (item) {
                                is SongItem -> mediaMetadata?.id == item.id
                                is AlbumItem -> mediaMetadata?.album?.id == item.id
                                else -> false
                            },
                            isPlaying = isPlaying,
                            onClick = {
                                when (item) {
                                    is AlbumItem -> navController.navigate("album/${item.id}")
                                    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                                    is ArtistItem -> navController.navigate("artist/${item.id}")
                                    else -> {}
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuState.show {
                                    when (item) {
                                        is AlbumItem -> YouTubeAlbumMenu(
                                            albumItem = item,
                                            onDismiss = menuState::dismiss,
                                        )
                                        is PlaylistItem -> YouTubePlaylistMenu(
                                            playlist = item,
                                            coroutineScope = coroutineScope,
                                            onDismiss = menuState::dismiss,
                                        )
                                        is ArtistItem -> YouTubeArtistMenu(
                                            artist = item,
                                            onDismiss = menuState::dismiss,
                                        )
                                        else -> {}
                                    }
                                }
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        SpotifyBrowseTopAppBar(
            title = title ?: "",
            navController = navController,
        )
    }
}

/**
 * Displays Spotify playlists and albums for an opened Search browse category
 * with a clean Spotify-style 2-column (3-column in landscape) square card grid.
 */
@Composable
fun SpotifyCategoryScreen(
    navController: NavController,
    categoryId: String,
    categoryTitle: String,
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val columns = if (LocalConfiguration.current.orientation == ORIENTATION_LANDSCAPE) 3 else 2

    val displayTitle = categoryTitle.ifBlank { categoryId.removePrefix("curated:").replace('-', ' ') }
    val cacheKey = "$categoryId|$categoryTitle"
    var result by remember(cacheKey) { mutableStateOf(SpotifyCategoryCache[cacheKey]) }
    var isLoading by remember(cacheKey) { mutableStateOf(result == null) }
    var errorMessage by remember(cacheKey) { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(cacheKey, reloadTrigger) {
        if (result != null && reloadTrigger == 0) return@LaunchedEffect
        isLoading = true
        errorMessage = null

        val fetched = withContext(Dispatchers.IO) {
            if (!SpotifyTokenManager.ensureAuthenticated()) {
                return@withContext Result.failure<SpotifyCategoryBrowseResult>(
                    Spotify.SpotifyException(401, "Spotify session unavailable"),
                )
            }

            val isMadeForYou =
                categoryId.equals("made-for-you", ignoreCase = true) ||
                    categoryId == "0JQ5DAqbMKFHOzuVTgTizF" ||
                    displayTitle.equals("Made For You", ignoreCase = true)

            coroutineScope {
                val categoryDeferred = async {
                    Spotify.categoryPlaylists(
                        categoryId = categoryId,
                        categoryTitle = displayTitle,
                        limit = 24,
                    )
                }
                val homeDeferred = if (isMadeForYou) {
                    async { Spotify.home(sectionItemsLimit = 10).getOrNull() }
                } else {
                    null
                }

                val categoryRes = categoryDeferred.await()
                val homePlaylists = homeDeferred?.await()?.sections
                    ?.asSequence()
                    ?.filter { section ->
                        val title = section.title.orEmpty()
                        title.contains("Made for", ignoreCase = true) ||
                            title.contains("Mix", ignoreCase = true) ||
                            title.contains("Discover", ignoreCase = true) ||
                            title.contains("Radar", ignoreCase = true)
                    }
                    ?.flatMap { it.items }
                    ?.filterIsInstance<SpotifyHomeFeedItem.Playlist>()
                    ?.map { item ->
                        SpotifyPlaylist(
                            id = item.id,
                            name = item.name,
                            description = item.description,
                            images = item.imageUrl?.let { listOf(SpotifyImage(url = it)) }.orEmpty(),
                            owner = item.ownerName?.let { SpotifyPlaylistOwner(displayName = it) },
                            tracks = SpotifyPlaylistTracksRef(total = item.totalCount),
                            uri = item.uri,
                        )
                    }
                    ?.toList()
                    .orEmpty()

                if (homePlaylists.isNotEmpty()) {
                    val base = categoryRes.getOrNull() ?: SpotifyCategoryBrowseResult()
                    val merged = (homePlaylists + base.playlists).distinctBy { it.id }
                    Result.success(base.copy(playlists = merged))
                } else {
                    categoryRes
                }
            }
        }

        fetched.onSuccess { loaded ->
            result = loaded
            if (loaded.playlists.isNotEmpty() || loaded.albums.isNotEmpty()) {
                SpotifyCategoryCache[cacheKey] = loaded
            }
        }.onFailure { err ->
            errorMessage = err.message
        }
        isLoading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyColors.Background),
    ) {
        val playlists = result?.playlists.orEmpty().distinctBy { it.id }
        val albums = result?.albums.orEmpty().distinctBy { it.id }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = rememberBrowseGridContentPadding(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (isLoading && result == null) {
                items(8) {
                    ShimmerHost {
                        SpotifyBrowseGridPlaceholder()
                    }
                }
            } else if (errorMessage != null && result == null) {
                item(
                    key = "spotify_category_error",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    SpotifyErrorState(
                        isOffline = isOfflineErrorText(context, errorMessage),
                        onRetry = { reloadTrigger++ },
                    )
                }
            } else if (playlists.isEmpty() && albums.isEmpty()) {
                item(
                    key = "spotify_category_empty",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    EmptyPlaceholder(
                        icon = R.drawable.search,
                        text = stringResource(R.string.no_results_found),
                    )
                }
            } else {
                if (playlists.isNotEmpty()) {
                    if (albums.isNotEmpty()) {
                        item(
                            key = "spotify_category_playlists_header",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Text(
                                text = stringResource(R.string.filter_playlists),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }
                    items(
                        items = playlists,
                        key = { "sp_cat_pl_${it.id}" },
                    ) { playlist ->
                        val trackCount = playlist.tracks?.total ?: 0
                        val subtitle = joinByBullet(
                            playlist.owner?.displayName?.takeIf { it.isNotBlank() },
                            trackCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.n_song, it, it) },
                        )
                        SpotifyBrowseGridCard(
                            title = playlist.name,
                            subtitle = subtitle,
                            thumbnailUrl = SpotifyMapper.getPlaylistThumbnail(playlist),
                            onClick = { navController.navigate("spotify_playlist/${playlist.id}") },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuState.show {
                                    SpotifyPlaylistMenu(
                                        playlist = playlist,
                                        onNavigate = { navController.navigate("spotify_playlist/${playlist.id}") },
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }

                if (albums.isNotEmpty()) {
                    item(
                        key = "spotify_category_albums_header",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        Text(
                            text = stringResource(R.string.filter_albums),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(top = if (playlists.isNotEmpty()) 8.dp else 0.dp),
                        )
                    }
                    items(
                        items = albums,
                        key = { "sp_cat_alb_${it.id}" },
                    ) { album ->
                        val thumb = album.images.firstOrNull { (it.width ?: 0) in 200..400 }?.url
                            ?: album.images.firstOrNull()?.url
                        val subtitle = joinByBullet(
                            album.artists.joinToString { it.name }.takeIf { it.isNotBlank() },
                            album.releaseDate?.take(4),
                        )
                        SpotifyBrowseGridCard(
                            title = album.name,
                            subtitle = subtitle,
                            thumbnailUrl = thumb,
                            onClick = { navController.navigate("spotify_album/${album.id}") },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        SpotifyBrowseTopAppBar(
            title = displayTitle,
            navController = navController,
        )
    }
}
