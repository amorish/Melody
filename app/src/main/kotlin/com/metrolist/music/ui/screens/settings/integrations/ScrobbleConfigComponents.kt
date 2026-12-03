/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings.integrations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.lastfm.LastFM
import com.metrolist.music.R
import com.metrolist.music.constants.ScrobbleDelayPercentKey
import com.metrolist.music.constants.ScrobbleDelaySecondsKey
import com.metrolist.music.constants.ScrobbleMinSongDurationKey
import com.metrolist.music.ui.component.DefaultDialog
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberPreference
import kotlin.math.roundToInt

/**
 * Shared scrobble timing configuration section used by both Last.fm and ListenBrainz settings.
 */
@Composable
fun ScrobblingConfigurationSection() {
    val (scrobbleDelayPercent, onScrobbleDelayPercentChange) = rememberPreference(
        ScrobbleDelayPercentKey,
        defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT,
    )
    val (minTrackDuration, onMinTrackDurationChange) = rememberPreference(
        ScrobbleMinSongDurationKey,
        defaultValue = LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION,
    )
    val (scrobbleDelaySeconds, onScrobbleDelaySecondsChange) = rememberPreference(
        ScrobbleDelaySecondsKey,
        defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS,
    )

    var showMinTrackDurationDialog by rememberSaveable { mutableStateOf(false) }
    var showScrobbleDelayPercentDialog by rememberSaveable { mutableStateOf(false) }
    var showScrobbleDelaySecondsDialog by rememberSaveable { mutableStateOf(false) }

    if (showMinTrackDurationDialog) {
        var tempMinTrackDuration by remember { mutableIntStateOf(minTrackDuration) }
        ScrobbleSliderDialog(
            title = stringResource(R.string.scrobble_min_track_duration),
            formattedValue = makeTimeString((tempMinTrackDuration * 1000).toLong()),
            sliderValue = tempMinTrackDuration.toFloat(),
            valueRange = 10f..60f,
            onSliderChange = { tempMinTrackDuration = it.toInt() },
            onReset = { tempMinTrackDuration = LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION },
            onDismiss = { showMinTrackDurationDialog = false },
            onConfirm = {
                onMinTrackDurationChange(tempMinTrackDuration)
                showMinTrackDurationDialog = false
            },
        )
    }

    if (showScrobbleDelayPercentDialog) {
        var tempScrobbleDelayPercent by remember { mutableFloatStateOf(scrobbleDelayPercent) }
        ScrobbleSliderDialog(
            title = stringResource(R.string.scrobble_delay_percent),
            formattedValue = stringResource(
                R.string.sensitivity_percentage,
                (tempScrobbleDelayPercent * 100).roundToInt(),
            ),
            sliderValue = tempScrobbleDelayPercent,
            valueRange = 0.3f..0.95f,
            onSliderChange = { tempScrobbleDelayPercent = it },
            onReset = { tempScrobbleDelayPercent = LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT },
            onDismiss = { showScrobbleDelayPercentDialog = false },
            onConfirm = {
                onScrobbleDelayPercentChange(tempScrobbleDelayPercent)
                showScrobbleDelayPercentDialog = false
            },
        )
    }

    if (showScrobbleDelaySecondsDialog) {
        var tempScrobbleDelaySeconds by remember { mutableIntStateOf(scrobbleDelaySeconds) }
        ScrobbleSliderDialog(
            title = stringResource(R.string.scrobble_delay_minutes),
            formattedValue = makeTimeString((tempScrobbleDelaySeconds * 1000).toLong()),
            sliderValue = tempScrobbleDelaySeconds.toFloat(),
            valueRange = 30f..360f,
            onSliderChange = { tempScrobbleDelaySeconds = it.toInt() },
            onReset = { tempScrobbleDelaySeconds = LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS },
            onDismiss = { showScrobbleDelaySecondsDialog = false },
            onConfirm = {
                onScrobbleDelaySecondsChange(tempScrobbleDelaySeconds)
                showScrobbleDelaySecondsDialog = false
            },
        )
    }

    Material3SettingsGroup(
        title = stringResource(R.string.scrobbling_configuration),
        items = listOf(
            Material3SettingsItem(
                title = { Text(stringResource(R.string.scrobble_min_track_duration)) },
                description = { Text(makeTimeString((minTrackDuration * 1000).toLong())) },
                onClick = { showMinTrackDurationDialog = true },
                icon = painterResource(R.drawable.timer),
            ),
            Material3SettingsItem(
                title = { Text(stringResource(R.string.scrobble_delay_percent)) },
                description = {
                    Text(
                        stringResource(
                            R.string.sensitivity_percentage,
                            (scrobbleDelayPercent * 100).roundToInt(),
                        ),
                    )
                },
                onClick = { showScrobbleDelayPercentDialog = true },
                icon = painterResource(R.drawable.timer),
            ),
            Material3SettingsItem(
                title = { Text(stringResource(R.string.scrobble_delay_minutes)) },
                description = { Text(makeTimeString((scrobbleDelaySeconds * 1000).toLong())) },
                onClick = { showScrobbleDelaySecondsDialog = true },
                icon = painterResource(R.drawable.timer),
            ),
        ),
    )
}

@Composable
private fun ScrobbleSliderDialog(
    title: String,
    formattedValue: String,
    sliderValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onSliderChange: (Float) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    DefaultDialog(
        onDismiss = onDismiss,
        buttons = {
            TextButton(onClick = onReset) {
                Text(stringResource(R.string.reset))
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
            TextButton(onClick = onConfirm) {
                Text(stringResource(android.R.string.ok))
            }
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            Text(
                text = formattedValue,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            Slider(
                value = sliderValue,
                onValueChange = onSliderChange,
                valueRange = valueRange,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
