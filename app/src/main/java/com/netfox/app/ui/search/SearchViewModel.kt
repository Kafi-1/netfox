package com.netfox.app.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.model.Content
import com.netfox.app.data.repository.ContentRepository
import com.netfox.app.util.Constants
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

    private var searchJob: Job? = null

    fun search(query: String) {
        if (query.isBlank()) {
            _results.value = emptyList()
            return
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            _isLoading.value = true

            val isPremium = PrefsManager.isPremium(getApplication())
            val results = contentRepository.searchContent(query, isPremium)
            _results.value = results

            _isLoading.value = false
        }
    }
}
