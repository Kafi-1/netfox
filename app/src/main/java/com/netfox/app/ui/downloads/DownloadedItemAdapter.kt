package com.netfox.app.ui.downloads

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.netfox.app.R

class DownloadedItemAdapter(
    private val items: List<DownloadedItem>,
    private val onPlayClick: (DownloadedItem) -> Unit
) : RecyclerView.Adapter<DownloadedItemAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_downloaded, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount() = items.size

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val ivThumb: ImageView = view.findViewById(R.id.ivThumb)
        private val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        private val tvSize: TextView = view.findViewById(R.id.tvSize)

        fun bind(item: DownloadedItem) {
            tvTitle.text = item.title
            tvSize.text = formatSize(item.fileSize)

            Glide.with(itemView.context)
                .load(item.posterUrl)
                .centerCrop()
                .into(ivThumb)

            itemView.setOnClickListener { onPlayClick(item) }
        }

        private fun formatSize(bytes: Long): String {
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb > 1024) {
                String.format("%.1f GB", mb / 1024)
            } else {
                String.format("%.1f MB", mb)
            }
        }
    }
}
