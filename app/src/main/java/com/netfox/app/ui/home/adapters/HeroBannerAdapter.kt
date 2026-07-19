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
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.netfox.app.R
import com.netfox.app.data.model.Content

class HeroBannerAdapter(
    private val onItemClick: (Content) -> Unit
) : ListAdapter<Content, HeroBannerAdapter.ViewHolder>(DiffCallback()) {

    override fun getItem(position: Int): Content {
        return currentList[position]
    }

    fun getItemOrNull(position: Int): Content? {
        return if (position in 0 until itemCount) currentList[position] else null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_hero_banner, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val ivBackdrop: ImageView = view.findViewById(R.id.ivHeroImage)

        fun bind(content: Content) {
            Glide.with(itemView.context)
                .load(content.posterUrl)
                .transition(DrawableTransitionOptions.withCrossFade())
                .centerCrop()
                .into(ivBackdrop)

            itemView.setOnClickListener { onItemClick(content) }
        }
    }

    private class DiffCallback : DiffUtil.ItemCallback<Content>() {
        override fun areItemsTheSame(old: Content, new: Content) = old.id == new.id
        override fun areContentsTheSame(old: Content, new: Content) = old == new
    }
}
