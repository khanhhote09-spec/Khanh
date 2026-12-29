package com.example.data.security

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object UrlSecurity {
    private val DOMAIN_REGEX = Regex(
        pattern = "^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,24}$"
    )
    private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

    fun normalizeDomain(raw: String): String? {
        val cleaned = raw
            .trim()
            .lowercase(Locale.ROOT)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .removePrefix("www.")
            .trim('.')

        if (cleaned.isBlank() || cleaned.length > 180) return null
        if (cleaned == "localhost" || cleaned.endsWith(".local")) return null
        if (IPV4_REGEX.matches(cleaned) || cleaned.contains(':')) return null
        if (!DOMAIN_REGEX.matches(cleaned)) return null
        return cleaned
    }

    fun buildBaseUrl(domain: String): String {
        val safeDomain = normalizeDomain(domain) ?: "yanhh3d.you"
        return "https://$safeDomain/"
    }

    fun buildCategoryUrl(domain: String, path: String): String {
        val base = buildBaseUrl(domain).removeSuffix("/")
        val safePath = if (path.startsWith('/')) path else "/$path"
        return base + safePath
    }

    fun buildSearchUrl(domain: String, query: String): String {
        val base = buildBaseUrl(domain)
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        return "$base?s=$encoded"
    }

    fun isSafeHttpUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = URI(url.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            if (scheme != "https" && scheme != "http") return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
            if (isPrivateOrLoopbackIp(host)) return false
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isSameOrRelatedDomain(url: String, trustedDomain: String): Boolean {
        val safeTrusted = normalizeDomain(trustedDomain) ?: return false
        return try {
            val host = URI(url.trim()).host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return false
            if (host == safeTrusted || host.endsWith(".$safeTrusted")) return true
            // Allow rotating YanHH3D mirror family if user clicks a legitimate mirror link
            if (host.startsWith("yanhh3d.") || host.contains(".yanhh3d.")) return true
            false
        } catch (_: Exception) {
            false
        }
    }

    fun extractHost(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return try {
            URI(url.trim()).host?.lowercase(Locale.ROOT)?.removePrefix("www.").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun isPrivateOrLoopbackIp(host: String): Boolean {
        if (host == "::1" || host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")) {
            return true
        }
        val match = IPV4_REGEX.matchEntire(host) ?: return false
        val octets = match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return true
        val (a, b) = octets[0] to octets[1]
        return a == 0 ||
            a == 10 ||
            a == 127 ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168)
    }

    fun resolveAbsoluteHttps(baseUrl: String, rawCandidate: String?): String? {
        if (rawCandidate.isNullOrBlank()) return null
        val trimmed = rawCandidate.trim()
        if (trimmed.startsWith("data:") || trimmed.startsWith("javascript:") || trimmed.startsWith("file:")) {
            return null
        }
        return try {
            val base = URI(baseUrl)
            val resolved = base.resolve(trimmed).toString()
            if (isSafeHttpUrl(resolved)) resolved else null
        } catch (_: Exception) {
            null
        }
    }
}
