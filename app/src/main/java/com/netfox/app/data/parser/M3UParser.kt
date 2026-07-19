package com.netfox.app.data.parser

import com.netfox.app.data.model.Content
import com.netfox.app.data.model.ContentType

object M3UParser {

    fun parse(m3uContent: String, sourceTag: String = ""): List<Content> {
        val contents = mutableListOf<Content>()
        val lines = m3uContent.lines()
        var i = 0

        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.startsWith("#EXTINF:")) {
                val info = parseExtInf(line)
                val url = findNextUrl(lines, i + 1)
                if (url != null) {
                    val referer = extractReferer(url)
                    val cleanUrl = url.split("|").first()

                    val content = Content(
                        id = generateId(info.title, info.groupTitle),
                        title = cleanTitle(info.title),
                        year = extractYear(info.title),
                        posterUrl = info.logo,
                        streamUrl = cleanUrl,
                        category = mapCategory(info.groupTitle),
                        language = extractLanguage(info.title),
                        quality = extractQuality(info.title),
                        type = determineType(info.title, info.groupTitle),
                        referer = referer,
                        season = extractSeason(info.title),
                        episodes = extractEpisodes(info.title)
                    )
                    contents.add(content)
                }
            }
            i++
        }
        return contents
    }

    private data class ExtInfData(
        val title: String,
        val logo: String,
        val groupTitle: String,
        val tvgId: String
    )

    private fun parseExtInf(line: String): ExtInfData {
        val logo = extractAttribute(line, "tvg-logo")
        val groupTitle = extractAttribute(line, "group-title")
        val tvgId = extractAttribute(line, "tvg-id")
        val title = line.substringAfterLast(",").trim()
        return ExtInfData(title, logo, groupTitle, tvgId)
    }

    private fun extractAttribute(line: String, attr: String): String {
        val pattern = """$attr="([^"]*)"""".toRegex()
        return pattern.find(line)?.groupValues?.get(1) ?: ""
    }

    private fun findNextUrl(lines: List<String>, startIndex: Int): String? {
        var i = startIndex
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isNotEmpty() && !line.startsWith("#")) return line
            if (line.startsWith("#EXTINF:")) return null
            i++
        }
        return null
    }

    private fun extractReferer(url: String): String {
        if (!url.contains("|")) return ""
        val parts = url.split("|")
        for (part in parts.drop(1)) {
            if (part.startsWith("Referer=", ignoreCase = true)) {
                return part.substringAfter("=")
            }
        }
        return ""
    }

    private fun cleanTitle(title: String): String {
        return title
            .replace(Regex("""\(\d{4}\)"""), "")
            .replace(Regex("""S\d+E\d+[-\d]*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(Bengali|Hindi|Dual|Dubbed|ORG|1080p|720p|4K)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[.*?]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun extractYear(title: String): String {
        val match = Regex("""\((\d{4})\)""").find(title)
        return match?.groupValues?.get(1) ?: ""
    }

    private fun extractLanguage(title: String): String {
        return when {
            title.contains("Dual", ignoreCase = true) -> "Dual"
            title.contains("Bengali", ignoreCase = true) -> "Bengali"
            title.contains("Hindi", ignoreCase = true) -> "Hindi"
            title.contains("Tamil", ignoreCase = true) -> "Tamil"
            title.contains("Telugu", ignoreCase = true) -> "Telugu"
            else -> "English"
        }
    }

    private fun extractQuality(title: String): String {
        return when {
            title.contains("4K", ignoreCase = true) || title.contains("2160", ignoreCase = true) -> "4K"
            title.contains("1080", ignoreCase = true) -> "1080p"
            title.contains("720", ignoreCase = true) -> "720p"
            else -> "HD"
        }
    }

    private fun determineType(title: String, groupTitle: String): ContentType {
        return when {
            Regex("""S\d+E\d+""", RegexOption.IGNORE_CASE).containsMatchIn(title) -> ContentType.SERIES
            groupTitle.contains("Anime", ignoreCase = true) -> ContentType.ANIME
            groupTitle.contains("TV", ignoreCase = true) -> ContentType.SHOW
            else -> ContentType.MOVIE
        }
    }

    private fun extractSeason(title: String): String {
        val match = Regex("""S(\d+)""", RegexOption.IGNORE_CASE).find(title)
        return match?.groupValues?.get(1) ?: ""
    }

    private fun extractEpisodes(title: String): String {
        val match = Regex("""E(\d+[-\d]*)""", RegexOption.IGNORE_CASE).find(title)
        return match?.groupValues?.get(1) ?: ""
    }

    private fun mapCategory(groupTitle: String): String {
        if (groupTitle.isBlank()) return "Uncategorized"
        return when (groupTitle) {
            "Now Playing" -> "Now Playing"
            "Popular" -> "Popular"
            "Fibwatch Latest" -> "Latest"
            else -> groupTitle
        }
    }

    private fun generateId(title: String, category: String): String {
        return "${title.hashCode()}_${category.hashCode()}".replace("-", "n")
    }
}
