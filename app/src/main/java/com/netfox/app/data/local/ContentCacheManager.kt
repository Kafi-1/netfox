package com.netfox.app.data.local

import android.content.Context
import com.netfox.app.data.model.Category
import com.netfox.app.data.model.Content
import com.netfox.app.data.model.ContentType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ContentCacheManager {

    private const val CACHE_FILE = "content_cache.json"

    fun saveCategories(context: Context, categories: List<Category>) {
        try {
            val json = JSONArray()
            categories.forEach { category ->
                val catObj = JSONObject().apply {
                    put("name", category.name)
                    val contentsArr = JSONArray()
                    category.contents.forEach { c ->
                        contentsArr.put(JSONObject().apply {
                            put("id", c.id)
                            put("title", c.title)
                            put("year", c.year)
                            put("posterUrl", c.posterUrl)
                            put("streamUrl", c.streamUrl)
                            put("category", c.category)
                            put("language", c.language)
                            put("quality", c.quality)
                            put("type", c.type.name)
                            put("isFree", c.isFree)
                            put("referer", c.referer)
                            put("subtitleUrl", c.subtitleUrl)
                        })
                    }
                    put("contents", contentsArr)
                }
                json.put(catObj)
            }
            File(context.filesDir, CACHE_FILE).writeText(json.toString())
        } catch (_: Exception) {}
    }

    fun loadCategories(context: Context): List<Category>? {
        val file = File(context.filesDir, CACHE_FILE)
        if (!file.exists()) return null

        return try {
            val json = JSONArray(file.readText())
            (0 until json.length()).map { i ->
                val catObj = json.getJSONObject(i)
                val contentsArr = catObj.getJSONArray("contents")
                val contents = (0 until contentsArr.length()).map { j ->
                    val c = contentsArr.getJSONObject(j)
                    Content(
                        id = c.getString("id"),
                        title = c.getString("title"),
                        year = c.optString("year", ""),
                        posterUrl = c.optString("posterUrl", ""),
                        streamUrl = c.optString("streamUrl", ""),
                        category = c.optString("category", ""),
                        language = c.optString("language", ""),
                        quality = c.optString("quality", ""),
                        type = try { ContentType.valueOf(c.optString("type", "MOVIE")) } catch (_: Exception) { ContentType.MOVIE },
                        isFree = c.optBoolean("isFree", false),
                        referer = c.optString("referer", ""),
                        subtitleUrl = c.optString("subtitleUrl", "")
                    )
                }
                Category(name = catObj.getString("name"), contents = contents)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun hasCachedContent(context: Context): Boolean =
        File(context.filesDir, CACHE_FILE).exists()
}
