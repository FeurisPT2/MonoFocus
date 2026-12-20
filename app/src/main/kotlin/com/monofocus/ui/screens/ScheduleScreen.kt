package com.monofocus.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import com.monofocus.core.policy.ScheduleEvaluator
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.components.StatusPill
import com.monofocus.ui.components.WeekdayDotStrip
import com.monofocus.ui.theme.MonoFocusRadii
import com.monofocus.ui.theme.MonoFocusThemeDefaults
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private val WEEKDAYS_ONLY: Set<Weekday> = setOf(
    Weekday.MONDAY,
    Weekday.TUESDAY,
    Weekday.WEDNESDAY,
    Weekday.THURSDAY,
    Weekday.FRIDAY,
)

private val WEEKEND_ONLY: Set<Weekday> = setOf(
    Weekday.SATURDAY,
    Weekday.SUNDAY,
)

private data class SchedulePreset(
    val shortLabel: String,
    val ruleName: String,
    val startMinute: Int,
    val endMinute: Int,
    val days: Set<Weekday>,
)

private val SCHEDULE_PRESETS = listOf(
    SchedulePreset(
        shortLabel = "Giờ làm 08:00–17:30",
        ruleName = "Giờ làm việc",
        startMinute = 8 * 60,
        endMinute = 17 * 60 + 30,
        days = WEEKDAYS_ONLY,
    ),
    SchedulePreset(
        shortLabel = "Chặn đêm 22:00–07:00",
        ruleName = "Chặn đêm",
        startMinute = 22 * 60,
        endMinute = 7 * 60,
        days = Weekday.ALL,
    ),
    SchedulePreset(
        shortLabel = "Học tối 19:00–22:00",
        ruleName = "Học buổi tối",
        startMinute = 19 * 60,
        endMinute = 22 * 60,
        days = Weekday.ALL,
    ),
)

