/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.metrolist.music.MainActivity
import com.metrolist.music.R
import com.metrolist.music.constants.HideYtmLikedSongsKey
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.di.ApplicationScope
import com.metrolist.music.utils.SpotifyTokenManager
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.get
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.SpotifyMapper
import com.metrolist.spotify.models.SpotifyHomeFeedItem
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun widgetManager(): MetrolistWidgetManager
}

@Singleton
class MetrolistWidgetManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) {
    private data class ShortcutCandidate(
        val uniqueKey: String,
        val targetType: String,
        val targetId: String,
        val title: String,
        val subtitle: String? = null,
        val imageUrl: String? = null,
        val isArtist: Boolean = false,
        val useLikedSongsArt: Boolean = false,
    )

    private data class ResolvedShortcut(
        val candidate: ShortcutCandidate,
        val bitmap: Bitmap,
    )

    private data class WidgetShelfBundle(
        val featured: ResolvedShortcut?,
        val activeShortcuts: List<ResolvedShortcut>,
        val idleShortcuts: List<ResolvedShortcut>,
        val spotifyAuthenticated: Boolean,
        val loadedAtMs: Long,
    )

    private data class PlaybackSnapshot(
        val title: String,
        val artist: String,
        val artworkUri: String?,
        val isPlaying: Boolean,
        val hasActiveMedia: Boolean,
    )

    private val imageLoader by lazy {
        ImageLoader.Builder(context)
            .crossfade(false)
            .build()
    }

    private val renderMutex = Mutex()
    private val shortcutMutex = Mutex()

    private var cachedArtworkUri: String? = null
    private var cachedRawAlbumArt: Bitmap? = null
    private var cachedRoundedAlbumArt: Bitmap? = null
    private var cachedBgColor: Int = DEFAULT_ACTIVE_BG_COLOR

    @Volatile
    private var cachedShelfBundle: WidgetShelfBundle? = null

    @Volatile
    private var lastPlaybackSnapshot: PlaybackSnapshot? = null

    private val defaultRoundedArt: Bitmap by lazy {
        createBrandTileBitmap(ARTWORK_SIZE, ARTWORK_SIZE * CORNER_RATIO_ARTWORK)
    }

    private val defaultRoundedTile: Bitmap by lazy {
        createBrandTileBitmap(TILE_SIZE, TILE_SIZE * CORNER_RATIO_TILE)
    }

    private val likedSongsTileBitmap: Bitmap by lazy {
        createLikedSongsBitmap(TILE_SIZE, TILE_SIZE * CORNER_RATIO_TILE)
    }

    private val likedSongsFeaturedBitmap: Bitmap by lazy {
        createLikedSongsBitmap(ARTWORK_SIZE, ARTWORK_SIZE * CORNER_RATIO_ARTWORK)
    }

    suspend fun updateWidgets(
        title: String,
        artist: String,
        artworkUri: String?,
        isPlaying: Boolean,
        hasActiveMedia: Boolean = true,
    ) {
        val snapshot = PlaybackSnapshot(
            title = title,
            artist = artist,
            artworkUri = artworkUri,
            isPlaying = isPlaying,
            hasActiveMedia = hasActiveMedia,
        )
        lastPlaybackSnapshot = snapshot
        renderSnapshot(snapshot)
    }

    suspend fun refreshWidgetsFromReceiver() {
        val snapshot = lastPlaybackSnapshot ?: PlaybackSnapshot(
            title = context.getString(R.string.no_song_playing),
            artist = context.getString(R.string.tap_to_open),
            artworkUri = null,
            isPlaying = false,
            hasActiveMedia = false,
        )
        renderSnapshot(snapshot)
    }

    fun resetToIdleAsync() {
        lastPlaybackSnapshot = null
        cachedArtworkUri = null
        cachedRawAlbumArt = null
        cachedRoundedAlbumArt = null
        cachedBgColor = DEFAULT_ACTIVE_BG_COLOR

        applicationScope.launch(Dispatchers.IO) {
            runCatching {
                refreshWidgetsFromReceiver()
            }
        }
    }

    private suspend fun renderSnapshot(snapshot: PlaybackSnapshot) {
        renderMutex.withLock {
            val appWidgetManager = AppWidgetManager.getInstance(context) ?: return@withLock
            val componentName = ComponentName(context, MusicWidgetReceiver::class.java)
            val widgetIds = runCatching { appWidgetManager.getAppWidgetIds(componentName) }
                .getOrNull() ?: IntArray(0)
            if (widgetIds.isEmpty()) return@withLock

            var roundedAlbumArt = defaultRoundedArt
            var activeBgColor = DEFAULT_ACTIVE_BG_COLOR

            if (snapshot.hasActiveMedia) {
                if (snapshot.artworkUri != cachedArtworkUri ||
                    (snapshot.artworkUri != null && cachedRawAlbumArt == null)
                ) {
                    val fetched = snapshot.artworkUri?.let { loadBitmap(it, ARTWORK_SIZE) }
                    cachedArtworkUri = snapshot.artworkUri
                    cachedRawAlbumArt = fetched
                    cachedRoundedAlbumArt = fetched?.let {
                        getRoundedCornerBitmap(it, ARTWORK_SIZE, ARTWORK_SIZE * CORNER_RATIO_ARTWORK)
                    }
                    cachedBgColor = fetched?.let { extractWidgetBackgroundColor(it) }
                        ?: DEFAULT_ACTIVE_BG_COLOR
                }
                roundedAlbumArt = cachedRoundedAlbumArt ?: defaultRoundedArt
                activeBgColor = cachedBgColor
            } else {
                activeBgColor = IDLE_BG_COLOR
            }

            val shelfBundle = getOrLoadShelfBundle()

            widgetIds.forEach { widgetId ->
                val remoteViews = buildResponsiveRemoteViews(
                    options = appWidgetManager.getAppWidgetOptions(widgetId),
                    snapshot = snapshot,
                    roundedAlbumArt = roundedAlbumArt,
                    activeBgColor = activeBgColor,
                    shelfBundle = shelfBundle,
                )
                runCatching {
                    appWidgetManager.updateAppWidget(widgetId, remoteViews)
                }
            }
        }
    }

