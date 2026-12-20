package com.monofocus.ui

import android.net.Uri
import android.content.ComponentName
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.TimedSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZonedDateTime
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.EngineStatus
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.RootManagerType
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import com.monofocus.core.policy.ScheduleEvaluator
import com.monofocus.di.AppContainer
import com.monofocus.service.MonoFocusAccessibilityService
import com.monofocus.service.accessibility.AccessibilityServiceStatus
import com.monofocus.service.vpn.PrivateDnsDetector
import com.monofocus.service.vpn.PrivateDnsStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

private data class SystemProbeState(
    val accessibilityEnabled: Boolean = false,
    val privateDnsStatus: PrivateDnsStatus = PrivateDnsStatus(
        mode = PrivateDnsDetector.MODE_OFF,
        isPrivateDnsActive = false,
        specifier = null,
    ),
    val exactAlarmAllowed: Boolean = true,
    val rootAvailable: Boolean = false,
    val rootManagerType: RootManagerType = RootManagerType.NONE,
    val lsposedActive: Boolean = false,
    val magiskModuleInstalled: Boolean = false,
    val tikTokSuspended: Boolean = false,
    val diagnosticDump: String? = null,
    val isRefreshing: Boolean = false,
)

class MonoFocusViewModel(
    private val appContext: Context,
    private val container: AppContainer,
) : ViewModel() {

    private val probeState = MutableStateFlow(SystemProbeState())
    private var refreshJob: Job? = null
    private val _snackbarMessages = Channel<String>(Channel.BUFFERED)
    val snackbarMessages: Flow<String> = _snackbarMessages.receiveAsFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val currentMinuteFlow = container.focusConfigRepository.configFlow
        .map { it.session?.endsAtMillis }.distinctUntilChanged().flatMapLatest { end ->
            flow {
                while (true) {
                    val now = ZonedDateTime.now()
                    val millis = now.toInstant().toEpochMilli()
                    emit(now)
                    val toMinute = 60_000L - (millis % 60_000L)
                    delay(if (end != null && end > millis) minOf(toMinute, end - millis) else toMinute)
                }
            }
        }

    private val baseStateFlow = combine(
        container.focusConfigRepository.configFlow,
        container.statsRepository.observeSummary(),
        container.statsRepository.observeRecentEvents(30),
        container.vpnController.isRunning,
        probeState,
    ) { config, stats, recentEvents, vpnRunning, probe ->
        MonoFocusUiState(
            isLoaded = true,
            config = config,
            stats = stats,
            recentEvents = recentEvents,
            engineStatus = EngineStatus(
                accessibilityEnabled = probe.accessibilityEnabled,
                vpnActive = vpnRunning,
                privateDnsEnabled = probe.privateDnsStatus.isPrivateDnsActive,
                exactAlarmAllowed = probe.exactAlarmAllowed,
                rootAvailable = probe.rootAvailable,
                rootManagerType = probe.rootManagerType,
                lsposedActive = probe.lsposedActive,
                magiskModuleInstalled = probe.magiskModuleInstalled,
                tikTokSuspended = probe.tikTokSuspended,
            ),
            privateDnsStatus = probe.privateDnsStatus,
            diagnosticDump = probe.diagnosticDump.takeIf { config.masterEnabled },
            isRefreshingStatus = probe.isRefreshing,
        )
    }

    val uiState: StateFlow<MonoFocusUiState> = combine(
        baseStateFlow,
        currentMinuteFlow,
        container.scheduleTransitionCoordinator.rootFailures,
    ) { state, _, failures ->
        val base = state.copy(rootFailures = failures)
        val clock = ZonedDateTime.now()
        val now = clock.toLocalDateTime()
        val nowMillis = clock.toInstant().toEpochMilli()
        val config = base.config
        val stats = base.stats
        val weekday = Weekday.fromJavaDayOfWeek(now.dayOfWeek)
        val minuteOfDay = now.hour * 60 + now.minute

        val targetStatuses = BlockTarget.entries.associateWith { target ->
            val targetTransition = container.blockPolicyEvaluator.nextChange(target, config, clock)
                ?.let { UiFormatters.formatNextTransition(LocalDateTime.ofInstant(it, clock.zone), now) }
            TargetLiveStatus(
                isBlockedNow = container.blockPolicyEvaluator.isTargetBlocked(target, config, now, nowMillis),
                hasEngine = base.hasEngineFor(target),
                hasUnconfiguredSchedule = container.blockPolicyEvaluator.hasUnconfiguredScheduleWarning(target, config),
                nextTransitionLabel = targetTransition,
            )
        }

        val session = config.session?.takeIf { config.masterEnabled && it.isActive(nowMillis) }
        val runningRules = config.schedules.filter { rule ->
            config.masterEnabled && ScheduleEvaluator.isRuleActiveAt(rule, weekday, minuteOfDay) &&
                rule.targets.any { config.targetModes[it] == BlockMode.SCHEDULED && it !in session?.targets.orEmpty() }
        }
        val nextTransitionLabel = container.blockPolicyEvaluator.nextAlarm(config, clock)
            ?.let { UiFormatters.formatNextTransition(LocalDateTime.ofInstant(it, clock.zone), now) }
        val dailyAverage7d = stats.last7DaysCount / 7.0
        val activeDays7d = stats.dailyCounts.count { it.count > 0 }
        val topTarget7d = stats.countsByTarget
            .maxByOrNull { it.value }
            ?.takeIf { it.value > 0 }
            ?.key

        base.copy(
            targetStatuses = targetStatuses,
            activeSession = session,
            runningRuleIds = runningRules.map { it.id }.toSet(),
            nextTransitionLabel = nextTransitionLabel,
            dailyAverage7d = dailyAverage7d,
            activeDays7d = activeDays7d,
            topTarget7d = topTarget7d,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MonoFocusUiState(),
    )

    init {
        viewModelScope.launch { container.vpnController.errors.collect(::emitMessage) }
        // Restore after an app upgrade or a missed alarm. Never start a VPN without consent.
        save { container.scheduleTransitionCoordinator.resyncAll() }
    }

    fun retrySync() {
        save {
            container.scheduleTransitionCoordinator.resyncAll()
            refreshSystemStatus()
        }
    }

    fun refreshSystemStatus() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            probeState.value = probeState.value.copy(isRefreshing = true)
            val result = withContext(Dispatchers.IO) {
                val a11yEnabled = AccessibilityServiceStatus.isEnabled(appContext)
                val privateDns = container.privateDnsDetector.inspect()
                val exactAlarm = container.scheduleAlarmScheduler.canScheduleExactAlarms()
                val lsposed = container.xposedConfigMirror.isLsposedModuleActive()
                val dump = container.diagnosticSnapshotStore.getLatest()
                val root = container.rootShellHelper.isRootAvailable()
                val rootManager = if (root) {
                    container.rootShellHelper.detectRootManager()
                } else {
                    RootManagerType.NONE
                }
                val magisk = if (root) container.rootShellHelper.isMagiskModuleInstalled() else false
                val suspended = if (root) container.rootShellHelper.isAnyTikTokSuspended() else false
                SystemProbeState(
                    accessibilityEnabled = a11yEnabled,
                    privateDnsStatus = privateDns,
                    exactAlarmAllowed = exactAlarm,
                    rootAvailable = root,
                    rootManagerType = rootManager,
                    lsposedActive = lsposed,
                    magiskModuleInstalled = magisk,
                    tikTokSuspended = suspended,
                    diagnosticDump = dump,
                    isRefreshing = false,
                )
            }
            if (isActive) {
                probeState.value = result
            }
        }
    }

    class Confirmation(val title: String, val apply: () -> Unit)
    private val pending = MutableStateFlow<Confirmation?>(null)
    val confirmation = pending.asStateFlow()

    fun dismissConfirmation() { pending.value = null }

    fun confirmChange() {
        val change = pending.value ?: return
        dismissConfirmation()
        change.apply()
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emitMessage("Không thể đồng bộ thay đổi. Hãy kiểm tra lại trong Cài đặt.")
            }
        }
    }

    private fun change(
        title: String,
        preview: (FocusConfig) -> FocusConfig,
        action: suspend () -> Unit,
    ) {
        val current = uiState.value.config
        if (container.blockPolicyEvaluator.weakensProtection(current, preview(current), ZonedDateTime.now())) {
            pending.value = Confirmation(title) { save(action) }
        } else {
            save(action)
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        change("Tắt bảo vệ MonoFocus?", { it.copy(masterEnabled = enabled) }) {
            container.focusConfigRepository.setMasterEnabled(enabled)
            emitMessage(if (enabled) "Đã bật bảo vệ MonoFocus" else "Đã tắt MonoFocus")
        }
    }

    fun startSession(block: Boolean, minutes: Int, targets: Set<BlockTarget>) {
        if (targets.isEmpty() || minutes !in 1..240 || !uiState.value.config.masterEnabled) return
        fun session(): TimedSession {
            val now = System.currentTimeMillis()
            return TimedSession(targets, block, now, now + minutes * 60_000L)
        }
        change("Tạm nghỉ $minutes phút?", { it.copy(session = session()) }) {
            container.focusConfigRepository.setSession(session())
        }
    }

    fun finishSession() {
        change("Kết thúc phiên sớm?", { it.copy(session = null) }) {
            container.focusConfigRepository.setSession(null)
        }
    }

    fun setTargetMode(target: BlockTarget, mode: BlockMode) {
        change("Đổi chế độ ${UiFormatters.targetLabel(target)}?", {
            it.copy(targetModes = it.targetModes + (target to mode))
        }) {
            container.focusConfigRepository.setTargetMode(target, mode)
        }
    }

    fun upsertScheduleRule(rule: ScheduleRule, apply: Boolean) {
        change("Áp dụng lịch mới và giảm bảo vệ?", { config ->
            config.copy(
                schedules = config.schedules.filterNot { it.id == rule.id } + rule,
                targetModes = if (apply && rule.enabled) {
                    config.targetModes + rule.targets.associateWith { BlockMode.SCHEDULED }
                } else config.targetModes,
            )
        }) {
            container.focusConfigRepository.upsertScheduleRule(rule, apply)
            emitMessage("Đã lưu lịch \"${rule.name}\"")
        }
    }

    fun setScheduleRuleEnabled(id: Long, enabled: Boolean) {
        change("Tắt lịch đang áp dụng?", { config ->
            config.copy(schedules = config.schedules.map { if (it.id == id) it.copy(enabled = enabled) else it })
        }) {
            container.focusConfigRepository.setScheduleRuleEnabled(id, enabled)
        }
    }

    fun deleteScheduleRule(id: Long) {
        change("Xóa lịch đang áp dụng?", { config ->
            config.copy(schedules = config.schedules.filterNot { it.id == id })
        }) {
            container.focusConfigRepository.deleteScheduleRule(id)
            emitMessage("Đã xóa quy tắc lịch trình")
        }
    }

    fun setBlockFbWatchUrls(enabled: Boolean) {
        change("Tắt chặn fb.watch?", { it.copy(blockFbWatchUrls = enabled) }) {
            container.focusConfigRepository.setBlockFbWatchUrls(enabled)
        }
    }

    fun setStatsCooldown(seconds: Int) {
        save { container.focusConfigRepository.setStatsCooldownSeconds(seconds) }
    }

    fun setBlockToastEnabled(enabled: Boolean) {
        save {
            container.focusConfigRepository.setBlockToastEnabled(enabled)
        }
    }

    fun setStrictMode(enabled: Boolean, cooldownSeconds: Int? = null) {
        change(if (enabled) "Giảm thời gian chờ?" else "Tắt chế độ nghiêm ngặt?", {
            it.copy(strictModeEnabled = enabled, strictCooldownSeconds = cooldownSeconds ?: it.strictCooldownSeconds)
        }) {
            container.focusConfigRepository.setStrictMode(enabled, cooldownSeconds)
        }
    }

    fun setOperationMode(mode: OperationMode) {
        if (mode == OperationMode.ROOT && !uiState.value.engineStatus.rootAvailable) {
            emitMessage("Chưa phát hiện quyền Root (Magisk / KernelSU / APatch)")
            return
        }
        change("Đổi chế độ bảo vệ?", { it.copy(operationMode = mode) }) {
            container.focusConfigRepository.setOperationMode(mode)
            refreshSystemStatus()
            val msg = when (mode) {
                OperationMode.ROOT ->
                    "Đã chuyển sang chế độ Root (${UiFormatters.rootManagerLabel(uiState.value.engineStatus.rootManagerType)})"
                OperationMode.NON_ROOT ->
                    "Đã chuyển sang chế độ Non-Root (đã tạm nghỉ các lớp Root)"
            }
            emitMessage(msg)
        }
    }

    fun setRootSuspendTikTok(enabled: Boolean) {
        change("Tắt đóng băng TikTok?", { it.copy(rootSuspendTikTok = enabled) }) {
            container.focusConfigRepository.setRootSuspendTikTok(enabled)
            refreshSystemStatus()
            emitMessage(
                if (enabled) "Đã bật tùy chọn pm suspend TikTok" else "Đã tắt pm suspend TikTok",
            )
        }
    }

    fun setRootUidFirewallTikTok(enabled: Boolean) {
        change("Tắt tường lửa TikTok?", { it.copy(rootUidFirewallTikTok = enabled) }) {
            container.focusConfigRepository.setRootUidFirewallTikTok(enabled)
            refreshSystemStatus()
            emitMessage(
                if (enabled) "Đã bật UID Firewall TikTok" else "Đã tắt UID Firewall TikTok",
            )
        }
    }

    fun emergencyUnsuspendTikTok() {
        save {
            val res = container.rootShellHelper.emergencyUnsuspendAllTikTok()
            container.focusConfigRepository.setRootSuspendTikTok(false)
            refreshSystemStatus()
            emitMessage(
                if (res.success) "Đã mở khóa (unsuspend) toàn bộ TikTok/Douyin"
                else "Không thể unsuspend: ${res.output.ifBlank { "thiếu quyền Root" }}",
            )
        }
    }

    fun grantAccessibilityViaRoot() {
        save {
            val component = ComponentName(
                appContext,
                MonoFocusAccessibilityService::class.java,
            ).flattenToString()
            val res = container.rootShellHelper.grantAccessibilityOneTap(component)
            refreshSystemStatus()
            emitMessage(
                if (res.success) "Đã cấp quyền Accessibility qua Root"
                else "Lỗi cấp quyền qua Root: ${res.output}",
            )
        }
    }

    fun exportStats(uri: Uri) {
        viewModelScope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    requireNotNull(appContext.contentResolver.openOutputStream(uri, "wt"))
                        .bufferedWriter(Charsets.UTF_8).use { container.statsRepository.exportCsv(it) }
                }
                emitMessage("Đã xuất $count lượt chặn vào tệp CSV")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emitMessage("Không thể ghi tệp CSV. Hãy kiểm tra nơi lưu và dung lượng còn trống.")
            }
        }
    }

    fun clearStats() {
        save {
            container.statsRepository.clearAll()
            emitMessage("Đã xóa toàn bộ thống kê")
        }
    }

    fun prepareVpnIntent(): Intent? = container.vpnController.prepareConsentIntent(appContext)

    fun startVpn() {
        if (container.vpnController.start(appContext)) emitMessage("Đang khởi động bộ lọc DNS")
    }

    fun stopVpn() {
        val config = uiState.value.config
        val disable = {
            if (container.vpnController.stop(appContext)) emitMessage("Đang dừng bộ lọc DNS")
        }
        if (config.strictModeEnabled &&
            BlockTarget.TIKTOK in container.blockPolicyEvaluator.activeTargets(config, ZonedDateTime.now())
        ) {
            pending.value = Confirmation("Dừng bộ lọc DNS?", disable)
        } else disable()
    }

    fun createExactAlarmSettingsIntent(): Intent? =
        container.scheduleAlarmScheduler.createExactAlarmSettingsIntent()

    fun showMessage(message: String) {
        emitMessage(message)
    }

    private fun emitMessage(message: String) {
        _snackbarMessages.trySend(message)
    }

    class Factory(
        private val appContext: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MonoFocusViewModel::class.java))
            return MonoFocusViewModel(appContext.applicationContext, container) as T
        }
    }
}
