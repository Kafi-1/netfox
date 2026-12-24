package com.netfox.app.data.repository

import android.content.Context
import com.netfox.app.data.local.ContentCacheManager
import com.netfox.app.data.model.Category
import com.netfox.app.data.model.Content
import com.netfox.app.data.parser.M3UParser
import com.netfox.app.data.ultimate.UltimateStreamRepository
import com.netfox.app.util.Constants
import com.netfox.app.util.NetworkUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ultimateRepository: UltimateStreamRepository
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private var categoryIndex: List<CategoryInfo>? = null
    private val loadedCategories = mutableMapOf<String, List<Content>>()
    private var lastError: String? = null

    data class CategoryInfo(
        val name: String,
        val file: String,
        val count: Int
    )

    fun getLastError(): String? = lastError

    suspend fun loadIndex(forceRefresh: Boolean = false): List<CategoryInfo> {
        if (!forceRefresh && categoryIndex != null) return categoryIndex!!

        return withContext(Dispatchers.IO) {
            lastError = null
            try {
                val json = fetchUrl(Constants.INDEX_URL)
                if (json != null) {
                    val index = parseIndex(json)
                    categoryIndex = index
                    return@withContext index
                }
            } catch (_: Exception) {}

            if (!NetworkUtil.isConnected(context)) {
                lastError = "No internet connection."
            } else {
                lastError = "Failed to load content index."
            }

            val cached = ContentCacheManager.loadCategories(context)
            if (cached != null) {
                categoryIndex = cached.map { CategoryInfo(it.name, "", it.contents.size) }
                cached.forEach { loadedCategories[it.name] = it.contents }
            }

            categoryIndex ?: emptyList()
        }
    }

    suspend fun getCategories(forceRefresh: Boolean = false): List<Category> {
        val index = loadIndex(forceRefresh)
        return index.map { info ->
            val contents = loadedCategories[info.name] ?: emptyList()
            Category(name = info.name, contents = contents, totalCount = info.count)
        }
    }

    suspend fun getCategoryContent(categoryName: String, forceRefresh: Boolean = false): List<Content> {
        if (!forceRefresh && loadedCategories.containsKey(categoryName)) {
            return loadedCategories[categoryName]!!
        }

        return withContext(Dispatchers.IO) {
            val index = loadIndex()
            val info = index.find { it.name == categoryName } ?: return@withContext emptyList()
            val url = Constants.CHANNELS_BASE_URL + info.file
            val m3uData = fetchUrl(url)
            if (m3uData != null) {
                val contents = M3UParser.parse(m3uData, "")
                loadedCategories[categoryName] = contents
                saveCacheInBackground()
                contents
            } else {
                emptyList()
            }
        }
    }

    private fun saveCacheInBackground() {
        try {
            val categories = loadedCategories.map { (name, contents) ->
                Category(name = name, contents = contents)
            }
            ContentCacheManager.saveCategories(context, categories)
        } catch (_: Exception) {}
    }

    suspend fun getHomeCategories(isPremium: Boolean): List<Category> {
        val index = loadIndex()
        if (index.isEmpty()) return emptyList()

        val priorityCategories = listOf("Now Playing", "Popular")
        val priorityInfos = priorityCategories.mapNotNull { name -> index.find { it.name == name } }
        val otherInfos = index.filter { it.name !in priorityCategories }.take(4)
        val toLoad = priorityInfos + otherInfos

        return withContext(Dispatchers.IO) {
            coroutineScope {
                toLoad.map { info ->
                    async {
                        val contents = getCategoryContent(info.name)
                        Category(name = info.name, contents = contents, totalCount = info.count)
                    }
                }.awaitAll()
            }
        }.filter { it.contents.isNotEmpty() }
    }

    suspend fun getCategoriesPaginated(page: Int, isPremium: Boolean): List<Category> {
        val index = loadIndex()
        if (index.isEmpty()) return emptyList()

        val pageSize = 4
        val start = page * pageSize
        if (start >= index.size) return emptyList()
        val end = minOf(start + pageSize, index.size)
        val pageInfos = index.subList(start, end)

        return withContext(Dispatchers.IO) {
            coroutineScope {
                pageInfos.map { info ->
                    async {
                        val contents = getCategoryContent(info.name)
                        val displayContents = if (isPremium) {
                            contents
                        } else {
                            contents.take(Constants.FREE_CONTENT_LIMIT / maxOf(pageInfos.size, 1))
                        }
                        Category(name = info.name, contents = displayContents, totalCount = info.count)
                    }
                }.awaitAll()
            }
        }.filter { it.contents.isNotEmpty() }
    }

    suspend fun searchContent(query: String, isPremium: Boolean): List<Content> {
        if (query.length < 2) return emptyList()

        val lowerQuery = query.lowercase()
        val results = mutableListOf<Content>()

        return withContext(Dispatchers.IO) {
            for ((_, contents) in loadedCategories) {
                val matches = contents.filter { content ->
                    content.title.lowercase().contains(lowerQuery) ||
                        content.category.lowercase().contains(lowerQuery) ||
                        content.language.lowercase().contains(lowerQuery) ||
                        content.year.contains(lowerQuery)
                }
                results.addAll(matches)
                if (results.size >= 100) break
            }

            val distinctResults = results.distinctBy { it.id }
            if (isPremium) distinctResults.take(100) else distinctResults.take(Constants.FREE_CONTENT_LIMIT)
        }
    }

    fun isContentAccessible(content: Content, isPremium: Boolean): Boolean {
        if (isPremium) return true
        return content.id in freeAccessibleIds()
    }

    private fun freeAccessibleIds(): Set<String> {
        val ids = LinkedHashSet<String>()
        for ((_, contents) in loadedCategories) {
            for (c in contents) {
                if (ids.size >= Constants.FREE_CONTENT_LIMIT) return ids
                ids.add(c.id)
            }
        }
        return ids
    }

    fun clearCache() {
        categoryIndex = null
        loadedCategories.clear()
    }

    suspend fun loadUltimateHome(): List<Category> {
        if (!ultimateRepository.isEnabled()) return emptyList()
        return try {
            val sections = ultimateRepository.fetchHome()
            sections.map { section ->
                val contents = section.items.map { it.toContent() }
                Category(name = section.title, contents = contents, totalCount = contents.size)
            }.filter { it.contents.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun searchUltimate(query: String): List<Content>? {
        if (!ultimateRepository.isEnabled()) return null
        val result = ultimateRepository.search(query, page = 0) ?: return null
        return result.items.map { it.toContent() }.take(100)
    }

    fun isUltimateSourceEnabled(): Boolean = ultimateRepository.isEnabled()

    private fun fetchUrl(url: String): String? {
        return try {
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) response.body?.string() else null
        } catch (e: Exception) {
            null
        }
    }

    private fun parseIndex(json: String): List<CategoryInfo> {
        val obj = JSONObject(json)
        val categories = obj.getJSONArray("categories")
        val list = mutableListOf<CategoryInfo>()
        for (i in 0 until categories.length()) {
            val cat = categories.getJSONObject(i)
            list.add(
                CategoryInfo(
                    name = cat.getString("name"),
                    file = cat.getString("file"),
                    count = cat.getInt("count")
                )
            )
        }
        return list
    }
}
