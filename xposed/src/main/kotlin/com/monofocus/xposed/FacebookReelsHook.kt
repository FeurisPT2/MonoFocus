package com.monofocus.xposed

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.policy.UrlMatcher
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.util.concurrent.atomic.AtomicLong

object FacebookReelsHook {
    private const val BOUNCE_COOLDOWN_MS = 600L
    private const val TAB_BAR_CONTAINER_CLASS = "com.facebook.navigation.tabbar.ui.TabBarContainerLayout"
    private const val TAB_BAR_VIEW_PAGER_CLASS = "com.facebook.navigation.viewpager.TabBarViewPager"

    private val urlMatcher = UrlMatcher()
    private val idCache = ResourceIdBlockCache(BlockTarget.FACEBOOK_REELS)
    private val lastBounceElapsedMs = AtomicLong(0L)

    fun install(packageName: String, classLoader: ClassLoader? = null) {
        hookReelsActivitiesAndIntents(packageName)
        runCatching { hookReelsFragments(packageName, classLoader) }
        hookReelsViews(packageName)
        runCatching {
            XposedBridge.log("MonoFocus: FacebookReelsHook installed for $packageName")
        }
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

                        val dataString = activity.intent?.dataString ?: return
                        val config = XposedConfigReader.getConfig()
                        val isReelsDeepLink = FacebookReelsMatcher.isReelsInternalUri(dataString) ||
                            urlMatcher.matchUrl(dataString, config.blockFbWatchUrls) == BlockTarget.FACEBOOK_REELS
                        if (isReelsDeepLink) {
                            activity.intent?.data = null
                            XposedStatsReporter.reportAsync(activity, BlockTarget.FACEBOOK_REELS, packageName)
                        }
                    }
                }

                override fun afterHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val activity = param.thisObject as? Activity ?: return
                        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return

                        val isReelsActivity = FacebookReelsMatcher.isReelsActivityClass(activity.javaClass.name)
                        if (isReelsActivity) {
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
                        val isReelsDeepLink = FacebookReelsMatcher.isReelsInternalUri(dataString) ||
                            urlMatcher.matchUrl(dataString, config.blockFbWatchUrls) == BlockTarget.FACEBOOK_REELS
                        if (!isReelsDeepLink) return
                        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return
                        intent.data = null
                        XposedStatsReporter.reportAsync(activity, BlockTarget.FACEBOOK_REELS, packageName)
                    }
                }
            },
        )
    }

    private fun hookReelsFragments(packageName: String, classLoader: ClassLoader?) {
        val loader = classLoader ?: return
        val fragmentClass = XposedHelpers.findClassIfExists("androidx.fragment.app.Fragment", loader) ?: return

        runCatching {
            XposedHelpers.findAndHookMethod(
                fragmentClass,
                "onViewCreated",
                View::class.java,
                Bundle::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        runCatching {
                            val fragment = param.thisObject ?: return
                            if (!isReelsFragment(fragment)) return
                            if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return
                            val rootView = param.args.firstOrNull() as? View
                            rootView?.visibility = View.GONE
                        }
                    }
                },
            )
        }

        runCatching {
            XposedHelpers.findAndHookMethod(
                fragmentClass,
                "onResume",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        runCatching {
                            val fragment = param.thisObject ?: return
                            if (!isReelsFragment(fragment)) return
                            if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return
                            hideFragmentView(fragment)
                            if (isFragmentVisibleToUser(fragment)) {
                                bounceOutOfReels(fragment, packageName, reason = "onResume:${fragment.javaClass.simpleName}")
                            }
                        }
                    }
                },
            )
        }

        runCatching {
            XposedHelpers.findAndHookMethod(
                fragmentClass,
                "setUserVisibleHint",
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        runCatching {
                            val visible = param.args.firstOrNull() as? Boolean ?: return
                            if (!visible) return
                            val fragment = param.thisObject ?: return
                            if (!isReelsFragment(fragment)) return
                            if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return
                            hideFragmentView(fragment)
                            bounceOutOfReels(fragment, packageName, reason = "setUserVisibleHint:${fragment.javaClass.simpleName}")
                        }
                    }
                },
            )
        }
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

        XposedHelpers.findAndHookMethod(
            View::class.java,
            "setContentDescription",
            CharSequence::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val desc = param.args.firstOrNull() as? CharSequence ?: return
                        if (desc.isEmpty()) return
                        val first = desc[0].lowercaseChar()
                        if (first != 'r' && first != 'v' && first != 'w' && first != 't') return
                        val view = param.thisObject as? View ?: return
                        if (view.visibility == View.GONE) return
                        if (!shouldHideByDescription(view, desc)) return
                        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return
                        view.visibility = View.GONE
                        XposedStatsReporter.reportAsync(view.context, BlockTarget.FACEBOOK_REELS, packageName)
                    }
                }
            },
        )
    }

    private fun isReelsFragment(fragment: Any): Boolean {
        if (FacebookReelsMatcher.isReelsFragmentClass(fragment.javaClass.name)) return true
        val args = runCatching { XposedHelpers.callMethod(fragment, "getArguments") as? Bundle }.getOrNull()
            ?: return false
        val extraUri = args.getString("extra_launch_uri")
        val hostedTabId = if (args.containsKey("hosted_tab_id")) args.getLong("hosted_tab_id", -1L) else null
        return FacebookReelsMatcher.isReelsFragmentArgs(
            extraLaunchUri = extraUri,
            hostedTabId = hostedTabId,
        )
    }

    private fun isFragmentVisibleToUser(fragment: Any): Boolean {
        val resumed = runCatching {
            XposedHelpers.callMethod(fragment, "isResumed") as? Boolean
        }.getOrNull() ?: return false
        if (!resumed) return false
        val visible = runCatching {
            XposedHelpers.callMethod(fragment, "isVisible") as? Boolean
        }.getOrNull() ?: return false
        if (!visible) return false
        val userHint = runCatching {
            XposedHelpers.callMethod(fragment, "getUserVisibleHint") as? Boolean
        }.getOrNull()
        if (userHint == false) return false
        val parent = runCatching {
            XposedHelpers.callMethod(fragment, "getParentFragment")
        }.getOrNull()
        if (parent != null) {
            val parentHint = runCatching {
                XposedHelpers.callMethod(parent, "getUserVisibleHint") as? Boolean
            }.getOrNull()
            if (parentHint == false) return false
        }
        return true
    }

    private fun isTabHostedReelsFragment(fragment: Any): Boolean {
        val lower = fragment.javaClass.name.lowercase()
        if ("videohomerootfragment" in lower || "watchfeedorwarionfragment" in lower || "fbchromefragment" in lower) {
            return true
        }
        val args = runCatching { XposedHelpers.callMethod(fragment, "getArguments") as? Bundle }.getOrNull()
        return args?.getBoolean("launched_from_tab", false) == true || args?.containsKey("hosted_tab_id") == true
    }

    private fun hideFragmentView(fragment: Any) {
        val view = runCatching { XposedHelpers.callMethod(fragment, "getView") as? View }.getOrNull()
        if (view != null && view.visibility != View.GONE) {
            view.visibility = View.GONE
        }
    }

    private fun bounceOutOfReels(fragment: Any, packageName: String, reason: String) {
        val now = SystemClock.elapsedRealtime()
        val prev = lastBounceElapsedMs.get()
        if (now - prev < BOUNCE_COOLDOWN_MS) return
        if (!lastBounceElapsedMs.compareAndSet(prev, now)) return

        val activity = runCatching {
            XposedHelpers.callMethod(fragment, "getActivity") as? Activity
        }.getOrNull() ?: return
        if (activity.isFinishing || activity.isDestroyed) return

        val tabHosted = isTabHostedReelsFragment(fragment)
        runCatching {
            XposedBridge.log("MonoFocus: blocking Facebook Reels ($reason)")
        }
        XposedStatsReporter.reportAsync(activity, BlockTarget.FACEBOOK_REELS, packageName)

        val decorView = activity.window?.decorView ?: return
        decorView.post {
            runCatching {
                if (activity.isFinishing || activity.isDestroyed) return@runCatching
                if (isMainHostActivity(activity)) {
                    val pager = findViewByClassName(decorView, TAB_BAR_VIEW_PAGER_CLASS)
                    val currentItem = pager?.let {
                        runCatching { XposedHelpers.callMethod(it, "getCurrentItem") as? Int }.getOrNull()
                    }
                    if (pager != null && currentItem != null && currentItem != 0) {
                        XposedHelpers.callMethod(pager, "setCurrentItem", 0, false)
                    } else if (!tabHosted) {
                        @Suppress("DEPRECATION")
                        activity.onBackPressed()
                    }
                } else {
                    activity.finish()
                }
            }
        }
    }

    private fun isMainHostActivity(activity: Activity): Boolean {
        val name = activity.javaClass.name
        return name.endsWith(".LoginActivity") || name.endsWith(".FbMainTabActivity")
    }

    private fun findViewByClassName(root: View, targetClassName: String): View? {
        if (root.javaClass.name == targetClassName) return root
        if (root !is ViewGroup) return null
        for (i in 0 until root.childCount) {
            val found = findViewByClassName(root.getChildAt(i), targetClassName)
            if (found != null) return found
        }
        return null
    }

    private fun shouldHideView(view: View): Boolean {
        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.FACEBOOK_REELS)) return false
        if (idCache.shouldHide(view)) return true
        val desc = view.contentDescription
        if (desc != null && shouldHideByDescription(view, desc)) return true
        return false
    }

    private fun shouldHideByDescription(view: View, desc: CharSequence): Boolean {
        if (isInsideTabBar(view) && FacebookReelsMatcher.isReelsTabBarDescription(desc)) {
            return true
        }
        if (view.isClickable && FacebookReelsMatcher.isExactReelsLabel(desc)) {
            return true
        }
        return false
    }

    private fun isInsideTabBar(view: View): Boolean {
        var parent = view.parent
        var hops = 0
        while (parent != null && hops < 2) {
            val clsName = parent.javaClass.name
            if (clsName == TAB_BAR_CONTAINER_CLASS || clsName.endsWith(".TabBarContainerLayout")) {
                return true
            }
            parent = (parent as? View)?.parent
            hops++
        }
        return false
    }
}
