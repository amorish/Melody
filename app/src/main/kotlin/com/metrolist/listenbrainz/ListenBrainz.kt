package com.metrolist.listenbrainz

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.http.takeFrom
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.net.URI

enum class ListenBrainzRange(val apiValue: String) {
    WEEK("this_week"),
    MONTH("this_month"),
    QUARTER("quarter"),
    HALF_YEAR("half_yearly"),
    YEAR("this_year"),
    ALL("all_time"),
}

data class ListenBrainzUserValidation(
    val valid: Boolean,
    val userName: String?,
    val code: Int,
    val message: String,
)

data class ListenBrainzChartArtist(
    val name: String,
    val listenCount: Long,
    val mbid: String?,
)

data class ListenBrainzChartTrack(
    val name: String,
    val artistName: String,
    val releaseName: String?,
    val listenCount: Long,
    val imageUrl: String?,
    val recordingMbid: String?,
    val releaseMbid: String?,
)

data class ListenBrainzChartRelease(
    val name: String,
    val artistName: String,
    val listenCount: Long,
    val imageUrl: String?,
    val releaseMbid: String?,
)

data class ListenBrainzRecentListen(
    val trackName: String,
    val artistName: String,
    val releaseName: String?,
    val listenedAt: Long,
    val imageUrl: String?,
)

data class ListenBrainzStatsPage<T>(
    val items: List<T>,
    val totalCount: Long?,
)

object ListenBrainz {
    const val DEFAULT_BASE_URL = "https://api.listenbrainz.org"
    private const val USER_AGENT = "Melody (https://github.com/amorish/Melody)"
    private const val CAA_BASE_URL = "https://coverartarchive.org/release"

    @Volatile
    var userToken: String? = null

