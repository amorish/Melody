package com.metrolist.music.ui.component

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState as rememberMaterialBottomSheetState
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadService
import com.metrolist.music.playback.ExoDownloadService
import com.metrolist.spotify.models.SpotifyTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.music.R
import com.metrolist.music.ui.theme.PlayerColorExtractor
import com.metrolist.music.ui.theme.SpotifyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberSpotifyHeaderColor(
    thumbnailUrl: String?,
    fallback: Color = SpotifyColors.SurfaceHigh,
): Color {
    val context = LocalContext.current
    var extractedColor by remember(thumbnailUrl) { mutableStateOf(fallback) }

    LaunchedEffect(thumbnailUrl) {
        if (thumbnailUrl.isNullOrBlank()) {
            extractedColor = fallback
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(thumbnailUrl)
                .size(100, 100)
                .allowHardware(false)
                .build()
            val bitmap = runCatching { context.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
            if (bitmap != null) {
                val palette = Palette.from(bitmap)
                    .maximumColorCount(8)
                    .resizeBitmapArea(100 * 100)
                    .generate()
                val tinted = PlayerColorExtractor.extractMiniPlayerColor(palette, fallbackColor = fallback)
                withContext(Dispatchers.Main) {
                    extractedColor = tinted
                }
            }
        }
    }

    val animated by animateColorAsState(targetValue = extractedColor, label = "detailHeaderTint")
    return animated
}

fun spotifyHeaderGradient(topColor: Color, baseColor: Color = SpotifyColors.Background): Brush =
    Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to topColor.copy(alpha = 0.85f),
            0.55f to topColor.copy(alpha = 0.35f),
            1.0f to baseColor,
        ),
    )

fun spotifyLikedHeaderGradient(baseColor: Color = SpotifyColors.Background): Brush =
    Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFF233D6E),
            0.55f to Color(0xFF141D33),
            1.0f to baseColor,
        ),
    )

@Composable
fun SpotifyCircularBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: () -> Unit = {},
    containerColor: Color = Color.Black.copy(alpha = 0.36f),
    contentColor: Color = Color.White,
) {
    IconButton(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(containerColor),
        ) {
            Icon(
                painter = painterResource(R.drawable.arrow_back),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun SpotifyPlayCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (enabled) SpotifyColors.Green else SpotifyColors.SurfaceHighest)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_widget_play),
            contentDescription = stringResource(R.string.play),
            tint = Color.Black,
            modifier = Modifier.size(28.dp),
        )
    }
}

fun computeSpotifyTracksDownloadState(
    tracks: List<SpotifyTrack>,
    resolvingIds: Set<String>,
    spotifyToYtMap: Map<String, String>,
    downloads: Map<String, Download>,
): Int {
    if (tracks.isEmpty()) return Download.STATE_STOPPED
    if (resolvingIds.isNotEmpty()) return Download.STATE_DOWNLOADING
    val states = tracks.map { track -> spotifyToYtMap[track.id]?.let { downloads[it]?.state } }
    if (states.any {
            it == Download.STATE_DOWNLOADING ||
                it == Download.STATE_QUEUED ||
                it == Download.STATE_RESTARTING
        }
    ) {
        return Download.STATE_DOWNLOADING
    }
    if (states.all { it == Download.STATE_COMPLETED }) {
        return Download.STATE_COMPLETED
    }
    return Download.STATE_STOPPED
}

fun cancelSpotifyPendingDownloads(
    context: Context,
    tracks: List<SpotifyTrack>,
    spotifyToYtMap: Map<String, String>,
    downloads: Map<String, Download>,
) {
    tracks.forEach { track ->
        val ytId = spotifyToYtMap[track.id] ?: return@forEach
        val st = downloads[ytId]?.state
        if (st == Download.STATE_QUEUED || st == Download.STATE_DOWNLOADING || st == Download.STATE_RESTARTING) {
            DownloadService.sendRemoveDownload(context, ExoDownloadService::class.java, ytId, false)
        }
    }
}

