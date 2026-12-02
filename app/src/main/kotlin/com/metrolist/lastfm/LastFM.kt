package com.metrolist.lastfm

import com.metrolist.lastfm.models.Authentication
import com.metrolist.lastfm.models.TokenResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.*
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import java.security.MessageDigest
import kotlinx.serialization.json.jsonObject

enum class LastFmPeriod(val apiValue: String) {
    WEEK_1("7day"),
    MONTH_1("1month"),
    MONTH_3("3month"),
    MONTH_6("6month"),
    YEAR_1("12month"),
    ALL("overall"),
}

data class LastFmUserSummary(
    val name: String,
    val playcount: Long,
    val artistCount: Long?,
    val imageUrl: String?,
    val url: String?,
)

data class LastFmChartArtist(
    val name: String,
    val playcount: Long,
    val imageUrl: String?,
    val url: String?,
)

data class LastFmChartTrack(
    val name: String,
    val artistName: String,
    val playcount: Long,
    val imageUrl: String?,
    val url: String?,
)

data class LastFmChartAlbum(
    val name: String,
    val artistName: String,
    val playcount: Long,
    val imageUrl: String?,
    val url: String?,
)

object LastFM {
    var sessionKey: String? = null

    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }

    private val client by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(json)
            }
            defaultRequest { url("https://ws.audioscrobbler.com/2.0/") }
            expectSuccess = false
        }
    }

    private fun Map<String, String>.apiSig(secret: String): String {
        val sorted = toSortedMap()
        val toHash = sorted.entries.joinToString("") { it.key + it.value } + secret
        val digest = MessageDigest.getInstance("MD5").digest(toHash.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun HttpRequestBuilder.lastfmParams(
        method: String,
        apiKey: String,
        secret: String,
        sessionKey: String? = null,
        extra: Map<String, String> = emptyMap(),
        format: String = "json"
    ) {
        contentType(ContentType.Application.FormUrlEncoded)
        userAgent("Melody (https://github.com/amorish/Melody)")
        val paramsForSig = mutableMapOf(
            "method" to method,
            "api_key" to apiKey
        ).apply {
            sessionKey?.let { put("sk", it) }
            putAll(extra)
        }
        val apiSig = paramsForSig.apiSig(secret)
        setBody(FormDataContent(Parameters.build {
            paramsForSig.forEach { (k, v) -> append(k, v) }
            append("api_sig", apiSig)
            append("format", format)
        }))
    }

    private fun requireCredentials() {
        if (!isInitialized()) {
            throw LastFmException(10, "Last.fm API credentials are not configured")
        }
    }

    private fun requireSessionKey(): String =
        sessionKey?.takeIf { it.isNotBlank() }
            ?: throw LastFmException(9, "Last.fm session key is missing")

    // OAuth methods (kept for backward compatibility)
    suspend fun getToken() = runCatching {
        requireCredentials()
        client.post {
            lastfmParams(
                method = "auth.getToken",
                apiKey = API_KEY,
                secret = SECRET
            )
        }.body<TokenResponse>()
    }

    suspend fun getSession(token: String) = runCatching {
        requireCredentials()
        client.post {
            lastfmParams(
                method = "auth.getSession",
                apiKey = API_KEY,
                secret = SECRET,
                extra = mapOf("token" to token)
            )
        }.body<Authentication>()
    }

    // Mobile session authentication
    suspend fun getMobileSession(username: String, password: String) = runCatching {
        requireCredentials()
        val response = client.post {
            lastfmParams(
                method = "auth.getMobileSession",
                apiKey = API_KEY,
                secret = SECRET,
                extra = mapOf("username" to username, "password" to password)
            )
            parameter("format", "json")
        }

        val responseText = response.bodyAsText()
        validateLastFmResponse(
            method = "auth.getMobileSession",
            responseText = responseText,
            statusCode = response.status.value,
        )
        json.decodeFromString<Authentication>(responseText)
    }

    class LastFmException(val code: Int, override val message: String) : Exception(message) {
        override fun toString(): String = "LastFmException(code=$code, message=$message)"
    }

    class LastFmIgnoredException(
        val method: String,
        val ignoredCode: Int,
        override val message: String
    ) : Exception(message) {
        override fun toString(): String =
            "LastFmIgnoredException(method=$method, ignoredCode=$ignoredCode, message=$message)"
    }

    suspend fun updateNowPlaying(
        artist: String, track: String,
        album: String? = null, trackNumber: Int? = null, duration: Int? = null
    ) = runCatching {
        requireCredentials()
        val currentSession = requireSessionKey()
        val response = client.post {
            lastfmParams(
                method = "track.updateNowPlaying",
                apiKey = API_KEY,
                secret = SECRET,
                sessionKey = currentSession,
                extra = buildMap {
                    put("artist", artist)
                    put("track", track)
                    album?.let { put("album", it) }
                    trackNumber?.let { put("trackNumber", it.toString()) }
                    duration?.let { put("duration", it.toString()) }
                }
            )
            parameter("format", "json")
        }
        validateLastFmResponse(
            method = "track.updateNowPlaying",
            responseText = response.bodyAsText(),
            statusCode = response.status.value,
        )
    }

    suspend fun scrobble(
        artist: String, track: String, timestamp: Long,
        album: String? = null, trackNumber: Int? = null, duration: Int? = null
    ) = runCatching {
        requireCredentials()
        val currentSession = requireSessionKey()
        val response = client.post {
            lastfmParams(
                method = "track.scrobble",
                apiKey = API_KEY,
                secret = SECRET,
                sessionKey = currentSession,
                extra = buildMap {
                    put("artist[0]", artist)
                    put("track[0]", track)
                    put("timestamp[0]", timestamp.toString())
                    album?.let { put("album[0]", it) }
                    trackNumber?.let { put("trackNumber[0]", it.toString()) }
                    duration?.let { put("duration[0]", it.toString()) }
                }
            )
            parameter("format", "json")
        }
        validateLastFmResponse(
            method = "track.scrobble",
            responseText = response.bodyAsText(),
            statusCode = response.status.value,
        )
    }

    suspend fun setLoveStatus(
        artist: String, track: String, love: Boolean
    ) = runCatching {
        requireCredentials()
        val currentSession = requireSessionKey()
        val method = if (love) "track.love" else "track.unlove"
        val response = client.post {
            lastfmParams(
                method = method,
                apiKey = API_KEY,
                secret = SECRET,
                sessionKey = currentSession,
                extra = buildMap {
                    put("artist", artist)
                    put("track", track)
                }
            )
            parameter("format", "json")
        }
        validateLastFmResponse(
            method = method,
            responseText = response.bodyAsText(),
            statusCode = response.status.value,
        )
    }

    private suspend fun readGet(
        method: String,
        extra: Map<String, String> = emptyMap(),
    ): JsonObject {
        requireCredentials()
        val response = client.get("") {
            userAgent("Melody (https://github.com/amorish/Melody)")
            parameter("method", method)
            parameter("api_key", API_KEY)
            parameter("format", "json")
            extra.forEach { (k, v) -> parameter(k, v) }
        }
        val body = response.bodyAsText()
        validateLastFmResponse(
            method = method,
            responseText = body,
            statusCode = response.status.value,
        )
        return json.parseToJsonElement(body).jsonObject
    }

    suspend fun getUserInfo(username: String): Result<LastFmUserSummary> =
        runCatching {
            val root = readGet("user.getInfo", mapOf("user" to username))
            parseUserSummary(root)
        }

    suspend fun getUserTopArtists(
        username: String,
        period: LastFmPeriod = LastFmPeriod.MONTH_1,
        limit: Int = 20,
    ): Result<List<LastFmChartArtist>> =
        runCatching {
            val root = readGet(
                "user.getTopArtists",
                mapOf("user" to username, "period" to period.apiValue, "limit" to limit.toString()),
            )
            parseTopArtists(root, rootKey = "topartists")
        }

    suspend fun getUserTopTracks(
        username: String,
        period: LastFmPeriod = LastFmPeriod.MONTH_1,
        limit: Int = 20,
    ): Result<List<LastFmChartTrack>> =
        runCatching {
            val root = readGet(
                "user.getTopTracks",
                mapOf("user" to username, "period" to period.apiValue, "limit" to limit.toString()),
            )
            parseTopTracks(root, rootKey = "toptracks")
        }

    suspend fun getUserTopAlbums(
        username: String,
        period: LastFmPeriod = LastFmPeriod.MONTH_1,
        limit: Int = 20,
    ): Result<List<LastFmChartAlbum>> =
        runCatching {
            val root = readGet(
                "user.getTopAlbums",
                mapOf("user" to username, "period" to period.apiValue, "limit" to limit.toString()),
            )
            parseTopAlbums(root)
        }

    suspend fun getGlobalTopArtists(limit: Int = 20): Result<List<LastFmChartArtist>> =
        runCatching {
            val root = readGet("chart.getTopArtists", mapOf("limit" to limit.toString()))
            parseTopArtists(root, rootKey = "artists")
        }

    suspend fun getGlobalTopTracks(limit: Int = 20): Result<List<LastFmChartTrack>> =
        runCatching {
            val root = readGet("chart.getTopTracks", mapOf("limit" to limit.toString()))
            parseTopTracks(root, rootKey = "tracks")
        }

    internal fun parseUserSummary(root: JsonObject): LastFmUserSummary {
        val user = root["user"]?.jsonObjectOrNull()
            ?: throw LastFmException(-1, "Missing user payload")
        return LastFmUserSummary(
            name = user.stringValue("name").orEmpty(),
            playcount = user.longValue("playcount") ?: 0L,
            artistCount = user.longValue("artist_count"),
            imageUrl = user["image"]?.extractLargestImageUrl(),
            url = user.stringValue("url"),
        )
    }

    internal fun parseTopArtists(
        root: JsonObject,
        rootKey: String = "topartists",
    ): List<LastFmChartArtist> =
        root[rootKey]
            ?.jsonObjectOrNull()
            ?.get("artist")
            ?.asIterable()
            ?.mapNotNull { elem ->
                val obj = elem.jsonObjectOrNull() ?: return@mapNotNull null
                val name = obj.stringValue("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                LastFmChartArtist(
                    name = name,
                    playcount = obj.longValue("playcount") ?: obj.longValue("listeners") ?: 0L,
                    imageUrl = obj["image"]?.extractLargestImageUrl(),
                    url = obj.stringValue("url"),
                )
            }.orEmpty()

    internal fun parseTopTracks(
        root: JsonObject,
        rootKey: String = "toptracks",
    ): List<LastFmChartTrack> =
        root[rootKey]
            ?.jsonObjectOrNull()
            ?.get("track")
            ?.asIterable()
            ?.mapNotNull { elem ->
                val obj = elem.jsonObjectOrNull() ?: return@mapNotNull null
                val name = obj.stringValue("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val artistName = obj["artist"]?.extractArtistName().orEmpty()
                LastFmChartTrack(
                    name = name,
                    artistName = artistName,
                    playcount = obj.longValue("playcount") ?: obj.longValue("listeners") ?: 0L,
                    imageUrl = obj["image"]?.extractLargestImageUrl(),
                    url = obj.stringValue("url"),
                )
            }.orEmpty()

    internal fun parseTopAlbums(root: JsonObject): List<LastFmChartAlbum> =
        root["topalbums"]
            ?.jsonObjectOrNull()
            ?.get("album")
            ?.asIterable()
            ?.mapNotNull { elem ->
                val obj = elem.jsonObjectOrNull() ?: return@mapNotNull null
                val name = obj.stringValue("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val artistName = obj["artist"]?.extractArtistName().orEmpty()
                LastFmChartAlbum(
                    name = name,
                    artistName = artistName,
                    playcount = obj.longValue("playcount") ?: 0L,
                    imageUrl = obj["image"]?.extractLargestImageUrl(),
                    url = obj.stringValue("url"),
                )
            }.orEmpty()

    // API keys passed from the app module (loaded from BuildConfig or user DataStore preferences)
    private var API_KEY = ""
    private var SECRET = ""

    /**
     * Initialize LastFM with API credentials
     * @param apiKey LastFM API key
     * @param secret LastFM secret key
     */
    fun initialize(apiKey: String, secret: String) {
        API_KEY = apiKey.trim()
        SECRET = secret.trim()
    }

    fun isInitialized(): Boolean = API_KEY.isNotEmpty() && SECRET.isNotEmpty()

    internal fun validateLastFmResponse(
        method: String,
        responseText: String,
        statusCode: Int = 200
    ) {
        val root = runCatching { json.parseToJsonElement(responseText).jsonObject }
            .getOrElse {
                if (statusCode !in 200..299) {
                    throw LastFmException(statusCode, "Last.fm $method failed with HTTP $statusCode")
                }
                throw LastFmException(-1, "Last.fm $method returned an invalid response")
            }

        root.intValue("error")?.let { code ->
            throw LastFmException(code, root.stringValue("message") ?: "Last.fm $method failed")
        }

        if (statusCode !in 200..299) {
            throw LastFmException(statusCode, "Last.fm $method failed with HTTP $statusCode")
        }

        when (method) {
            "track.scrobble" -> {
                val scrobbles = root["scrobbles"]?.jsonObjectOrNull()
                    ?: throw LastFmException(-1, "Last.fm $method returned an invalid response")
                validateScrobbleResult(scrobbles)
            }

            "track.updateNowPlaying" -> {
                val nowPlaying = root["nowplaying"]?.jsonObjectOrNull()
                    ?: throw LastFmException(-1, "Last.fm $method returned an invalid response")
                nowPlaying.findIgnoredMessage()?.throwIfIgnored(method)
            }
        }
    }

    private fun validateScrobbleResult(scrobbles: JsonObject) {
        val ignoredCount = scrobbles["@attr"]
            ?.jsonObjectOrNull()
            ?.intValue("ignored")
            ?: 0

        val ignoredMessage = scrobbles["scrobble"]
            ?.asIterable()
            ?.mapNotNull { it.jsonObjectOrNull()?.findIgnoredMessage() }
            ?.firstOrNull { it.code != 0 }

        if (ignoredCount > 0) {
            (ignoredMessage ?: IgnoredMessage(code = -1, message = "Last.fm ignored the scrobble"))
                .throwIfIgnored("track.scrobble")
        }
    }

    private fun JsonObject.findIgnoredMessage(): IgnoredMessage? {
        val ignoredMessage = this["ignoredMessage"]?.jsonObjectOrNull()
            ?: this["ignoredmessage"]?.jsonObjectOrNull()
            ?: return null

        return IgnoredMessage(
            code = ignoredMessage.intValue("code") ?: 0,
            message = ignoredMessage.stringValue("#text")
                ?: ignoredMessage.stringValue("text")
                ?: ignoredMessage.stringValue("message")
                ?: "Last.fm ignored the request"
        )
    }

    private fun IgnoredMessage.throwIfIgnored(method: String) {
        if (code == 0) return
        throw LastFmIgnoredException(method, code, message.ifBlank { "Last.fm ignored the request" })
    }

    private fun JsonElement.asIterable(): List<JsonElement> =
        runCatching { jsonArray.toList() }.getOrElse { listOf(this) }

    private fun JsonElement.jsonObjectOrNull(): JsonObject? =
        runCatching { jsonObject }.getOrNull()

    private fun JsonObject.stringValue(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.intValue(key: String): Int? =
        stringValue(key)?.toIntOrNull()

    private fun JsonObject.longValue(key: String): Long? =
        stringValue(key)?.toLongOrNull()

    private fun JsonElement.extractArtistName(): String? =
        when (this) {
            is JsonPrimitive -> contentOrNull
            is JsonObject -> stringValue("name") ?: stringValue("#text")
            else -> null
        }

    private fun JsonElement.extractLargestImageUrl(): String? {
        val arr = (this as? JsonArray) ?: return null
        val urls = arr.mapNotNull { item ->
            val obj = item.jsonObjectOrNull() ?: return@mapNotNull null
            val url = obj.stringValue("#text")?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val size = obj.stringValue("size").orEmpty()
            size to url
        }
        return urls.firstOrNull { it.first == "extralarge" }?.second
            ?: urls.firstOrNull { it.first == "large" }?.second
            ?: urls.firstOrNull { it.first == "mega" }?.second
            ?: urls.lastOrNull()?.second
    }

    private data class IgnoredMessage(
        val code: Int,
        val message: String
    )

    const val DEFAULT_SCROBBLE_DELAY_PERCENT = 0.5f
    const val DEFAULT_SCROBBLE_MIN_SONG_DURATION = 30
    const val DEFAULT_SCROBBLE_DELAY_SECONDS = 180
}
