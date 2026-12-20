package com.monofocus.core.data.root

import android.content.Context
import android.content.pm.PackageManager
import com.monofocus.core.model.RootManagerType
import com.monofocus.core.model.TargetPackages
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RootActionResult(
    val success: Boolean,
    val output: String,
)

interface RootBridge {
    suspend fun isRootAvailable(): Boolean
    suspend fun detectRootManager(): RootManagerType
    suspend fun isMagiskModuleInstalled(): Boolean
    suspend fun setTikTokSuspended(suspend: Boolean): RootActionResult
    suspend fun emergencyUnsuspendAllTikTok(): RootActionResult
    suspend fun isAnyTikTokSuspended(): Boolean
    suspend fun setTikTokUidFirewall(block: Boolean): RootActionResult
    suspend fun grantAccessibilityOneTap(serviceComponent: String): RootActionResult
    suspend fun syncMagiskHostsState(hostsEnabled: Boolean, blockActive: Boolean): RootActionResult
}

class LibsuRootShellHelper(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RootBridge {
    private val appContext = context.applicationContext

    override suspend fun isRootAvailable(): Boolean = withContext(ioDispatcher) {
        if (android.os.Process.myUid() >= 100_000) return@withContext false
        runCatching {
            val result = Shell.cmd("id").exec()
            result.isSuccess && result.out.any { "uid=0" in it }
        }.getOrDefault(false)
    }

    override suspend fun detectRootManager(): RootManagerType = withContext(ioDispatcher) {
        runCatching {
            val result = Shell.cmd(RootCommandBuilder.buildDetectRootManagerCommand()).exec()
            RootCommandBuilder.parseRootManagerOutput(result.out)
        }.getOrDefault(RootManagerType.GENERIC_SU)
    }

    override suspend fun isMagiskModuleInstalled(): Boolean = withContext(ioDispatcher) {
        runCatching {
            Shell.cmd(
                "test -f ${RootCommandBuilder.MAGISK_MODULE_DIR}/module.prop || " +
                    "test -f ${RootCommandBuilder.MAGISK_UPDATE_MODULE_DIR}/module.prop || " +
                    "test -x ${RootCommandBuilder.MAGISK_FALLBACK_APPLY_SCRIPT}",
            ).exec().isSuccess
        }.getOrDefault(false)
    }

    override suspend fun setTikTokSuspended(suspend: Boolean): RootActionResult =
        updateSuspension(suspend, emergency = false)

    override suspend fun emergencyUnsuspendAllTikTok(): RootActionResult =
        updateSuspension(suspend = false, emergency = true)

    private suspend fun updateSuspension(suspend: Boolean, emergency: Boolean) =
        withContext(ioDispatcher) {
            val commands = TargetPackages.TIKTOK_PACKAGES.map { pkg ->
                RootCommandBuilder.buildManagedSuspendCommand(pkg, ownerUid(pkg), suspend, emergency)
            }
            executeCommands(commands, independent = true)
        }

    override suspend fun isAnyTikTokSuspended(): Boolean = withContext(ioDispatcher) {
        val installed = TargetPackages.TIKTOK_PACKAGES.filter { ownerUid(it) != null }
        if (installed.isEmpty()) return@withContext false
        runCatching {
            installed.any { pkg ->
                val out = Shell.cmd(RootCommandBuilder.ownerPackageState(pkg)).exec().out
                out.any { "suspended=true" in it }
            }
        }.getOrDefault(false)
    }

    override suspend fun setTikTokUidFirewall(block: Boolean): RootActionResult =
        withContext(ioDispatcher) {
            val uids = if (block) TargetPackages.TIKTOK_PACKAGES.mapNotNull(::ownerUid).toSet() else emptySet()
            executeCommands(RootCommandBuilder.buildFirewallSyncCommands(uids), independent = true)
        }

    override suspend fun grantAccessibilityOneTap(serviceComponent: String): RootActionResult =
        withContext(ioDispatcher) {
            val commands = RootCommandBuilder.buildGrantAccessibilityCommands(
                packageName = appContext.packageName,
                serviceComponent = serviceComponent,
            )
            executeCommands(commands)
        }

    override suspend fun syncMagiskHostsState(
        hostsEnabled: Boolean,
        blockActive: Boolean,
    ): RootActionResult = withContext(ioDispatcher) {
        executeCommands(
            RootCommandBuilder.buildSyncMagiskConfigCommands(
                hostsEnabled = hostsEnabled,
                blockActive = blockActive,
            ),
        )
    }

    private fun ownerUid(pkg: String): Int? = try {
        appContext.packageManager.getApplicationInfo(pkg, 0).uid.takeIf { it in 10_000..19_999 }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun executeCommands(commands: List<String>, independent: Boolean = false): RootActionResult =
        runCatching {
            if (android.os.Process.myUid() >= 100_000) return RootActionResult(false, "Chỉ áp dụng cho user 0")
            val result = Shell.cmd(RootCommandBuilder.buildBatch(commands, independent)).exec()
            val combinedOutput = (result.out + result.err).joinToString("\n")
            RootActionResult(success = result.isSuccess, output = combinedOutput)
        }.getOrElse { error ->
            RootActionResult(success = false, output = error.message ?: "Root command failed")
        }

    companion object {
        init {
            runCatching {
                Shell.setDefaultBuilder(
                    Shell.Builder.create()
                        .setFlags(Shell.FLAG_MOUNT_MASTER)
                        .setTimeout(10),
                )
            }
        }
    }
}
