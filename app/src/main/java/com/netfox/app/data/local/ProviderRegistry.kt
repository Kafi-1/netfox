package com.netfox.app.data.local

import android.content.Context
import com.netfox.app.data.model.PlaybackMode
import com.netfox.app.data.model.StreamingProvider
import com.netfox.app.data.model.VerificationStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local, file-backed store for the Streaming Hub provider registry.
 *
 * Providers are plain configuration data: they can be added, edited, disabled
 * or removed here without touching the WebView or player code. Seeded once
 * from [ProviderDefaults]; call [resetToDefaults] to re-seed.
 */
object ProviderRegistry {

    private const val FILE_NAME = "streaming_providers.json"
    private const val RECENTS_PREFS = "streaming_hub_recents"
    private const val RECENTS_KEY = "recent_ids"
    private const val MAX_RECENTS = 12

    // ---------------------------------------------------------------- reading

    @Synchronized
    fun getAll(context: Context): List<StreamingProvider> = loadOrSeed(context)

    @Synchronized
    fun getEnabled(context: Context): List<StreamingProvider> =
        loadOrSeed(context).filter { it.isEnabled }

    @Synchronized
    fun getById(context: Context, providerId: String): StreamingProvider? =
        loadOrSeed(context).firstOrNull { it.providerId == providerId }

    @Synchronized
    fun getFavorites(context: Context): List<StreamingProvider> =
        loadOrSeed(context).filter { it.isEnabled && it.isFavorite }

    @Synchronized
    fun getFeatured(context: Context): List<StreamingProvider> =
        loadOrSeed(context).filter { it.isEnabled && it.isFeatured }

    @Synchronized
    fun getByCategory(context: Context, categoryId: String): List<StreamingProvider> =
        loadOrSeed(context).filter { it.isEnabled && it.categories().any { c -> c.id == categoryId } }

