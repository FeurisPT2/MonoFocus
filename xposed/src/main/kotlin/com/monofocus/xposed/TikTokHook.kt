package com.monofocus.xposed

import android.app.Activity
import android.os.Bundle
import com.monofocus.core.model.BlockTarget
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

object TikTokHook {
    fun install(packageName: String) {
        XposedHelpers.findAndHookMethod(
            Activity::class.java,
            "onCreate",
            Bundle::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    runCatching {
                        val activity = param.thisObject as? Activity ?: return
                        if (!XposedConfigReader.isTargetBlockedNow(BlockTarget.TIKTOK)) return
                        XposedStatsReporter.reportAsync(activity, BlockTarget.TIKTOK, packageName)
                        activity.finishAffinity()
                    }
                }
            },
        )
    }
}
