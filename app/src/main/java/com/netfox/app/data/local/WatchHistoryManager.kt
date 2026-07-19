package com.netfox.app.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object WatchHistoryManager {

    private const val HISTORY_FILE = "watch_history.json"
    private const val MAX_HISTORY = 50

    data class WatchEntry(
        val contentId: String,
        val title: String,
        val posterUrl: String,
        val streamUrl: String,
        val category: String,
        val positionMs: Long,
        val durationMs: Long,
        val lastWatched: Long
    )

    private fun getFile(context: Context): File =
        File(context.filesDir, HISTORY_FILE)

    fun getHistory(context: Context): List<WatchEntry> {
        val file = getFile(context)
        if (!file.exists()) return emptyList()

        return try {
            val json = JSONArray(file.readText())
            (0 until json.length()).map { i ->
                val obj = json.getJSONObject(i)
                WatchEntry(
                    contentId = obj.getString("contentId"),
                    title = obj.getString("title"),
                    posterUrl = obj.optString("posterUrl", ""),
                    streamUrl = obj.optString("streamUrl", ""),
                    category = obj.optString("category", ""),
                    positionMs = obj.optLong("positionMs", 0),
                    durationMs = obj.optLong("durationMs", 0),
                    lastWatched = obj.optLong("lastWatched", 0)
                )
            }.sortedByDescending { it.lastWatched }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getContinueWatching(context: Context): List<WatchEntry> {
        return getHistory(context).filter { entry ->
            entry.durationMs > 0 && entry.positionMs > 0 &&
                (entry.positionMs.toFloat() / entry.durationMs) < 0.9f
        }
    }

    fun saveProgress(context: Context, contentId: String, title: String, posterUrl: String,
                     streamUrl: String, category: String, positionMs: Long, durationMs: Long) {
        val history = getHistory(context).toMutableList()
        history.removeAll { it.contentId == contentId }
        history.add(0, WatchEntry(
            contentId = contentId,
            title = title,
            posterUrl = posterUrl,
            streamUrl = streamUrl,
            category = category,
            positionMs = positionMs,
            durationMs = durationMs,
            lastWatched = System.currentTimeMillis()
        ))

        val trimmed = history.take(MAX_HISTORY)
        saveAll(context, trimmed)
    }

    fun clearHistory(context: Context) {
        getFile(context).delete()
    }

    private fun saveAll(context: Context, history: List<WatchEntry>) {
        val json = JSONArray()
        history.forEach { entry ->
            json.put(JSONObject().apply {
                put("contentId", entry.contentId)
                put("title", entry.title)
                put("posterUrl", entry.posterUrl)
                put("streamUrl", entry.streamUrl)
                put("category", entry.category)
                put("positionMs", entry.positionMs)
                put("durationMs", entry.durationMs)
                put("lastWatched", entry.lastWatched)
            })
        }
        getFile(context).writeText(json.toString())
    }
}
