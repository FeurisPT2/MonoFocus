package com.monofocus.service.accessibility

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeDumpSanitizerTest {

    @Test
    fun redactsSensitiveContentWhilePreservingIdsAndSafeKeywords() {
        val window = WindowSnapshot(
            packageName = "com.android.chrome",
            className = "ChromeTabbedActivity",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = listOf(
                UiNodeSnapshot(
                    viewIdResourceName = "com.android.chrome:id/url_bar",
                    className = "android.widget.EditText",
                    text = "https://youtube.com/shorts/abc123?feature=share&token=secret",
                    contentDescription = null,
                    isSelected = false,
                    isClickable = true,
                    isVisibleToUser = true,
                    depth = 1,
                    boundsWidth = 900,
                    boundsHeight = 120,
                ),
                UiNodeSnapshot(
                    viewIdResourceName = null,
                    className = "android.widget.TextView",
                    text = "alice@example.com",
                    contentDescription = "0987654321",
                    isSelected = false,
                    isClickable = false,
                    isVisibleToUser = true,
                    depth = 2,
                    boundsWidth = 400,
                    boundsHeight = 80,
                ),
                UiNodeSnapshot(
                    viewIdResourceName = null,
                    className = "android.widget.TextView",
                    text = "This is a very private long message from a friend",
                    contentDescription = "Thước phim",
                    isSelected = true,
                    isClickable = true,
                    isVisibleToUser = true,
                    depth = 2,
                    boundsWidth = 400,
                    boundsHeight = 80,
                ),
            ),
        )

        val dump = NodeDumpSanitizer.formatSanitizedDump(window, timestampIso = "2026-12-20T04:15:00Z")

        assertTrue(dump.contains("com.android.chrome:id/url_bar"))
        assertTrue(dump.contains("[REDACTED_URL]"))
        assertFalse(dump.contains("abc123"))
        assertFalse(dump.contains("secret"))
        assertTrue(dump.contains("[REDACTED_EMAIL]"))
        assertFalse(dump.contains("alice@example.com"))
        assertTrue(dump.contains("[REDACTED_NUM]"))
        assertFalse(dump.contains("0987654321"))
        assertTrue(dump.contains("<text len="))
        assertFalse(dump.contains("private long message"))
        assertTrue(dump.contains("Thước phim"))
    }

    @Test
    fun omitsShortNamesPinsFreeTextAndUntrustedMetadata() {
        for (label in listOf("Lan", "2781", "Hi/there", "Hello alice@example.org", "a.site/path#pin")) {
            val sanitized = NodeDumpSanitizer.sanitizeLabel(label).orEmpty()
            assertFalse(sanitized.contains(label))
            assertFalse(sanitized.contains("Hello"))
        }
        val node = UiNodeSnapshot(
            viewIdResourceName = "user@example.org",
            className = "Text\nsecret",
            text = "hello",
            contentDescription = "Home",
            isSelected = false,
            isClickable = true,
            isVisibleToUser = true,
            depth = 1,
            boundsWidth = 200,
            boundsHeight = 80,
        )
        val window = WindowSnapshot("com.android.chrome", "secret:123", 1080, 2400, listOf(node))
        val dump = NodeDumpSanitizer.formatSanitizedDump(window, "2026-12-20T04:15:00Z")
        assertFalse(dump.contains("example.org"))
        assertFalse(dump.contains("secret"))
        assertFalse(dump.contains("hello"))
        assertTrue(dump.contains("Home"))
    }
}
