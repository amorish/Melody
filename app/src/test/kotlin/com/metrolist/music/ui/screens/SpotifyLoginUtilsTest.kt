package com.metrolist.music.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyLoginUtilsTest {
    private val sampleDefaultAndroidUa =
        "Mozilla/5.0 (Linux; Android 15; Pixel 8 Build/AP3A.241005.015; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/145.0.7632.120 Mobile Safari/537.36"

    @Test
    fun `buildSpotifyWebViewUserAgent strips wv and Version tokens while keeping Android Chromium UA`() {
        val ua = buildSpotifyWebViewUserAgent(
            sampleDefaultAndroidUa,
            "https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F",
        )
        assertFalse(ua.contains("; wv"))
        assertFalse(ua.contains("Version/4.0"))
        assertTrue(ua.contains("Linux; Android 15; Pixel 8"))
        assertTrue(ua.contains("Chrome/145.0.7632.120"))
        assertTrue(ua.contains("Mobile Safari/537.36"))
    }

    @Test
    fun `buildSpotifyWebViewUserAgent switches to matching-version desktop Chrome UA only for facebook`() {
        val fbUa = buildSpotifyWebViewUserAgent(sampleDefaultAndroidUa, "https://m.facebook.com/login.php")
        assertTrue(fbUa.contains("Windows NT 10.0; Win64; x64"))
        assertTrue(fbUa.contains("Chrome/145.0.7632.120"))

        val googleUa = buildSpotifyWebViewUserAgent(sampleDefaultAndroidUa, "https://accounts.google.com/o/oauth2/v2/auth")
        assertTrue(googleUa.contains("Linux; Android 15"))
        assertFalse(googleUa.contains("Windows NT"))
    }

    @Test
    fun `parseSpotifyCookieInput handles raw token and cookie header formats`() {
        assertEquals("AQB123xyz" to "", parseSpotifyCookieInput("  \"AQB123xyz\"  "))
        assertEquals("AQB123xyz" to "", parseSpotifyCookieInput("sp_dc=AQB123xyz"))
        assertEquals(
            "AQB123xyz" to "KEY999",
            parseSpotifyCookieInput("Cookie: sp_t=ignored; sp_dc=\"AQB123xyz\"; sp_key=KEY999; path=/"),
        )
        assertEquals("" to "", parseSpotifyCookieInput("   "))
        assertEquals("" to "", parseSpotifyCookieInput("sp_t=no_dc_present"))
    }

    @Test
    fun `detectWebViewAuthBlock detects Google and Spotify auth block states`() {
        assertEquals(
            WebAuthBlockReason.GOOGLE_DISALLOWED,
            detectWebViewAuthBlock(
                "https://accounts.google.com/v3/signin/rejected",
                "Couldn't sign you in\nThis browser or app may not be secure. Try using a different browser.",
            ),
        )
        assertEquals(
            WebAuthBlockReason.SPOTIFY_ERROR,
            detectWebViewAuthBlock(
                "https://accounts.spotify.com/en/login",
                "Welcome back\nOops! Something went wrong, please try again or check out our help area",
            ),
        )
        assertNull(
            detectWebViewAuthBlock(
                "https://accounts.spotify.com/en/login",
                "Welcome back Email Continue or Continue with Google",
            ),
        )
        assertNull(
            detectWebViewAuthBlock(
                "https://open.spotify.com/",
                "Oops! Something went wrong",
            ),
        )
    }
}
