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
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        if (host.isEmpty()) return null
        val path = (uri.rawPath ?: "").lowercase()
        return ParsedUrl(host = host, path = path)
    }

    private data class ParsedUrl(
        val host: String,
        val path: String,
    )

    companion object {
        private val YOUTUBE_HOSTS: Set<String> = setOf(
            "youtube.com",
            "www.youtube.com",
            "m.youtube.com",
            "youtube-nocookie.com",
        )

        private val FACEBOOK_HOSTS: Set<String> = setOf(
            "facebook.com",
            "www.facebook.com",
            "m.facebook.com",
            "mbasic.facebook.com",
            "web.facebook.com",
        )

        private val FB_WATCH_HOSTS: Set<String> = setOf(
            "fb.watch",
            "www.fb.watch",
        )
    }
}
