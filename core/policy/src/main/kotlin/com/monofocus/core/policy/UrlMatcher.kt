package com.monofocus.core.policy

import com.monofocus.core.model.BlockTarget
import java.net.URI

class UrlMatcher(
    private val domainMatcher: DomainMatcher = DomainMatcher(),
) {
    fun matchUrl(
        rawUrl: String,
        blockFbWatch: Boolean = false,
    ): BlockTarget? {
        val parsed = parseSafe(rawUrl) ?: return null
        val host = parsed.host
        val path = parsed.path

        if (domainMatcher.isTikTokDomain(host)) {
            return BlockTarget.TIKTOK
        }

        if (host in YOUTUBE_HOSTS && (path == "/shorts" || path.startsWith("/shorts/"))) {
            return BlockTarget.YOUTUBE_SHORTS
        }

        if (host in FACEBOOK_HOSTS && isFacebookReelsPath(path)) {
            return BlockTarget.FACEBOOK_REELS
        }

        if (blockFbWatch && host in FB_WATCH_HOSTS) {
            return BlockTarget.FACEBOOK_REELS
        }

        return null
    }

    fun fallbackContentTargetForHost(rawUrl: String): BlockTarget? {
        val parsed = parseSafe(rawUrl) ?: return null
        // A visible /watch, /search or feed URL takes precedence over links in the page.
        if (!parsed.hostOnly) return null
        val host = parsed.host
        return when {
            host in YOUTUBE_HOSTS -> BlockTarget.YOUTUBE_SHORTS
            host in FACEBOOK_HOSTS -> BlockTarget.FACEBOOK_REELS
            else -> null
        }
    }

    private fun isFacebookReelsPath(path: String): Boolean =
        path == "/reel" ||
            path == "/reels" ||
            path.startsWith("/reel/") ||
            path.startsWith("/reels/") ||
            path.startsWith("/share/r/")

    private fun parseSafe(rawUrl: String): ParsedUrl? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) {
            return null
        }
        val withScheme = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            SCHEME.containsMatchIn(trimmed) -> trimmed
            else -> "https://$trimmed"
        }
        val uri = runCatching { URI(withScheme).normalize() }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        if (host.isEmpty()) return null
        val rawDecoded = uri.path.orEmpty().lowercase()
        val path = normalizeDecodedPath(rawDecoded)
        return ParsedUrl(
            host = host,
            path = path,
            hostOnly = (path.isEmpty() || path == "/") && uri.rawQuery == null && uri.rawFragment == null,
        )
    }

    private fun normalizeDecodedPath(decoded: String): String {
        if (decoded.isEmpty()) return ""
        val collapsed = decoded.replace(MULTI_SLASH, "/")
        val segments = ArrayDeque<String>()
        for (part in collapsed.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeLast()
                else -> segments.addLast(part)
            }
        }
        return if (segments.isEmpty()) "/" else "/" + segments.joinToString("/")
    }

    private data class ParsedUrl(
        val host: String,
        val path: String,
        val hostOnly: Boolean,
    )

    companion object {
        private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
        private val MULTI_SLASH = Regex("/+")

        private val YOUTUBE_HOSTS: Set<String> = setOf(
            "youtube.com",
            "www.youtube.com",
            "m.youtube.com",
            "youtube-nocookie.com",
            "www.youtube-nocookie.com",
        )

        private val FACEBOOK_HOSTS: Set<String> = setOf(
            "facebook.com",
            "www.facebook.com",
            "m.facebook.com",
            "mobile.facebook.com",
            "touch.facebook.com",
            "mbasic.facebook.com",
            "web.facebook.com",
        )

        private val FB_WATCH_HOSTS: Set<String> = setOf(
            "fb.watch",
            "www.fb.watch",
        )
    }
}
