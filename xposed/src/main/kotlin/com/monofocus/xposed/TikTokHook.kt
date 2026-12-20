package com.monofocus.xposed

import android.app.Activity
import android.os.Bundle
import com.monofocus.core.model.BlockTarget
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

object TikTokHook {
    fun install(packageName: String) {
        val guard = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                runCatching {
                    val activity = param.thisObject as? Activity ?: return
                    if (activity.isFinishing || !XposedConfigReader.isTargetBlockedNow(BlockTarget.TIKTOK)) return
                    activity.finishAffinity()
                    XposedStatsReporter.reportAsync(activity, BlockTarget.TIKTOK, packageName)
                }
            }
        }
        XposedHelpers.findAndHookMethod(Activity::class.java, "onCreate", Bundle::class.java, guard)
        XposedHelpers.findAndHookMethod(Activity::class.java, "onResume", guard)
    }
}
