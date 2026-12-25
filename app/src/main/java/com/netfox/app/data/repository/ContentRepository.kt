package com.netfox.app.data.repository

import com.netfox.app.data.model.Category
import com.netfox.app.data.model.Content
import com.netfox.app.data.ultimate.UltimateStreamRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Catalog facade backed by the Ultimate (MovieBox) source.
 * The old M3U playlist catalog is no longer used for home or search.
 */
@Singleton
class ContentRepository @Inject constructor(
    private val ultimateRepository: UltimateStreamRepository
) {

    private var lastError: String? = null

    fun getLastError(): String? = lastError

    suspend fun loadUltimateHome(): List<Category> {
        lastError = null
        return try {
            val sections = ultimateRepository.fetchHome()
            sections.map { section ->
                val contents = section.items.map { it.toContent() }
                Category(name = section.title, contents = contents, totalCount = contents.size)
            }.filter { it.contents.isNotEmpty() }
        } catch (_: Exception) {
            lastError = "Failed to load content. Check your connection."
            emptyList()
        }
    }

    suspend fun searchUltimate(query: String): List<Content>? {
        val result = ultimateRepository.search(query, page = 0) ?: return null
        return result.items.map { it.toContent() }.take(100)
    }

    fun isUltimateSourceEnabled(): Boolean = ultimateRepository.isEnabled()
}
