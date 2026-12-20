package com.monofocus.provider

import com.monofocus.core.model.StatsReportContract
import com.monofocus.core.model.TargetPackages

object StatsReportCallerValidator {
    fun isAuthorizedCaller(
        callerPackages: Set<String>,
        reportedPackage: String,
        hostPackage: String = StatsReportContract.HOST_PACKAGE,
    ): Boolean {
        if (callerPackages.isEmpty() || reportedPackage.isBlank()) return false
        if (hostPackage in callerPackages) return true

        val isTargetCaller = callerPackages.any { pkg ->
            TargetPackages.targetForNativePackage(pkg) != null
        }
        return isTargetCaller && reportedPackage in callerPackages
    }
}
