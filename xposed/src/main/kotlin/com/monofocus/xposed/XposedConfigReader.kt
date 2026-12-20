package com.monofocus.xposed

import android.os.SystemClock
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.FocusConfigCodec
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.StatsReportContract
import com.monofocus.core.model.XposedPrefsContract
import com.monofocus.core.policy.BlockPolicyEvaluator
import de.robv.android.xposed.XSharedPreferences
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Reads mirrored FocusConfig (including serialized ScheduleRules) from MonoFocus's
 * MODE_WORLD_READABLE SharedPreferences with throttled hasFileChanged() checks.
 */
object XposedConfigReader {
    private const val RELOAD_THROTTLE_MS = 4_000L

    private val policyEvaluator = BlockPolicyEvaluator()
    private val cachedConfig = AtomicReference(FocusConfig())
    private val lastCheckElapsedMs = AtomicLong(0L)
    private val prefsRef = AtomicReference<XSharedPreferences?>(null)

    fun getConfig(): FocusConfig {
        maybeReload()
        return cachedConfig.get()
    }

    fun isTargetBlockedNow(target: BlockTarget): Boolean {
        val config = getConfig()
        if (config.operationMode == OperationMode.NON_ROOT && config.operationModeSelected) {
            return false
        }
        return policyEvaluator.isTargetBlocked(target, config, LocalDateTime.now())
    }

    private fun maybeReload() {
        val nowElapsed = SystemClock.elapsedRealtime()
        val lastCheck = lastCheckElapsedMs.get()
        if (lastCheck != 0L && (nowElapsed - lastCheck) < RELOAD_THROTTLE_MS) {
            return
        }
        if (!lastCheckElapsedMs.compareAndSet(lastCheck, nowElapsed)) {
            return
        }

        runCatching {
            val prefs = getOrCreatePrefs()
            if (lastCheck == 0L || prefs.hasFileChanged()) {
                prefs.reload()
                val raw = prefs.getString(XposedPrefsContract.KEY_CONFIG_JSON, null)
                FocusConfigCodec.decode(raw)?.let { decoded ->
                    cachedConfig.set(decoded)
                }
            }
        }
    }

    private fun getOrCreatePrefs(): XSharedPreferences {
        prefsRef.get()?.let { return it }
        val created = XSharedPreferences(
            StatsReportContract.HOST_PACKAGE,
            XposedPrefsContract.PREFS_NAME,
        ).apply {
            makeWorldReadable()
        }
        prefsRef.compareAndSet(null, created)
        return prefsRef.get() ?: created
    }
}
