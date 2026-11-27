package com.netfox.app.ui.hub

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.netfox.app.data.local.ProviderRegistry
import com.netfox.app.data.model.ProviderCategory
import com.netfox.app.data.model.ProviderLanguage
import com.netfox.app.data.model.StreamingProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Backs the Streaming Hub screen. All data comes from the local
 * [ProviderRegistry]; nothing is fetched from the network here.
 */
@HiltViewModel
class HubViewModel @Inject constructor(application: Application) : AndroidViewModel(application) {

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _featured = MutableLiveData<List<StreamingProvider>>(emptyList())
    val featured: LiveData<List<StreamingProvider>> = _featured

    private val _favorites = MutableLiveData<List<StreamingProvider>>(emptyList())
    val favorites: LiveData<List<StreamingProvider>> = _favorites

    private val _recent = MutableLiveData<List<StreamingProvider>>(emptyList())
    val recent: LiveData<List<StreamingProvider>> = _recent

    private val _providers = MutableLiveData<List<StreamingProvider>>(emptyList())
    val providers: LiveData<List<StreamingProvider>> = _providers

    private val _categories = MutableLiveData<List<ProviderCategory>>(emptyList())
    val categories: LiveData<List<ProviderCategory>> = _categories

    private val _languages = MutableLiveData<List<ProviderLanguage>>(emptyList())
    val languages: LiveData<List<ProviderLanguage>> = _languages

    private var query: String = ""
    private var categoryId: String? = null
    private var languageId: String? = null
    private var freeOnly: Boolean = false
    private var allEnabled: List<StreamingProvider> = emptyList()

    init {
        load()
    }

    fun load() {
        _loading.value = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val ctx = getApplication<Application>()
                HubSnapshot(
                    featured = ProviderRegistry.getFeatured(ctx),
                    favorites = ProviderRegistry.getFavorites(ctx),
                    recent = ProviderRegistry.getRecentlyOpened(ctx),
                    enabled = ProviderRegistry.getEnabled(ctx)
                )
            }
            allEnabled = result.enabled
            _featured.value = result.featured
            _favorites.value = result.favorites
            _recent.value = result.recent
            _categories.value = usedCategories(result.enabled)
            _languages.value = usedLanguages(result.enabled)
            applyFilter()
            _loading.value = false
        }
    }

    fun setSearch(q: String) {
        query = q
        applyFilter()
    }

    fun setCategory(id: String?) {
        categoryId = id
        applyFilter()
    }

    fun setLanguage(id: String?) {
        languageId = id
        applyFilter()
    }

    fun setFreeOnly(enabled: Boolean) {
        freeOnly = enabled
        applyFilter()
    }

    fun toggleFavorite(provider: StreamingProvider) {
        val ctx = getApplication<Application>()
        val next = !provider.isFavorite
        ProviderRegistry.setFavorite(ctx, provider.providerId, next)
        // Reflect immediately, then reload derived lists.
        _favorites.value = ProviderRegistry.getFavorites(ctx)
        _providers.value = _providers.value?.map {
            if (it.providerId == provider.providerId) it.copy(isFavorite = next) else it
        }
        _featured.value = _featured.value?.map {
            if (it.providerId == provider.providerId) it.copy(isFavorite = next) else it
        }
    }

    fun markOpened(provider: StreamingProvider) {
        val ctx = getApplication<Application>()
        ProviderRegistry.markOpened(ctx, provider.providerId)
        _recent.value = ProviderRegistry.getRecentlyOpened(ctx)
    }

    fun resetToDefaults() {
        ProviderRegistry.resetToDefaults(getApplication())
        load()
    }

    private fun applyFilter() {
        val q = query.trim().lowercase()
        var list = allEnabled
        categoryId?.let { cid -> list = list.filter { p -> p.categories().any { it.id == cid } } }
        languageId?.let { lid -> list = list.filter { p -> p.languages.contains(lid) } }
        if (freeOnly) list = list.filter { it.hasFreeContent }
        if (q.isNotEmpty()) {
            list = list.filter { p ->
                p.providerName.lowercase().contains(q) ||
                    p.description.lowercase().contains(q) ||
                    p.categories().any { it.displayName.lowercase().contains(q) } ||
                    p.languageTags().any { it.displayName.lowercase().contains(q) }
            }
        }
        _providers.value = list
    }

    private fun usedCategories(list: List<StreamingProvider>): List<ProviderCategory> {
        val used = list.flatMap { it.categories() }.toSet()
        return ProviderCategory.values().filter { used.contains(it) }
    }

    private fun usedLanguages(list: List<StreamingProvider>): List<ProviderLanguage> {
        val used = list.flatMap { it.languageTags() }.toSet()
        return ProviderLanguage.values().filter { used.contains(it) }
    }

    private data class HubSnapshot(
        val featured: List<StreamingProvider>,
        val favorites: List<StreamingProvider>,
        val recent: List<StreamingProvider>,
        val enabled: List<StreamingProvider>
    )
}
