package com.monofocus.xposed

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.policy.UrlMatcher
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

object YouTubeShortsHook {
    private val urlMatcher = UrlMatcher()
    private val idCache = ResourceIdBlockCache(BlockTarget.YOUTUBE_SHORTS)

    fun install(packageName: String) {
        hookShortsDeepLinks(packageName)
        hookShortsViews(packageName)
    }

    private fun hookShortsDeepLinks(packageName: String) {
        XposedHelpers.findAndHookMethod(
            Activity::class.java,
            "onCreate",
            Bundle::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val activity = param.thisObject as? Activity ?: return
                        handleIntent(activity, activity.intent, packageName, finishIfMatched = true)
                    }
                }
            },
        )

        XposedHelpers.findAndHookMethod(
            Activity::class.java,
            "onNewIntent",
            Intent::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val activity = param.thisObject as? Activity ?: return
                        val intent = param.args.firstOrNull() as? Intent ?: return
                        handleIntent(activity, intent, packageName, finishIfMatched = false)
                    }
                }
            },
        )
    }

    private fun handleIntent(
        activity: Activity,
        intent: Intent?,
        packageName: String,
        finishIfMatched: Boolean,
    ) {
        val dataString = intent?.dataString ?: return
        if (urlMatcher.matchUrl(dataString) != BlockTarget.YOUTUBE_SHORTS) return
        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.YOUTUBE_SHORTS)) return

        intent.data = null
        XposedStatsReporter.reportAsync(activity, BlockTarget.YOUTUBE_SHORTS, packageName)
        if (finishIfMatched) {
            activity.finish()
        }
    }

    private fun hookShortsViews(packageName: String) {
        XposedHelpers.findAndHookMethod(
            View::class.java,
            "setVisibility",
            Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val visibility = param.args.firstOrNull() as? Int ?: return
                        if (visibility == View.GONE) return
                        val view = param.thisObject as? View ?: return
                        if (!shouldHideView(view)) return
                        param.args[0] = View.GONE
                        XposedStatsReporter.reportAsync(view.context, BlockTarget.YOUTUBE_SHORTS, packageName)
                    }
                }
            },
        )

        XposedHelpers.findAndHookMethod(
            View::class.java,
            "onAttachedToWindow",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val view = param.thisObject as? View ?: return
                        if (view.visibility == View.GONE) return
                        if (!shouldHideView(view)) return
                        view.visibility = View.GONE
                        XposedStatsReporter.reportAsync(view.context, BlockTarget.YOUTUBE_SHORTS, packageName)
                    }
                }
            },
        )
    }

    private fun shouldHideView(view: View): Boolean {
        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.YOUTUBE_SHORTS)) return false
        if (idCache.shouldHide(view)) return true
        if (view.isClickable) {
            val desc = view.contentDescription?.toString()?.trim()?.lowercase()
            if (desc == "shorts") return true
        }
        return false
    }
}
