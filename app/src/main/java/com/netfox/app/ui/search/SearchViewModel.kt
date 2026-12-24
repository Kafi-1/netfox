package com.netfox.app.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.local.SearchHistoryManager
import com.netfox.app.data.model.Content
import com.netfox.app.data.repository.ContentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    application: Application,
    private val contentRepository: ContentRepository
) : AndroidViewModel(application) {

    private val _results = MutableLiveData<List<Content>>()
    val results: LiveData<List<Content>> = _results

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _searchHistory = MutableLiveData<List<String>>()
    val searchHistory: LiveData<List<String>> = _searchHistory

    private var searchJob: Job? = null

    init {
        loadHistory()
    }

    fun loadHistory() {
        _searchHistory.value = SearchHistoryManager.getHistory(getApplication())
    }

    fun search(query: String) {
        if (query.isBlank()) {
            _results.value = emptyList()
            loadHistory()
            return
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            _isLoading.value = true

            val ultimateResults = contentRepository.searchUltimate(query)
            if (ultimateResults != null && ultimateResults.isNotEmpty()) {
                _results.value = ultimateResults
                SearchHistoryManager.addQuery(getApplication(), query)
                _isLoading.value = false
                return@launch
            }

            val isPremium = PrefsManager.isPremium(getApplication())
            val results = contentRepository.searchContent(query, isPremium)
            _results.value = results

            if (results.isNotEmpty()) {
                SearchHistoryManager.addQuery(getApplication(), query)
            }

            _isLoading.value = false
        }
    }

    fun removeHistoryItem(query: String) {
        SearchHistoryManager.removeQuery(getApplication(), query)
        loadHistory()
    }

    fun clearHistory() {
        SearchHistoryManager.clearHistory(getApplication())
        loadHistory()
    }
}
