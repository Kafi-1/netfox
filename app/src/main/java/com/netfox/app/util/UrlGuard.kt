package com.netfox.app.util

import java.net.URI

/**
 * Small, dependency-free helpers for validating URLs before they are loaded
 * in-app. Centralised so the WebView never loads a domain outside an
 * approved allowlist and never sends a plain HTML page to ExoPlayer.
 */
object UrlGuard {

    private val MEDIA_EXTENSIONS = listOf(
        ".m3u8", ".mpd", ".mp4", ".mkv", ".webm", ".mov", ".m4v", ".ts", ".avi"
    )

    /** Lower-cased host of an absolute http(s) URL, or null. */
    fun hostOf(url: String): String? = try {
        URI(url).host?.lowercase()
    } catch (_: Exception) {
        null
    }

    /** Last two labels of a host, e.g. "www.youtube.com" -> "youtube.com". */
    fun registrableDomain(host: String): String {
        val labels = host.trim('.').split('.')
        return if (labels.size <= 2) host.trim('.')
        else labels.takeLast(2).joinToString(".")
    }

    /** Build the default allowlist (registrable domain) from a provider URL. */
    fun defaultAllowedDomains(websiteUrl: String): List<String> {
        val host = hostOf(websiteUrl) ?: return emptyList()
        return listOf(registrableDomain(host))
    }

    fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    /**
     * True when [url]'s host is equal to, or a subdomain of, any allowlisted
     * domain. Non-http(s) or host-less URLs are treated as not allowed.
     */
    fun isAllowed(url: String, allowedDomains: List<String>): Boolean {
        if (!isHttpUrl(url)) return false
        val host = hostOf(url) ?: return false
        return allowedDomains.any { domain ->
            val d = domain.lowercase()
            host == d || host.endsWith(".$d")
        }
    }

    /** True only for direct media URLs (HLS/DASH/progressive), never for HTML pages. */
    fun isMediaUrl(url: String): Boolean {
        if (!isHttpUrl(url)) return false
        val path = try {
            URI(url).path?.lowercase() ?: ""
        } catch (_: Exception) {
            url.lowercase()
        }
        return MEDIA_EXTENSIONS.any { path.endsWith(it) }
    }

    /**
     * Schemes that may be handed to the OS (browser / dialer / mail).
     * Everything else (intent://, javascript:, file:, content:, data: ...) is
     * blocked so untrusted pages cannot launch arbitrary components.
     */
    fun isExternallyLaunchableScheme(url: String): Boolean {
        val scheme = try {
            URI(url).scheme?.lowercase() ?: return false
        } catch (_: Exception) {
            return false
        }
        return scheme == "http" || scheme == "https" || scheme == "mailto" || scheme == "tel"
    }
}