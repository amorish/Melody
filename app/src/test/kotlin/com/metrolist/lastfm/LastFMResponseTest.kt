package com.metrolist.lastfm

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class LastFMResponseTest {

    @Test
    fun `accepted scrobble response is successful`() {
        LastFM.validateLastFmResponse(
            method = "track.scrobble",
            responseText = """
                {
                  "scrobbles": {
                    "scrobble": {
                      "track": { "#text": "Test Track", "corrected": "0" },
                      "artist": { "#text": "Test Artist", "corrected": "0" },
                      "timestamp": "1287140447",
                      "ignoredMessage": { "#text": "", "code": "0" }
                    },
                    "@attr": { "accepted": "1", "ignored": "0" }
                  }
                }
            """.trimIndent(),
        )
    }

    @Test
    fun `ignored scrobble response fails with ignored code`() {
        try {
            LastFM.validateLastFmResponse(
                method = "track.scrobble",
                responseText = """
                    {
                      "scrobbles": {
                        "scrobble": {
                          "track": { "#text": "Test Track", "corrected": "0" },
                          "artist": { "#text": "Unknown Artist", "corrected": "0" },
                          "timestamp": "1288728940",
                          "ignoredMessage": {
                            "#text": "Artist name failed filter: Unknown Artist",
                            "code": "1"
                          }
                        },
                        "@attr": { "accepted": "0", "ignored": "1" }
                      }
                    }
                """.trimIndent(),
            )
            fail("Expected LastFmIgnoredException")
        } catch (e: LastFM.LastFmIgnoredException) {
            assertEquals("track.scrobble", e.method)
            assertEquals(1, e.ignoredCode)
            assertEquals("Artist name failed filter: Unknown Artist", e.message)
        }
    }

    @Test
    fun `ignored now playing response fails with ignored code`() {
        try {
            LastFM.validateLastFmResponse(
                method = "track.updateNowPlaying",
                responseText = """
                    {
                      "nowplaying": {
                        "track": { "#text": "Test Track", "corrected": "0" },
                        "artist": { "#text": "Unknown Artist", "corrected": "0" },
                        "ignoredMessage": {
                          "#text": "Artist name failed filter: Unknown Artist",
                          "code": "1"
                        }
                      }
                    }
                """.trimIndent(),
            )
            fail("Expected LastFmIgnoredException")
        } catch (e: LastFM.LastFmIgnoredException) {
            assertEquals("track.updateNowPlaying", e.method)
            assertEquals(1, e.ignoredCode)
            assertEquals("Artist name failed filter: Unknown Artist", e.message)
        }
    }

    @Test
    fun `api error response fails with LastFmException`() {
        try {
            LastFM.validateLastFmResponse(
                method = "track.scrobble",
                responseText = """{"error": 9, "message": "Invalid session key"}""",
                statusCode = 403,
            )
            fail("Expected LastFmException")
        } catch (e: LastFM.LastFmException) {
            assertEquals(9, e.code)
            assertEquals("Invalid session key", e.message)
        }
    }

    @Test
    fun `parseUserSummary parses profile scrobble count and extralarge image`() {
        val root = Json.parseToJsonElement(
            """
            {
              "user": {
                "name": "morish",
                "playcount": "18420",
                "artist_count": "612",
                "url": "https://www.last.fm/user/morish",
                "image": [
                  { "size": "small", "#text": "https://img/s.png" },
                  { "size": "extralarge", "#text": "https://img/xl.png" }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject

        val summary = LastFM.parseUserSummary(root)
        assertEquals("morish", summary.name)
        assertEquals(18420L, summary.playcount)
        assertEquals(612L, summary.artistCount)
        assertEquals("https://img/xl.png", summary.imageUrl)
        assertEquals("https://www.last.fm/user/morish", summary.url)
    }

    @Test
    fun `parseTopArtists and parseTopTracks support user and global chart roots`() {
        val topArtistsRoot = Json.parseToJsonElement(
            """
            {
              "topartists": {
                "artist": [
                  {
                    "name": "The Weeknd",
                    "playcount": "450",
                    "image": [{ "size": "large", "#text": "https://img/weeknd.png" }]
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject
        val chartArtistsRoot = Json.parseToJsonElement(
            """
            {
              "artists": {
                "artist": [
                  { "name": "Taylor Swift", "listeners": "2000000" }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject

        val userArtists = LastFM.parseTopArtists(topArtistsRoot, rootKey = "topartists")
        assertEquals(1, userArtists.size)
        assertEquals("The Weeknd", userArtists[0].name)
        assertEquals(450L, userArtists[0].playcount)
        assertEquals("https://img/weeknd.png", userArtists[0].imageUrl)

        val globalArtists = LastFM.parseTopArtists(chartArtistsRoot, rootKey = "artists")
        assertEquals("Taylor Swift", globalArtists[0].name)
        assertEquals(2000000L, globalArtists[0].playcount)

        val tracksRoot = Json.parseToJsonElement(
            """
            {
              "toptracks": {
                "track": [
                  {
                    "name": "Blinding Lights",
                    "playcount": "92",
                    "artist": { "name": "The Weeknd" },
                    "image": [{ "size": "extralarge", "#text": "https://img/bl.png" }]
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject
        val parsedTracks = LastFM.parseTopTracks(tracksRoot, rootKey = "toptracks")
        assertEquals(1, parsedTracks.size)
        assertEquals("Blinding Lights", parsedTracks[0].name)
        assertEquals("The Weeknd", parsedTracks[0].artistName)
        assertEquals(92L, parsedTracks[0].playcount)
    }

    @Test
    fun `parseTopAlbums extracts album artist and playcount`() {
        val albumsRoot = Json.parseToJsonElement(
            """
            {
              "topalbums": {
                "album": [
                  {
                    "name": "After Hours",
                    "playcount": "180",
                    "artist": { "#text": "The Weeknd" },
                    "image": [{ "size": "extralarge", "#text": "https://img/ah.png" }]
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject

        val albums = LastFM.parseTopAlbums(albumsRoot)
        assertEquals(1, albums.size)
        assertEquals("After Hours", albums[0].name)
        assertEquals("The Weeknd", albums[0].artistName)
        assertEquals(180L, albums[0].playcount)
        assertEquals("https://img/ah.png", albums[0].imageUrl)
    }
}
