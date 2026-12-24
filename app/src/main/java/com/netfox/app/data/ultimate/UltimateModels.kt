package com.netfox.app.data.ultimate

import com.netfox.app.data.model.Content
import com.netfox.app.data.model.ContentType
import org.json.JSONArray
import org.json.JSONObject

const val SOURCE_ULTIMATE = "ultimate"

data class UltimateStaff(
    val staffId: String = "",
    val staffName: String = "",
    val staffType: String = "",
    val avatarUrl: String = "",
    val character: String = "",
    val role: String = ""
)

data class UltimateEpisode(
    val id: String = "",
    val subjectId: String = "",
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 1,
    val title: String = "",
    val coverUrl: String = "",
    val durationMs: Long = 0L,
    val releaseDate: String = ""
) {
    val label: String
        get() = if (title.isNotBlank()) title else "Episode $episodeNumber"
}

data class UltimateCaption(
    val id: String = "",
    val url: String = "",
    val language: String = "",
    val label: String = "",
    val mimeType: String = "",
    val delayMs: Long = 0L
)

data class UltimateStream(
    val id: String = "",
    val url: String = "",
    val quality: String = "",
    val resolution: String = "",
    val format: String = "",
    val codec: String = "",
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val downloadUrl: String = "",
    val vipLocked: Boolean = false,
    val signCookie: String = "",
    val signHeaderKey: String = ""
) {
    val qualityLabel: String
        get() = listOf(quality, resolution, format).firstOrNull { it.isNotBlank() } ?: "Auto"
}

data class UltimatePlayInfo(
    val streams: List<UltimateStream> = emptyList(),
    val subtitles: List<UltimateCaption> = emptyList(),
    val limited: Boolean = false,
    val limitedCode: String = "",
    val vipLocked: Boolean = false,
    val message: String = "",
    val referer: String = "",
    val headers: Map<String, String> = emptyMap()
)

data class UltimateSubject(
    val id: String = "",
    val detailPath: String = "",
    val title: String = "",
    val originalTitle: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val year: String = "",
    val releaseDate: String = "",
    val rating: String = "",
    val genres: List<String> = emptyList(),
    val contentType: String = "",
    val totalEpisodes: Int = 0,
    val season: Int = 0,
    val durationMinutes: Int = 0,
    val overview: String = "",
    val country: String = "",
    val status: String = "",
    val qualityLabel: String = "",
    val episodes: List<UltimateEpisode> = emptyList(),
    val staff: List<UltimateStaff> = emptyList()
) {
    val displayId: String get() = id.ifBlank { detailPath }

    val typeEnum: ContentType
        get() {
            val t = contentType.lowercase()
            return when {
                t.contains("anime") || t.contains("anim") || t.contains("donghua") -> ContentType.ANIME
                t.contains("show") -> ContentType.SHOW
                t.contains("series") || t.contains("tv") || totalEpisodes > 1 || season > 0 -> ContentType.SERIES
                else -> ContentType.MOVIE
            }
        }

    fun toContent(): Content = Content(
        id = displayId,
        title = title,
        year = year,
        posterUrl = posterUrl,
        streamUrl = "",
        category = genres.joinToString(", "),
        language = country,
        quality = qualityLabel,
        type = typeEnum,
        isFree = true,
        referer = "",
        season = if (season > 0) season.toString() else "",
        episodes = if (totalEpisodes > 0) totalEpisodes.toString() else "",
        subtitleUrl = "",
        detailPath = detailPath,
        source = SOURCE_ULTIMATE
    )
}

data class UltimateSection(
    val title: String,
    val key: String = "",
    val items: List<UltimateSubject> = emptyList()
)

data class UltimateSearchResult(
    val items: List<UltimateSubject> = emptyList(),
    val hasMore: Boolean = false,
    val totalCount: Int = 0
)

object AdultFilter {
    private val blockedGenres = setOf(
        "x-rated", "adult", "erotic", "erotica", "ecchi", "hentai", "nsfw",
        "xxx", "softcore", "hardcore", "18+", "r-18", "r18", "nc-17", "onlyfans"
    )
    private val blockedSectionKeys = setOf(
        "adult_vault", "retro_adult", "private_zone", "adult_anime_only"
    )
    private val tokenRegex = Regex(
        "(?i)(?:^|[^\\p{L}\\p{N}])" +
            "(18\\+|nsfw|xxx|porn|erotic|hentai|ecchi|r-?18|nc-?17|x-?rated|softcore|hardcore|onlyfans)" +
            "(?:$|[^\\p{L}\\p{N}])"
    )

