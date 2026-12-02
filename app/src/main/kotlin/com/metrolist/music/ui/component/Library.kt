/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalNavController
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.music.R
import com.metrolist.music.constants.LibraryListThumbnailSize
import com.metrolist.music.constants.LibraryViewType
import com.metrolist.music.constants.ListItemHeight
import com.metrolist.music.constants.ListThumbnailSize
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.db.entities.Album
import com.metrolist.music.db.entities.Artist
import com.metrolist.music.db.entities.Playlist
import com.metrolist.music.db.entities.Song
import com.metrolist.music.ui.menu.AlbumMenu
import com.metrolist.music.ui.menu.ArtistMenu
import com.metrolist.music.ui.menu.PlaylistMenu
import com.metrolist.music.ui.menu.YouTubePlaylistMenu
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.resize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Composable
fun LibraryArtistListItem(
    menuState: MenuState,
    coroutineScope: CoroutineScope,
    artist: Artist,
    modifier: Modifier = Modifier,
    thumbnailSize: Dp = ListThumbnailSize,
    itemHeight: Dp = ListItemHeight,
) {
    val navController = LocalNavController.current
    ArtistListItem(
        artist = artist,
        thumbnailSize = thumbnailSize,
        itemHeight = itemHeight,
        trailingContent = {
            androidx.compose.material3.IconButton(
                onClick = {
                    menuState.show {
                        ArtistMenu(
                            originalArtist = artist,
                            coroutineScope = coroutineScope,
                            onDismiss = menuState::dismiss
                        )
                    }
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = null
                )
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                navController.navigate("artist/${artist.id}")
            }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryArtistGridItem(
    menuState: MenuState,
    coroutineScope: CoroutineScope,
    artist: Artist,
    modifier: Modifier = Modifier
) {
    val navController = LocalNavController.current
    ArtistGridItem(
        artist = artist,
        fillMaxWidth = true,
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {
                    navController.navigate("artist/${artist.id}")
                },
                onLongClick = {
                    menuState.show {
                        ArtistMenu(
                            originalArtist = artist,
                            coroutineScope = coroutineScope,
                            onDismiss = menuState::dismiss
                        )
                }
            }
        )
)
}

@Composable
fun LibraryAlbumListItem(
    modifier: Modifier = Modifier,
    menuState: MenuState,
    album: Album,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    thumbnailSize: Dp = ListThumbnailSize,
    itemHeight: Dp = ListItemHeight,
) {
    val navController = LocalNavController.current
    AlbumListItem(
    album = album,
    isActive = isActive,
    isPlaying = isPlaying,
    thumbnailSize = thumbnailSize,
    itemHeight = itemHeight,
    trailingContent = {
        androidx.compose.material3.IconButton(
            onClick = {
                menuState.show {
                    AlbumMenu(
                        originalAlbum = album,
                        onDismiss = menuState::dismiss
                    )
                }
            }
        ) {
            Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = null
            )
        }
    },
    modifier = modifier
        .fillMaxWidth()
        .clickable {
            navController.navigate("album/${album.id}")
        }
)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryAlbumGridItem(
    modifier: Modifier = Modifier,
    menuState: MenuState,
    coroutineScope: CoroutineScope,
    album: Album,
    isActive: Boolean = false,
    isPlaying: Boolean = false
) {
    val navController = LocalNavController.current
    AlbumGridItem(
    album = album,
    isActive = isActive,
    isPlaying = isPlaying,
    coroutineScope = coroutineScope,
    fillMaxWidth = true,
    modifier = modifier
        .fillMaxWidth()
        .combinedClickable(
            onClick = {
                navController.navigate("album/${album.id}")
            },
            onLongClick = {
                menuState.show {
                    AlbumMenu(
                        originalAlbum = album,
                        onDismiss = menuState::dismiss
                    )
                }
            }
        )
)
}

@Composable
fun LibraryPlaylistListItem(
    menuState: MenuState,
    coroutineScope: CoroutineScope,
    playlist: Playlist,
    modifier: Modifier = Modifier,
    thumbnailSize: Dp = ListThumbnailSize,
    itemHeight: Dp = ListItemHeight,
) {
    val navController = LocalNavController.current
    PlaylistListItem(
    playlist = playlist,
    thumbnailSize = thumbnailSize,
    itemHeight = itemHeight,
    trailingContent = {
        androidx.compose.material3.IconButton(
            onClick = {
                menuState.show {
                    if (playlist.playlist.isEditable || playlist.songCount != 0) {
                        PlaylistMenu(
                            playlist = playlist,
                            coroutineScope = coroutineScope,
                            onDismiss = menuState::dismiss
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
                                        params = playlist.playlist.playEndpointParams
                                    ),
                                    shuffleEndpoint = WatchEndpoint(
                                        playlistId = browseId,
                                        params = playlist.playlist.shuffleEndpointParams
                                    ),
                                    radioEndpoint = WatchEndpoint(
                                        playlistId = "RDAMPL$browseId",
                                        params = playlist.playlist.radioEndpointParams
                                    ),
                                    isEditable = false
                                ),
                                coroutineScope = coroutineScope,
                                onDismiss = menuState::dismiss
                            )
                        }
                    }
                }
            }
        ) {
            Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = null
            )
        }
    },
    modifier = modifier
        .fillMaxWidth()
        .clickable {
            if (!playlist.playlist.isEditable && playlist.songCount == 0 && playlist.playlist.browseId != null)
                navController.navigate("online_playlist/${playlist.playlist.browseId}")
            else
                navController.navigate("local_playlist/${playlist.id}")
        }
)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryPlaylistGridItem(
    menuState: MenuState,
    coroutineScope: CoroutineScope,
    playlist: Playlist,
    modifier: Modifier = Modifier
) {
    val navController = LocalNavController.current
    PlaylistGridItem(
    playlist = playlist,
    fillMaxWidth = true,
    modifier = modifier
        .fillMaxWidth()
        .combinedClickable(
            onClick = {
                if (!playlist.playlist.isEditable && playlist.songCount == 0 && playlist.playlist.browseId != null)
                    navController.navigate("online_playlist/${playlist.playlist.browseId}")
                else
                    navController.navigate("local_playlist/${playlist.id}")
            },
            onLongClick = {
                menuState.show {
                    if (playlist.playlist.isEditable || playlist.songCount != 0) {
                        PlaylistMenu(
                            playlist = playlist,
                            coroutineScope = coroutineScope,
                            onDismiss = menuState::dismiss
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
                                        params = playlist.playlist.playEndpointParams
                                    ),
                                    shuffleEndpoint = WatchEndpoint(
                                        playlistId = browseId,
                                        params = playlist.playlist.shuffleEndpointParams
                                    ),
                                    radioEndpoint = WatchEndpoint(
                                        playlistId = "RDAMPL$browseId",
                                        params = playlist.playlist.radioEndpointParams
                                    ),
                                    isEditable = false
                                ),
                                coroutineScope = coroutineScope,
                                onDismiss = menuState::dismiss
                            )
                        }
                    }
                }
            }
        )
)
}

