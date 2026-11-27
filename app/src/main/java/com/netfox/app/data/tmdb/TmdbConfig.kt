package com.netfox.app.data.tmdb

import com.netfox.app.BuildConfig

/**
 * Optional TMDB metadata configuration.
 *
 * TMDB is used for metadata only (titles, posters, overviews, ratings) — never
 * for streams. The API key is supplied at build time via the `TMDB_API_KEY`
 * Gradle property or environment variable and defaults to empty, so the app
 * builds and runs without any credential and without any invented key.
 */
object TmdbConfig {

    const val BASE_URL = "https://api.themoviedb.org/3"
    const val IMAGE_BASE = "https://image.tmdb.org/t/p"

    val apiKey: String = BuildConfig.TMDB_API_KEY

    val isConfigured: Boolean get() = apiKey.isNotBlank()

    fun posterUrl(path: String, size: String = "w342"): String =
        if (path.isBlank()) "" else "$IMAGE_BASE/$size$path"
}
