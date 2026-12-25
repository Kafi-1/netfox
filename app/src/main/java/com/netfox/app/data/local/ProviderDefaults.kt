package com.netfox.app.data.local

import com.netfox.app.data.model.PlaybackMode
import com.netfox.app.data.model.ProviderCategory
import com.netfox.app.data.model.StreamingProvider
import com.netfox.app.data.model.VerificationStatus
import com.netfox.app.util.UrlGuard

/**
 * Seed list of official, legal streaming / discovery websites.
 *
 * Only public website entry URLs are stored. Playback is performed by the
 * provider's own site inside the WebView (or in the external browser for
 * providers that require their app / institutional login). No stream URLs,
 * tokens or protected endpoints are embedded here.
 *
 * `logoUrl` is intentionally left empty so the UI renders clean, text-based
 * branding instead of placeholder or unofficial logos.
 *
 * `status` reports reachability from an automated HTTP check, NOT whether
 * video actually plays. `WEBVIEW_TESTED` / `VIDEO_PLAYBACK_TESTED` are only
 * set when a human has verified them on a device.
 */
object ProviderDefaults {

    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Mobile Safari/537.36"

    fun providers(): List<StreamingProvider> = buildList {
        // ============================================================ NETMIRROR (in-app web app)
        add(p(
            "netmirror", "NetMirror", "https://netmirror.app/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.INTERNATIONAL_MOVIES,
                ProviderCategory.INTERNATIONAL_TV, ProviderCategory.HINDI_MOVIES,
                ProviderCategory.BOLLYWOOD_MOVIES, ProviderCategory.HINDI_WEB_SERIES,
                ProviderCategory.BENGALI_MOVIES, ProviderCategory.ANIME_JAPANESE,
                ProviderCategory.ANIME_HINDI_DUB),
            desc = "NetMirror — Netflix-style movies, series and anime inside the in-app browser.",
            languages = listOf("english", "hindi", "bengali"),
            featured = true,
            allowedDomains = listOf("netmirror.app", "netmirror.gg", "net11.cc"),
            userAgent = MOBILE_UA,
            status = VerificationStatus.WEBVIEW_TESTED
        ))

