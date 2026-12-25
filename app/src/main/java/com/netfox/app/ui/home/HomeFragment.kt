package com.netfox.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.netfox.app.data.local.ProviderRegistry
import com.netfox.app.data.local.WatchHistoryManager
import com.netfox.app.data.model.Category
import com.netfox.app.data.model.Content
import com.netfox.app.databinding.FragmentHomeBinding
import com.netfox.app.ui.detail.DetailActivity
import com.netfox.app.ui.home.adapters.ContentRowAdapter
import com.netfox.app.ui.home.adapters.HeroBannerAdapter
import com.netfox.app.ui.webview.WebViewActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()

    private lateinit var rowAdapter: ContentRowAdapter
    private lateinit var heroAdapter: HeroBannerAdapter
    private val autoScrollHandler = Handler(Looper.getMainLooper())
    private var currentHeroPage = 0

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSwipeRefresh()
        setupInfiniteScroll()
        observeData()
    }

    override fun onResume() {
        super.onResume()
        updateContinueWatching()
    }

    private fun setupRecyclerView() {
        rowAdapter = ContentRowAdapter { content ->
            openDetail(content)
        }
        binding.rvContentRows.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = rowAdapter
            setHasFixedSize(false)
            setItemViewCacheSize(10)
            isNestedScrollingEnabled = true
        }

        heroAdapter = HeroBannerAdapter { content ->
            openDetail(content)
        }
        binding.heroPager.adapter = heroAdapter
        binding.heroPager.registerOnPageChangeCallback(object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                currentHeroPage = position
                binding.tvHeroTitle.text = heroAdapter.getItemOrNull(position)?.title ?: ""
            }
        })

        binding.btnHeroPlay.setOnClickListener {
            heroAdapter.getItemOrNull(currentHeroPage)?.let { openDetail(it) }
        }
        binding.btnHeroInfo.setOnClickListener {
            heroAdapter.getItemOrNull(currentHeroPage)?.let { openDetail(it) }
        }
        binding.btnNetMirror.setOnClickListener { openNetMirror() }
    }

    private fun openNetMirror() {
        val provider = ProviderRegistry.getById(requireContext(), "netmirror")
        if (provider != null) {
            WebViewActivity.start(requireContext(), provider)
        } else {
            Toast.makeText(context, "NetMirror source not available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeResources(android.R.color.holo_red_dark)
        binding.swipeRefresh.setProgressBackgroundColorSchemeColor(
            resources.getColor(android.R.color.black, null)
        )
        binding.swipeRefresh.setOnRefreshListener {
            viewModel.refresh()
        }
    }

    private fun setupInfiniteScroll() {
        binding.nestedScroll.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { v, _, scrollY, _, _ ->
            val totalHeight = v.getChildAt(0)?.measuredHeight ?: 0
            val visibleHeight = v.measuredHeight
            if (scrollY + visibleHeight >= totalHeight - 500) {
                viewModel.loadMore()
            }
        })
    }

    private fun observeData() {
        viewModel.isLoading.observe(viewLifecycleOwner) { loading ->
            if (loading) {
                binding.shimmerLayout.visibility = View.VISIBLE
                binding.shimmerLayout.startShimmer()
                binding.contentLayout.visibility = View.GONE
                binding.errorLayout.visibility = View.GONE
            } else {
                binding.shimmerLayout.stopShimmer()
                binding.shimmerLayout.visibility = View.GONE
                binding.contentLayout.visibility = View.VISIBLE
                binding.swipeRefresh.isRefreshing = false
            }
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            if (error != null && viewModel.categories.value.isNullOrEmpty()) {
                // Only show full error screen if there's no data at all
                binding.errorLayout.visibility = View.VISIBLE
                binding.tvError.text = error
                binding.btnRetry.setOnClickListener { viewModel.refresh() }
            } else {
                binding.errorLayout.visibility = View.GONE
                // Show error as toast if there's data but also an error
                if (error != null) {
                    Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                }
            }
        }

        viewModel.categories.observe(viewLifecycleOwner) { categories ->
            val withContinue = addContinueWatchingRow(categories)
            rowAdapter.submitList(withContinue)
        }

        viewModel.heroContent.observe(viewLifecycleOwner) { heroList ->
            heroAdapter.submitList(heroList)
            if (heroList.isNotEmpty()) {
                binding.tvHeroTitle.text = heroList[0].title
                startAutoScroll(heroList.size)
            }
        }

        viewModel.isLoadingMore.observe(viewLifecycleOwner) { loadingMore ->
            binding.loadingMore.visibility = if (loadingMore) View.VISIBLE else View.GONE
        }
    }

    private fun addContinueWatchingRow(categories: List<Category>): List<Category> {
        val continueList = WatchHistoryManager.getContinueWatching(requireContext())
        if (continueList.isEmpty()) return categories

        val continueContent = continueList.map { entry ->
            Content(
                id = entry.contentId,
                title = entry.title,
                posterUrl = entry.posterUrl,
                streamUrl = entry.streamUrl,
                category = entry.category
            )
        }
        val continueCategory = Category(name = "Continue Watching", contents = continueContent)
        return listOf(continueCategory) + categories
    }

    private fun updateContinueWatching() {
        val current = viewModel.categories.value ?: return
        val withContinue = addContinueWatchingRow(current)
        rowAdapter.submitList(withContinue)
    }

    private fun startAutoScroll(pageCount: Int) {
        autoScrollHandler.removeCallbacksAndMessages(null)
        val runnable = object : Runnable {
            override fun run() {
                if (_binding == null) return
                currentHeroPage = (currentHeroPage + 1) % pageCount
                binding.heroPager.setCurrentItem(currentHeroPage, true)
                binding.tvHeroTitle.text = heroAdapter.getItemOrNull(currentHeroPage)?.title ?: ""
                autoScrollHandler.postDelayed(this, 5000)
            }
        }
        autoScrollHandler.postDelayed(runnable, 5000)
    }

    private fun openDetail(content: Content) {
        val intent = Intent(requireContext(), DetailActivity::class.java).apply {
            putExtra("content", content)
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        autoScrollHandler.removeCallbacksAndMessages(null)
        _binding = null
    }
}
