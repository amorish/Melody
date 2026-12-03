package com.metrolist.listenbrainz

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenBrainzResponseTest {

    @Test
    fun `parseValidationResponse handles valid and invalid tokens`() {
        val valid = ListenBrainz.parseValidationResponse(
            """
            {
              "code": 200,
              "message": "Token valid.",
              "valid": true,
              "user_name": "melody_listener"
            }
            """.trimIndent(),
        )
        assertTrue(valid.valid)
        assertEquals("melody_listener", valid.userName)

        val invalid = ListenBrainz.parseValidationResponse(
            """
            {
              "code": 200,
              "message": "Token invalid.",
              "valid": false
            }
            """.trimIndent(),
        )
        assertFalse(invalid.valid)
        assertNull(invalid.userName)
    }

    @Test
    fun `buildSubmitListenJson formats playing_now without listened_at and single with timestamp`() {
        val nowPlaying = ListenBrainz.buildSubmitListenJson(
            listenType = "playing_now",
            timestamp = null,
            artist = "The Midnight",
            track = "Sunset",
            album = "Endless Summer",
            duration = 276,
        )
        assertEquals("playing_now", nowPlaying["listen_type"]?.jsonPrimitive?.content)
        val nowItem = nowPlaying["payload"]?.jsonArray?.first()?.jsonObject
        assertFalse(nowItem!!.containsKey("listened_at"))
        val meta = nowItem["track_metadata"]?.jsonObject
        assertEquals("The Midnight", meta?.get("artist_name")?.jsonPrimitive?.content)
        assertEquals("Sunset", meta?.get("track_name")?.jsonPrimitive?.content)
        assertEquals("Endless Summer", meta?.get("release_name")?.jsonPrimitive?.content)
        val info = meta?.get("additional_info")?.jsonObject
        assertEquals("276", info?.get("duration")?.jsonPrimitive?.content)
        assertEquals("276000", info?.get("duration_ms")?.jsonPrimitive?.content)

        val single = ListenBrainz.buildSubmitListenJson(
            listenType = "single",
            timestamp = 1700000000L,
            artist = "The Midnight",
            track = "Sunset",
            album = null,
            duration = null,
        )
        val singleItem = single["payload"]?.jsonArray?.first()?.jsonObject
        assertEquals("1700000000", singleItem?.get("listened_at")?.jsonPrimitive?.content)
        assertFalse(singleItem!!["track_metadata"]!!.jsonObject.containsKey("release_name"))
    }

    @Test
    fun `stats parsers parse artists recordings releases recent listens and cover art urls`() {
        val artistsRoot = Json.parseToJsonElement(
            """
            {
              "payload": {
                "total_artist_count": 42,
                "artists": [
                  {
                    "artist_name": "Daft Punk",
                    "artist_mbid": "056e4f3e-d505-4dad-8ec1-d04f521cbb56",
                    "listen_count": 120
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject
        val artistsPage = ListenBrainz.parseTopArtists(artistsRoot)
        assertEquals(42L, artistsPage.totalCount)
        assertEquals("Daft Punk", artistsPage.items.single().name)
        assertEquals(120L, artistsPage.items.single().listenCount)

        val tracksRoot = Json.parseToJsonElement(
            """
            {
              "payload": {
                "total_recording_count": 100,
                "recordings": [
                  {
                    "track_name": "Starlight",
                    "artist_name": "Muse",
                    "release_name": "Black Holes and Revelations",
                    "listen_count": 35,
                    "caa_id": 123456,
                    "caa_release_mbid": "rel-mbid-1",
                    "release_mbid": "rel-mbid-1"
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject
        val tracksPage = ListenBrainz.parseTopTracks(tracksRoot)
        assertEquals(100L, tracksPage.totalCount)
        assertEquals(
            "https://coverartarchive.org/release/rel-mbid-1/123456-250.jpg",
            tracksPage.items.single().imageUrl,
        )

        val releasesRoot = Json.parseToJsonElement(
            """
            {
              "payload": {
                "total_release_count": 18,
                "releases": [
                  {
                    "release_name": "After Hours",
                    "artist_name": "The Weeknd",
                    "listen_count": 64,
                    "release_mbid": "19e4f6cc-ca0c-4897-8dfc-a36914b7f998"
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject
        val releasesPage = ListenBrainz.parseTopReleases(releasesRoot)
        assertEquals(18L, releasesPage.totalCount)
        assertEquals(
            "https://coverartarchive.org/release/19e4f6cc-ca0c-4897-8dfc-a36914b7f998/front-250",
            releasesPage.items.single().imageUrl,
        )

        val recentRoot = Json.parseToJsonElement(
            """
            {
              "payload": {
                "listens": [
                  {
                    "listened_at": 1700000100,
                    "track_metadata": {
                      "artist_name": "Royksopp",
                      "track_name": "Some Resolve",
                      "release_name": "Profound Mysteries II",
                      "mbid_mapping": {
                        "caa_id": 829521842,
                        "caa_release_mbid": "76df3287-6cda-33eb-8e9a-044b5e15ffdd"
                      }
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject
        val recent = ListenBrainz.parseRecentListens(recentRoot)
        assertEquals(1, recent.size)
        assertEquals("Some Resolve", recent.single().trackName)
        assertEquals(
            "https://coverartarchive.org/release/76df3287-6cda-33eb-8e9a-044b5e15ffdd/829521842-250.jpg",
            recent.single().imageUrl,
        )
    }

    @Test
    fun `normalizeBaseUrl resolves default web host and custom servers`() {
        assertEquals(ListenBrainz.DEFAULT_BASE_URL, ListenBrainz.normalizeBaseUrl(""))
        assertEquals(ListenBrainz.DEFAULT_BASE_URL, ListenBrainz.normalizeBaseUrl("https://listenbrainz.org/"))
        assertEquals("https://maloja.example.com", ListenBrainz.normalizeBaseUrl("maloja.example.com/"))
    }
}
