/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.pages.ChartsPage
import com.metrolist.music.constants.EnableSpotifyKey
import com.metrolist.music.constants.SpotifyAccessTokenKey
import com.metrolist.music.constants.UseSpotifyHomeKey
import com.metrolist.music.constants.UseSpotifySearchKey
import com.metrolist.music.ui.component.isDeviceOffline
import com.metrolist.music.ui.component.isOfflineThrowable
import com.metrolist.music.utils.SpotifyTokenManager
import com.metrolist.music.utils.dataStore
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.models.SpotifyPlaylist
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChartsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val _chartsPage = MutableStateFlow<ChartsPage?>(null)
    val chartsPage = _chartsPage.asStateFlow()

    private val _isSpotifyCharts = MutableStateFlow(false)
    val isSpotifyCharts = _isSpotifyCharts.asStateFlow()

    private val _spotifyChartPlaylists = MutableStateFlow<List<SpotifyPlaylist>>(emptyList())
    val spotifyChartPlaylists = _spotifyChartPlaylists.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _isOfflineError = MutableStateFlow(false)
    val isOfflineError = _isOfflineError.asStateFlow()

    fun loadCharts() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _error.value = null
            _isOfflineError.value = false

            val prefs = context.dataStore.data.first()
            val spotifyEnabled = prefs[EnableSpotifyKey] ?: false
            val hasToken = (prefs[SpotifyAccessTokenKey] ?: "").isNotEmpty()
            val useSpotifyBrowse = (prefs[UseSpotifySearchKey] ?: false) || (prefs[UseSpotifyHomeKey] ?: false)
            val spotifyActive = spotifyEnabled && hasToken && useSpotifyBrowse
            _isSpotifyCharts.value = spotifyActive

            if (isDeviceOffline(context)) {
                _isOfflineError.value = true
                _error.value = "offline"
                _isLoading.value = false
                return@launch
            }

            if (spotifyActive) {
                if (!SpotifyTokenManager.ensureAuthenticated()) {
                    _isOfflineError.value = isDeviceOffline(context)
                    _error.value = "auth"
                    _isLoading.value = false
                    return@launch
                }
                Spotify.spotifyChartsPlaylists(limit = 24)
                    .onSuccess { playlists ->
                        _spotifyChartPlaylists.value = playlists
                        if (playlists.isEmpty()) {
                            _error.value = "empty"
                        }
                    }
                    .onFailure { e ->
                        _isOfflineError.value = isDeviceOffline(context) || isOfflineThrowable(e)
                        _error.value = e.message ?: "error"
                    }
                _isLoading.value = false
                return@launch
            }

            YouTube.getChartsPage()
                .onSuccess { page ->
                    _chartsPage.value = page
                }
                .onFailure { e ->
                    _isOfflineError.value = isDeviceOffline(context) || isOfflineThrowable(e)
                    _error.value = e.message ?: "error"
                }

            _isLoading.value = false
        }
    }

    fun loadMore() {
        if (_isSpotifyCharts.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _chartsPage.value?.continuation?.let { continuation ->
                _isLoading.value = true
                YouTube.getChartsPage(continuation)
                    .onSuccess { newPage ->
                        _chartsPage.value = _chartsPage.value?.copy(
                            sections = _chartsPage.value?.sections.orEmpty() + newPage.sections,
                            continuation = newPage.continuation
                        )
                    }
                    .onFailure { e ->
                        _isOfflineError.value = isDeviceOffline(context) || isOfflineThrowable(e)
                        _error.value = e.message ?: "error"
                    }
                _isLoading.value = false
            }
        }
    }
}
