package com.netfox.app.util

object Constants {
    const val CHANNELS_BASE_URL = "https://kafi-1.github.io/netfox-files/"
    const val INDEX_URL = CHANNELS_BASE_URL + "index.json"

    const val FREE_CONTENT_LIMIT = 50
    const val PAGE_SIZE = 25
    const val DEVICE_LIMIT_DEFAULT = 2

    const val PREF_NAME = "netfox_prefs"
    const val PREF_USER_ID = "user_id"
    const val PREF_DEVICE_ID = "device_id"
    const val PREF_USER_PLAN = "user_plan"
    const val PREF_USER_NAME = "user_name"
    const val PREF_USER_EMAIL = "user_email"
    const val PREF_EXPIRY_DATE = "expiry_date"

    const val PREF_PLAYBACK_SPEED = "playback_speed"
    const val PREF_SUBTITLES_ENABLED = "subtitles_enabled"
    const val PREF_ASPECT_INDEX = "aspect_index"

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
