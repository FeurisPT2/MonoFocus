package com.monofocus.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.EngineStatus
import com.monofocus.core.model.ScheduleRule
import com.monofocus.di.AppContainer
import com.monofocus.service.MonoFocusAccessibilityService
import com.monofocus.service.accessibility.AccessibilityServiceStatus
import com.monofocus.service.vpn.PrivateDnsDetector
import com.monofocus.service.vpn.PrivateDnsStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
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
    private val _snackbarMessages = Channel<String>(Channel.BUFFERED)
    val snackbarMessages: Flow<String> = _snackbarMessages.receiveAsFlow()

    val uiState: StateFlow<MonoFocusUiState> = combine(
        container.focusConfigRepository.configFlow,
        container.statsRepository.observeSummary(),
        container.statsRepository.observeRecentEvents(30),
        container.vpnController.isRunning,
        probeState,
    ) { config, stats, recentEvents, vpnRunning, probe ->
        MonoFocusUiState(
            config = config,
            stats = stats,
            recentEvents = recentEvents,
            engineStatus = EngineStatus(
                accessibilityEnabled = probe.accessibilityEnabled,
                vpnActive = vpnRunning,
                privateDnsEnabled = probe.privateDnsStatus.isPrivateDnsActive,
                exactAlarmAllowed = probe.exactAlarmAllowed,
                rootAvailable = probe.rootAvailable,
                lsposedActive = probe.lsposedActive,
                magiskModuleInstalled = probe.magiskModuleInstalled,
                tikTokSuspended = probe.tikTokSuspended,
            ),
            privateDnsStatus = probe.privateDnsStatus,
            diagnosticDump = probe.diagnosticDump,
            isRefreshingStatus = probe.isRefreshing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MonoFocusUiState(),
    )

    init {
        refreshSystemStatus()
    }

    fun refreshSystemStatus() {
        viewModelScope.launch {
            probeState.value = probeState.value.copy(isRefreshing = true)
            val result = withContext(Dispatchers.IO) {
                val a11yEnabled = AccessibilityServiceStatus.isEnabled(appContext)
                val privateDns = container.privateDnsDetector.inspect()
                val exactAlarm = container.scheduleAlarmScheduler.canScheduleExactAlarms()
                val lsposed = container.xposedConfigMirror.isLsposedModuleActive()
                val dump = container.diagnosticSnapshotStore.getLatest()
                val root = container.rootShellHelper.isRootAvailable()
                val magisk = if (root) container.rootShellHelper.isMagiskModuleInstalled() else false
                val suspended = if (root) container.rootShellHelper.isAnyTikTokSuspended() else false
                SystemProbeState(
                    accessibilityEnabled = a11yEnabled,
                    privateDnsStatus = privateDns,
                    exactAlarmAllowed = exactAlarm,
                    rootAvailable = root,
                    lsposedActive = lsposed,
                    magiskModuleInstalled = magisk,
                    tikTokSuspended = suspended,
                    diagnosticDump = dump,
                    isRefreshing = false,
                )
            }
            probeState.value = result
        }
    }

    fun requiresFrictionToDisable(target: BlockTarget? = null): Boolean {
        val config = uiState.value.config
        if (!config.strictModeEnabled || !config.masterEnabled) return false
        val now = LocalDateTime.now()
        return if (target == null) {
            BlockTarget.entries.any { container.blockPolicyEvaluator.isTargetBlocked(it, config, now) }
        } else {
            container.blockPolicyEvaluator.isTargetBlocked(target, config, now)
        }
    }

    fun hasScheduleWarning(target: BlockTarget): Boolean =
        container.blockPolicyEvaluator.hasUnconfiguredScheduleWarning(target, uiState.value.config)

    fun setMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.focusConfigRepository.setMasterEnabled(enabled)
            emitMessage(if (enabled) "Đã bật bảo vệ MonoFocus" else "Đã tạm tắt MonoFocus")
        }
    }

    fun setTargetMode(target: BlockTarget, mode: BlockMode) {
        viewModelScope.launch {
            container.focusConfigRepository.setTargetMode(target, mode)
            emitMessage("${UiFormatters.targetLabel(target)}: ${UiFormatters.modeLabel(mode)}")
        }
    }

    fun upsertScheduleRule(rule: ScheduleRule) {
        viewModelScope.launch {
            container.focusConfigRepository.upsertScheduleRule(rule)
            emitMessage("Đã lưu lịch \"${rule.name}\"")
        }
    }

    fun setScheduleRuleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            container.focusConfigRepository.setScheduleRuleEnabled(id, enabled)
        }
    }

    fun deleteScheduleRule(id: Long) {
        viewModelScope.launch {
            container.focusConfigRepository.deleteScheduleRule(id)
            emitMessage("Đã xóa quy tắc lịch trình")
        }
    }

    fun setBlockFbWatchUrls(enabled: Boolean) {
        viewModelScope.launch {
            container.focusConfigRepository.setBlockFbWatchUrls(enabled)
        }
    }

    fun setBlockToastEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.focusConfigRepository.setBlockToastEnabled(enabled)
        }
    }

    fun setStrictMode(enabled: Boolean, cooldownSeconds: Int? = null) {
        viewModelScope.launch {
            container.focusConfigRepository.setStrictMode(enabled, cooldownSeconds)
        }
    }

    fun setRootSuspendTikTok(enabled: Boolean) {
        viewModelScope.launch {
            container.focusConfigRepository.setRootSuspendTikTok(enabled)
            refreshSystemStatus()
            emitMessage(
                if (enabled) "Đã bật tùy chọn pm suspend TikTok" else "Đã tắt pm suspend TikTok",
            )
        }
    }

    fun setRootUidFirewallTikTok(enabled: Boolean) {
        viewModelScope.launch {
            container.focusConfigRepository.setRootUidFirewallTikTok(enabled)
            refreshSystemStatus()
            emitMessage(
                if (enabled) "Đã bật UID Firewall TikTok" else "Đã tắt UID Firewall TikTok",
            )
        }
    }

    fun emergencyUnsuspendTikTok() {
        viewModelScope.launch {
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
        viewModelScope.launch {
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

    fun clearStats() {
        viewModelScope.launch {
            container.statsRepository.clearAll()
            emitMessage("Đã xóa toàn bộ thống kê")
        }
    }

    fun prepareVpnIntent(): Intent? = container.vpnController.prepareConsentIntent(appContext)

    fun startVpn() {
        container.vpnController.start(appContext)
        emitMessage("Đang khởi động Local DNS VPN")
    }

    fun stopVpn() {
        container.vpnController.stop(appContext)
        emitMessage("Đã dừng Local DNS VPN")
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
