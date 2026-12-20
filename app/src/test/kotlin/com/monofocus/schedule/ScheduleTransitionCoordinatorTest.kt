package com.monofocus.schedule

import com.monofocus.core.data.db.ScheduleRuleDao
import com.monofocus.core.data.db.ScheduleRuleEntity
import com.monofocus.core.data.prefs.FocusSettings
import com.monofocus.core.data.prefs.FocusSettingsStore
import com.monofocus.core.data.repository.FocusConfigRepository
import com.monofocus.core.data.root.RootActionResult
import com.monofocus.core.data.root.RootBridge
import com.monofocus.core.data.xposed.ConfigMirror
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.RootManagerType
import com.monofocus.core.policy.BlockPolicyEvaluator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleTransitionCoordinatorTest {
    private val now = LocalDateTime.of(2026, 12, 20, 12, 0)

    @Test
    fun reportsMissingRootAndClearsWarningAfterRecovery() = runBlocking {
        val bridge = FakeRootBridge(rootAvailable = false, magiskInstalled = false, suspended = false)
        val coordinator = createCoordinator(bridge)
        val config = FocusConfig(operationMode = OperationMode.ROOT, operationModeSelected = true)
        coordinator.syncRootEnforcement(config, now)
        assertTrue(coordinator.rootFailures.value.isNotEmpty())
        bridge.rootAvailable = true
        coordinator.syncRootEnforcement(config, now)
        assertTrue(coordinator.rootFailures.value.isEmpty())
    }

    @Test
    fun appliesRootLayersWhenOperationModeIsRoot() = runBlocking {
        val fakeRoot = FakeRootBridge(rootAvailable = true, magiskInstalled = true, suspended = false)
        val coordinator = createCoordinator(fakeRoot)
        val config = FocusConfig(
            masterEnabled = true,
            rootSuspendTikTok = true,
            rootUidFirewallTikTok = true,
            operationMode = OperationMode.ROOT,
            operationModeSelected = true,
        )

        coordinator.syncRootEnforcement(config, now)

        assertEquals(listOf(true), fakeRoot.suspendCalls)
        assertEquals(listOf(true), fakeRoot.firewallCalls)
        assertEquals(listOf(true to true), fakeRoot.hostsSyncCalls)
    }

    @Test
    fun tearsDownRootLayersWhenNonRootExplicitlySelected() = runBlocking {
        val fakeRoot = FakeRootBridge(rootAvailable = true, magiskInstalled = true, suspended = true)
        val coordinator = createCoordinator(fakeRoot)
        val config = FocusConfig(
            masterEnabled = true,
            rootSuspendTikTok = true,
            rootUidFirewallTikTok = true,
            operationMode = OperationMode.NON_ROOT,
            operationModeSelected = true,
        )

        coordinator.syncRootEnforcement(config, now)

        assertEquals(listOf(false), fakeRoot.suspendCalls)
        assertEquals(listOf(false), fakeRoot.firewallCalls)
        assertEquals(listOf(false to false), fakeRoot.hostsSyncCalls)
        assertEquals(1, fakeRoot.rootCheckCalls)

        // Subsequent NON_ROOT syncs must not re-invoke su after teardown succeeded.
        coordinator.syncRootEnforcement(config, now)
        assertEquals(1, fakeRoot.rootCheckCalls)
        assertEquals(listOf(false), fakeRoot.suspendCalls)

        // Switching back to ROOT re-enables root sync and allows future teardown again.
        val rootConfig = config.copy(operationMode = OperationMode.ROOT)
        coordinator.syncRootEnforcement(rootConfig, now)
        assertEquals(2, fakeRoot.rootCheckCalls)
        assertEquals(listOf(false, true), fakeRoot.suspendCalls)
    }

    @Test
    fun doesNotTearDownHostsBeforeUserSelectsMode() = runBlocking {
        val fakeRoot = FakeRootBridge(rootAvailable = true, magiskInstalled = true, suspended = true)
        val coordinator = createCoordinator(fakeRoot)
        val config = FocusConfig(
            masterEnabled = true,
            operationMode = OperationMode.NON_ROOT,
            operationModeSelected = false,
        )

        coordinator.syncRootEnforcement(config, now)

        assertTrue(fakeRoot.suspendCalls.isEmpty())
        assertTrue(fakeRoot.firewallCalls.isEmpty())
        assertTrue(fakeRoot.hostsSyncCalls.isEmpty())
    }

    private fun createCoordinator(rootBridge: RootBridge): ScheduleTransitionCoordinator {
        val repo = FocusConfigRepository(
            settingsStore = NoOpSettingsStore(),
            scheduleRuleDao = NoOpScheduleRuleDao(),
            configMirror = NoOpConfigMirror(),
        )
        return ScheduleTransitionCoordinator(
            configRepository = repo,
            alarmScheduler = null,
            policyEvaluator = BlockPolicyEvaluator(),
            rootBridge = rootBridge,
        )
    }

    private class FakeRootBridge(
        var rootAvailable: Boolean,
        private val magiskInstalled: Boolean,
        private val suspended: Boolean,
    ) : RootBridge {
        var rootCheckCalls = 0
        val suspendCalls = mutableListOf<Boolean>()
        val firewallCalls = mutableListOf<Boolean>()
        val hostsSyncCalls = mutableListOf<Pair<Boolean, Boolean>>()

        override suspend fun isRootAvailable(): Boolean {
            rootCheckCalls++
            return rootAvailable
        }
        override suspend fun detectRootManager(): RootManagerType = RootManagerType.KERNELSU
        override suspend fun isMagiskModuleInstalled(): Boolean = magiskInstalled
        override suspend fun setTikTokSuspended(suspend: Boolean): RootActionResult {
            suspendCalls.add(suspend)
            return RootActionResult(true, "")
        }

        override suspend fun emergencyUnsuspendAllTikTok(): RootActionResult = RootActionResult(true, "")
        override suspend fun isAnyTikTokSuspended(): Boolean = suspended
        override suspend fun setTikTokUidFirewall(block: Boolean): RootActionResult {
            firewallCalls.add(block)
            return RootActionResult(true, "")
        }

        override suspend fun grantAccessibilityOneTap(serviceComponent: String): RootActionResult =
            RootActionResult(true, "")

        override suspend fun syncMagiskHostsState(hostsEnabled: Boolean, blockActive: Boolean): RootActionResult {
            hostsSyncCalls.add(hostsEnabled to blockActive)
            return RootActionResult(true, "")
        }
    }

    private class NoOpSettingsStore : FocusSettingsStore {
        override val settingsFlow: Flow<FocusSettings> = MutableStateFlow(FocusSettings())
        override suspend fun setMasterEnabled(enabled: Boolean) = Unit
        override suspend fun setSession(session: com.monofocus.core.model.TimedSession?) = Unit
        override suspend fun applySchedule(targets: Set<BlockTarget>) = Unit
        override suspend fun setTargetMode(target: BlockTarget, mode: BlockMode) = Unit
        override suspend fun setBlockFbWatchUrls(enabled: Boolean) = Unit
        override suspend fun setBlockToastEnabled(enabled: Boolean) = Unit
        override suspend fun setStrictMode(enabled: Boolean, cooldownSeconds: Int?) = Unit
        override suspend fun setRootSuspendTikTok(enabled: Boolean) = Unit
        override suspend fun setRootUidFirewallTikTok(enabled: Boolean) = Unit
        override suspend fun setStatsCooldownSeconds(seconds: Int) = Unit
        override suspend fun setOperationMode(mode: OperationMode) = Unit
    }

    private class NoOpScheduleRuleDao : ScheduleRuleDao {
        override fun observeAll(): Flow<List<ScheduleRuleEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAll(): List<ScheduleRuleEntity> = emptyList()
        override suspend fun getById(id: Long): ScheduleRuleEntity? = null
        override suspend fun upsert(rule: ScheduleRuleEntity): Long = 1L
        override suspend fun setEnabled(id: Long, enabled: Boolean) = Unit
        override suspend fun deleteById(id: Long) = Unit
    }

    private class NoOpConfigMirror : ConfigMirror {
        override suspend fun sync(config: FocusConfig, nowMillis: Long): Boolean = true
        override fun isLsposedModuleActive(): Boolean = false
        override fun readLastSyncedConfig(): FocusConfig? = null
    }
}
