package com.netfox.app.ui.home.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.netfox.app.R
import com.netfox.app.data.model.Category
import com.netfox.app.data.model.Content

class ContentRowAdapter(
    private val onItemClick: (Content) -> Unit
) : ListAdapter<Category, ContentRowAdapter.RowViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_content_row, parent, false)
        return RowViewHolder(view)
    }

    override fun onBindViewHolder(holder: RowViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class RowViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvRowTitle: TextView = view.findViewById(R.id.tvRowTitle)
        private val rvRowContent: RecyclerView = view.findViewById(R.id.rvRowContent)

        fun bind(category: Category) {
            tvRowTitle.text = category.name

            val cardAdapter = ContentCardAdapter(onItemClick)
            rvRowContent.apply {
                layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
                adapter = cardAdapter
                setHasFixedSize(true)
            }
            cardAdapter.submitList(category.contents)
        }
    }

    private class DiffCallback : DiffUtil.ItemCallback<Category>() {
        override fun areItemsTheSame(old: Category, new: Category) = old.name == new.name
        override fun areContentsTheSame(old: Category, new: Category) = old == new
    }
}
