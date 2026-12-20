package com.monofocus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.monofocus.ui.components.PlatformMonogram
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.components.StatusPill
import com.monofocus.ui.theme.MonoFocusRadii
import com.monofocus.ui.theme.MonoFocusThemeDefaults

@Composable
fun FocusScreen(
    uiState: MonoFocusUiState,
    onToggleMaster: (Boolean) -> Unit,
    onSelectTargetMode: (BlockTarget, BlockMode) -> Unit,
    onOpenEngineSetup: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val protectionSummary = resolveProtectionSummary(uiState.config, uiState.engineStatus)

    val blockedNowCount = BlockTarget.entries.count { target ->
        uiState.config.masterEnabled && (uiState.targetStatuses[target]?.isBlockedNow == true)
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
        item(key = "hero_status", contentType = "hero") {
            HeroShieldCard(
                masterEnabled = uiState.config.masterEnabled,
                summary = protectionSummary,
                blockedNowCount = blockedNowCount,
                totalTargets = BlockTarget.entries.size,
                onToggleMaster = { enabled ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMaster(enabled)
                },
                onOpenEngineSetup = onOpenEngineSetup,
            )
        }

        item(key = "today_summary", contentType = "summary") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryStatCard(
                    label = "Chặn hôm nay",
                    value = uiState.stats.todayCount.toString(),
                    subtext = "TB ${UiFormatters.formatDailyAverage(uiState.dailyAverage7d)}/ngày",
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = "Tiết kiệm (7 ngày)",
                    value = UiFormatters.formatSavedDuration(uiState.stats.estimatedSavedMinutes),
                    subtext = if (uiState.activeDays7d > 0) {
                        "${uiState.activeDays7d}/7 ngày có chặn"
                    } else {
                        "Ước tính từ lượt chặn"
                    },
                    modifier = Modifier.weight(1f),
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
                            text = "Strict Mode · Đếm ngược ${uiState.config.strictCooldownSeconds}s khi tắt",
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
                    text = "Nền tảng được chặn",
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
                onModeSelected = { selected ->
                    if (selected != mode) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelectTargetMode(target, selected)
                },
            )
        }
    }
}

