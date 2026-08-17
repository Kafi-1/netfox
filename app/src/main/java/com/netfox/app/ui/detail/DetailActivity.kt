package com.netfox.app.ui.detail

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.netfox.app.R
import com.netfox.app.data.local.FavoritesManager
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.model.Content
import com.netfox.app.data.repository.ContentRepository
import com.netfox.app.databinding.ActivityDetailBinding
import com.netfox.app.ui.downloads.DownloadService
import com.netfox.app.ui.player.PlayerActivity
import com.netfox.app.ui.subscription.SubscriptionActivity
import com.netfox.app.util.Constants
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class DetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailBinding

    @Inject
    lateinit var contentRepository: ContentRepository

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

        setupUI(content)
    }

    private fun setupUI(content: Content) {
        val isPremium = PrefsManager.isPremium(this)
        val isAccessible = contentRepository.isContentAccessible(content, isPremium)

        Glide.with(this)
            .load(content.posterUrl)
            .centerCrop()
            .into(binding.ivBackdrop)

        binding.tvTitle.text = content.title
        binding.tvYear.text = content.year
        binding.tvQuality.text = content.quality
        binding.tvLanguage.text = content.language
        binding.tvCategory.text = "Genre: ${content.category}"

        binding.tvBadge.text = if (isAccessible) getString(R.string.free_badge) else getString(R.string.premium_badge)

        // Play Button
        binding.btnPlay.setOnClickListener {
            if (isAccessible) {
                playContent(content, isPremium)
            } else {
                showPremiumRequired("Watch this content")
            }
        }

        // Download Button — premium only, hidden for free/guest
        if (isPremium) {
            binding.btnDownload.visibility = View.VISIBLE
            binding.btnDownload.setOnClickListener { startDownload(content) }
        } else {
            binding.btnDownload.visibility = View.GONE
        }

        // Wishlist / My List Button
        val isFav = FavoritesManager.isFavorite(this, content.id)
        binding.btnMyList.text = if (isFav) "✓ My List" else "+ My List"
        binding.btnMyList.alpha = 1.0f
        binding.btnMyList.setOnClickListener {
            val added = FavoritesManager.toggleFavorite(this, content)
            binding.btnMyList.text = if (added) "✓ My List" else "+ My List"
            Toast.makeText(this, if (added) "Added to My List" else "Removed from My List", Toast.LENGTH_SHORT).show()
        }

        // Share Button
        binding.btnShare.setOnClickListener {
            shareContent(content)
        }

        // Back
        binding.btnBack.setOnClickListener { finish() }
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
