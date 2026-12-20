package com.monofocus.core.data

import com.monofocus.core.data.db.ScheduleRuleDao
import com.monofocus.core.data.db.ScheduleRuleEntity
import com.monofocus.core.data.prefs.FocusSettings
import com.monofocus.core.data.prefs.FocusSettingsStore
import com.monofocus.core.data.repository.FocusConfigRepository
import com.monofocus.core.data.xposed.ConfigMirror
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import com.monofocus.core.model.TimedSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusConfigRepositoryTest {
    @Test fun timedOverridesAreMirroredAndScheduleModesAreOptIn() = runTest {
        val mirror = FakeConfigMirror()
        val repo = FocusConfigRepository(FakeSettingsStore(), FakeScheduleRuleDao(), mirror)
        val target = BlockTarget.YOUTUBE_SHORTS
        val rule = ScheduleRule(0, "Học", 480, 540, Weekday.ALL, setOf(target))
        val id = repo.upsertScheduleRule(rule)
        assertEquals(BlockMode.ALWAYS, repo.getCurrentConfig().targetModes[target])
        repo.upsertScheduleRule(rule.copy(id = id), applyToTargets = true)
        val session = TimedSession(setOf(target), false, 100, 200)
        repo.setSession(session)
        val latest = mirror.syncedConfigs.last()
        assertEquals(session, latest.session)
        assertEquals(BlockMode.SCHEDULED, latest.targetModes[target])
        assertEquals(BlockMode.ALWAYS, latest.targetModes[BlockTarget.TIKTOK])
        assertEquals(null, repo.setMasterEnabled(false).session)
    }

    @Test
    fun combinesSettingsAndSchedulesAndSyncsOnEveryMutation() = runTest {
        val settingsStore = FakeSettingsStore()
        val ruleDao = FakeScheduleRuleDao()
        val mirror = FakeConfigMirror()
        val notifiedConfigs = mutableListOf<FocusConfig>()

        val repo = FocusConfigRepository(
            settingsStore = settingsStore,
            scheduleRuleDao = ruleDao,
            configMirror = mirror,
            onConfigChanged = { notifiedConfigs.add(it) },
        )

        repo.setTargetMode(BlockTarget.YOUTUBE_SHORTS, BlockMode.SCHEDULED)
        val ruleId = repo.upsertScheduleRule(
            ScheduleRule(
                name = "Focus Morning",
                startMinuteOfDay = 8 * 60,
                endMinuteOfDay = 12 * 60,
                days = setOf(Weekday.MONDAY, Weekday.TUESDAY),
                targets = setOf(BlockTarget.YOUTUBE_SHORTS),
                enabled = true,
            ),
        )
        repo.setMasterEnabled(false)

        val latest = repo.configFlow.first()
        assertFalse(latest.masterEnabled)
        assertEquals(BlockMode.SCHEDULED, latest.targetModes[BlockTarget.YOUTUBE_SHORTS])
        assertEquals(1, latest.schedules.size)
        assertEquals(ruleId, latest.schedules.first().id)

        assertEquals(3, mirror.syncedConfigs.size)
        assertEquals(latest, mirror.syncedConfigs.last())
        assertEquals(3, notifiedConfigs.size)

        // syncNow(notifyListener = false) mirrors without firing listener
        repo.syncNow(notifyListener = false)
        assertEquals(4, mirror.syncedConfigs.size)
        assertEquals(3, notifiedConfigs.size)

        repo.setScheduleRuleEnabled(ruleId, false)
        assertFalse(repo.getCurrentConfig().schedules.first().enabled)

        repo.deleteScheduleRule(ruleId)
        assertTrue(repo.getCurrentConfig().schedules.isEmpty())

        repo.setOperationMode(OperationMode.ROOT)
        val afterMode = repo.getCurrentConfig()
        assertEquals(OperationMode.ROOT, afterMode.operationMode)
        assertTrue(afterMode.operationModeSelected)
        assertEquals(OperationMode.ROOT, mirror.syncedConfigs.last().operationMode)
        assertTrue(mirror.syncedConfigs.last().operationModeSelected)
    }

    private class FakeSettingsStore : FocusSettingsStore {
        private val state = MutableStateFlow(FocusSettings())
        override val settingsFlow: Flow<FocusSettings> = state

        override suspend fun setMasterEnabled(enabled: Boolean) {
            state.value = state.value.copy(masterEnabled = enabled, session = state.value.session.takeIf { enabled })
        }

        override suspend fun setSession(session: TimedSession?) {
            state.value = state.value.copy(session = session)
        }

        override suspend fun applySchedule(targets: Set<BlockTarget>) {
            targets.forEach { setTargetMode(it, BlockMode.SCHEDULED) }
        }

        override suspend fun setTargetMode(target: BlockTarget, mode: BlockMode) {
            state.value = state.value.copy(targetModes = state.value.targetModes + (target to mode))
        }

        override suspend fun setBlockFbWatchUrls(enabled: Boolean) {
            state.value = state.value.copy(blockFbWatchUrls = enabled)
        }

        override suspend fun setBlockToastEnabled(enabled: Boolean) {
            state.value = state.value.copy(blockToastEnabled = enabled)
        }

        override suspend fun setStrictMode(enabled: Boolean, cooldownSeconds: Int?) {
            state.value = state.value.copy(
                strictModeEnabled = enabled,
                strictCooldownSeconds = cooldownSeconds ?: state.value.strictCooldownSeconds,
            )
        }

        override suspend fun setRootSuspendTikTok(enabled: Boolean) {
            state.value = state.value.copy(rootSuspendTikTok = enabled)
        }

        override suspend fun setRootUidFirewallTikTok(enabled: Boolean) {
            state.value = state.value.copy(rootUidFirewallTikTok = enabled)
        }

        override suspend fun setStatsCooldownSeconds(seconds: Int) {
            state.value = state.value.copy(statsCooldownSeconds = seconds)
        }

        override suspend fun setOperationMode(mode: OperationMode) {
            state.value = state.value.copy(
                operationMode = mode,
                operationModeSelected = true,
            )
        }
    }

    private class FakeScheduleRuleDao : ScheduleRuleDao {
        private var nextId = 1L
        private val state = MutableStateFlow<List<ScheduleRuleEntity>>(emptyList())

        override fun observeAll(): Flow<List<ScheduleRuleEntity>> = state

        override suspend fun getAll(): List<ScheduleRuleEntity> = state.value

        override suspend fun getById(id: Long): ScheduleRuleEntity? =
            state.value.firstOrNull { it.id == id }

        override suspend fun upsert(rule: ScheduleRuleEntity): Long {
            val assignedId = if (rule.id == 0L) nextId++ else rule.id
            val updated = rule.copy(id = assignedId)
            state.value = state.value.filterNot { it.id == assignedId } + updated
            return assignedId
        }

        override suspend fun setEnabled(id: Long, enabled: Boolean) {
            state.value = state.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
        }

        override suspend fun deleteById(id: Long) {
            state.value = state.value.filterNot { it.id == id }
        }
    }

    private class FakeConfigMirror : ConfigMirror {
        val syncedConfigs = mutableListOf<FocusConfig>()

        override suspend fun sync(config: FocusConfig, nowMillis: Long): Boolean {
            syncedConfigs.add(config)
            return true
        }

        override fun isLsposedModuleActive(): Boolean = false

        override fun readLastSyncedConfig(): FocusConfig? = syncedConfigs.lastOrNull()
    }
}
