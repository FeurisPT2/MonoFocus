package com.monofocus.service.accessibility

object NodeDumpSanitizer {
    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val LONG_DIGITS_REGEX = Regex("\\d{7,}")
    private val URL_QUERY_REGEX = Regex("(https?://[^\\s?]+|\\b[a-z0-9.-]+\\.[a-z]{2,}/[^\\s?]+)\\?[^\\s]+", RegexOption.IGNORE_CASE)

    private val SAFE_UI_KEYWORDS: Set<String> = setOf(
        "shorts",
        "reels",
        "thước phim",
        "home",
        "trang chủ",
        "create reel",
        "tạo thước phim",
        "original audio",
        "âm thanh gốc",
        "remix",
        "phối lại",
        "add a comment",
        "thêm bình luận",
    )

    fun formatSanitizedDump(
        window: WindowSnapshot,
        timestampIso: String,
    ): String = buildString {
        appendLine("timestamp=$timestampIso")
        appendLine("package=${window.packageName}")
        appendLine("class=${window.className ?: "null"}")
        appendLine("screen=${window.screenWidth}x${window.screenHeight}")
        appendLine("nodes=${window.nodes.size}")
        for (node in window.nodes) {
            val indent = "  ".repeat(node.depth.coerceIn(0, 12))
            append(indent)
            append(node.className ?: "View")
            node.viewIdResourceName?.let { append(" id=").append(it) }
            if (node.isSelected) append(" [selected]")
            if (node.isClickable) append(" [clickable]")
            if (!node.isVisibleToUser) append(" [hidden]")
            append(" ${node.boundsWidth}x${node.boundsHeight}")
            sanitizeLabel(node.text)?.let { append(" text=\"").append(it).append('"') }
            sanitizeLabel(node.contentDescription)?.let { append(" desc=\"").append(it).append('"') }
            appendLine()
        }
    }

    internal fun sanitizeLabel(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (lower in SAFE_UI_KEYWORDS) return trimmed

        var sanitized = URL_QUERY_REGEX.replace(trimmed) { match ->
            "${match.groupValues[1]}?[REDACTED]"
        }
        sanitized = EMAIL_REGEX.replace(sanitized, "[REDACTED_EMAIL]")
        sanitized = LONG_DIGITS_REGEX.replace(sanitized, "[REDACTED_NUM]")

        val hasRedactionToken = "[REDACTED" in sanitized
        if (trimmed.length > 24 && !hasRedactionToken && "://" !in trimmed && !trimmed.contains("/")) {
            return "<text len=${trimmed.length}>"
        }
        return sanitized
    }
}
