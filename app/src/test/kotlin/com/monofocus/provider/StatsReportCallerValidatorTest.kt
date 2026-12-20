package com.monofocus.provider

import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.BlockMechanism

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsReportCallerValidatorTest {
    @Test fun rejectsInvalidAttributionAndExpiredEvents() {
        val pkg = "com.facebook.katana"
        val validator = StatsReportCallerValidator
        val target = BlockTarget.FACEBOOK_REELS
        val hook = BlockMechanism.LSPOSED_HOOK
        assertTrue(validator.validReport(pkg, target, hook, 99000, 100000))
        assertFalse(validator.validReport(pkg, BlockTarget.TIKTOK, hook, 99000, 100000))
        assertFalse(validator.validReport(pkg, target, BlockMechanism.DNS_VPN, 99000, 100000))
        assertFalse(validator.validReport(pkg, target, hook, 100001, 100000))
        assertFalse(validator.validReport(pkg, target, hook, 20000, 100000))
        assertFalse(validator.isAuthorizedCaller(setOf(pkg, "unknown.app"), "unknown.app"))
    }

    @Test fun onlyTheReportingPackageIsDebounced() {
        val activity = HookActivity()
        activity.record("com.facebook.katana", 100)
        assertTrue(activity.isRateLimited("com.facebook.katana", 1299))
        assertFalse(activity.isRateLimited("com.facebook.katana", 1300))
        assertTrue(activity.handledRecently("com.facebook.katana", 10_100))
        assertTrue(activity.handledRecently("com.facebook.katana", 12_099))
        assertFalse(activity.handledRecently("com.facebook.lite", 101))
        assertFalse(activity.handledRecently("com.facebook.katana", 12_100))
    }

    @Test
    fun allowsMatchingTargetAppAndHostPackage() {
        assertTrue(
            StatsReportCallerValidator.isAuthorizedCaller(
                callerPackages = setOf("com.google.android.youtube"),
                reportedPackage = "com.google.android.youtube",
            ),
        )
        assertTrue(
            StatsReportCallerValidator.isAuthorizedCaller(
                callerPackages = setOf("app.revanced.android.youtube"),
                reportedPackage = "app.revanced.android.youtube",
            ),
        )
        assertTrue(
            StatsReportCallerValidator.isAuthorizedCaller(
                callerPackages = setOf("com.monofocus.app"),
                reportedPackage = "com.ss.android.ugc.trill",
            ),
        )
    }

    @Test
    fun rejectsUnknownCallersAndSpoofedPackages() {
        assertFalse(
            StatsReportCallerValidator.isAuthorizedCaller(
                callerPackages = setOf("com.evil.spammer"),
                reportedPackage = "com.evil.spammer",
            ),
        )
        assertFalse(
            StatsReportCallerValidator.isAuthorizedCaller(
                callerPackages = setOf("com.google.android.youtube"),
                reportedPackage = "com.ss.android.ugc.trill",
            ),
        )
        assertFalse(
            StatsReportCallerValidator.isAuthorizedCaller(
                callerPackages = emptySet(),
                reportedPackage = "com.google.android.youtube",
            ),
        )
    }
}
