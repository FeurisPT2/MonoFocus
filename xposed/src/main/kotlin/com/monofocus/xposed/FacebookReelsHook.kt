package com.monofocus.xposed

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.policy.UrlMatcher
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

object FacebookReelsHook {
    private val urlMatcher = UrlMatcher()
    private val idCache = ResourceIdBlockCache(BlockTarget.FACEBOOK_REELS)

    private val REELS_ACTIVITY_HINTS: Set<String> = setOf(
        "fbshorts",
        "reelsviewer",
        "reelsactivity",
        "shortsviewer",
    )

    private val REELS_TAB_LABELS: Set<String> = setOf(
        "reels",
        "thước phim",
    )

    fun install(packageName: String) {
        hookReelsActivitiesAndIntents(packageName)
        hookReelsViews(packageName)
    }

    private fun hookReelsActivitiesAndIntents(packageName: String) {
        XposedHelpers.findAndHookMethod(
            Activity::class.java,
            "onCreate",
            Bundle::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val activity = param.thisObject as? Activity ?: return
                        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return

                        val classNameLower = activity.javaClass.name.lowercase()
                        val isReelsActivity = REELS_ACTIVITY_HINTS.any { it in classNameLower }
                        val dataString = activity.intent?.dataString
                        val config = XposedConfigReader.getConfig()
                        val isReelsDeepLink = dataString != null &&
                            urlMatcher.matchUrl(dataString, config.blockFbWatchUrls) == BlockTarget.FACEBOOK_REELS

                        if (isReelsActivity || isReelsDeepLink) {
                            if (isReelsDeepLink) {
                                activity.intent?.data = null
                            }
                            XposedStatsReporter.reportAsync(activity, BlockTarget.FACEBOOK_REELS, packageName)
                            activity.finish()
                        }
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
                        val dataString = intent.dataString ?: return
                        val config = XposedConfigReader.getConfig()
                        if (urlMatcher.matchUrl(dataString, config.blockFbWatchUrls) != BlockTarget.FACEBOOK_REELS) {
                            return
                        }
                        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return
                        intent.data = null
                        XposedStatsReporter.reportAsync(activity, BlockTarget.FACEBOOK_REELS, packageName)
                    }
                }
            },
        )
    }

    private fun hookReelsViews(packageName: String) {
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
                        XposedStatsReporter.reportAsync(view.context, BlockTarget.FACEBOOK_REELS, packageName)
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
                        XposedStatsReporter.reportAsync(view.context, BlockTarget.FACEBOOK_REELS, packageName)
                    }
                }
            },
        )
    }

    private fun shouldHideView(view: View): Boolean {
        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return false
        if (idCache.shouldHide(view)) return true
        if (view.isClickable) {
            val desc = view.contentDescription?.toString()?.trim()?.lowercase()
            if (desc in REELS_TAB_LABELS) return true
        }
        return false
    }
}
