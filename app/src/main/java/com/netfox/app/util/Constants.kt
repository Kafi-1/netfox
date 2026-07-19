package com.netfox.app.util

object Constants {
    const val PLEX_M3U_URL = "https://plex.uskamlesh3.serv00.net/playlist.m3u8"
    const val FIBWATCH_M3U_URL = "https://raw.githubusercontent.com/srhady/join_telegram_chennal-livesportsplay/refs/heads/main/latest_movies.m3u"

    const val FREE_CONTENT_LIMIT = 50
    const val PAGE_SIZE = 25
    const val DEVICE_LIMIT_DEFAULT = 2

    const val PREF_NAME = "netfox_prefs"
    const val PREF_USER_ID = "user_id"
    const val PREF_DEVICE_ID = "device_id"
    const val PREF_USER_PLAN = "user_plan"
    const val PREF_USER_NAME = "user_name"
    const val PREF_USER_EMAIL = "user_email"

    const val PLAN_GUEST = "guest"
    const val PLAN_FREE = "free"
    const val PLAN_PREMIUM = "premium"

    // Quality options
    const val QUALITY_360P = "360p"
    const val QUALITY_480P = "480p"
    const val QUALITY_720P = "720p"
    const val QUALITY_1080P = "1080p"
    const val QUALITY_4K = "4K"

    val GUEST_QUALITIES = listOf(QUALITY_360P, QUALITY_480P, QUALITY_720P)
    val PREMIUM_QUALITIES = listOf(QUALITY_360P, QUALITY_480P, QUALITY_720P, QUALITY_1080P, QUALITY_4K)
}
