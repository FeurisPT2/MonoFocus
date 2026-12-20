package com.monofocus.schedule

import com.monofocus.core.data.repository.FocusConfigRepository
import com.monofocus.core.data.root.RootBridge
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.core.policy.BlockPolicyEvaluator
import java.time.LocalDateTime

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
    suspend fun handleScheduleTransition(): ScheduleAlarmResult = resyncAll()

    suspend fun resyncAll(): ScheduleAlarmResult {
        val config: FocusConfig = configRepository.syncNow(notifyListener = false)
        syncRootEnforcement(config)
        return alarmScheduler?.scheduleNextTransition(config.schedules)
            ?: ScheduleAlarmResult.NoUpcomingTransition
    }

    suspend fun syncRootEnforcement(
        config: FocusConfig,
        now: LocalDateTime = LocalDateTime.now(),
    ) {
        if (!rootBridge.isRootAvailable()) return

        if (config.operationMode == OperationMode.NON_ROOT) {
            if (config.operationModeSelected) {
                if (rootBridge.isAnyTikTokSuspended()) {
                    rootBridge.setTikTokSuspended(false)
                }
                rootBridge.setTikTokUidFirewall(false)
                if (rootBridge.isMagiskModuleInstalled()) {
                    rootBridge.syncMagiskHostsState(hostsEnabled = false, blockActive = false)
                }
            }
            return
        }

        val tikTokBlockedNow = policyEvaluator.isTargetBlocked(BlockTarget.TIKTOK, config, now)
        rootBridge.setTikTokSuspended(config.rootSuspendTikTok && tikTokBlockedNow)
        rootBridge.setTikTokUidFirewall(config.rootUidFirewallTikTok && tikTokBlockedNow)

        if (rootBridge.isMagiskModuleInstalled()) {
            rootBridge.syncMagiskHostsState(
                hostsEnabled = config.masterEnabled,
                blockActive = tikTokBlockedNow,
            )
        }
    }
}
