package com.monofocus.core.data

import com.monofocus.core.data.root.RootCommandBuilder
import com.monofocus.core.model.RootManagerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RootCommandBuilderTest {
    @Test fun routineUnsuspendRequiresAnOwnershipRecord() {
        val pkg = "com.ss.android.ugc.trill"
        val managed = RootCommandBuilder.buildManagedSuspendCommand(pkg, 10200, false)
        assertTrue("suspended.$pkg ] || exit 0" in managed)
        assertTrue("User 0:" in managed)
        val emergency = RootCommandBuilder.buildManagedSuspendCommand(pkg, 10200, false, emergency = true)
        assertTrue("suspended.$pkg ] || exit 0" !in emergency)
    }

    @Test fun bothFirewallFamiliesRefreshOnlyTheDedicatedChain() {
        val commands = RootCommandBuilder.buildFirewallSyncCommands(setOf(10299))
        assertEquals(2, commands.size)
        assertTrue(commands.all { "-F MONOFOCUS_UID" in it && "-F OUTPUT" !in it && "--uid-owner 10299" in it })
        assertTrue(RootCommandBuilder.buildFirewallSyncCommands(emptySet()).all { "-X MONOFOCUS_UID" in it })
    }

    @Test
    fun buildsPmSuspendAndUnsuspendCommands() {
        assertEquals(
            "pm suspend --user 0 com.ss.android.ugc.trill",
            RootCommandBuilder.buildSuspendCommand("com.ss.android.ugc.trill", suspend = true),
        )
        assertEquals(
            "pm unsuspend --user 0 com.ss.android.ugc.aweme",
            RootCommandBuilder.buildSuspendCommand("com.ss.android.ugc.aweme", suspend = false),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPackageNameInjection() {
        RootCommandBuilder.buildSuspendCommand("com.tiktok; rm -rf /", suspend = true)
    }

    @Test
    fun buildsUidFirewallCommandsForAppUidAndRejectsSystemUid() {
        val blockCmds = RootCommandBuilder.buildUidFirewallCommands(uid = 10_234, block = true)
        assertTrue(blockCmds.any { "iptables" in it && "--uid-owner 10234" in it && "REJECT" in it })
        assertTrue(blockCmds.any { "ip6tables" in it && "--uid-owner 10234" in it && "REJECT" in it })

        val unblockCmds = RootCommandBuilder.buildUidFirewallCommands(uid = 10_234, block = false)
        assertTrue(unblockCmds.any { "iptables -D" in it && "--uid-owner 10234" in it })
        assertTrue(unblockCmds.any { "ip6tables -D" in it && "--uid-owner 10234" in it })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSystemUidFirewall() {
        RootCommandBuilder.buildUidFirewallCommands(uid = 1000, block = true)
    }

    @Test
    fun buildsAccessibilityAndMagiskSyncCommands() {
        val a11y = RootCommandBuilder.buildGrantAccessibilityCommands(
            packageName = "com.monofocus.app",
            serviceComponent = "com.monofocus.app/com.monofocus.service.MonoFocusAccessibilityService",
        )
        assertTrue(a11y.any { "ACCESS_RESTRICTED_SETTINGS allow" in it })
        assertTrue(a11y.any { "enabled_accessibility_services" in it })
        assertTrue(a11y.any { "accessibility_enabled 1" in it })

        val sync = RootCommandBuilder.buildSyncMagiskConfigCommands(hostsEnabled = true, blockActive = false)
        assertTrue(sync.any { "HOSTS_ENABLED=%s" in it && "'1'" in it && "'0'" in it })
        assertTrue(
            sync.any {
                RootCommandBuilder.MAGISK_APPLY_SCRIPT in it &&
                    RootCommandBuilder.MAGISK_FALLBACK_APPLY_SCRIPT in it
            },
        )
    }

    @Test
    fun detectsRootManagerTypeFromShellOutput() {
        assertEquals(
            RootManagerType.KERNELSU,
            RootCommandBuilder.parseRootManagerOutput(listOf("", "KERNELSU")),
        )
        assertEquals(
            RootManagerType.APATCH,
            RootCommandBuilder.parseRootManagerOutput(listOf("APATCH")),
        )
        assertEquals(
            RootManagerType.MAGISK,
            RootCommandBuilder.parseRootManagerOutput(listOf("MAGISK")),
        )
        assertEquals(
            RootManagerType.GENERIC_SU,
            RootCommandBuilder.parseRootManagerOutput(emptyList()),
        )
        assertEquals(
            RootManagerType.GENERIC_SU,
            RootCommandBuilder.parseRootManagerOutput(listOf("UNKNOWN")),
        )

        val detectCmd = RootCommandBuilder.buildDetectRootManagerCommand()
        assertTrue("ksud" in detectCmd && "apd" in detectCmd && "magisk" in detectCmd)
    }
}