enum class SpotifyLibraryPlaceholderType {
    LIKED,
    DOWNLOADED,
    CACHED,
    UPLOADED,
    TOP,
    FOLDER,
    PLAYLIST,
}

@Composable
fun rememberPinnedSpeedDialIds(): Set<String> {
    val database = LocalDatabase.current
    val pinnedItems by database.speedDialDao.getAll().collectAsStateWithLifecycle(initialValue = emptyList())
    return remember(pinnedItems) { pinnedItems.mapTo(HashSet()) { it.id } }
}

@Composable
fun PlaylistDownloadBadge(playlistId: String) {
    val downloadUtil = LocalDownloadUtil.current
    val database = LocalDatabase.current

    val songs by produceState<List<Song>>(initialValue = emptyList(), playlistId) {
        withContext(Dispatchers.IO) {
            value = database.playlistSongs(playlistId).first().map { it.song }
        }
    }

    val allDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()

    val downloadState by remember(songs, allDownloads) {
        mutableIntStateOf(
            if (songs.isEmpty()) {
                Download.STATE_STOPPED
            } else {
                when {
                    songs.all { allDownloads[it.id]?.state == Download.STATE_COMPLETED } -> Download.STATE_COMPLETED
                    songs.any {
                        allDownloads[it.id]?.state in listOf(
                            Download.STATE_QUEUED,
                            Download.STATE_DOWNLOADING,
                        )
                    } -> Download.STATE_DOWNLOADING
                    else -> Download.STATE_STOPPED
                }
            },
        )
    }

    when (downloadState) {
        Download.STATE_COMPLETED -> Icon(
            painter = painterResource(R.drawable.offline),
            contentDescription = null,
            tint = SpotifyColors.Green,
            modifier = Modifier
                .padding(end = 4.dp)
                .size(13.dp),
        )
        Download.STATE_QUEUED, Download.STATE_DOWNLOADING -> CircularProgressIndicator(
            strokeWidth = 1.5.dp,
            color = SpotifyColors.Green,
            modifier = Modifier
                .padding(end = 4.dp)
                .size(12.dp),
        )
        else -> Unit
    }
}

