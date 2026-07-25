package com.netfox.app.ui.downloads

import android.app.AlertDialog
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.netfox.app.databinding.FragmentDownloadsBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class DownloadsFragment : Fragment() {

    private var _binding: FragmentDownloadsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDownloadsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rvDownloads.layoutManager = LinearLayoutManager(context)
        setupSwipeToDelete()
        loadDownloads()
        updateStorageInfo()
    }

    override fun onResume() {
        super.onResume()
        loadDownloads()
        updateStorageInfo()
    }

    private fun loadDownloads() {
        val downloads = DownloadManager.getDownloads(requireContext())

        if (downloads.isEmpty()) {
            binding.layoutEmpty.visibility = View.VISIBLE
            binding.rvDownloads.visibility = View.GONE
        } else {
            binding.layoutEmpty.visibility = View.GONE
            binding.rvDownloads.visibility = View.VISIBLE
            val adapter = DownloadedItemAdapter(downloads) { item ->
                DownloadManager.playOffline(requireContext(), item)
            }
            binding.rvDownloads.adapter = adapter
        }
    }

    private fun updateStorageInfo() {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.totalBytes
            val freeBytes = stat.availableBytes
            val usedBytes = totalBytes - freeBytes

            val usedGB = usedBytes / (1024.0 * 1024.0 * 1024.0)
            val totalGB = totalBytes / (1024.0 * 1024.0 * 1024.0)
            val freeGB = freeBytes / (1024.0 * 1024.0 * 1024.0)

            val percent = ((usedBytes.toDouble() / totalBytes) * 100).toInt()
            binding.storageProgressBar.progress = percent
            binding.tvStorageInfo.text = String.format("%.1f GB used / %.1f GB total (%.1f GB free)", usedGB, totalGB, freeGB)
        } catch (_: Exception) {
            binding.layoutStorageInfo.visibility = View.GONE
        }
    }

    private fun setupSwipeToDelete() {
        val swipeHandler = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val pos = viewHolder.adapterPosition
                val downloads = DownloadManager.getDownloads(requireContext())
                if (pos < downloads.size) {
                    val item = downloads[pos]
                    AlertDialog.Builder(requireContext())
                        .setTitle("Delete Download")
                        .setMessage("Delete \"${item.title}\"?")
                        .setPositiveButton("Delete") { _, _ ->
                            DownloadManager.removeDownload(requireContext(), item.id)
                            loadDownloads()
                            updateStorageInfo()
                        }
                        .setNegativeButton("Cancel") { _, _ ->
                            loadDownloads()
                        }
                        .setOnCancelListener { loadDownloads() }
                        .show()
                }
            }
        }
        ItemTouchHelper(swipeHandler).attachToRecyclerView(binding.rvDownloads)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
