package com.netfox.app.data.ultimate

import org.json.JSONArray
import org.json.JSONObject

object UltimateParser {

    private val listKeys = arrayOf(
        "subjects", "subjectList", "items", "list", "results", "records",
        "posts", "postList", "everyoneSearch", "searchResult", "hotSearch", "result"
    )

    private val streamKeys = arrayOf(
        "streams", "sources", "streamList", "list", "downloads", "resolutions", "items"
    )

    private val captionKeys = arrayOf(
        "subtitles", "subTitleList", "subtitleList", "captions", "subs"
    )

    private fun firstArray(o: JSONObject, keys: Array<String>): JSONArray? {
        for (k in keys) {
            val a = o.optJSONArray(k)
            if (a != null && a.length() > 0) return a
        }
        return null
    }

    fun parseHome(json: JSONObject): List<UltimateSection> {
        val root = json.dataObject()
        val sections = mutableListOf<UltimateSection>()

        for (key in arrayOf("sections", "modules", "operatingList")) {
            val arr = root.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                val sec = arr.optJSONObject(i) ?: continue
                val secKey = sec.optStringAny("key", "type", "id", "moduleType", "categoryKey")
                val secTitle = sec.optStringAny("title", "name", "type", "label")
                    .ifBlank { secKey.ifBlank { "Section ${sections.size + 1}" } }
                if (AdultFilter.isBlockedSection(secKey, secTitle)) continue
                val parsed = parseSectionItems(sec)
                if (parsed.isNotEmpty()) {
                    sections.add(UltimateSection(cleanTitle(secTitle), secKey, parsed))
                }
            }
        }

        val rootArr = firstArray(root, listKeys) ?: json.dataArrayOrNull()
        if (rootArr != null) {
            val parsed = parseSubjectArray(rootArr)
                .filter { !AdultFilter.isAdultSubject(it) }
                .distinctBy { it.displayId }
            if (parsed.isNotEmpty()) {
                val title = json.optStringAny("title", "name").ifBlank { "Trending" }
                if (!AdultFilter.isBlockedSection("home", title)) {
                    sections.add(0, UltimateSection(cleanTitle(title), "home", parsed))
                }
            }
        }

        if (sections.isEmpty()) {
            val found = mutableListOf<UltimateSection>()
            collectSections(root, 0, found)
            sections.addAll(found)
        }

