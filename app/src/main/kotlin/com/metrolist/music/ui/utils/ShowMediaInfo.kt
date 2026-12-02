/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.MediaInfo
import com.metrolist.music.LocalArtistNameAliases
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.LoudnessLevel
import com.metrolist.music.constants.LoudnessLevelKey
import com.metrolist.music.db.entities.FormatEntity
import com.metrolist.music.db.entities.Song
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.component.shimmer.TextPlaceholder
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.utils.ArtistNameAliases
import com.metrolist.music.utils.rememberEnumPreference

private val DetailsBackgroundColor = Color(0xFF121212)
private val DetailsCardColor = Color(0xFF1E1E1E)
private val DetailsDividerColor = Color(0xFF2C2C2C)

@Composable
fun getLoudnessLevelLabel(loudnessLevel: LoudnessLevel): String {
    return when (loudnessLevel) {
        LoudnessLevel.AGGRESSIVE -> stringResource(R.string.loudness_level_aggressive)
        LoudnessLevel.LOUD -> stringResource(R.string.loudness_level_loud)
        LoudnessLevel.BALANCED -> stringResource(R.string.loudness_level_balanced)
        LoudnessLevel.QUIET -> stringResource(R.string.loudness_level_quiet)
    }
}

@Composable
fun ShowMediaInfo(videoId: String) {
    if (videoId.isBlank()) return

    var info by remember(videoId) { mutableStateOf<MediaInfo?>(null) }
    var isLoadingInfo by remember(videoId) { mutableStateOf(true) }

    val database = LocalDatabase.current
    var song by remember(videoId) { mutableStateOf<Song?>(null) }
    var currentFormat by remember(videoId) { mutableStateOf<FormatEntity?>(null) }

    val playerConnection = LocalPlayerConnection.current
    val currentStreamClient by playerConnection?.currentStreamClient?.collectAsState()
        ?: remember { mutableStateOf(null) }
    val context = LocalContext.current
    val artistNameAliases = LocalArtistNameAliases.current

    val loudnessLevel by rememberEnumPreference(
        LoudnessLevelKey,
        defaultValue = LoudnessLevel.BALANCED,
    )
    val targetLufs: Float = loudnessLevel.targetLufs

    LaunchedEffect(videoId) {
        isLoadingInfo = true
        info = YouTube.getMediaInfo(videoId).getOrNull()
        isLoadingInfo = false
    }

    LaunchedEffect(videoId) {
        database.song(videoId).collect { song = it }
    }

    LaunchedEffect(videoId) {
        database.format(videoId).collect { currentFormat = it }
    }

    val copyToClipboard = remember(context) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        { value: String ->
            cm.setPrimaryClip(ClipData.newPlainText("text", value))
            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
        }
    }

    val unknownStr = stringResource(R.string.unknown)
    val resolvedTitle = info?.title?.takeIf { it.isNotBlank() }
        ?: song?.title?.takeIf { it.isNotBlank() }
        ?: unknownStr
    val resolvedArtists = song?.artists?.takeIf { it.isNotEmpty() }?.joinToString {
        ArtistNameAliases.resolve(artistNameAliases, it.id, it.name)
    } ?: info?.author?.takeIf { it.isNotBlank() }?.let {
        ArtistNameAliases.resolve(artistNameAliases, info?.authorId, it)
    } ?: unknownStr
    val resolvedThumb = song?.thumbnailUrl ?: info?.authorThumbnail

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        state = rememberLazyListState(),
        contentPadding = PaddingValues(
            start = 4.dp,
            end = 4.dp,
            top = 4.dp,
            bottom = bottomInset + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(DetailsBackgroundColor)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        // Track Hero Card
        item(contentType = "DetailsHeader") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DetailsCardColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SpotifyColors.SurfaceElevated),
                    ) {
                        if (!resolvedThumb.isNullOrBlank()) {
                            AsyncImage(
                                model = resolvedThumb,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.small_icon),
                                contentDescription = null,
                                tint = SpotifyColors.TextSecondary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.details).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.1.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = SpotifyColors.Green,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = resolvedTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = SpotifyColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = resolvedArtists,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = SpotifyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (isLoadingInfo && info == null && song == null) {
            item(contentType = "MediaInfoLoader") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DetailsCardColor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ShimmerHost {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            repeat(4) { TextPlaceholder() }
                        }
                    }
                }
            }
        } else {
            // Credits & Metadata Card
            item(contentType = "CreditsCard") {
                val creditsRows = buildList {
                    add(stringResource(R.string.song_title) to resolvedTitle)
                    add(stringResource(R.string.song_artists) to resolvedArtists)
                    val albumTitle = song?.album?.title ?: song?.song?.albumName
                    if (!albumTitle.isNullOrBlank()) {
                        add(stringResource(R.string.albums) to albumTitle)
                    }
                    add(stringResource(R.string.media_id) to (song?.id ?: info?.videoId ?: videoId))
                    song?.song?.isrc?.takeIf { it.isNotBlank() }?.let { isrc ->
                        add("ISRC" to isrc)
                    }
                    info?.uploadDate?.takeIf { it.isNotBlank() }?.let { uploadDate ->
                        add(stringResource(R.string.years) to uploadDate)
                    } ?: song?.song?.year?.let { year ->
                        add(stringResource(R.string.years) to year.toString())
                    }
                }

                SpotifyDetailsSectionCard(
                    title = stringResource(R.string.general),
                    rows = creditsRows,
                    onCopy = copyToClipboard,
                )
            }

            // Audio & Technical Card
            item(contentType = "TechnicalCard") {
                val measuredLufs: Double? = currentFormat?.perceptualLoudnessDb
                    ?: currentFormat?.loudnessDb?.let { it + LoudnessLevel.AGGRESSIVE.targetLufs }

                val technicalRows = buildList {
                    info?.viewCount?.let {
                        add(stringResource(R.string.views) to numberFormatter(it))
                    }
                    info?.like?.let {
                        add(stringResource(R.string.likes) to numberFormatter(it))
                    }
                    info?.dislike?.let {
                        add(stringResource(R.string.dislikes) to numberFormatter(it))
                    }
                    if (currentFormat != null) {
                        add("Itag" to currentFormat?.itag?.toString().orEmpty())
                        currentStreamClient?.takeIf { it.isNotBlank() }?.let {
                            add(stringResource(R.string.stream_client) to it)
                        }
                        currentFormat?.mimeType?.takeIf { it.isNotBlank() }?.let {
                            add(stringResource(R.string.mime_type) to it)
                        }
                        currentFormat?.codecs?.takeIf { it.isNotBlank() }?.let {
                            add(stringResource(R.string.codecs) to it)
                        }
                        currentFormat?.bitrate?.let {
                            add(stringResource(R.string.bitrate) to "${it / 1000} Kbps")
                        }
                        currentFormat?.sampleRate?.let {
                            add(stringResource(R.string.sample_rate) to "$it Hz")
                        }
                        measuredLufs?.let {
                            add(
                                stringResource(R.string.loudness) to String.format(
                                    LocalLocale.current.platformLocale,
                                    "%.2f dB",
                                    it - targetLufs,
                                ),
                            )
                        }
                        add(stringResource(R.string.loudness_level) to getLoudnessLevelLabel(loudnessLevel))
                        if (playerConnection != null) {
                            add(stringResource(R.string.volume) to "${(playerConnection.player.volume * 100).toInt()}%")
                        }
                        currentFormat?.contentLength?.takeIf { it > 0L }?.let { len ->
                            add(stringResource(R.string.file_size) to Formatter.formatShortFileSize(context, len))
                        }
                    }
                }.filter { it.second.isNotBlank() }

                if (technicalRows.isNotEmpty()) {
                    SpotifyDetailsSectionCard(
                        title = stringResource(R.string.information),
                        rows = technicalRows,
                        onCopy = copyToClipboard,
                    )
                }
            }

            // Description Card
            val descriptionText = info?.description?.trim()?.takeIf { it.isNotBlank() }
            if (descriptionText != null) {
                item(contentType = "DescriptionCard") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.description),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                            ),
                            color = SpotifyColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DetailsCardColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { copyToClipboard(descriptionText) },
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = descriptionText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp,
                                    ),
                                    color = SpotifyColors.TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyDetailsSectionCard(
    title: String,
    rows: List<Pair<String, String>>,
    onCopy: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            ),
            color = SpotifyColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = DetailsCardColor,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, (label, value) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCopy(value) }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = SpotifyColors.TextSecondary,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = SpotifyColors.TextPrimary,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                painter = painterResource(R.drawable.content_copy),
                                contentDescription = null,
                                tint = SpotifyColors.TextMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            color = DetailsDividerColor,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}
