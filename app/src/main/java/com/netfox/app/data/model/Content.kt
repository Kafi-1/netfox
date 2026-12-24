package com.netfox.app.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Content(
    val id: String = "",
    val title: String = "",
    val year: String = "",
    val posterUrl: String = "",
    val streamUrl: String = "",
    val category: String = "",
    val language: String = "",
    val quality: String = "",
    val type: ContentType = ContentType.MOVIE,
    val isFree: Boolean = false,
    val referer: String = "",
    val season: String = "",
    val episodes: String = "",
    val subtitleUrl: String = "",
    val detailPath: String = "",
    val source: String = "m3u",
    val headersJson: String = ""
) : Parcelable

enum class ContentType {
    MOVIE, SERIES, ANIME, SHOW
}
