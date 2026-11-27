package com.netfox.app.data.tmdb

/**
 * A single TMDB metadata result. Metadata only — contains no playback URL.
 */
data class TmdbItem(
    val id: Int,
    val title: String,
    val overview: String,
    val posterUrl: String,
    val backdropUrl: String,
    val year: String,
    val rating: Double,
    val mediaType: String
)
