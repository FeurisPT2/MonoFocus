package com.monofocus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.OperationMode
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.components.CollapsibleSectionCard
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.components.StatusPill
import com.monofocus.ui.components.ToggleSettingRow
import com.monofocus.ui.theme.MonoFocusRadii
import com.monofocus.ui.theme.MonoFocusThemeDefaults

@Composable
fun EngineScreen(
    uiState: MonoFocusUiState,
    onRefreshStatus: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onToggleVpn: (Boolean) -> Unit,
    onSelectOperationMode: (OperationMode) -> Unit,
    onGrantAccessibilityViaRoot: () -> Unit,
    onToggleRootSuspendTikTok: (Boolean) -> Unit,
    onEmergencyUnsuspendTikTok: () -> Unit,
    onToggleRootUidFirewallTikTok: (Boolean) -> Unit,
    onToggleBlockFbWatch: (Boolean) -> Unit,
    onToggleBlockToast: (Boolean) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onStrictCooldown: (Int) -> Unit,
    onStatsCooldown: (Int) -> Unit,
    onAddTile: () -> Unit,
    onCopyDiagnosticDump: () -> Unit,
    onShareDiagnosticDump: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val status = uiState.engineStatus
    val statusColors = MonoFocusThemeDefaults.statusColors
    val layoutDirection = LocalLayoutDirection.current
    val privateDnsActive = uiState.privateDnsStatus.isPrivateDnsActive
    val effectiveMode = uiState.effectiveOperationMode
    val rootManagerLabel = UiFormatters.rootManagerLabel(status.rootManagerType)

    val modeSummary = if (effectiveMode == OperationMode.ROOT) {
        val enabledTargets = uiState.config.targetModes.filterValues { it != com.monofocus.core.model.BlockMode.DISABLED }.keys
        val missingNonTikTokLayer = !status.lsposedActive && !status.accessibilityEnabled &&
            enabledTargets.any { it != com.monofocus.core.model.BlockTarget.TIKTOK }
        val hasRootLayer = status.lsposedActive || status.magiskModuleInstalled
        if (hasRootLayer) {
            val healthy = (!privateDnsActive || status.magiskModuleInstalled) && !missingNonTikTokLayer
            EngineHealthSummary(
                label = "Root ($rootManagerLabel)",
                detail = buildString {
                    if (status.lsposedActive) append("LSPosed đang bật. ")
                    if (status.magiskModuleInstalled) append("Dynamic Hosts sẵn sàng. ")
                    if (missingNonTikTokLayer) {
                        append("Magisk Hosts chỉ chặn TikTok — bật LSPosed hoặc Trợ năng cho Shorts & Reels. ")
                    }
                    if (privateDnsActive && !status.magiskModuleInstalled) {
                        append("Private DNS đang bật (cần Magisk/KSU Hosts). ")
                    }
                    if (!status.accessibilityEnabled && !missingNonTikTokLayer) {
                        append("Bật Trợ năng cho trình duyệt và ứng dụng ngoài phạm vi LSPosed.")
                    }
                }.trim(),
                isHealthy = healthy,
                badgeText = when {
                    healthy && status.lsposedActive && status.magiskModuleInstalled -> "Tối ưu"
                    healthy -> "Hoạt động"
                    missingNonTikTokLayer -> "Một phần"
                    else -> "Cần kiểm tra"
                },
            )
        } else {
            EngineHealthSummary(
                label = "Root ($rootManagerLabel) · Chưa bật module",
                detail = "Hãy bật module LSPosed hoặc flash Magisk/KSU ZIP (hỗ trợ Hot Install không cần reboot).",
                isHealthy = false,
                badgeText = "Cần bật",
            )
        }
    } else {
        when {
            status.accessibilityEnabled && status.vpnActive && !privateDnsActive ->
                EngineHealthSummary(
                    label = "Trợ năng và VPN",
                    detail = "Hai lớp bảo vệ đang hoạt động.",
                    isHealthy = true,
                    badgeText = "Hoạt động",
                )
            status.accessibilityEnabled ->
                EngineHealthSummary(
                    label = "Trợ năng đang bật",
                    detail = if (privateDnsActive) {
                        "Private DNS đang bật nên DNS VPN sẽ bị bỏ qua."
                    } else {
                        "Bật DNS VPN nếu cần chặn triệt để TikTok."
                    },
                    isHealthy = false,
                    badgeText = "Một phần",
                )
            else ->
                EngineHealthSummary(
                    label = "Chưa hoàn tất",
                    detail = "Bật Trợ năng để chặn video ngắn. Bật thêm DNS VPN nếu cần chặn TikTok.",
                    isHealthy = false,
                    badgeText = "Cần bật",
                )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
            end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "health_overview", contentType = "overview") {
            val accent = if (modeSummary.isHealthy) statusColors.emerald else statusColors.amber
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusPill(
                            text = modeSummary.badgeText,
                            color = accent,
                            containerColor = accent.copy(alpha = 0.14f),
                        )
                        Text(
                            text = modeSummary.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = modeSummary.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    IconButton(
                        onClick = onRefreshStatus,
                        enabled = !uiState.isRefreshingStatus,
                    ) {
                        if (uiState.isRefreshingStatus) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = accent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Cập nhật trạng thái bảo vệ",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        item(key = "section_operation_mode", contentType = "mode_selector") {
            val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
            val neutralContainer = MaterialTheme.colorScheme.surfaceContainerHighest
            val modeOptions = listOf(OperationMode.NON_ROOT, OperationMode.ROOT)

            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Chế độ hoạt động",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        StatusPill(
                            text = rootManagerLabel,
                            color = if (status.rootAvailable) statusColors.emerald else neutralColor,
                            containerColor = if (status.rootAvailable) statusColors.emeraldContainer else neutralContainer,
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modeOptions.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = effectiveMode == option,
                                onClick = { if (option != effectiveMode) onSelectOperationMode(option) },
                                enabled = option == OperationMode.NON_ROOT || status.rootAvailable,
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = modeOptions.size,
                                ),
                                label = {
                                    Text(
                                        text = UiFormatters.operationModeLabel(option),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }

                    Text(
                        text = when {
                            effectiveMode == OperationMode.ROOT ->
                                "Đang dùng Root ($rootManagerLabel). Xem từng lớp bên dưới. Bật Trợ năng để hỗ trợ trình duyệt và ứng dụng chưa có hook."
                            status.rootAvailable ->
                                "Đang dùng Non-Root (đã phát hiện $rootManagerLabel): các lớp LSPosed, Hosts, Firewall và Suspend đang tạm nghỉ."
                            else ->
                                "Bạn có thể dùng Trợ năng và VPN trên máy không có Root."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (uiState.rootFailures.isNotEmpty()) {
            item(key = "root_failures") {
                SectionCard(containerColor = statusColors.amberContainer, borderColor = statusColors.amberBorder) {
                    Text("Chưa đồng bộ được", style = MaterialTheme.typography.titleMedium, color = statusColors.amber)
                    Text(uiState.rootFailures.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                    Text("Kiểm tra quyền Root và trạng thái thực tế trước khi gỡ ứng dụng.")
                    OutlinedButton(onClick = onRefreshStatus) { Text("Đồng bộ lại") }
                }
            }
        }
        if (privateDnsActive) {
            item(key = "private_dns_warning", contentType = "warning") {
                SectionCard(
                    containerColor = statusColors.amberContainer,
                    borderColor = statusColors.amberBorder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = statusColors.amber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Phát hiện Private DNS (DoT) đang bật",
                                style = MaterialTheme.typography.titleSmall,
                                color = statusColors.amber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "Private DNS (${uiState.privateDnsStatus.specifier ?: uiState.privateDnsStatus.mode}) đi qua cổng 853 nên sẽ bypass DNS VPN. Tắt Private DNS hoặc chuyển sang Root/Magisk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedButton(onClick = onOpenNetworkSettings) {
                            Text(
                                text = "Mở Cài đặt mạng",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (effectiveMode == OperationMode.ROOT) {
            item(key = "section_root", contentType = "card") {
                RootLayerCard(
                    uiState = uiState,
                    isRootModeActive = true,
                    rootManagerLabel = rootManagerLabel,
                    onGrantAccessibilityViaRoot = onGrantAccessibilityViaRoot,
                    onEmergencyUnsuspendTikTok = onEmergencyUnsuspendTikTok,
                )
            }
            item(key = "section_root_advanced", contentType = "collapsible") {
                RootAdvancedCard(
                    uiState = uiState,
                    isRootModeActive = true,
                    onToggleRootUidFirewallTikTok = onToggleRootUidFirewallTikTok,
                    onToggleRootSuspendTikTok = onToggleRootSuspendTikTok,
                )
            }
            item(key = "section_nonroot", contentType = "card") {
                NonRootLayerCard(
                    uiState = uiState,
                    isRootModeActive = true,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenAppInfoSettings = onOpenAppInfoSettings,
                    onRequestExactAlarm = onRequestExactAlarm,
                    onToggleVpn = onToggleVpn,
                )
            }
            item(key = "restricted_settings_guide", contentType = "collapsible") {
                CollapsibleSectionCard(
                    title = "Mở khóa cài đặt bị hạn chế",
                    subtitle = "Android 13–15 · Chỉ cần nếu muốn bật Trợ năng cho trình duyệt",
                    badgeText = null,
                    badgeColor = statusColors.amber,
                    badgeContainerColor = statusColors.amberContainer,
                    initiallyExpanded = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Mở Thông tin ứng dụng → nhấn dấu 3 chấm ở góc trên bên phải → chọn \"Cho phép cài đặt bị hạn chế\", sau đó quay lại Trợ năng để bật MonoFocus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            item(key = "section_nonroot", contentType = "card") {
                NonRootLayerCard(
                    uiState = uiState,
                    isRootModeActive = false,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenAppInfoSettings = onOpenAppInfoSettings,
                    onRequestExactAlarm = onRequestExactAlarm,
                    onToggleVpn = onToggleVpn,
                )
            }
            item(key = "restricted_settings_guide", contentType = "collapsible") {
                CollapsibleSectionCard(
                    title = "Mở khóa cài đặt bị hạn chế",
                    subtitle = "Android 13–15 · Nút bật Trợ năng bị khóa?",
                    badgeText = if (!status.accessibilityEnabled) "Cần xem" else null,
                    badgeColor = statusColors.amber,
                    badgeContainerColor = statusColors.amberContainer,
                    initiallyExpanded = !status.accessibilityEnabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Mở Thông tin ứng dụng → nhấn dấu 3 chấm ở góc trên bên phải → chọn \"Cho phép cài đặt bị hạn chế\", sau đó quay lại Trợ năng để bật MonoFocus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "section_root", contentType = "card") {
                RootLayerCard(
                    uiState = uiState,
                    isRootModeActive = false,
                    rootManagerLabel = rootManagerLabel,
                    onGrantAccessibilityViaRoot = onGrantAccessibilityViaRoot,
                    onEmergencyUnsuspendTikTok = onEmergencyUnsuspendTikTok,
                )
            }
            item(key = "section_root_advanced", contentType = "collapsible") {
                RootAdvancedCard(
                    uiState = uiState,
                    isRootModeActive = false,
                    onToggleRootUidFirewallTikTok = onToggleRootUidFirewallTikTok,
                    onToggleRootSuspendTikTok = onToggleRootSuspendTikTok,
                )
            }
        }

        item(key = "preferences_title") {
            Text("Tùy chỉnh", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge)
        }

        item(key = "section_ux", contentType = "card") {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleSettingRow(
                        title = "Chế độ nghiêm ngặt",
                        subtitle = "Chờ ${uiState.config.strictCooldownSeconds} giây và nhập câu xác nhận trước khi tắt bảo vệ trong giờ chặn.",
                        checked = uiState.config.strictModeEnabled,
                        onCheckedChange = onToggleStrictMode,
                    )
                    if (uiState.config.strictModeEnabled) {
                        CooldownSelector(
                            listOf(15, 20, 25, 30), uiState.config.strictCooldownSeconds, onStrictCooldown,
                        )
                    }
                }
            }
        }
        item(key = "preferences_stats") {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cách đếm lượt chặn", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Gộp các lần chặn liên tiếp trên cùng một nền tảng khi tính thống kê.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CooldownSelector(listOf(10, 15, 20, 30), uiState.config.statsCooldownSeconds, onStatsCooldown)
                }
            }
        }
        item(key = "preferences_general") {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onAddTile, modifier = Modifier.fillMaxWidth()) {
                        Text("Thêm ô MonoFocus vào Cài đặt nhanh")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ToggleSettingRow(
                        title = "Thông báo khi chặn",
                        subtitle = "Hiện thông báo ngắn khi Trợ năng chặn nội dung.",
                        checked = uiState.config.blockToastEnabled,
                        onCheckedChange = onToggleBlockToast,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ToggleSettingRow(
                        title = "Chặn thêm link fb.watch/*",
                        subtitle = "Mặc định tắt vì fb.watch dùng chung cho video thường và livestream.",
                        checked = uiState.config.blockFbWatchUrls,
                        onCheckedChange = onToggleBlockFbWatch,
                    )
                }
            }
        }

        item(key = "section_diagnostics", contentType = "collapsible") {
            val dumpText = uiState.diagnosticDump
            val previewText = remember(dumpText) { dumpText?.take(1200) }

            CollapsibleSectionCard(
                title = "Dữ liệu chẩn đoán",
                subtitle = "Cấu trúc Trợ năng gần nhất đã tự động ẩn email, số dài, query URL và text tự do.",
                badgeText = "Đã lọc PII",
                badgeColor = MaterialTheme.colorScheme.onSurfaceVariant,
                badgeContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                initiallyExpanded = false,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(MonoFocusRadii.Small),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = previewText
                            ?: "Chưa có dữ liệu. Hãy bật Trợ năng và mở ứng dụng cần kiểm tra.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCopyDiagnosticDump,
                        enabled = !dumpText.isNullOrBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Sao chép",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onShareDiagnosticDump,
                        enabled = !dumpText.isNullOrBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Chia sẻ",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NonRootLayerCard(
    uiState: MonoFocusUiState,
    isRootModeActive: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onToggleVpn: (Boolean) -> Unit,
) {
    val status = uiState.engineStatus
    val statusColors = MonoFocusThemeDefaults.statusColors

    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isRootModeActive) {
                        "Lớp bổ sung · Trình duyệt & Non-Root (Tùy chọn)"
                    } else {
                        "Trợ năng và VPN"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                if (isRootModeActive) {
                    Text(
                        text = "Trợ năng hỗ trợ trình duyệt và các ứng dụng ngoài phạm vi LSPosed. Nếu đã bật Hosts, bạn có thể dành VPN cho ứng dụng khác.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ChecklistHeaderRow(
                number = "1",
                title = "Trợ năng",
                subtitle = if (isRootModeActive) {
                    "Tùy chọn để chặn Shorts/Reels/TikTok trên trình duyệt di động."
                } else {
                    "Chặn Shorts và Reels trong ứng dụng và trình duyệt."
                },
                pillText = if (status.accessibilityEnabled) "Đã bật" else if (isRootModeActive) "Tùy chọn" else "Chưa bật",
                pillColor = when {
                    status.accessibilityEnabled -> statusColors.emerald
                    isRootModeActive -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> statusColors.amber
                },
                pillContainer = when {
                    status.accessibilityEnabled -> statusColors.emeraldContainer
                    isRootModeActive -> MaterialTheme.colorScheme.surfaceContainerHighest
                    else -> statusColors.amberContainer
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onOpenAccessibilitySettings,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Mở Trợ năng",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                OutlinedButton(
                    onClick = onOpenAppInfoSettings,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Thông tin ứng dụng",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ChecklistHeaderRow(
                number = "2",
                title = "DNS VPN (TikTok)",
                subtitle = "Chỉ lọc DNS qua UDP/53. DNS bảo mật trong trình duyệt có thể bỏ qua bộ lọc này.",
                pillText = if (status.vpnActive) "Đang chạy" else "Đang tắt",
                pillColor = if (status.vpnActive) statusColors.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                pillContainer = if (status.vpnActive) statusColors.emeraldContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            ToggleSettingRow(
                title = "Bật DNS VPN",
                subtitle = if (isRootModeActive) {
                    "Không bắt buộc khi đang dùng Magisk/KSU Hosts hoặc UID Firewall."
                } else {
                    "Dùng cho chế độ Non-Root khi chặn TikTok / Douyin."
                },
                checked = status.vpnActive,
                onCheckedChange = onToggleVpn,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ChecklistHeaderRow(
                number = "3",
                title = "Báo thức chính xác",
                subtitle = "Đảm bảo lịch chặn chuyển trạng thái đúng phút.",
                pillText = if (status.exactAlarmAllowed) "Đã cấp" else "Cần cấp",
                pillColor = if (status.exactAlarmAllowed) statusColors.emerald else statusColors.amber,
                pillContainer = if (status.exactAlarmAllowed) statusColors.emeraldContainer else statusColors.amberContainer,
            )
            if (!status.exactAlarmAllowed) {
                OutlinedButton(
                    onClick = onRequestExactAlarm,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Cho phép báo thức chính xác",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RootLayerCard(
    uiState: MonoFocusUiState,
    isRootModeActive: Boolean,
    rootManagerLabel: String,
    onGrantAccessibilityViaRoot: () -> Unit,
    onEmergencyUnsuspendTikTok: () -> Unit,
) {
    val status = uiState.engineStatus
    val statusColors = MonoFocusThemeDefaults.statusColors
    val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
    val neutralContainer = MaterialTheme.colorScheme.surfaceContainerHighest

    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isRootModeActive) {
                        "Lớp chính · Root / LSPosed / Hosts"
                    } else {
                        "Root và module"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!isRootModeActive && status.rootAvailable) {
                    Spacer(modifier = Modifier.size(8.dp))
                    StatusPill(
                        text = "Tạm nghỉ",
                        color = neutralColor,
                        containerColor = neutralContainer,
                    )
                }
            }

            EngineStatusRow(
                label = "Root ($rootManagerLabel)",
                pillText = if (status.rootAvailable) "Khả dụng" else "Không phát hiện",
                pillColor = if (status.rootAvailable) statusColors.emerald else neutralColor,
                pillContainer = if (status.rootAvailable) statusColors.emeraldContainer else neutralContainer,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            EngineStatusRow(
                label = "LSPosed Module",
                pillText = when {
                    !isRootModeActive && status.lsposedActive -> "Tạm nghỉ"
                    status.lsposedActive -> "Đang active"
                    else -> "Chưa kích hoạt"
                },
                pillColor = if (isRootModeActive && status.lsposedActive) statusColors.emerald else neutralColor,
                pillContainer = if (isRootModeActive && status.lsposedActive) statusColors.emeraldContainer else neutralContainer,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            EngineStatusRow(
                label = "Magisk / KSU Module",
                pillText = when {
                    !isRootModeActive && status.magiskModuleInstalled -> "Tạm nghỉ"
                    status.magiskModuleInstalled -> "Đã cài"
                    else -> "Chưa cài"
                },
                pillColor = if (isRootModeActive && status.magiskModuleInstalled) statusColors.emerald else neutralColor,
                pillContainer = if (isRootModeActive && status.magiskModuleInstalled) statusColors.emeraldContainer else neutralContainer,
            )

            if (status.rootAvailable || status.tikTokSuspended) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EngineStatusRow(
                    label = "TikTok Suspend",
                    pillText = if (status.tikTokSuspended) "Đang đóng băng" else "Bình thường",
                    pillColor = if (status.tikTokSuspended) statusColors.amber else statusColors.emerald,
                    pillContainer = if (status.tikTokSuspended) statusColors.amberContainer else statusColors.emeraldContainer,
                )
            }

            if (status.rootAvailable && !status.accessibilityEnabled) {
                Button(
                    onClick = onGrantAccessibilityViaRoot,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Cấp quyền Trợ năng 1 chạm (Root)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (status.rootAvailable || status.tikTokSuspended) {
                OutlinedButton(
                    onClick = onEmergencyUnsuspendTikTok,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = statusColors.crimson),
                    border = BorderStroke(1.dp, statusColors.crimsonBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Unsuspend TikTok / Douyin khẩn cấp",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RootAdvancedCard(
    uiState: MonoFocusUiState,
    isRootModeActive: Boolean,
    onToggleRootUidFirewallTikTok: (Boolean) -> Unit,
    onToggleRootSuspendTikTok: (Boolean) -> Unit,
) {
    val status = uiState.engineStatus
    val statusColors = MonoFocusThemeDefaults.statusColors
    val controlsEnabled = status.rootAvailable && isRootModeActive

    CollapsibleSectionCard(
        title = "Tùy chọn Root nâng cao",
        subtitle = when {
            !status.rootAvailable -> "Cần quyền Root để kích hoạt"
            !isRootModeActive -> "Đang tạm nghỉ vì bạn chọn chế độ Non-Root"
            else -> "UID Firewall & pm suspend cho TikTok"
        },
        badgeText = when {
            isRootModeActive && (uiState.config.rootSuspendTikTok || uiState.config.rootUidFirewallTikTok) -> "Đang bật"
            status.rootAvailable && !isRootModeActive -> "Tạm nghỉ"
            else -> null
        },
        badgeColor = if (isRootModeActive) statusColors.amber else MaterialTheme.colorScheme.onSurfaceVariant,
        badgeContainerColor = if (isRootModeActive) statusColors.amberContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        initiallyExpanded = controlsEnabled && (
            uiState.config.rootSuspendTikTok ||
                uiState.config.rootUidFirewallTikTok ||
                status.tikTokSuspended
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ToggleSettingRow(
            title = "UID Firewall TikTok (iptables/ip6tables)",
            subtitle = "Chặn mạng theo UID app TikTok/Douyin (chống HTTP-DNS fallback).",
            checked = uiState.config.rootUidFirewallTikTok,
            enabled = controlsEnabled,
            onCheckedChange = onToggleRootUidFirewallTikTok,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ToggleSettingRow(
            title = "Đóng băng TikTok bằng Root",
            subtitle = "Mặc định tắt. Nếu gỡ MonoFocus khi đang đóng băng, TikTok sẽ vẫn bị đóng băng.",
            checked = uiState.config.rootSuspendTikTok,
            enabled = controlsEnabled,
            onCheckedChange = onToggleRootSuspendTikTok,
        )
    }
}

private data class EngineHealthSummary(
    val label: String,
    val detail: String,
    val isHealthy: Boolean,
    val badgeText: String,
)

@Composable
private fun ChecklistHeaderRow(
    number: String,
    title: String,
    subtitle: String,
    pillText: String,
    pillColor: Color,
    pillContainer: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = RoundedCornerShape(MonoFocusRadii.Badge),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.size(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusPill(
            text = pillText,
            color = pillColor,
            containerColor = pillContainer,
        )
    }
}

@Composable
private fun EngineStatusRow(
    label: String,
    pillText: String,
    pillColor: Color,
    pillContainer: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.size(8.dp))
        StatusPill(
            text = pillText,
            color = pillColor,
            containerColor = pillContainer,
        )
    }
}
@Composable
private fun CooldownSelector(values: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        values.forEachIndexed { index, seconds ->
            SegmentedButton(
                selected = seconds == selected,
                onClick = { if (seconds != selected) onSelect(seconds) },
                shape = SegmentedButtonDefaults.itemShape(index, values.size),
                icon = {},
                label = { Text("${seconds}s") },
            )
        }
    }
}
