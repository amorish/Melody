/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.pages.MoodAndGenres
import com.metrolist.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

@HiltViewModel
class MoodAndGenresViewModel
@Inject
constructor() : ViewModel() {
    val moodAndGenres = MutableStateFlow<List<MoodAndGenres>?>(null)
    val categoryThumbnails = MutableStateFlow<Map<String, String>>(emptyMap())

    companion object {
        fun categoryKey(endpoint: BrowseEndpoint): String =
            "${endpoint.browseId}|${endpoint.params.orEmpty()}"
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            launch { loadFeaturedCardThumbnails() }

            YouTube
                .moodAndGenres()
                .onSuccess { sections ->
                    moodAndGenres.value = sections
                    loadCategoryThumbnails(sections)
                }.onFailure {
                    reportException(it)
                }
        }
    }

    private suspend fun loadFeaturedCardThumbnails() = coroutineScope {
        launch {
            YouTube.newReleaseAlbums().onSuccess { albums ->
                albums.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail?.let { thumb ->
                    categoryThumbnails.update { it + ("new_release" to thumb) }
                }
            }
        }
        launch {
            val chartsThumb = YouTube.getChartsPage().getOrNull()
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

    private suspend fun loadCategoryThumbnails(sections: List<MoodAndGenres>) {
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
