/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.player

import androidx.activity.compose.BackHandler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_ENDED
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import com.metrolist.music.LocalNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.music.BuildConfig
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.CropAlbumArtKey
import com.metrolist.music.constants.DarkModeKey
import com.metrolist.music.constants.EnableGoogleCastKey
import com.metrolist.music.constants.HideListenTogetherKey
import com.metrolist.music.constants.HidePlayerThumbnailKey
import com.metrolist.music.constants.HideStatusBarOnFullscreenKey
import com.metrolist.music.constants.KeepScreenOn
import com.metrolist.music.constants.PlayerBackgroundStyle
import com.metrolist.music.constants.PlayerBackgroundStyleKey
import com.metrolist.music.constants.PlayerButtonsStyle
import com.metrolist.music.constants.PlayerButtonsStyleKey
import com.metrolist.music.constants.PlayerHorizontalPadding
import com.metrolist.music.constants.QueuePeekHeight
import com.metrolist.music.constants.SimilarContent
import com.metrolist.music.constants.SleepTimerDefaultKey
import com.metrolist.music.constants.SleepTimerFadeOutKey
import com.metrolist.music.constants.SleepTimerStopAfterCurrentSongKey
import com.metrolist.music.constants.SliderStyle
import com.metrolist.music.constants.SliderStyleKey
import com.metrolist.music.constants.SquigglySliderKey
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.constants.UseNewPlayerDesignKey
import com.metrolist.music.db.entities.LyricsEntity
import com.metrolist.music.extensions.metadata
import com.metrolist.music.extensions.togglePlayPause
import com.metrolist.music.extensions.toggleRepeatMode
import com.metrolist.music.listentogether.RoomRole
import com.metrolist.music.lyrics.LyricsUtils
import com.metrolist.music.models.MediaMetadata
import com.metrolist.music.ui.component.BottomSheet
import com.metrolist.music.ui.component.BottomSheetState
import com.metrolist.music.ui.component.CastButton
import com.metrolist.music.ui.component.LocalBottomSheetPageState
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.Lyrics
import com.metrolist.music.ui.component.PlayerSliderTrack
import com.metrolist.music.ui.component.ResizableIconButton
import com.metrolist.music.ui.component.SpotifySliderThumb
import com.metrolist.music.ui.component.SquigglySlider
import com.metrolist.music.ui.component.WavySlider
import com.metrolist.music.ui.component.rememberBottomSheetState
import com.metrolist.music.ui.menu.PlayerMenu
import com.metrolist.music.ui.screens.settings.DarkMode
import com.metrolist.music.ui.theme.PlayerColorExtractor
import com.metrolist.music.ui.theme.PlayerSliderColors
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.ShowMediaInfo
import com.metrolist.music.ui.utils.ShowOffsetDialog
import com.metrolist.music.utils.SearchRoutes
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.utils.safeDataStoreEdit
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import com.metrolist.music.ui.component.Icon as MIcon
import androidx.compose.ui.focus.focusRequester


