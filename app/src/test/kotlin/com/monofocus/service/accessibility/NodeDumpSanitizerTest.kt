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
        assertTrue(dump.contains("https://youtube.com/shorts/abc123?[REDACTED]"))
        assertFalse(dump.contains("secret"))
        assertTrue(dump.contains("[REDACTED_EMAIL]"))
        assertFalse(dump.contains("alice@example.com"))
        assertTrue(dump.contains("[REDACTED_NUM]"))
        assertFalse(dump.contains("0987654321"))
        assertTrue(dump.contains("<text len="))
        assertFalse(dump.contains("private long message"))
        assertTrue(dump.contains("Thước phim"))
    }
}
