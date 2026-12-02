/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import android.app.Activity
import android.content.Intent
import android.text.Layout
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AiProviderKey
import com.metrolist.music.constants.AiSystemPromptKey
import com.metrolist.music.constants.DarkModeKey
import com.metrolist.music.constants.DeeplApiKey
import com.metrolist.music.constants.DeeplFormalityKey
import com.metrolist.music.constants.LyricsClickKey
import com.metrolist.music.constants.LyricsRomanizeAsMainKey
import com.metrolist.music.constants.LyricsRomanizeCyrillicByLineKey
import com.metrolist.music.constants.LyricsRomanizeList
import com.metrolist.music.constants.OpenRouterApiKey
import com.metrolist.music.constants.OpenRouterBaseUrlKey
import com.metrolist.music.constants.OpenRouterDefaultBaseUrl
import com.metrolist.music.constants.OpenRouterDefaultModel
import com.metrolist.music.constants.OpenRouterModelKey
import com.metrolist.music.constants.PlayerBackgroundStyle
import com.metrolist.music.constants.PlayerBackgroundStyleKey
import com.metrolist.music.constants.ShowIntervalIndicatorKey
import com.metrolist.music.constants.TranslateLanguageKey
import com.metrolist.music.constants.TranslateModeKey
import com.metrolist.music.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import com.metrolist.music.lyrics.LyricsTranslationHelper
import com.metrolist.music.lyrics.LyricsUtils.findActiveLineIndices
import com.metrolist.music.lyrics.LyricsUtils.findCurrentLineIndex
import com.metrolist.music.lyrics.lyricsTextLooksSynced
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.component.shimmer.TextPlaceholder
import com.metrolist.music.ui.screens.settings.DarkMode
import com.metrolist.music.ui.screens.settings.LyricsPosition
import com.metrolist.music.ui.screens.settings.defaultList
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.fadingEdge
import com.metrolist.music.utils.ComposeToImage
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.LyricsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val SPOTIFY_LYRICS_RESUME_DELAY_MS = 6000L
private const val MAX_LYRIC_SHARE_SELECTION = 5

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun Lyrics(
    sliderPositionProvider: () -> Long?,
    modifier: Modifier = Modifier,
    showLyrics: Boolean,
    backgroundColor: Color = SpotifyColors.SurfaceHigh,
    showSharePill: Boolean = true,
    lyricsViewModel: LyricsViewModel = hiltViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()

    val listenTogetherManager = LocalListenTogetherManager.current
    val isGuest = listenTogetherManager?.isInRoom == true && !listenTogetherManager.isHost

    val changeLyrics by rememberPreference(LyricsClickKey, true)
    val romanizeLyricsList = rememberPreference(LyricsRomanizeList, "")
    val romanizeAsMain by rememberPreference(LyricsRomanizeAsMainKey, false)
    val romanizeCyrillicByLine by rememberPreference(LyricsRomanizeCyrillicByLineKey, false)
    val showIntervalIndicator by rememberPreference(ShowIntervalIndicatorKey, true)

    val openRouterApiKey by rememberPreference(OpenRouterApiKey, "")
    val deeplApiKey by rememberPreference(DeeplApiKey, "")
    val aiProvider by rememberPreference(AiProviderKey, "OpenRouter")
    val openRouterBaseUrl by rememberPreference(OpenRouterBaseUrlKey, OpenRouterDefaultBaseUrl)
    val openRouterModel by rememberPreference(OpenRouterModelKey, OpenRouterDefaultModel)
    val translateLanguage by rememberPreference(TranslateLanguageKey, "en")
    val translateMode by rememberPreference(TranslateModeKey, "Literal")
    val deeplFormality by rememberPreference(DeeplFormalityKey, "default")
    val aiSystemPrompt by rememberPreference(AiSystemPromptKey, "")

    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.GRADIENT,
    )
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val useDarkTheme = remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
    }

    val activeLineColor = remember(playerBackground, useDarkTheme) {
        if (playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme) {
            Color(0xFF121212)
        } else {
            Color.White
        }
    }
    val inactiveLineColor = remember(activeLineColor, backgroundColor) {
        lerp(activeLineColor, backgroundColor, 0.45f)
    }
    val pillBackgroundColor = remember(playerBackground, useDarkTheme) {
        if (playerBackground == PlayerBackgroundStyle.DEFAULT && !useDarkTheme) {
            Color.Black.copy(alpha = 0.12f)
        } else {
            Color.Black.copy(alpha = 0.28f)
        }
    }

    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val translationStatus by LyricsTranslationHelper.status.collectAsStateWithLifecycle()
    val currentLyricsEntity by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    var lastValidLyricsEntity by remember { mutableStateOf(currentLyricsEntity) }

    LaunchedEffect(currentLyricsEntity) {
        if (currentLyricsEntity != null) {
            lastValidLyricsEntity = currentLyricsEntity
        }
    }

    val lyricsEntity = remember(currentLyricsEntity, translationStatus) {
        if (currentLyricsEntity != null) {
            currentLyricsEntity
        } else if (
            translationStatus is LyricsTranslationHelper.TranslationStatus.Translating ||
            translationStatus is LyricsTranslationHelper.TranslationStatus.Success
        ) {
            lastValidLyricsEntity
        } else {
            null
        }
    }
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val lyrics = remember(lyricsEntity) { lyricsEntity?.lyrics?.trim() }

    val enabledLanguages = remember(romanizeLyricsList.value) {
        if (romanizeLyricsList.value.isEmpty()) {
            defaultList
        } else {
            romanizeLyricsList.value.split(",").mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) Pair(parts[0], parts[1].toBoolean()) else null
            }
        }.filter { it.second }.map { it.first }
    }

    val lines by lyricsViewModel.lines.collectAsStateWithLifecycle()

    LaunchedEffect(lyrics, enabledLanguages, romanizeCyrillicByLine, showIntervalIndicator) {
        lyricsViewModel.processLyrics(lyrics, enabledLanguages, romanizeCyrillicByLine, showIntervalIndicator)
    }

    val displayLines = remember(lines) {
        lines.filter { it.text.isNotBlank() }
    }
    val isSynced = remember(lyrics) { lyricsTextLooksSynced(lyrics) }

    DisposableEffect(Unit) {
        LyricsTranslationHelper.setCompositionActive(true)
        onDispose {
            LyricsTranslationHelper.setCompositionActive(false)
            LyricsTranslationHelper.cancelTranslation()
        }
    }

    LaunchedEffect(lines, lyricsEntity, translateLanguage, translateMode) {
        if (lines.isNotEmpty() && lyricsEntity != null) {
            LyricsTranslationHelper.loadTranslationsFromDatabase(
                lyrics = lines,
                lyricsEntity = lyricsEntity,
                targetLanguage = translateLanguage,
                mode = translateMode,
            )
        }
    }

    LaunchedEffect(
        showLyrics,
        lines,
        aiProvider,
        openRouterApiKey,
        deeplApiKey,
        openRouterBaseUrl,
        openRouterModel,
        translateLanguage,
        translateMode,
        deeplFormality,
        aiSystemPrompt,
        currentSong,
        database,
    ) {
        LyricsTranslationHelper.manualTrigger.collectLatest {
            val effectiveApiKey = if (aiProvider == "DeepL") deeplApiKey else openRouterApiKey
            if (showLyrics && lines.isNotEmpty() && effectiveApiKey.isNotBlank()) {
                LyricsTranslationHelper.translateLyrics(
                    lyrics = lines,
                    targetLanguage = translateLanguage,
                    apiKey = openRouterApiKey,
                    baseUrl = openRouterBaseUrl,
                    model = openRouterModel,
                    mode = translateMode,
                    scope = scope,
                    context = context,
                    provider = aiProvider,
                    deeplApiKey = deeplApiKey,
                    deeplFormality = deeplFormality,
                    useStreaming = true,
                    songId = currentSong?.id ?: "",
                    database = database,
                    systemPrompt = aiSystemPrompt,
                )
            } else if (effectiveApiKey.isBlank()) {
                Toast.makeText(context, context.getString(R.string.ai_api_key_required), Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(lines) {
        LyricsTranslationHelper.clearTranslationsTrigger.collectLatest {
            lines.forEach { it.translatedTextFlow.value = null }
        }
    }

    DisposableEffect(showLyrics) {
        val activity = context as? Activity
        if (showLyrics) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    var activeLineIndices by remember { mutableStateOf(emptySet<Int>()) }
    var primaryActiveIndex by remember { mutableIntStateOf(-1) }
    var isSeeking by remember { mutableStateOf(false) }
    var isAutoScrollEnabled by rememberSaveable { mutableStateOf(true) }
    var lastManualScrollTime by remember { mutableLongStateOf(0L) }

    var showProgressDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showColorPickerDialog by remember { mutableStateOf(false) }
    var shareDialogData by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var isSelectionModeActive by rememberSaveable { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }
    var showMaxSelectionToast by remember { mutableStateOf(false) }

    BackHandler(enabled = isSelectionModeActive) {
        isSelectionModeActive = false
        selectedIndices.clear()
    }

    LaunchedEffect(showMaxSelectionToast) {
        if (showMaxSelectionToast) {
            Toast.makeText(
                context,
                context.getString(R.string.max_selection_limit, MAX_LYRIC_SHARE_SELECTION),
                Toast.LENGTH_SHORT,
            ).show()
            showMaxSelectionToast = false
        }
    }

    LaunchedEffect(lyrics, displayLines) {
        isAutoScrollEnabled = true
        lastManualScrollTime = 0L
        isSelectionModeActive = false
        selectedIndices.clear()
        activeLineIndices = emptySet()
        primaryActiveIndex = -1
    }

    LaunchedEffect(lyrics, displayLines, isSynced) {
        if (!isSynced || displayLines.isEmpty()) {
            activeLineIndices = emptySet()
            primaryActiveIndex = -1
            return@LaunchedEffect
        }

        var lastPlayerPos = playerConnection.player.currentPosition
        var lastUpdateTime = System.currentTimeMillis()

        while (isActive) {
            withFrameNanos { }
            val now = System.currentTimeMillis()
            val sliderPosition = sliderPositionProvider()
            isSeeking = sliderPosition != null

            val position = if (sliderPosition != null) {
                sliderPosition
            } else {
                val playerPos = playerConnection.player.currentPosition
                if (playerPos != lastPlayerPos) {
                    lastPlayerPos = playerPos
                    lastUpdateTime = now
                }
                val elapsed = now - lastUpdateTime
                lastPlayerPos + (if (playerConnection.player.isPlaying) elapsed else 0L)
            }

            val lyricsOffset = currentSong?.song?.lyricsOffset ?: 0
            val effectivePosition = position + lyricsOffset
            val active = findActiveLineIndices(displayLines, effectivePosition)
            val fallbackIndex = findCurrentLineIndex(displayLines, effectivePosition)
            val mainActive = active
                .filter { !displayLines[it].isBackground }
                .maxOrNull()
                ?: active.maxOrNull()
                ?: fallbackIndex.takeIf { it >= 0 }
                ?: -1

            activeLineIndices = active
            primaryActiveIndex = mainActive
        }
    }

    LaunchedEffect(isSeeking, lastManualScrollTime) {
        if (isSeeking) {
            lastManualScrollTime = 0L
        } else if (lastManualScrollTime != 0L) {
            delay(SPOTIFY_LYRICS_RESUME_DELAY_MS)
            lastManualScrollTime = 0L
            if (!isSelectionModeActive) {
                isAutoScrollEnabled = true
            }
        }
    }

    val lazyListState = rememberLazyListState()
    val isLyricsProviderShown =
        lyricsEntity != null &&
            lyricsEntity.provider != "Unknown" &&
            lyricsEntity.provider != "Manual" &&
            !isSelectionModeActive

    LaunchedEffect(primaryActiveIndex, isAutoScrollEnabled, isSynced, isSeeking, showLyrics) {
        if (!showLyrics || !isSynced || !isAutoScrollEnabled || primaryActiveIndex < 0 || displayLines.isEmpty()) {
            return@LaunchedEffect
        }
        val listIndex = (primaryActiveIndex + if (isLyricsProviderShown) 1 else 0)
            .coerceIn(0, (displayLines.size - 1 + if (isLyricsProviderShown) 1 else 0).coerceAtLeast(0))
        val layoutInfo = lazyListState.layoutInfo
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        val targetTopOffset = (viewportHeight * 0.30f).toInt()
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == listIndex }
        if (visibleItem != null) {
            val delta = (visibleItem.offset - targetTopOffset).toFloat()
            if (abs(delta) > 6f) {
                lazyListState.animateScrollBy(
                    value = delta,
                    animationSpec = tween(
                        durationMillis = if (isSeeking) 260 else 520,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        } else {
            lazyListState.animateScrollToItem(
                index = listIndex,
                scrollOffset = -targetTopOffset.coerceAtLeast(0),
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        LyricsTranslationHeader(
            status = translationStatus,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(2f)
                .padding(top = 12.dp),
        )

        when {
            lyrics == LYRICS_NOT_FOUND -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_not_found),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = inactiveLineColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                }
            }

            lyrics == null &&
                (
                    translationStatus is LyricsTranslationHelper.TranslationStatus.Idle ||
                        translationStatus is LyricsTranslationHelper.TranslationStatus.Error
                    ) -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 32.dp, start = 20.dp, end = 20.dp),
                ) {
                    ShimmerHost {
                        repeat(10) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                            ) {
                                TextPlaceholder()
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    state = lazyListState,
                    contentPadding = PaddingValues(
                        top = 16.dp,
                        bottom = if (showSharePill) 80.dp else 32.dp,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .fadingEdge(top = 24.dp, bottom = 56.dp)
                        .nestedScroll(
                            remember {
                                object : NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource,
                                    ): Offset {
                                        if (source == NestedScrollSource.UserInput) {
                                            isAutoScrollEnabled = false
                                            if (!isSelectionModeActive) {
                                                lastManualScrollTime = System.currentTimeMillis()
                                            }
                                        }
                                        return super.onPostScroll(consumed, available, source)
                                    }

                                    override suspend fun onPostFling(
                                        consumed: Velocity,
                                        available: Velocity,
                                    ): Velocity {
                                        isAutoScrollEnabled = false
                                        if (!isSelectionModeActive) {
                                            lastManualScrollTime = System.currentTimeMillis()
                                        }
                                        return super.onPostFling(consumed, available)
                                    }
                                }
                            },
                        ),
                ) {
                    val providerName = lyricsEntity?.provider
                    if (isLyricsProviderShown && providerName != null) {
                        item(key = "lyrics_provider_header") {
                            Text(
                                text = stringResource(R.string.lyrics_from_provider, providerName),
                                fontSize = 12.sp,
                                color = inactiveLineColor.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 6.dp),
                            )
                        }
                    }

                    itemsIndexed(
                        items = displayLines,
                        key = { index, item -> "${index}_${item.time}_${item.text.hashCode()}" },
                    ) { index, entry ->
                        val isSelected = selectedIndices.contains(index)
                        val isActiveLine = !isSynced || activeLineIndices.contains(index) || index == primaryActiveIndex

                        val targetTextColor = when {
                            isSelectionModeActive && isSelected -> activeLineColor
                            isActiveLine -> activeLineColor
                            else -> inactiveLineColor
                        }
                        val animatedTextColor by animateColorAsState(
                            targetValue = targetTextColor,
                            animationSpec = tween(durationMillis = 300),
                            label = "spotifyLyricColor",
                        )

                        val targetFontSize = when {
                            !isSynced -> 20.5f
                            isActiveLine -> 22.5f
                            else -> 20f
                        }
                        val animatedFontSize by animateFloatAsState(
                            targetValue = targetFontSize,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                            label = "spotifyLyricSize",
                        )

                        val romanizedText by entry.romanizedTextFlow.collectAsStateWithLifecycle()
                        val translatedText by entry.translatedTextFlow.collectAsStateWithLifecycle()
                        val isRomanizedAvailable = romanizedText != null
                        val mainText = if (romanizeAsMain && isRomanizedAvailable) romanizedText else entry.text
                        val subText = if (romanizeAsMain && isRomanizedAvailable) entry.text else romanizedText

                        Column(
                            horizontalAlignment = Alignment.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelectionModeActive && isSelected) {
                                        activeLineColor.copy(alpha = 0.16f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionModeActive) {
                                            if (isSelected) {
                                                selectedIndices.remove(index)
                                                if (selectedIndices.isEmpty()) isSelectionModeActive = false
                                            } else if (selectedIndices.size < MAX_LYRIC_SHARE_SELECTION) {
                                                selectedIndices.add(index)
                                            } else {
                                                showMaxSelectionToast = true
                                            }
                                        } else if (isSynced && changeLyrics && !isGuest) {
                                            val lyricsOffset = currentSong?.song?.lyricsOffset ?: 0
                                            playerConnection.seekTo((entry.time - lyricsOffset).coerceAtLeast(0L))
                                            isAutoScrollEnabled = true
                                            lastManualScrollTime = 0L
                                        }
                                    },
                                    onLongClick = {
                                        if (!isSelectionModeActive) {
                                            isSelectionModeActive = true
                                            selectedIndices.add(index)
                                        } else if (!isSelected && selectedIndices.size < MAX_LYRIC_SHARE_SELECTION) {
                                            selectedIndices.add(index)
                                        } else if (!isSelected) {
                                            showMaxSelectionToast = true
                                        }
                                    },
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = mainText.orEmpty(),
                                fontSize = animatedFontSize.sp,
                                lineHeight = (animatedFontSize * 1.32f).sp,
                                fontWeight = FontWeight.Bold,
                                color = animatedTextColor,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (currentSong?.romanizeLyrics == true && enabledLanguages.isNotEmpty() && !subText.isNullOrBlank()) {
                                Text(
                                    text = subText,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = animatedTextColor.copy(alpha = 0.72f),
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 3.dp),
                                )
                            }

                            translatedText?.takeIf { it.isNotBlank() }?.let { translated ->
                                Text(
                                    text = translated,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = animatedTextColor.copy(alpha = 0.78f),
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (displayLines.isNotEmpty() && (showSharePill || isSelectionModeActive || (!isAutoScrollEnabled && isSynced))) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isSelectionModeActive) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = {
                                isSelectionModeActive = false
                                selectedIndices.clear()
                            },
                            shape = CircleShape,
                            color = pillBackgroundColor,
                            contentColor = activeLineColor,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = stringResource(R.string.cancel),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.cancel),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                val text = selectedIndices.sorted()
                                    .mapNotNull { displayLines.getOrNull(it)?.text }
                                    .joinToString("\n")
                                if (text.isNotBlank()) {
                                    shareDialogData = Triple(
                                        text,
                                        mediaMetadata?.title.orEmpty(),
                                        mediaMetadata?.artists?.joinToString { it.name }.orEmpty(),
                                    )
                                    showShareDialog = true
                                }
                                isSelectionModeActive = false
                                selectedIndices.clear()
                            },
                            enabled = selectedIndices.isNotEmpty(),
                            shape = CircleShape,
                            color = pillBackgroundColor,
                            contentColor = activeLineColor,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = stringResource(R.string.share_selected),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.share),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                } else if (showSharePill) {
                    Surface(
                        onClick = {
                            val shareText = if (isSynced && primaryActiveIndex >= 0) {
                                val start = primaryActiveIndex
                                val end = (start + 3).coerceAtMost(displayLines.size)
                                (start until end).joinToString("\n") { displayLines[it].text }
                            } else {
                                displayLines.take(4).joinToString("\n") { it.text }
                            }
                            if (shareText.isNotBlank()) {
                                shareDialogData = Triple(
                                    shareText,
                                    mediaMetadata?.title.orEmpty(),
                                    mediaMetadata?.artists?.joinToString { it.name }.orEmpty(),
                                )
                                showShareDialog = true
                            }
                        },
                        shape = CircleShape,
                        color = pillBackgroundColor,
                        contentColor = activeLineColor,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.share),
                                contentDescription = stringResource(R.string.share_lyrics),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.share),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                AnimatedVisibility(
                    visible = !isAutoScrollEnabled && isSynced && !isSelectionModeActive,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(200)),
                ) {
                    Surface(
                        onClick = {
                            isAutoScrollEnabled = true
                            lastManualScrollTime = 0L
                        },
                        shape = CircleShape,
                        color = pillBackgroundColor,
                        contentColor = activeLineColor,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.sync),
                                contentDescription = stringResource(R.string.auto_scroll),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.auto_scroll),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProgressDialog) {
        BasicAlertDialog(onDismissRequest = {}) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Box(Modifier.padding(32.dp)) {
                    Text(stringResource(R.string.generating_image) + "\n" + stringResource(R.string.please_wait))
                }
            }
        }
    }

    if (showShareDialog && shareDialogData != null) {
        val (txt, title, arts) = shareDialogData!!
        LyricsShareDialog(
            txt = txt,
            title = title,
            arts = arts,
            songId = mediaMetadata?.id.orEmpty(),
            onDismiss = { showShareDialog = false },
            onShareAsImage = {
                showShareDialog = false
                showColorPickerDialog = true
            },
        )
    }

    if (showColorPickerDialog && shareDialogData != null) {
        val (txt, title, arts) = shareDialogData!!
        LyricsColorPickerDialog(
            txt = txt,
            title = title,
            arts = arts,
            thumbnailUrl = mediaMetadata?.thumbnailUrl,
            lyricsTextPosition = LyricsPosition.LEFT,
            onDismiss = { showColorPickerDialog = false },
            onShare = { bgColor, textColor, secTextColor, style ->
                showColorPickerDialog = false
                showProgressDialog = true
                scope.launch {
                    try {
                        val image = ComposeToImage.createLyricsImage(
                            context = context,
                            coverArtUrl = mediaMetadata?.thumbnailUrl,
                            songTitle = title,
                            artistName = arts,
                            lyrics = txt,
                            width = (configuration.screenWidthDp * density.density).toInt(),
                            height = (configuration.screenHeightDp * density.density).toInt(),
                            backgroundColor = bgColor.toArgb(),
                            backgroundStyle = style,
                            textColor = textColor.toArgb(),
                            secondaryTextColor = secTextColor.toArgb(),
                            lyricsAlignment = Layout.Alignment.ALIGN_NORMAL,
                        )
                        val uri = ComposeToImage.saveBitmapAsFile(context, image, "lyrics_${System.currentTimeMillis()}")
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                },
                                context.getString(R.string.share_lyrics),
                            ),
                        )
                    } catch (e: Exception) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.failed_to_create_image, e.message),
                            Toast.LENGTH_SHORT,
                        ).show()
                    } finally {
                        showProgressDialog = false
                    }
                }
            },
        )
    }
}
