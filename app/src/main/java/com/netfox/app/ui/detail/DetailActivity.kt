package com.netfox.app.ui.detail

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.netfox.app.R
import com.netfox.app.data.local.FavoritesManager
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.model.Content
import com.netfox.app.data.repository.ContentRepository
import com.netfox.app.data.ultimate.SOURCE_ULTIMATE
import com.netfox.app.data.ultimate.UltimateEpisode
import com.netfox.app.data.ultimate.UltimatePlayInfo
import com.netfox.app.data.ultimate.UltimateStream
import com.netfox.app.data.ultimate.UltimateStreamRepository
import com.netfox.app.data.ultimate.UltimateSubject
import com.netfox.app.databinding.ActivityDetailBinding
import com.netfox.app.ui.downloads.DownloadService
import com.netfox.app.ui.player.PlayerActivity
import com.netfox.app.ui.subscription.SubscriptionActivity
import com.netfox.app.util.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class DetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailBinding
    private var currentContent: Content? = null
    private var ultimateSubject: UltimateSubject? = null

    @Inject
    lateinit var contentRepository: ContentRepository

    @Inject
    lateinit var ultimateStreamRepository: UltimateStreamRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val content = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("content", Content::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra("content")
        } ?: run {
            finish()
            return
        }
        currentContent = content

        val seed = if (content.source == SOURCE_ULTIMATE) buildSeedSubject(content) else null
        if (seed != null) {
            ultimateSubject = ultimateStreamRepository.withFallbackEpisodes(seed)
        }

        setupUI(content)

        if (seed != null) {
            loadUltimateDetail(seed)
        }
    }

    private fun setupUI(content: Content) {
        val isUltimate = content.source == SOURCE_ULTIMATE
        val isPremium = PrefsManager.isPremium(this)
        val isAccessible = isUltimate || contentRepository.isContentAccessible(content, isPremium)

        loadImage(content.posterUrl)

        binding.tvTitle.text = content.title
        binding.tvYear.text = content.year
        binding.tvQuality.text = content.quality
        binding.tvLanguage.text = content.language
        binding.tvCategory.text = if (content.category.isNotBlank()) "Genre: ${content.category}" else ""

        binding.tvBadge.text = when {
            isUltimate -> "ULTIMATE"
            isAccessible -> getString(R.string.free_badge)
            else -> getString(R.string.premium_badge)
        }

        binding.btnPlay.setOnClickListener {
            if (isUltimate) {
                val subject = ultimateSubject
                if (subject != null) {
                    chooseUltimateEpisode(subject) { ep -> resolveUltimate(subject, ep, false) }
                } else {
                    Toast.makeText(this, "Loading details...", Toast.LENGTH_SHORT).show()
                    loadUltimateDetail(buildSeedSubject(content))
                }
            } else if (isAccessible) {
                playContent(content, isPremium)
            } else {
                showPremiumRequired("Watch this content")
            }
        }

        if (isPremium || isUltimate) {
            binding.btnDownload.visibility = View.VISIBLE
            binding.btnDownload.setOnClickListener {
                if (isUltimate) {
                    val subject = ultimateSubject
                    if (subject != null) {
                        chooseUltimateEpisode(subject) { ep -> resolveUltimate(subject, ep, true) }
                    } else {
                        Toast.makeText(this, "Loading details...", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    startDownload(content)
                }
            }
        } else {
            binding.btnDownload.visibility = View.GONE
        }

        val isFav = FavoritesManager.isFavorite(this, content.id)
        binding.btnMyList.text = if (isFav) "✓ My List" else "+ My List"
        binding.btnMyList.alpha = 1.0f
        binding.btnMyList.setOnClickListener {
            val added = FavoritesManager.toggleFavorite(this, content)
            binding.btnMyList.text = if (added) "✓ My List" else "+ My List"
            Toast.makeText(this, if (added) "Added to My List" else "Removed from My List", Toast.LENGTH_SHORT).show()
        }

        binding.btnShare.setOnClickListener {
            shareContent(content)
        }

        binding.btnBack.setOnClickListener { finish() }
    }

    private fun buildSeedSubject(content: Content): UltimateSubject {
        return UltimateSubject(
            id = content.id,
            detailPath = content.detailPath,
            title = content.title,
            posterUrl = content.posterUrl,
            backdropUrl = content.posterUrl,
            year = content.year,
            genres = content.category.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            contentType = content.type.name.lowercase(Locale.ROOT),
            totalEpisodes = content.episodes.toIntOrNull() ?: 0,
            season = content.season.toIntOrNull() ?: 0,
            qualityLabel = content.quality
        )
    }

    private fun loadUltimateDetail(seed: UltimateSubject) {
        ultimateSubject = ultimateStreamRepository.withFallbackEpisodes(seed)
        lifecycleScope.launch {
            val subject = ultimateStreamRepository.getDetail(seed) ?: return@launch
            ultimateSubject = subject
            bindUltimateSubject(subject)
        }
    }

    private fun bindUltimateSubject(subject: UltimateSubject) {
        loadImage(subject.backdropUrl.ifBlank { subject.posterUrl })
        binding.tvTitle.text = subject.title.ifBlank { currentContent?.title ?: "" }
        binding.tvYear.text = subject.year.ifBlank { currentContent?.year ?: "" }
        binding.tvQuality.text = subject.qualityLabel.ifBlank { currentContent?.quality ?: "" }
        binding.tvLanguage.text = subject.country.ifBlank { currentContent?.language ?: "" }
        binding.tvCategory.text = if (subject.genres.isNotEmpty()) {
            "Genre: ${subject.genres.joinToString(", ")}"
        } else {
            ""
        }
        binding.tvOverview.text = subject.overview
        binding.tvOverview.visibility = if (subject.overview.isBlank()) View.GONE else View.VISIBLE
        binding.tvBadge.text = subject.status.ifBlank { "ULTIMATE" }
    }

    private fun loadImage(url: String) {
        if (url.isBlank()) return
        Glide.with(this)
            .load(url)
            .centerCrop()
            .into(binding.ivBackdrop)
    }

    private fun episodeLabel(e: UltimateEpisode): String {
        val prefix = StringBuilder()
        if (e.seasonNumber > 0) prefix.append("S${e.seasonNumber} ")
        prefix.append("E${e.episodeNumber}")
        val t = e.title
        return if (t.isNotBlank() && !t.equals("Episode ${e.episodeNumber}", ignoreCase = true)) {
            "$prefix · $t"
        } else {
            prefix.toString()
        }
    }

    private fun chooseUltimateEpisode(subject: UltimateSubject, onChosen: (UltimateEpisode?) -> Unit) {
        val episodes = subject.episodes
        if (episodes.isEmpty()) {
            onChosen(null)
            return
        }
        if (episodes.size == 1) {
            onChosen(episodes[0])
            return
        }
        val labels = episodes.map { episodeLabel(it) }.toTypedArray()
        AlertDialog.Builder(this, R.style.Theme_NetFox)
            .setTitle("Select Episode")
            .setItems(labels) { _, which -> onChosen(episodes[which]) }
            .show()
    }

    private fun resolveUltimate(
        subject: UltimateSubject,
        episode: UltimateEpisode?,
        forDownload: Boolean
    ) {
        lifecycleScope.launch {
            Toast.makeText(this@DetailActivity, "Loading stream...", Toast.LENGTH_SHORT).show()
            val info = ultimateStreamRepository.getPlayInfo(subject, episode)
            if (info == null) {
                Toast.makeText(
                    this@DetailActivity,
                    "Failed to load stream. Check your connection.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            val streams = info.streams.sortedByDescending { qualityRank(it) }
            if (streams.isEmpty()) {
                Toast.makeText(
                    this@DetailActivity,
                    info.message.ifBlank { "No playable stream found" },
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            if (forDownload) {
                val downloadStream = streams.firstOrNull { it.downloadUrl.isNotBlank() } ?: streams.first()
                startUltimateDownload(subject, episode, info, downloadStream)
                return@launch
            }
            if (streams.size == 1) {
                launchUltimatePlayer(subject, episode, streams.first(), info)
            } else {
                val labels = streams.mapIndexed { i, s -> streamLabel(s, i) }.toTypedArray()
                AlertDialog.Builder(this@DetailActivity, R.style.Theme_NetFox)
                    .setTitle("Select Quality")
                    .setItems(labels) { _, which ->
                        launchUltimatePlayer(subject, episode, streams[which], info)
                    }
                    .show()
            }
        }
    }

    private fun qualityRank(stream: UltimateStream): Int {
        val hay = "${stream.quality} ${stream.resolution} ${stream.format} ${stream.url}".uppercase(Locale.ROOT)
        return when {
            hay.contains("2160") || hay.contains("4K") -> 2160
            hay.contains("1440") -> 1440
            hay.contains("1080") -> 1080
            hay.contains("720") -> 720
            hay.contains("480") -> 480
            hay.contains("360") -> 360
            else -> 0
        }
    }

    private fun streamLabel(stream: UltimateStream, index: Int): String {
        val parts = ArrayList<String>()
        if (stream.quality.isNotBlank() && !stream.quality.equals("Auto", true)) parts.add(stream.quality)
        if (stream.resolution.isNotBlank() && stream.resolution != stream.quality) parts.add(stream.resolution)
        if (stream.format.isNotBlank() && !stream.format.equals("STREAM", true)) parts.add(stream.format)
        if (stream.sizeBytes > 0) parts.add(formatSize(stream.sizeBytes))
        val label = parts.joinToString(" · ")
        return label.ifBlank { "Stream ${index + 1}" }
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024) {
            String.format(Locale.US, "%.1f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.0f MB", mb)
        }
    }

    private fun pickSubtitle(info: UltimatePlayInfo): String {
        if (info.subtitles.isEmpty()) return ""
        val english = info.subtitles.firstOrNull {
            it.language.contains("en", ignoreCase = true) ||
                it.label.contains("english", ignoreCase = true)
        }
        return (english ?: info.subtitles.first()).url
    }

    private fun launchUltimatePlayer(
        subject: UltimateSubject,
        episode: UltimateEpisode?,
        stream: UltimateStream,
        info: UltimatePlayInfo
    ) {
        val base = currentContent
        val playContent = subject.toContent().copy(
            streamUrl = stream.url,
            referer = info.referer,
            subtitleUrl = pickSubtitle(info),
            headersJson = ultimateStreamRepository.headersJsonFor(info),
            quality = stream.qualityLabel,
            category = subject.genres.joinToString(", ").ifBlank { base?.category ?: "" },
            year = subject.year.ifBlank { base?.year ?: "" },
            posterUrl = subject.posterUrl.ifBlank { base?.posterUrl ?: "" },
            detailPath = subject.detailPath.ifBlank { base?.detailPath ?: "" }
        )
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra("content", playContent)
            putExtra("show_ad", false)
            putExtra("max_quality", Constants.QUALITY_4K)
        }
        startActivity(intent)
    }

    private fun startUltimateDownload(
        subject: UltimateSubject,
        episode: UltimateEpisode?,
        info: UltimatePlayInfo,
        stream: UltimateStream
    ) {
        val url = stream.downloadUrl.ifBlank { stream.url }
        val suffix = if (episode != null) " S${episode.seasonNumber}E${episode.episodeNumber}" else ""
        val title = subject.title + suffix
        val id = subject.displayId + (episode?.let { "_s${it.seasonNumber}_e${it.episodeNumber}" } ?: "")
        Toast.makeText(this, "Download started: $title", Toast.LENGTH_SHORT).show()
        DownloadService.start(
            context = this,
            id = id,
            title = title,
            url = url,
            posterUrl = subject.posterUrl,
            referer = info.referer,
            headersJson = ultimateStreamRepository.headersJsonFor(info)
        )
    }

    private fun startDownload(content: Content) {
        if (content.streamUrl.isEmpty()) {
            Toast.makeText(this, "No stream URL available", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "Download started: ${content.title}", Toast.LENGTH_SHORT).show()
        DownloadService.start(
            context = this,
            id = content.id,
            title = content.title,
            url = content.streamUrl,
            posterUrl = content.posterUrl,
            referer = content.referer
        )
    }

    private fun shareContent(content: Content) {
        val shareText = "Check out \"${content.title}\" (${content.year}) on NetFox!\n${content.category} • ${content.language}"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, content.title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, "Share via"))
    }

    private fun playContent(content: Content, isPremium: Boolean) {
        if (isPremium) {
            showQualityPicker(content)
        } else {
            val intent = Intent(this, PlayerActivity::class.java).apply {
                putExtra("content", content)
                putExtra("show_ad", true)
                putExtra("max_quality", Constants.QUALITY_720P)
            }
            startActivity(intent)
        }
    }

    private fun showQualityPicker(content: Content) {
        val qualities = Constants.PREMIUM_QUALITIES.toTypedArray()
        AlertDialog.Builder(this, R.style.Theme_NetFox)
            .setTitle("Select Quality")
            .setItems(qualities) { _, which ->
                val intent = Intent(this, PlayerActivity::class.java).apply {
                    putExtra("content", content)
                    putExtra("show_ad", false)
                    putExtra("max_quality", qualities[which])
                }
                startActivity(intent)
            }
            .show()
    }

    private fun showPremiumRequired(feature: String) {
        AlertDialog.Builder(this, R.style.Theme_NetFox)
            .setTitle("Premium Required")
            .setMessage("$feature is available for Premium users only. Upgrade now to unlock all features.")
            .setPositiveButton("Upgrade") { _, _ ->
                startActivity(Intent(this, SubscriptionActivity::class.java))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
