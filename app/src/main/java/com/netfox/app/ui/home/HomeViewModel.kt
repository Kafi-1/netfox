package com.netfox.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.model.Category
import com.netfox.app.data.model.Content
import com.netfox.app.data.repository.ContentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    application: Application,
    private val contentRepository: ContentRepository
) : AndroidViewModel(application) {

    private val _categories = MutableLiveData<List<Category>>()
    val categories: LiveData<List<Category>> = _categories

    private val _heroContent = MutableLiveData<List<Content>>()
    val heroContent: LiveData<List<Content>> = _heroContent

    private val _isLoading = MutableLiveData(true)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _isLoadingMore = MutableLiveData(false)
    val isLoadingMore: LiveData<Boolean> = _isLoadingMore

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private var currentPage = 0
    private var hasMoreData = true
    private val loadedCategories = mutableListOf<Category>()

    init {
        loadContent()
    }

    fun loadContent(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            currentPage = 0
            hasMoreData = true
            loadedCategories.clear()

            try {
                if (forceRefresh) contentRepository.clearCache()

                if (contentRepository.isUltimateSourceEnabled()) {
                    val ultimateSections = contentRepository.loadUltimateHome()
                    if (ultimateSections.isNotEmpty()) {
                        loadedCategories.addAll(ultimateSections)
                        _categories.value = loadedCategories.toList()
                        val heroSection = ultimateSections.firstOrNull {
                            it.name.contains("Featured", ignoreCase = true)
                        } ?: ultimateSections.first()
                        _heroContent.value = heroSection.contents.take(10)
                        hasMoreData = false
                        return@launch
                    }
                }

                val index = contentRepository.loadIndex(forceRefresh)
                if (index.isEmpty()) {
                    _error.value = contentRepository.getLastError()
                        ?: "Failed to load content. Check your connection."
                    _isLoading.value = false
                    return@launch
                }

                val isPremium = PrefsManager.isPremium(getApplication())
                val pageSize = 4
                val pageCategories = index.take(pageSize)

                val results = pageCategories.map { catInfo ->
                    async {
                        val contents = contentRepository.getCategoryContent(catInfo.name)
                        if (contents.isNotEmpty()) {
                            val displayContents = if (isPremium) contents
                            else contents.take(Constants.FREE_CONTENT_LIMIT_PER_CATEGORY)
                            Category(catInfo.name, displayContents, catInfo.count)
                        } else null
                    }
                }.awaitAll().filterNotNull()

                loadedCategories.addAll(results)
                _categories.value = loadedCategories.toList()
                hasMoreData = index.size > pageSize

                val heroCategory = index.find { it.name == "Now Playing" }
                    ?: index.find { it.name == "Popular" }
                    ?: index.firstOrNull()

                if (heroCategory != null) {
                    val heroItems = contentRepository.getCategoryContent(heroCategory.name)
                    _heroContent.value = heroItems.take(10)
                }

            } catch (e: Exception) {
                _error.value = "Failed to load content. Check your connection."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadMore() {
        if (_isLoadingMore.value == true || !hasMoreData) return

        viewModelScope.launch {
            _isLoadingMore.value = true
            currentPage++

            try {
                val index = contentRepository.loadIndex()
                val isPremium = PrefsManager.isPremium(getApplication())
                val pageSize = 4
                val start = currentPage * pageSize
                val end = minOf(start + pageSize, index.size)

                if (start >= index.size) {
                    hasMoreData = false
                } else {
                    val pageCategories = index.subList(start, end)
                    val results = pageCategories.map { catInfo ->
                        async {
                            val contents = contentRepository.getCategoryContent(catInfo.name)
                            if (contents.isNotEmpty()) {
                                val displayContents = if (isPremium) contents
                                else contents.take(Constants.FREE_CONTENT_LIMIT_PER_CATEGORY)
                                Category(catInfo.name, displayContents, catInfo.count)
                            } else null
                        }
                    }.awaitAll().filterNotNull()

                    loadedCategories.addAll(results)
                    _categories.value = loadedCategories.toList()
                    hasMoreData = end < index.size
                }
            } catch (_: Exception) {
                hasMoreData = false
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun refresh() {
        loadContent(forceRefresh = true)
    }
}

private object Constants {
    const val FREE_CONTENT_LIMIT_PER_CATEGORY = 20
}
