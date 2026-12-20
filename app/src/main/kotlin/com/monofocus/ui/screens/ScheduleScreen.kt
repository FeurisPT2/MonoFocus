package com.monofocus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.theme.MonoFocusThemeDefaults

@Composable
fun ScheduleScreen(
    uiState: MonoFocusUiState,
    onUpsertRule: (ScheduleRule) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var editingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val statusColors = MonoFocusThemeDefaults.statusColors

    androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!uiState.engineStatus.exactAlarmAllowed) {
                item(key = "exact_alarm_banner", contentType = "warning") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = statusColors.amberContainer),
                        border = BorderStroke(1.dp, statusColors.amber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = statusColors.amber,
                                )
                                Text(
                                    text = "Chưa có quyền Exact Alarm",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = statusColors.amber,
                                )
                            }
                            Text(
                                text = "Android 14/15 có thể trì hoãn chuyển lịch nếu thiếu quyền. Hiện đang dùng chế độ fallback an toàn.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedButton(onClick = onRequestExactAlarmPermission) {
                                Text("Cấp quyền Exact Alarm")
                            }
                        }
                    }
                }
            }

            if (uiState.config.schedules.isEmpty()) {
                item(key = "empty_state", contentType = "empty") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Chưa có lịch trình nào",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Thêm khung giờ chặn tự động (hỗ trợ cả lịch vắt qua nửa đêm) hoặc dùng mẫu nhanh bên dưới.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onUpsertRule(
                                            ScheduleRule(
                                                name = "Giờ làm việc",
                                                startMinuteOfDay = 8 * 60,
                                                endMinuteOfDay = 17 * 60 + 30,
                                                days = setOf(
                                                    Weekday.MONDAY,
                                                    Weekday.TUESDAY,
                                                    Weekday.WEDNESDAY,
                                                    Weekday.THURSDAY,
                                                    Weekday.FRIDAY,
                                                ),
                                                targets = BlockTarget.entries.toSet(),
                                            ),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("08:00–17:30")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onUpsertRule(
                                            ScheduleRule(
                                                name = "Chặn đêm",
                                                startMinuteOfDay = 22 * 60,
                                                endMinuteOfDay = 7 * 60,
                                                days = Weekday.ALL,
                                                targets = BlockTarget.entries.toSet(),
                                            ),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("22:00–07:00")
                                }
                            }
                        }
                    }
                }
            } else {
                items(
                    items = uiState.config.schedules,
                    key = { it.id },
                    contentType = { "schedule_rule" },
                ) { rule ->
                    ScheduleRuleCard(
                        rule = rule,
                        onToggle = { enabled -> onToggleRule(rule.id, enabled) },
                        onEdit = {
                            editingRule = rule
                            showEditor = true
                        },
                        onDelete = { onDeleteRule(rule.id) },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingRule = null
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Thêm lịch trình")
        }
    }

    if (showEditor) {
        ScheduleEditorDialog(
            initial = editingRule,
            onSave = { rule ->
                onUpsertRule(rule)
                showEditor = false
            },
            onDismiss = { showEditor = false },
        )
    }
}

@Composable
private fun ScheduleRuleCard(
    rule: ScheduleRule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (rule.isOvernight) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "Qua đêm",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${UiFormatters.formatMinuteOfDay(rule.startMinuteOfDay)} – ${UiFormatters.formatMinuteOfDay(rule.endMinuteOfDay)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Switch(checked = rule.enabled, onCheckedChange = onToggle)
            }

            Text(
                text = UiFormatters.formatDaysSummary(rule.days),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = rule.targets.joinToString(" · ") { UiFormatters.targetLabel(it) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Sửa",
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Xóa",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
    initial: ScheduleRule?,
    onSave: (ScheduleRule) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "Giờ tập trung") }
    var startHourText by remember(initial) {
        mutableStateOf(((initial?.startMinuteOfDay ?: 8 * 60) / 60).toString())
    }
    var startMinText by remember(initial) {
        mutableStateOf(((initial?.startMinuteOfDay ?: 8 * 60) % 60).toString().padStart(2, '0'))
    }
    var endHourText by remember(initial) {
        mutableStateOf(((initial?.endMinuteOfDay ?: 17 * 60 + 30) / 60).toString())
    }
    var endMinText by remember(initial) {
        mutableStateOf(((initial?.endMinuteOfDay ?: 17 * 60 + 30) % 60).toString().padStart(2, '0'))
    }
    var selectedDays by remember(initial) {
        mutableStateOf(
            initial?.days ?: setOf(
                Weekday.MONDAY,
                Weekday.TUESDAY,
                Weekday.WEDNESDAY,
                Weekday.THURSDAY,
                Weekday.FRIDAY,
            ),
        )
    }
    var selectedTargets by remember(initial) {
        mutableStateOf(initial?.targets ?: BlockTarget.entries.toSet())
    }

    val startHour = startHourText.toIntOrNull()?.takeIf { it in 0..23 }
    val startMin = startMinText.toIntOrNull()?.takeIf { it in 0..59 }
    val endHour = endHourText.toIntOrNull()?.takeIf { it in 0..23 }
    val endMin = endMinText.toIntOrNull()?.takeIf { it in 0..59 }

    val candidate = if (startHour != null && startMin != null && endHour != null && endMin != null) {
        ScheduleRule(
            id = initial?.id ?: 0L,
            name = name.trim().ifEmpty { "Lịch trình" },
            startMinuteOfDay = startHour * 60 + startMin,
            endMinuteOfDay = endHour * 60 + endMin,
            days = selectedDays,
            targets = selectedTargets,
            enabled = initial?.enabled ?: true,
        )
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tạo lịch trình" else "Sửa lịch trình") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên quy tắc") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Bắt đầu (24h)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHourText,
                        onValueChange = { startHourText = it.take(2) },
                        label = { Text("Giờ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = startMinText,
                        onValueChange = { startMinText = it.take(2) },
                        label = { Text("Phút") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                Text("Kết thúc (24h)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = endHourText,
                        onValueChange = { endHourText = it.take(2) },
                        label = { Text("Giờ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = endMinText,
                        onValueChange = { endMinText = it.take(2) },
                        label = { Text("Phút") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                Text("Ngày áp dụng", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Weekday.entries.forEach { day ->
                        val selected = day in selectedDays
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedDays = if (selected) selectedDays - day else selectedDays + day
                            },
                            label = { Text(UiFormatters.weekdayShortLabel(day)) },
                        )
                    }
                }

                Text("Nền tảng áp dụng", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BlockTarget.entries.forEach { target ->
                        val selected = target in selectedTargets
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedTargets = if (selected) selectedTargets - target else selectedTargets + target
                            },
                            label = { Text(UiFormatters.targetLabel(target)) },
                        )
                    }
                }

                if (candidate != null && candidate.isOvernight) {
                    Text(
                        text = "Khung giờ này sẽ vắt qua nửa đêm sang sáng hôm sau.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonoFocusThemeDefaults.statusColors.emerald,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = { candidate?.let(onSave) },
                enabled = candidate != null && candidate.isValid(),
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        },
    )
}
