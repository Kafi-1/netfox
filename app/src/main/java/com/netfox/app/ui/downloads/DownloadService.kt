package com.netfox.app.ui.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class DownloadService : Service() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    companion object {
        const val CHANNEL_ID = "netfox_download"
        const val EXTRA_URL = "download_url"
        const val EXTRA_TITLE = "download_title"
        const val EXTRA_ID = "download_id"
        const val EXTRA_POSTER = "download_poster"
        const val EXTRA_REFERER = "download_referer"
        const val EXTRA_HEADERS = "download_headers"

        private val notificationIdCounter = AtomicInteger(2000)

        fun start(
            context: Context,
            id: String,
            title: String,
            url: String,
            posterUrl: String,
            referer: String = "",
            headersJson: String = ""
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_POSTER, posterUrl)
                putExtra(EXTRA_REFERER, referer)
                putExtra(EXTRA_HEADERS, headersJson)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra(EXTRA_URL) ?: run { stopSelf(); return START_NOT_STICKY }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Unknown"
        val id = intent.getStringExtra(EXTRA_ID) ?: System.currentTimeMillis().toString()
        val posterUrl = intent.getStringExtra(EXTRA_POSTER) ?: ""
        val referer = intent.getStringExtra(EXTRA_REFERER) ?: ""
        val headersJson = intent.getStringExtra(EXTRA_HEADERS) ?: ""

        val notifId = notificationIdCounter.getAndIncrement()

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading: $title")
            .setContentText("Starting download...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, 0, true)
            .setOngoing(true)
            .build()

        startForeground(notifId, notification)

        scope.launch {
            downloadFile(id, title, url, posterUrl, referer, headersJson, notifId)
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf(startId)
        }

        return START_NOT_STICKY
    }

    private suspend fun downloadFile(id: String, title: String, url: String, posterUrl: String, referer: String, headersJson: String, notifId: Int) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        try {
            val requestBuilder = Request.Builder().url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36")
            if (referer.isNotEmpty()) {
                requestBuilder.addHeader("Referer", referer)
            }
            if (headersJson.isNotBlank()) {
                try {
                    val headers = JSONObject(headersJson)
                    val keys = headers.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k.equals("User-Agent", ignoreCase = true) ||
                            k.equals("Referer", ignoreCase = true)
                        ) continue
                        val v = headers.optString(k, "")
                        if (v.isNotBlank()) requestBuilder.addHeader(k, v)
                    }
                } catch (_: Exception) {
                }
            }
            val response = client.newCall(requestBuilder.build()).execute()

            if (!response.isSuccessful) {
                showErrorNotification(notificationManager, title, "Download failed: HTTP ${response.code}", notifId)
                return
            }

            val body = response.body ?: run {
                showErrorNotification(notificationManager, title, "Download failed: Empty response", notifId)
                return
            }

            val contentLength = body.contentLength()
            val dir = DownloadManager.getDownloadsDir(this@DownloadService)
            val ext = when {
                url.contains(".mkv", ignoreCase = true) -> ".mkv"
                url.contains(".mp4", ignoreCase = true) -> ".mp4"
                else -> ".mp4"
            }
            val file = File(dir, "${id}$ext")
            val outputStream = FileOutputStream(file)
            val inputStream = body.byteStream()
            val buffer = ByteArray(16384)
            var bytesRead: Long = 0
            var lastProgress = 0

            inputStream.use { input ->
                outputStream.use { output ->
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        bytesRead += read

                        if (contentLength > 0) {
                            val progress = ((bytesRead * 100) / contentLength).toInt()
                            if (progress > lastProgress) {
                                lastProgress = progress
                                updateProgress(notificationManager, title, progress, bytesRead, contentLength, notifId)
                            }
                        }
                    }
                }
            }

            val item = DownloadedItem(
                id = id,
                title = title,
                filePath = file.absolutePath,
                posterUrl = posterUrl,
                fileSize = file.length(),
                downloadDate = System.currentTimeMillis()
            )
            DownloadManager.addDownload(this@DownloadService, item)

            val doneNotification = NotificationCompat.Builder(this@DownloadService, CHANNEL_ID)
                .setContentTitle("Download Complete")
                .setContentText(title)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setAutoCancel(true)
                .build()
            notificationManager.notify(notifId + 10000, doneNotification)

        } catch (e: Exception) {
            showErrorNotification(notificationManager, title, "Download failed: ${e.message}", notifId)
        }
    }

    private fun updateProgress(manager: NotificationManager, title: String, progress: Int, downloaded: Long, total: Long, notifId: Int) {
        val dlMB = downloaded / (1024 * 1024)
        val totalMB = total / (1024 * 1024)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading: $title")
            .setContentText("$progress% ($dlMB MB / $totalMB MB)")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progress, false)
            .setOngoing(true)
            .build()
        manager.notify(notifId, notification)
    }

    private fun showErrorNotification(manager: NotificationManager, title: String, message: String, notifId: Int) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Download Failed")
            .setContentText("$title: $message")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setAutoCancel(true)
            .build()
        manager.notify(notifId + 20000, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "NetFox content downloads"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
