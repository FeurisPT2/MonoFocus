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
import com.monofocus.ui.MonoFocusUiState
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
    onGrantAccessibilityViaRoot: () -> Unit,
    onToggleRootSuspendTikTok: (Boolean) -> Unit,
    onEmergencyUnsuspendTikTok: () -> Unit,
    onToggleRootUidFirewallTikTok: (Boolean) -> Unit,
    onToggleBlockFbWatch: (Boolean) -> Unit,
    onToggleBlockToast: (Boolean) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onCopyDiagnosticDump: () -> Unit,
    onShareDiagnosticDump: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val status = uiState.engineStatus
    val statusColors = MonoFocusThemeDefaults.statusColors
    val layoutDirection = LocalLayoutDirection.current
    val privateDnsActive = uiState.privateDnsStatus.isPrivateDnsActive

    val modeSummary = when {
        status.rootAvailable && status.lsposedActive && status.accessibilityEnabled && !privateDnsActive ->
            EngineHealthSummary(
                label = "Root + LSPosed + A11y",
                detail = "Tất cả lớp bảo vệ chính đã sẵn sàng.",
                isHealthy = true,
                badgeText = "Tối ưu",
            )
        status.rootAvailable && status.lsposedActive ->
            EngineHealthSummary(
                label = "Root + LSPosed",
                detail = buildString {
                    if (!status.accessibilityEnabled) append("Chưa bật Accessibility. ")
                    if (privateDnsActive) append("Đang bật Private DNS (DoT). ")
                    if (status.accessibilityEnabled && !privateDnsActive) append("Đang bảo vệ ở mức hệ thống.")
                }.trim(),
                isHealthy = status.accessibilityEnabled && !privateDnsActive,
                badgeText = if (status.accessibilityEnabled && !privateDnsActive) "Ổn định" else "Cần kiểm tra",
            )
        status.accessibilityEnabled && status.vpnActive && !privateDnsActive ->
            EngineHealthSummary(
                label = "Non-Root (A11y + VPN)",
                detail = "Accessibility và Local DNS VPN đang hoạt động.",
                isHealthy = true,
                badgeText = "Hoạt động",
            )
        status.accessibilityEnabled ->
            EngineHealthSummary(
                label = "Non-Root (A11y)",
                detail = if (privateDnsActive) {
                    "Private DNS đang bật nên DNS VPN sẽ bị bỏ qua."
                } else {
                    "Bật Local DNS VPN nếu cần chặn triệt để TikTok."
                },
                isHealthy = false,
                badgeText = "Một phần",
            )
        else ->
            EngineHealthSummary(
                label = "Chưa hoàn tất",
                detail = "Hãy hoàn thành checklist Lớp 1 để kích hoạt chặn.",
                isHealthy = false,
                badgeText = "Cần bật",
            )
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
            val accentContainer = if (modeSummary.isHealthy) statusColors.emeraldContainer else statusColors.amberContainer
            val accentBorder = if (modeSummary.isHealthy) statusColors.emeraldBorder else statusColors.amberBorder

            SectionCard(
                containerColor = accentContainer,
                borderColor = accentBorder,
                modifier = Modifier.fillMaxWidth(),
            ) {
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
                            maxLines = 1,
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
                                contentDescription = "Làm mới trạng thái Engine",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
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

        item(key = "section_nonroot", contentType = "card") {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Lớp 1 · Non-Root",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    ChecklistHeaderRow(
                        number = "1",
                        title = "AccessibilityService",
                        subtitle = "Chặn Shorts/Reels trực tiếp trong app và trình duyệt.",
                        pillText = if (status.accessibilityEnabled) "Đã bật" else "Chưa bật",
                        pillColor = if (status.accessibilityEnabled) statusColors.emerald else statusColors.amber,
                        pillContainer = if (status.accessibilityEnabled) statusColors.emeraldContainer else statusColors.amberContainer,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Mở Accessibility",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenAppInfoSettings,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "App Info",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ChecklistHeaderRow(
                        number = "2",
                        title = "Local DNS VPN (TikTok)",
                        subtitle = "Chỉ bắt DNS UDP/53 và trả NXDOMAIN, không proxy traffic thường.",
                        pillText = if (status.vpnActive) "Đang chạy" else "Đang tắt",
                        pillColor = if (status.vpnActive) statusColors.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        pillContainer = if (status.vpnActive) statusColors.emeraldContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    ToggleSettingRow(
                        title = "Bật Local DNS VPN",
                        subtitle = "Dùng cho chế độ Non-Root khi chặn TikTok / Douyin.",
                        checked = status.vpnActive,
                        onCheckedChange = onToggleVpn,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ChecklistHeaderRow(
                        number = "3",
                        title = "Exact Alarm",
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
                                text = "Cấp quyền Exact Alarm",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item(key = "restricted_settings_guide", contentType = "collapsible") {
            CollapsibleSectionCard(
                title = "Hướng dẫn Restricted Settings",
                subtitle = "Android 13–15 · Nút bật Accessibility bị khóa?",
                badgeText = if (!status.accessibilityEnabled) "Cần xem" else null,
                badgeColor = statusColors.amber,
                badgeContainerColor = statusColors.amberContainer,
                initiallyExpanded = !status.accessibilityEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Mở App Info → nhấn dấu 3 chấm ở góc trên bên phải → chọn \"Cho phép cài đặt bị hạn chế\", sau đó quay lại Accessibility để bật MonoFocus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "section_root", contentType = "card") {
            val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
            val neutralContainer = MaterialTheme.colorScheme.surfaceContainerHighest

            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Lớp 2 · Root / LSPosed / Magisk",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    EngineStatusRow(
                        label = "Root (libsu)",
                        pillText = if (status.rootAvailable) "Khả dụng" else "Không phát hiện",
                        pillColor = if (status.rootAvailable) statusColors.emerald else neutralColor,
                        pillContainer = if (status.rootAvailable) statusColors.emeraldContainer else neutralContainer,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    EngineStatusRow(
                        label = "LSPosed Module",
                        pillText = if (status.lsposedActive) "Đang active" else "Chưa kích hoạt",
                        pillColor = if (status.lsposedActive) statusColors.emerald else neutralColor,
                        pillContainer = if (status.lsposedActive) statusColors.emeraldContainer else neutralContainer,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    EngineStatusRow(
                        label = "Magisk / KSU Module",
                        pillText = if (status.magiskModuleInstalled) "Đã cài" else "Chưa cài",
                        pillColor = if (status.magiskModuleInstalled) statusColors.emerald else neutralColor,
                        pillContainer = if (status.magiskModuleInstalled) statusColors.emeraldContainer else neutralContainer,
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
                                text = "Cấp quyền Accessibility 1 chạm (Root)",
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

        item(key = "section_root_advanced", contentType = "collapsible") {
            CollapsibleSectionCard(
                title = "Tùy chọn Root nâng cao",
                subtitle = if (status.rootAvailable) {
                    "UID Firewall & pm suspend cho TikTok"
                } else {
                    "Cần quyền Root để kích hoạt"
                },
                badgeText = if (uiState.config.rootSuspendTikTok || uiState.config.rootUidFirewallTikTok) {
                    "Đang bật"
                } else {
                    null
                },
                badgeColor = statusColors.amber,
                badgeContainerColor = statusColors.amberContainer,
                initiallyExpanded = status.rootAvailable && (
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
                    enabled = status.rootAvailable,
                    onCheckedChange = onToggleRootUidFirewallTikTok,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleSettingRow(
                    title = "pm suspend --user 0 TikTok (Opt-in)",
                    subtitle = "Mặc định tắt. Nếu gỡ MonoFocus khi đang đóng băng, TikTok sẽ kẹt suspend.",
                    checked = uiState.config.rootSuspendTikTok,
                    enabled = status.rootAvailable,
                    onCheckedChange = onToggleRootSuspendTikTok,
                )
            }
        }

        item(key = "section_ux", contentType = "card") {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tùy chọn & Chống tự lách",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    ToggleSettingRow(
                        title = "Strict / Friction Mode",
                        subtitle = "Yêu cầu đếm ngược ${uiState.config.strictCooldownSeconds}s + nhập câu xác nhận trước khi tắt trong giờ chặn.",
                        checked = uiState.config.strictModeEnabled,
                        onCheckedChange = onToggleStrictMode,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ToggleSettingRow(
                        title = "Thông báo Toast khi chặn",
                        subtitle = "Hiện nhắc ngắn 1.5s để phân biệt với lỗi crash ứng dụng.",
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
                title = "Diagnostic / Node Inspector Dump",
                subtitle = "Cấu trúc Accessibility gần nhất đã tự động ẩn email, số dài, query URL và text tự do.",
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
                            ?: "Chưa có snapshot nào. Hãy bật Accessibility và mở ứng dụng cần kiểm tra.",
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