    @Synchronized
    fun search(context: Context, query: String): List<StreamingProvider> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return getEnabled(context)
        return loadOrSeed(context).filter { provider ->
            provider.isEnabled && (
                provider.providerName.lowercase().contains(q) ||
                    provider.description.lowercase().contains(q) ||
                    provider.categories().any { it.displayName.lowercase().contains(q) }
                )
        }
    }

    // ---------------------------------------------------------------- writing

    @Synchronized
    fun setFavorite(context: Context, providerId: String, favorite: Boolean) {
        val list = loadOrSeed(context).toMutableList()
        val idx = list.indexOfFirst { it.providerId == providerId }
        if (idx < 0) return
        list[idx] = list[idx].copy(isFavorite = favorite)
        persist(context, list)
    }

    @Synchronized
    fun setEnabled(context: Context, providerId: String, enabled: Boolean) {
        val list = loadOrSeed(context).toMutableList()
        val idx = list.indexOfFirst { it.providerId == providerId }
        if (idx < 0) return
        list[idx] = list[idx].copy(isEnabled = enabled)
        persist(context, list)
    }

    @Synchronized
    fun addOrUpdate(context: Context, provider: StreamingProvider) {
        val list = loadOrSeed(context).toMutableList()
        val idx = list.indexOfFirst { it.providerId == provider.providerId }
        if (idx >= 0) list[idx] = provider else list.add(provider)
        persist(context, list)
    }

    @Synchronized
    fun remove(context: Context, providerId: String) {
        val list = loadOrSeed(context).toMutableList()
        list.removeAll { it.providerId == providerId }
        persist(context, list)
    }

    @Synchronized
    fun resetToDefaults(context: Context) {
        persist(context, ProviderDefaults.providers())
        clearRecents(context)
    }

    // ---------------------------------------------------------------- recents

    fun markOpened(context: Context, providerId: String) {
        val prefs = context.getSharedPreferences(RECENTS_PREFS, Context.MODE_PRIVATE)
        val ids = readRecentIds(prefs).toMutableList()
        ids.remove(providerId)
        ids.add(0, providerId)
        while (ids.size > MAX_RECENTS) ids.removeAt(ids.size - 1)
        prefs.edit().putString(RECENTS_KEY, JSONArray(ids).toString()).apply()
    }

    fun getRecentlyOpened(context: Context): List<StreamingProvider> {
        val prefs = context.getSharedPreferences(RECENTS_PREFS, Context.MODE_PRIVATE)
        val ids = readRecentIds(prefs)
        if (ids.isEmpty()) return emptyList()
        val all = loadOrSeed(context).associateBy { it.providerId }
        return ids.mapNotNull { all[it] }
    }

    private fun clearRecents(context: Context) {
        context.getSharedPreferences(RECENTS_PREFS, Context.MODE_PRIVATE)
            .edit().remove(RECENTS_KEY).apply()
    }

    private fun readRecentIds(prefs: android.content.SharedPreferences): List<String> {
        val raw = prefs.getString(RECENTS_KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---------------------------------------------------------------- storage

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    private fun loadOrSeed(context: Context): List<StreamingProvider> {
        val f = file(context)
        if (!f.exists()) {
            val seeded = ProviderDefaults.providers()
            persist(context, seeded)
            return seeded
        }
        return try {
            val arr = JSONArray(f.readText())
            val existing = (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            val merged = mergeDefaults(existing)
            if (merged.size != existing.size) persist(context, merged)
            merged
        } catch (_: Exception) {
            val seeded = ProviderDefaults.providers()
            persist(context, seeded)
            seeded
        }
    }

    /**
     * Appends any default providers not already present, without touching
     * existing entries. This adds new providers on app upgrade while
     * preserving user favorites, enable/disable state and other edits.
     */
    private fun mergeDefaults(existing: List<StreamingProvider>): List<StreamingProvider> {
        val ids = existing.map { it.providerId }.toHashSet()
        val additions = ProviderDefaults.providers().filter { !ids.contains(it.providerId) }
        return if (additions.isEmpty()) existing else existing + additions
    }

    private fun persist(context: Context, providers: List<StreamingProvider>) {
        try {
            val arr = JSONArray()
            providers.forEach { arr.put(toJson(it)) }
            file(context).writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun toJson(p: StreamingProvider): JSONObject = JSONObject().apply {
        put("providerId", p.providerId)
        put("providerName", p.providerName)
        put("websiteUrl", p.websiteUrl)
        put("categoryIds", JSONArray(p.categoryIds))
        put("logoUrl", p.logoUrl)
        put("description", p.description)
        put("playbackMode", p.playbackMode.name)
        put("supportedRegions", JSONArray(p.supportedRegions))
        put("requiresAccount", p.requiresAccount)
        put("isEnabled", p.isEnabled)
        put("isFavorite", p.isFavorite)
        put("isFeatured", p.isFeatured)
        put("allowedDomains", JSONArray(p.allowedDomains))
        put("directMediaUrl", p.directMediaUrl)
        put("languages", JSONArray(p.languages))
        put("hasFreeContent", p.hasFreeContent)
        put("regionRestricted", p.regionRestricted)
        put("userAgent", p.userAgent)
        put("verificationStatus", p.verificationStatus.name)
    }

    private fun fromJson(o: JSONObject): StreamingProvider = StreamingProvider(
        providerId = o.getString("providerId"),
        providerName = o.getString("providerName"),
        websiteUrl = o.getString("websiteUrl"),
        categoryIds = readStringList(o.optJSONArray("categoryIds")),
        logoUrl = o.optString("logoUrl", ""),
        description = o.optString("description", ""),
        playbackMode = try {
            PlaybackMode.valueOf(o.optString("playbackMode", PlaybackMode.WEBVIEW.name))
        } catch (_: Exception) {
            PlaybackMode.WEBVIEW
        },
        supportedRegions = readStringList(o.optJSONArray("supportedRegions")),
        requiresAccount = o.optBoolean("requiresAccount", false),
        isEnabled = o.optBoolean("isEnabled", true),
        isFavorite = o.optBoolean("isFavorite", false),
        isFeatured = o.optBoolean("isFeatured", false),
        allowedDomains = readStringList(o.optJSONArray("allowedDomains")),
        directMediaUrl = o.optString("directMediaUrl", ""),
        languages = readStringList(o.optJSONArray("languages")),
        hasFreeContent = o.optBoolean("hasFreeContent", true),
        regionRestricted = o.optBoolean("regionRestricted", false),
        userAgent = o.optString("userAgent", ""),
        verificationStatus = try {
            VerificationStatus.valueOf(
                o.optString("verificationStatus", VerificationStatus.UNVERIFIED.name)
            )
        } catch (_: Exception) {
            VerificationStatus.UNVERIFIED
        }
    )

    private fun readStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optString(it, "") }.filter { it.isNotEmpty() }
    }
}