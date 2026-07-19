package com.netfox.app.ui.home.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.netfox.app.R
import com.netfox.app.data.model.Content

class ContentCardAdapter(
    private val onItemClick: (Content) -> Unit
) : ListAdapter<Content, ContentCardAdapter.CardViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_content_card, parent, false)
        return CardViewHolder(view)
    }

    override fun onBindViewHolder(holder: CardViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CardViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val ivPoster: ImageView = view.findViewById(R.id.ivPoster)
        private val tvTitle: TextView = view.findViewById(R.id.tvCardTitle)

        fun bind(content: Content) {
            Glide.with(itemView.context)
                .load(content.posterUrl)
                .transition(DrawableTransitionOptions.withCrossFade())
                .transform(RoundedCorners(12))
                .placeholder(R.drawable.bg_content_card)
                .into(ivPoster)

            tvTitle.text = content.title

            itemView.setOnClickListener { onItemClick(content) }
        }
    }

    private class DiffCallback : DiffUtil.ItemCallback<Content>() {
        override fun areItemsTheSame(old: Content, new: Content) = old.id == new.id
        override fun areContentsTheSame(old: Content, new: Content) = old == new
    }
}
