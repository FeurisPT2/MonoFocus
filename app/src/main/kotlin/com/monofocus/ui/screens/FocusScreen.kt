package com.monofocus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.EngineStatus
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.theme.MonoFocusThemeDefaults

@Composable
fun FocusScreen(
    uiState: MonoFocusUiState,
    hasScheduleWarning: (BlockTarget) -> Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onSelectTargetMode: (BlockTarget, BlockMode) -> Unit,
    onOpenEngineSetup: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val protectionSummary = resolveProtectionSummary(uiState.config.masterEnabled, uiState.engineStatus)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero_status", contentType = "hero") {
            Card(
                onClick = onOpenEngineSetup,
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (protectionSummary.isHealthy) {
                        statusColors.emeraldContainer
                    } else {
                        statusColors.amberContainer
                    },
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = (if (protectionSummary.isHealthy) statusColors.emerald else statusColors.amber)
                        .copy(alpha = 0.35f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = if (protectionSummary.isHealthy) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.Warning
                        },
                        contentDescription = null,
                        tint = if (protectionSummary.isHealthy) statusColors.emerald else statusColors.amber,
                        modifier = Modifier.size(30.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = protectionSummary.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (protectionSummary.isHealthy) statusColors.emerald else statusColors.amber,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = protectionSummary.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Switch(
                        checked = uiState.config.masterEnabled,
                        onCheckedChange = onToggleMaster,
                    )
                }
            }
        }

        item(key = "today_summary", contentType = "summary") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryStatCard(
                    label = "Chặn hôm nay",
                    value = uiState.stats.todayCount.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = "Tiết kiệm (7 ngày)",
                    value = UiFormatters.formatSavedDuration(uiState.stats.estimatedSavedMinutes),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (uiState.config.strictModeEnabled) {
            item(key = "strict_badge", contentType = "badge") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Strict Mode đang bật (đếm ngược ${uiState.config.strictCooldownSeconds}s khi tắt)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item(key = "targets_header", contentType = "header") {
            Text(
                text = "Nền tảng được chặn",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        items(
            items = BlockTarget.entries,
            key = { it.name },
            contentType = { "target_card" },
        ) { target ->
            val mode = uiState.config.targetModes[target] ?: BlockMode.DISABLED
            TargetControlCard(
                target = target,
                mode = mode,
                enabled = uiState.config.masterEnabled,
                showScheduleWarning = hasScheduleWarning(target),
                onModeSelected = { selected -> onSelectTargetMode(target, selected) },
            )
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TargetControlCard(
    target: BlockTarget,
    mode: BlockMode,
    enabled: Boolean,
    showScheduleWarning: Boolean,
    onModeSelected: (BlockMode) -> Unit,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = UiFormatters.targetLabel(target),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = UiFormatters.targetSubtitle(target),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                BlockMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        onClick = { onModeSelected(option) },
                        enabled = enabled,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = BlockMode.entries.size,
                        ),
                        label = {
                            Text(
                                text = UiFormatters.modeLabel(option),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                    )
                }
            }

            if (showScheduleWarning) {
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
                    Text(
                        text = "Chế độ Lịch chưa có quy tắc nào đang bật — hiện tạm cho phép.",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.amber,
                    )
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
    masterEnabled: Boolean,
    status: EngineStatus,
): ProtectionSummary {
    if (!masterEnabled) {
        return ProtectionSummary(
            title = "Đang tạm tắt",
            subtitle = "Gạt công tắc để khôi phục bảo vệ tức thì.",
            isHealthy = false,
        )
    }
    return when {
        status.rootAvailable && status.lsposedActive && status.magiskModuleInstalled -> ProtectionSummary(
            title = "Root + LSPosed + Magisk",
            subtitle = "Đang bảo vệ sâu toàn hệ thống.",
            isHealthy = true,
        )

        status.rootAvailable && status.lsposedActive -> ProtectionSummary(
            title = "Root + LSPosed đang hoạt động",
            subtitle = if (status.accessibilityEnabled) "Kết hợp Accessibility chặn URL trình duyệt." else "Chưa bật Accessibility cho trình duyệt.",
            isHealthy = true,
        )

        status.accessibilityEnabled && status.vpnActive -> ProtectionSummary(
            title = "Non-Root đang bảo vệ đầy đủ",
            subtitle = if (status.privateDnsEnabled) {
                "Lưu ý: Private DNS đang bật có thể bypass DNS VPN."
            } else {
                "Accessibility + Local DNS VPN đang chạy."
            },
            isHealthy = !status.privateDnsEnabled,
        )

        status.accessibilityEnabled -> ProtectionSummary(
            title = "Accessibility đang hoạt động",
            subtitle = "Mở mục Engine để bật thêm DNS VPN hoặc Root.",
            isHealthy = true,
        )

        status.vpnActive -> ProtectionSummary(
            title = "DNS VPN đang hoạt động",
            subtitle = "Chưa bật Accessibility để chặn YT Shorts & FB Reels.",
            isHealthy = false,
        )

        else -> ProtectionSummary(
            title = "Cần kích hoạt lớp chặn",
            subtitle = "Nhấn vào đây để bật Accessibility / DNS VPN / LSPosed.",
            isHealthy = false,
        )
    }
}