@Composable
inline fun <reified T : Enum<T>> LibrarySortAndSearchBar(
    sortType: T,
    sortDescending: Boolean,
    crossinline onSortTypeChange: (T) -> Unit,
    crossinline onSortDescendingChange: (Boolean) -> Unit,
    crossinline sortTypeText: (T) -> Int,
    viewType: LibraryViewType,
    noinline onViewTypeChange: (LibraryViewType) -> Unit,
    isSearchActive: Boolean,
    searchQuery: String,
    noinline onSearchQueryChange: (String) -> Unit,
    noinline onSearchOpen: () -> Unit,
    noinline onSearchClose: () -> Unit,
    keyboardController: SoftwareKeyboardController?,
    modifier: Modifier = Modifier,
) {
    LibrarySearchHeader(
        isSearchActive = isSearchActive,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onBack = onSearchClose,
        keyboardController = keyboardController,
        modifier = modifier,
    ) {
        SortHeader(
            sortType = sortType,
            sortDescending = sortDescending,
            onSortTypeChange = onSortTypeChange,
            onSortDescendingChange = onSortDescendingChange,
            sortTypeText = sortTypeText,
        )

        Spacer(Modifier.weight(1f))

        androidx.compose.material3.IconButton(
            onClick = onSearchOpen,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.search),
                contentDescription = stringResource(R.string.search),
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(Modifier.width(4.dp))

        androidx.compose.material3.IconButton(
            onClick = { onViewTypeChange(viewType.toggle()) },
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                painter = painterResource(
                    when (viewType) {
                        LibraryViewType.LIST -> R.drawable.grid_view
                        LibraryViewType.GRID -> R.drawable.list
                    },
                ),
                contentDescription = stringResource(
                    when (viewType) {
                        LibraryViewType.LIST -> R.string.switch_to_grid_view
                        LibraryViewType.GRID -> R.string.switch_to_list_view
                    },
                ),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun SpotifyLibraryCover(
    thumbnails: List<String>,
    placeholderType: SpotifyLibraryPlaceholderType,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = ThumbnailCornerRadius,
) {
    val validThumbnails = remember(thumbnails) { thumbnails.filter { it.isNotBlank() } }
    val shape = RoundedCornerShape(cornerRadius)
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(SpotifyColors.SurfaceElevated),
    ) {
        val coverWidth = maxWidth
        when {
            placeholderType == SpotifyLibraryPlaceholderType.LIKED && validThumbnails.isEmpty() -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    SpotifyColors.LikedGradientStart,
                                    SpotifyColors.LikedGradientMid,
                                    SpotifyColors.LikedGradientEnd,
                                ),
                            ),
                        ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.favorite),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(coverWidth * 0.42f),
                    )
                }
            }
            validThumbnails.isEmpty() -> {
                val iconRes = when (placeholderType) {
                    SpotifyLibraryPlaceholderType.LIKED -> R.drawable.favorite
                    SpotifyLibraryPlaceholderType.DOWNLOADED -> R.drawable.offline
                    SpotifyLibraryPlaceholderType.CACHED -> R.drawable.cached
                    SpotifyLibraryPlaceholderType.UPLOADED -> R.drawable.backup
                    SpotifyLibraryPlaceholderType.TOP -> R.drawable.trending_up
                    SpotifyLibraryPlaceholderType.FOLDER -> R.drawable.folder
                    SpotifyLibraryPlaceholderType.PLAYLIST -> R.drawable.small_icon
                }
                val iconTint = when (placeholderType) {
                    SpotifyLibraryPlaceholderType.DOWNLOADED -> SpotifyColors.Green
                    SpotifyLibraryPlaceholderType.PLAYLIST -> Color.White.copy(alpha = 0.35f)
                    else -> Color.White.copy(alpha = 0.85f)
                }
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(coverWidth * 0.42f),
                )
            }
            validThumbnails.size == 1 -> {
                val targetPx = (coverWidth.value * 3).toInt().coerceAtLeast(300)
                SpotifyCoverImageCell(
                    url = validThumbnails[0].resize(targetPx, targetPx),
                    placeholderIconSize = coverWidth * 0.36f,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                val targetPx = ((coverWidth.value * 1.5f).toInt()).coerceAtLeast(160)
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SpotifyCoverMosaicSlot(
                            url = validThumbnails.getOrNull(0)?.resize(targetPx, targetPx),
                            placeholderIconSize = coverWidth * 0.2f,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        SpotifyCoverMosaicSlot(
                            url = validThumbnails.getOrNull(1)?.resize(targetPx, targetPx),
                            placeholderIconSize = coverWidth * 0.2f,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SpotifyCoverMosaicSlot(
                            url = validThumbnails.getOrNull(2)?.resize(targetPx, targetPx),
                            placeholderIconSize = coverWidth * 0.2f,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        SpotifyCoverMosaicSlot(
                            url = validThumbnails.getOrNull(3)?.resize(targetPx, targetPx),
                            placeholderIconSize = coverWidth * 0.2f,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyCoverMosaicSlot(
    url: String?,
    placeholderIconSize: Dp,
    modifier: Modifier = Modifier,
) {
    if (url != null) {
        SpotifyCoverImageCell(
            url = url,
            placeholderIconSize = placeholderIconSize,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier.background(SpotifyColors.SurfaceElevated))
    }
}

@Composable
private fun SpotifyCoverImageCell(
    url: String,
    placeholderIconSize: Dp,
    modifier: Modifier = Modifier,
) {
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(url)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    ) {
        val state = painter.state.collectAsState().value
        if (state is AsyncImagePainter.State.Loading || state is AsyncImagePainter.State.Error) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(SpotifyColors.SurfaceElevated),
            ) {
                Icon(
                    painter = painterResource(R.drawable.small_icon),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(placeholderIconSize),
                )
            }
        } else {
            SubcomposeAsyncImageContent()
        }
    }
}

@Composable
fun SpotifyLibraryGridItem(
    title: String,
    subtitle: String?,
    thumbnails: List<String>,
    modifier: Modifier = Modifier,
    placeholderType: SpotifyLibraryPlaceholderType = SpotifyLibraryPlaceholderType.PLAYLIST,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    isPinned: Boolean = false,
    leadingBadge: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SpotifyLibraryCover(
            thumbnails = thumbnails,
            placeholderType = placeholderType,
            cornerRadius = ThumbnailCornerRadius,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )

        if (isPinned || !subtitle.isNullOrEmpty() || leadingBadge != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isPinned) {
                    Icon(
                        painter = painterResource(R.drawable.ic_push_pin),
                        contentDescription = null,
                        tint = SpotifyColors.Green,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(12.dp),
                    )
                }
                leadingBadge?.invoke()
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = SpotifyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun SpotifyLibraryListItem(
    title: String,
    subtitle: String?,
    thumbnails: List<String>,
    modifier: Modifier = Modifier,
    placeholderType: SpotifyLibraryPlaceholderType = SpotifyLibraryPlaceholderType.PLAYLIST,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    isPinned: Boolean = false,
    leadingBadge: (@Composable () -> Unit)? = null,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        SpotifyLibraryCover(
            thumbnails = thumbnails,
            placeholderType = placeholderType,
            cornerRadius = ThumbnailCornerRadius,
            modifier = Modifier.size(LibraryListThumbnailSize),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (isPinned || !subtitle.isNullOrEmpty() || leadingBadge != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPinned) {
                        Icon(
                            painter = painterResource(R.drawable.ic_push_pin),
                            contentDescription = null,
                            tint = SpotifyColors.Green,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(13.dp),
                        )
                    }
                    leadingBadge?.invoke()
                    if (!subtitle.isNullOrEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = SpotifyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        trailingContent()
    }
}
