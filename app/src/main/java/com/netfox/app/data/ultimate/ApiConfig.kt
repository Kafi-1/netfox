package com.netfox.app.data.ultimate

import android.content.Context
import android.content.SharedPreferences

enum class ApiRouteMode {
    AUTO_RESILIENT,
    AONEROOM_BFF,
    ANIBOX_V1;

    companion object {
        fun fromName(name: String?): ApiRouteMode =
            values().firstOrNull { it.name == name } ?: AUTO_RESILIENT
    }
}

data class ApiConfiguration(
    val baseUrl: String = "",
    val routeMode: ApiRouteMode = ApiRouteMode.AUTO_RESILIENT,
    val language: String = "en",
    val authToken: String = "",
    val cookieHeader: String = "",
    val referer: String = "",
    val forceStaging: Boolean = false
)

object ApiConfigManager {
    private const val PREF_NAME = "ultimate_stream_api_prefs"
    private const val KEY_ENABLED = "ultimate_source_enabled"
    private const val KEY_BASE_URL = "api_base_url"
    private const val KEY_ROUTE_MODE = "api_route_mode"
    private const val KEY_LANGUAGE = "api_language"
    private const val KEY_AUTH_TOKEN = "api_auth_token"
    private const val KEY_COOKIE = "api_cookie"
    private const val KEY_REFERER = "api_referer"
    private const val KEY_FORCE_STAGING = "api_force_staging"
    private const val KEY_ENABLED_DEFAULT_V2 = "ultimate_enabled_default_v2"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isUltimateEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    /** One-time migration: Ultimate is the primary source now, so switch it on for existing installs. */
    fun ensureUltimateEnabledByDefault(context: Context) {
        val p = prefs(context)
        if (!p.getBoolean(KEY_ENABLED_DEFAULT_V2, false)) {
            p.edit()
                .putBoolean(KEY_ENABLED, true)
                .putBoolean(KEY_ENABLED_DEFAULT_V2, true)
                .apply()
        }
    }

    fun setUltimateEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun getConfig(context: Context): ApiConfiguration {
        val p = prefs(context)
        return ApiConfiguration(
            baseUrl = p.getString(KEY_BASE_URL, "") ?: "",
            routeMode = ApiRouteMode.fromName(p.getString(KEY_ROUTE_MODE, null)),
            language = p.getString(KEY_LANGUAGE, "en") ?: "en",
            authToken = p.getString(KEY_AUTH_TOKEN, "") ?: "",
            cookieHeader = p.getString(KEY_COOKIE, "") ?: "",
            referer = p.getString(KEY_REFERER, "") ?: "",
            forceStaging = p.getBoolean(KEY_FORCE_STAGING, false)
        )
    }

    fun saveConfig(context: Context, config: ApiConfiguration) {
        prefs(context).edit()
            .putString(KEY_BASE_URL, config.baseUrl.trim())
            .putString(KEY_ROUTE_MODE, config.routeMode.name)
            .putString(KEY_LANGUAGE, config.language.trim().ifEmpty { "en" })
            .putString(KEY_AUTH_TOKEN, config.authToken.trim())
            .putString(KEY_COOKIE, config.cookieHeader.trim())
            .putString(KEY_REFERER, config.referer.trim())
            .putBoolean(KEY_FORCE_STAGING, config.forceStaging)
            .apply()
    }
}
