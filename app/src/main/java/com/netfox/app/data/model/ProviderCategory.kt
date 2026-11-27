package com.netfox.app.data.model

/**
 * The fixed set of categories shown in the Streaming Hub.
 * [id] is the stable key persisted in provider config; do not rename.
 *
 * Legacy ids ("movies", "tv", "anime", "kids", "discovery") from the earlier
 * 11-category schema are still resolved by [fromId] so existing installs keep
 * working after this expansion.
 */
enum class ProviderCategory(val id: String, val displayName: String) {
    HOLLYWOOD_MOVIES("hollywood_movies", "Hollywood Movies"),
    BOLLYWOOD_MOVIES("bollywood_movies", "Bollywood Movies"),
    HINDI_MOVIES("hindi_movies", "Hindi Movies"),
    ENGLISH_MOVIES("english_movies", "English Movies"),
    SOUTH_INDIAN_MOVIES("south_indian_movies", "South Indian Movies"),
    HINDI_DUBBED_MOVIES("hindi_dubbed_movies", "Hindi Dubbed Movies"),
    TAMIL_MOVIES("tamil_movies", "Tamil Movies"),
    TELUGU_MOVIES("telugu_movies", "Telugu Movies"),
    MALAYALAM_MOVIES("malayalam_movies", "Malayalam Movies"),
    KANNADA_MOVIES("kannada_movies", "Kannada Movies"),
    BENGALI_MOVIES("bengali_movies", "Bengali Movies"),
    INTERNATIONAL_MOVIES("international_movies", "International Movies"),
    ENGLISH_TV("english_tv", "English TV Series"),
    HINDI_WEB_SERIES("hindi_web_series", "Hindi Web Series"),
    INTERNATIONAL_TV("international_tv", "International TV Series"),
    K_DRAMA("kdrama", "Korean Drama"),
    C_DRAMA("cdrama", "Chinese Drama"),
    J_DRAMA("jdrama", "Japanese Drama"),
    THAI_DRAMA("thai_drama", "Thai Drama"),
    TURKISH_DRAMA("turkish_drama", "Turkish Drama"),
    ANIME_JAPANESE("anime_japanese", "Anime Japanese"),
    ANIME_ENGLISH_DUB("anime_english_dub", "Anime English Dub"),
    ANIME_HINDI_DUB("anime_hindi_dub", "Anime Hindi Dub"),
    ANIME_BANGLA_SUB("anime_bangla_sub", "Anime Bangla Sub"),
    ANIME_MOVIES("anime_movies", "Anime Movies"),
    CARTOON("cartoon", "Cartoon"),
    KIDS_ANIMATION("kids_animation", "Kids Animation"),
    ADULT_ANIMATION("adult_animation", "Adult Animation (non-explicit)"),
    DOCUMENTARY("documentary", "Documentary"),
    REALITY_SHOWS("reality_shows", "Reality Shows"),
    EDUCATIONAL("educational", "Educational Videos"),
    SCIENCE_TECH("science_tech", "Science & Technology"),
    HISTORY_NATURE("history_nature", "History & Nature"),
    LIVE_TV("livetv", "Live TV"),
    SPORTS("sports", "Sports"),
    MUSIC_CONCERTS("music_concerts", "Music & Concerts"),
    SHORT_FILMS("short_films", "Short Films"),
    PUBLIC_DOMAIN("public_domain", "Public Domain Cinema"),
    MOVIE_DISCOVERY("movie_discovery", "Movie Discovery"),
    TV_DISCOVERY("tv_discovery", "TV Discovery");

    companion object {
        fun fromId(id: String): ProviderCategory? {
            values().firstOrNull { it.id == id }?.let { return it }
            // Legacy ids from the previous 11-category schema.
            return when (id) {
                "movies" -> ENGLISH_MOVIES
                "tv" -> ENGLISH_TV
                "anime" -> ANIME_JAPANESE
                "kids" -> KIDS_ANIMATION
                "discovery" -> MOVIE_DISCOVERY
                else -> null
            }
        }
    }
}