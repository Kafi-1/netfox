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
            loadedCategories.clear()

            try {
                val isPremium = PrefsManager.isPremium(getApplication())
                val categories = contentRepository.getCategoriesPaginated(0, isPremium)
                loadedCategories.addAll(categories)
                _categories.value = loadedCategories.toList()

                // Check for errors from repo (e.g. offline fallback)
                contentRepository.getLastError()?.let { _error.value = it }

                // Hero banner = Now Playing
                val allCategories = contentRepository.getCategories()
                val nowPlaying = allCategories.find { it.name == "Now Playing" }
                _heroContent.value = nowPlaying?.contents?.take(10)
                    ?: allCategories.firstOrNull()?.contents?.take(10)
                    ?: emptyList()

                hasMoreData = categories.isNotEmpty()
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
                val isPremium = PrefsManager.isPremium(getApplication())
                val newCategories = contentRepository.getCategoriesPaginated(currentPage, isPremium)

                if (newCategories.isEmpty()) {
                    hasMoreData = false
                } else {
                    // Merge new content into existing categories
                    for (newCat in newCategories) {
                        val existingIndex = loadedCategories.indexOfFirst { it.name == newCat.name }
                        if (existingIndex != -1) {
                            val existing = loadedCategories[existingIndex]
                            loadedCategories[existingIndex] = existing.copy(
                                contents = existing.contents + newCat.contents
                            )
                        } else {
                            loadedCategories.add(newCat)
                        }
                    }
                    _categories.value = loadedCategories.toList()
                }
            } catch (_: Exception) {
                hasMoreData = false
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun refresh() {
        contentRepository.clearCache()
        loadContent(forceRefresh = true)
    }
}