        return sections.filter { it.items.isNotEmpty() }
    }

    private fun parseSectionItems(sec: JSONObject): List<UltimateSubject> {
        val arrays = mutableListOf<JSONArray>()
        sec.optJSONArray("subjects")?.let { arrays.add(it) }
        sec.optJSONObject("banner")?.optJSONArray("items")?.let { arrays.add(it) }
        sec.optJSONObject("customData")?.optJSONArray("items")?.let { arrays.add(it) }
        firstArray(sec, arrayOf("items", "subjectList", "list", "banners", "results"))?.let { arrays.add(it) }

        val out = mutableListOf<UltimateSubject>()
        for (arr in arrays) {
            for (i in 0 until arr.length()) {
                val raw = arr.optJSONObject(i) ?: continue
                if (raw.optJSONObject("subject") == null) {
                    val sid = raw.optStringAny("subjectId", "id")
                    if (sid == "0" || raw.optIntAny("subjectType") == 0) continue
                }
                val subject = parseSubject(raw) ?: continue
                if (subject.displayId.isBlank() && subject.title.isBlank()) continue
                if (subject.id == "0" && subject.detailPath.isBlank()) continue
                out.add(subject)
            }
        }
        return out
            .filter { !AdultFilter.isAdultSubject(it) }
            .distinctBy { it.displayId }
    }

    fun parseSearch(json: JSONObject): UltimateSearchResult {
        val root = json.dataObject()
        val arr = firstArray(root, listKeys)
            ?: json.dataArrayOrNull()
            ?: firstArray(json, listKeys)

        var items = arr?.let { parseSubjectArray(it) } ?: emptyList()
        if (items.isEmpty()) {
            val found = mutableListOf<UltimateSubject>()
            collectSubjects(root, found, 0)
            items = found
        }
        items = items.filter { !AdultFilter.isAdultSubject(it) }.distinctBy { it.displayId }

        val pager = root.optJSONObject("pager") ?: json.optJSONObject("pager")
        var hasMore = pager?.optBooleanAny("hasMore", "has_more") ?: false
        if (!hasMore) hasMore = root.optBooleanAny("hasMore", "has_more")
        val total = pager?.optIntAny("totalCount", "total", "count")?.takeIf { it > 0 }
            ?: root.optIntAny("totalCount", "total", "count")
        if (!hasMore && arr != null) hasMore = arr.length() >= 20

        return UltimateSearchResult(items, hasMore, total)
    }

    fun parseDetail(json: JSONObject): UltimateSubject? {
        val root = json.dataObject()
        val nested = root.optJSONObject("subject")
            ?: root.optJSONObject("detail")
            ?: root
        var subject = parseSubject(nested) ?: return null

        if (subject.episodes.isEmpty()) {
            val arr = firstArray(root, arrayOf("episodes", "epList", "episodeList", "episodesList"))
                ?: firstArray(json, arrayOf("episodes", "epList", "episodeList", "episodesList"))
            if (arr != null) {
                subject = subject.copy(
                    episodes = parseEpisodes(arr, subject.displayId, subject.season)
                )
            }
        }

        val resource = root.optJSONObject("resource") ?: json.optJSONObject("resource")
        val seasons = resource?.optJSONArray("seasons")
        if (seasons != null && seasons.length() > 0) {
            val id = subject.id.ifBlank { subject.detailPath }
            val eps = mutableListOf<UltimateEpisode>()
            var maxSeason = subject.season
            var maxEpisodeCount = subject.totalEpisodes
            for (i in 0 until seasons.length()) {
                val s = seasons.optJSONObject(i) ?: continue
                val se = s.optIntAny("se", "season", "seasonNumber").let { if (it > 0) it else i + 1 }
                val maxEp = s.optIntAny("maxEp", "episodeCount", "totalEpisodes")
                if (maxEp <= 0) continue
                if (se > maxSeason) maxSeason = se
                if (maxEp > maxEpisodeCount) maxEpisodeCount = maxEp
                for (n in 1..maxEp) {
                    eps.add(
                        UltimateEpisode(
                            id = "${id}_s${se}_e$n",
                            subjectId = id,
                            seasonNumber = se,
                            episodeNumber = n,
                            title = "Episode $n"
                        )
                    )
                }
            }
            if (eps.isNotEmpty()) {
                subject = subject.copy(
                    episodes = eps.distinctBy { "${it.seasonNumber}_${it.episodeNumber}" }
                        .sortedWith(compareBy<UltimateEpisode> { it.seasonNumber }.thenBy { it.episodeNumber }),
                    season = maxSeason,
                    totalEpisodes = maxEpisodeCount
                )
            }
        }

        val metadata = root.optJSONObject("metadata")
        if (metadata != null) {
            val description = metadata.optStringAny("description", "overview")
            val image = metadata.imageUrlAny("image", "cover", "poster")
            subject = subject.copy(
                title = subject.title.ifBlank { metadata.optStringAny("title", "name") },
                overview = subject.overview.ifBlank { description },
                posterUrl = subject.posterUrl.ifBlank { image },
                backdropUrl = subject.backdropUrl.ifBlank { image }
            )
        }
        return subject
    }

    fun parseCaptions(json: JSONObject): List<UltimateCaption> {
        val root = json.dataObject()
        val arr = firstArray(root, captionKeys) ?: firstArray(json, captionKeys)
        return parseCaptionArray(arr)
    }

    fun parsePlayInfo(json: JSONObject): UltimatePlayInfo {
        val root = json.dataObject()
        val playObj = when (val p = root.opt("playInfo")) {
            is JSONObject -> p
            is String -> try {
                if (p.trim().startsWith("{")) JSONObject(p) else null
            } catch (_: Exception) {
                null
            }
            else -> null
        } ?: root

        val directDataArr = json.dataArrayOrNull()
        val streamArrays = mutableListOf<JSONArray>()
        firstArray(playObj, streamKeys)?.let { streamArrays.add(it) }
        if (root !== playObj) firstArray(root, streamKeys)?.let { streamArrays.add(it) }
        for (k in arrayOf("dash", "hls", "videos", "mp4")) {
            playObj.optJSONArray(k)?.let { streamArrays.add(it) }
            if (root !== playObj) root.optJSONArray(k)?.let { streamArrays.add(it) }
        }
        directDataArr?.let { streamArrays.add(it) }
        val captionArr = firstArray(playObj, captionKeys) ?: firstArray(root, captionKeys)

        val allStreams = streamArrays.flatMap { parseStreamArray(it) }.distinctBy { it.url }
        val freeStreams = allStreams.filter { !it.vipLocked }
        val streams = if (freeStreams.isNotEmpty()) freeStreams else allStreams
        val captions = parseCaptionArray(captionArr)

        val limited = playObj.optBooleanAny("limited") || root.optBooleanAny("limited")
        val limitedCode = playObj.optStringAny("limitedCode").ifBlank { root.optStringAny("limitedCode") }
        val vipLocked = playObj.optBooleanAny("vipLocked") || root.optBooleanAny("vipLocked")
        val hasResource = if (playObj.has("hasResource")) playObj.optBooleanAny("hasResource") else true

        var message = playObj.optStringAny("message", "msg")
            .ifBlank { root.optStringAny("message", "msg") }
            .ifBlank { json.optStringAny("message", "msg") }
        if (streams.isEmpty() && message.isBlank()) {
            message = when {
                limited -> "Playback is temporarily restricted for this title."
                !hasResource -> "This video isn't available to play yet."
                vipLocked -> "This title requires a VIP subscription to play."
                else -> "Unable to load this video right now. Please try again."
            }
        }

        return UltimatePlayInfo(streams, captions, limited, limitedCode, vipLocked, message)
    }

    fun parseSubject(raw: JSONObject): UltimateSubject? {
        val nested = raw.optJSONObject("subject")
        val o = nested ?: raw

        val id = o.optStringAny("subjectId", "id").ifBlank { raw.optStringAny("subjectId", "id") }
        val detailPath = o.optStringAny("detailPath", "path", "href")
            .ifBlank { raw.optStringAny("detailPath") }
        val title = o.optStringAny("title", "name", "postTitle", "alternativeTitle", "originalTitle")
            .ifBlank { raw.optStringAny("title", "name", "postTitle") }
        if (id.isBlank() && detailPath.isBlank() && title.isBlank()) return null

        var poster = o.imageUrlAny("cover", "coverUrl", "poster", "posterUrl", "image", "thumbnail")
        if (poster.isBlank()) {
            poster = raw.imageUrlAny("cover", "coverUrl", "poster", "posterUrl", "image", "thumbnail")
        }
        var backdrop = o.imageUrlAny("backdrop", "banner", "bannerUrl", "stills", "cover", "coverUrl", "poster")
        if (backdrop.isBlank()) {
            backdrop = raw.imageUrlAny("backdrop", "banner", "bannerUrl", "stills", "cover", "coverUrl", "poster")
        }
        if (backdrop.isBlank()) backdrop = poster
        if (poster.isBlank()) poster = backdrop

        val releaseDate = o.optStringAny("releaseDate", "release_date", "firstAirTime")
            .ifBlank { raw.optStringAny("releaseDate", "release_date") }
        var year = o.optStringAny("year").ifBlank { raw.optStringAny("year") }
        if (year.isBlank() && releaseDate.length >= 4) year = releaseDate.take(4)

        val originalTitle = o.optStringAny("originalTitle", "alternativeTitle", "subTitle")
            .ifBlank { raw.optStringAny("originalTitle", "alternativeTitle") }

        val genres = o.stringListAny("genre", "genres", "tags")
            .ifEmpty { raw.stringListAny("genre", "genres", "tags") }

        var totalEpisodes = o.optIntAny("totalEpisodes", "episodeCount", "maxEp")
        var season = o.optIntAny("season", "seasonNumber", "maxSe")
        val updateInfo = o.optJSONObject("updateInfo") ?: raw.optJSONObject("updateInfo")
        if (updateInfo != null) {
            if (totalEpisodes == 0) totalEpisodes = updateInfo.optIntAny("maxEp")
            if (season == 0) season = updateInfo.optIntAny("maxSe")
        }

        val episodes = parseEpisodes(
            o.optJSONArray("episodes") ?: o.optJSONArray("epList") ?: o.optJSONArray("episodeList"),
            id.ifBlank { detailPath },
            season
        )
        if (episodes.isNotEmpty() && totalEpisodes == 0) totalEpisodes = episodes.size

        val staff = parseStaff(o.optJSONArray("staffList") ?: o.optJSONArray("staff"))

        val rawType = o.optStringAny("subjectType", "contentType", "type", "category")
            .ifBlank { raw.optStringAny("subjectType", "type") }
        val contentType = when (rawType.trim().lowercase()) {
            "1" -> "movie"
            "2" -> "series"
            "3" -> "anime"
            "4" -> "show"
            else -> rawType
        }

        return UltimateSubject(
            id = id,
            detailPath = detailPath,
            title = title,
            originalTitle = originalTitle,
            posterUrl = poster,
            backdropUrl = backdrop,
            year = year,
            releaseDate = releaseDate,
            rating = o.optStringAny("rating", "score", "imdbRatingValue")
                .ifBlank { raw.optStringAny("rating", "score", "imdbRatingValue") },
            genres = genres,
            contentType = contentType,
            totalEpisodes = totalEpisodes,
            season = season,
            durationMinutes = o.optIntAny("duration", "durationMinutes"),
            overview = o.optStringAny("overview", "synopsis", "description", "intro")
                .ifBlank { raw.optStringAny("overview", "synopsis", "description") },
            country = o.optStringAny("country", "countryName").ifBlank { raw.optStringAny("country", "countryName") },
            status = resolveStatus(o),
            qualityLabel = resolveQuality(o),
            episodes = episodes,
            staff = staff
        )
    }

    fun parseEpisodes(arr: JSONArray?, subjectId: String, defaultSeason: Int = 0): List<UltimateEpisode> {
        if (arr == null) return emptyList()
        val out = mutableListOf<UltimateEpisode>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            var se = o.optIntAny("seasonNumber", "se", "season")
            if (se == 0) se = defaultSeason
            var num = o.optIntAny("episodeNumber", "number", "ep", "index")
            if (num == 0) num = i + 1
            val epId = o.optStringAny("episodeId", "id").ifBlank { "${subjectId}_s${se}_e${num}" }
            val title = o.optStringAny("title", "name", "episodeTitle").ifBlank { "Episode $num" }
            out.add(
                UltimateEpisode(
                    id = epId,
                    subjectId = subjectId,
                    seasonNumber = se,
                    episodeNumber = num,
                    title = title,
                    coverUrl = o.imageUrlAny("cover", "image", "thumbnail", "still"),
                    durationMs = o.optLongAny("duration", "durationMs"),
                    releaseDate = o.optStringAny("releaseDate", "release_date", "airDate")
                )
            )
        }
        return out
            .distinctBy { "${it.seasonNumber}_${it.episodeNumber}" }
            .sortedWith(compareBy<UltimateEpisode> { it.seasonNumber }.thenBy { it.episodeNumber })
    }

    private fun parseStaff(arr: JSONArray?): List<UltimateStaff> {
        if (arr == null) return emptyList()
        val out = mutableListOf<UltimateStaff>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optStringAny("staffName", "name", "title")
            if (name.isBlank()) continue
            out.add(
                UltimateStaff(
                    staffId = o.optStringAny("staffId", "id"),
                    staffName = name,
                    staffType = o.optStringAny("staffType", "type", "role"),
                    avatarUrl = o.imageUrlAny("avatarUrl", "avatar", "image"),
                    character = o.optStringAny("character", "role"),
                    role = o.optStringAny("role", "staffType")
                )
            )
        }
        return out.distinctBy { "${it.staffName}_${it.staffType}" }
    }

    private fun parseSubjectArray(arr: JSONArray): List<UltimateSubject> {
        val out = mutableListOf<UltimateSubject>()
        for (i in 0 until arr.length()) {
            val raw = arr.optJSONObject(i) ?: continue
            val subject = parseSubject(raw) ?: continue
            if (subject.displayId.isBlank() && subject.title.isBlank()) continue
            out.add(subject)
        }
        return out
    }

    private fun parseStreamArray(arr: JSONArray?): List<UltimateStream> {
        if (arr == null) return emptyList()
        val out = mutableListOf<UltimateStream>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = normalizeUrl(
                o.optStringAny("url", "playUrl", "streamUrl", "file", "downloadUrl", "link", "src")
            )
            if (url.isBlank()) continue
            if (!url.startsWith("http://") && !url.startsWith("https://")) continue

            val quality = o.optStringAny("quality", "label", "name", "qualityLabel")
                .ifBlank { extractQualityLabel(o, url) }
            val resolution = o.optStringAny("res", "resolution", "resolutions")
            val format = o.optStringAny("format", "codec", "codecName").ifBlank { detectFormat(url) }
            val download = normalizeUrl(o.optStringAny("downloadUrl", "download"))
            val rawDuration = o.optLongAny("duration", "durationMs")
            val durationMs = if (rawDuration in 1L..100000L) rawDuration * 1000L else rawDuration

            out.add(
                UltimateStream(
                    id = o.optStringAny("id", "streamId").ifBlank { "stream_$i" },
                    url = url,
                    quality = quality,
                    resolution = resolution,
                    format = format,
                    codec = o.optStringAny("codec", "codecName"),
                    sizeBytes = o.optLongAny("size", "sizeBytes"),
                    durationMs = durationMs,
                    downloadUrl = if (download.startsWith("http")) download else "",
                    vipLocked = o.optBooleanAny("vipLocked", "vip", "isVip"),
                    signCookie = o.optStringAny("signCookie"),
                    signHeaderKey = o.optStringAny("signHeaderKey")
                )
            )
        }
        return out.distinctBy { it.url }
    }

    private fun parseCaptionArray(arr: JSONArray?): List<UltimateCaption> {
        if (arr == null) return emptyList()
        val out = mutableListOf<UltimateCaption>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = normalizeUrl(o.optStringAny("url", "file", "src", "link", "subtitleUrl"))
            if (url.isBlank()) continue
            if (!url.startsWith("http://") && !url.startsWith("https://")) continue

            val lang = o.optStringAny("lanName", "language", "label", "lang", "lan", "languageCode")
                .ifBlank { "Subtitle" }
            val label = o.optStringAny("label", "lanName", "language", "name").ifBlank { lang }
            out.add(
                UltimateCaption(
                    id = o.optStringAny("id", "subtitleId").ifBlank { "sub_$i" },
                    url = url,
                    language = lang,
                    label = label,
                    mimeType = o.optStringAny("mimeType", "mime", "format").ifBlank { mimeTypeForCaption(url) },
                    delayMs = o.optLongAny("delay", "delayMs")
                )
            )
        }
        return out.distinctBy { it.url }
    }

    private fun extractQualityLabel(o: JSONObject, url: String): String {
        val res = o.optStringAny("res", "resolution", "resolutions").uppercase()
        val hay = "$res $url".uppercase()
        return when {
            hay.contains("2160") || hay.contains("4K") -> "4K"
            hay.contains("1440") -> "1440p"
            hay.contains("1080") -> "1080p"
            hay.contains("720") -> "720p"
            hay.contains("480") -> "480p"
            hay.contains("360") -> "360p"
            else -> "Auto"
        }
    }

    private fun detectFormat(url: String): String {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".m3u8") -> "HLS"
            path.endsWith(".mpd") -> "DASH"
            path.endsWith(".mkv") -> "MKV"
            path.endsWith(".mp4") -> "MP4"
            else -> "STREAM"
        }
    }

    private fun mimeTypeForCaption(url: String): String {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".srt") -> "application/x-subrip"
            path.endsWith(".vtt") -> "text/vtt"
            path.endsWith(".ass") || path.endsWith(".ssa") -> "text/x-ssa"
            path.endsWith(".ttml") || path.endsWith(".xml") -> "application/ttml+xml"
            else -> "text/vtt"
        }
    }

    private fun resolveStatus(o: JSONObject): String {
        if (o.has("hasResource") && !o.optBooleanAny("hasResource")) return "Upcoming"
        val endStatus = o.optIntAny("endStatus")
        val raw = o.optStringAny("status")
        return when {
            raw.equals("Completed", true) || endStatus == 1 -> "Completed"
            raw.equals("Ongoing", true) || endStatus == 0 -> "Ongoing"
            raw.isNotBlank() -> raw
            else -> ""
        }
    }

    private fun resolveQuality(o: JSONObject): String {
        val corner = o.optStringAny("corner", "quality").uppercase()
        return when {
            corner.contains("4K") || corner.contains("2160") -> "4K"
            corner.contains("1080") -> "1080p"
            corner.contains("720") -> "720p"
            corner.contains("CAM") -> "CAM"
            corner.contains("HD") -> "HD"
            else -> corner.takeIf { it.isNotBlank() }?.lowercase()?.replaceFirstChar { it.uppercase() } ?: ""
        }
    }

    private fun collectSections(o: JSONObject, depth: Int, out: MutableList<UltimateSection>) {
        if (depth > 2) return
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            when (val v = o.opt(k)) {
                is JSONArray -> {
                    val subjects = parseSubjectArray(v)
                    if (subjects.isNotEmpty()) {
                        val filtered = subjects
                            .filter { !AdultFilter.isAdultSubject(it) }
                            .distinctBy { it.displayId }
                        if (filtered.isNotEmpty() && !AdultFilter.isBlockedSection(k, k)) {
                            out.add(UltimateSection(cleanTitle(k), k, filtered))
                        }
                    } else {
                        for (i in 0 until v.length()) {
                            val child = v.optJSONObject(i) ?: continue
                            val childArr = firstArray(
                                child,
                                arrayOf("items", "subjects", "subjectList", "list", "banners")
                            ) ?: continue
                            val items = parseSubjectArray(childArr)
                                .filter { !AdultFilter.isAdultSubject(it) }
                                .distinctBy { it.displayId }
                            val key = child.optStringAny("key", "type", "id")
                            val title = child.optStringAny("title", "name", "type").ifBlank { k }
                            if (items.isNotEmpty() && !AdultFilter.isBlockedSection(key, title)) {
                                out.add(UltimateSection(cleanTitle(title), key, items))
                            }
                        }
                    }
                }
                is JSONObject -> collectSections(v, depth + 1, out)
            }
        }
    }

    private fun collectSubjects(o: JSONObject, out: MutableList<UltimateSubject>, depth: Int) {
        if (depth > 2) return
        val keys = o.keys()
        while (keys.hasNext()) {
            when (val v = o.opt(keys.next())) {
                is JSONArray -> out.addAll(parseSubjectArray(v))
                is JSONObject -> collectSubjects(v, out, depth + 1)
            }
        }
    }

    private fun cleanTitle(raw: String): String {
        val t = raw.trim().replace('_', ' ')
        if (t.isEmpty()) return "Section"
        return t.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { w ->
                if (w.length <= 3 && w.all { it.isUpperCase() }) w
                else w.replaceFirstChar { it.uppercaseChar() }
            }
    }
}
