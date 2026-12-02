package com.metrolist.spotify.models

import kotlinx.serialization.Serializable

/**
 * Browse category returned by Spotify Web API (`GET /v1/browse/categories`)
 * or mapped from curated Spotify browse categories.
 */
@Serializable
data class SpotifyCategory(
    val id: String = "",
    val name: String = "",
    val icons: List<SpotifyImage> = emptyList(),
)
