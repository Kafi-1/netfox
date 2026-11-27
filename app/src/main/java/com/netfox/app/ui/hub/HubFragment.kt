package com.netfox.app.ui.hub

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.netfox.app.R
import com.netfox.app.data.model.ProviderCategory
import com.netfox.app.data.model.ProviderLanguage
import com.netfox.app.data.model.StreamingProvider
import com.netfox.app.databinding.FragmentHubBinding
import com.netfox.app.ui.hub.adapters.ProviderCardAdapter
import dagger.hilt.android.AndroidEntryPoint

/**
 * Streaming Hub home: featured / favorites / recent rows plus a filterable,
 * searchable grid of all enabled providers. Everything renders from the local
 * provider registry.
 */
@AndroidEntryPoint
class HubFragment : Fragment() {

    private var _binding: FragmentHubBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HubViewModel by viewModels()

    private lateinit var featuredAdapter: ProviderCardAdapter
    private lateinit var favoritesAdapter: ProviderCardAdapter
    private lateinit var recentAdapter: ProviderCardAdapter
    private lateinit var gridAdapter: ProviderCardAdapter

    private var categoriesRendered = false
    private var languagesRendered = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHubBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclers()
        setupSearch()
        setupSwipe()
        setupFreeToggle()
        observe()
    }

    private fun setupRecyclers() {
        val rowLayout = R.layout.item_provider_card_row
        featuredAdapter = ProviderCardAdapter(rowLayout, ::openProvider, ::toggleFavorite)
        favoritesAdapter = ProviderCardAdapter(rowLayout, ::openProvider, ::toggleFavorite)
        recentAdapter = ProviderCardAdapter(rowLayout, ::openProvider, ::toggleFavorite)
        gridAdapter = ProviderCardAdapter(R.layout.item_provider_card, ::openProvider, ::toggleFavorite)

        binding.rvFeatured.layoutManager = horizontal()
        binding.rvFavorites.layoutManager = horizontal()
        binding.rvRecent.layoutManager = horizontal()
        binding.rvProviders.layoutManager = GridLayoutManager(requireContext(), gridSpan())

        binding.rvFeatured.adapter = featuredAdapter
        binding.rvFavorites.adapter = favoritesAdapter
        binding.rvRecent.adapter = recentAdapter
        binding.rvProviders.adapter = gridAdapter
    }

    private fun horizontal() =
        LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)

    private fun gridSpan(): Int {
        val widthDp = resources.configuration.screenWidthDp
        return when {
            widthDp >= 900 -> 4
            widthDp >= 600 -> 3
            else -> 2
        }
    }

    private fun setupSearch() {
        binding.etHubSearch.doAfterTextChanged { viewModel.setSearch(it?.toString() ?: "") }
    }

    private fun setupSwipe() {
        binding.swipeRefresh.setOnRefreshListener { viewModel.load() }
        binding.btnRetry.setOnClickListener { viewModel.load() }
    }

    private fun setupFreeToggle() {
        binding.chipFreeOnly.setOnClickListener {
            val enabled = binding.chipFreeOnly.isChecked
            viewModel.setFreeOnly(enabled)
        }
    }

    private fun observe() {
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
            if (!loading) binding.swipeRefresh.isRefreshing = false
        }
        viewModel.featured.observe(viewLifecycleOwner) { list ->
            featuredAdapter.submitList(list)
            binding.sectionFeatured.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
            binding.contentLayout.visibility = View.VISIBLE
        }
        viewModel.favorites.observe(viewLifecycleOwner) { list ->
            favoritesAdapter.submitList(list)
            binding.sectionFavorites.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        }
        viewModel.recent.observe(viewLifecycleOwner) { list ->
            recentAdapter.submitList(list)
            binding.sectionRecent.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        }
        viewModel.providers.observe(viewLifecycleOwner) { list ->
            gridAdapter.submitList(list)
            binding.contentLayout.visibility = View.VISIBLE
            if (list.isEmpty()) {
                binding.tvAllHeader.text = "No providers match your search"
            } else {
                binding.tvAllHeader.text = "All Providers"
            }
        }
        viewModel.categories.observe(viewLifecycleOwner) { cats ->
            if (!categoriesRendered && cats.isNotEmpty()) {
                renderChips(cats)
                categoriesRendered = true
            }
        }
        viewModel.languages.observe(viewLifecycleOwner) { langs ->
            if (!languagesRendered && langs.isNotEmpty()) {
                renderLanguageChips(langs)
                languagesRendered = true
            }
        }
    }

    private fun renderChips(cats: List<ProviderCategory>) {
        val group = binding.chipGroup
        group.removeAllViews()

        val allChip = Chip(requireContext()).apply {
            text = "All"
            isCheckable = true
            isChecked = true
            setOnClickListener { viewModel.setCategory(null) }
        }
        group.addView(allChip)

        cats.forEach { cat ->
            val chip = Chip(requireContext()).apply {
                text = cat.displayName
                isCheckable = true
                setOnClickListener { viewModel.setCategory(cat.id) }
            }
            group.addView(chip)
        }
    }

    private fun renderLanguageChips(langs: List<ProviderLanguage>) {
        val group = binding.languageChipGroup
        group.removeAllViews()

        val anyChip = Chip(requireContext()).apply {
            text = "Any language"
            isCheckable = true
            isChecked = true
            setOnClickListener { viewModel.setLanguage(null) }
        }
        group.addView(anyChip)

        langs.forEach { lang ->
            val chip = Chip(requireContext()).apply {
                text = lang.displayName
                isCheckable = true
                setOnClickListener { viewModel.setLanguage(lang.id) }
            }
            group.addView(chip)
        }
    }

    private fun toggleFavorite(provider: StreamingProvider) {
        viewModel.toggleFavorite(provider)
    }

    private fun openProvider(provider: StreamingProvider) {
        // Details screen offers Open in Netfox / Open in Browser / Favorite.
        ProviderDetailActivity.start(requireContext(), provider)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.rvFeatured.adapter = null
        binding.rvFavorites.adapter = null
        binding.rvRecent.adapter = null
        binding.rvProviders.adapter = null
        _binding = null
    }
}
