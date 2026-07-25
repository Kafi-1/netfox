package com.netfox.app.data.local

import android.content.Context
import org.json.JSONArray
import java.io.File

object SearchHistoryManager {

    private const val HISTORY_FILE = "search_history.json"
    private const val MAX_HISTORY = 20

    private fun getFile(context: Context): File =
        File(context.filesDir, HISTORY_FILE)

    fun getHistory(context: Context): List<String> {
        val file = getFile(context)
        if (!file.exists()) return emptyList()
        return try {
            val json = JSONArray(file.readText())
            (0 until json.length()).map { json.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addQuery(context: Context, query: String) {
        if (query.isBlank() || query.length < 2) return
        val history = getHistory(context).toMutableList()
        history.remove(query)
        history.add(0, query)
        val trimmed = history.take(MAX_HISTORY)
        val json = JSONArray()
        trimmed.forEach { json.put(it) }
        getFile(context).writeText(json.toString())
    }

    fun removeQuery(context: Context, query: String) {
        val history = getHistory(context).toMutableList()
        history.remove(query)
        val json = JSONArray()
        history.forEach { json.put(it) }
        getFile(context).writeText(json.toString())
    }

    fun clearHistory(context: Context) {
        getFile(context).delete()
    }
}
