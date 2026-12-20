package com.monofocus.xposed

import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.TargetPackages
import de.robv.android.xposed.callbacks.XC_LoadPackage

object MonoFocusHookRouter {
    fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val pkg = lpparam.packageName ?: return
        when (TargetPackages.targetForNativePackage(pkg)) {
            BlockTarget.TIKTOK -> TikTokHook.install(pkg)
            BlockTarget.YOUTUBE_SHORTS -> YouTubeShortsHook.install(pkg)
            BlockTarget.FACEBOOK_REELS -> FacebookReelsHook.install(pkg, lpparam.classLoader)
            null -> Unit
        }
    }
}