@Composable
private fun HeroShieldCard(
    masterEnabled: Boolean,
    summary: ProtectionSummary,
    blockedNowCount: Int,
    totalTargets: Int,
    onToggleMaster: (Boolean) -> Unit,
    onOpenEngineSetup: () -> Unit,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val targetContainer = when {
        !masterEnabled -> MaterialTheme.colorScheme.surfaceContainerLow
        summary.isHealthy -> statusColors.emeraldContainer
        else -> statusColors.amberContainer
    }
    val targetBorder = when {
        !masterEnabled -> MaterialTheme.colorScheme.outlineVariant
        summary.isHealthy -> statusColors.emeraldBorder
        else -> statusColors.amberBorder
    }
    val targetAccent = when {
        !masterEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        summary.isHealthy -> statusColors.emerald
        else -> statusColors.amber
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(250),
        label = "hero_container",
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(250),
        label = "hero_border",
    )
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(250),
        label = "hero_accent",
    )

    val showPulse = masterEnabled && summary.isHealthy
    val pulseAlpha = if (showPulse) {
        val infiniteTransition = rememberInfiniteTransition(label = "hero_pulse")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_800),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hero_dot_alpha",
        )
        alpha
    } else {
        1f
    }

    Card(
        shape = RoundedCornerShape(MonoFocusRadii.Hero),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (masterEnabled && !summary.isHealthy) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = summary.title,
                        label = "hero_title",
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (masterEnabled) accentColor else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    AnimatedContent(
                        targetState = summary.subtitle,
                        label = "hero_subtitle",
                    ) { subtitle ->
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Switch(
                    checked = masterEnabled,
                    onCheckedChange = onToggleMaster,
                    modifier = Modifier.semantics {
                        contentDescription = if (masterEnabled) {
                            "Bảo vệ MonoFocus đang bật. Chạm để tắt."
                        } else {
                            "Bảo vệ MonoFocus đang tắt. Chạm để bật."
                        }
                    },
                )
            }

            HorizontalDivider(color = borderColor.copy(alpha = 0.6f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = "$blockedNowCount/$totalTargets đang chặn",
                        color = if (blockedNowCount > 0) statusColors.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = if (blockedNowCount > 0) {
                            statusColors.emerald.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        showDot = blockedNowCount > 0,
                    )
                    StatusPill(
                        text = summary.tierLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        showDot = false,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Surface(
                    onClick = onOpenEngineSetup,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.semantics { role = Role.Button },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Cấu hình Engine ›",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    subtext: String,
    modifier: Modifier = Modifier,
) {
    SectionCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtext,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TargetControlCard(
    target: BlockTarget,
    mode: BlockMode,
    masterEnabled: Boolean,
    liveStatus: TargetLiveStatus,
    onModeSelected: (BlockMode) -> Unit,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val effectiveBlocked = masterEnabled && liveStatus.isBlockedNow

    val pillText: String
    val pillColor = when {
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
        !masterEnabled || mode == BlockMode.DISABLED -> MaterialTheme.colorScheme.surfaceContainerHigh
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            text = pillText,
                            color = pillColor,
                            containerColor = pillContainer,
                            showDot = masterEnabled && mode != BlockMode.DISABLED,
                        )
                    }
                    Text(
                        text = UiFormatters.targetSubtitle(target),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val transition = liveStatus.nextTransitionLabel
                    if (masterEnabled && mode == BlockMode.SCHEDULED && !transition.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = transition,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (effectiveBlocked) statusColors.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                BlockMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        onClick = { onModeSelected(option) },
                        enabled = masterEnabled,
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

            AnimatedVisibility(
                visible = liveStatus.hasUnconfiguredSchedule,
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
    val tierLabel: String,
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
            tierLabel = "Tạm dừng",
            isHealthy = false,
        )
    }

    val hasScheduledTarget = config.targetModes.values.any { it == BlockMode.SCHEDULED }
    val needsExactAlarm = hasScheduledTarget && !status.exactAlarmAllowed
    val tikTokEnabled = (config.targetModes[BlockTarget.TIKTOK] ?: BlockMode.DISABLED) != BlockMode.DISABLED
    val effectiveMode = if (status.rootAvailable) config.operationMode else OperationMode.NON_ROOT

    if (effectiveMode == OperationMode.ROOT) {
        val managerLabel = UiFormatters.rootManagerLabel(status.rootManagerType)
        val tier = "Root · $managerLabel"
        val hasRootLayer = status.lsposedActive || status.magiskModuleInstalled
        val issue = when {
            !hasRootLayer -> "Hãy bật module LSPosed hoặc flash Magisk/KSU ZIP (hỗ trợ Hot Install)."
            status.privateDnsEnabled && !status.magiskModuleInstalled ->
                "Private DNS đang bật có thể làm lọt DNS filter nếu chưa cài Magisk/KSU Hosts."
            needsExactAlarm -> "Chưa có quyền Exact Alarm cho lịch chặn."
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
                if (status.lsposedActive) append("LSPosed đang active. ")
                if (status.magiskModuleInstalled) append("Dynamic Hosts sẵn sàng. ")
                if (!status.accessibilityEnabled) append("Accessibility tùy chọn (chỉ cho trình duyệt).")
            }.trim(),
            tierLabel = tier,
            isHealthy = hasRootLayer && issue == null,
        )
    }

    return when {
        status.accessibilityEnabled && status.vpnActive -> {
            val issue = when {
                status.privateDnsEnabled -> "Private DNS đang bật có thể bypass DNS VPN."
                needsExactAlarm -> "Chưa có quyền Exact Alarm cho lịch chặn."
                else -> null
            }
            ProtectionSummary(
                title = if (issue == null) "Non-Root bảo vệ đầy đủ" else "Non-Root cần lưu ý",
                subtitle = issue ?: "Accessibility + Local DNS VPN đang hoạt động.",
                tierLabel = "A11y + VPN",
                isHealthy = issue == null,
            )
        }

        status.accessibilityEnabled -> {
            val issue = when {
                tikTokEnabled -> "TikTok đang bật nhưng thiếu DNS VPN hoặc Root/LSPosed."
                needsExactAlarm -> "Chưa có quyền Exact Alarm cho lịch chặn."
                else -> null
            }
            ProtectionSummary(
                title = if (issue == null) "Accessibility đang hoạt động" else "Thiếu lớp chặn TikTok/Lịch",
                subtitle = issue ?: "Mở mục Engine để bật thêm DNS VPN hoặc Root.",
                tierLabel = "Accessibility",
                isHealthy = issue == null,
            )
        }

        status.vpnActive -> ProtectionSummary(
            title = "Chỉ có DNS VPN đang chạy",
            subtitle = "Chưa bật Accessibility để chặn YT Shorts & FB Reels.",
            tierLabel = "Chỉ DNS VPN",
            isHealthy = false,
        )

        else -> ProtectionSummary(
            title = "Cần kích hoạt lớp chặn",
            subtitle = "Mở Cấu hình Engine để bật Accessibility / DNS VPN / Root.",
            tierLabel = "Chưa sẵn sàng",
            isHealthy = false,
        )
    }
}
