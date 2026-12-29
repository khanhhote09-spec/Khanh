package com.example.data

import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SearchQueryEntity
import com.example.data.local.YanDao
import com.example.data.security.UrlSecurity
import kotlinx.coroutines.flow.Flow

class LibraryRepository(private val dao: YanDao) {
    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeBookmarks()
    val history: Flow<List<HistoryEntity>> = dao.observeHistory()
    val recentSearches: Flow<List<SearchQueryEntity>> = dao.observeRecentSearches()

    fun isBookmarked(url: String): Flow<Boolean> = dao.observeIsBookmarked(url)

    suspend fun toggleBookmark(
        url: String,
        title: String,
        imageUrl: String = "",
        episodeLabel: String = "",
        currentlyBookmarked: Boolean,
    ) {
        if (!UrlSecurity.isSafeHttpUrl(url)) return
        if (currentlyBookmarked) {
            dao.deleteBookmark(url)
        } else {
            dao.upsertBookmark(
                BookmarkEntity(
                    url = url,
                    title = title.trim().ifBlank { UrlSecurity.extractHost(url) }.take(160),
                    imageUrl = if (UrlSecurity.isSafeHttpUrl(imageUrl)) imageUrl else "",
                    episodeLabel = episodeLabel.trim().take(48),
                    addedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun removeBookmark(url: String) = dao.deleteBookmark(url)

    suspend fun recordHistory(
        url: String,
        title: String,
        imageUrl: String = "",
        episodeLabel: String = "",
    ) {
        if (!UrlSecurity.isSafeHttpUrl(url)) return
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isBlank()) return
        dao.upsertHistory(
            HistoryEntity(
                url = url,
                title = cleanTitle,
                imageUrl = if (UrlSecurity.isSafeHttpUrl(imageUrl)) imageUrl else "",
                episodeLabel = episodeLabel.trim().take(48),
                watchedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun removeHistoryItem(url: String) = dao.deleteHistoryItem(url)

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun saveSearchQuery(rawQuery: String) {
        val clean = rawQuery.trim().take(80)
        if (clean.length < 2) return
        dao.upsertSearchQuery(SearchQueryEntity(query = clean, searchedAt = System.currentTimeMillis()))
    }

    suspend fun deleteSearchQuery(query: String) = dao.deleteSearchQuery(query)

    suspend fun clearRecentSearches() = dao.clearRecentSearches()
}