    private fun buildResponsiveRemoteViews(
        options: Bundle,
        snapshot: PlaybackSnapshot,
        roundedAlbumArt: Bitmap,
        activeBgColor: Int,
        shelfBundle: WidgetShelfBundle,
    ): RemoteViews {
        val compactViews = createCompactRemoteViews(
            snapshot = snapshot,
            roundedAlbumArt = roundedAlbumArt,
            bgColor = if (snapshot.hasActiveMedia) activeBgColor else IDLE_BG_COLOR,
            featured = shelfBundle.featured,
        )
        val mediumViews = if (snapshot.hasActiveMedia) {
            createActiveShelfRemoteViews(
                layoutRes = R.layout.widget_spotify_medium,
                snapshot = snapshot,
                roundedAlbumArt = roundedAlbumArt,
                bgColor = activeBgColor,
                shortcuts = shelfBundle.activeShortcuts,
                maxShortcuts = 4,
                includeLabels = false,
            )
        } else {
            createIdleShelfRemoteViews(
                layoutRes = R.layout.widget_spotify_idle_medium,
                featured = shelfBundle.featured,
                shortcuts = shelfBundle.idleShortcuts,
                maxShortcuts = 4,
                includeLabels = false,
            )
        }
        val expandedViews = if (snapshot.hasActiveMedia) {
            createActiveShelfRemoteViews(
                layoutRes = R.layout.widget_spotify_expanded,
                snapshot = snapshot,
                roundedAlbumArt = roundedAlbumArt,
                bgColor = activeBgColor,
                shortcuts = shelfBundle.activeShortcuts,
                maxShortcuts = 8,
                includeLabels = true,
            )
        } else {
            createIdleShelfRemoteViews(
                layoutRes = R.layout.widget_spotify_idle_expanded,
                featured = shelfBundle.featured,
                shortcuts = shelfBundle.idleShortcuts,
                maxShortcuts = 8,
                includeLabels = true,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(
                mapOf(
                    SIZE_COMPACT to compactViews,
                    SIZE_MEDIUM to mediumViews,
                    SIZE_EXPANDED to expandedViews,
                ),
            )
        }

        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        return when {
            minHeight in 1 until COMPACT_MAX_HEIGHT_DP -> compactViews
            minHeight >= EXPANDED_MIN_HEIGHT_DP -> expandedViews
            else -> mediumViews
        }
    }

    private fun createCompactRemoteViews(
        snapshot: PlaybackSnapshot,
        roundedAlbumArt: Bitmap,
        bgColor: Int,
        featured: ResolvedShortcut?,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_spotify_compact)
        views.setInt(R.id.widget_bg_image, "setColorFilter", bgColor)

        if (snapshot.hasActiveMedia) {
            views.setImageViewBitmap(R.id.widget_album_art, roundedAlbumArt)
            views.setTextViewText(R.id.widget_song_title, snapshot.title)
            views.setTextViewText(R.id.widget_artist_name, snapshot.artist)
            views.setViewVisibility(R.id.widget_controls_row, View.VISIBLE)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (snapshot.isPlaying) R.drawable.widget_ic_pause_dark else R.drawable.widget_ic_play_dark,
            )
            views.setOnClickPendingIntent(R.id.widget_compact_root, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_album_art, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_text_container, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_brand_logo, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_prev_button, previousIntent)
            views.setOnClickPendingIntent(R.id.widget_play_pause_container, playPauseIntent)
            views.setOnClickPendingIntent(R.id.widget_next_button, nextIntent)
        } else {
            val featuredArt = featured?.bitmap ?: defaultRoundedArt
            val title = featured?.candidate?.title ?: context.getString(R.string.no_song_playing)
            val subtitle = featured?.candidate?.subtitle?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.tap_to_open)
            val clickIntent = featured?.let {
                shortcutPendingIntent(REQUEST_CODE_FEATURED, it.candidate)
            } ?: openAppIntent