fun removeCompletedSpotifyDownloads(
    context: Context,
    tracks: List<SpotifyTrack>,
    spotifyToYtMap: Map<String, String>,
) {
    tracks.forEach { track ->
        val ytId = spotifyToYtMap[track.id] ?: return@forEach
        DownloadService.sendRemoveDownload(context, ExoDownloadService::class.java, ytId, false)
    }
}

@Composable
fun SpotifyLibrarySaveButton(
    isSaved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .then(
                if (isSaved) {
                    Modifier.background(SpotifyColors.Green)
                } else {
                    Modifier.border(1.5.dp, SpotifyColors.TextSecondary, CircleShape)
                }
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(if (isSaved) R.drawable.check else R.drawable.add),
            contentDescription = stringResource(
                if (isSaved) R.string.liked else R.string.add_to_library,
            ),
            tint = if (isSaved) Color.Black else SpotifyColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun SpotifyCircularDownloadButton(
    downloadState: Int,
    onDownloadClick: () -> Unit,
    onStopClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val isDownloading =
        downloadState == Download.STATE_DOWNLOADING ||
            downloadState == Download.STATE_QUEUED ||
            downloadState == Download.STATE_RESTARTING
    val isCompleted = downloadState == Download.STATE_COMPLETED

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .then(
                when {
                    isCompleted -> Modifier.background(SpotifyColors.Green)
                    isDownloading -> Modifier
                    else -> Modifier.border(1.5.dp, SpotifyColors.TextSecondary, CircleShape)
                }
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    when {
                        isDownloading -> onStopClick()
                        isCompleted -> onRemoveClick()
                        else -> onDownloadClick()
                    }
                },
            ),
    ) {
        when {
            isDownloading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                    color = SpotifyColors.Green,
                )
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(SpotifyColors.Green),
                )
            }
            isCompleted -> {
                Icon(
                    painter = painterResource(R.drawable.arrow_downward),
                    contentDescription = stringResource(R.string.remove_download),
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp),
                )
            }
            else -> {
                Icon(
                    painter = painterResource(R.drawable.arrow_downward),
                    contentDescription = stringResource(R.string.download),
                    tint = SpotifyColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun SpotifyDetailActionRow(
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    onShuffleClick: (() -> Unit)? = null,
    shuffleActive: Boolean = false,
    playEnabled: Boolean = true,
    fillMaxWidth: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    leadingActions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
            .padding(contentPadding),
    ) {
        if (fillMaxWidth) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = leadingActions,
            )

            Spacer(modifier = Modifier.weight(1f))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onShuffleClick != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    androidx.compose.material3.IconButton(
                        onClick = onShuffleClick,
                        enabled = playEnabled,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.shuffle),
                            contentDescription = stringResource(R.string.shuffle),
                            tint = if (shuffleActive) SpotifyColors.Green else SpotifyColors.TextSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    if (shuffleActive) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(SpotifyColors.Green),
                        )
                    }
                }
            }

            SpotifyPlayCircleButton(
                onClick = onPlayClick,
                enabled = playEnabled,
            )
        }
    }
}

@Composable
fun rememberPullDownSearchConnection(
    lazyListState: LazyListState,
    isSearchRowVisible: Boolean,
    onReveal: () -> Unit,
): NestedScrollConnection {
    val density = LocalDensity.current
    val revealThresholdPx = remember(density) { with(density) { 24.dp.toPx() } }
    val currentShowSearchRow by rememberUpdatedState(isSearchRowVisible)
    val currentOnReveal by rememberUpdatedState(onReveal)
    var pullDownAccumulator by remember { mutableFloatStateOf(0f) }
    var justRevealedInCurrentDrag by remember { mutableStateOf(false) }

    return remember(lazyListState, revealThresholdPx) {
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
                    if (!currentShowSearchRow &&
                        lazyListState.firstVisibleItemIndex == 0 &&
                        lazyListState.firstVisibleItemScrollOffset == 0
                    ) {
                        pullDownAccumulator += available.y
                        if (pullDownAccumulator >= revealThresholdPx) {
                            currentOnReveal()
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
}

@Composable
fun SpotifyPlaylistSearchSortRow(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClearQuery: () -> Unit,
    onSortClick: () -> Unit,
    onImeSearch: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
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

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(4.dp))
            trailingContent()
        }
    }
}

