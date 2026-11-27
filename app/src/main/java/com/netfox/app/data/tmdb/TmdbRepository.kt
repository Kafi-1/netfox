package com.netfox.app.data.tmdb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Minimal, opt-in TMDB client used purely for metadata enrichment.
 *
 * Returns an empty list when no API key is configured, so callers can treat
 * "not configured" and "no results" the same way. Never fetches stream URLs.
 */
object TmdbRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun searchMulti(query: String): List<TmdbItem> {
        if (!TmdbConfig.isConfigured) return emptyList()
        val q = query.trim()
        if (q.isEmpty()) return emptyList()

        return withContext(Dispatchers.IO) {
            try {
                val url = "${TmdbConfig.BASE_URL}/search/multi" +
                    "?api_key=${TmdbConfig.apiKey}" +
                    "&language=en-US&include_adult=false&query=" + encode(q)
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) return@withContext emptyList()
                    parse(body)
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun parse(body: String): List<TmdbItem> {
        val root = JSONObject(body)
        val results = root.optJSONArray("results") ?: return emptyList()
        val items = ArrayList<TmdbItem>(results.length())
        for (i in 0 until results.length()) {
            val o = results.optJSONObject(i) ?: continue
            val mediaType = o.optString("media_type", "")
            if (mediaType != "movie" && mediaType != "tv") continue
            val title = o.optString(if (mediaType == "movie") "title" else "name", "")
            val date = o.optString(if (mediaType == "movie") "release_date" else "first_air_date", "")
            items.add(
                TmdbItem(
                    id = o.optInt("id", 0),
                    title = title,
                    overview = o.optString("overview", ""),
                    posterUrl = TmdbConfig.posterUrl(o.optString("poster_path", "")),
                    backdropUrl = TmdbConfig.posterUrl(o.optString("backdrop_path", ""), "w780"),
                    year = date.take(4),
                    rating = o.optDouble("vote_average", 0.0),
                    mediaType = mediaType
                )
            )
        }
        return items
    }

    private fun encode(s: String): String =
        java.net.URLEncoder.encode(s, "UTF-8")
}
