package com.netfox.app.ui.hub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.netfox.app.R
import com.netfox.app.data.local.ProviderRegistry
import com.netfox.app.data.model.Content
import com.netfox.app.data.model.PlaybackMode
import com.netfox.app.data.model.StreamingProvider
import com.netfox.app.data.model.VerificationStatus
import com.netfox.app.databinding.ActivityProviderDetailBinding
import com.netfox.app.ui.player.PlayerActivity
import com.netfox.app.ui.webview.WebViewActivity
import com.netfox.app.util.UrlGuard

/**
 * Provider details: branding, description, categories, playback mode, and the
 * actions to open the provider in-app, natively (only for authorised direct
 * media URLs) or in the device browser.
 */
class ProviderDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROVIDER = "provider"

        fun start(context: Context, provider: StreamingProvider) {
            context.startActivity(
                Intent(context, ProviderDetailActivity::class.java)
                    .putExtra(EXTRA_PROVIDER, provider)
            )
        }
    }

    private lateinit var binding: ActivityProviderDetailBinding
    private lateinit var provider: StreamingProvider

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProviderDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val p = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_PROVIDER, StreamingProvider::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_PROVIDER)
        }
        if (p == null) {
            finish()
            return
        }
        provider = p
        render()
        wireActions()
    }

    private fun render() {
        binding.tvToolbarTitle.text = provider.providerName
        binding.tvName.text = provider.providerName
        binding.tvDescription.text = provider.description

        val cats = provider.categories().joinToString("  ·  ") { it.displayName }
        binding.tvCategories.text = cats.ifEmpty { "Uncategorised" }
        binding.tvCategories.visibility = if (cats.isEmpty()) View.GONE else View.VISIBLE

        val meta = buildList {
            add(
                when (provider.playbackMode) {
                    PlaybackMode.WEBVIEW -> "Plays in the in-app browser"
                    PlaybackMode.NATIVE -> "Plays with the built-in player"
                    PlaybackMode.EXTERNAL -> "Opens in your device browser"
                }
            )
            add(if (provider.hasFreeContent) "Has free / ad-supported content" else "Paid / subscription only")
            if (provider.requiresAccount) add("An account may be required")
            if (provider.regionRestricted) add("Region-restricted in some countries")
            add("Status: " + statusLabel(provider.verificationStatus))
            provider.languageTags().takeIf { it.isNotEmpty() }?.let {
                add("Offers content in: " + it.joinToString(", ") { l -> l.displayName })
            }
        }
        binding.tvMeta.text = meta.joinToString("\n")
        binding.tvUrl.text = provider.websiteUrl

        if (provider.logoUrl.isNotBlank()) {
            binding.ivLogo.visibility = View.VISIBLE
            binding.tvLogoInitials.visibility = View.GONE
            Glide.with(this).load(provider.logoUrl).into(binding.ivLogo)
        } else {
            binding.ivLogo.visibility = View.GONE
            binding.tvLogoInitials.visibility = View.VISIBLE
            binding.tvLogoInitials.text = provider.initials()
        }

        binding.btnFavorite.text = if (provider.isFavorite) "★ Favorited" else "☆ Favorite"
    }

    private fun statusLabel(status: VerificationStatus): String = when (status) {
        VerificationStatus.UNVERIFIED -> "Unverified"
        VerificationStatus.URL_VERIFIED -> "URL verified (site may block automated checks)"
        VerificationStatus.WEBSITE_REACHABLE -> "Website reachable"
        VerificationStatus.WEBVIEW_TESTED -> "Tested in-app"
        VerificationStatus.VIDEO_PLAYBACK_TESTED -> "Playback verified"
        VerificationStatus.EXTERNAL_ONLY -> "External browser only"
        VerificationStatus.REGION_RESTRICTED -> "Region-restricted"
        VerificationStatus.REQUIRES_ACCOUNT -> "Account required"
        VerificationStatus.UNAVAILABLE -> "Unavailable"
    }

    private fun wireActions() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnOpen.setOnClickListener { openPrimary() }

        binding.btnFavorite.setOnClickListener {
            val next = !provider.isFavorite
            ProviderRegistry.setFavorite(this, provider.providerId, next)
            provider = provider.copy(isFavorite = next)
            binding.btnFavorite.text = if (next) "★ Favorited" else "☆ Favorite"
        }

        binding.btnBrowser.setOnClickListener { openExternal(provider.websiteUrl) }
    }

    private fun openPrimary() {
        ProviderRegistry.markOpened(this, provider.providerId)
        when (provider.playbackMode) {
            PlaybackMode.EXTERNAL -> openExternal(provider.websiteUrl)
            PlaybackMode.NATIVE -> {
                val media = provider.directMediaUrl
                if (media.isNotBlank() && UrlGuard.isMediaUrl(media)) {
                    val content = Content(
                        id = provider.providerId,
                        title = provider.providerName,
                        streamUrl = media
                    )
                    startActivity(
                        Intent(this, PlayerActivity::class.java).putExtra("content", content)
                    )
                } else {
                    WebViewActivity.start(this, provider)
                }
            }
            PlaybackMode.WEBVIEW -> WebViewActivity.start(this, provider)
        }
    }

    private fun openExternal(url: String) {
        if (!UrlGuard.isExternallyLaunchableScheme(url)) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "No app available to open this link", Toast.LENGTH_SHORT).show()
        }
    }
}
