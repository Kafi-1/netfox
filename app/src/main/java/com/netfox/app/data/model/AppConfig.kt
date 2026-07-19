package com.netfox.app.data.model

data class AppConfig(
    val m3uSources: List<String> = listOf(
        "https://plex.uskamlesh3.serv00.net/playlist.m3u8",
        "https://raw.githubusercontent.com/srhady/join_telegram_chennal-livesportsplay/refs/heads/main/latest_movies.m3u"
    ),
    val freeContentPerCategory: Int = 3,
    val expireMessage: String = "Your subscription has expired. Please renew to continue watching.",
    val appVersion: String = "1.0.0"
)