    @Volatile
    var baseUrl: String = DEFAULT_BASE_URL

    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }

    private val client by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(json)
            }
            expectSuccess = false
        }
    }

    class ListenBrainzException(
        val statusCode: Int,
        override val message: String,
    ) : Exception(message) {
        override fun toString(): String = "ListenBrainzException(statusCode=$statusCode, message=$message)"
    }

    internal fun normalizeBaseUrl(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty().trimEnd('/')
        if (trimmed.isEmpty()) return DEFAULT_BASE_URL
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            if (uri.host.equals("listenbrainz.org", ignoreCase = true)) {
                DEFAULT_BASE_URL
            } else {
                withScheme
            }
        }.getOrDefault(withScheme)
    }

    private fun requireToken(): String =
        userToken?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw ListenBrainzException(401, "ListenBrainz user token is missing")

    suspend fun validateToken(
        token: String,
        instanceUrl: String = baseUrl,
    ): Result<ListenBrainzUserValidation> =
        runCatching {
            val trimmedToken = token.trim()
            if (trimmedToken.isEmpty()) {
                throw ListenBrainzException(401, "ListenBrainz user token is missing")
            }
            val resolvedBase = normalizeBaseUrl(instanceUrl)
            val response = client.get {
                url {
                    takeFrom(resolvedBase)
                    appendPathSegments("1", "validate-token")
                }
                header(HttpHeaders.Authorization, "Token $trimmedToken")
                header(HttpHeaders.UserAgent, USER_AGENT)
            }
            val body = response.bodyAsText()
            if (response.status.value !in 200..299) {
                throw ListenBrainzException(
                    response.status.value,
                    extractErrorMessage(body) ?: "ListenBrainz validate-token failed with HTTP ${response.status.value}",
                )
            }
            parseValidationResponse(body)
        }

    suspend fun updateNowPlaying(
        artist: String,
        track: String,
        album: String? = null,
        duration: Int? = null,
    ): Result<Unit> =
        submitListenPayload(
            listenType = "playing_now",
            timestamp = null,
            artist = artist,
            track = track,
            album = album,
            duration = duration,
        )

    suspend fun scrobble(
        artist: String,
        track: String,
        timestamp: Long,
        album: String? = null,
        duration: Int? = null,
    ): Result<Unit> =
        submitListenPayload(
            listenType = "single",
            timestamp = timestamp,
            artist = artist,
            track = track,
            album = album,
            duration = duration,
        )

    private suspend fun submitListenPayload(
        listenType: String,
        timestamp: Long?,
        artist: String,
        track: String,
        album: String?,
        duration: Int?,
    ): Result<Unit> =
        runCatching {
            val token = requireToken()
            val cleanArtist = artist.trim()
            val cleanTrack = track.trim()
            if (cleanArtist.isEmpty() || cleanTrack.isEmpty()) {
                throw ListenBrainzException(400, "Artist and track name are required")
            }
            val bodyObject = buildSubmitListenJson(
                listenType = listenType,
                timestamp = timestamp,
                artist = cleanArtist,
                track = cleanTrack,
                album = album,
                duration = duration,
            )
            val resolvedBase = normalizeBaseUrl(baseUrl)
            val response = client.post {
                url {
                    takeFrom(resolvedBase)
                    appendPathSegments("1", "submit-listens")
                }
                header(HttpHeaders.Authorization, "Token $token")
                header(HttpHeaders.UserAgent, USER_AGENT)
                contentType(ContentType.Application.Json)
                setBody(bodyObject.toString())
            }
            val responseText = response.bodyAsText()
            validateSubmitResponse(response.status.value, responseText)
        }

    suspend fun getUserListenCount(
        username: String,
        instanceUrl: String = baseUrl,
    ): Result<Long> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "user", username.trim(), "listen-count"),
                instanceUrl = instanceUrl,
                token = userToken,
            ) ?: return@runCatching 0L
            parseListenCount(root)
        }

    suspend fun getUserRecentListens(
        username: String,
        count: Int = 15,
        instanceUrl: String = baseUrl,
    ): Result<List<ListenBrainzRecentListen>> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "user", username.trim(), "listens"),
                queryParams = mapOf("count" to count.toString()),
                instanceUrl = instanceUrl,
                token = userToken,
            ) ?: return@runCatching emptyList()
            parseRecentListens(root)
        }

    suspend fun getUserTopArtists(
        username: String,
        range: ListenBrainzRange = ListenBrainzRange.MONTH,
        count: Int = 15,
        instanceUrl: String = baseUrl,
    ): Result<ListenBrainzStatsPage<ListenBrainzChartArtist>> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "stats", "user", username.trim(), "artists"),
                queryParams = mapOf("range" to range.apiValue, "count" to count.toString()),
                instanceUrl = instanceUrl,
                token = userToken,
            ) ?: return@runCatching ListenBrainzStatsPage(emptyList(), null)
            parseTopArtists(root)
        }

    suspend fun getUserTopTracks(
        username: String,
        range: ListenBrainzRange = ListenBrainzRange.MONTH,
        count: Int = 15,
        instanceUrl: String = baseUrl,
    ): Result<ListenBrainzStatsPage<ListenBrainzChartTrack>> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "stats", "user", username.trim(), "recordings"),
                queryParams = mapOf("range" to range.apiValue, "count" to count.toString()),
                instanceUrl = instanceUrl,
                token = userToken,
            ) ?: return@runCatching ListenBrainzStatsPage(emptyList(), null)
            parseTopTracks(root)
        }

    suspend fun getUserTopReleases(
        username: String,
        range: ListenBrainzRange = ListenBrainzRange.MONTH,
        count: Int = 15,
        instanceUrl: String = baseUrl,
    ): Result<ListenBrainzStatsPage<ListenBrainzChartRelease>> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "stats", "user", username.trim(), "releases"),
                queryParams = mapOf("range" to range.apiValue, "count" to count.toString()),
                instanceUrl = instanceUrl,
                token = userToken,
            ) ?: return@runCatching ListenBrainzStatsPage(emptyList(), null)
            parseTopReleases(root)
        }

    suspend fun getGlobalTopArtists(
        range: ListenBrainzRange = ListenBrainzRange.MONTH,
        count: Int = 15,
        instanceUrl: String = baseUrl,
    ): Result<ListenBrainzStatsPage<ListenBrainzChartArtist>> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "stats", "sitewide", "artists"),
                queryParams = mapOf("range" to range.apiValue, "count" to count.toString()),
                instanceUrl = instanceUrl,
                token = null,
            ) ?: return@runCatching ListenBrainzStatsPage(emptyList(), null)
            parseTopArtists(root)
        }

    suspend fun getGlobalTopTracks(
        range: ListenBrainzRange = ListenBrainzRange.MONTH,
        count: Int = 15,
        instanceUrl: String = baseUrl,
    ): Result<ListenBrainzStatsPage<ListenBrainzChartTrack>> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "stats", "sitewide", "recordings"),
                queryParams = mapOf("range" to range.apiValue, "count" to count.toString()),
                instanceUrl = instanceUrl,
                token = null,
            ) ?: return@runCatching ListenBrainzStatsPage(emptyList(), null)
            parseTopTracks(root)
        }

    suspend fun getGlobalTopReleases(
        range: ListenBrainzRange = ListenBrainzRange.MONTH,
        count: Int = 15,
        instanceUrl: String = baseUrl,
    ): Result<ListenBrainzStatsPage<ListenBrainzChartRelease>> =
        runCatching {
            val root = getStatsJson(
                pathSegments = listOf("1", "stats", "sitewide", "releases"),
                queryParams = mapOf("range" to range.apiValue, "count" to count.toString()),
                instanceUrl = instanceUrl,
                token = null,
            ) ?: return@runCatching ListenBrainzStatsPage(emptyList(), null)
            parseTopReleases(root)
        }

    private suspend fun getStatsJson(
        pathSegments: List<String>,
        queryParams: Map<String, String> = emptyMap(),
        instanceUrl: String,
        token: String?,
    ): JsonObject? {
        val resolvedBase = normalizeBaseUrl(instanceUrl)
        val response = client.get {
            url {
                takeFrom(resolvedBase)
                appendPathSegments(pathSegments)
                queryParams.forEach { (k, v) -> parameter(k, v) }
            }
            header(HttpHeaders.UserAgent, USER_AGENT)
            token?.trim()?.takeIf { it.isNotEmpty() }?.let {
                header(HttpHeaders.Authorization, "Token $it")
            }
        }
        // ListenBrainz returns HTTP 204 No Content when aggregated stats have not yet been generated for a user/period.
        if (response.status.value == 204) return null
        val body = response.bodyAsText()
        if (response.status.value !in 200..299) {
            throw ListenBrainzException(
                response.status.value,
                extractErrorMessage(body) ?: "ListenBrainz request failed with HTTP ${response.status.value}",
            )
        }
        if (body.isBlank()) return null
        return runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw ListenBrainzException(-1, "ListenBrainz returned an invalid JSON response") }
    }

    internal fun buildSubmitListenJson(
        listenType: String,
        timestamp: Long?,
        artist: String,
        track: String,
        album: String?,
        duration: Int?,
    ): JsonObject = buildJsonObject {
        put("listen_type", listenType)
        put(
            "payload",
            buildJsonArray {
                add(
                    buildJsonObject {
                        if (timestamp != null) {
                            put("listened_at", timestamp)
                        }
                        put(
                            "track_metadata",
                            buildJsonObject {
                                put("artist_name", artist)
                                put("track_name", track)
                                album?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                    put("release_name", it)
                                }
                                put(
                                    "additional_info",
                                    buildJsonObject {
                                        put("media_player", "Melody")
                                        put("music_service", "music.youtube.com")
                                        duration?.takeIf { it > 0 }?.let { sec ->
                                            put("duration", sec)
                                            put("duration_ms", sec.toLong() * 1000L)
                                        }
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
    }

    internal fun validateSubmitResponse(statusCode: Int, responseText: String) {
        if (statusCode in 200..299) return
        throw ListenBrainzException(
            statusCode,
            extractErrorMessage(responseText) ?: "ListenBrainz submit failed with HTTP $statusCode",
        )
    }

    internal fun parseValidationResponse(responseText: String): ListenBrainzUserValidation {
        val root = runCatching { json.parseToJsonElement(responseText).jsonObject }
            .getOrElse { throw ListenBrainzException(-1, "ListenBrainz validate-token returned an invalid response") }
        return ListenBrainzUserValidation(
            valid = root.booleanValue("valid") ?: false,
            userName = root.stringValue("user_name")?.takeIf { it.isNotBlank() },
            code = root.intValue("code") ?: 200,
            message = root.stringValue("message").orEmpty(),
        )
    }

    internal fun parseListenCount(root: JsonObject): Long =
        root["payload"]?.jsonObjectOrNull()?.longValue("count") ?: 0L

    internal fun parseTopArtists(root: JsonObject): ListenBrainzStatsPage<ListenBrainzChartArtist> {
        val payload = root["payload"]?.jsonObjectOrNull() ?: return ListenBrainzStatsPage(emptyList(), null)
        val total = payload.longValue("total_artist_count")
        val items = payload["artists"]
            ?.jsonArrayOrNull()
            ?.mapNotNull { elem ->
                val obj = elem.jsonObjectOrNull() ?: return@mapNotNull null
                val name = obj.stringValue("artist_name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val mbid = obj.stringValue("artist_mbid")
                    ?: obj["artist_mbids"]?.jsonArrayOrNull()?.firstOrNull()?.stringValueOrNull()
                ListenBrainzChartArtist(
                    name = name,
                    listenCount = obj.longValue("listen_count") ?: 0L,
                    mbid = mbid?.takeIf { it.isNotBlank() },
                )
            }
            .orEmpty()
        return ListenBrainzStatsPage(items = items, totalCount = total)
    }

    internal fun parseTopTracks(root: JsonObject): ListenBrainzStatsPage<ListenBrainzChartTrack> {
        val payload = root["payload"]?.jsonObjectOrNull() ?: return ListenBrainzStatsPage(emptyList(), null)
        val total = payload.longValue("total_recording_count")
        val items = payload["recordings"]
            ?.jsonArrayOrNull()
            ?.mapNotNull { elem ->
                val obj = elem.jsonObjectOrNull() ?: return@mapNotNull null
                val trackName = obj.stringValue("track_name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val artistName = obj.stringValue("artist_name").orEmpty()
                val releaseMbid = obj.stringValue("release_mbid")?.takeIf { it.isNotBlank() }
                val caaId = obj.longValue("caa_id")
                val caaReleaseMbid = obj.stringValue("caa_release_mbid")?.takeIf { it.isNotBlank() }
                ListenBrainzChartTrack(
                    name = trackName,
                    artistName = artistName,
                    releaseName = obj.stringValue("release_name")?.takeIf { it.isNotBlank() },
                    listenCount = obj.longValue("listen_count") ?: 0L,
                    imageUrl = buildCoverArtUrl(caaId, caaReleaseMbid, releaseMbid),
                    recordingMbid = obj.stringValue("recording_mbid")?.takeIf { it.isNotBlank() },
                    releaseMbid = releaseMbid,
                )
            }
            .orEmpty()
        return ListenBrainzStatsPage(items = items, totalCount = total)
    }

    internal fun parseTopReleases(root: JsonObject): ListenBrainzStatsPage<ListenBrainzChartRelease> {
        val payload = root["payload"]?.jsonObjectOrNull() ?: return ListenBrainzStatsPage(emptyList(), null)
        val total = payload.longValue("total_release_count")
        val items = payload["releases"]
            ?.jsonArrayOrNull()
            ?.mapNotNull { elem ->
                val obj = elem.jsonObjectOrNull() ?: return@mapNotNull null
                val releaseName = obj.stringValue("release_name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val artistName = obj.stringValue("artist_name").orEmpty()
                val releaseMbid = obj.stringValue("release_mbid")?.takeIf { it.isNotBlank() }
                val caaId = obj.longValue("caa_id")
                val caaReleaseMbid = obj.stringValue("caa_release_mbid")?.takeIf { it.isNotBlank() }
                ListenBrainzChartRelease(
                    name = releaseName,
                    artistName = artistName,
                    listenCount = obj.longValue("listen_count") ?: 0L,
                    imageUrl = buildCoverArtUrl(caaId, caaReleaseMbid, releaseMbid),
                    releaseMbid = releaseMbid,
                )
            }
            .orEmpty()
        return ListenBrainzStatsPage(items = items, totalCount = total)
    }

    internal fun parseRecentListens(root: JsonObject): List<ListenBrainzRecentListen> {
        val payload = root["payload"]?.jsonObjectOrNull() ?: return emptyList()
        return payload["listens"]
            ?.jsonArrayOrNull()
            ?.mapNotNull { elem ->
                val obj = elem.jsonObjectOrNull() ?: return@mapNotNull null
                val meta = obj["track_metadata"]?.jsonObjectOrNull() ?: return@mapNotNull null
                val trackName = meta.stringValue("track_name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val artistName = meta.stringValue("artist_name").orEmpty()
                val releaseName = meta.stringValue("release_name")?.takeIf { it.isNotBlank() }
                val mbidMapping = meta["mbid_mapping"]?.jsonObjectOrNull()
                val caaId = mbidMapping?.longValue("caa_id")
                val caaReleaseMbid = mbidMapping?.stringValue("caa_release_mbid")?.takeIf { it.isNotBlank() }
                val releaseMbid = mbidMapping?.stringValue("release_mbid")?.takeIf { it.isNotBlank() }
                    ?: meta["additional_info"]?.jsonObjectOrNull()?.stringValue("release_mbid")?.takeIf { it.isNotBlank() }
                ListenBrainzRecentListen(
                    trackName = trackName,
                    artistName = artistName,
                    releaseName = releaseName,
                    listenedAt = obj.longValue("listened_at") ?: 0L,
                    imageUrl = buildCoverArtUrl(caaId, caaReleaseMbid, releaseMbid),
                )
            }
            .orEmpty()
    }

    internal fun buildCoverArtUrl(
        caaId: Long?,
        caaReleaseMbid: String?,
        releaseMbid: String? = null,
    ): String? {
        val cleanCaaRelease = caaReleaseMbid?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanCaaRelease != null && caaId != null) {
            return "$CAA_BASE_URL/$cleanCaaRelease/$caaId-250.jpg"
        }
        if (cleanCaaRelease != null) {
            return "$CAA_BASE_URL/$cleanCaaRelease/front-250"
        }
        val cleanRelease = releaseMbid?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanRelease != null) {
            return "$CAA_BASE_URL/$cleanRelease/front-250"
        }
        return null
    }

    private fun extractErrorMessage(responseText: String): String? =
        runCatching {
            val obj = json.parseToJsonElement(responseText).jsonObject
            obj.stringValue("error") ?: obj.stringValue("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun JsonElement.jsonObjectOrNull(): JsonObject? = this as? JsonObject
    private fun JsonElement.jsonArrayOrNull(): JsonArray? = this as? JsonArray
    private fun JsonElement.stringValueOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.stringValue(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.booleanValue(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.intValue(key: String): Int? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

    private fun JsonObject.longValue(key: String): Long? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
}
