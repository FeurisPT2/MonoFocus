package com.monofocus.service.accessibility

import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class AccessibilityBlockDetectorTest {
    private val detector = AccessibilityBlockDetector()
    private val now = LocalDateTime.of(2026, 12, 20, 12, 0)
    private val defaultConfig = FocusConfig()

    private fun detect(packageName: String, vararg nodes: UiNodeSnapshot) = detector.detect(
        window = WindowSnapshot(packageName, null, 1080, 2400, nodes.toList()),
        config = defaultConfig,
        now = now,
        lsposedActive = false,
    )

    private fun node(
        id: String? = null,
        className: String? = "android.view.View",
        text: String? = null,
        desc: String? = null,
        selected: Boolean = false,
        clickable: Boolean = false,
        visible: Boolean = true,
        depth: Int = 1,
        width: Int = 400,
        height: Int = 100,
    ) = UiNodeSnapshot(
        viewIdResourceName = id,
        className = className,
        text = text,
        contentDescription = desc,
        isSelected = selected,
        isClickable = clickable,
        isVisibleToUser = visible,
        depth = depth,
        boundsWidth = width,
        boundsHeight = height,
    )

    @Test
    fun blocksTikTokNativeInNonRootAndDefersWhenLsposedActive() {
        val window = WindowSnapshot(
            packageName = "com.ss.android.ugc.trill",
            className = "com.ss.android.ugc.aweme.main.MainActivity",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = emptyList(),
        )

        val nonRootResult = detector.detect(window, defaultConfig, now, lsposedActive = false)
        assertNotNull(nonRootResult)
        assertEquals(BlockTarget.TIKTOK, nonRootResult!!.target)
        assertEquals(BlockMechanism.ACCESSIBILITY_APP, nonRootResult.mechanism)
        assertEquals(BlockAction.GO_HOME, nonRootResult.action)

        // Smart Engine Coordination: skip native app when LSPosed handles it (pre-choice or ROOT).
        assertNull(detector.detect(window, defaultConfig, now, lsposedActive = true))
        assertNull(
            detector.detect(
                window,
                defaultConfig.copy(operationMode = OperationMode.ROOT, operationModeSelected = true),
                now,
                lsposedActive = true,
            ),
        )

        // Explicit NON_ROOT choice forces Accessibility blocking even if LSPosed is active.
        val forcedNonRoot = detector.detect(
            window,
            defaultConfig.copy(operationMode = OperationMode.NON_ROOT, operationModeSelected = true),
            now,
            lsposedActive = true,
        )
        assertNotNull(forcedNonRoot)
        assertEquals(BlockTarget.TIKTOK, forcedNonRoot!!.target)

        // Master off -> no block.
        assertNull(detector.detect(window, defaultConfig.copy(masterEnabled = false), now, lsposedActive = false))
    }

    @Test
    fun ignoresYouTubeHomeShortsShelfButBlocksFullscreenPlayerAndSelectedTab() {
        val homeShelfWindow = WindowSnapshot(
            packageName = "com.google.android.youtube",
            className = "com.google.android.apps.youtube.app.watchwhile.WatchWhileActivity",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = listOf(
                node(id = "com.google.android.youtube:id/reel_recycler", className = "androidx.recyclerview.widget.RecyclerView"),
                node(text = "Shorts", selected = false),
                node(desc = "Home", selected = true),
            ),
        )
        assertNull(detector.detect(homeShelfWindow, defaultConfig, now, lsposedActive = false))

        val playerWindow = homeShelfWindow.copy(
            nodes = listOf(
                node(id = "com.google.android.youtube:id/reel_watch_player"),
            ),
        )
        val playerResult = detector.detect(playerWindow, defaultConfig, now, lsposedActive = false)
        assertNotNull(playerResult)
        assertEquals(BlockTarget.YOUTUBE_SHORTS, playerResult!!.target)
        assertEquals(BlockAction.CLICK_HOME_TAB_OR_BACK, playerResult.action)

        val selectedTabWindow = homeShelfWindow.copy(
            packageName = "app.revanced.android.youtube",
            nodes = listOf(
                node(desc = "Shorts", selected = true, clickable = true),
            ),
        )
        assertNotNull(detector.detect(selectedTabWindow, defaultConfig, now, lsposedActive = false))
    }

    @Test
    fun ignoresYouTubePreviewActionsButRecognizesSelectedTabWithPosition() {
        val pkg = "com.google.android.youtube"
        assertNull(
            detect(
                pkg,
                node(id = "reel_dyn_like"),
                node(id = "reel_dyn_comment"),
                node(id = "reel_watch_player", visible = false),
                node(desc = "Shorts, tab 2 of 5"),
            ),
        )
        assertEquals(
            BlockTarget.YOUTUBE_SHORTS,
            detect(pkg, node(desc = "Shorts, tab 2 of 5", selected = true))?.target,
        )
    }

    @Test
    fun detectsFacebookReelsViaActivityAndLithoSignalsWithoutFalsePositiveOnFeed() {
        val newsFeedWindow = WindowSnapshot(
            packageName = "com.facebook.katana",
            className = "com.facebook.katana.activity.FbMainTabActivity",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = listOf(
                node(className = "androidx.recyclerview.widget.RecyclerView", height = 2000),
                node(desc = "Reels", selected = false),
                node(text = "News Feed"),
            ),
        )
        assertNull(detector.detect(newsFeedWindow, defaultConfig, now, lsposedActive = false))

        val activityWindow = newsFeedWindow.copy(
            className = "com.facebook.fbshorts.FbShortsViewerActivity",
            nodes = emptyList(),
        )
        val actResult = detector.detect(activityWindow, defaultConfig, now, lsposedActive = false)
        assertNotNull(actResult)
        assertEquals(BlockTarget.FACEBOOK_REELS, actResult!!.target)
        assertEquals(BlockAction.NAVIGATE_BACK, actResult.action)

        val lithoReelsWindow = newsFeedWindow.copy(
            nodes = listOf(
                node(className = "androidx.viewpager2.widget.ViewPager2", height = 2200),
                node(desc = "Thước phim", selected = false),
                node(desc = "Tạo thước phim"),
            ),
        )
        assertNotNull(detector.detect(lithoReelsWindow, defaultConfig, now, lsposedActive = false))
    }

    @Test
    fun feedShelfAndCommentPromptAreNotEvidenceOfAnOpenReel() {
        val pkg = "com.facebook.lite"
        val list = node(className = "androidx.recyclerview.widget.RecyclerView", height = 2300)
        assertNull(
            detect(
                pkg, list, node(text = "Reels"), node(desc = "Reels"), node(text = "Add a comment"),
                node(desc = "Create reel"), node(id = "fb_shorts_shelf"),
            ),
        )
        assertNull(detect(pkg, list, node(desc = "Original audio"), node(desc = "Remix")))
        assertEquals(
            BlockTarget.FACEBOOK_REELS,
            detect(pkg, list, node(desc = "Thước phim, tab 2/6", selected = true))?.target,
        )
    }

    @Test
    fun blocksBrowserUrlsEvenWhenLsposedActiveAndSupportsDomainOnlyFallback() {
        val shortsUrlWindow = WindowSnapshot(
            packageName = "com.android.chrome",
            className = "org.chromium.chrome.browser.ChromeTabbedActivity",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = listOf(
                node(id = "com.android.chrome:id/url_bar", className = "android.widget.EditText", text = "m.youtube.com/shorts/abc123"),
            ),
        )
        val result = detector.detect(shortsUrlWindow, defaultConfig, now, lsposedActive = true)
        assertNotNull(result)
        assertEquals(BlockTarget.YOUTUBE_SHORTS, result!!.target)
        assertEquals(BlockMechanism.ACCESSIBILITY_BROWSER, result.mechanism)

        // fb.watch respects blockFbWatchUrls toggle
        val fbWatchWindow = shortsUrlWindow.copy(
            nodes = listOf(
                node(id = "com.android.chrome:id/url_bar", className = "android.widget.EditText", text = "https://fb.watch/xyz/"),
            ),
        )
        assertNull(detector.detect(fbWatchWindow, defaultConfig.copy(blockFbWatchUrls = false), now, lsposedActive = true))
        assertNotNull(detector.detect(fbWatchWindow, defaultConfig.copy(blockFbWatchUrls = true), now, lsposedActive = true))

        // Stripped url_bar showing only domain falls back to WebView content cues
        val strippedYtWindow = shortsUrlWindow.copy(
            nodes = listOf(
                node(id = "com.android.chrome:id/url_bar", className = "android.widget.EditText", text = "m.youtube.com"),
                node(className = "android.webkit.WebView", desc = "Shorts", selected = true),
            ),
        )
        assertNotNull(detector.detect(strippedYtWindow, defaultConfig, now, lsposedActive = true))

        // Disabled target does not trigger browser blocking
        val disabledYt = defaultConfig.copy(
            targetModes = defaultConfig.targetModes + (BlockTarget.YOUTUBE_SHORTS to BlockMode.DISABLED),
        )
        assertNull(detector.detect(strippedYtWindow, disabledYt, now, lsposedActive = false))
    }

    @Test
    fun ignoresLinksInMessagesPageContentAndUnsubmittedAddressBarEdits() {
        val pkg = "com.android.chrome"
        val editable = node(className = "android.widget.EditText", text = "https://tiktok.com")
        assertNull(detect(pkg, editable))
        assertNull(detect(pkg, editable.copy(viewIdResourceName = "url_bar", isFocused = true)))
        assertNull(detect(pkg, node(id = "url_bar", text = "youtube.com"), node(text = "/shorts/example")))
        assertNull(
            detect(
                pkg,
                node(id = "url_bar", text = "m.facebook.com"),
                node(text = "Reels"), node(text = "Create reel"), node(text = "https://facebook.com/reel/1"),
            ),
        )
        assertNull(
            detect(
                pkg,
                node(id = "url_bar", text = "m.youtube.com/watch?v=abc"),
                node(className = "android.webkit.WebView", desc = "Shorts - YouTube"),
            ),
        )
    }

    @Test
    fun matchesBrowserToolbarUrlsAndWebViewTitlesWithMatchingOrigin() {
        val pkg = "org.mozilla.firefox"
        val addressBar = node(id = "mozac_browser_toolbar_url_view", desc = "m.facebook.com")
        val title = node(className = "android.webkit.WebView", desc = "Thước phim | Facebook")
        assertEquals(BlockTarget.FACEBOOK_REELS, detect(pkg, addressBar, title)?.target)
        assertNull(detect(pkg, addressBar.copy(contentDescription = "m.youtube.com"), title))
        assertEquals(
            BlockTarget.YOUTUBE_SHORTS,
            detect(pkg, node(id = "url_bar", text = "m.youtube.com"), node(id = "page_title", text = "Shorts - YouTube"))?.target,
        )
        assertEquals(
            BlockTarget.TIKTOK,
            detect(pkg, node(className = "android.widget.EditText", desc = "Thanh địa chỉ", text = "v.douyin.com/test"))?.target,
        )
    }
}
