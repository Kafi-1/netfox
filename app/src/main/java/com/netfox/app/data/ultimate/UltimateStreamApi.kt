package com.netfox.app.data.ultimate

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

class UltimateStreamApi {

    @Volatile
    private var guestToken: String = ""

    val userAgent: String get() = USER_AGENT

    fun fetchHome(config: ApiConfiguration): List<UltimateSection> {
        for (candidate in candidates(config)) {
            val homeJson = executeGet(
                buildUrl(candidate, "home", mapOf("page" to "0", "perPage" to "24")),
                buildHeaders(config, candidate)
            )
            if (homeJson != null) {
                val sections = UltimateParser.parseHome(homeJson)
                if (sections.isNotEmpty()) return sections
            }

            for (path in listOf("subject/trending", "ranking-list/content", "subject/upcoming")) {
                val json = executeGet(
                    buildUrl(candidate, path, mapOf("page" to "0", "perPage" to "24")),
                    buildHeaders(config, candidate)
                ) ?: continue
                val sections = UltimateParser.parseHome(json)
                if (sections.isNotEmpty()) return sections
                val search = UltimateParser.parseSearch(json)
                if (search.items.isNotEmpty()) {
                    return listOf(UltimateSection("Trending", "home", search.items))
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
        val type = subjectType.trim().toIntOrNull() ?: 0
        var anyResponse = false
        for (candidate in candidates(config)) {
            if (config.authToken.isBlank() && guestToken.isBlank()) {
                executeGet(
                    buildUrl(candidate, "home", mapOf("page" to "0", "perPage" to "1")),
                    buildHeaders(config, candidate)
                )
            }

            val body = JSONObject().apply {
                put("keyword", query)
                put("page", page)
                put("perPage", 36)
                put("subjectType", type)
            }
            val postJson = executePost(
                buildUrl(candidate, "subject/search", emptyMap()),
                body,
                buildHeaders(config, candidate)
            )
            if (postJson != null) {
                anyResponse = true
                val result = UltimateParser.parseSearch(postJson)
                if (result.items.isNotEmpty()) return result
            }

            val getJson = executeGet(
                buildUrl(
                    candidate,
                    "subject/everyone-search",
                    mapOf(
                        "keyword" to query,
                        "page" to page.toString(),
                        "perPage" to "36",
                        "subjectType" to type.toString()
                    )
                ),
                buildHeaders(config, candidate)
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
            val query = mapOf(
                "subjectId" to id,
                "id" to id,
                "detailPath" to detailPath
            )
            val json = executeGet(
                buildUrl(candidate, "detail", query),
                buildHeaders(config, candidate, mapOf("x-fetc-url" to FETC_URL_VALUE))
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
            val query = mapOf(
                "subjectId" to subjectId,
                "se" to se,
                "ep" to ep,
                "detailPath" to detailPath,
                "detail_path" to detailPath,
                "streamSignType" to "1",
                "supportCodecs[h264]" to "1"
            )
            for (refererOrigin in playReferers(candidate)) {
                val headers = buildHeaders(
                    config,
                    candidate,
                    mapOf(
                        "x-fetc-url" to FETC_URL_VALUE,
                        "Referer" to "$refererOrigin/movies/$detailPath",
                        "Origin" to refererOrigin
                    )
                )
                val json = executeGet(buildUrl(candidate, "subject/play", query), headers) ?: continue
                anyResponse = true
                var info = UltimateParser.parsePlayInfo(json)
                if (info.streams.isNotEmpty()) {
                    if (info.subtitles.isEmpty()) {
                        val captions = fetchCaptions(config, candidate, subjectId, detailPath, se, ep)
                        if (captions.isNotEmpty()) info = info.copy(subtitles = captions)
                    }
                    return info.copy(
                        referer = "$refererOrigin/movies/$detailPath",
                        headers = mediaHeaders(config, refererOrigin)
                    )
                }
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
        detailPath: String,
        se: String,
        ep: String
    ): List<UltimateCaption> {
        val query = mapOf(
            "subjectId" to subjectId,
            "se" to se,
            "ep" to ep,
            "detailPath" to detailPath,
            "detail_path" to detailPath
        )
        val json = executeGet(
            buildUrl(candidate, "subject/download", query),
            buildHeaders(
                config,
                candidate,
                mapOf(
                    "x-fetc-url" to FETC_URL_VALUE,
                    "Referer" to "$DEFAULT_SITE/movies/$detailPath",
                    "Origin" to DEFAULT_SITE
                )
            )
        ) ?: return emptyList()
        return UltimateParser.parseCaptions(json)
    }

    private fun mediaHeaders(config: ApiConfiguration, refererOrigin: String): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = USER_AGENT
        headers["Accept"] = "*/*"
        headers["Referer"] = "$refererOrigin/"
        headers["Origin"] = refererOrigin
        if (config.cookieHeader.isNotBlank()) headers["Cookie"] = config.cookieHeader.trim()
        return headers
    }

    private fun candidates(config: ApiConfiguration): List<Candidate> {
        val custom = config.baseUrl.trim()
        if (custom.isNotEmpty()) {
            val base = if (custom.endsWith("/")) custom else "$custom/"
            return listOf(Candidate(base))
        }
        val bases = when (config.routeMode) {
            ApiRouteMode.AONEROOM_BFF -> listOf(
                AONEROOM_BFF, AONEROOM_ROOT, MOVIEBOX_HD_BFF
            )
            ApiRouteMode.ANIBOX_V1 -> listOf(
                MOVIEBOX_HD_BFF, MOVIEBOX_PH_BFF, MOVIEBOX_HD_ROOT, MOVIEBOX_PH_ROOT
            )
            ApiRouteMode.AUTO_RESILIENT -> listOf(
                MOVIEBOX_HD_BFF, AONEROOM_BFF, MOVIEBOX_PH_BFF,
                MOVIEBOX_HD_ROOT, AONEROOM_ROOT, MOVIEBOX_PH_ROOT
            )
        }
        return bases.map { Candidate(it) }
    }

    private fun playReferers(candidate: Candidate): List<String> {
        val origins = LinkedHashSet<String>()
        origins.add(DEFAULT_SITE)
        val own = originOf(candidate.base)
        if (own.isNotBlank()) origins.add(own)
        return origins.toList()
    }

    private fun originOf(base: String): String {
        return try {
            val u = base.toHttpUrl()
            "${u.scheme}://${u.host}"
        } catch (_: Exception) {
            base.trimEnd('/')
        }
    }

    private fun clientToken(): String {
        val epoch = System.currentTimeMillis() / 1000
        val digits = epoch.toString()
        val reversed = digits.reversed()
        val hash = MessageDigest.getInstance("MD5")
            .digest(reversed.toByteArray(Charsets.UTF_8))
            .joinToString("") { String.format(Locale.US, "%02x", it) }
        return "$epoch,$hash"
    }

    private fun buildHeaders(
        config: ApiConfiguration,
        candidate: Candidate,
        extra: Map<String, String> = emptyMap()
    ): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = USER_AGENT
        headers["Accept"] = "application/json"
        headers["Accept-Encoding"] = "identity"
        headers["X-Client-Info"] = try {
            JSONObject().put("timezone", TimeZone.getDefault().id).toString()
        } catch (_: Exception) {
            "{\"timezone\":\"UTC\"}"
        }
        headers["X-Request-Lang"] = config.language.trim().ifEmpty { "en" }.lowercase(Locale.ROOT)
        headers["X-No-High-Risk-Restrict"] = "0"
        headers["X-Vip-Restrict"] = "1"
        headers["X-Source"] = ""

        val referer = config.referer.trim()
        val site = if (referer.isNotBlank()) originOf(referer) else DEFAULT_SITE
        headers["Referer"] = if (referer.isNotBlank()) referer else "$DEFAULT_SITE/"
        headers["Origin"] = site

        val configured = config.authToken.trim().removePrefix("Bearer ").removePrefix("bearer ").trim()
        val token = configured.ifBlank { guestToken }
        if (token.isNotBlank()) {
            headers["Authorization"] = "Bearer $token"
            if (config.cookieHeader.isBlank()) headers["Cookie"] = "token=$token"
        } else {
            headers["X-Client-Token"] = clientToken()
        }
        if (config.cookieHeader.isNotBlank()) headers["Cookie"] = config.cookieHeader.trim()
        for ((k, v) in extra) {
            if (v.isNotBlank()) headers[k] = v
        }
        return headers
    }

    private fun buildUrl(candidate: Candidate, path: String, query: Map<String, String>): String {
        val raw = candidate.base.trimEnd('/') + "/" + path.trimStart('/')
        val builder = raw.toHttpUrlOrNull()?.newBuilder() ?: return raw
        for ((k, v) in query) {
            if (v.isNotBlank()) builder.addQueryParameter(k, v)
        }
        return builder.build().toString()
    }

    private data class RawResponse(
        val status: Int,
        val headers: Map<String, String>,
        val body: String
    )

    private fun captureGuestToken(headers: Map<String, String>) {
        try {
            val raw = headers["x-user"] ?: return
            if (raw.isBlank()) return
            val token = JSONObject(raw).optString("token")
            if (token.isNotBlank()) guestToken = token
        } catch (_: Exception) {
        }
    }

    private fun executeGet(url: String, headers: Map<String, String>): JSONObject? {
        return try {
            val response = executeRequest("GET", url, headers, null) ?: return null
            captureGuestToken(response.headers)
            if (response.status !in 200..299) return null
            parseJsonObject(response.body)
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
            val response = executeRequest("POST", url, headers, body.toString()) ?: return null
            captureGuestToken(response.headers)
            if (response.status !in 200..299) return null
            parseJsonObject(response.body)
        } catch (_: Exception) {
            null
        }
    }

    private fun executeRequest(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?
    ): RawResponse? {
        var target = url
        for (attempt in 0..3) {
            val response = rawRequest(method, target, headers, body) ?: return null
            if (response.status in 300..399 && response.status != 304) {
                val location = response.headers["location"]
                if (!location.isNullOrBlank()) {
                    target = if (location.startsWith("http://") || location.startsWith("https://")) {
                        location
                    } else {
                        originOf(target) + "/" + location.trimStart('/')
                    }
                    continue
                }
            }
            return response
        }
        return null
    }

    private fun rawRequest(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?
    ): RawResponse? {
        val u = url.toHttpUrlOrNull() ?: return null
        val isHttps = u.scheme == "https"
        val port = if (u.port > 0) u.port else if (isHttps) 443 else 80
        var socket: Socket? = null
        try {
            socket = if (isHttps) {
                val plain = Socket()
                plain.connect(InetSocketAddress(u.host, port), 30000)
                plain.soTimeout = 60000
                val factory = SSLContext.getInstance("TLS")
                    .apply { init(null, null, null) }
                    .socketFactory
                val ssl = factory.createSocket(plain, u.host, port, true) as SSLSocket
                ssl.soTimeout = 60000
                try {
                    val params = ssl.sslParameters
                    params.endpointIdentificationAlgorithm = "HTTPS"
                    ssl.sslParameters = params
                } catch (_: Exception) {
                }
                ssl.startHandshake()
                ssl
            } else {
                val plain = Socket()
                plain.connect(InetSocketAddress(u.host, port), 30000)
                plain.soTimeout = 60000
                plain
            }
            val sock = socket ?: return null
            sock.use { s ->
                val path = (u.encodedPath.ifEmpty { "/" }) +
                    (u.encodedQuery?.let { "?$it" } ?: "")
                val head = StringBuilder()
                head.append(method.uppercase(Locale.ROOT)).append(' ').append(path).append(" HTTP/1.1\r\n")
                head.append("Host: ").append(u.host)
                if ((isHttps && port != 443) || (!isHttps && port != 80)) {
                    head.append(':').append(port)
                }
                head.append("\r\n")
                for ((k, v) in headers) {
                    head.append(k).append(": ").append(v).append("\r\n")
                }
                head.append("Connection: close\r\n")
                val payload = body?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
                if (body != null) {
                    head.append("Content-Length: ").append(payload.size).append("\r\n")
                }
                head.append("\r\n")

                val out = s.getOutputStream()
                out.write(head.toString().toByteArray(Charsets.ISO_8859_1))
                if (payload.isNotEmpty()) out.write(payload)
                out.flush()

                val raw = readAllBytes(s.getInputStream())
                return parseRawResponse(raw)
            }
        } catch (_: Exception) {
            return null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun readAllBytes(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = try {
                input.read(buffer)
            } catch (_: Exception) {
                -1
            }
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun parseRawResponse(bytes: ByteArray): RawResponse? {
        var headerEnd = -1
        for (i in 0 until bytes.size - 3) {
            if (bytes[i] == 13.toByte() && bytes[i + 1] == 10.toByte() &&
                bytes[i + 2] == 13.toByte() && bytes[i + 3] == 10.toByte()
            ) {
                headerEnd = i
                break
            }
        }
        if (headerEnd < 0) return null
        val head = String(bytes, 0, headerEnd, Charsets.ISO_8859_1)
        val lines = head.split("\r\n")
        if (lines.isEmpty()) return null
        val status = lines[0].split(' ').getOrNull(1)?.trim()?.toIntOrNull() ?: return null
        val responseHeaders = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            responseHeaders[line.substring(0, idx).trim().lowercase(Locale.ROOT)] =
                line.substring(idx + 1).trim()
        }
        val bodyStart = headerEnd + 4
        var bodyBytes = if (bodyStart < bytes.size) {
            bytes.copyOfRange(bodyStart, bytes.size)
        } else {
            ByteArray(0)
        }
        val transferEncoding = responseHeaders["transfer-encoding"]?.lowercase(Locale.ROOT) ?: ""
        if (transferEncoding.contains("chunked")) {
            decodeChunked(bodyBytes)?.let { bodyBytes = it }
        } else {
            val contentLength = responseHeaders["content-length"]?.toIntOrNull()
            if (contentLength != null && contentLength in 0..bodyBytes.size) {
                bodyBytes = bodyBytes.copyOfRange(0, contentLength)
            }
        }
        return RawResponse(status, responseHeaders, String(bodyBytes, Charsets.UTF_8))
    }

    private fun decodeChunked(data: ByteArray): ByteArray? {
        val out = ByteArrayOutputStream()
        var pos = 0
        while (pos < data.size) {
            var lineEnd = pos
            while (lineEnd + 1 < data.size &&
                !(data[lineEnd] == 13.toByte() && data[lineEnd + 1] == 10.toByte())
            ) {
                lineEnd++
            }
            if (lineEnd + 1 >= data.size) break
            val line = String(data, pos, lineEnd - pos, Charsets.ISO_8859_1).trim()
            val size = line.substringBefore(';').trim().toIntOrNull(16) ?: break
            pos = lineEnd + 2
            if (size == 0) break
            if (pos + size > data.size) {
                out.write(data, pos, data.size - pos)
                break
            }
            out.write(data, pos, size)
            pos += size
            if (pos + 1 < data.size && data[pos] == 13.toByte() && data[pos + 1] == 10.toByte()) {
                pos += 2
            }
        }
        return out.toByteArray()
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

    private data class Candidate(val base: String)

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"

        private const val FETC_URL_VALUE = "h5sec\u00a0"
        private const val DEFAULT_SITE = "https://movieboxhd.net"

        private const val MOVIEBOX_HD_BFF = "https://movieboxhd.net/wefeed-h5api-bff/"
        private const val MOVIEBOX_PH_BFF = "https://moviebox.ph/wefeed-h5api-bff/"
        private const val AONEROOM_BFF = "https://h5-api.aoneroom.com/wefeed-h5api-bff/"
        private const val MOVIEBOX_HD_ROOT = "https://movieboxhd.net/"
        private const val MOVIEBOX_PH_ROOT = "https://moviebox.ph/"
        private const val AONEROOM_ROOT = "https://h5.aoneroom.com/"
    }
}
