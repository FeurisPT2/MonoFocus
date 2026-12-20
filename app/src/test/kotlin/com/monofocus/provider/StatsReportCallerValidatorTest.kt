package com.monofocus.provider

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsReportCallerValidatorTest {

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