private val SpotifyPlayerHorizontalPadding = 20.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetPlayer(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier,
    pureBlack: Boolean,
) {
    val context = LocalContext.current
    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val menuState = LocalMenuState.current
    val sleepTimerDefaultSetTemplate = stringResource(R.string.sleep_timer_default_set)
    val copiedTitleStr = stringResource(R.string.copied_title)
    val copiedArtistStr = stringResource(R.string.copied_artist)
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val playerConnection = LocalPlayerConnection.current ?: return

    val (useNewPlayerDesign, onUseNewPlayerDesignChange) =
        rememberPreference(
            UseNewPlayerDesignKey,
            defaultValue = true,
        )
    val (hidePlayerThumbnail, onHidePlayerThumbnailChange) = rememberPreference(HidePlayerThumbnailKey, false)
    val (hideStatusBarOnFullscreen) = rememberPreference(HideStatusBarOnFullscreenKey, false)
    val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
    val enableGoogleCast by rememberPreference(EnableGoogleCastKey, defaultValue = true)
    val hideListenTogether by rememberPreference(HideListenTogetherKey, defaultValue = false)

    var showInlineLyrics by rememberSaveable {
        mutableStateOf(false)
    }
    var showDeviceSheet by rememberSaveable {
        mutableStateOf(false)
    }
    var showListenTogetherDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var isFullScreen by rememberSaveable {
        mutableStateOf(false)
    }

    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.GRADIENT,
    )
    val playerButtonsStyle by rememberEnumPreference(
        key = PlayerButtonsStyleKey,
        defaultValue = PlayerButtonsStyle.DEFAULT,
    )

    val isSystemInDarkTheme = isSystemInDarkTheme()
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
    val useDarkTheme =
        remember(darkTheme, isSystemInDarkTheme) {
            if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
        }

    val shouldUseDarkButtonColors =
        remember(playerBackground, useDarkTheme) {
            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> true
                PlayerBackgroundStyle.DEFAULT -> useDarkTheme
            }
        }

    val isPlaying by playerConnection.isPlaying.collectAsState()
    val isKeepScreenOn by rememberPreference(KeepScreenOn, false)
    val keepScreenOn = isPlaying && isKeepScreenOn

    DisposableEffect(playerBackground, state.isExpanded, useDarkTheme, keepScreenOn, isFullScreen, hideStatusBarOnFullscreen) {
        val window = (context as? android.app.Activity)?.window
        if (window != null && state.isExpanded) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)

            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> {
                    insetsController.isAppearanceLightStatusBars = false
                }

                PlayerBackgroundStyle.DEFAULT -> {
                    insetsController.isAppearanceLightStatusBars = !useDarkTheme
                }
            }

            if (isFullScreen && hideStatusBarOnFullscreen) {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }

            if (keepScreenOn && state.isExpanded) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        onDispose {
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = !useDarkTheme
                insetsController.show(WindowInsetsCompat.Type.statusBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    BackHandler(enabled = state.isExpanded) {
        state.collapseSoft()
    }

    BackHandler(enabled = state.isExpanded && showInlineLyrics) {
        showInlineLyrics = false
    }

    val onBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurface
        }
    val useBlackBackground =
        remember(isSystemInDarkTheme, darkTheme, pureBlack) {
            val useDarkTheme =
                if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
            useDarkTheme && pureBlack
        }

    val database = LocalDatabase.current
    val playbackState by playerConnection.playbackState.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
    val queueRoute by playerConnection.queueRoute.collectAsStateWithLifecycle()
    val automix by playerConnection.service.automixItems.collectAsStateWithLifecycle()
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
    val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
    val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()

    val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.DEFAULT)
    val squigglySlider by rememberPreference(SquigglySliderKey, defaultValue = false)

    // Listen Together state (reactive)
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRoleState = listenTogetherManager?.role?.collectAsStateWithLifecycle(initialValue = RoomRole.NONE)
    val isListenTogetherGuest = listenTogetherRoleState?.value == RoomRole.GUEST

    // Cast state - safely access castConnectionHandler to prevent crashes during service lifecycle changes
    val castHandler =
        remember(playerConnection) {
            try {
                playerConnection.service.castConnectionHandler
            } catch (e: Exception) {
                null
            }
        }
    val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    val castPosition by castHandler?.castPosition?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castDuration by castHandler?.castDuration?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castIsPlaying by castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.isExpanded) {
        if (state.isExpanded) {
            delay(100)
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                // Ignore if focus request fails
            }
        }
    }

    // Use Cast state when casting, otherwise local player
    val effectiveIsPlaying = if (isCasting) castIsPlaying else isPlaying

    // Use State objects for position/duration to pass to MiniPlayer without causing recomposition
    // These states persist across playback state changes to ensure continuous progress updates.
    // Seed from the player's current values so re-entering composition on resume shows the real
    // time immediately instead of flashing 0:00 until the first poll fires. runCatching guards the
    // player-not-ready race; the poll loop corrects duration if it isn't known yet.
    val positionState = remember { mutableLongStateOf(runCatching { playerConnection.player.currentPosition }.getOrDefault(0L)) }
    val durationState = remember {
        mutableLongStateOf(
            (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                ?: runCatching { playerConnection.player.duration }.getOrDefault(0L).coerceAtLeast(0L),
        )
    }

    // Convenience accessors for local use
    var position by positionState
    var duration by durationState

    // Sub-millisecond float position updated on display vsync while expanded & playing
    val smoothPositionState = remember { mutableFloatStateOf(positionState.longValue.toFloat()) }
    var smoothPositionFloat by smoothPositionState

    // Drag position retained as Float for smooth scrubbing; derived Long avoids invalidating non-drag observers
    var sliderDragPosition by remember { mutableStateOf<Float?>(null) }
    val isDraggingSlider by remember { derivedStateOf { sliderDragPosition != null } }
    val sliderPosition by remember { derivedStateOf { sliderDragPosition?.roundToLong() } }

    // Post-seek grace window prevents stale player/Cast position reads from flickering on drag release
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var seekGraceUntilRealtimeMs by remember { mutableLongStateOf(0L) }
    // Track when we last manually set position to avoid Cast overwriting it
    var lastManualSeekTime by remember { mutableLongStateOf(0L) }

    val effectivePosition by remember {
        derivedStateOf {
            if (isCasting && pendingSeekTargetMs == null) {
                castPosition
            } else {
                position
            }
        }
    }

    var gradientColors by remember {
        mutableStateOf<List<Color>>(emptyList())
    }
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

    // Issue #113: automix items can survive across restarts via the persisted queue
    // file even after the user disables "similar content". Gate the auto-append on
    // the live setting so toggling it off actually stops the queue from growing.
    val similarContentEnabled by rememberPreference(SimilarContent, defaultValue = true)
    if (similarContentEnabled && !canSkipNext && automix.isNotEmpty()) {
        playerConnection.service.addToQueueAutomix(automix[0], 0)
    } else if (!similarContentEnabled && automix.isNotEmpty()) {
        playerConnection.service.clearAutomix()
    }

    val defaultGradientColors = listOf(SpotifyColors.SurfaceHigh, SpotifyColors.Background)
    val fallbackColor = SpotifyColors.Background.toArgb()

    LaunchedEffect(mediaMetadata?.id, playerBackground) {
        if (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.BLUR) {
            val currentMetadata = mediaMetadata
            if (currentMetadata != null && currentMetadata.thumbnailUrl != null) {
                val cachedColors = gradientColorsCache[currentMetadata.id]
                if (cachedColors != null) {
                    gradientColors = cachedColors
                    return@LaunchedEffect
                }
                withContext(Dispatchers.IO) {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(currentMetadata.thumbnailUrl)
                            .size(100, 100)
                            .allowHardware(false)
                            .memoryCacheKey("gradient_${currentMetadata.id}")
                            .build()

                    val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                    if (result != null) {
                        val bitmap = result.image?.toBitmap()
                        if (bitmap != null) {
                            val palette =
                                withContext(Dispatchers.Default) {
                                    Palette
                                        .from(bitmap)
                                        .maximumColorCount(8)
                                        .resizeBitmapArea(100 * 100)
                                        .generate()
                                }
                            val extractedColors =
                                PlayerColorExtractor.extractGradientColors(
                                    palette = palette,
                                    fallbackColor = fallbackColor,
                                )
                            gradientColorsCache[currentMetadata.id] = extractedColors
                            withContext(Dispatchers.Main) { gradientColors = extractedColors }
                        }
                    }
                }
            }
        } else {
            gradientColors = emptyList()
        }
    }

    val targetPlayingFromRoute =
        queueRoute?.takeIf { it.isNotBlank() }
            ?: if (queueTitle.isNullOrBlank()) {
                mediaMetadata?.album?.id?.takeIf { it.isNotBlank() }?.let { "album/$it" }
            } else {
                null
            }
    val onPlayingFromClick: (() -> Unit)? =
        remember(targetPlayingFromRoute) {
            targetPlayingFromRoute?.let { route ->
                {
                    state.collapseSoft()
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                }
            }
        }

    LaunchedEffect(state.isExpanded, mediaMetadata?.id, currentLyrics) {
        val currentMeta = mediaMetadata
        if (state.isExpanded && currentMeta != null && currentLyrics == null) {
            delay(600)
            withContext(Dispatchers.IO) {
                runCatching {
                    val existing = database.lyrics(currentMeta.id).first()
                    if (existing == null) {
                        val entryPoint =
                            EntryPointAccessors.fromApplication(
                                context.applicationContext,
                                com.metrolist.music.di.LyricsHelperEntryPoint::class.java,
                            )
                        val fetched = entryPoint.lyricsHelper().getLyrics(currentMeta)
                        database.query {
                            upsert(LyricsEntity(currentMeta.id, fetched.lyrics, fetched.provider))
                        }
                    }
                }
            }
        }
    }

    val rawLyricsText =
        remember(currentLyrics) {
            currentLyrics
                ?.lyrics
                ?.takeIf { it.isNotBlank() && it != LyricsEntity.LYRICS_NOT_FOUND }
                ?.trim()
        }
    val isSyncedLyrics =
        remember(rawLyricsText) {
            rawLyricsText != null && Regex("""\[\d{1,2}:\d{2}""").containsMatchIn(rawLyricsText)
        }
    val parsedLyrics =
        remember(rawLyricsText, isSyncedLyrics) {
            if (rawLyricsText != null && isSyncedLyrics) {
                LyricsUtils.parseLyrics(rawLyricsText).filter { it.text.isNotBlank() }
            } else {
                emptyList()
            }
        }
    val plainLyricsLines =
        remember(rawLyricsText, isSyncedLyrics, parsedLyrics) {
            when {
                rawLyricsText == null -> emptyList()
                isSyncedLyrics -> parsedLyrics.map { it.text }
                else -> rawLyricsText.lines().map { it.trim() }.filter { it.isNotBlank() }
            }
        }
    val currentLyricIndex by remember(parsedLyrics) {
        derivedStateOf {
            if (parsedLyrics.isNotEmpty()) {
                LyricsUtils.findCurrentLineIndex(parsedLyrics, effectivePosition)
            } else {
                -1
            }
        }
    }
    val currentOneLineLyric =
        remember(parsedLyrics, currentLyricIndex, plainLyricsLines) {
            when {
                parsedLyrics.isNotEmpty() ->
                    parsedLyrics.getOrNull(currentLyricIndex.coerceAtLeast(0))?.text
                plainLyricsLines.isNotEmpty() -> plainLyricsLines.first()
                else -> null
            }
        }

    val TextBackgroundColor by animateColorAsState(
        targetValue =
            when (playerBackground) {
                PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
                PlayerBackgroundStyle.BLUR -> Color.White
                PlayerBackgroundStyle.GRADIENT -> Color.White
            },
        label = "TextBackgroundColor",
    )

    val icBackgroundColor by animateColorAsState(
        targetValue =
            when (playerBackground) {
                PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surface
                PlayerBackgroundStyle.BLUR -> Color.Black
                PlayerBackgroundStyle.GRADIENT -> Color.Black
            },
        label = "icBackgroundColor",
    )

    val (textButtonColor, iconButtonColor) =
        when {
            playerBackground == PlayerBackgroundStyle.BLUR ||
                playerBackground == PlayerBackgroundStyle.GRADIENT -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(Color.White, Color.Black)
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.onTertiary,
                        )
                    }
                }
            }

            else -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        if (useDarkTheme) {
                            Pair(Color.White, Color.Black)
                        } else {
                            Pair(Color.Black, Color.White)
                        }
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.onTertiary,
                        )
                    }
                }
            }
        }

    // Separate colors for Previous/Next buttons in PRIMARY/TERTIARY modes
    val (sideButtonContainerColor, sideButtonContentColor) =
        when {
            playerBackground == PlayerBackgroundStyle.BLUR ||
                playerBackground == PlayerBackgroundStyle.GRADIENT -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            Color.White.copy(alpha = 0.2f),
                            Color.White,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            else -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }

    val download by LocalDownloadUtil.current
        .getDownload(mediaMetadata?.id ?: "")
        .collectAsStateWithLifecycle(initialValue = null)

    val sleepTimerEnabled =
        remember(
            playerConnection.service.sleepTimer?.triggerTime,
            playerConnection.service.sleepTimer?.pauseWhenSongEnd,
        ) {
            playerConnection.service.sleepTimer?.isActive ?: false
        }

    var sleepTimerTimeLeft by remember {
        mutableLongStateOf(0L)
    }

    LaunchedEffect(sleepTimerEnabled) {
        if (sleepTimerEnabled) {
            while (isActive) {
                sleepTimerTimeLeft =
                    if (playerConnection.service.sleepTimer?.pauseWhenSongEnd == true) {
                        playerConnection.player.duration - playerConnection.player.currentPosition
                    } else {
                        (playerConnection.service.sleepTimer?.triggerTime ?: 0L) - System.currentTimeMillis()
                    }
                delay(1000L)
            }
        }
    }

    val scope = rememberCoroutineScope()
    var showSleepTimerDialog by remember {
        mutableStateOf(false)
    }

    val sleepTimerDefault by rememberPreference(SleepTimerDefaultKey, 30f)
    var sleepTimerValue by remember { mutableFloatStateOf(sleepTimerDefault) }
    val isAtDefault by remember {
        derivedStateOf { sleepTimerValue.roundToInt() == sleepTimerDefault.roundToInt() }
    }
    LaunchedEffect(sleepTimerDefault) { sleepTimerValue = sleepTimerDefault }
    val sleepTimerStopAfterCurrentSong by rememberPreference(SleepTimerStopAfterCurrentSongKey, false)
    val sleepTimerFadeOut by rememberPreference(SleepTimerFadeOutKey, false)


    if (showSleepTimerDialog) {
        AlertDialog(
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { showSleepTimerDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.bedtime),
                    contentDescription = null,
                )
            },
            title = { Text(stringResource(R.string.sleep_timer)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSleepTimerDialog = false
                        playerConnection.service.sleepTimer?.start(
                            minute = sleepTimerValue.roundToInt(),
                            stopAfterCurrentSong = sleepTimerStopAfterCurrentSong,
                            fadeOut = sleepTimerFadeOut,
                        )
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSleepTimerDialog = false },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.minute,
                                sleepTimerValue.roundToInt(),
                                sleepTimerValue.roundToInt(),
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    Slider(
                        value = sleepTimerValue,
                        onValueChange = { sleepTimerValue = it },
                        valueRange = 5f..120f,
                        steps = (120 - 5) / 5 - 1,
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (isAtDefault) {
                            FilledIconButton(
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Text(stringResource(R.string.set_as_default))
                            }
                        } else {
                            OutlinedIconButton(
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            ) {
                                Text(stringResource(R.string.set_as_default))
                            }
                        }

                        OutlinedIconButton(
                            onClick = {
                                showSleepTimerDialog = false
                                playerConnection.service.sleepTimer?.start(minute = -1)
                            },
                        ) {
                            Text(stringResource(R.string.end_of_song))
                        }
                    }
                }
            },
        )
    }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    // Reset transient scrub/seek state when track switches
    LaunchedEffect(mediaMetadata?.id) {
        pendingSeekTargetMs = null
        sliderDragPosition = null
        if (!isCasting) {
            val playerPos = runCatching { playerConnection.player.currentPosition }.getOrDefault(0L).coerceAtLeast(0L)
            position = playerPos
            smoothPositionFloat = playerPos.toFloat()
        }
    }

    // Frame-synced progress while player sheet is visible; lightweight 10Hz poll while collapsed for MiniPlayer
    LaunchedEffect(
        effectiveIsPlaying,
        playbackState,
        isCasting,
        state.isCollapsed,
        state.isDismissed,
        isDraggingSlider,
        mediaMetadata?.id,
    ) {
        if (isDraggingSlider || state.isDismissed) return@LaunchedEffect

        if (!isCasting) {
            if (!isPlaying || playbackState != Player.STATE_READY) {
                // While expanded and paused, watch lightly for external seeks (double-tap / notification)
                if (!state.isCollapsed) {
                    while (isActive) {
                        delay(250)
                        val playerPos = playerConnection.player.currentPosition.coerceAtLeast(0L)
                        val targetHold = pendingSeekTargetMs
                        val inGrace = targetHold != null &&
                            SystemClock.elapsedRealtime() < seekGraceUntilRealtimeMs &&
                            abs(playerPos - targetHold) > 450L
                        if (!inGrace) {
                            if (targetHold != null && abs(playerPos - targetHold) <= 450L) {
                                pendingSeekTargetMs = null
                            }
                            if (abs(playerPos - position) > 250L) {
                                position = playerPos
                                smoothPositionFloat = playerPos.toFloat()
                            }
                        }
                    }
                }
                return@LaunchedEffect
            }

            if (state.isCollapsed) {
                while (isActive) {
                    delay(100)
                    val playerPos = playerConnection.player.currentPosition.coerceAtLeast(0L)
                    position = playerPos
                    smoothPositionFloat = playerPos.toFloat()
                    playerConnection.player.duration.takeIf { it > 0L }?.let { duration = it }
                }
                return@LaunchedEffect
            }

            var lastFrameNanos = 0L
            var lastSyncNanos = 0L
            val initialActual = playerConnection.player.currentPosition.coerceAtLeast(0L).toFloat()
            var smoothPos =
                when {
                    pendingSeekTargetMs != null && SystemClock.elapsedRealtime() < seekGraceUntilRealtimeMs ->
                        smoothPositionFloat
                    abs(initialActual - smoothPositionFloat) <= 250f ->
                        smoothPositionFloat
                    else -> initialActual
                }
            var driftSyncFactor = 1f

            while (isActive) {
                withFrameNanos { frameTimeNanos ->
                    val player = playerConnection.player
                    player.duration.takeIf { it > 0L }?.let { playerDur ->
                        if (duration <= 0L || duration != playerDur) {
                            duration = playerDur
                        }
                    }
                    val maxPosFloat = duration.takeIf { it > 0L }?.toFloat() ?: Float.MAX_VALUE

                    if (lastFrameNanos == 0L) {
                        lastFrameNanos = frameTimeNanos
                        lastSyncNanos = frameTimeNanos
                        smoothPos = smoothPos.coerceIn(0f, maxPosFloat)
                        smoothPositionFloat = smoothPos
                        position = smoothPos.toLong()
                        return@withFrameNanos
                    }

                    val dtNanos = (frameTimeNanos - lastFrameNanos).coerceIn(0L, 100_000_000L)
                    lastFrameNanos = frameTimeNanos

                    val nowRealtime = SystemClock.elapsedRealtime()
                    val actualPos = player.currentPosition.coerceAtLeast(0L).toFloat()
                    val targetHold = pendingSeekTargetMs
                    val inSeekGrace =
                        if (targetHold != null) {
                            val caughtUp = abs(actualPos - targetHold.toFloat()) <= 450f
                            if (caughtUp || nowRealtime >= seekGraceUntilRealtimeMs) {
                                pendingSeekTargetMs = null
                                false
                            } else {
                                true
                            }
                        } else {
                            false
                        }

                    val speed = player.playbackParameters.speed.takeIf { it > 0f } ?: 1f

                    if (player.isPlaying) {
                        val dtMs = dtNanos / 1_000_000f
                        if (inSeekGrace) {
                            smoothPos = (smoothPos + dtMs * speed).coerceIn(0f, maxPosFloat)
                        } else {
                            val diff = actualPos - smoothPos
                            if (abs(diff) > 450f) {
                                smoothPos = actualPos
                                driftSyncFactor = 1f
                                lastSyncNanos = frameTimeNanos
                            } else {
                                if (frameTimeNanos - lastSyncNanos >= 250_000_000L) {
                                    lastSyncNanos = frameTimeNanos
                                    // Scale forward velocity instead of stepping backwards to avoid micro-jitter
                                    driftSyncFactor = (1f + (diff / 600f)).coerceIn(0.75f, 1.25f)
                                }
                                smoothPos = (smoothPos + dtMs * speed * driftSyncFactor).coerceIn(0f, maxPosFloat)
                            }
                        }
                    } else if (!inSeekGrace) {
                        smoothPos = actualPos.coerceIn(0f, maxPosFloat)
                        driftSyncFactor = 1f
                    }

                    smoothPositionFloat = smoothPos
                    position = smoothPos.toLong()
                }
            }
        } else if (castIsPlaying && !state.isCollapsed) {
            var lastFrameNanos = 0L
            var smoothPos = smoothPositionFloat.coerceAtLeast(0f)
            while (isActive) {
                withFrameNanos { frameTimeNanos ->
                    val maxPosFloat = duration.takeIf { it > 0L }?.toFloat() ?: Float.MAX_VALUE
                    if (lastFrameNanos == 0L) {
                        lastFrameNanos = frameTimeNanos
                        smoothPos = smoothPos.coerceIn(0f, maxPosFloat)
                        smoothPositionFloat = smoothPos
                        position = smoothPos.toLong()
                        return@withFrameNanos
                    }
                    val dtNanos = (frameTimeNanos - lastFrameNanos).coerceIn(0L, 100_000_000L)
                    lastFrameNanos = frameTimeNanos

                    val nowRealtime = SystemClock.elapsedRealtime()
                    val targetHold = pendingSeekTargetMs
                    val inSeekGrace = targetHold != null && nowRealtime < seekGraceUntilRealtimeMs
                    if (targetHold != null && !inSeekGrace) {
                        pendingSeekTargetMs = null
                    }

                    val dtMs = dtNanos / 1_000_000f
                    if (inSeekGrace) {
                        smoothPos = (smoothPos + dtMs).coerceIn(0f, maxPosFloat)
                    } else {
                        val targetCast = castPosition.coerceAtLeast(0L).toFloat()
                        val diff = targetCast - smoothPos
                        smoothPos =
                            when {
                                abs(diff) > 2000f -> targetCast
                                diff < -1200f -> smoothPos
                                else -> {
                                    val factor = (1f + (diff / 800f)).coerceIn(0.7f, 1.3f)
                                    (smoothPos + dtMs * factor).coerceIn(0f, maxPosFloat)
                                }
                            }
                    }
                    smoothPositionFloat = smoothPos
                    position = smoothPos.toLong()
                }
            }
        }
    }

    // Also update position when playback state changes (e.g., song change, seek)
    LaunchedEffect(playbackState, mediaMetadata?.id) {
        if (!isCasting) {
            // Prefer the song's known duration (from metadata, available instantly from the restored
            // queue) so the slider range is right even when restored paused / before the stream
            // resolves; fall back to the player's duration once it is known.
            duration = (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                ?: playerConnection.player.duration
            if (!isDraggingSlider) {
                val playerPos = playerConnection.player.currentPosition.coerceAtLeast(0L)
                val targetHold = pendingSeekTargetMs
                val inGrace = targetHold != null &&
                    SystemClock.elapsedRealtime() < seekGraceUntilRealtimeMs &&
                    abs(playerPos - targetHold) > 450L
                if (!inGrace) {
                    if (targetHold != null && abs(playerPos - targetHold) <= 450L) {
                        pendingSeekTargetMs = null
                    }
                    if (!isPlaying || playbackState != Player.STATE_READY || abs(playerPos - position) > 250L) {
                        position = playerPos
                        smoothPositionFloat = playerPos.toFloat()
                    }
                }
            }
        }
    }

    // Auto-switch from repeat one to repeat all when song ends naturally
    var previousMediaId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playbackState, mediaMetadata?.id) {
        val currentId = mediaMetadata?.id

        // Only switch from REPEAT_ONE to REPEAT_ALL when playback naturally ended
        // (i.e., the player transitioned to ENDED state and then moved to next track).
        // Do NOT switch on manual skips.
        if (currentId != null &&
            currentId != previousMediaId &&
            previousMediaId != null &&
            playbackState == Player.STATE_ENDED &&
            repeatMode == Player.REPEAT_MODE_ONE &&
            !isListenTogetherGuest) {
            playerConnection.player.setRepeatMode(Player.REPEAT_MODE_ALL)
        }

        previousMediaId = currentId
    }

    // When casting, use Cast position/duration directly
    // But wait a bit after manual seeks to let Cast catch up
    LaunchedEffect(isCasting, castPosition, castDuration) {
        if (isCasting && !isDraggingSlider) {
            val nowRealtime = SystemClock.elapsedRealtime()
            val targetHold = pendingSeekTargetMs
            val graceExpired = nowRealtime >= seekGraceUntilRealtimeMs
            val castCaughtUp = targetHold != null && abs(castPosition - targetHold) <= 1000L
            if (targetHold == null || graceExpired || castCaughtUp) {
                pendingSeekTargetMs = null
                val timeSinceManualSeek = System.currentTimeMillis() - lastManualSeekTime
                if (timeSinceManualSeek > 1500 || targetHold != null) {
                    if (!castIsPlaying || state.isCollapsed) {
                        position = castPosition
                        smoothPositionFloat = castPosition.toFloat()
                    }
                    if (castDuration > 0) duration = castDuration
                }
            }
        }
    }

    val bottomNavPadding = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    val dismissedBound = if (useNewPlayerDesign) 0.dp else QueuePeekHeight + bottomNavPadding
    val collapsedBound = if (useNewPlayerDesign) 0.dp else dismissedBound + 1.dp

    val queueSheetState =
        rememberBottomSheetState(
            dismissedBound = dismissedBound,
            expandedBound = state.expandedBound,
            collapsedBound = collapsedBound,
            initialAnchor = 1,
        )

    val bottomSheetBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> {
                MaterialTheme.colorScheme.surfaceContainer
            }

            else -> {
                if (useBlackBackground) {
                    Color.Black
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            }
        }

    val backgroundAlpha = state.progress.coerceIn(0f, 1f)

    BottomSheet(
        state = state,
        modifier = modifier,
        background = {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(bottomSheetBackgroundColor),
            ) {
                when (playerBackground) {
                    PlayerBackgroundStyle.BLUR -> {
                        AnimatedContent(
                            targetState = mediaMetadata?.thumbnailUrl,
                            transitionSpec = {
                                fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                            },
                            label = "blurBackground",
                        ) { thumbnailUrl ->
                            if (thumbnailUrl != null) {
                                Box(modifier = Modifier.alpha(backgroundAlpha)) {
                                    AsyncImage(
                                        model =
                                            ImageRequest
                                                .Builder(context)
                                                .data(thumbnailUrl)
                                                .size(100, 100)
                                                .allowHardware(false)
                                                .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .blur(if (useDarkTheme) 150.dp else 100.dp),
                                    )
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.3f)),
                                    )
                                }
                            }
                        }
                    }

                    PlayerBackgroundStyle.GRADIENT -> {
                        AnimatedContent(
                            targetState = gradientColors,
                            transitionSpec = {
                                fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                            },
                            label = "gradientBackground",
                        ) { colors ->
                            if (colors.isNotEmpty()) {
                                val gradientColorStops =
                                    if (colors.size >= 3) {
                                        arrayOf(
                                            0.0f to colors[0],
                                            0.5f to colors[1],
                                            1.0f to colors[2],
                                        )
                                    } else {
                                        arrayOf(
                                            0.0f to colors[0],
                                            0.6f to colors[0].copy(alpha = 0.7f),
                                            1.0f to Color.Black,
                                        )
                                    }
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .alpha(backgroundAlpha)
                                        .background(Brush.verticalGradient(colorStops = gradientColorStops))
                                        .background(Color.Black.copy(alpha = 0.2f)),
                                )
                            }
                        }
                    }

                    else -> {
                        PlayerBackgroundStyle.DEFAULT
                    }
                }
            }
        },
        onDismiss =
            if (!isListenTogetherGuest) {
                {
                    playerConnection.service.clearAutomix()
                    playerConnection.player.stop()
                    playerConnection.player.clearMediaItems()
                }
            } else {
                null
            },
        collapsedContent = {
            MiniPlayer(
                positionState = positionState,
                durationState = durationState,
                onClick = { state.expandSoft() },
            )
        },
    ) {
        val rawLyricsDominant = gradientColors.firstOrNull()
        val targetLyricsBgColor = when {
            playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme ->
                MaterialTheme.colorScheme.background
            playerBackground == PlayerBackgroundStyle.DEFAULT ->
                Color(0xFF222222)
            rawLyricsDominant != null ->
                lerp(Color.Black, rawLyricsDominant, 0.78f)
            else -> Color(0xFF282828)
        }
        val animatedLyricsBgColor by animateColorAsState(
            targetValue = targetLyricsBgColor,
            animationSpec = tween(durationMillis = 450),
            label = "lyricsBackgroundColor",
        )

        val handlePlayPauseClick: () -> Unit = {
            if (isListenTogetherGuest) {
                playerConnection.toggleMute()
            } else if (isCasting) {
                if (castIsPlaying) {
                    castHandler?.pause()
                } else {
                    castHandler?.play()
                }
            } else if (playbackState == STATE_ENDED) {
                playerConnection.player.seekTo(0, 0)
                playerConnection.player.playWhenReady = true
            } else {
                playerConnection.togglePlayPause()
            }
        }

        val progressSliderContent: @Composable () -> Unit = {
            PlayerProgressSlider(
                smoothPositionProvider = { smoothPositionState.floatValue },
                positionMsProvider = { effectivePosition },
                sliderDragProvider = { sliderDragPosition },
                durationMs = duration,
                sliderStyle = sliderStyle,
                squigglySlider = squigglySlider,
                isPlaying = effectiveIsPlaying,
                isListenTogetherGuest = isListenTogetherGuest,
                textButtonColor = textButtonColor,
                textBackgroundColor = TextBackgroundColor,
                playerBackground = playerBackground,
                useDarkTheme = useDarkTheme,
                onValueChange = { newValue ->
                    if (!isListenTogetherGuest) {
                        sliderDragPosition = newValue
                    }
                },
                onValueChangeFinished = {
                    if (!isListenTogetherGuest) {
                        sliderDragPosition?.let { dragged ->
                            val safeDurationMs = duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                            val targetMs = dragged.roundToLong().coerceIn(0L, safeDurationMs)
                            if (isCasting) {
                                castHandler?.seekTo(targetMs)
                                lastManualSeekTime = System.currentTimeMillis()
                                seekGraceUntilRealtimeMs = SystemClock.elapsedRealtime() + 1500L
                            } else {
                                playerConnection.player.seekTo(targetMs)
                                seekGraceUntilRealtimeMs = SystemClock.elapsedRealtime() + 500L
                            }
                            pendingSeekTargetMs = targetMs
                            position = targetMs
                            smoothPositionFloat = dragged.coerceIn(0f, safeDurationMs.toFloat())
                        }
                        sliderDragPosition = null
                    }
                },
            )
        }

        val utilityRowContent: @Composable () -> Unit = {
            val audioManager = remember(context) {
                context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }
            var audioRouteRefreshTick by remember { mutableIntStateOf(0) }
            DisposableEffect(audioManager) {
                if (audioManager == null) {
                    onDispose { }
                } else {
                    val callback = object : AudioDeviceCallback() {
                        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                            audioRouteRefreshTick++
                        }

                        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                            audioRouteRefreshTick++
                        }
                    }
                    audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
                    onDispose {
                        audioManager.unregisterAudioDeviceCallback(callback)
                    }
                }
            }
            val externalOutput = remember(audioManager, audioRouteRefreshTick, showDeviceSheet, mediaMetadata?.id) {
                audioManager.findActiveExternalAudioOutput()
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SpotifyPlayerHorizontalPadding),
            ) {
                // Far left (aligned under Shuffle): connected BT/wired output label or Connect icon
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    when {
                        BuildConfig.CAST_AVAILABLE && enableGoogleCast && isCasting -> {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.size(36.dp),
                            ) {
                                CastButton(
                                    tintColor = SpotifyColors.Green,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        externalOutput != null -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { showDeviceSheet = true }
                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.headphones),
                                    contentDescription = stringResource(R.string.connect),
                                    tint = SpotifyColors.Green,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = externalOutput.name,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = SpotifyColors.Green,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.basicMarquee(),
                                )
                            }
                        }
                        BuildConfig.CAST_AVAILABLE && enableGoogleCast -> {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.size(36.dp),
                            ) {
                                CastButton(
                                    tintColor = TextBackgroundColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        else -> {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { showDeviceSheet = true },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.cast),
                                    contentDescription = stringResource(R.string.google_cast),
                                    tint = TextBackgroundColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }

                // Right: Share + Queue icons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(enabled = mediaMetadata != null) {
                                mediaMetadata?.let { meta ->
                                    val intent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "https://music.youtube.com/watch?v=${meta.id}",
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(intent, null))
                                }
                            },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.share),
                            contentDescription = stringResource(R.string.share),
                            tint = TextBackgroundColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Box(
                        contentAlignment = Alignment.CenterEnd,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { queueSheetState.expandSoft() },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.queue_music),
                            contentDescription = stringResource(R.string.queue),
                            tint = TextBackgroundColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        val controlsContent: @Composable ColumnScope.(MediaMetadata) -> Unit = { mediaMetadata ->
            val playPauseRoundness by animateDpAsState(
                targetValue = if (isPlaying) 24.dp else 36.dp,
                animationSpec = tween(durationMillis = 90, easing = LinearEasing),
                label = "playPauseRoundness",
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SpotifyPlayerHorizontalPadding),
            ) {
                AnimatedContent(
                    targetState = showInlineLyrics,
                    label = "ThumbnailAnimation",
                ) { showLyrics ->
                    if (showLyrics) {
                        Row {
                            if (hidePlayerThumbnail) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(ThumbnailCornerRadius))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.small_icon),
                                        contentDescription = null,
                                        modifier =
                                            Modifier
                                                .size(32.dp),
                                        tint = textButtonColor.copy(alpha = 0.7f),
                                    )
                                }
                            } else {
                                AsyncImage(
                                    model = mediaMetadata.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                                    modifier =
                                        Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                    } else {
                        Spacer(modifier = Modifier.width(0.dp))
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    AnimatedContent(
                        targetState = mediaMetadata.title,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "",
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = TextBackgroundColor,
                            modifier =
                                Modifier
                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                    .combinedClickable(
                                        enabled = true,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() },
                                        onClick = {
                                            if (mediaMetadata.album != null) {
                                                state.collapseSoft()
                                                navController.navigate("album/${mediaMetadata.album.id}")
                                            }
                                        },
                                        onLongClick = {
                                            val clip = ClipData.newPlainText(copiedTitleStr, title)
                                            clipboardManager.setPrimaryClip(clip)
                                            Toast
                                                .makeText(context, copiedTitleStr, Toast.LENGTH_SHORT)
                                                .show()
                                        },
                                    ),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (mediaMetadata.explicit) MIcon.Explicit()

                        val validArtists = mediaMetadata.artists.filter { it.name.isNotBlank() }
                        if (validArtists.isNotEmpty()) {
                            var resolvingArtist by remember { mutableStateOf(false) }
                            val onArtistClick: (MediaMetadata.Artist) -> Unit = { artist ->
                                val directId = artist.id?.takeIf { it.isNotBlank() }
                                if (directId != null && (directId.startsWith("UC") || directId.startsWith("FEmusic_library_privately_owned_artist"))) {
                                    state.collapseSoft()
                                    navController.navigate("artist/$directId")
                                } else if (!resolvingArtist) {
                                    resolvingArtist = true
                                    scope.launch {
                                        try {
                                            val artistName = artist.name.trim()
                                            val dbArtist = withContext(Dispatchers.IO) {
                                                database.artistByName(artistName)
                                            }
                                            val cachedYtId = dbArtist?.id?.takeIf {
                                                it.startsWith("UC") || it.startsWith("FEmusic_library_privately_owned_artist")
                                            }
                                            val resolvedId =
                                                cachedYtId
                                                    ?: withContext(Dispatchers.IO) {
                                                        val items =
                                                            YouTube
                                                                .search(
                                                                    artistName,
                                                                    YouTube.SearchFilter.FILTER_ARTIST,
                                                                ).getOrNull()
                                                                ?.items
                                                                .orEmpty()
                                                                .filterIsInstance<ArtistItem>()
                                                        items
                                                            .firstOrNull {
                                                                it.title.equals(artistName, ignoreCase = true)
                                                            }?.id
                                                            ?: items.firstOrNull()?.id
                                                    }
                                                    ?: dbArtist?.id?.takeIf { it.isNotBlank() }
                                                    ?: directId
                                            state.collapseSoft()
                                            if (!resolvedId.isNullOrBlank()) {
                                                navController.navigate("artist/$resolvedId")
                                            } else {
                                                navController.navigate(SearchRoutes.resultRoute(artistName))
                                            }
                                        } finally {
                                            resolvingArtist = false
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(end = 12.dp)
                                        .horizontalScroll(rememberScrollState()),
                            ) {
                                validArtists.forEachIndexed { index, artist ->
                                    Text(
                                        text = artist.name,
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                color = TextBackgroundColor,
                                                fontSize = 16.sp,
                                            ),
                                        maxLines = 1,
                                        modifier =
                                            Modifier.combinedClickable(
                                                enabled = true,
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() },
                                                onClick = { onArtistClick(artist) },
                                                onLongClick = {
                                                    val allArtists = validArtists.joinToString(", ") { it.name }
                                                    val clip = ClipData.newPlainText(copiedArtistStr, allArtists)
                                                    clipboardManager.setPrimaryClip(clip)
                                                    Toast
                                                        .makeText(
                                                            context,
                                                            copiedArtistStr,
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                },
                                            ),
                                    )
                                    if (index != validArtists.lastIndex) {
                                        Text(
                                            text = ", ",
                                            style =
                                                MaterialTheme.typography.titleMedium.copy(
                                                    color = TextBackgroundColor,
                                                    fontSize = 16.sp,
                                                ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showInlineLyrics) {
                        IconButton(
                            onClick = { isFullScreen = !isFullScreen },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.fullscreen),
                                contentDescription = null,
                                tint = TextBackgroundColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                menuState.show {
                                    com.metrolist.music.ui.menu.LyricsMenu(
                                        lyricsProvider = { currentLyrics },
                                        songProvider = { currentSong?.song },
                                        mediaMetadataProvider = { mediaMetadata },
                                        onDismiss = menuState::dismiss,
                                        onShowOffsetDialog = {
                                            bottomSheetPageState.show {
                                                ShowOffsetDialog(
                                                    songProvider = { currentSong?.song },
                                                )
                                            }
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.more_horiz),
                                contentDescription = null,
                                tint = TextBackgroundColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    val isEpisode = currentSong?.song?.isEpisode == true
                    val isFavorite = if (isEpisode) currentSong?.song?.inLibrary != null else currentSong?.song?.liked == true
                    IconButton(
                        onClick = playerConnection::toggleLike,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFavorite) R.drawable.favorite else R.drawable.add_circle,
                            ),
                            contentDescription = null,
                            tint = if (isFavorite) SpotifyColors.Green else TextBackgroundColor,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            progressSliderContent()

            Spacer(Modifier.height(16.dp))

            AnimatedVisibility(
                visible = !isFullScreen,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                Column {
                    if (useNewPlayerDesign) {
                        val playContainerColor =
                            if (playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme) {
                                Color.Black
                            } else {
                                Color.White
                            }
                        val playIconColor =
                            if (playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme) {
                                Color.White
                            } else {
                                Color.Black
                            }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SpotifyPlayerHorizontalPadding),
                        ) {
                            // 1. Shuffle aligned flush with left margin + Spotify Green active dot
                            Column(
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isListenTogetherGuest) {
                                            playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                                        },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.shuffle),
                                        contentDescription = stringResource(R.string.shuffle),
                                        tint =
                                            when {
                                                isListenTogetherGuest -> TextBackgroundColor.copy(alpha = 0.4f)
                                                shuffleModeEnabled -> SpotifyColors.Green
                                                else -> TextBackgroundColor
                                            },
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier.width(22.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (shuffleModeEnabled && !isListenTogetherGuest) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(SpotifyColors.Green),
                                        )
                                    } else {
                                        Spacer(Modifier.height(4.dp))
                                    }
                                }
                            }

                            // 2. Skip Previous
                            IconButton(
                                onClick = playerConnection::seekToPrevious,
                                enabled = canSkipPrevious && !isListenTogetherGuest,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_previous),
                                    contentDescription = null,
                                    tint =
                                        if (canSkipPrevious && !isListenTogetherGuest) {
                                            TextBackgroundColor
                                        } else {
                                            TextBackgroundColor.copy(alpha = 0.4f)
                                        },
                                    modifier = Modifier.size(36.dp),
                                )
                            }

                            // 3. Pure White Circular Play / Pause with filled play triangle
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(playContainerColor)
                                        .clickable(onClick = handlePlayPauseClick)
                                        .focusRequester(focusRequester),
                            ) {
                                Icon(
                                    painter =
                                        painterResource(
                                            when {
                                                isListenTogetherGuest -> if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                                playbackState == STATE_ENDED -> R.drawable.replay
                                                effectiveIsPlaying -> R.drawable.pause
                                                else -> R.drawable.ic_widget_play
                                            },
                                        ),
                                    contentDescription =
                                        if (isListenTogetherGuest) {
                                            if (isMuted) stringResource(R.string.unmute) else stringResource(R.string.mute)
                                        } else {
                                            if (effectiveIsPlaying) stringResource(R.string.pause) else stringResource(R.string.play)
                                        },
                                    tint = playIconColor,
                                    modifier = Modifier.size(32.dp),
                                )
                            }

                            // 4. Skip Next
                            IconButton(
                                onClick = playerConnection::seekToNext,
                                enabled = canSkipNext && !isListenTogetherGuest,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_next),
                                    contentDescription = null,
                                    tint =
                                        if (canSkipNext && !isListenTogetherGuest) {
                                            TextBackgroundColor
                                        } else {
                                            TextBackgroundColor.copy(alpha = 0.4f)
                                        },
                                    modifier = Modifier.size(36.dp),
                                )
                            }

                            // 5. Repeat aligned flush with right margin + Spotify Green active dot
                            Column(
                                horizontalAlignment = Alignment.End,
                            ) {
                                Box(
                                    contentAlignment = Alignment.CenterEnd,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isListenTogetherGuest) {
                                            playerConnection.player.toggleRepeatMode()
                                        },
                                ) {
                                    Icon(
                                        painter =
                                            painterResource(
                                                if (repeatMode == Player.REPEAT_MODE_ONE) {
                                                    R.drawable.repeat_one
                                                } else {
                                                    R.drawable.repeat
                                                },
                                            ),
                                        contentDescription = null,
                                        tint =
                                            when {
                                                isListenTogetherGuest -> TextBackgroundColor.copy(alpha = 0.4f)
                                                repeatMode != Player.REPEAT_MODE_OFF -> SpotifyColors.Green
                                                else -> TextBackgroundColor
                                            },
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier.width(22.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (repeatMode != Player.REPEAT_MODE_OFF && !isListenTogetherGuest) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(SpotifyColors.Green),
                                        )
                                    } else {
                                        Spacer(Modifier.height(4.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PlayerHorizontalPadding),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                ResizableIconButton(
                                    icon =
                                        when (repeatMode) {
                                            Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL -> R.drawable.repeat
                                            Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                                            else -> throw IllegalStateException()
                                        },
                                    color = TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .padding(4.dp)
                                            .align(Alignment.Center)
                                            .alpha(
                                                if (isListenTogetherGuest || repeatMode == Player.REPEAT_MODE_OFF) 0.5f else 1f,
                                            ),
                                    enabled = !isListenTogetherGuest,
                                    onClick = {
                                        playerConnection.player.toggleRepeatMode()
                                    },
                                )
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                ResizableIconButton(
                                    icon = R.drawable.skip_previous,
                                    enabled = canSkipPrevious && !isListenTogetherGuest,
                                    color = TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .align(Alignment.Center)
                                            .alpha(if (isListenTogetherGuest) 0.5f else 1f),
                                    onClick = playerConnection::seekToPrevious,
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Box(
                                modifier =
                                    Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(playPauseRoundness))
                                        .background(textButtonColor)
                                        .clickable {
                                            if (isListenTogetherGuest) {
                                                playerConnection.toggleMute()
                                                return@clickable
                                            }
                                            if (isCasting) {
                                                if (castIsPlaying) {
                                                    castHandler?.pause()
                                                } else {
                                                    castHandler?.play()
                                                }
                                            } else if (playbackState == STATE_ENDED) {
                                                playerConnection.player.seekTo(0, 0)
                                                playerConnection.player.playWhenReady = true
                                            } else {
                                                playerConnection.player.togglePlayPause()
                                            }
                                        }
                                        .focusRequester(focusRequester),
                            ) {
                                Image(
                                    painter =
                                        painterResource(
                                            if (isListenTogetherGuest) {
                                                if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                            } else if (playbackState ==
                                                STATE_ENDED
                                            ) {
                                                R.drawable.replay
                                            } else if (effectiveIsPlaying) {
                                                R.drawable.pause
                                            } else {
                                                R.drawable.ic_widget_play
                                            },
                                        ),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(iconButtonColor),
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(36.dp),
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Box(modifier = Modifier.weight(1f)) {
                                ResizableIconButton(
                                    icon = R.drawable.skip_next,
                                    enabled = canSkipNext && !isListenTogetherGuest,
                                    color = TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .align(Alignment.Center)
                                            .alpha(if (isListenTogetherGuest) 0.5f else 1f),
                                    onClick = playerConnection::seekToNext,
                                )
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                // For episodes, show saved state (inLibrary); for songs, show liked state
                                val isEpisode = currentSong?.song?.isEpisode == true
                                val isFavorite = if (isEpisode) currentSong?.song?.inLibrary != null else currentSong?.song?.liked == true
                                ResizableIconButton(
                                    icon = if (isFavorite) R.drawable.favorite else R.drawable.favorite_border,
                                    color = if (isFavorite) MaterialTheme.colorScheme.error else TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .padding(4.dp)
                                            .align(Alignment.Center),
                                    onClick = playerConnection::toggleLike,
                                )
                            }
                        }
                    }
                }
            }
        }

        when (LocalConfiguration.current.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> {
                // Calculate vertical padding like OuterTune
                val density = LocalDensity.current
                val verticalPadding =
                    max(
                        WindowInsets.systemBars.getTop(density),
                        WindowInsets.systemBars.getBottom(density),
                    )
                val verticalPaddingDp = with(density) { verticalPadding.toDp() }
                val verticalWindowInsets = WindowInsets(left = 0.dp, top = verticalPaddingDp, right = 0.dp, bottom = verticalPaddingDp)

                Row(
                    modifier =
                        Modifier
                            .windowInsetsPadding(
                                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).add(verticalWindowInsets),
                            ).padding(bottom = 24.dp)
                            .fillMaxSize(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .weight(1f)
                                .nestedScroll(state.preUpPostDownNestedScrollConnection),
                    ) {
                        // Remember lambdas to prevent unnecessary recomposition
                        val currentSliderPosition by rememberUpdatedState(sliderPosition)
                        val sliderPositionProvider = remember { { currentSliderPosition } }
                        val isExpandedProvider = remember(state) { { state.isExpanded } }
                        AnimatedContent(
                            targetState = showInlineLyrics,
                            label = "Lyrics",
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                        ) { showLyrics ->
                            if (showLyrics) {
                                InlineLyricsView(
                                    mediaMetadata = mediaMetadata,
                                    showLyrics = showLyrics,
                                    positionProvider = { effectivePosition },
                                    backgroundColor = animatedLyricsBgColor,
                                )
                            } else {
                                Thumbnail(
                                    sliderPositionProvider = sliderPositionProvider,
                                    modifier = Modifier.animateContentSize(),
                                    isPlayerExpanded = isExpandedProvider,
                                    isLandscape = true,
                                    isListenTogetherGuest = isListenTogetherGuest,
                                    onCollapse = state::collapseSoft,
                                    onMoreClick = {
                                        mediaMetadata?.let { meta ->
                                            menuState.show {
                                                PlayerMenu(
                                                    mediaMetadata = meta,
                                                    playerBottomSheetState = state,
                                                    onShowDetailsDialog = {
                                                        bottomSheetPageState.show {
                                                            ShowMediaInfo(meta.id)
                                                        }
                                                    },
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        }
                                    },
                                    onPlayingFromClick = onPlayingFromClick,
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier =
                            Modifier
                                .weight(if (showInlineLyrics) 0.65f else 1f, false)
                                .animateContentSize()
                                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
                    ) {
                        Spacer(Modifier.weight(1f))

                        mediaMetadata?.let {
                            controlsContent(it)
                            if (useNewPlayerDesign) {
                                Spacer(Modifier.height(14.dp))
                                utilityRowContent()
                            }
                        }

                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            else -> {
                val bottomPadding by animateDpAsState(
                    targetValue = if (isFullScreen || showInlineLyrics || useNewPlayerDesign) 0.dp else queueSheetState.collapsedBound,
                    label = "bottomPadding",
                )
                val portraitScrollState = rememberScrollState()
                LaunchedEffect(state.isExpanded, showInlineLyrics) {
                    if (!state.isExpanded || showInlineLyrics) {
                        portraitScrollState.scrollTo(0)
                    }
                }
                BoxWithConstraints(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                            .padding(bottom = bottomPadding),
                ) {
                    val peekReserve = if (useNewPlayerDesign) 56.dp + bottomNavPadding else 16.dp
                    val heroViewportHeight = (maxHeight - peekReserve).coerceAtLeast(460.dp)
                    val currentSliderPosition by rememberUpdatedState(sliderPosition)
                    val sliderPositionProvider = remember { { currentSliderPosition } }
                    val isExpandedProvider = remember(state) { { state.isExpanded } }

                    if (showInlineLyrics) {
                        val lyricsPlayContainerColor =
                            if (playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme) {
                                Color.Black
                            } else {
                                Color.White
                            }
                        val lyricsPlayIconColor =
                            if (playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme) {
                                Color.White
                            } else {
                                Color.Black
                            }
                        val lyricsHeaderContentColor =
                            if (playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme) {
                                Color(0xFF121212)
                            } else {
                                Color.White
                            }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(animatedLyricsBgColor)
                                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom)),
                        ) {
                            // Spotify Full Lyrics top header: [v] collapse left, centered Track Title + Artist, [⋮] LyricsMenu right
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                IconButton(
                                    onClick = { showInlineLyrics = false },
                                    modifier = Modifier.align(Alignment.CenterStart),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.expand_more),
                                        contentDescription = stringResource(R.string.close),
                                        tint = lyricsHeaderContentColor,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 52.dp),
                                ) {
                                    Text(
                                        text = mediaMetadata?.title.orEmpty(),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = lyricsHeaderContentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.basicMarquee(),
                                    )
                                    val artistText = mediaMetadata?.artists?.joinToString { it.name }.orEmpty()
                                    if (artistText.isNotBlank()) {
                                        Text(
                                            text = artistText,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Normal,
                                            ),
                                            color = lyricsHeaderContentColor.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val meta = mediaMetadata ?: return@IconButton
                                        menuState.show {
                                            com.metrolist.music.ui.menu.LyricsMenu(
                                                lyricsProvider = { currentLyrics },
                                                songProvider = { currentSong?.song },
                                                mediaMetadataProvider = { meta },
                                                onDismiss = menuState::dismiss,
                                                onShowOffsetDialog = {
                                                    bottomSheetPageState.show {
                                                        ShowOffsetDialog(
                                                            songProvider = { currentSong?.song },
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_vert),
                                        contentDescription = null,
                                        tint = lyricsHeaderContentColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                InlineLyricsView(
                                    mediaMetadata = mediaMetadata,
                                    showLyrics = true,
                                    positionProvider = { effectivePosition },
                                    backgroundColor = animatedLyricsBgColor,
                                )
                            }

                            progressSliderContent()

                            Spacer(Modifier.height(10.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(lyricsPlayContainerColor)
                                    .clickable(onClick = handlePlayPauseClick)
                                    .focusRequester(focusRequester),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        when {
                                            isListenTogetherGuest -> if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                            playbackState == STATE_ENDED -> R.drawable.replay
                                            effectiveIsPlaying -> R.drawable.pause
                                            else -> R.drawable.ic_widget_play
                                        },
                                    ),
                                    contentDescription =
                                        if (isListenTogetherGuest) {
                                            if (isMuted) stringResource(R.string.unmute) else stringResource(R.string.mute)
                                        } else {
                                            if (effectiveIsPlaying) stringResource(R.string.pause) else stringResource(R.string.play)
                                        },
                                    tint = lyricsPlayIconColor,
                                    modifier = Modifier.size(32.dp),
                                )
                            }

                            Spacer(Modifier.height(18.dp))
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .nestedScroll(state.preUpPostDownNestedScrollConnection)
                                    .verticalScroll(portraitScrollState),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth().height(heroViewportHeight),
                            ) {
                                BoxWithConstraints(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                ) {
                                    val minMiddleSlotHeight = (maxHeight * 0.12f).coerceIn(32.dp, 44.dp)
                                    val maxThumbnailAreaHeight = (maxHeight - minMiddleSlotHeight).coerceAtLeast(160.dp)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        Thumbnail(
                                            sliderPositionProvider = sliderPositionProvider,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = maxThumbnailAreaHeight),
                                            isPlayerExpanded = isExpandedProvider,
                                            isListenTogetherGuest = isListenTogetherGuest,
                                            onCollapse = state::collapseSoft,
                                            onMoreClick = {
                                                mediaMetadata?.let { meta ->
                                                    menuState.show {
                                                        PlayerMenu(
                                                            mediaMetadata = meta,
                                                            playerBottomSheetState = state,
                                                            onShowDetailsDialog = {
                                                                bottomSheetPageState.show {
                                                                    ShowMediaInfo(meta.id)
                                                                }
                                                            },
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                }
                                            },
                                            onPlayingFromClick = onPlayingFromClick,
                                        )

                                        // Vertically center 1-line lyrics midway between cover art bottom and song title top
                                        Box(
                                            contentAlignment = Alignment.CenterStart,
                                            modifier =
                                                Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                                    .padding(horizontal = SpotifyPlayerHorizontalPadding),
                                        ) {
                                            if (!currentOneLineLyric.isNullOrBlank()) {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .clipToBounds()
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = null,
                                                                onClick = { showInlineLyrics = true },
                                                            )
                                                            .padding(vertical = 4.dp),
                                                ) {
                                                    AnimatedContent(
                                                        targetState = currentOneLineLyric,
                                                        contentAlignment = Alignment.CenterStart,
                                                        label = "OneLineLyric",
                                                        transitionSpec = {
                                                            (slideInVertically(animationSpec = tween(320, easing = FastOutSlowInEasing)) { it / 2 } +
                                                                fadeIn(animationSpec = tween(320))) togetherWith
                                                                (slideOutVertically(animationSpec = tween(260, easing = FastOutSlowInEasing)) { -it / 2 } +
                                                                    fadeOut(animationSpec = tween(260)))
                                                        },
                                                    ) { lineText ->
                                                        Text(
                                                            text = lineText,
                                                            style =
                                                                MaterialTheme.typography.bodyMedium.copy(
                                                                    fontSize = 14.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                ),
                                                            color = TextBackgroundColor.copy(alpha = 0.9f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.fillMaxWidth(),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                mediaMetadata?.let {
                                    controlsContent(it)
                                }

                                if (useNewPlayerDesign) {
                                    Spacer(Modifier.height(18.dp))
                                    utilityRowContent()
                                }

                                Spacer(Modifier.height(14.dp))
                            }

                            LyricsPreviewCard(
                                gradientColors = gradientColors,
                                playerBackground = playerBackground,
                                currentLyrics = currentLyrics,
                                isSyncedLyrics = isSyncedLyrics,
                                parsedLyricsLines = plainLyricsLines,
                                currentLyricIndex = currentLyricIndex,
                                onShowLyricsClick = { showInlineLyrics = true },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = SpotifyPlayerHorizontalPadding)
                                        .padding(top = 4.dp, bottom = 28.dp + bottomNavPadding),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isFullScreen && !showInlineLyrics,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            Queue(
                state = queueSheetState,
                playerBottomSheetState = state,
                background =
                    if (useBlackBackground) {
                        Color.Black
                    } else {
                        SpotifyColors.Background
                    },
                onBackgroundColor = onBackgroundColor,
                TextBackgroundColor = TextBackgroundColor,
                textButtonColor = textButtonColor,
                iconButtonColor = iconButtonColor,
                pureBlack = pureBlack,
                showInlineLyrics = showInlineLyrics,
                playerBackground = playerBackground,
                onToggleLyrics = {
                    showInlineLyrics = !showInlineLyrics
                },
            )
        }

        if (showDeviceSheet) {
            AudioOutputDeviceSheet(
                hideListenTogether = hideListenTogether,
                onDismiss = { showDeviceSheet = false },
                onOpenListenTogether = {
                    showDeviceSheet = false
                    showListenTogetherDialog = true
                },
            )
        }

        com.metrolist.music.ui.menu.ListenTogetherDialog(
            visible = showListenTogetherDialog,
            mediaMetadata = mediaMetadata,
            onDismiss = { showListenTogetherDialog = false },
        )
    }
}

@Composable
private fun LyricsPreviewCard(
    gradientColors: List<Color>,
    playerBackground: PlayerBackgroundStyle,
    currentLyrics: LyricsEntity?,
    isSyncedLyrics: Boolean,
    parsedLyricsLines: List<String>,
    currentLyricIndex: Int,
    onShowLyricsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetBackgroundColor =
        remember(gradientColors, playerBackground) {
            val dominant = gradientColors.firstOrNull()
            when {
                (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.BLUR) && dominant != null ->
                    lerp(SpotifyColors.SurfaceHigh, dominant, 0.72f)
                else -> SpotifyColors.SurfaceHigh
            }
        }
    val cardBackgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(durationMillis = 450),
        label = "lyricsPreviewCardBg",
    )
    val cardContentColor = Color.White
    val inactiveTextColor = remember(cardBackgroundColor) {
        lerp(Color.White, cardBackgroundColor, 0.45f)
    }
    val activeIdx = currentLyricIndex.coerceAtLeast(0)
    val previewListState = rememberLazyListState()

    LaunchedEffect(activeIdx, isSyncedLyrics, parsedLyricsLines.size) {
        if (isSyncedLyrics && parsedLyricsLines.isNotEmpty()) {
            val targetScrollIndex = (activeIdx - 1).coerceIn(0, (parsedLyricsLines.size - 1).coerceAtLeast(0))
            previewListState.animateScrollToItem(index = targetScrollIndex)
        }
    }

    Surface(
        onClick = onShowLyricsClick,
        shape = RoundedCornerShape(16.dp),
        color = cardBackgroundColor,
        contentColor = cardContentColor,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.lyrics_preview),
                style =
                    MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                color = cardContentColor,
            )

            Spacer(Modifier.height(14.dp))

            when {
                currentLyrics == null -> {
                    Text(
                        text = stringResource(R.string.loading_lyrics),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = inactiveTextColor,
                    )
                }

                parsedLyricsLines.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.no_lyrics_found),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = inactiveTextColor,
                    )
                }

                else -> {
                    LazyColumn(
                        state = previewListState,
                        userScrollEnabled = false,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 176.dp),
                    ) {
                        itemsIndexed(
                            items = parsedLyricsLines,
                            key = { idx, line -> "${idx}_${line.hashCode()}" },
                        ) { lineIndex, lineText ->
                            val isCurrent = !isSyncedLyrics || lineIndex == activeIdx
                            val animatedLineColor by animateColorAsState(
                                targetValue = if (isCurrent) Color.White else inactiveTextColor,
                                animationSpec = tween(durationMillis = 300),
                                label = "previewLineColor",
                            )
                            val animatedFontSize by animateFloatAsState(
                                targetValue = if (isCurrent) 20.5f else 17.5f,
                                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                                label = "previewLineSize",
                            )
                            Text(
                                text = lineText,
                                style =
                                    MaterialTheme.typography.titleLarge.copy(
                                        fontSize = animatedFontSize.sp,
                                        lineHeight = (animatedFontSize * 1.28f).sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                color = animatedLineColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Surface(
                onClick = onShowLyricsClick,
                shape = CircleShape,
                color = Color.White,
                contentColor = Color.Black,
            ) {
                Text(
                    text = stringResource(R.string.show_lyrics),
                    style =
                        MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InlineLyricsView(
    mediaMetadata: MediaMetadata?,
    showLyrics: Boolean,
    positionProvider: () -> Long,
    backgroundColor: Color = SpotifyColors.SurfaceHigh,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle(initialValue = -1)
    val lyrics = remember(currentLyrics) { currentLyrics?.lyrics?.trim() }
    val context = LocalContext.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()

    var appInForeground by remember {
        mutableStateOf(
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
        )
    }
    DisposableEffect(Unit) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer =
            LifecycleEventObserver { _, _ ->
                appInForeground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val nextMetadata =
        remember(queueWindows, currentWindowIndex) {
            if (currentWindowIndex >= 0 && currentWindowIndex + 1 < queueWindows.size) {
                queueWindows[currentWindowIndex + 1].mediaItem.metadata
            } else {
                null
            }
        }

    LaunchedEffect(mediaMetadata?.id, currentLyrics) {
        if (mediaMetadata != null && currentLyrics == null) {
            delay(500)
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val entryPoint =
                        EntryPointAccessors.fromApplication(
                            context.applicationContext,
                            com.metrolist.music.di.LyricsHelperEntryPoint::class.java,
                        )
                    val lyricsHelper = entryPoint.lyricsHelper()
                    val fetchedLyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
                    database.query {
                        upsert(LyricsEntity(mediaMetadata.id, fetchedLyricsWithProvider.lyrics, fetchedLyricsWithProvider.provider))
                    }
                } catch (e: Exception) {
                    // Handle error
                }
            }
        }
    }

    // Prefetch lyrics for the next queue item only while the lyrics pane is visible, the app is in the
    // foreground, and the current track's lyrics row has finished loading (avoids competing with the
    // active fetch).
    LaunchedEffect(
        nextMetadata?.id,
        showLyrics,
        appInForeground,
        mediaMetadata?.id,
        currentLyrics,
    ) {
        if (!showLyrics || !appInForeground || nextMetadata == null) return@LaunchedEffect
        val loadedForCurrent =
            currentLyrics?.let { lyrics ->
                mediaMetadata == null || lyrics.id == mediaMetadata.id
            } == true
        if (mediaMetadata != null && !loadedForCurrent) return@LaunchedEffect
        val nextId = nextMetadata.id
        delay(400)
        if (!showLyrics || !appInForeground || !isActive) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val existing = database.lyrics(nextId).first()
                if (existing != null) return@withContext
                val entryPoint =
                    EntryPointAccessors.fromApplication(
                        context.applicationContext,
                        com.metrolist.music.di.LyricsHelperEntryPoint::class.java,
                    )
                val lyricsHelper = entryPoint.lyricsHelper()
                val fetched = lyricsHelper.getLyrics(nextMetadata)
                database.query {
                    upsert(LyricsEntity(nextId, fetched.lyrics, fetched.provider))
                }
            } catch (_: Exception) {
            }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            lyrics == null -> {
                CircularProgressIndicator(color = SpotifyColors.Green)
            }

            lyrics == LyricsEntity.LYRICS_NOT_FOUND -> {
                Text(
                    text = stringResource(R.string.lyrics_not_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }

            else -> {
                val lyricsContent: @Composable () -> Unit = {
                    Lyrics(
                        sliderPositionProvider = positionProvider,
                        modifier = Modifier,
                        showLyrics = showLyrics,
                        backgroundColor = backgroundColor,
                    )
                }
                ProvideTextStyle(
                    value =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            textAlign = TextAlign.Start,
                        ),
                ) {
                    lyricsContent()
                }
            }
        }
    }
}

@Composable
private fun PlayerMoreMenuButton(
    mediaMetadata: MediaMetadata,
    state: BottomSheetState,
    textButtonColor: Color,
    iconButtonColor: Color,
) {
    val navController = LocalNavController.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(textButtonColor)
                .clickable {
                    menuState.show {
                        PlayerMenu(
                            mediaMetadata = mediaMetadata,
                            playerBottomSheetState = state,
                            onShowDetailsDialog = {
                                mediaMetadata.id.let {
                                    bottomSheetPageState.show {
                                        ShowMediaInfo(it)
                                    }
                                }
                            },
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
    ) {
        Image(
            painter = painterResource(R.drawable.more_horiz),
            contentDescription = null,
            colorFilter = ColorFilter.tint(iconButtonColor),
        )
    }
}

private data class ExternalAudioOutput(
    val device: AudioDeviceInfo,
    val name: String,
    val isBluetooth: Boolean,
)

private fun AudioDeviceInfo.isExternalPlaybackRoute(): Boolean =
    type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
        type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
        type == AudioDeviceInfo.TYPE_USB_HEADSET ||
        type == AudioDeviceInfo.TYPE_USB_DEVICE ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                type == AudioDeviceInfo.TYPE_BLE_SPEAKER))

private fun AudioDeviceInfo.isBluetoothPlaybackRoute(): Boolean =
    type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                type == AudioDeviceInfo.TYPE_BLE_SPEAKER))

private fun AudioManager?.listSupportedAudioOutputs(): List<AudioDeviceInfo> =
    this?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        ?.filter { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || it.isExternalPlaybackRoute() }
        .orEmpty()
        .distinctBy { it.type to (it.productName?.toString() ?: "") }

private fun AudioManager?.findActiveExternalAudioOutput(): ExternalAudioOutput? {
    val externalDevices = listSupportedAudioOutputs().filter { it.isExternalPlaybackRoute() }
    val preferred = externalDevices.minByOrNull { device ->
        when {
            device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> 0
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET || device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER) -> 1
            device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> 2
            device.type == AudioDeviceInfo.TYPE_USB_HEADSET || device.type == AudioDeviceInfo.TYPE_USB_DEVICE -> 3
            else -> 4
        }
    } ?: return null
    val rawName = preferred.productName?.toString()?.trim().orEmpty()
    val fallback = if (preferred.isBluetoothPlaybackRoute()) "Bluetooth" else "Headphones"
    return ExternalAudioOutput(
        device = preferred,
        name = rawName.ifBlank { fallback },
        isBluetooth = preferred.isBluetoothPlaybackRoute(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioOutputDeviceSheet(
    hideListenTogether: Boolean,
    onDismiss: () -> Unit,
    onOpenListenTogether: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val outputDevices = remember(audioManager) { audioManager.listSupportedAudioOutputs() }
    val activeExternal = remember(audioManager) { audioManager.findActiveExternalAudioOutput() }
    val activeExternalDevice = activeExternal?.device
    val activeDeviceName = activeExternal?.name ?: Build.MODEL

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotifyColors.SurfaceCard,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.cast),
                    contentDescription = null,
                    tint = SpotifyColors.Green,
                    modifier = Modifier.size(26.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.connect),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = activeDeviceName,
                        style = MaterialTheme.typography.bodySmall,
                        color = SpotifyColors.Green,
                    )
                }
            }

            HorizontalDivider(color = SpotifyColors.Divider)

            outputDevices.forEach { device ->
                val isBluetooth =
                    device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
                val isActive = if (activeExternalDevice != null) {
                    device.id == activeExternalDevice.id
                } else {
                    device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
                val label = device.productName?.toString()?.takeIf { it.isNotBlank() } ?: Build.MODEL

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) SpotifyColors.SurfaceElevated else Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            painter = painterResource(if (isBluetooth) R.drawable.bluetooth else R.drawable.volume_up),
                            contentDescription = null,
                            tint = if (isActive) SpotifyColors.Green else SpotifyColors.TextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isActive) SpotifyColors.Green else Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        if (isActive) {
                            Icon(
                                painter = painterResource(R.drawable.check),
                                contentDescription = null,
                                tint = SpotifyColors.Green,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = {
                    onDismiss()
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    }.onFailure {
                        runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                color = SpotifyColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.bluetooth),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_and_audio),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painter = painterResource(R.drawable.settings),
                        contentDescription = null,
                        tint = SpotifyColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (!hideListenTogether) {
                Surface(
                    onClick = onOpenListenTogether,
                    shape = RoundedCornerShape(12.dp),
                    color = SpotifyColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.group),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.listen_together),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                            )
                            Text(
                                text = stringResource(R.string.listen_together_description),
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
}

@Composable
private fun PlayerProgressSlider(
    smoothPositionProvider: () -> Float,
    positionMsProvider: () -> Long,
    sliderDragProvider: () -> Float?,
    durationMs: Long,
    sliderStyle: SliderStyle,
    squigglySlider: Boolean,
    isPlaying: Boolean,
    isListenTogetherGuest: Boolean,
    textButtonColor: Color,
    textBackgroundColor: Color,
    playerBackground: PlayerBackgroundStyle,
    useDarkTheme: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val sliderColors =
        PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme)
    val safeDurationFloat = if (durationMs > 0L && durationMs != C.TIME_UNSET) durationMs.toFloat() else 0f
    val latestSmoothProvider by rememberUpdatedState(smoothPositionProvider)
    val latestPositionMsProvider by rememberUpdatedState(positionMsProvider)
    val latestDragProvider by rememberUpdatedState(sliderDragProvider)

    PlayerSliderControl(
        valueProvider = { (latestDragProvider() ?: latestSmoothProvider()).coerceIn(0f, safeDurationFloat) },
        valueRange = 0f..safeDurationFloat,
        sliderStyle = sliderStyle,
        squigglySlider = squigglySlider,
        isPlaying = isPlaying,
        enabled = !isListenTogetherGuest,
        thumbColor = textButtonColor,
        sliderColors = sliderColors,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
    )

    if (sliderStyle == SliderStyle.WAVY) {
        Spacer(Modifier.height(4.dp))
    }

    PlayerTimeLabels(
        positionSecondsProvider = {
            val currentMs = latestDragProvider()?.roundToLong() ?: latestPositionMsProvider()
            currentMs.coerceAtLeast(0L) / 1000L
        },
        durationMs = durationMs,
        textColor = textBackgroundColor.copy(alpha = 0.8f),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSliderControl(
    valueProvider: () -> Float,
    valueRange: ClosedFloatingPointRange<Float>,
    sliderStyle: SliderStyle,
    squigglySlider: Boolean,
    isPlaying: Boolean,
    enabled: Boolean,
    thumbColor: Color,
    sliderColors: SliderColors,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val currentValue = valueProvider()
    when (sliderStyle) {
        SliderStyle.DEFAULT -> {
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val isDragged by interactionSource.collectIsDraggedAsState()
            Slider(
                value = currentValue,
                valueRange = valueRange,
                onValueChange = {
                    if (enabled) onValueChange(it)
                },
                onValueChangeFinished = {
                    if (enabled) onValueChangeFinished()
                },
                enabled = enabled,
                colors = sliderColors,
                interactionSource = interactionSource,
                thumb = {
                    SpotifySliderThumb(
                        color = thumbColor,
                        isDragging = isPressed || isDragged,
                    )
                },
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = sliderColors,
                        trackHeight = 3.5.dp,
                    )
                },
                modifier = Modifier.padding(horizontal = SpotifyPlayerHorizontalPadding - 6.dp),
            )
        }

        SliderStyle.WAVY -> {
            if (squigglySlider) {
                SquigglySlider(
                    value = currentValue,
                    valueRange = valueRange,
                    onValueChange = {
                        if (enabled) onValueChange(it)
                    },
                    onValueChangeFinished = {
                        if (enabled) onValueChangeFinished()
                    },
                    enabled = enabled,
                    modifier = Modifier.padding(horizontal = SpotifyPlayerHorizontalPadding),
                    colors = sliderColors,
                    isPlaying = isPlaying,
                )
            } else {
                WavySlider(
                    value = currentValue,
                    valueRange = valueRange,
                    onValueChange = {
                        if (enabled) onValueChange(it)
                    },
                    onValueChangeFinished = {
                        if (enabled) onValueChangeFinished()
                    },
                    enabled = enabled,
                    colors = sliderColors,
                    modifier = Modifier.padding(horizontal = SpotifyPlayerHorizontalPadding),
                    isPlaying = isPlaying,
                )
            }
        }

        SliderStyle.SLIM -> {
            Slider(
                value = currentValue,
                valueRange = valueRange,
                onValueChange = {
                    if (enabled) onValueChange(it)
                },
                onValueChangeFinished = {
                    if (enabled) onValueChangeFinished()
                },
                enabled = enabled,
                thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = sliderColors,
                    )
                },
                modifier = Modifier.padding(horizontal = SpotifyPlayerHorizontalPadding - 6.dp),
            )
        }
    }
}

@Composable
private fun PlayerTimeLabels(
    positionSecondsProvider: () -> Long,
    durationMs: Long,
    textColor: Color,
) {
    val currentSecondsProvider by rememberUpdatedState(positionSecondsProvider)
    val displaySeconds by remember {
        derivedStateOf { currentSecondsProvider() }
    }
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = SpotifyPlayerHorizontalPadding),
    ) {
        Text(
            text = makeTimeString(displaySeconds * 1000L),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = if (durationMs > 0L && durationMs != C.TIME_UNSET) makeTimeString(durationMs) else "",
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
