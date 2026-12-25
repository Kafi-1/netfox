package com.netfox.app.data.ultimate

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UltimateStreamRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val api = UltimateStreamApi()

    fun isEnabled(): Boolean = ApiConfigManager.isUltimateEnabled(context)

    fun getConfig(): ApiConfiguration = ApiConfigManager.getConfig(context)

    suspend fun fetchHome(): List<UltimateSection> = withContext(Dispatchers.IO) {
        try {
            api.fetchHome(ApiConfigManager.getConfig(context))
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun search(
        query: String,
        page: Int = 0,
        subjectType: String = ""
    ): UltimateSearchResult? = withContext(Dispatchers.IO) {
        if (query.isBlank() || query.length < 2) {
            return@withContext UltimateSearchResult()
        }
        if (AdultFilter.isBlockedKeyword(query)) {
            return@withContext UltimateSearchResult()
        }
        try {
            api.search(ApiConfigManager.getConfig(context), query.trim(), page, subjectType)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getDetail(subject: UltimateSubject): UltimateSubject? = withContext(Dispatchers.IO) {
        try {
            val detail = api.fetchDetail(ApiConfigManager.getConfig(context), subject)
            if (detail != null) withFallbackEpisodes(detail) else withFallbackEpisodes(subject)
        } catch (_: Exception) {
            withFallbackEpisodes(subject)
        }
    }

    suspend fun getPlayInfo(
        subject: UltimateSubject,
        episode: UltimateEpisode? = null
    ): UltimatePlayInfo? = withContext(Dispatchers.IO) {
        val season = episode?.seasonNumber ?: subject.season
        val number = episode?.episodeNumber ?: if (subject.season > 0 || subject.totalEpisodes > 1) 1 else 0
        try {
            api.fetchPlayInfo(
                config = ApiConfigManager.getConfig(context),
                subjectId = subject.displayId,
                detailPath = subject.detailPath,
                season = season,
                episode = number,
                subjectType = subject.contentType
            )
        } catch (_: Exception) {
            null
        }
    }

    fun headersJsonFor(info: UltimatePlayInfo, stream: UltimateStream? = null): String {
        val map = LinkedHashMap<String, String>()
        map["User-Agent"] = UltimateStreamApi.USER_AGENT
        for ((k, v) in info.headers) {
            if (v.isNotBlank()) map[k] = v
        }
        if (stream != null && stream.signHeaderKey.isNotBlank() && stream.signCookie.isNotBlank()) {
            map[stream.signHeaderKey] = stream.signCookie
        }
        val config = ApiConfigManager.getConfig(context)
        if (info.referer.isNotBlank()) {
            map["Referer"] = info.referer
        } else if (config.referer.isNotBlank()) {
            map["Referer"] = config.referer
        }
        if (config.cookieHeader.isNotBlank() && !map.containsKey("Cookie")) {
            map["Cookie"] = config.cookieHeader
        }
        if (config.authToken.isNotBlank() && !map.containsKey("Authorization")) {
            val token = config.authToken
            map["Authorization"] =
                if (token.startsWith("Bearer ", true)) token else "Bearer $token"
        }
        return try {
            val obj = JSONObject()
            for ((k, v) in map) obj.put(k, v)
            obj.toString()
        } catch (_: Exception) {
            "{}"
        }
    }

    fun withFallbackEpisodes(subject: UltimateSubject): UltimateSubject {
        if (subject.episodes.isNotEmpty()) return subject
        val count = subject.totalEpisodes
        if (count <= 0 || count > 2000) return subject
        val season = subject.season
        val episodes = (1..count).map { n ->
            UltimateEpisode(
                id = "${subject.displayId}_s${season}_e$n",
                subjectId = subject.displayId,
                seasonNumber = season,
                episodeNumber = n,
                title = "Episode $n"
            )
        }
        return subject.copy(episodes = episodes)
    }
}
