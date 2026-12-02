package com.metrolist.spotify

import com.metrolist.spotify.models.SpotifyHomeFeedItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyHomeParserTest {

    @Test
    fun `parseHomeSection extracts title from header fallback and _uri item fallback`() {
        val jsonObj = Json.parseToJsonElement(
            """
            {
              "uri": "spotify:section:abc",
              "data": {
                "__typename": "HomeGenericSectionData",
                "header": {
                  "title": {
                    "transformedLabel": "Throwback"
                  }
                }
              },
              "sectionItems": {
                "totalCount": 1,
                "items": [
                  {
                    "uri": "spotify:playlist:37i9dQZF1DX4o1oenSJRJd",
                    "content": {
                      "__typename": "PlaylistResponseWrapper",
                      "data": {
                        "_uri": "spotify:playlist:37i9dQZF1DX4o1oenSJRJd",
                        "name": "All Out 2000s",
                        "ownerV2": { "data": { "name": "Spotify" } },
                        "images": {
                          "items": [
                            {
                              "sources": [
                                { "url": "https://i.scdn.co/image/small.jpg" },
                                { "url": "https://i.scdn.co/image/large.jpg" }
                              ]
                            }
                          ]
                        }
                      }
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject

        val section = Spotify.parseHomeSection(jsonObj)
        assertNotNull(section)
        assertEquals("Throwback", section!!.title)
        assertEquals(1, section.items.size)

        val item = section.items[0]
        assertTrue(item is SpotifyHomeFeedItem.Playlist)
        val playlist = item as SpotifyHomeFeedItem.Playlist
        assertEquals("37i9dQZF1DX4o1oenSJRJd", playlist.id)
        assertEquals("All Out 2000s", playlist.name)
        assertEquals("Spotify", playlist.ownerName)
        assertEquals("https://i.scdn.co/image/large.jpg", playlist.imageUrl)
    }

    @Test
    fun `parseHomeItem parses direct Album wrapper without ResponseWrapper suffix`() {
        val jsonObj = Json.parseToJsonElement(
            """
            {
              "content": {
                "__typename": "Album",
                "data": {
                  "uri": "spotify:album:4yP0hdKOZPNshxUOjY0cZj",
                  "name": "After Hours",
                  "type": "ALBUM",
                  "artists": {
                    "items": [
                      { "uri": "spotify:artist:1Xyo4u8uXC1ZmMpatF05PJ", "profile": { "name": "The Weeknd" } }
                    ]
                  },
                  "coverArt": {
                    "sources": [
                      { "url": "https://i.scdn.co/image/ah.jpg" }
                    ]
                  }
                }
              }
            }
            """.trimIndent(),
        ).jsonObject

        val parsed = Spotify.parseHomeItem(jsonObj)
        assertTrue(parsed is SpotifyHomeFeedItem.Album)
        val album = parsed as SpotifyHomeFeedItem.Album
        assertEquals("4yP0hdKOZPNshxUOjY0cZj", album.id)
        assertEquals("After Hours", album.name)
        assertEquals("The Weeknd", album.artists.first().name)
        assertEquals("https://i.scdn.co/image/ah.jpg", album.imageUrl)
    }
}
