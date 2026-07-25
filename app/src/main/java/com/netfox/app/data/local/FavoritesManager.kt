package com.netfox.app.data.local

import android.content.Context
import com.netfox.app.data.model.Content
import com.netfox.app.data.model.ContentType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object FavoritesManager {

    private const val FAVORITES_FILE = "favorites.json"
    private const val MAX_FAVORITES = 200

    private fun getFile(context: Context): File =
        File(context.filesDir, FAVORITES_FILE)

    fun getFavorites(context: Context): List<Content> {
        val file = getFile(context)
        if (!file.exists()) return emptyList()

        return try {
            val json = JSONArray(file.readText())
            (0 until json.length()).map { i ->
                val obj = json.getJSONObject(i)
                Content(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    year = obj.optString("year", ""),
                    posterUrl = obj.optString("posterUrl", ""),
                    streamUrl = obj.optString("streamUrl", ""),
                    category = obj.optString("category", ""),
                    language = obj.optString("language", ""),
                    quality = obj.optString("quality", ""),
                    type = try { ContentType.valueOf(obj.optString("type", "MOVIE")) } catch (_: Exception) { ContentType.MOVIE },
                    referer = obj.optString("referer", ""),
                    subtitleUrl = obj.optString("subtitleUrl", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun isFavorite(context: Context, contentId: String): Boolean {
        return getFavorites(context).any { it.id == contentId }
    }

    fun addFavorite(context: Context, content: Content) {
        val favorites = getFavorites(context).toMutableList()
        favorites.removeAll { it.id == content.id }
        favorites.add(0, content)
        save(context, favorites.take(MAX_FAVORITES))
    }

    fun removeFavorite(context: Context, contentId: String) {
        val favorites = getFavorites(context).toMutableList()
        favorites.removeAll { it.id == contentId }
        save(context, favorites)
    }

    fun toggleFavorite(context: Context, content: Content): Boolean {
        return if (isFavorite(context, content.id)) {
            removeFavorite(context, content.id)
            false
        } else {
            addFavorite(context, content)
            true
        }
    }

    private fun save(context: Context, favorites: List<Content>) {
        val json = JSONArray()
        favorites.forEach { c ->
            json.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("year", c.year)
                put("posterUrl", c.posterUrl)
                put("streamUrl", c.streamUrl)
                put("category", c.category)
                put("language", c.language)
                put("quality", c.quality)
                put("type", c.type.name)
                put("referer", c.referer)
                put("subtitleUrl", c.subtitleUrl)
            })
        }
        getFile(context).writeText(json.toString())
    }
}
