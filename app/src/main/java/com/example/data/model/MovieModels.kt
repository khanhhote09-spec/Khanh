package com.example.data.model

import androidx.annotation.StringRes
import com.example.R

data class MovieCardItem(
    val title: String,
    val url: String,
    val imageUrl: String = "",
    val episodeBadge: String = "",
    val subtitle: String = "",
)

data class AppSettings(
    val baseDomain: String = DEFAULT_DOMAIN,
    val blockPopups: Boolean = true,
    val desktopUserAgent: Boolean = false,
    val autoSaveHistory: Boolean = true,
) {
    companion object {
        const val DEFAULT_DOMAIN = "yanhh3d.you"
    }
}

sealed interface FeedState {
    data object Loading : FeedState
    data class Success(
        val items: List<MovieCardItem>,
        val sourceUrl: String,
    ) : FeedState
    data class Unavailable(
        val sourceUrl: String,
        val reason: String,
    ) : FeedState
}

enum class CategoryShortcut(
    val id: String,
    @param:StringRes val labelRes: Int,
    val path: String,
) {
    HOME("home", R.string.cat_home, "/"),
    SCHEDULE("schedule", R.string.cat_schedule, "/lich-chieu"),
    LATEST("latest", R.string.cat_latest, "/phim-moi"),
    COMPLETED("completed", R.string.cat_completed, "/hoan-thanh"),
    TOP("top", R.string.cat_top, "/top-phim"),
    XIANXIA("xianxia", R.string.cat_xianxia, "/the-loai/tien-hiep"),
}
