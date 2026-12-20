package com.monofocus.provider

import com.monofocus.core.model.StatsReportContract
import com.monofocus.core.model.TargetPackages
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.BlockMechanism

object StatsReportCallerValidator {
    fun isAuthorizedCaller(
        callerPackages: Set<String>,
        reportedPackage: String,
        hostPackage: String = StatsReportContract.HOST_PACKAGE,
    ): Boolean {
        if (callerPackages.isEmpty() || reportedPackage.isBlank()) return false
        if (hostPackage in callerPackages) return true

        return reportedPackage in callerPackages && TargetPackages.targetForNativePackage(reportedPackage) != null
    }

    fun validReport(pkg: String, target: BlockTarget, mechanism: BlockMechanism, timestamp: Long, now: Long): Boolean =
        TargetPackages.targetForNativePackage(pkg) == target &&
            mechanism == BlockMechanism.LSPOSED_HOOK &&
            timestamp in (now - 60_000L)..now
}

/** The module being enabled globally says nothing about the scope of a particular package. */
class HookActivity(
    private val deferralWindowMs: Long = DEFAULT_DEFERRAL_WINDOW_MS,
    private val rateLimitWindowMs: Long = DEFAULT_RATE_LIMIT_WINDOW_MS,
) {
    private val lastBlock = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun record(pkg: String, elapsed: Long) { lastBlock[pkg] = elapsed }

    fun isRateLimited(pkg: String, elapsed: Long): Boolean {
        val last = lastBlock[pkg] ?: return false
        return elapsed - last in 0L until rateLimitWindowMs
    }

    fun handledRecently(pkg: String, elapsed: Long): Boolean {
        val last = lastBlock[pkg] ?: return false
        return elapsed - last in 0L until deferralWindowMs
    }

    companion object {
        // Must outlast XposedStatsReporter's 10s report cooldown so Accessibility stays deferred.
        const val DEFAULT_DEFERRAL_WINDOW_MS = 12_000L
        const val DEFAULT_RATE_LIMIT_WINDOW_MS = 1_200L
    }
}
