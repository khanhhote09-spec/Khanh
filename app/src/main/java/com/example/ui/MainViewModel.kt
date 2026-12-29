package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LibraryRepository
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SearchQueryEntity
import com.example.data.local.SettingsRepository
import com.example.data.model.AppSettings
import com.example.data.model.CategoryShortcut
import com.example.data.model.FeedState
import com.example.data.remote.YanScraperRepository
import com.example.data.security.UrlSecurity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val settingsRepository: SettingsRepository,
    private val libraryRepository: LibraryRepository,
    private val scraperRepository: YanScraperRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings(),
        )

    val bookmarks: StateFlow<List<BookmarkEntity>> = libraryRepository.bookmarks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val history: StateFlow<List<HistoryEntity>> = libraryRepository.history
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val recentSearches: StateFlow<List<SearchQueryEntity>> = libraryRepository.recentSearches
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val _homeFeed = MutableStateFlow<FeedState>(FeedState.Loading)
    val homeFeed: StateFlow<FeedState> = _homeFeed.asStateFlow()

    private val _searchFeed = MutableStateFlow<FeedState?>(null)
    val searchFeed: StateFlow<FeedState?> = _searchFeed.asStateFlow()

    private val _selectedCategory = MutableStateFlow(CategoryShortcut.HOME)
    val selectedCategory: StateFlow<CategoryShortcut> = _selectedCategory.asStateFlow()

    private var lastLoadedDomain: String? = null

    init {
        viewModelScope.launch {
            settings.collect { current ->
                if (lastLoadedDomain != current.baseDomain) {
                    lastLoadedDomain = current.baseDomain
                    loadCategoryFeed(_selectedCategory.value, current.baseDomain)
                }
            }
        }
    }

    fun selectCategory(category: CategoryShortcut) {
        _selectedCategory.value = category
        loadCategoryFeed(category, settings.value.baseDomain)
    }

    fun refreshHomeFeed() {
        loadCategoryFeed(_selectedCategory.value, settings.value.baseDomain)
    }

    private fun loadCategoryFeed(category: CategoryShortcut, domain: String) {
        val url = UrlSecurity.buildCategoryUrl(domain, category.path)
        _homeFeed.value = FeedState.Loading
        viewModelScope.launch {
            _homeFeed.value = scraperRepository.fetchFeed(url, domain)
        }
    }

    fun runSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            _searchFeed.value = null
            return
        }
        val domain = settings.value.baseDomain
        val searchUrl = UrlSecurity.buildSearchUrl(domain, query)
        _searchFeed.value = FeedState.Loading
        viewModelScope.launch {
            libraryRepository.saveSearchQuery(query)
            _searchFeed.value = scraperRepository.fetchFeed(searchUrl, domain)
        }
    }

    fun clearSearchResults() {
        _searchFeed.value = null
    }

    fun toggleBookmark(
        url: String,
        title: String,
        imageUrl: String = "",
        episodeLabel: String = "",
    ) {
        val alreadySaved = bookmarks.value.any { it.url == url }
        viewModelScope.launch {
            libraryRepository.toggleBookmark(
                url = url,
                title = title,
                imageUrl = imageUrl,
                episodeLabel = episodeLabel,
                currentlyBookmarked = alreadySaved,
            )
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch { libraryRepository.removeBookmark(url) }
    }

    fun recordHistory(
        url: String,
        title: String,
        imageUrl: String = "",
        episodeLabel: String = "",
    ) {
        if (!settings.value.autoSaveHistory) return
        // Skip storing plain homepage as a watch history record
        val baseHome = UrlSecurity.buildBaseUrl(settings.value.baseDomain).removeSuffix("/")
        if (url.removeSuffix("/") == baseHome) return
        viewModelScope.launch {
            libraryRepository.recordHistory(
                url = url,
                title = title,
                imageUrl = imageUrl,
                episodeLabel = episodeLabel,
            )
        }
    }

    fun removeHistoryItem(url: String) {
        viewModelScope.launch { libraryRepository.removeHistoryItem(url) }
    }

    fun clearHistory() {
        viewModelScope.launch { libraryRepository.clearHistory() }
    }

    fun deleteSearchQuery(query: String) {
        viewModelScope.launch { libraryRepository.deleteSearchQuery(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { libraryRepository.clearRecentSearches() }
    }

    suspend fun updateDomain(rawDomain: String): Boolean {
        val ok = settingsRepository.updateDomain(rawDomain)
        if (ok) {
            val normalized = UrlSecurity.normalizeDomain(rawDomain) ?: AppSettings.DEFAULT_DOMAIN
            lastLoadedDomain = normalized
            loadCategoryFeed(_selectedCategory.value, normalized)
        }
        return ok
    }

    fun resetDomain() {
        viewModelScope.launch {
            settingsRepository.resetDomain()
            lastLoadedDomain = AppSettings.DEFAULT_DOMAIN
            loadCategoryFeed(_selectedCategory.value, AppSettings.DEFAULT_DOMAIN)
        }
    }

    fun setBlockPopups(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBlockPopups(enabled) }
    }

    fun setDesktopUserAgent(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDesktopUserAgent(enabled) }
    }

    fun setAutoSaveHistory(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSaveHistory(enabled) }
    }

    fun isBookmarked(url: String): Boolean = bookmarks.value.any { it.url == url }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val libraryRepository: LibraryRepository,
        private val scraperRepository: YanScraperRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(settingsRepository, libraryRepository, scraperRepository) as T
        }
    }
}
