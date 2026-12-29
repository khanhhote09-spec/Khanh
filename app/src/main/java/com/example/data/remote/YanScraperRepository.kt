package com.example.data.remote

import com.example.data.model.FeedState
import com.example.data.model.MovieCardItem
import com.example.data.security.UrlSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.util.concurrent.TimeUnit

class YanScraperRepository {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchFeed(targetUrl: String, trustedDomain: String): FeedState = withContext(Dispatchers.IO) {
        if (!UrlSecurity.isSafeHttpUrl(targetUrl)) {
            return@withContext FeedState.Unavailable(
                sourceUrl = UrlSecurity.buildBaseUrl(trustedDomain),
                reason = "Địa chỉ nguồn phim không hợp lệ."
            )
        }
        try {
            val request = Request.Builder()
                .url(targetUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()

            client.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                if (!response.isSuccessful) {
                    return@withContext FeedState.Unavailable(
                        sourceUrl = targetUrl,
                        reason = "Máy chủ phản hồi mã ${response.code}."
                    )
                }
                val html = response.body?.string().orEmpty()
                if (html.length < 400 || looksLikeChallengePage(html)) {
                    return@withContext FeedState.Unavailable(
                        sourceUrl = targetUrl,
                        reason = "Trang yêu cầu xác thực trình duyệt."
                    )
                }
                val doc = Jsoup.parse(html, finalUrl)
                val items = extractMovies(doc, finalUrl, trustedDomain)
                if (items.isEmpty()) {
                    FeedState.Unavailable(
                        sourceUrl = targetUrl,
                        reason = "Không đọc được cấu trúc danh sách phim tự động."
                    )
                } else {
                    FeedState.Success(items = items, sourceUrl = finalUrl)
                }
            }
        } catch (e: Exception) {
            FeedState.Unavailable(
                sourceUrl = targetUrl,
                reason = e.localizedMessage ?: "Lỗi kết nối mạng."
            )
        }
    }

    private fun looksLikeChallengePage(html: String): Boolean {
        val sample = html.take(4000).lowercase()
        return sample.contains("cf-browser-verification") ||
            sample.contains("just a moment...") ||
            sample.contains("attention required! | cloudflare") ||
            sample.contains("challenge-platform")
    }

    private fun extractMovies(doc: Document, baseUrl: String, trustedDomain: String): List<MovieCardItem> {
        val seen = LinkedHashSet<String>()
        val results = mutableListOf<MovieCardItem>()

        val candidateSelectors = listOf(
            "article.thumb",
            "article.item",
            ".halim-item",
            ".movie-item",
            ".film-item",
            ".list-film li",
            ".list-films .item",
            ".grid-item",
            ".post-item",
            "article",
        )

        for (selector in candidateSelectors) {
            val elements = doc.select(selector)
            if (elements.isEmpty()) continue
            for (el in elements) {
                val parsed = parseCard(el, baseUrl, trustedDomain) ?: continue
                if (seen.add(parsed.url)) {
                    results.add(parsed)
                }
                if (results.size >= 30) return results
            }
            if (results.size >= 6) return results
        }

        // Generic fallback: anchor wrapping an image with meaningful Vietnamese title text
        for (anchor in doc.select("a[href]:has(img)")) {
            val parsed = parseCard(anchor, baseUrl, trustedDomain) ?: continue
            if (seen.add(parsed.url)) {
                results.add(parsed)
            }
            if (results.size >= 30) break
        }
        return results
    }

    private fun parseCard(element: Element, baseUrl: String, trustedDomain: String): MovieCardItem? {
        val anchor = if (element.tagName() == "a") element else element.selectFirst("a[href]") ?: return null
        val href = UrlSecurity.resolveAbsoluteHttps(baseUrl, anchor.attr("href")) ?: return null
        if (!UrlSecurity.isSameOrRelatedDomain(href, trustedDomain)) return null
        if (isNonMovieLink(href)) return null

        val img = element.selectFirst("img") ?: anchor.selectFirst("img")
        val rawImg = listOf("data-src", "data-lazy-src", "data-original", "src")
            .firstNotNullOfOrNull { attr -> img?.attr(attr)?.takeIf { it.isNotBlank() && !it.startsWith("data:") } }
        val imgUrl = UrlSecurity.resolveAbsoluteHttps(baseUrl, rawImg).orEmpty()

        val title = listOf(
            element.selectFirst("h2, h3, h4, .entry-title, .title, .name, .film-name")?.text(),
            anchor.attr("title"),
            img?.attr("alt"),
            anchor.text(),
        ).firstOrNull { !it.isNullOrBlank() && it.trim().length in 2..120 }
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            ?: return null

        if (title.lowercase() in setOf("logo", "yanhh3d", "trang chủ", "home", "đăng nhập")) return null

        val badge = element.selectFirst(".episode, .status, .ep, .badge, .label, .tag, span.quality")
            ?.text()
            ?.trim()
            ?.take(24)
            .orEmpty()

        val subtitle = element.selectFirst(".original_title, .original-name, .sub-title, .year, p.desc")
            ?.text()
            ?.trim()
            ?.take(64)
            .orEmpty()

        return MovieCardItem(
            title = title,
            url = href,
            imageUrl = imgUrl,
            episodeBadge = badge,
            subtitle = if (subtitle.equals(title, ignoreCase = true)) "" else subtitle,
        )
    }

    private fun isNonMovieLink(url: String): Boolean {
        val lower = url.lowercase()
        val path = lower.substringAfter("://").substringAfter("/", "")
        if (path.isBlank()) return true
        return path.startsWith("wp-") ||
            path.startsWith("the-loai/") ||
            path.startsWith("category/") ||
            path.startsWith("tag/") ||
            path.startsWith("page/") ||
            path == "lich-chieu" ||
            path == "lich-chieu/" ||
            path == "gioi-thieu" ||
            path == "lien-he" ||
            path == "dmca" ||
            lower.contains("javascript:") ||
            lower.contains("#comment")
    }
}
