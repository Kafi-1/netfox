package com.netfox.app.ui.hub.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.LayoutRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.netfox.app.data.model.StreamingProvider
import com.netfox.app.ui.hub.ProviderCardBinder

/**
 * RecyclerView adapter for provider cards. Reused for the grid, the featured
 * row, the favorites row and the recent row by swapping [layoutRes].
 */
class ProviderCardAdapter(
    @LayoutRes private val layoutRes: Int,
    private val onClick: (StreamingProvider) -> Unit,
    private val onFavoriteToggle: (StreamingProvider) -> Unit
) : ListAdapter<StreamingProvider, ProviderCardAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(layoutRes, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(provider: StreamingProvider) {
            ProviderCardBinder.bind(itemView, provider, onClick, onFavoriteToggle)
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<StreamingProvider>() {
            override fun areItemsTheSame(a: StreamingProvider, b: StreamingProvider) =
                a.providerId == b.providerId

            override fun areContentsTheSame(a: StreamingProvider, b: StreamingProvider) = a == b
        }
    }
}
