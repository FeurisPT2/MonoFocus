package com.monofocus.core.data.repository

import com.monofocus.core.data.db.ScheduleRuleDao
import com.monofocus.core.data.db.toDomain
import com.monofocus.core.data.db.toEntity
import com.monofocus.core.data.prefs.FocusSettingsStore
import com.monofocus.core.data.xposed.ConfigMirror
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.TimedSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class FocusConfigRepository(
    private val settingsStore: FocusSettingsStore,
    private val scheduleRuleDao: ScheduleRuleDao,
    private val configMirror: ConfigMirror,
    private val onConfigChanged: suspend (FocusConfig) -> Unit = {},
) {
    private val syncMutex = Mutex()
    val configFlow: Flow<FocusConfig> = combine(
        settingsStore.settingsFlow,
        scheduleRuleDao.observeAll(),
    ) { settings, ruleEntities ->
        FocusConfig(
            masterEnabled = settings.masterEnabled,
            targetModes = settings.targetModes,
            blockFbWatchUrls = settings.blockFbWatchUrls,
            blockToastEnabled = settings.blockToastEnabled,
            strictModeEnabled = settings.strictModeEnabled,
            strictCooldownSeconds = settings.strictCooldownSeconds,
            rootSuspendTikTok = settings.rootSuspendTikTok,
            rootUidFirewallTikTok = settings.rootUidFirewallTikTok,
            schedules = ruleEntities.map { it.toDomain() },
            operationMode = settings.operationMode,
            operationModeSelected = settings.operationModeSelected,
            statsCooldownSeconds = settings.statsCooldownSeconds,
            session = settings.session,
        )
    }

    suspend fun getCurrentConfig(): FocusConfig = configFlow.first()

    // Alarms, quick settings and UI actions can race. Read fresh data inside the lock
    // so that an older mirror or a slower root command cannot win the last write.
    suspend fun syncNow(notifyListener: Boolean = true): FocusConfig = syncMutex.withLock {
        val current = getCurrentConfig()
        configMirror.sync(current)
        if (notifyListener) {
            onConfigChanged(current)
        }
        current
    }

    suspend fun setSession(session: TimedSession?): FocusConfig {
        require(session == null || (session.targets.isNotEmpty() && session.endsAtMillis > session.startedAtMillis))
        settingsStore.setSession(session)
        return syncNow()
    }

    suspend fun setMasterEnabled(enabled: Boolean): FocusConfig {
        settingsStore.setMasterEnabled(enabled)
        return syncNow()
    }

    suspend fun setTargetMode(target: BlockTarget, mode: BlockMode): FocusConfig {
        settingsStore.setTargetMode(target, mode)
        return syncNow()
    }

    suspend fun upsertScheduleRule(rule: ScheduleRule, applyToTargets: Boolean = false): Long {
        require(rule.isValid())
        val id = scheduleRuleDao.upsert(rule.toEntity())
        if (applyToTargets && rule.enabled) settingsStore.applySchedule(rule.targets)
        syncNow()
        return id
    }

    suspend fun setScheduleRuleEnabled(id: Long, enabled: Boolean): FocusConfig {
        scheduleRuleDao.setEnabled(id, enabled)
        return syncNow()
    }

    suspend fun deleteScheduleRule(id: Long): FocusConfig {
        scheduleRuleDao.deleteById(id)
        return syncNow()
    }

    suspend fun setBlockFbWatchUrls(enabled: Boolean): FocusConfig {
        settingsStore.setBlockFbWatchUrls(enabled)
        return syncNow()
    }

    suspend fun setBlockToastEnabled(enabled: Boolean): FocusConfig {
        settingsStore.setBlockToastEnabled(enabled)
        return syncNow()
    }

    suspend fun setStrictMode(enabled: Boolean, cooldownSeconds: Int? = null): FocusConfig {
        settingsStore.setStrictMode(enabled, cooldownSeconds)
        return syncNow()
    }

    suspend fun setRootSuspendTikTok(enabled: Boolean): FocusConfig {
        settingsStore.setRootSuspendTikTok(enabled)
        return syncNow()
    }

    suspend fun setRootUidFirewallTikTok(enabled: Boolean): FocusConfig {
        settingsStore.setRootUidFirewallTikTok(enabled)
        return syncNow()
    }

    suspend fun setStatsCooldownSeconds(seconds: Int): FocusConfig {
        settingsStore.setStatsCooldownSeconds(seconds)
        return syncNow()
    }

    suspend fun setOperationMode(mode: OperationMode): FocusConfig {
        settingsStore.setOperationMode(mode)
        return syncNow()
    }
}