@Composable
fun StickyPlaylistSearchOverlay(
    visible: Boolean,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClearQuery: () -> Unit,
    onSortClick: () -> Unit,
    onImeSearch: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(SpotifyColors.Background.copy(alpha = 0.96f))
                .padding(bottom = 10.dp),
        ) {
            SpotifyPlaylistSearchSortRow(
                query = query,
                onQueryChange = onQueryChange,
                onClearQuery = onClearQuery,
                onSortClick = onSortClick,
                onImeSearch = onImeSearch,
                trailingContent = trailingContent,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SpotifyPlaylistSortSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    options: List<Pair<T, Int>>,
    selectedOption: T,
    onSelectOption: (T) -> Unit,
    sortDescending: Boolean? = null,
    onToggleSortDescending: (() -> Unit)? = null,
) {
    val sortSheetState = rememberMaterialBottomSheetState(initialValue = SheetValue.Hidden)
    LaunchedEffect(visible) {
        if (visible) {
            sortSheetState.show()
        } else if (sortSheetState.isVisible) {
            sortSheetState.hide()
        }
    }

    if (visible || sortSheetState.isVisible) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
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

                options.forEach { (option, labelRes) ->
                    val isSelected = option == selectedOption
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectOption(option)
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 15.dp),
                    ) {
                        Text(
                            text = stringResource(labelRes),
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

                if (sortDescending != null && onToggleSortDescending != null) {
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onToggleSortDescending()
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (sortDescending) R.drawable.arrow_downward else R.drawable.arrow_upward,
                            ),
                            contentDescription = null,
                            tint = SpotifyColors.Green,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(
                                if (sortDescending) R.string.sort_descending else R.string.sort_ascending,
                            ),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

fun isDeviceOffline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return true
    val caps = cm.getNetworkCapabilities(network) ?: return true
    return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

fun isOfflineThrowable(error: Throwable?): Boolean {
    var current: Throwable? = error
    while (current != null) {
        when (current) {
            is java.net.UnknownHostException,
            is java.net.ConnectException,
            is java.net.SocketTimeoutException,
            is java.net.NoRouteToHostException,
            is java.nio.channels.UnresolvedAddressException,
            is javax.net.ssl.SSLException,
            -> return true
        }
        if (isNetworkMessage(current.message)) return true
        current = current.cause
    }
    return false
}

fun isOfflineErrorText(
    context: Context,
    errorText: String?,
): Boolean = isDeviceOffline(context) || isNetworkMessage(errorText)

private fun isNetworkMessage(message: String?): Boolean {
    val msg = message.orEmpty()
    return msg.contains("Unable to resolve host", ignoreCase = true) ||
        msg.contains("UnknownHost", ignoreCase = true) ||
        msg.contains("No address associated", ignoreCase = true) ||
        msg.contains("Failed to connect", ignoreCase = true) ||
        msg.contains("Network is unreachable", ignoreCase = true) ||
        msg.contains("Software caused connection abort", ignoreCase = true) ||
        msg.contains("timeout", ignoreCase = true) ||
        msg.contains("offline", ignoreCase = true)
}

@Composable
fun SpotifyErrorState(
    isOffline: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Icon(
            painter = painterResource(
                if (isOffline) R.drawable.offline else R.drawable.info,
            ),
            contentDescription = null,
            tint = SpotifyColors.TextSecondary,
            modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(
                if (isOffline) R.string.youre_offline else R.string.something_went_wrong,
            ),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black,
            ),
        ) {
            Text(
                text = stringResource(
                    if (isOffline) R.string.try_again else R.string.retry,
                ),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
