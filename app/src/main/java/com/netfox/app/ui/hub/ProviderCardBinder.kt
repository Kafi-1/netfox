package com.netfox.app.ui.hub

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide
import com.netfox.app.R
import com.netfox.app.data.model.PlaybackMode
import com.netfox.app.data.model.StreamingProvider
import com.netfox.app.data.model.VerificationStatus

/**
 * Binds a [StreamingProvider] to a card view. Both the grid card
 * (`item_provider_card`) and the horizontal row card
 * (`item_provider_card_row`) share the same child ids, so a single binder
 * serves both layouts.
 */
object ProviderCardBinder {

    fun bind(
        itemView: View,
        provider: StreamingProvider,
        onClick: (StreamingProvider) -> Unit,
        onFavoriteToggle: (StreamingProvider) -> Unit
    ) {
        val tvInitials = itemView.findViewById<TextView>(R.id.tvLogoInitials)
        val ivLogo = itemView.findViewById<ImageView>(R.id.ivLogo)
        val tvFavorite = itemView.findViewById<TextView>(R.id.tvFavorite)
        val tvName = itemView.findViewById<TextView>(R.id.tvProviderName)
        val tvDesc = itemView.findViewById<TextView>(R.id.tvProviderDesc)
        val tvMeta = itemView.findViewById<TextView>(R.id.tvMeta)

        tvName.text = provider.providerName
        tvDesc.text = provider.description
        tvMeta.text = metaLine(provider)

        // Official logo if provided; otherwise clean text-based branding.
        if (provider.logoUrl.isNotBlank()) {
            ivLogo.visibility = View.VISIBLE
            tvInitials.visibility = View.GONE
            Glide.with(itemView)
                .load(provider.logoUrl)
                .into(ivLogo)
        } else {
            ivLogo.visibility = View.GONE
            tvInitials.visibility = View.VISIBLE
            tvInitials.text = provider.initials()
        }

        tvFavorite.text = if (provider.isFavorite) "★" else "☆"
        tvFavorite.setOnClickListener { onFavoriteToggle(provider) }

        itemView.setOnClickListener { onClick(provider) }
    }

    private fun metaLine(provider: StreamingProvider): String {
        val parts = mutableListOf<String>()
        parts.add(
            when (provider.playbackMode) {
                PlaybackMode.WEBVIEW -> "In-app browser"
                PlaybackMode.NATIVE -> "Native player"
                PlaybackMode.EXTERNAL -> "Opens in browser"
            }
        )
        parts.add(if (provider.hasFreeContent) "Free" else "Paid")
        if (provider.requiresAccount) parts.add("Account")
        if (provider.regionRestricted) parts.add("Region-locked")
        when (provider.verificationStatus) {
            VerificationStatus.EXTERNAL_ONLY -> parts.add("External only")
            VerificationStatus.URL_VERIFIED -> parts.add("URL verified")
            VerificationStatus.UNAVAILABLE -> parts.add("Unavailable")
            else -> {}
        }
        provider.categories().firstOrNull()?.let { parts.add(it.displayName) }
        return parts.joinToString(" · ")
    }
}
