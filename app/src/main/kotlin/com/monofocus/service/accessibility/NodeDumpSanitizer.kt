package com.monofocus.service.accessibility

object NodeDumpSanitizer {
    private val CLASS_NAME = Regex("[A-Za-z_$][A-Za-z0-9_$.]{0,159}")
    private val RESOURCE_ID = Regex("[A-Za-z_][A-Za-z0-9_.]{0,99}:id/[A-Za-z_][A-Za-z0-9_.]{0,99}")
    private val LONG_DIGITS = Regex("[0-9]{7,}")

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
        appendLine("package=${safeClassName(window.packageName)}")
        appendLine("class=${safeClassName(window.className)}")
        appendLine("screen=${window.screenWidth}x${window.screenHeight}")
        appendLine("nodes=${window.nodes.size}")
        for (node in window.nodes) {
            val indent = "  ".repeat(node.depth.coerceIn(0, 12))
            append(indent)
            append(safeClassName(node.className))
            node.viewIdResourceName?.let { id ->
                if (RESOURCE_ID.matches(id) && !LONG_DIGITS.containsMatchIn(id)) {
                    append(" id=").append(id)
                }
            }
            if (node.isSelected) append(" [selected]")
            if (node.isClickable) append(" [clickable]")
            if (!node.isVisibleToUser) append(" [hidden]")
            append(" ${node.boundsWidth}x${node.boundsHeight}")
            sanitizeLabel(node.text)?.let { append(" text=\"").append(it).append('"') }
            sanitizeLabel(node.contentDescription)?.let { append(" desc=\"").append(it).append('"') }
            appendLine()
        }
    }

    private fun safeClassName(name: String?): String =
        name?.takeIf { CLASS_NAME.matches(it) && !LONG_DIGITS.containsMatchIn(it) } ?: "View"

    // Keep only known control labels. Even a short string, URL path or fragment can be sensitive.
    internal fun sanitizeLabel(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.length <= 24 && trimmed.lowercase() in SAFE_UI_KEYWORDS -> trimmed
            "://" in trimmed -> "[REDACTED_URL]"
            '@' in trimmed -> "[REDACTED_EMAIL]"
            trimmed.all { it.isDigit() } -> "[REDACTED_NUM]"
            else -> "<text len=${trimmed.length}>"
        }
    }
}