            views.setImageViewBitmap(R.id.widget_album_art, featuredArt)
            views.setTextViewText(R.id.widget_song_title, title)
            views.setTextViewText(R.id.widget_artist_name, subtitle)
            views.setViewVisibility(R.id.widget_controls_row, View.GONE)
            views.setOnClickPendingIntent(R.id.widget_compact_root, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_album_art, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_text_container, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_brand_logo, openAppIntent)
        }

        return views
    }

    private fun createActiveShelfRemoteViews(
        layoutRes: Int,
        snapshot: PlaybackSnapshot,
        roundedAlbumArt: Bitmap,
        bgColor: Int,
        shortcuts: List<ResolvedShortcut>,
        maxShortcuts: Int,
        includeLabels: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        views.setInt(R.id.widget_bg_image, "setColorFilter", bgColor)
        views.setImageViewBitmap(R.id.widget_album_art, roundedAlbumArt)
        views.setTextViewText(R.id.widget_song_title, snapshot.title)
        views.setTextViewText(R.id.widget_artist_name, snapshot.artist)
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (snapshot.isPlaying) R.drawable.widget_ic_pause_dark else R.drawable.widget_ic_play_dark,
        )

        views.setOnClickPendingIntent(R.id.widget_top_section, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_album_art, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_text_container, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_brand_logo, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_prev_button, previousIntent)
        views.setOnClickPendingIntent(R.id.widget_play_pause_container, playPauseIntent)
        views.setOnClickPendingIntent(R.id.widget_next_button, nextIntent)

        bindShortcutShelf(views, shortcuts, maxShortcuts, includeLabels)
        return views
    }

    private fun createIdleShelfRemoteViews(
        layoutRes: Int,
        featured: ResolvedShortcut?,
        shortcuts: List<ResolvedShortcut>,
        maxShortcuts: Int,
        includeLabels: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        views.setInt(R.id.widget_bg_image, "setColorFilter", IDLE_BG_COLOR)

        val featuredBitmap = featured?.bitmap ?: defaultRoundedArt
        val featuredTitle = featured?.candidate?.title ?: context.getString(R.string.widget_idle_title)
        val featuredSubtitle = featured?.candidate?.subtitle?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.widget_idle_subtitle)
        val featuredIntent = featured?.let {
            shortcutPendingIntent(REQUEST_CODE_FEATURED, it.candidate)
        } ?: openAppIntent

        views.setImageViewBitmap(R.id.widget_featured_art, featuredBitmap)
        views.setTextViewText(R.id.widget_featured_title, featuredTitle)
        views.setTextViewText(R.id.widget_featured_subtitle, featuredSubtitle)
        views.setOnClickPendingIntent(R.id.widget_featured_container, featuredIntent)
        views.setOnClickPendingIntent(R.id.widget_featured_art, featuredIntent)
        views.setOnClickPendingIntent(R.id.widget_brand_logo, openAppIntent)

        bindShortcutShelf(views, shortcuts, maxShortcuts, includeLabels)
        return views
    }

    private fun bindShortcutShelf(
        views: RemoteViews,
        shortcuts: List<ResolvedShortcut>,
        maxShortcuts: Int,
        includeLabels: Boolean,
    ) {
        if (maxShortcuts > 4) {
            views.setViewVisibility(
                R.id.widget_shortcuts_row_2,
                if (shortcuts.size > 4) View.VISIBLE else View.GONE,
            )
        }

        for (index in 0 until maxShortcuts) {
            val containerId = SHORTCUT_CONTAINER_IDS[index]
            val artId = SHORTCUT_ART_IDS[index]
            val labelId = SHORTCUT_LABEL_IDS[index]
            val shortcut = shortcuts.getOrNull(index)

            if (shortcut == null) {
                views.setViewVisibility(containerId, View.INVISIBLE)
                views.setOnClickPendingIntent(containerId, openAppIntent)
                if (includeLabels) {
                    views.setTextViewText(labelId, "")
                }
            } else {
                views.setViewVisibility(containerId, View.VISIBLE)
                views.setImageViewBitmap(artId, shortcut.bitmap)
                views.setOnClickPendingIntent(
                    containerId,
                    shortcutPendingIntent(REQUEST_CODE_SHORTCUT_BASE + index, shortcut.candidate),
                )
                if (includeLabels) {
                    views.setTextViewText(labelId, shortcut.candidate.title)
                }
            }
        }
    }

    private suspend fun getOrLoadShelfBundle(): WidgetShelfBundle {
        val currentSpotifyAuth = runCatching { SpotifyTokenManager.ensureAuthenticated() }
            .getOrDefault(false)
        val cached = cachedShelfBundle
        val now = System.currentTimeMillis()
        if (cached != null &&
            cached.spotifyAuthenticated == currentSpotifyAuth &&
            now - cached.loadedAtMs < SHORTCUT_CACHE_TTL_MS
        ) {
            return cached
        }

        return shortcutMutex.withLock {
            val latestSpotifyAuth = runCatching { SpotifyTokenManager.ensureAuthenticated() }
                .getOrDefault(false)
            val refreshedCache = cachedShelfBundle
            val checkTime = System.currentTimeMillis()
            if (refreshedCache != null &&
                refreshedCache.spotifyAuthenticated == latestSpotifyAuth &&
                checkTime - refreshedCache.loadedAtMs < SHORTCUT_CACHE_TTL_MS
            ) {
                return@withLock refreshedCache
            }

            val loaded = withContext(Dispatchers.IO) {
                loadShelfBundleLocked(latestSpotifyAuth, checkTime)
            }
            cachedShelfBundle = loaded
            loaded
        }
    }

    private suspend fun loadShelfBundleLocked(
        spotifyAuthenticated: Boolean,
        nowMs: Long,
    ): WidgetShelfBundle {
        val homeCandidates = mutableListOf<ShortcutCandidate>()
        val speedDialCandidates = mutableListOf<ShortcutCandidate>()
        var likedSongsCandidate: ShortcutCandidate? = null
        val playlistCandidates = mutableListOf<ShortcutCandidate>()
        val artistCandidates = mutableListOf<ShortcutCandidate>()
        val albumCandidates = mutableListOf<ShortcutCandidate>()
        val fallbackCandidates = mutableListOf<ShortcutCandidate>()

        val hideYtmLikedSongs = context.dataStore.get(HideYtmLikedSongsKey, true)

        if (spotifyAuthenticated) {
            coroutineScope {
                val homeDeferred = async { runCatching { Spotify.home(sectionItemsLimit = 8).getOrNull() }.getOrNull() }
                val playlistsDeferred = async { runCatching { Spotify.myPlaylists(limit = 16).getOrNull() }.getOrNull() }
                val topArtistsDeferred = async { runCatching { Spotify.topArtists(limit = 8).getOrNull() }.getOrNull() }
                val myArtistsDeferred = async { runCatching { Spotify.myArtists(limit = 8).getOrNull() }.getOrNull() }
                val likedDeferred = async { runCatching { Spotify.likedSongs(limit = 1).getOrNull() }.getOrNull() }

                val homeFeed = homeDeferred.await()
                val myPlaylists = playlistsDeferred.await()
                val topArtists = topArtistsDeferred.await()
                val myArtists = myArtistsDeferred.await()
                val spotifyLiked = likedDeferred.await()

                homeFeed?.sections?.forEach { section ->
                    section.items.forEach { item ->
                        when (item) {
                            is SpotifyHomeFeedItem.Playlist -> {
                                if (item.id.isNotBlank() && item.name.isNotBlank()) {
                                    val sub = item.description?.takeIf { it.isNotBlank() }
                                        ?: item.madeForUsername?.let { context.getString(R.string.widget_recommended_for_you) }
                                        ?: item.ownerName?.takeIf { it.isNotBlank() }
                                        ?: section.title?.takeIf { it.isNotBlank() }
                                    homeCandidates += ShortcutCandidate(
                                        uniqueKey = "spotify_playlist:${item.id}",
                                        targetType = MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_PLAYLIST,
                                        targetId = item.id,
                                        title = item.name,
                                        subtitle = sub,
                                        imageUrl = item.imageUrl,
                                    )
                                }
                            }
                            is SpotifyHomeFeedItem.Album -> {
                                if (item.id.isNotBlank() && item.name.isNotBlank()) {
                                    homeCandidates += ShortcutCandidate(
                                        uniqueKey = "spotify_album:${item.id}",
                                        targetType = MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_ALBUM,
                                        targetId = item.id,
                                        title = item.name,
                                        subtitle = item.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                                        imageUrl = item.imageUrl,
                                    )
                                }
                            }
                            is SpotifyHomeFeedItem.Artist -> {
                                if (item.id.isNotBlank() && item.name.isNotBlank()) {
                                    artistCandidates += ShortcutCandidate(
                                        uniqueKey = "artist:${item.id}",
                                        targetType = MusicWidgetReceiver.TARGET_TYPE_ARTIST,
                                        targetId = item.id,
                                        title = item.name,
                                        imageUrl = item.imageUrl,
                                        isArtist = true,
                                    )
                                }
                            }
                        }
                    }
                }

                if ((spotifyLiked?.total ?: 0) > 0) {
                    likedSongsCandidate = ShortcutCandidate(
                        uniqueKey = "liked_songs",
                        targetType = MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_LIKED,
                        targetId = "spotify_liked",
                        title = context.getString(R.string.liked_songs_title),
                        imageUrl = null,
                        useLikedSongsArt = true,
                    )
                }

                myPlaylists?.items?.forEach { pl ->
                    if (pl.id.isNotBlank() && pl.name.isNotBlank() && !pl.id.equals("liked", ignoreCase = true)) {
                        val sub = pl.description?.takeIf { it.isNotBlank() }
                            ?: pl.owner?.displayName?.takeIf { it.isNotBlank() }
                        playlistCandidates += ShortcutCandidate(
                            uniqueKey = "spotify_playlist:${pl.id}",
                            targetType = MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_PLAYLIST,
                            targetId = pl.id,
                            title = pl.name,
                            subtitle = sub,
                            imageUrl = SpotifyMapper.getPlaylistThumbnail(pl),
                        )
                    }
                }

                val combinedArtists = buildList {
                    topArtists?.items?.let { addAll(it) }
                    myArtists?.items?.let { addAll(it) }
                }
                combinedArtists.forEach { spArtist ->
                    if (spArtist.id.isNotBlank() && spArtist.name.isNotBlank()) {
                        val artUrl = spArtist.images.maxByOrNull { it.width ?: 0 }?.url
                            ?: spArtist.images.firstOrNull()?.url
                        artistCandidates += ShortcutCandidate(
                            uniqueKey = "artist:${spArtist.id}",
                            targetType = MusicWidgetReceiver.TARGET_TYPE_ARTIST,
                            targetId = spArtist.id,
                            title = spArtist.name,
                            imageUrl = artUrl,
                            isArtist = true,
                        )
                    }
                }
            }
        }

        // Local SpeedDial pins
        runCatching {
            database.speedDialDao.getAll().first().forEach { item ->
                mapSpeedDialToCandidate(item)?.let { speedDialCandidates += it }
            }
        }

        // Local database playlists, liked songs, artists, albums, downloads
        runCatching {
            if (likedSongsCandidate == null) {
                val localLikedCount = database.likedSongsCount().first()
                if (localLikedCount > 0 && !(spotifyAuthenticated && hideYtmLikedSongs)) {
                    likedSongsCandidate = ShortcutCandidate(
                        uniqueKey = "liked_songs",
                        targetType = MusicWidgetReceiver.TARGET_TYPE_LIKED,
                        targetId = "liked",
                        title = context.getString(R.string.liked_songs_title),
                        useLikedSongsArt = true,
                    )
                }
            }
        }

        runCatching {
            database.playlistsByCreateDateAsc().first().forEach { pl ->
                val browseId = pl.playlist.browseId
                val targetType = if (browseId != null && !pl.playlist.isLocal && pl.songCount == 0) {
                    MusicWidgetReceiver.TARGET_TYPE_ONLINE
                } else {
                    MusicWidgetReceiver.TARGET_TYPE_LOCAL
                }
                val targetId = if (targetType == MusicWidgetReceiver.TARGET_TYPE_ONLINE) browseId!! else pl.id
                if (targetId.isNotBlank() && pl.title.isNotBlank()) {
                    playlistCandidates += ShortcutCandidate(
                        uniqueKey = "$targetType:$targetId",
                        targetType = targetType,
                        targetId = targetId,
                        title = pl.title,
                        imageUrl = pl.thumbnails.firstOrNull(),
                    )
                }
            }
        }

        runCatching {
            database.mostPlayedArtists(EPOCH_TIME, limit = 8).first().forEach { artist ->
                if (artist.id.isNotBlank() && artist.title.isNotBlank()) {
                    artistCandidates += ShortcutCandidate(
                        uniqueKey = "artist:${artist.id}",
                        targetType = MusicWidgetReceiver.TARGET_TYPE_ARTIST,
                        targetId = artist.id,
                        title = artist.title,
                        imageUrl = artist.thumbnailUrl,
                        isArtist = true,
                    )
                }
            }
        }

        runCatching {
            database.mostPlayedAlbums(EPOCH_TIME, limit = 8).first().forEach { album ->
                if (album.id.isNotBlank() && album.title.isNotBlank()) {
                    val isSpotify = album.id.startsWith("spotify:")
                    val targetId = album.id.removePrefix("spotify:")
                    albumCandidates += ShortcutCandidate(
                        uniqueKey = "album:${album.id}",
                        targetType = if (isSpotify) {
                            MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_ALBUM
                        } else {
                            MusicWidgetReceiver.TARGET_TYPE_ALBUM
                        },
                        targetId = targetId,
                        title = album.title,
                        subtitle = album.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                        imageUrl = album.thumbnailUrl,
                    )
                }
            }
        }

        runCatching {
            val downloaded = database.downloadedSongsByCreateDateAsc().first()
            if (downloaded.isNotEmpty()) {
                fallbackCandidates += ShortcutCandidate(
                    uniqueKey = "downloaded_songs",
                    targetType = MusicWidgetReceiver.TARGET_TYPE_DOWNLOADED,
                    targetId = "downloaded",
                    title = context.getString(R.string.downloaded_songs),
                    imageUrl = downloaded.firstOrNull { !it.song.thumbnailUrl.isNullOrBlank() }?.song?.thumbnailUrl,
                )
            }
        }

        runCatching {
            val topSongs = database.mostPlayedSongs(EPOCH_TIME, limit = 50).first()
            if (topSongs.isNotEmpty()) {
                fallbackCandidates += ShortcutCandidate(
                    uniqueKey = "top_songs:50",
                    targetType = MusicWidgetReceiver.TARGET_TYPE_TOP,
                    targetId = "50",
                    title = context.getString(R.string.my_top),
                    imageUrl = topSongs.firstOrNull { !it.song.thumbnailUrl.isNullOrBlank() }?.song?.thumbnailUrl,
                )
            }
        }

        val featuredCandidate = selectFeaturedCandidate(
            homeCandidates = homeCandidates,
            speedDialCandidates = speedDialCandidates,
            playlistCandidates = playlistCandidates,
            albumCandidates = albumCandidates,
            fallbackCandidates = fallbackCandidates,
        )

        val activeShelfCandidates = assembleShelfCandidates(
            excludeKey = null,
            likedSongsCandidate = likedSongsCandidate,
            homeCandidates = homeCandidates,
            speedDialCandidates = speedDialCandidates,
            playlistCandidates = playlistCandidates,
            artistCandidates = artistCandidates,
            albumCandidates = albumCandidates,
            fallbackCandidates = fallbackCandidates,
        )

        val idleShelfCandidates = assembleShelfCandidates(
            excludeKey = featuredCandidate?.uniqueKey,
            likedSongsCandidate = likedSongsCandidate,
            homeCandidates = homeCandidates,
            speedDialCandidates = speedDialCandidates,
            playlistCandidates = playlistCandidates,
            artistCandidates = artistCandidates,
            albumCandidates = albumCandidates,
            fallbackCandidates = fallbackCandidates,
        )

        val uniqueToFetch = linkedMapOf<String, ShortcutCandidate>()
        featuredCandidate?.let { uniqueToFetch[it.uniqueKey] = it }
        activeShelfCandidates.forEach { uniqueToFetch.putIfAbsent(it.uniqueKey, it) }
        idleShelfCandidates.forEach { uniqueToFetch.putIfAbsent(it.uniqueKey, it) }

        val resolvedMap = coroutineScope {
            uniqueToFetch.values.map { candidate ->
                async {
                    val bmp = resolveTileBitmap(
                        candidate = candidate,
                        size = if (candidate.uniqueKey == featuredCandidate?.uniqueKey) ARTWORK_SIZE else TILE_SIZE,
                        cornerRadius = if (candidate.uniqueKey == featuredCandidate?.uniqueKey) {
                            ARTWORK_SIZE * CORNER_RATIO_ARTWORK
                        } else {
                            TILE_SIZE * CORNER_RATIO_TILE
                        },
                    )
                    candidate.uniqueKey to ResolvedShortcut(candidate, bmp)
                }
            }.awaitAll().toMap()
        }

        val featured = featuredCandidate?.let { resolvedMap[it.uniqueKey] }
        val activeResolved = activeShelfCandidates.mapNotNull { resolvedMap[it.uniqueKey] }
        val idleResolved = idleShelfCandidates.mapNotNull { resolvedMap[it.uniqueKey] }

        return WidgetShelfBundle(
            featured = featured,
            activeShortcuts = activeResolved,
            idleShortcuts = idleResolved,
            spotifyAuthenticated = spotifyAuthenticated,
            loadedAtMs = nowMs,
        )
    }

    private fun selectFeaturedCandidate(
        homeCandidates: List<ShortcutCandidate>,
        speedDialCandidates: List<ShortcutCandidate>,
        playlistCandidates: List<ShortcutCandidate>,
        albumCandidates: List<ShortcutCandidate>,
        fallbackCandidates: List<ShortcutCandidate>,
    ): ShortcutCandidate? {
        return homeCandidates.firstOrNull { !it.imageUrl.isNullOrBlank() && !it.isArtist }
            ?: speedDialCandidates.firstOrNull {
                !it.useLikedSongsArt && !it.imageUrl.isNullOrBlank() && !it.isArtist
            }
            ?: playlistCandidates.firstOrNull { !it.imageUrl.isNullOrBlank() }
            ?: albumCandidates.firstOrNull { !it.imageUrl.isNullOrBlank() }
            ?: homeCandidates.firstOrNull()
            ?: playlistCandidates.firstOrNull()
            ?: fallbackCandidates.firstOrNull()
    }

    private fun assembleShelfCandidates(
        excludeKey: String?,
        likedSongsCandidate: ShortcutCandidate?,
        homeCandidates: List<ShortcutCandidate>,
        speedDialCandidates: List<ShortcutCandidate>,
        playlistCandidates: List<ShortcutCandidate>,
        artistCandidates: List<ShortcutCandidate>,
        albumCandidates: List<ShortcutCandidate>,
        fallbackCandidates: List<ShortcutCandidate>,
    ): List<ShortcutCandidate> {
        val result = ArrayList<ShortcutCandidate>(8)
        val seenKeys = HashSet<String>()
        val seenNames = HashSet<String>()
        if (excludeKey != null) {
            seenKeys += excludeKey
        }

        fun tryAdd(candidate: ShortcutCandidate?): Boolean {
            if (candidate == null || result.size >= 8) return false
            val normName = "${candidate.isArtist}:${candidate.title.trim().lowercase()}"
            if (candidate.uniqueKey in seenKeys || normName in seenNames) return false
            seenKeys += candidate.uniqueKey
            seenNames += normName
            result += candidate
            return true
        }

        val primaryPool = buildList {
            addAll(speedDialCandidates.filter { !it.isArtist && !it.useLikedSongsArt })
            addAll(homeCandidates)
            addAll(playlistCandidates)
            addAll(albumCandidates)
            addAll(fallbackCandidates)
        }

        // Slot 1: first discovery/playlist
        tryAdd(primaryPool.firstOrNull { it.uniqueKey !in seenKeys })

        // Slot 2: Liked Songs tile (matches Spotify widget gradient heart tile)
        tryAdd(likedSongsCandidate)

        // Slot 3: another chart/playlist
        for (c in primaryPool) {
            if (result.size >= 3) break
            tryAdd(c)
        }

        // Slot 4: preferred circular Artist tile in first row (slots 1..4)
        val leadArtist = artistCandidates.firstOrNull { !it.imageUrl.isNullOrBlank() }
            ?: artistCandidates.firstOrNull()
        tryAdd(leadArtist)

        // Fill remaining slots (up to 8) across playlists, albums, artists, and fallbacks
        for (c in primaryPool) {
            if (result.size >= 8) break
            tryAdd(c)
        }
        for (artist in artistCandidates) {
            if (result.size >= 8) break
            tryAdd(artist)
        }

        return result
    }

    private fun mapSpeedDialToCandidate(item: com.metrolist.music.db.entities.SpeedDialItem): ShortcutCandidate? {
        if (item.id.isBlank() || item.title.isBlank()) return null
        if (item.id == "spotify:liked" || item.id == "liked") {
            return ShortcutCandidate(
                uniqueKey = "liked_songs",
                targetType = MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_LIKED,
                targetId = "spotify_liked",
                title = context.getString(R.string.liked_songs_title),
                useLikedSongsArt = true,
            )
        }
        return when (item.type) {
            "LOCAL_PLAYLIST" -> ShortcutCandidate(
                uniqueKey = "local:${item.id}",
                targetType = MusicWidgetReceiver.TARGET_TYPE_LOCAL,
                targetId = item.id,
                title = item.title,
                subtitle = item.subtitle,
                imageUrl = item.thumbnailUrl,
            )
            "PLAYLIST" -> {
                if (item.id.startsWith("spotify:")) {
                    val spId = item.id.removePrefix("spotify:")
                    ShortcutCandidate(
                        uniqueKey = "spotify_playlist:$spId",
                        targetType = MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_PLAYLIST,
                        targetId = spId,
                        title = item.title,
                        subtitle = item.subtitle,
                        imageUrl = item.thumbnailUrl,
                    )
                } else {
                    ShortcutCandidate(
                        uniqueKey = "online:${item.id}",
                        targetType = MusicWidgetReceiver.TARGET_TYPE_ONLINE,
                        targetId = item.id,
                        title = item.title,
                        subtitle = item.subtitle,
                        imageUrl = item.thumbnailUrl,
                    )
                }
            }
            "ALBUM" -> {
                if (item.id.startsWith("spotify:")) {
                    val spId = item.id.removePrefix("spotify:")
                    ShortcutCandidate(
                        uniqueKey = "spotify_album:$spId",
                        targetType = MusicWidgetReceiver.TARGET_TYPE_SPOTIFY_ALBUM,
                        targetId = spId,
                        title = item.title,
                        subtitle = item.subtitle,
                        imageUrl = item.thumbnailUrl,
                    )
                } else {
                    ShortcutCandidate(
                        uniqueKey = "album:${item.id}",
                        targetType = MusicWidgetReceiver.TARGET_TYPE_ALBUM,
                        targetId = item.id,
                        title = item.title,
                        subtitle = item.subtitle,
                        imageUrl = item.thumbnailUrl,
                    )
                }
            }
            "ARTIST" -> ShortcutCandidate(
                uniqueKey = "artist:${item.id}",
                targetType = MusicWidgetReceiver.TARGET_TYPE_ARTIST,
                targetId = item.id,
                title = item.title,
                imageUrl = item.thumbnailUrl,
                isArtist = true,
            )
            else -> null
        }
    }

    private suspend fun resolveTileBitmap(
        candidate: ShortcutCandidate,
        size: Int,
        cornerRadius: Float,
    ): Bitmap {
        if (candidate.useLikedSongsArt) {
            return if (size == ARTWORK_SIZE) likedSongsFeaturedBitmap else likedSongsTileBitmap
        }
        val raw = candidate.imageUrl?.takeIf { it.isNotBlank() }?.let { loadBitmap(it, size) }
        if (raw != null) {
            return if (candidate.isArtist) {
                getCircularBitmap(raw, size)
            } else {
                getRoundedCornerBitmap(raw, size, cornerRadius)
            }
        }
        return if (candidate.isArtist) {
            createCircularBrandBitmap(size)
        } else {
            defaultRoundedTile
        }
    }

    private suspend fun loadBitmap(url: String, size: Int): Bitmap? {
        return withContext(Dispatchers.IO) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(size, size)
                    .allowHardware(false)
                    .build()
                imageLoader.execute(request).image?.toBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun extractWidgetBackgroundColor(bitmap: Bitmap): Int {
        val palette = runCatching { Palette.from(bitmap).generate() }.getOrNull()
            ?: return DEFAULT_ACTIVE_BG_COLOR
        val swatchColor = palette.mutedSwatch?.rgb
            ?: palette.darkMutedSwatch?.rgb
            ?: palette.darkVibrantSwatch?.rgb
            ?: palette.vibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: return DEFAULT_ACTIVE_BG_COLOR

        val hsv = FloatArray(3)
        Color.colorToHSV(swatchColor, hsv)
        hsv[1] = hsv[1].coerceAtMost(0.56f)
        hsv[2] = hsv[2].coerceIn(0.28f, 0.48f)
        return Color.HSVToColor(0xFF, hsv)
    }

    private fun getRoundedCornerBitmap(
        source: Bitmap,
        targetSize: Int,
        cornerRadius: Float,
    ): Bitmap {
        val cropSize = minOf(source.width, source.height).coerceAtLeast(1)
        val xOffset = (source.width - cropSize) / 2
        val yOffset = (source.height - cropSize) / 2
        val cropped = Bitmap.createBitmap(source, xOffset, yOffset, cropSize, cropSize)
        val scaled = if (cropSize != targetSize) {
            Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        } else {
            cropped
        }

        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(
            RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
            cornerRadius,
            cornerRadius,
            paint,
        )

        if (scaled != cropped) scaled.recycle()
        if (cropped != source) cropped.recycle()
        return output
    }

    private fun getCircularBitmap(source: Bitmap, targetSize: Int): Bitmap {
        val cropSize = minOf(source.width, source.height).coerceAtLeast(1)
        val xOffset = (source.width - cropSize) / 2
        val yOffset = (source.height - cropSize) / 2
        val cropped = Bitmap.createBitmap(source, xOffset, yOffset, cropSize, cropSize)
        val scaled = if (cropSize != targetSize) {
            Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        } else {
            cropped
        }

        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val radius = targetSize / 2f
        canvas.drawCircle(radius, radius, radius, paint)

        if (scaled != cropped) scaled.recycle()
        if (cropped != source) cropped.recycle()
        return output
    }

    private fun createLikedSongsBitmap(size: Int, cornerRadius: Float): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                size.toFloat(),
                size.toFloat(),
                intArrayOf(0xFF4527E5.toInt(), 0xFF6F83F5.toInt(), 0xFFBBEAE4.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(
            RectF(0f, 0f, size.toFloat(), size.toFloat()),
            cornerRadius,
            cornerRadius,
            bgPaint,
        )

        // Centered white heart mark matching Spotify Liked Songs tile
        val w = size.toFloat()
        val h = size.toFloat()
        val heartPath = Path().apply {
            moveTo(w * 0.50f, h * 0.70f)
            cubicTo(w * 0.25f, h * 0.54f, w * 0.25f, h * 0.32f, w * 0.39f, h * 0.32f)
            cubicTo(w * 0.45f, h * 0.32f, w * 0.49f, h * 0.36f, w * 0.50f, h * 0.40f)
            cubicTo(w * 0.51f, h * 0.36f, w * 0.55f, h * 0.32f, w * 0.61f, h * 0.32f)
            cubicTo(w * 0.75f, h * 0.32f, w * 0.75f, h * 0.54f, w * 0.50f, h * 0.70f)
            close()
        }
        val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawPath(heartPath, heartPaint)
        return output
    }

    private fun createBrandTileBitmap(size: Int, cornerRadius: Float): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3A3A3C.toInt()
        }
        canvas.drawRoundRect(
            RectF(0f, 0f, size.toFloat(), size.toFloat()),
            cornerRadius,
            cornerRadius,
            bgPaint,
        )
        drawBrandMark(canvas, size)
        return output
    }

    private fun createCircularBrandBitmap(size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3A3A3C.toInt()
        }
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, bgPaint)
        drawBrandMark(canvas, size)
        return output
    }

    private fun drawBrandMark(canvas: Canvas, size: Int) {
        val drawable = ContextCompat.getDrawable(context, R.drawable.small_icon)?.mutate() ?: return
        drawable.setTint(Color.WHITE)
        val inset = (size * 0.24f).toInt()
        drawable.setBounds(inset, inset, size - inset, size - inset)
        drawable.draw(canvas)
    }

    private val openAppIntent: PendingIntent by lazy {
        PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private val playPauseIntent: PendingIntent by lazy {
        broadcastIntent(REQUEST_CODE_PLAY_PAUSE, MusicWidgetReceiver.ACTION_PLAY_PAUSE)
    }

    private val nextIntent: PendingIntent by lazy {
        broadcastIntent(REQUEST_CODE_NEXT, MusicWidgetReceiver.ACTION_NEXT)
    }

    private val previousIntent: PendingIntent by lazy {
        broadcastIntent(REQUEST_CODE_PREVIOUS, MusicWidgetReceiver.ACTION_PREVIOUS)
    }

    private fun broadcastIntent(requestCode: Int, actionName: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, MusicWidgetReceiver::class.java).apply { action = actionName },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun shortcutPendingIntent(requestCode: Int, candidate: ShortcutCandidate): PendingIntent {
        val intent = Intent(context, MusicWidgetReceiver::class.java).apply {
            action = MusicWidgetReceiver.ACTION_PLAY_TARGET
            putExtra(MusicWidgetReceiver.EXTRA_TARGET_TYPE, candidate.targetType)
            putExtra(MusicWidgetReceiver.EXTRA_TARGET_ID, candidate.targetId)
            putExtra(MusicWidgetReceiver.EXTRA_TARGET_TITLE, candidate.title)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val ARTWORK_SIZE = 128
        const val TILE_SIZE = 96
        const val CORNER_RATIO_ARTWORK = 0.14f
        const val CORNER_RATIO_TILE = 0.16f

        const val DEFAULT_ACTIVE_BG_COLOR = 0xFF475861.toInt()
        const val IDLE_BG_COLOR = 0xFF5A5759.toInt()

        const val COMPACT_MAX_HEIGHT_DP = 108
        const val EXPANDED_MIN_HEIGHT_DP = 196

        val SIZE_COMPACT = SizeF(170f, 48f)
        val SIZE_MEDIUM = SizeF(170f, 110f)
        val SIZE_EXPANDED = SizeF(170f, 196f)

        const val SHORTCUT_CACHE_TTL_MS = 5 * 60_000L

        const val REQUEST_CODE_OPEN_APP = 0
        const val REQUEST_CODE_PLAY_PAUSE = 1
        const val REQUEST_CODE_NEXT = 2
        const val REQUEST_CODE_PREVIOUS = 3
        const val REQUEST_CODE_FEATURED = 100
        const val REQUEST_CODE_SHORTCUT_BASE = 101

        val EPOCH_TIME: LocalDateTime = LocalDateTime.of(1970, 1, 1, 0, 0)

        val SHORTCUT_CONTAINER_IDS = intArrayOf(
            R.id.widget_shortcut_1,
            R.id.widget_shortcut_2,
            R.id.widget_shortcut_3,
            R.id.widget_shortcut_4,
            R.id.widget_shortcut_5,
            R.id.widget_shortcut_6,
            R.id.widget_shortcut_7,
            R.id.widget_shortcut_8,
        )

        val SHORTCUT_ART_IDS = intArrayOf(
            R.id.widget_shortcut_1_art,
            R.id.widget_shortcut_2_art,
            R.id.widget_shortcut_3_art,
            R.id.widget_shortcut_4_art,
            R.id.widget_shortcut_5_art,
            R.id.widget_shortcut_6_art,
            R.id.widget_shortcut_7_art,
            R.id.widget_shortcut_8_art,
        )

        val SHORTCUT_LABEL_IDS = intArrayOf(
            R.id.widget_shortcut_1_label,
            R.id.widget_shortcut_2_label,
            R.id.widget_shortcut_3_label,
            R.id.widget_shortcut_4_label,
            R.id.widget_shortcut_5_label,
            R.id.widget_shortcut_6_label,
            R.id.widget_shortcut_7_label,
            R.id.widget_shortcut_8_label,
        )
    }
}
