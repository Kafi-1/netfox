package com.netfox.app.data.repository

import android.content.Context
import com.netfox.app.data.local.ContentCacheManager
import com.netfox.app.data.model.Category
import com.netfox.app.data.model.Content
import com.netfox.app.data.parser.M3UParser
import com.netfox.app.util.Constants
import com.netfox.app.util.NetworkUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContentRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var cachedContent: List<Content>? = null
    private var cachedCategories: List<Category>? = null
    private var cacheTime = 0L
    private val cacheTtl = 30 * 60 * 1000L

    private var lastError: String? = null

    fun getLastError(): String? = lastError

    suspend fun getAllContent(forceRefresh: Boolean = false): List<Content> {
        if (!forceRefresh && cachedContent != null && System.currentTimeMillis() - cacheTime < cacheTtl) {
            return cachedContent!!
        }

        return withContext(Dispatchers.IO) {
            val allContent = mutableListOf<Content>()
            lastError = null

            // Fetch both M3U sources in parallel
            val (plexResult, fibResult) = coroutineScope {
                val plex = async { fetchM3U(Constants.PLEX_M3U_URL) }
                val fib = async { fetchM3U(Constants.FIBWATCH_M3U_URL) }
                Pair(plex.await(), fib.await())
            }

            plexResult?.let { allContent.addAll(M3UParser.parse(it, "plex")) }
            fibResult?.let { allContent.addAll(M3UParser.parse(it, "fibwatch")) }

            if (allContent.isEmpty()) {
                if (!NetworkUtil.isConnected(context)) {
                    lastError = "No internet connection. Showing cached content."
                } else {
                    lastError = "Failed to load content from sources. Check your connection."
                }

                val cached = ContentCacheManager.loadCategories(context)
                if (cached != null) {
                    cachedCategories = cached
                    cachedContent = cached.flatMap { it.contents }
                    return@withContext cachedContent!!
                }

                return@withContext emptyList()
            }

            cachedContent = allContent
            cacheTime = System.currentTimeMillis()

            val categories = allContent
                .groupBy { it.category }
                .map { (name, contents) -> Category(name, contents) }
                .sortedByDescending { it.contents.size }
            cachedCategories = categories
            ContentCacheManager.saveCategories(context, categories)

            allContent
        }
    }

    suspend fun getCategories(forceRefresh: Boolean = false): List<Category> {
        if (!forceRefresh && cachedCategories != null && System.currentTimeMillis() - cacheTime < cacheTtl) {
            return cachedCategories!!
        }

        val allContent = getAllContent(forceRefresh)
        if (allContent.isEmpty() && cachedCategories != null) {
            return cachedCategories!!
        }

        val categories = allContent
            .groupBy { it.category }
            .map { (name, contents) -> Category(name, contents) }
            .sortedByDescending { it.contents.size }

        cachedCategories = categories
        return categories
    }

    suspend fun getCategoriesPaginated(page: Int, isPremium: Boolean): List<Category> {
        val categories = getCategories()
        if (categories.isEmpty()) return emptyList()

        if (isPremium) {
            val pageSize = Constants.PAGE_SIZE
            return categories.map { category ->
                val start = page * pageSize
                val end = minOf(start + pageSize, category.contents.size)
                if (start >= category.contents.size) {
                    category.copy(contents = emptyList())
                } else {
                    category.copy(contents = category.contents.subList(start, end))
                }
            }.filter { it.contents.isNotEmpty() }
        } else {
            // Free users: show first FREE_CONTENT_LIMIT items spread across categories
            // No pagination needed — just return all free content on page 0
            if (page > 0) return emptyList()
            return getFreeCategories()
        }
    }

    private suspend fun getFreeCategories(): List<Category> {
        val categories = getCategories()
        if (categories.isEmpty()) return emptyList()
        val limit = Constants.FREE_CONTENT_LIMIT
        val perCategory = maxOf(2, limit / maxOf(categories.size, 1))
        var totalAdded = 0

        return categories.mapNotNull { category ->
            if (totalAdded >= limit) return@mapNotNull null
            val take = minOf(perCategory, limit - totalAdded, category.contents.size)
            totalAdded += take
            if (take > 0) category.copy(contents = category.contents.take(take)) else null
        }
    }

    fun isContentAccessible(content: Content, isPremium: Boolean): Boolean {
        if (isPremium) return true
        val freeIds = cachedCategories?.let { categories ->
            val limit = Constants.FREE_CONTENT_LIMIT
            val perCategory = maxOf(2, limit / maxOf(categories.size, 1))
            var totalAdded = 0
            categories.flatMap { cat ->
                val take = minOf(perCategory, limit - totalAdded, cat.contents.size)
                totalAdded += take
                cat.contents.take(take).map { it.id }
            }
        } ?: return false
        return content.id in freeIds
    }

    suspend fun searchContent(query: String, isPremium: Boolean): List<Content> {
        val allContent = getAllContent()
        val lowerQuery = query.lowercase()
        val results = allContent.filter { content ->
            content.title.lowercase().contains(lowerQuery) ||
                content.category.lowercase().contains(lowerQuery) ||
                content.language.lowercase().contains(lowerQuery) ||
                content.year.contains(lowerQuery)
        }

        return if (isPremium) results else results.take(Constants.FREE_CONTENT_LIMIT)
    }

    fun clearCache() {
        cachedContent = null
        cachedCategories = null
        cacheTime = 0L
    }

    private fun fetchM3U(url: String): String? {
        return try {
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) response.body?.string() else null
        } catch (e: Exception) {
            null
        }
    }
}
