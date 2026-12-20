package com.monofocus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.EngineStatus
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.TargetLiveStatus
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.components.DailyOverview
import com.monofocus.ui.components.PlatformMonogram
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.components.StatusPill
import com.monofocus.ui.theme.MonoFocusRadii
import com.monofocus.ui.theme.MonoFocusThemeDefaults

@Composable
fun FocusScreen(
    uiState: MonoFocusUiState,
    onToggleMaster: (Boolean) -> Unit,
    onOpenStats: () -> Unit,
    onSelectTargetMode: (BlockTarget, BlockMode) -> Unit,
    onStartSession: (Boolean, Int, Set<BlockTarget>) -> Unit,
    onFinishSession: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenEngineSetup: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val protectionSummary = if (uiState.rootFailures.isNotEmpty()) {
        ProtectionSummary("Cần kiểm tra Root", uiState.rootFailures.joinToString(" · "), false)
    } else resolveProtectionSummary(uiState.config, uiState.engineStatus)

    val blockedNowCount = BlockTarget.entries.count { target ->
        uiState.targetStatuses[target]?.let { it.isBlockedNow && it.hasEngine } == true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
            end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "daily_stats") {
            DailyOverview(uiState, openStats = onOpenStats)
        }

        item(key = "hero_status", contentType = "hero") {
            ProtectionRow(
                masterEnabled = uiState.config.masterEnabled,
                summary = protectionSummary,
                onToggleMaster = { enabled ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMaster(enabled)
                },
                onOpenEngineSetup = onOpenEngineSetup,
            )
        }

        if (uiState.config.masterEnabled) {
            item(key = "session") {
                SessionCard(
                    session = uiState.activeSession,
                    ready = uiState.targetStatuses.filterValues { it.hasEngine }.keys,
                    onStart = onStartSession,
                    onFinish = onFinishSession,
                    onOpenEngine = onOpenEngineSetup,
                )
            }
        }

        if (uiState.config.strictModeEnabled) {
            item(key = "strict_badge", contentType = "badge") {
                Surface(
                    shape = RoundedCornerShape(MonoFocusRadii.Inner),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = statusColors.emerald,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Chế độ nghiêm ngặt · Chờ ${uiState.config.strictCooldownSeconds}s khi tắt",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item(key = "targets_header", contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Nền tảng",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "$blockedNowCount/${BlockTarget.entries.size} đang chặn",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (blockedNowCount > 0) {
                        statusColors.emerald
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        items(
            items = BlockTarget.entries,
            key = { it.name },
            contentType = { "target_card" },
        ) { target ->
            val mode = uiState.config.targetModes[target] ?: BlockMode.DISABLED
            val liveStatus = uiState.targetStatuses[target] ?: TargetLiveStatus()
            TargetControlCard(
                target = target,
                mode = mode,
                masterEnabled = uiState.config.masterEnabled,
                liveStatus = liveStatus,
                sessionBlock = uiState.activeSession?.takeIf { target in it.targets }?.block,
                onOpenSchedule = onOpenSchedule,
                onOpenEngine = onOpenEngineSetup,
                onModeSelected = { selected ->
                    if (selected != mode) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTargetMode(target, selected)
                    }
                },
            )
        }
    }
}

@Composable
private fun ProtectionRow(
    masterEnabled: Boolean,
    summary: ProtectionSummary,
    onToggleMaster: (Boolean) -> Unit,
    onOpenEngineSetup: () -> Unit,
) {
    val colors = MonoFocusThemeDefaults.statusColors
    val accent = when {
        !masterEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        summary.isHealthy -> colors.emerald
        else -> colors.amber
    }
    SectionCard(contentPadding = PaddingValues(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Mở cài đặt bảo vệ",
                    onClick = onOpenEngineSetup).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(summary.title, color = accent, style = MaterialTheme.typography.titleMedium)
                Text(summary.subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (masterEnabled && !summary.isHealthy) {
                    Text("Mở cài đặt bảo vệ", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
            Switch(checked = masterEnabled, onCheckedChange = onToggleMaster,
                modifier = Modifier.semantics { contentDescription = "Bảo vệ MonoFocus" })
        }
    }
}

@Composable
private fun TargetControlCard(
    target: BlockTarget,
    mode: BlockMode,
    masterEnabled: Boolean,
    liveStatus: TargetLiveStatus,
    sessionBlock: Boolean?,
    onOpenSchedule: () -> Unit,
    onOpenEngine: () -> Unit,
    onModeSelected: (BlockMode) -> Unit,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val needsEngine = masterEnabled && liveStatus.isBlockedNow && !liveStatus.hasEngine
    val effectiveBlocked = masterEnabled && liveStatus.isBlockedNow && liveStatus.hasEngine

    val pillText: String
    val pillColor = when {
        needsEngine -> {
            pillText = "Thiếu quyền"
            statusColors.amber
        }
        sessionBlock != null -> {
            pillText = if (sessionBlock) "Tập trung" else "Đang nghỉ"
            if (sessionBlock) statusColors.emerald else statusColors.amber
        }
        !masterEnabled || mode == BlockMode.DISABLED -> {
            pillText = "Đã tắt"
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        effectiveBlocked -> {
            pillText = "Đang chặn"
            statusColors.emerald
        }
        liveStatus.hasUnconfiguredSchedule -> {
            pillText = "Thiếu lịch"
            statusColors.amber
        }
        else -> {
            pillText = "Chờ lịch"
            statusColors.amber
        }
    }
    val pillContainer = when {
        !masterEnabled || (sessionBlock == null && mode == BlockMode.DISABLED) -> MaterialTheme.colorScheme.surfaceContainerHigh
        effectiveBlocked -> statusColors.emeraldContainer
        else -> statusColors.amberContainer
    }

    SectionCard(contentPadding = PaddingValues(16.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlatformMonogram(
                    target = target,
                    isBlocked = effectiveBlocked,
                    size = 38.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = UiFormatters.targetLabel(target),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            text = pillText,
                            color = pillColor,
                            containerColor = pillContainer,
                            showDot = masterEnabled && (mode != BlockMode.DISABLED || sessionBlock != null),
                        )
                    }
                    Text(
                        text = UiFormatters.targetSubtitle(target),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val transition = liveStatus.nextTransitionLabel
                    if (masterEnabled && !transition.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = (if (liveStatus.isBlockedNow) "Cho phép · " else "Chặn · ") + transition,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (effectiveBlocked) statusColors.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                BlockMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        onClick = { onModeSelected(option) },
                        enabled = masterEnabled && sessionBlock == null,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = BlockMode.entries.size,
                        ),
                        label = {
                            Text(
                                text = UiFormatters.modeLabel(option),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            if (needsEngine) {
                TextButton(onClick = onOpenEngine) { Text("Thiết lập lớp chặn") }
            }
            AnimatedVisibility(
                visible = masterEnabled && liveStatus.hasUnconfiguredSchedule && sessionBlock == null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = statusColors.amber,
                        modifier = Modifier.size(16.dp),
                    )
                    Text("Chưa có lịch đang bật.", Modifier.weight(1f), color = statusColors.amber)
                    TextButton(onClick = onOpenSchedule) { Text("Mở Lịch") }
                }
            }
        }
    }
}

private data class ProtectionSummary(
    val title: String,
    val subtitle: String,
    val isHealthy: Boolean,
)

private fun resolveProtectionSummary(
    config: FocusConfig,
    status: EngineStatus,
): ProtectionSummary {
    if (!config.masterEnabled) {
        return ProtectionSummary(
            title = "Đang tạm tắt",
            subtitle = "Gạt công tắc để khôi phục bảo vệ tức thì.",
            isHealthy = false,
        )
    }

    val hasScheduledTarget = config.targetModes.values.any { it == BlockMode.SCHEDULED }
    val needsExactAlarm = hasScheduledTarget && !status.exactAlarmAllowed
    val tikTokEnabled = (config.targetModes[BlockTarget.TIKTOK] ?: BlockMode.DISABLED) != BlockMode.DISABLED
    val effectiveMode = if (status.rootAvailable) config.operationMode else OperationMode.NON_ROOT

    if (effectiveMode == OperationMode.ROOT) {
        val enabledTargets = config.targetModes.filterValues { it != BlockMode.DISABLED }.keys
        val missingNonTikTokLayer = !status.lsposedActive && !status.accessibilityEnabled &&
            enabledTargets.any { it != BlockTarget.TIKTOK }
        val hasRootLayer = status.lsposedActive || status.magiskModuleInstalled
        val issue = when {
            !hasRootLayer -> "Hãy bật module LSPosed hoặc flash Magisk/KSU ZIP (hỗ trợ Hot Install)."
            missingNonTikTokLayer -> "Magisk Hosts chỉ chặn TikTok — bật LSPosed hoặc Trợ năng cho Shorts & Reels."
            status.privateDnsEnabled && !status.magiskModuleInstalled ->
                "Private DNS đang bật có thể làm lọt DNS filter nếu chưa cài Magisk/KSU Hosts."
            needsExactAlarm -> "Chưa có quyền báo thức chính xác cho lịch chặn."
            else -> null
        }
        return ProtectionSummary(
            title = if (issue == null) {
                if (status.magiskModuleInstalled && status.lsposedActive) {
                    "Bảo vệ Root toàn hệ thống"
                } else {
                    "Chế độ Root đang hoạt động"
                }
            } else {
                "Chế độ Root cần lưu ý"
            },
            subtitle = issue ?: buildString {
                if (status.lsposedActive) append("LSPosed đang bật. ")
                if (status.magiskModuleInstalled) append("Dynamic Hosts sẵn sàng. ")
                if (!status.accessibilityEnabled) append("Accessibility tùy chọn (chỉ cho trình duyệt).")
            }.trim(),
            isHealthy = hasRootLayer && issue == null,
        )
    }

    return when {
        status.accessibilityEnabled && status.vpnActive -> {
            val issue = when {
                status.privateDnsEnabled -> "Private DNS đang bật có thể bỏ qua bộ lọc VPN."
                needsExactAlarm -> "Chưa có quyền báo thức chính xác cho lịch chặn."
                else -> null
            }
            ProtectionSummary(
                title = if (issue == null) "Bảo vệ đang bật" else "Cần kiểm tra bảo vệ",
                subtitle = issue ?: "Trợ năng và VPN nội bộ đang hoạt động.",
                isHealthy = issue == null,
            )
        }

        status.accessibilityEnabled -> {
            val issue = when {
                tikTokEnabled -> "TikTok đang bật nhưng thiếu DNS VPN hoặc Root/LSPosed."
                needsExactAlarm -> "Chưa có quyền báo thức chính xác cho lịch chặn."
                else -> null
            }
            ProtectionSummary(
                title = if (issue == null) "Trợ năng đang bật" else "Cần kiểm tra bảo vệ",
                subtitle = issue ?: "Mở Cài đặt để bật thêm DNS VPN hoặc Root.",
                isHealthy = issue == null,
            )
        }

        status.vpnActive -> ProtectionSummary(
            title = "Chỉ có DNS VPN đang chạy",
            subtitle = "Bật Trợ năng để chặn YouTube Shorts và Facebook Reels.",
            isHealthy = false,
        )

        else -> ProtectionSummary(
            title = "Thiết lập bảo vệ",
            subtitle = "Bật Trợ năng, DNS VPN hoặc Root để bắt đầu chặn.",
            isHealthy = false,
        )
    }
}