@OptIn(ExperimentalLayoutApi::class)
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
    val statusColors = MonoFocusThemeDefaults.statusColors
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current

    var editingRule by remember { mutableStateOf<ScheduleRule?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDeleteRule by remember { mutableStateOf<ScheduleRule?>(null) }

    val currentDateTime by produceState(initialValue = LocalDateTime.now()) {
        while (true) {
            delay(30_000L)
            value = LocalDateTime.now()
        }
    }
    val currentDay = Weekday.fromJavaDayOfWeek(currentDateTime.dayOfWeek)
    val currentMinuteOfDay = currentDateTime.hour * 60 + currentDateTime.minute
    val enabledRuleCount = uiState.config.schedules.count { it.enabled }
    val runningRuleCount = uiState.config.schedules.count { rule ->
        ScheduleEvaluator.isRuleActiveAt(rule, currentDay, currentMinuteOfDay)
    }
    val anyRuleActiveNow = runningRuleCount > 0

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "schedule_status_banner", contentType = "status_banner") {
                SectionCard(
                    containerColor = if (anyRuleActiveNow) {
                        statusColors.emeraldContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    borderColor = if (anyRuleActiveNow) {
                        statusColors.emeraldBorder
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = when {
                                    anyRuleActiveNow -> "$runningRuleCount quy tắc đang chạy"
                                    enabledRuleCount > 0 -> "$enabledRuleCount quy tắc đang bật"
                                    else -> "Chưa có quy tắc nào đang bật"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (anyRuleActiveNow) {
                                    statusColors.emerald
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            val nextLabel = uiState.nextTransitionLabel
                            Text(
                                text = when {
                                    !nextLabel.isNullOrBlank() -> "Chuyển tiếp theo: $nextLabel"
                                    enabledRuleCount == 0 -> "Bật hoặc thêm lịch để chặn tự động theo khung giờ."
                                    else -> "Lịch sẽ tự kích hoạt theo đúng ngày đã chọn."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StatusPill(
                            text = when {
                                anyRuleActiveNow -> "Đang chặn"
                                enabledRuleCount > 0 -> "Chờ giờ"
                                else -> "Trống"
                            },
                            color = if (anyRuleActiveNow) statusColors.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            containerColor = if (anyRuleActiveNow) {
                                statusColors.emerald.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            showDot = anyRuleActiveNow,
                        )
                    }
                }
            }

            if (!uiState.engineStatus.exactAlarmAllowed) {
                item(key = "exact_alarm_banner", contentType = "warning") {
                    SectionCard(
                        containerColor = statusColors.amberContainer,
                        borderColor = statusColors.amberBorder,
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
                                    modifier = Modifier.size(20.dp),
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
                    SectionCard(contentPadding = PaddingValues(20.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Chưa có lịch trình nào",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Thêm khung giờ chặn tự động (hỗ trợ vắt qua nửa đêm) hoặc chọn mẫu nhanh bên dưới.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SCHEDULE_PRESETS.forEach { preset ->
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpsertRule(
                                                ScheduleRule(
                                                    name = preset.ruleName,
                                                    startMinuteOfDay = preset.startMinute,
                                                    endMinuteOfDay = preset.endMinute,
                                                    days = preset.days,
                                                    targets = BlockTarget.entries.toSet(),
                                                ),
                                            )
                                        },
                                    ) {
                                        Text(
                                            text = preset.shortLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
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
                    val isActiveNow = ScheduleEvaluator.isRuleActiveAt(rule, currentDay, currentMinuteOfDay)
                    ScheduleRuleCard(
                        rule = rule,
                        isActiveNow = isActiveNow,
                        onToggle = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRule(rule.id, enabled)
                        },
                        onEdit = {
                            editingRule = rule
                            showEditor = true
                        },
                        onRequestDelete = {
                            pendingDeleteRule = rule
                        },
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
                    end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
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

    pendingDeleteRule?.let { targetRule ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRule = null },
            title = { Text("Xóa lịch trình?") },
            text = {
                Text(
                    text = "Bạn có chắc muốn xóa quy tắc \"${targetRule.name}\" (${UiFormatters.formatMinuteOfDay(targetRule.startMinuteOfDay)}–${UiFormatters.formatMinuteOfDay(targetRule.endMinuteOfDay)})?",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteRule = null
                        onDeleteRule(targetRule.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusColors.crimson,
                    ),
                ) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRule = null }) {
                    Text("Hủy")
                }
            },
        )
    }
}

@Composable
private fun ScheduleRuleCard(
    rule: ScheduleRule,
    isActiveNow: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val borderColor by animateColorAsState(
        targetValue = if (isActiveNow) statusColors.emeraldBorder else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(220),
        label = "schedule_card_border",
    )
    val durationText = UiFormatters.formatSavedDuration(UiFormatters.ruleDurationMinutes(rule))

    Card(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MonoFocusRadii.Card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isActiveNow) {
                            StatusPill(
                                text = "Đang chạy",
                                color = statusColors.emerald,
                                containerColor = statusColors.emeraldContainer,
                            )
                        }
                        if (rule.isOvernight) {
                            StatusPill(
                                text = "Qua đêm",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                showDot = false,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${UiFormatters.formatMinuteOfDay(rule.startMinuteOfDay)} – ${UiFormatters.formatMinuteOfDay(rule.endMinuteOfDay)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                        StatusPill(
                            text = durationText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            showDot = false,
                        )
                    }
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.semantics {
                        contentDescription = if (rule.enabled) {
                            "Lịch ${rule.name} đang bật"
                        } else {
                            "Lịch ${rule.name} đang tắt"
                        }
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WeekdayDotStrip(days = rule.days)
                    Text(
                        text = rule.targets.joinToString(" · ") { UiFormatters.targetLabel(it) }
                            .ifEmpty { "Chưa chọn nền tảng" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRequestDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Xóa ${rule.name}",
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
    val draftKey = initial?.id ?: -1L
    var name by rememberSaveable(draftKey) { mutableStateOf(initial?.name ?: "Giờ tập trung") }
    var startMinute by rememberSaveable(draftKey) { mutableIntStateOf(initial?.startMinuteOfDay ?: 8 * 60) }
    var endMinute by rememberSaveable(draftKey) { mutableIntStateOf(initial?.endMinuteOfDay ?: 17 * 60 + 30) }
    var dayMask by rememberSaveable(draftKey) {
        mutableIntStateOf(encodeWeekdayMask(initial?.days ?: WEEKDAYS_ONLY))
    }
    var targetMask by rememberSaveable(draftKey) {
        mutableIntStateOf(encodeTargetMask(initial?.targets ?: BlockTarget.entries.toSet()))
    }
    var pickerTarget by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedDays = decodeWeekdayMask(dayMask)
    val selectedTargets = decodeTargetMask(targetMask)
    val statusColors = MonoFocusThemeDefaults.statusColors

    val candidate = ScheduleRule(
        id = initial?.id ?: 0L,
        name = name.trim().ifEmpty { "Lịch trình" },
        startMinuteOfDay = startMinute,
        endMinuteOfDay = endMinute,
        days = selectedDays,
        targets = selectedTargets,
        enabled = initial?.enabled ?: true,
    )
    val validationHint = when {
        startMinute == endMinute -> "Giờ bắt đầu và kết thúc phải khác nhau."
        selectedDays.isEmpty() -> "Hãy chọn ít nhất 1 ngày áp dụng."
        selectedTargets.isEmpty() -> "Hãy chọn ít nhất 1 nền tảng áp dụng."
        else -> null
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

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Mẫu nhanh",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SCHEDULE_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = startMinute == preset.startMinute &&
                                    endMinute == preset.endMinute &&
                                    selectedDays == preset.days,
                                onClick = {
                                    if (initial == null) {
                                        name = preset.ruleName
                                    }
                                    startMinute = preset.startMinute
                                    endMinute = preset.endMinute
                                    dayMask = encodeWeekdayMask(preset.days)
                                },
                                label = {
                                    Text(
                                        text = preset.shortLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Khung giờ (24h)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TimeSelectorCard(
                            label = "Bắt đầu",
                            minuteOfDay = startMinute,
                            onClick = { pickerTarget = "start" },
                            modifier = Modifier.weight(1f),
                        )
                        TimeSelectorCard(
                            label = "Kết thúc",
                            minuteOfDay = endMinute,
                            onClick = { pickerTarget = "end" },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusPill(
                            text = if (startMinute == endMinute) {
                                "0p"
                            } else {
                                "Thời lượng ${UiFormatters.formatSavedDuration(UiFormatters.ruleDurationMinutes(candidate))}"
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            showDot = false,
                        )
                        if (candidate.isOvernight) {
                            StatusPill(
                                text = "Qua đêm",
                                color = statusColors.emerald,
                                containerColor = statusColors.emeraldContainer,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ngày áp dụng",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = selectedDays == WEEKDAYS_ONLY,
                            onClick = { dayMask = encodeWeekdayMask(WEEKDAYS_ONLY) },
                            label = { Text("T2–T6", maxLines = 1) },
                        )
                        FilterChip(
                            selected = selectedDays == WEEKEND_ONLY,
                            onClick = { dayMask = encodeWeekdayMask(WEEKEND_ONLY) },
                            label = { Text("Cuối tuần", maxLines = 1) },
                        )
                        FilterChip(
                            selected = selectedDays == Weekday.ALL,
                            onClick = { dayMask = encodeWeekdayMask(Weekday.ALL) },
                            label = { Text("Mỗi ngày", maxLines = 1) },
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Weekday.entries.forEach { day ->
                            val selected = day in selectedDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) selectedDays - day else selectedDays + day
                                    dayMask = encodeWeekdayMask(updated)
                                },
                                label = { Text(UiFormatters.weekdayShortLabel(day)) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Nền tảng áp dụng",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        BlockTarget.entries.forEach { target ->
                            val selected = target in selectedTargets
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) selectedTargets - target else selectedTargets + target
                                    targetMask = encodeTargetMask(updated)
                                },
                                label = { Text(UiFormatters.targetLabel(target)) },
                            )
                        }
                    }
                }

                if (validationHint != null) {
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
                            text = validationHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColors.amber,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(candidate) },
                enabled = candidate.isValid(),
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

    pickerTarget?.let { target ->
        val isStart = target == "start"
        val initialMinute = if (isStart) startMinute else endMinute
        TimePickerModalDialog(
            title = if (isStart) "Chọn giờ bắt đầu" else "Chọn giờ kết thúc",
            initialMinuteOfDay = initialMinute,
            onConfirm = { pickedMinute ->
                if (isStart) {
                    startMinute = pickedMinute
                } else {
                    endMinute = pickedMinute
                }
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null },
        )
    }
}

@Composable
private fun TimeSelectorCard(
    label: String,
    minuteOfDay: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(MonoFocusRadii.Inner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = UiFormatters.formatMinuteOfDay(minuteOfDay),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModalDialog(
    title: String,
    initialMinuteOfDay: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val clamped = initialMinuteOfDay.coerceIn(0, 1439)
    val timePickerState = rememberTimePickerState(
        initialHour = clamped / 60,
        initialMinute = clamped % 60,
        is24Hour = true,
    )
    var useKeyboardInput by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (useKeyboardInput) {
                    TimeInput(state = timePickerState)
                } else {
                    TimePicker(state = timePickerState)
                }
                TextButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                    Text(if (useKeyboardInput) "Chuyển sang đồng hồ" else "Nhập bằng bàn phím")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(timePickerState.hour * 60 + timePickerState.minute)
                },
            ) {
                Text("Chọn")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        },
    )
}

private fun encodeWeekdayMask(days: Set<Weekday>): Int =
    days.fold(0) { mask, day -> mask or (1 shl day.ordinal) }

private fun decodeWeekdayMask(mask: Int): Set<Weekday> =
    Weekday.entries.filterTo(linkedSetOf()) { day -> (mask and (1 shl day.ordinal)) != 0 }

private fun encodeTargetMask(targets: Set<BlockTarget>): Int =
    targets.fold(0) { mask, target -> mask or (1 shl target.ordinal) }

private fun decodeTargetMask(mask: Int): Set<BlockTarget> =
    BlockTarget.entries.filterTo(linkedSetOf()) { target -> (mask and (1 shl target.ordinal)) != 0 }
