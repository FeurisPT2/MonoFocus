package com.monofocus.xposed

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.StatsReportContract
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * Asynchronously reports blocked events from hooked target apps to MonoFocus's StatsReportProvider.
 * Debounces per target (10s) and backs off (5m) if Android 11+ AppsFilter blocks provider visibility.
 */
object XposedStatsReporter {
    private const val REPORT_COOLDOWN_MS = 10_000L
    private const val VISIBILITY_BACKOFF_MS = 5 * 60_000L

    private val providerUri: Uri = Uri.parse("content://${StatsReportContract.AUTHORITY}")
    private val lastReportByTarget = ConcurrentHashMap<BlockTarget, Long>()
    private val backoffUntilElapsedMs = AtomicLong(0L)
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "MonoFocusStatsReporter").apply { isDaemon = true }
    }

    fun reportAsync(
        context: Context?,
        target: BlockTarget,
        packageName: String,
        mechanism: BlockMechanism = BlockMechanism.LSPOSED_HOOK,
    ) {
        val appContext = context?.applicationContext ?: return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed < backoffUntilElapsedMs.get()) return

        val last = lastReportByTarget[target] ?: 0L
        if (last != 0L && (nowElapsed - last) < REPORT_COOLDOWN_MS) return
        lastReportByTarget[target] = nowElapsed

        val timestampMs = System.currentTimeMillis()
        executor.execute {
            runCatching {
                val extras = Bundle().apply {
                    putString(StatsReportContract.EXTRA_TARGET, target.name)
                    putString(StatsReportContract.EXTRA_MECHANISM, mechanism.name)
                    putString(StatsReportContract.EXTRA_PACKAGE, packageName)
                    putLong(StatsReportContract.EXTRA_TIMESTAMP_MS, timestampMs)
                }
                val result = appContext.contentResolver.call(
                    providerUri,
                    StatsReportContract.METHOD_REPORT_EVENT,
                    null,
                    extras,
                )
                if (result == null) {
                    // Provider hidden by AppsFilter or unavailable — back off to avoid wake/log spam.
                    backoffUntilElapsedMs.set(SystemClock.elapsedRealtime() + VISIBILITY_BACKOFF_MS)
                }
            }.onFailure {
                backoffUntilElapsedMs.set(SystemClock.elapsedRealtime() + VISIBILITY_BACKOFF_MS)
            }
        }
    }
}
