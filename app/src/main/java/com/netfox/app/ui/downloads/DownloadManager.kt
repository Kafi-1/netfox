package com.netfox.app.ui.downloads

import android.content.Context
import android.content.Intent
import com.netfox.app.data.model.Content
import com.netfox.app.ui.player.PlayerActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object DownloadManager {

    private const val DOWNLOADS_DIR = "netfox_downloads"
    private const val MANIFEST_FILE = "downloads.json"

    fun getDownloadsDir(context: Context): File {
        val dir = File(context.filesDir, DOWNLOADS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getManifestFile(context: Context): File {
        return File(getDownloadsDir(context), MANIFEST_FILE)
    }

    fun getDownloads(context: Context): List<DownloadedItem> {
        val manifest = getManifestFile(context)
        if (!manifest.exists()) return emptyList()

        return try {
            val json = JSONArray(manifest.readText())
            (0 until json.length()).map { i ->
                val obj = json.getJSONObject(i)
                DownloadedItem(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    filePath = obj.getString("filePath"),
                    posterUrl = obj.getString("posterUrl"),
                    fileSize = obj.getLong("fileSize"),
                    downloadDate = obj.getLong("downloadDate")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addDownload(context: Context, item: DownloadedItem) {
        val downloads = getDownloads(context).toMutableList()
        downloads.add(item)
        saveManifest(context, downloads)
    }

    fun removeDownload(context: Context, id: String) {
        val downloads = getDownloads(context).toMutableList()
        val item = downloads.find { it.id == id }
        item?.let {
            File(it.filePath).delete()
            downloads.remove(it)
            saveManifest(context, downloads)
        }
    }

    private fun saveManifest(context: Context, downloads: List<DownloadedItem>) {
        val json = JSONArray()
        downloads.forEach { item ->
            json.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("filePath", item.filePath)
                put("posterUrl", item.posterUrl)
                put("fileSize", item.fileSize)
                put("downloadDate", item.downloadDate)
            })
        }
        getManifestFile(context).writeText(json.toString())
    }

    fun playOffline(context: Context, item: DownloadedItem) {
        val content = Content(
            id = item.id,
            title = item.title,
            posterUrl = item.posterUrl,
            streamUrl = item.filePath
        )
        val intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra("content", content)
            putExtra("show_ad", false)
            putExtra("max_quality", "Offline")
        }
        context.startActivity(intent)
    }
}

data class DownloadedItem(
    val id: String,
    val title: String,
    val filePath: String,
    val posterUrl: String,
    val fileSize: Long,
    val downloadDate: Long
)
