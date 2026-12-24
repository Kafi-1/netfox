package com.netfox.app.data.ultimate

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class UltimateStreamApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private enum class PathStyle { AONEROOM, ANIBOX }

    private data class Candidate(val base: String, val style: PathStyle)

    val userAgent: String get() = USER_AGENT

    fun fetchHome(config: ApiConfiguration): List<UltimateSection> {
        for (candidate in candidates(config)) {
            val paths = if (candidate.style == PathStyle.AONEROOM) {
                listOf("api/v1/home")
            } else {
                listOf("subject/trending", "ranking-list/content", "subject/upcoming")
            }
            for (path in paths) {
                val url = buildUrl(
                    candidate.base,
                    path,
                    mapOf("page" to "0", "perPage" to "24")
                )
                val json = executeGet(url, buildHeaders(config)) ?: continue
                val sections = UltimateParser.parseHome(json)
                if (sections.isNotEmpty()) return sections

                val search = UltimateParser.parseSearch(json)
                if (search.items.isNotEmpty()) {
                    val title = if (candidate.style == PathStyle.ANIBOX) "Trending" else "Home"
                    return listOf(UltimateSection(title, "home", search.items))
                }
            }
        }
        return emptyList()
    }

    fun search(
        config: ApiConfiguration,
        query: String,
        page: Int,
        subjectType: String
    ): UltimateSearchResult? {
        var anyResponse = false
        for (candidate in candidates(config)) {
            val path = if (candidate.style == PathStyle.AONEROOM) "api/v1/search" else "subject/search"
            val body = JSONObject().apply {
                put("keyword", query)
                put("page", page)
                put("perPage", 20)
                put("subjectType", subjectType)
            }
            val postJson = executePost(
                buildUrl(candidate.base, path, emptyMap()),
                body,
                buildHeaders(config)
            )
            if (postJson != null) {
                anyResponse = true
                val result = UltimateParser.parseSearch(postJson)
                if (result.items.isNotEmpty()) return result
            }

            val getJson = executeGet(
                buildUrl(
                    candidate.base,
                    path,
                    mapOf(
                        "keyword" to query,
                        "page" to page.toString(),
                        "perPage" to "20",
                        "subjectType" to subjectType
                    )
                ),
                buildHeaders(config)
            )
            if (getJson != null) {
                anyResponse = true
                val result = UltimateParser.parseSearch(getJson)
                if (result.items.isNotEmpty()) return result
            }
        }
        return if (anyResponse) UltimateSearchResult(emptyList(), false, 0) else null
    }

    fun fetchDetail(config: ApiConfiguration, subject: UltimateSubject): UltimateSubject? {
        val id = subject.displayId
        val detailPath = subject.detailPath
        for (candidate in candidates(config)) {
            val path = if (candidate.style == PathStyle.AONEROOM) "api/v1/details" else "detail"
            val query = mapOf(
                "subjectId" to id,
                "id" to id,
                "detailPath" to detailPath
            )
            val json = executeGet(
                buildUrl(candidate.base, path, query),
                buildHeaders(config)
            ) ?: continue
            val parsed = UltimateParser.parseDetail(json) ?: continue
            if (parsed.title.isBlank() && parsed.displayId.isBlank()) continue
            return parsed.copy(
                id = parsed.id.ifBlank { subject.id },
                detailPath = parsed.detailPath.ifBlank { subject.detailPath },
                title = parsed.title.ifBlank { subject.title },
                posterUrl = parsed.posterUrl.ifBlank { subject.posterUrl },
                backdropUrl = parsed.backdropUrl.ifBlank { subject.backdropUrl },
                overview = parsed.overview.ifBlank { subject.overview },
                genres = parsed.genres.ifEmpty { subject.genres },
                totalEpisodes = if (parsed.totalEpisodes > 0) parsed.totalEpisodes else subject.totalEpisodes,
                season = if (parsed.season > 0) parsed.season else subject.season,
                episodes = parsed.episodes.ifEmpty { subject.episodes }
            )
        }
        return null
    }

    fun fetchPlayInfo(
        config: ApiConfiguration,
        subjectId: String,
        detailPath: String,
        season: Int,
        episode: Int,
        subjectType: String
    ): UltimatePlayInfo? {
        val se = season.toString()
        val ep = episode.toString()
        var anyResponse = false

        for (candidate in candidates(config)) {
            val path = if (candidate.style == PathStyle.AONEROOM) "api/v1/stream" else "subject/play"
            val query = mapOf(
                "subjectId" to subjectId,
                "detailPath" to detailPath,
                "se" to se,
                "ep" to ep,
                "subjectType" to subjectType
            )
            val json = executeGet(
                buildUrl(candidate.base, path, query),
                buildHeaders(config)
            )
            if (json != null) {
                anyResponse = true
                var info = UltimateParser.parsePlayInfo(json)
                if (info.streams.isNotEmpty()) {
                    val origin = originOf(candidate.base)
                    val referer = config.referer.ifBlank { "$origin/" }
                    info = info.copy(
                        referer = referer,
                        headers = buildHeaders(
                            config,
                            mapOf(
                                "Origin" to origin,
                                "Referer" to referer
                            )
                        )
                    )
                    if (info.subtitles.isEmpty()) {
                        val captions = fetchCaptions(config, candidate, subjectId, se, ep)
                        if (captions.isNotEmpty()) info = info.copy(subtitles = captions)
                    }
                    return info
                }
            }
        }

        for (origin in scraperOrigins(config)) {
            val referer = "$origin/"
            val scraperUrl = buildUrl(
                origin,
                "spa/videoPlayPage/movies/",
                mapOf(
                    "id" to subjectId,
                    "se" to se,
                    "ep" to ep,
                    "type" to "/movie/detail"
                )
            )
            val headers = buildHeaders(
                config,
                mapOf(
                    "Accept" to "*/*",
                    "Referer" to referer,
                    "Origin" to origin
                )
            )
            val json = executeGet(scraperUrl, headers) ?: continue
            anyResponse = true
            val info = UltimateParser.parsePlayInfo(json)
            if (info.streams.isNotEmpty()) {
                return info.copy(referer = referer, headers = headers)
            }
        }

        return if (anyResponse) {
            UltimatePlayInfo(message = "Unable to load this video right now. Please try again.")
        } else {
            null
        }
    }

    private fun fetchCaptions(
        config: ApiConfiguration,
        candidate: Candidate,
        subjectId: String,
        se: String,
        ep: String
    ): List<UltimateCaption> {
        val path = if (candidate.style == PathStyle.AONEROOM) "api/v1/captions" else "subject/caption"
        val url = buildUrl(
            candidate.base,
            path,
            mapOf("subjectId" to subjectId, "se" to se, "ep" to ep)
        )
        val json = executeGet(url, buildHeaders(config)) ?: return emptyList()
        return UltimateParser.parsePlayInfo(json).subtitles
    }

    private fun candidates(config: ApiConfiguration): List<Candidate> {
        val custom = config.baseUrl.trim()
        if (custom.isNotEmpty()) {
            val base = if (custom.endsWith("/")) custom else "$custom/"
            return listOf(
                Candidate(base, PathStyle.AONEROOM),
                Candidate(base, PathStyle.ANIBOX)
            )
        }
        val aoneroom = listOf(
            Candidate(AONEROOM_PRIMARY, PathStyle.AONEROOM),
            Candidate(AONEROOM_FALLBACK, PathStyle.AONEROOM)
        )
        val anibox = listOf(
            Candidate(MOVIEBOX_PRIMARY, PathStyle.ANIBOX),
            Candidate(MOVIEBOX_PRIMARY_ALT, PathStyle.ANIBOX),
            Candidate(MOVIEBOX_ROOT, PathStyle.ANIBOX),
            Candidate(MOVIEBOX_ROOT_ALT, PathStyle.ANIBOX),
            Candidate(SCRAPER_ROOT, PathStyle.ANIBOX)
        )
        return when (config.routeMode) {
            ApiRouteMode.AUTO_RESILIENT -> aoneroom + anibox
            ApiRouteMode.AONEROOM_BFF -> aoneroom
            ApiRouteMode.ANIBOX_V1 -> anibox
        }
    }

    private fun scraperOrigins(config: ApiConfiguration): List<String> {
        val custom = config.baseUrl.trim()
        val origins = LinkedHashSet<String>()
        if (custom.isNotEmpty()) {
            origins.add(originOf(if (custom.endsWith("/")) custom else "$custom/"))
        } else {
            val source = when (config.routeMode) {
                ApiRouteMode.AONEROOM_BFF -> listOf(AONEROOM_PRIMARY, AONEROOM_FALLBACK)
                ApiRouteMode.ANIBOX_V1 -> listOf(
                    MOVIEBOX_PRIMARY, MOVIEBOX_PRIMARY_ALT, MOVIEBOX_ROOT,
                    MOVIEBOX_ROOT_ALT, SCRAPER_ROOT
                )
                ApiRouteMode.AUTO_RESILIENT -> listOf(
                    MOVIEBOX_PRIMARY, MOVIEBOX_ROOT, MOVIEBOX_ROOT_ALT, SCRAPER_ROOT
                )
            }
            source.forEach { origins.add(originOf(it)) }
        }
        return origins.filter { it.isNotBlank() }
    }

    private fun originOf(base: String): String {
        return try {
            val u = base.toHttpUrl()
            "${u.scheme}://${u.host}"
        } catch (_: Exception) {
            base.trimEnd('/')
        }
    }

    private fun buildHeaders(
        config: ApiConfiguration,
        extra: Map<String, String> = emptyMap()
    ): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = USER_AGENT
        headers["Accept"] = "application/json"
        headers["x-client-info"] = CLIENT_INFO
        headers["x-request-lang"] = config.language.trim().ifEmpty { "en" }.lowercase(Locale.ROOT)
        try {
            headers["timezone"] = JSONObject()
                .put("timezone", TimeZone.getDefault().id)
                .toString()
        } catch (_: Exception) {
        }
        if (config.authToken.isNotBlank()) {
            val token = config.authToken.trim()
            headers["Authorization"] = if (token.startsWith("Bearer ", true)) token else "Bearer $token"
        }
        if (config.cookieHeader.isNotBlank()) {
            headers["Cookie"] = config.cookieHeader.trim()
        }
        if (config.referer.isNotBlank()) {
            headers["Referer"] = config.referer.trim()
            headers["Origin"] = originOf(config.referer.trim())
        }
        for ((k, v) in extra) {
            if (v.isNotBlank()) headers[k] = v
        }
        return headers
    }

    private fun buildUrl(base: String, path: String, query: Map<String, String>): String {
        val raw = base.trimEnd('/') + "/" + path.trimStart('/')
        val builder = raw.toHttpUrlOrNull()?.newBuilder() ?: return raw
        for ((k, v) in query) {
            builder.addQueryParameter(k, v)
        }
        return builder.build().toString()
    }

    private fun executeGet(url: String, headers: Map<String, String>): JSONObject? {
        return try {
            val builder = Request.Builder().url(url)
            headers.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.get().build()).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                parseJsonObject(body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun executePost(
        url: String,
        body: JSONObject,
        headers: Map<String, String>
    ): JSONObject? {
        return try {
            val builder = Request.Builder().url(url)
            headers.forEach { (k, v) -> builder.header(k, v) }
            val requestBody = body.toString().toRequestBody(jsonMediaType)
            client.newCall(builder.post(requestBody).build()).execute().use { response ->
                if (!response.isSuccessful) return null
                val text = response.body?.string() ?: return null
                parseJsonObject(text)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseJsonObject(body: String): JSONObject? {
        val text = body.trim()
        if (text.isEmpty()) return null
        return try {
            if (text.startsWith("[")) {
                JSONObject().put("data", JSONArray(text))
            } else {
                JSONObject(text)
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"
        const val CLIENT_INFO =
            "820dbc95081c2df8e69ab6b7867d2afe507bd307836fb92bbb11691ad8f0ec48"

        private const val AONEROOM_PRIMARY = "https://h5-api.aoneroom.com/wefeed-h5api-bff/"
        private const val AONEROOM_FALLBACK = "https://h5.aoneroom.com/"
        private const val MOVIEBOX_PRIMARY = "https://moviebox.ph/wefeed-h5api-bff/"
        private const val MOVIEBOX_PRIMARY_ALT = "https://movieboxhd.net/wefeed-h5api-bff/"
        private const val MOVIEBOX_ROOT = "https://moviebox.ph/"
        private const val MOVIEBOX_ROOT_ALT = "https://movieboxhd.net"
        private const val SCRAPER_ROOT = "https://123movienow.cc/"
    }
}
