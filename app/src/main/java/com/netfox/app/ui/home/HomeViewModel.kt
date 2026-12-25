package com.netfox.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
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

    init {
        loadContent()
    }

    fun loadContent(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                val sections = contentRepository.loadUltimateHome()
                if (sections.isEmpty()) {
                    _error.value = contentRepository.getLastError()
                        ?: "Failed to load content. Check your connection."
                    _categories.value = emptyList()
                    return@launch
                }

                _categories.value = sections

                val heroSection = sections.firstOrNull {
                    it.name.contains("Banner", ignoreCase = true)
                } ?: sections.firstOrNull {
                    it.name.contains("Featured", ignoreCase = true)
                } ?: sections.first()
                _heroContent.value = heroSection.contents.take(10)
            } catch (e: Exception) {
                _error.value = "Failed to load content. Check your connection."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadMore() {
        // Ultimate home returns every section in one request; nothing to paginate.
    }

    fun refresh() {
        loadContent(forceRefresh = true)
    }
}
