package com.monofocus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.monofocus.ui.MonoFocusUiState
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "section_nonroot", contentType = "card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Lớp 1 · Non-Root", style = MaterialTheme.typography.titleMedium)

                    StatusRow(
                        label = "AccessibilityService",
                        active = status.accessibilityEnabled,
                        activeText = "Đã bật",
                        inactiveText = "Chưa bật",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Mở Accessibility")
                        }
                        OutlinedButton(
                            onClick = onOpenAppInfoSettings,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("App Info")
                        }
                    }

                    if (!status.accessibilityEnabled) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Android 13–15 (Restricted Settings): Nếu nút bị khóa, mở App Info → nhấn dấu 3 chấm góc phải → \"Cho phép cài đặt bị hạn chế\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    ToggleRow(
                        title = "Local DNS VPN (TikTok)",
                        subtitle = "Chỉ bắt DNS UDP/53 và trả NXDOMAIN, không proxy traffic thường.",
                        checked = status.vpnActive,
                        onCheckedChange = onToggleVpn,
                    )

                    if (uiState.privateDnsStatus.isPrivateDnsActive) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = statusColors.amberContainer),
                            border = BorderStroke(1.dp, statusColors.amber.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = statusColors.amber,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Phát hiện Private DNS (DoT) đang bật",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColors.amber,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = "Private DNS (${uiState.privateDnsStatus.specifier ?: uiState.privateDnsStatus.mode}) đi qua cổng 853 nên sẽ bypass DNS VPN. Tắt Private DNS hoặc chuyển sang Root/Magisk.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                OutlinedButton(onClick = onOpenNetworkSettings) {
                                    Text("Mở Cài đặt mạng")
                                }
                            }
                        }
                    }

                    if (!status.exactAlarmAllowed) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Chưa có quyền Exact Alarm",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.amber,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = onRequestExactAlarm) {
                                Text("Cấp quyền")
                            }
                        }
                    }
                }
            }
        }

        item(key = "section_root", contentType = "card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Lớp 2 · Root / LSPosed / Magisk",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        IconButton(onClick = onRefreshStatus, enabled = !uiState.isRefreshingStatus) {
                            if (uiState.isRefreshingStatus) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(imageVector = Icons.Default.Refresh, contentDescription = "Làm mới")
                            }
                        }
                    }

                    StatusRow("Root (libsu)", status.rootAvailable, "Khả dụng", "Không phát hiện")
                    StatusRow("LSPosed Module", status.lsposedActive, "Đang active", "Chưa kích hoạt")
                    StatusRow("Magisk / KSU Module", status.magiskModuleInstalled, "Đã cài", "Chưa cài")
                    StatusRow("TikTok Suspend", status.tikTokSuspended, "Đang đóng băng", "Bình thường")

                    if (status.rootAvailable && !status.accessibilityEnabled) {
                        Button(
                            onClick = onGrantAccessibilityViaRoot,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(imageVector = Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Cấp quyền Accessibility 1 chạm (Root)")
                        }
                    }

                    ToggleRow(
                        title = "UID Firewall TikTok (iptables/ip6tables)",
                        subtitle = "Chặn mạng theo UID app TikTok/Douyin (chống HTTP-DNS fallback).",
                        checked = uiState.config.rootUidFirewallTikTok,
                        enabled = status.rootAvailable,
                        onCheckedChange = onToggleRootUidFirewallTikTok,
                    )

                    ToggleRow(
                        title = "pm suspend --user 0 TikTok (Opt-in)",
                        subtitle = "Mặc định tắt. Lưu ý: nếu gỡ MonoFocus khi đang đóng băng, TikTok sẽ kẹt suspend.",
                        checked = uiState.config.rootSuspendTikTok,
                        enabled = status.rootAvailable,
                        onCheckedChange = onToggleRootSuspendTikTok,
                    )

                    if (status.rootAvailable || status.tikTokSuspended) {
                        OutlinedButton(
                            onClick = onEmergencyUnsuspendTikTok,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = statusColors.crimson),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Unsuspend TikTok / Douyin khẩn cấp")
                        }
                    }
                }
            }
        }

        item(key = "section_ux", contentType = "card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Tùy chọn & Chống tự lách", style = MaterialTheme.typography.titleMedium)

                    ToggleRow(
                        title = "Strict / Friction Mode",
                        subtitle = "Yêu cầu đếm ngược ${uiState.config.strictCooldownSeconds}s + nhập câu xác nhận trước khi tắt trong giờ chặn.",
                        checked = uiState.config.strictModeEnabled,
                        onCheckedChange = onToggleStrictMode,
                    )

                    ToggleRow(
                        title = "Thông báo Toast khi chặn",
                        subtitle = "Hiện nhắc ngắn 1.5s để phân biệt với lỗi crash ứng dụng.",
                        checked = uiState.config.blockToastEnabled,
                        onCheckedChange = onToggleBlockToast,
                    )

                    ToggleRow(
                        title = "Chặn thêm link fb.watch/*",
                        subtitle = "Mặc định tắt vì fb.watch dùng chung cho cả video thường và livestream.",
                        checked = uiState.config.blockFbWatchUrls,
                        onCheckedChange = onToggleBlockFbWatch,
                    )
                }
            }
        }

        item(key = "section_diagnostics", contentType = "card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Diagnostic / Node Inspector Dump", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Cấu trúc Accessibility gần nhất đã được tự động che email, dãy số dài, query URL và text tự do.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val dumpText = uiState.diagnosticDump
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = dumpText?.take(1200) ?: "Chưa có snapshot nào. Hãy bật Accessibility và mở ứng dụng cần kiểm tra.",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .padding(12.dp)
                                .horizontalScroll(rememberScrollState()),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCopyDiagnosticDump,
                            enabled = !dumpText.isNullOrBlank(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Sao chép")
                        }
                        Button(
                            onClick = onShareDiagnosticDump,
                            enabled = !dumpText.isNullOrBlank(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Chia sẻ")
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    active: Boolean,
    activeText: String,
    inactiveText: String,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (active) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (active) statusColors.emerald else statusColors.amber,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (active) activeText else inactiveText,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) statusColors.emerald else statusColors.amber,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}