        // ============================================================ GLOBAL MOVIES & SERIES
        add(p(
            "tubi", "Tubi", "https://tubitv.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.INTERNATIONAL_MOVIES,
                ProviderCategory.REALITY_SHOWS),
            desc = "Free, ad-supported movies and TV shows.",
            languages = listOf("english", "spanish"), featured = true
        ))
        add(p(
            "plex", "Plex", "https://watch.plex.tv/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.INTERNATIONAL_MOVIES),
            desc = "Free streaming titles; a free Plex account is required to watch.",
            requiresAccount = true, languages = listOf("english"), featured = true
        ))
        add(p(
            "pluto", "Pluto TV", "https://pluto.tv/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.LIVE_TV),
            desc = "Free, ad-supported live TV and on-demand movies.",
            languages = listOf("english", "spanish"), featured = true
        ))
        add(p(
            "xumo", "Xumo Play", "https://play.xumo.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.LIVE_TV),
            desc = "Free ad-supported streaming and live channels.",
            languages = listOf("english")
        ))
        add(p(
            "roku", "The Roku Channel", "https://therokuchannel.roku.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.LIVE_TV),
            desc = "Free movies, shows and live TV; a Roku account is required.",
            requiresAccount = true, languages = listOf("english")
        ))
        add(p(
            "filmzie", "Filmzie", "https://filmzie.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.INTERNATIONAL_MOVIES),
            desc = "Free, ad-supported movies.",
            languages = listOf("english")
        ))
        add(p(
            "rakuten", "Rakuten TV", "https://www.rakuten.tv/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.INTERNATIONAL_MOVIES),
            desc = "Rental / free titles; a Rakuten account is required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("english")
        ))
        add(p(
            "filmrise", "FilmRise", "https://filmrise.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.DOCUMENTARY),
            desc = "Free, ad-supported films and series.",
            languages = listOf("english")
        ))
        add(p(
            "shout-tv", "Shout! TV", "https://shout-tv.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.DOCUMENTARY, ProviderCategory.REALITY_SHOWS),
            desc = "Ad-supported and subscription cult films and series.",
            languages = listOf("english")
        ))
        add(p(
            "archive", "Internet Archive", "https://archive.org/details/movies",
            cats = listOf(ProviderCategory.PUBLIC_DOMAIN, ProviderCategory.HOLLYWOOD_MOVIES,
                ProviderCategory.INTERNATIONAL_MOVIES, ProviderCategory.DOCUMENTARY,
                ProviderCategory.SHORT_FILMS),
            desc = "Public-domain and openly licensed films, TV and audio.",
            languages = listOf("english"), featured = true
        ))
        add(p(
            "youtube-movies", "YouTube Movies", "https://www.youtube.com/feed/storefront",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.INTERNATIONAL_MOVIES),
            desc = "Free-with-ads films plus rentals and purchases on YouTube.",
            languages = listOf("english", "hindi")
        ))
        add(p(
            "netflix", "Netflix", "https://www.netflix.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.INTERNATIONAL_MOVIES,
                ProviderCategory.INTERNATIONAL_TV, ProviderCategory.K_DRAMA,
                ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB,
                ProviderCategory.ANIME_HINDI_DUB, ProviderCategory.DOCUMENTARY,
                ProviderCategory.ADULT_ANIMATION),
            desc = "Subscription streaming. The largest catalogue; regions vary.",
            requiresAccount = true, free = false, region = true,
            languages = listOf("english", "hindi", "spanish", "french", "japanese", "korean"),
            featured = true
        ))
        add(p(
            "prime-video", "Prime Video", "https://www.primevideo.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.INTERNATIONAL_MOVIES,
                ProviderCategory.INTERNATIONAL_TV, ProviderCategory.K_DRAMA,
                ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB,
                ProviderCategory.ANIME_HINDI_DUB, ProviderCategory.ADULT_ANIMATION),
            desc = "Subscription and store titles. Regions vary.",
            requiresAccount = true, free = false, region = true,
            languages = listOf("english", "hindi", "japanese", "korean", "spanish", "french"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "apple-tv", "Apple TV", "https://tv.apple.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.INTERNATIONAL_TV),
            desc = "Apple TV app / Apple TV+ titles. Subscription required.",
            requiresAccount = true, free = false, region = true,
            languages = listOf("english", "spanish", "french")
        ))
        add(p(
            "paramount-plus", "Paramount+", "https://www.paramountplus.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.LIVE_TV,
                ProviderCategory.SPORTS, ProviderCategory.DOCUMENTARY),
            desc = "Subscription streaming with live channels and sports. Region-restricted.",
            requiresAccount = true, free = false, region = true,
            languages = listOf("english", "spanish"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "peacock", "Peacock", "https://www.peacocktv.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.LIVE_TV, ProviderCategory.SPORTS),
            desc = "Subscription streaming with live channels. Region-restricted.",
            requiresAccount = true, free = false, region = true,
            languages = listOf("english", "spanish")
        ))
        add(p(
            "hulu", "Hulu", "https://www.hulu.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.LIVE_TV,
                ProviderCategory.ADULT_ANIMATION),
            desc = "Subscription streaming with live TV. US region only.",
            requiresAccount = true, free = false, region = true,
            languages = listOf("english")
        ))

        // ============================================================ HINDI / INDIAN
        add(p(
            "mx-player", "Amazon MX Player", "https://www.amazon.in/minitv",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.HINDI_DUBBED_MOVIES, ProviderCategory.SOUTH_INDIAN_MOVIES,
                ProviderCategory.HINDI_WEB_SERIES, ProviderCategory.REALITY_SHOWS,
                ProviderCategory.MUSIC_CONCERTS, ProviderCategory.ANIME_HINDI_DUB),
            desc = "Free, ad-supported Indian movies, web series and live content.",
            languages = listOf("hindi", "tamil", "telugu", "english"), featured = true
        ))
        add(p(
            "jiohotstar", "JioHotstar", "https://www.hotstar.com/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.HINDI_DUBBED_MOVIES, ProviderCategory.SOUTH_INDIAN_MOVIES,
                ProviderCategory.TAMIL_MOVIES, ProviderCategory.TELUGU_MOVIES,
                ProviderCategory.MALAYALAM_MOVIES, ProviderCategory.KANNADA_MOVIES,
                ProviderCategory.ENGLISH_MOVIES, ProviderCategory.ENGLISH_TV,
                ProviderCategory.HINDI_WEB_SERIES, ProviderCategory.SPORTS,
                ProviderCategory.LIVE_TV, ProviderCategory.ANIME_JAPANESE,
                ProviderCategory.ANIME_HINDI_DUB),
            desc = "Indian streaming with sports, films and shows. Account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("hindi", "tamil", "telugu", "malayalam", "kannada", "english"),
            featured = true
        ))
        add(p(
            "sonyliv", "Sony LIV", "https://www.sonyliv.com/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.HINDI_WEB_SERIES, ProviderCategory.REALITY_SHOWS,
                ProviderCategory.SPORTS, ProviderCategory.MUSIC_CONCERTS),
            desc = "Indian originals, films and sports. Account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("hindi", "english"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "zee5", "ZEE5", "https://www.zee5.com/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.HINDI_WEB_SERIES, ProviderCategory.BENGALI_MOVIES,
                ProviderCategory.TAMIL_MOVIES, ProviderCategory.TELUGU_MOVIES,
                ProviderCategory.MALAYALAM_MOVIES, ProviderCategory.KANNADA_MOVIES,
                ProviderCategory.MUSIC_CONCERTS),
            desc = "Indian films and originals in many languages. Account required.",
            requiresAccount = true, region = true,
            languages = listOf("hindi", "bengali", "tamil", "telugu", "malayalam", "kannada", "english"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "shemaroome", "ShemarooMe", "https://www.shemaroome.com/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.BENGALI_MOVIES, ProviderCategory.MUSIC_CONCERTS),
            desc = "Bollywood and regional films; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("hindi", "bengali")
        ))
        add(p(
            "tvf-play", "TVF Play", "https://tvfplay.com/",
            cats = listOf(ProviderCategory.HINDI_WEB_SERIES, ProviderCategory.HINDI_MOVIES),
            desc = "Free Indian web series and originals from The Viral Fever.",
            languages = listOf("hindi"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "airtel-xstream", "Airtel Xstream", "https://www.airtelxstream.in/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.HINDI_WEB_SERIES, ProviderCategory.LIVE_TV,
                ProviderCategory.SPORTS, ProviderCategory.REALITY_SHOWS),
            desc = "Indian streaming and live TV; sign-in required.",
            requiresAccount = true,
            languages = listOf("hindi", "english")
        ))
        add(p(
            "rajshri", "Rajshri", "https://www.rajshri.com/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.MUSIC_CONCERTS),
            desc = "Classic and family Hindi films and music; free catalogue available.",
            languages = listOf("hindi")
        ))
        add(p(
            "eros-now", "Eros Now", "https://erosnow.com/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.MUSIC_CONCERTS),
            desc = "Bollywood films and music; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("hindi")
        ))
        add(p(
            "ultra-play", "Ultra Play", "https://www.ultraplay.in/",
            cats = listOf(ProviderCategory.HINDI_MOVIES, ProviderCategory.BOLLYWOOD_MOVIES,
                ProviderCategory.TAMIL_MOVIES, ProviderCategory.TELUGU_MOVIES,
                ProviderCategory.MALAYALAM_MOVIES, ProviderCategory.KANNADA_MOVIES),
            desc = "Hindi and South Indian library films across languages.",
            languages = listOf("hindi", "tamil", "telugu", "malayalam", "kannada")
        ))
        add(p(
            "sun-nxt", "Sun NXT", "https://www.sunnxt.com/",
            cats = listOf(ProviderCategory.TAMIL_MOVIES, ProviderCategory.TELUGU_MOVIES,
                ProviderCategory.MALAYALAM_MOVIES, ProviderCategory.KANNADA_MOVIES,
                ProviderCategory.LIVE_TV, ProviderCategory.MUSIC_CONCERTS),
            desc = "South Indian films, TV and live channels. Account required.",
            requiresAccount = true, region = true,
            languages = listOf("tamil", "telugu", "malayalam", "kannada")
        ))
        add(p(
            "manoramamax", "ManoramaMAX", "https://www.manoramamax.com/",
            cats = listOf(ProviderCategory.MALAYALAM_MOVIES, ProviderCategory.MUSIC_CONCERTS),
            desc = "Malayalam films and shows; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("malayalam")
        ))
        add(p(
            "aha", "aha", "https://www.aha.video/",
            cats = listOf(ProviderCategory.TELUGU_MOVIES, ProviderCategory.TAMIL_MOVIES),
            desc = "Telugu and Tamil films and shows; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("telugu", "tamil")
        ))

        // ============================================================ BANGLA
        add(p(
            "chorki", "Chorki", "https://www.chorki.com/",
            cats = listOf(ProviderCategory.BENGALI_MOVIES, ProviderCategory.MUSIC_CONCERTS),
            desc = "Bangla originals and films; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("bengali"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "hoichoi", "Hoichoi", "https://www.hoichoi.tv/",
            cats = listOf(ProviderCategory.BENGALI_MOVIES, ProviderCategory.INTERNATIONAL_TV),
            desc = "Bengali films and web series; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("bengali")
        ))
        add(p(
            "bongo", "Bongo", "https://bongobd.com/",
            cats = listOf(ProviderCategory.BENGALI_MOVIES, ProviderCategory.MUSIC_CONCERTS),
            desc = "Bengali entertainment with free content; regions vary.",
            region = true, languages = listOf("bengali")
        ))
        add(p(
            "bioscope", "Bioscope", "https://www.bioscopeplus.com/",
            cats = listOf(ProviderCategory.BENGALI_MOVIES),
            desc = "Bengali films and originals; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("bengali")
        ))
        add(p(
            "youtube", "YouTube", "https://www.youtube.com/",
            cats = listOf(ProviderCategory.SHORT_FILMS, ProviderCategory.MUSIC_CONCERTS,
                ProviderCategory.EDUCATIONAL, ProviderCategory.SCIENCE_TECH,
                ProviderCategory.DOCUMENTARY, ProviderCategory.PUBLIC_DOMAIN,
                ProviderCategory.BENGALI_MOVIES),
            desc = "Free video platform with official movie, music and education channels.",
            languages = listOf("english", "hindi", "bengali", "tamil", "telugu", "malayalam",
                "kannada", "japanese", "korean", "chinese", "thai", "turkish", "arabic",
                "spanish", "french")
        ))

        // ============================================================ ANIME
        add(p(
            "muse-asia", "Muse Asia", "https://www.youtube.com/@MuseAsia",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB,
                ProviderCategory.ANIME_MOVIES),
            desc = "Official anime channel on YouTube.",
            languages = listOf("japanese", "english")
        ))
        add(p(
            "muse-india", "Muse India", "https://www.youtube.com/@MuseIndiaChannel",
            cats = listOf(ProviderCategory.ANIME_HINDI_DUB, ProviderCategory.ANIME_JAPANESE,
                ProviderCategory.ANIME_BANGLA_SUB),
            desc = "Official Muse channel for India — some titles with Hindi dubs. Audio varies by title.",
            languages = listOf("hindi", "japanese", "bengali")
        ))
        add(p(
            "ani-one", "Ani-One Asia", "https://www.youtube.com/@AniOneAsia",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB),
            desc = "Official anime channel on YouTube.",
            languages = listOf("japanese", "english")
        ))
        add(p(
            "ani-one-india", "Ani-One India", "https://www.youtube.com/@AniOneIndia",
            cats = listOf(ProviderCategory.ANIME_HINDI_DUB, ProviderCategory.ANIME_JAPANESE),
            desc = "Official Ani-One channel for India — some Hindi dubs. Audio varies by title.",
            languages = listOf("hindi", "japanese")
        ))
        add(p(
            "gundam-info", "GundamInfo", "https://www.youtube.com/@GundamInfo",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB),
            desc = "Official Gundam channel on YouTube.",
            languages = listOf("japanese", "english")
        ))
        add(p(
            "pokemon-asia", "Pokémon Asia Official", "https://www.youtube.com/@PokemonAsiaOfficial",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB,
                ProviderCategory.ANIME_HINDI_DUB, ProviderCategory.ANIME_BANGLA_SUB,
                ProviderCategory.KIDS_ANIMATION),
            desc = "Official Pokémon Asia channel. Audio languages vary by upload.",
            languages = listOf("japanese", "english", "hindi", "bengali")
        ))
        add(p(
            "retrocrush", "RetroCrush", "https://www.retrocrush.tv/",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB),
            desc = "Retro anime streaming; a free account is required.",
            requiresAccount = true, languages = listOf("japanese", "english")
        ))
        add(p(
            "bilibili", "Bilibili", "https://www.bilibili.tv/",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB,
                ProviderCategory.INTERNATIONAL_TV),
            desc = "Asian animation and drama streaming.",
            languages = listOf("japanese", "chinese", "english")
        ))
        add(p(
            "anime-planet", "Anime-Planet", "https://www.anime-planet.com/",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB,
                ProviderCategory.ANIME_MOVIES),
            desc = "Anime catalogue with streaming; a free account is required.",
            requiresAccount = true, languages = listOf("japanese", "english"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "crunchyroll", "Crunchyroll", "https://www.crunchyroll.com/",
            cats = listOf(ProviderCategory.ANIME_JAPANESE, ProviderCategory.ANIME_ENGLISH_DUB,
                ProviderCategory.ANIME_HINDI_DUB, ProviderCategory.ANIME_MOVIES),
            desc = "Anime streaming; subscription required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("japanese", "english", "hindi"), featured = true
        ))

        // ============================================================ ASIAN DRAMA
        add(p(
            "viki", "Viki", "https://www.viki.com/",
            cats = listOf(ProviderCategory.K_DRAMA, ProviderCategory.C_DRAMA,
                ProviderCategory.J_DRAMA, ProviderCategory.THAI_DRAMA,
                ProviderCategory.TURKISH_DRAMA, ProviderCategory.INTERNATIONAL_TV),
            desc = "Asian dramas; a free account is required.",
            requiresAccount = true,
            languages = listOf("korean", "chinese", "japanese", "thai", "turkish", "english"),
            featured = true
        ))
        add(p(
            "wetv", "WeTV", "https://wetv.vip/",
            cats = listOf(ProviderCategory.C_DRAMA, ProviderCategory.K_DRAMA,
                ProviderCategory.THAI_DRAMA, ProviderCategory.INTERNATIONAL_TV),
            desc = "Asian drama streaming; account required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("chinese", "korean", "thai")
        ))
        add(p(
            "iqiyi", "iQIYI", "https://www.iq.com/",
            cats = listOf(ProviderCategory.C_DRAMA, ProviderCategory.K_DRAMA,
                ProviderCategory.J_DRAMA, ProviderCategory.THAI_DRAMA),
            desc = "Asian drama and film streaming; account required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("chinese", "korean", "japanese", "thai")
        ))
        add(p(
            "viu", "Viu", "https://www.viu.com/",
            cats = listOf(ProviderCategory.K_DRAMA, ProviderCategory.C_DRAMA,
                ProviderCategory.J_DRAMA, ProviderCategory.THAI_DRAMA),
            desc = "Asian drama streaming; account required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("korean", "chinese", "japanese", "thai")
        ))
        add(p(
            "kbs-world", "KBS World", "https://www.youtube.com/@KBSWORLDTV",
            cats = listOf(ProviderCategory.K_DRAMA),
            desc = "Official KBS World channel on YouTube.",
            languages = listOf("korean", "english")
        ))
        add(p(
            "kocowa", "KOCOWA", "https://www.kocowa.com/",
            cats = listOf(ProviderCategory.K_DRAMA),
            desc = "Korean drama streaming; account required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("korean", "english"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "youku", "YOUKU", "https://www.youku.tv/",
            cats = listOf(ProviderCategory.C_DRAMA),
            desc = "Chinese drama streaming; account required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("chinese")
        ))
        add(p(
            "mangotv", "MangoTV", "https://w.mgtv.com/",
            cats = listOf(ProviderCategory.C_DRAMA),
            desc = "Chinese drama streaming; account required. Region-restricted.",
            requiresAccount = true, region = true,
            languages = listOf("chinese")
        ))
        add(p(
            "tencent-video", "Tencent Video", "https://v.qq.com/",
            cats = listOf(ProviderCategory.C_DRAMA, ProviderCategory.ANIME_JAPANESE,
                ProviderCategory.INTERNATIONAL_TV),
            desc = "Chinese films, dramas and animation; account required; regions vary.",
            requiresAccount = true, region = true,
            languages = listOf("chinese")
        ))
        add(p(
            "nhk-world", "NHK World", "https://www3.nhk.or.jp/nhkworld/",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HISTORY_NATURE,
                ProviderCategory.J_DRAMA, ProviderCategory.INTERNATIONAL_TV),
            desc = "Japan's public broadcaster international service; free.",
            languages = listOf("japanese", "english")
        ))

        // ============================================================ CARTOONS & KIDS
        add(p(
            "wb-kids", "WB Kids", "https://www.youtube.com/@WBKids",
            cats = listOf(ProviderCategory.CARTOON, ProviderCategory.KIDS_ANIMATION),
            desc = "Official Warner Bros. Kids channel on YouTube.",
            languages = listOf("english")
        ))
        add(p(
            "cartoon-network", "Cartoon Network", "https://www.youtube.com/@CartoonNetwork",
            cats = listOf(ProviderCategory.CARTOON, ProviderCategory.KIDS_ANIMATION),
            desc = "Official Cartoon Network channel on YouTube.",
            languages = listOf("english")
        ))
        add(p(
            "wildbrain", "WildBrain", "https://www.youtube.com/@WildBrain",
            cats = listOf(ProviderCategory.CARTOON, ProviderCategory.KIDS_ANIMATION),
            desc = "Official WildBrain kids channel on YouTube.",
            languages = listOf("english")
        ))
        add(p(
            "peppa-pig", "Peppa Pig", "https://www.youtube.com/@PeppaPigOfficial",
            cats = listOf(ProviderCategory.CARTOON, ProviderCategory.KIDS_ANIMATION),
            desc = "Official Peppa Pig channel on YouTube.",
            languages = listOf("english")
        ))
        add(p(
            "pbs-kids", "PBS Kids", "https://pbskids.org/",
            cats = listOf(ProviderCategory.KIDS_ANIMATION, ProviderCategory.CARTOON,
                ProviderCategory.EDUCATIONAL),
            desc = "Free kids videos and games from PBS.",
            languages = listOf("english")
        ))
        add(p(
            "disney-plus", "Disney+", "https://www.disneyplus.com/",
            cats = listOf(ProviderCategory.CARTOON, ProviderCategory.KIDS_ANIMATION,
                ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES,
                ProviderCategory.ENGLISH_TV, ProviderCategory.ANIME_JAPANESE,
                ProviderCategory.ANIME_ENGLISH_DUB, ProviderCategory.ADULT_ANIMATION),
            desc = "Disney, Pixar, Marvel, Star Wars and more. Subscription; regions vary.",
            requiresAccount = true, free = false, region = true,
            languages = listOf("english", "spanish", "french", "hindi", "japanese")
        ))
        add(p(
            "pokemon", "Pokémon", "https://www.pokemon.com/",
            cats = listOf(ProviderCategory.CARTOON, ProviderCategory.KIDS_ANIMATION,
                ProviderCategory.ANIME_JAPANESE),
            desc = "Official Pokémon site with videos and episodes; free.",
            languages = listOf("english", "japanese")
        ))

        // ============================================================ DOCUMENTARY / EDUCATION
        add(p(
            "pbs-video", "PBS", "https://www.pbs.org/video/",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HISTORY_NATURE,
                ProviderCategory.ENGLISH_TV, ProviderCategory.EDUCATIONAL),
            desc = "Documentaries and shows from PBS.",
            languages = listOf("english")
        ))
        add(p(
            "natgeo", "National Geographic", "https://www.nationalgeographic.com/",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HISTORY_NATURE,
                ProviderCategory.SCIENCE_TECH),
            desc = "Documentary videos and features from National Geographic.",
            languages = listOf("english")
        ))
        add(p(
            "dw-doc", "DW Documentary", "https://www.youtube.com/@DWDocumentary",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HISTORY_NATURE,
                ProviderCategory.SCIENCE_TECH),
            desc = "Official DW Documentary channel on YouTube.",
            languages = listOf("english")
        ))
        add(p(
            "bbc-earth", "BBC Earth", "https://www.youtube.com/@BBCEarth",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HISTORY_NATURE),
            desc = "Official BBC Earth channel on YouTube.",
            languages = listOf("english")
        ))
        add(p(
            "bbc-iplayer", "BBC iPlayer", "https://www.bbc.co.uk/iplayer",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HISTORY_NATURE,
                ProviderCategory.SCIENCE_TECH, ProviderCategory.ENGLISH_TV),
            desc = "BBC on-demand; UK only. Sign-in required.",
            requiresAccount = true, region = true,
            languages = listOf("english")
        ))
        add(p(
            "arte", "ARTE", "https://www.arte.tv/",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HISTORY_NATURE,
                ProviderCategory.SCIENCE_TECH, ProviderCategory.INTERNATIONAL_MOVIES),
            desc = "European public-service culture and documentary streaming; free.",
            languages = listOf("english", "french", "spanish")
        ))
        add(p(
            "kanopy", "Kanopy", "https://www.kanopy.com/",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HOLLYWOOD_MOVIES,
                ProviderCategory.INTERNATIONAL_MOVIES),
            desc = "Streaming via a library or university card. Opens in your browser.",
            requiresAccount = true, mode = PlaybackMode.EXTERNAL,
            languages = listOf("english"),
            status = VerificationStatus.EXTERNAL_ONLY
        ))
        add(p(
            "hoopla", "Hoopla", "https://www.hoopladigital.com/",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.HOLLYWOOD_MOVIES,
                ProviderCategory.INTERNATIONAL_MOVIES),
            desc = "Borrow titles with a library card. Opens in your browser.",
            requiresAccount = true, mode = PlaybackMode.EXTERNAL,
            languages = listOf("english"),
            status = VerificationStatus.EXTERNAL_ONLY
        ))
        add(p(
            "nasa-plus", "NASA+", "https://plus.nasa.gov/",
            cats = listOf(ProviderCategory.DOCUMENTARY, ProviderCategory.SCIENCE_TECH,
                ProviderCategory.EDUCATIONAL, ProviderCategory.HISTORY_NATURE),
            desc = "Official NASA streaming of missions and science; free.",
            languages = listOf("english")
        ))

        // ============================================================ DISCOVERY
        add(p(
            "imdb", "IMDb", "https://www.imdb.com/",
            cats = listOf(ProviderCategory.MOVIE_DISCOVERY, ProviderCategory.TV_DISCOVERY),
            desc = "Discover films, TV and ratings.",
            languages = listOf("english")
        ))
        add(p(
            "tmdb", "TMDB", "https://www.themoviedb.org/",
            cats = listOf(ProviderCategory.MOVIE_DISCOVERY, ProviderCategory.TV_DISCOVERY),
            desc = "The Movie Database — metadata and discovery.",
            languages = listOf("english")
        ))
        add(p(
            "justwatch", "JustWatch", "https://www.justwatch.com/",
            cats = listOf(ProviderCategory.MOVIE_DISCOVERY, ProviderCategory.TV_DISCOVERY),
            desc = "Find where titles are legally available to stream.",
            languages = listOf("english")
        ))
        add(p(
            "tvmaze", "TVmaze", "https://www.tvmaze.com/",
            cats = listOf(ProviderCategory.TV_DISCOVERY),
            desc = "TV show and episode discovery.",
            languages = listOf("english")
        ))
        add(p(
            "trakt", "Trakt", "https://trakt.tv/",
            cats = listOf(ProviderCategory.MOVIE_DISCOVERY, ProviderCategory.TV_DISCOVERY),
            desc = "Track and discover movies and TV shows.",
            languages = listOf("english")
        ))

        // ============================================================ LIVE TV / SPORTS
        add(p(
            "samsung-tv-plus", "Samsung TV Plus", "https://www.samsungtvplus.com/",
            cats = listOf(ProviderCategory.LIVE_TV, ProviderCategory.ENGLISH_TV,
                ProviderCategory.REALITY_SHOWS),
            desc = "Free ad-supported live TV channels from Samsung.",
            languages = listOf("english", "spanish")
        ))
        add(p(
            "redbull-tv", "Red Bull TV", "https://www.redbull.com/int-en/tv/",
            cats = listOf(ProviderCategory.SPORTS, ProviderCategory.LIVE_TV,
                ProviderCategory.DOCUMENTARY),
            desc = "Free sports, action and culture streaming from Red Bull.",
            languages = listOf("english"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "fifa-plus", "FIFA+", "https://www.plus.fifa.com/",
            cats = listOf(ProviderCategory.SPORTS, ProviderCategory.LIVE_TV),
            desc = "Official FIFA streaming of matches, archives and documentaries; free.",
            languages = listOf("english", "spanish", "french", "arabic")
        ))
        add(p(
            "olympics", "Olympics.com", "https://olympics.com/",
            cats = listOf(ProviderCategory.SPORTS, ProviderCategory.DOCUMENTARY),
            desc = "Official Olympic channel with highlights and live events; free.",
            languages = listOf("english", "french", "spanish"),
            status = VerificationStatus.URL_VERIFIED
        ))
        add(p(
            "fandango-athome", "Fandango at Home", "https://www.fandangoathome.com/",
            cats = listOf(ProviderCategory.HOLLYWOOD_MOVIES, ProviderCategory.ENGLISH_MOVIES),
            desc = "Rent or buy movies (formerly Vudu); account required.",
            requiresAccount = true, free = false,
            languages = listOf("english")
        ))
    }

    private fun p(
        id: String,
        name: String,
        url: String,
        cats: List<ProviderCategory>,
        desc: String,
        mode: PlaybackMode = PlaybackMode.WEBVIEW,
        requiresAccount: Boolean = false,
        featured: Boolean = false,
        languages: List<String> = emptyList(),
        free: Boolean = true,
        region: Boolean = false,
        allowedDomains: List<String>? = null,
        userAgent: String = "",
        status: VerificationStatus = VerificationStatus.WEBSITE_REACHABLE
    ): StreamingProvider = StreamingProvider(
        providerId = id,
        providerName = name,
        websiteUrl = url,
        categoryIds = cats.map { it.id },
        logoUrl = "",
        description = desc,
        playbackMode = mode,
        supportedRegions = emptyList(),
        requiresAccount = requiresAccount,
        isEnabled = true,
        isFavorite = false,
        isFeatured = featured,
        allowedDomains = allowedDomains ?: UrlGuard.defaultAllowedDomains(url),
        directMediaUrl = "",
        languages = languages,
        hasFreeContent = free,
        regionRestricted = region,
        userAgent = userAgent,
        verificationStatus = status
    )
}