    fun isBlockedGenre(genre: String): Boolean {
        val g = genre.trim().lowercase()
        if (g.isEmpty()) return false
        return g in blockedGenres
    }

    fun isBlockedKeyword(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        return tokenRegex.containsMatchIn(text)
    }

    fun isBlockedSection(key: String?, title: String?): Boolean {
        val k = (key ?: "").trim().lowercase()
        if (k.isNotEmpty()) {
            if (k in blockedSectionKeys) return true
            if (k.startsWith("adult_") || k.startsWith("av_")) return true
        }
        return isBlockedKeyword(title)
    }

    fun isAdultSubject(subject: UltimateSubject): Boolean {
        if (subject.genres.any { isBlockedGenre(it) }) return true
        if (isBlockedKeyword(subject.title)) return true
        if (isBlockedKeyword(subject.originalTitle)) return true
        if (isBlockedKeyword(subject.overview)) return true
        return false
    }
}

internal fun normalizeUrl(raw: String?): String {
    val u = raw?.trim() ?: return ""
    if (u.isEmpty()) return ""
    return when {
        u.startsWith("//") -> "https:$u"
        u.startsWith("http://") || u.startsWith("https://") -> u
        else -> u
    }
}

internal fun JSONObject.optStringAny(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val s = when (val v = opt(k)) {
            is String -> v
            is Number -> v.toString()
            is Boolean -> v.toString()
            is JSONObject -> v.optStringAny("url", "name", "keyword", "title")
            else -> ""
        }
        if (s.isNotBlank()) return s
    }
    return ""
}

internal fun JSONObject.optIntAny(vararg keys: String): Int {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val n = when (val v = opt(k)) {
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull() ?: v.trim().toDoubleOrNull()?.toInt()
            else -> null
        }
        if (n != null) return n
    }
    return 0
}

internal fun JSONObject.optLongAny(vararg keys: String): Long {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val n = when (val v = opt(k)) {
            is Number -> v.toLong()
            is String -> v.trim().toLongOrNull() ?: v.trim().toDoubleOrNull()?.toLong()
            else -> null
        }
        if (n != null) return n
    }
    return 0L
}

internal fun JSONObject.optBooleanAny(vararg keys: String): Boolean {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val v = opt(k)) {
            is Boolean -> return v
            is Number -> return v.toInt() != 0
            is String -> {
                val s = v.trim().lowercase()
                if (s == "true" || s == "1") return true
                if (s == "false" || s == "0") return false
            }
        }
    }
    return false
}

internal fun JSONObject.imageUrlAny(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val v = opt(k)) {
            is String -> if (v.isNotBlank()) return normalizeUrl(v)
            is JSONObject -> {
                val u = v.imageUrlAny("url", "image", "poster", "thumbnail", "src", "file")
                if (u.isNotBlank()) return u
            }
        }
    }
    return ""
}

internal fun JSONObject.stringListAny(vararg keys: String): List<String> {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        when (val v = opt(k)) {
            is JSONArray -> {
                val out = mutableListOf<String>()
                for (i in 0 until v.length()) {
                    when (val e = v.opt(i)) {
                        is String -> if (e.isNotBlank()) out.add(e)
                        is JSONObject -> {
                            val n = e.optStringAny("name", "title", "label", "value", "keyword")
                            if (n.isNotBlank()) out.add(n)
                        }
                    }
                }
                if (out.isNotEmpty()) return out
            }
            is String -> if (v.isNotBlank()) {
                return v.split("|", ",", "/", "·").map { it.trim() }.filter { it.isNotEmpty() }
            }
        }
    }
    return emptyList()
}

internal fun JSONObject.dataObject(): JSONObject {
    return when (val d = opt("data")) {
        is JSONObject -> d
        is String -> try {
            if (d.trim().startsWith("{")) JSONObject(d) else this
        } catch (_: Exception) {
            this
        }
        else -> this
    }
}

internal fun JSONObject.dataArrayOrNull(): JSONArray? {
    val d = opt("data")
    return if (d is JSONArray) d else null
}
