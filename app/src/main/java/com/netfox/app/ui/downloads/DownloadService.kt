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
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class DownloadService : Service() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    companion object {
        const val CHANNEL_ID = "netfox_download"
        const val NOTIFICATION_ID = 1001
        const val EXTRA_URL = "download_url"
        const val EXTRA_TITLE = "download_title"
        const val EXTRA_ID = "download_id"
        const val EXTRA_POSTER = "download_poster"
        const val EXTRA_REFERER = "download_referer"

        fun start(context: Context, id: String, title: String, url: String, posterUrl: String, referer: String = "") {
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_POSTER, posterUrl)
                putExtra(EXTRA_REFERER, referer)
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

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading: $title")
            .setContentText("Starting download...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, 0, true)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)

        scope.launch {
            downloadFile(id, title, url, posterUrl, referer)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private suspend fun downloadFile(id: String, title: String, url: String, posterUrl: String, referer: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        try {
            val requestBuilder = Request.Builder().url(url)
            if (referer.isNotEmpty()) {
                requestBuilder.addHeader("Referer", referer)
            }
            val response = client.newCall(requestBuilder.build()).execute()

            if (!response.isSuccessful) {
                showErrorNotification(notificationManager, title, "Download failed: HTTP ${response.code}")
                return
            }

            val body = response.body ?: run {
                showErrorNotification(notificationManager, title, "Download failed: Empty response")
                return
            }

            val contentLength = body.contentLength()
            val dir = DownloadManager.getDownloadsDir(this@DownloadService)
            val ext = if (url.contains(".mkv")) ".mkv" else ".mp4"
            val file = File(dir, "${id}$ext")
            val outputStream = FileOutputStream(file)
            val inputStream = body.byteStream()
            val buffer = ByteArray(8192)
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
                                updateProgress(notificationManager, title, progress)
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
            notificationManager.notify(NOTIFICATION_ID + 1, doneNotification)

        } catch (e: Exception) {
            showErrorNotification(notificationManager, title, "Download failed: ${e.message}")
        }
    }

    private fun updateProgress(manager: NotificationManager, title: String, progress: Int) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading: $title")
            .setContentText("$progress%")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progress, false)
            .setOngoing(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun showErrorNotification(manager: NotificationManager, title: String, message: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Download Failed")
            .setContentText("$title: $message")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID + 2, notification)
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
