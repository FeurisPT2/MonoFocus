package com.monofocus.schedule

import com.monofocus.core.data.repository.FocusConfigRepository
import com.monofocus.core.data.root.RootBridge
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.core.policy.BlockPolicyEvaluator
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates schedule transitions and system resyncs (boot, clock/timezone change, app update).
 * Syncs config mirror, reschedules the next alarm, and updates root enforcement if available.
 */
class ScheduleTransitionCoordinator(
    private val configRepository: FocusConfigRepository,
    private val alarmScheduler: ScheduleAlarmScheduler?,
    private val policyEvaluator: BlockPolicyEvaluator,
    private val rootBridge: RootBridge,
) {
    private val failures = MutableStateFlow<List<String>>(emptyList())
    private val nonRootTeardownDone = AtomicBoolean(false)
    val rootFailures = failures.asStateFlow()

    suspend fun handleScheduleTransition() = resyncAll()

    suspend fun resyncAll() {
        configRepository.syncNow()
    }

    suspend fun applyConfig(config: FocusConfig) {
        // Arm the next alarm before invoking su, which may be waiting on user interaction.
        alarmScheduler?.scheduleNextTransition(config)
        syncRootEnforcement(config)
    }

    suspend fun syncRootEnforcement(
        config: FocusConfig,
        now: LocalDateTime = LocalDateTime.now(),
    ) {
        val root = config.operationMode == OperationMode.ROOT
        if (root) {
            nonRootTeardownDone.set(false)
        } else if (!config.operationModeSelected || nonRootTeardownDone.get()) {
            return
        }
        if (!rootBridge.isRootAvailable()) {
            failures.value = if (root) listOf("Quyền Root") else emptyList()
            if (!root) nonRootTeardownDone.set(true)
            return
        }

        val failed = mutableListOf<String>()
        val blocked = root && policyEvaluator.isTargetBlocked(BlockTarget.TIKTOK, config, now)
        // Try all layers, even if one fails. The helper only releases our own suspensions.
        if (!rootBridge.setTikTokSuspended(config.rootSuspendTikTok && blocked).success) {
            failed += "Đóng băng TikTok"
        }
        if (!rootBridge.setTikTokUidFirewall(config.rootUidFirewallTikTok && blocked).success) {
            failed += "Tường lửa UID"
        }
        if (rootBridge.isMagiskModuleInstalled() &&
            !rootBridge.syncMagiskHostsState(hostsEnabled = root && config.masterEnabled, blockActive = blocked).success
        ) {
            failed += "Hosts"
        }
        failures.value = failed
        if (!root && failed.isEmpty()) {
            nonRootTeardownDone.set(true)
        }
    }
}
