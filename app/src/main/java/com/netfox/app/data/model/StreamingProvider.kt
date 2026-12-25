package com.netfox.app.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * How a provider is opened from the hub.
 *  - WEBVIEW : open the official website inside Netfox.
 *  - NATIVE  : play a direct, provider-authorised media URL with the Media3 player.
 *  - EXTERNAL: open the official site/app in the device browser.
 */
enum class PlaybackMode { WEBVIEW, NATIVE, EXTERNAL }

/**
 * Result of provider verification. Only [WEBSITE_REACHABLE] and below imply
 * anything about reachability; none of these except [VIDEO_PLAYBACK_TESTED]
 * imply that actual video playback was confirmed.
 */
enum class VerificationStatus {
    UNVERIFIED,
    URL_VERIFIED,
    WEBSITE_REACHABLE,
    WEBVIEW_TESTED,
    VIDEO_PLAYBACK_TESTED,
    EXTERNAL_ONLY,
    REGION_RESTRICTED,
    REQUIRES_ACCOUNT,
    UNAVAILABLE
}

/**
 * A configurable streaming website provider. Everything here is data — no
 * provider-specific behaviour is hardcoded in UI or player code.
 */
@Parcelize
data class StreamingProvider(
    val providerId: String,
    val providerName: String,
    val websiteUrl: String,
    val categoryIds: List<String> = emptyList(),
    val logoUrl: String = "",
    val description: String = "",
    val playbackMode: PlaybackMode = PlaybackMode.WEBVIEW,
    val supportedRegions: List<String> = emptyList(),
    val requiresAccount: Boolean = false,
    val isEnabled: Boolean = true,
    val isFavorite: Boolean = false,
    val isFeatured: Boolean = false,
    /** Domains kept inside the WebView; anything else opens externally. */
    val allowedDomains: List<String> = emptyList(),
    /**
     * Only set for direct media (HLS/DASH/progressive) a provider explicitly
     * authorises. Never an HTML page URL.
     */
    val directMediaUrl: String = "",
    /** Provider *offers* content in these languages (not every title has them). */
    val languages: List<String> = emptyList(),
    /** Some or all catalogue is free (incl. ad-supported). */
    val hasFreeContent: Boolean = true,
    /** Provider geo-restricts access in at least some regions. */
    val regionRestricted: Boolean = false,
    /** Optional custom User-Agent applied to the in-app WebView. */
    val userAgent: String = "",
    val verificationStatus: VerificationStatus = VerificationStatus.UNVERIFIED
) : Parcelable {

    fun categories(): List<ProviderCategory> =
        categoryIds.mapNotNull { ProviderCategory.fromId(it) }

    fun languageTags(): List<ProviderLanguage> =
        languages.mapNotNull { ProviderLanguage.fromId(it) }

    /** Two-character label used for clean text-based branding when no logo is set. */
    fun initials(): String {
        val cleaned = providerName.trim()
        if (cleaned.isEmpty()) return "?"
        val parts = cleaned.split(' ').filter { it.isNotBlank() }
        return if (parts.size >= 2) {
            (parts[0].take(1) + parts[1].take(1)).uppercase()
        } else {
            cleaned.take(2).uppercase()
        }
    }
}