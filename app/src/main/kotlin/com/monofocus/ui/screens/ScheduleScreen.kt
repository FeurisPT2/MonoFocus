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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.components.StatusPill
import com.monofocus.ui.components.ToggleSettingRow
import com.monofocus.ui.components.WeekdayDotStrip
import com.monofocus.ui.theme.MonoFocusRadii
import com.monofocus.ui.theme.MonoFocusThemeDefaults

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
    onUpsertRule: (ScheduleRule, Boolean) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val statusColors = MonoFocusThemeDefaults.statusColors
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current

    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var presetIndex by rememberSaveable { mutableIntStateOf(-1) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val enabledRuleCount = uiState.config.schedules.count { it.enabled }
    val runningRuleCount = uiState.runningRuleIds.size
    val anyRuleActiveNow = runningRuleCount > 0
    val missing = uiState.targetStatuses.filterValues { it.hasUnconfiguredSchedule }.keys
    val configured = uiState.config.targetModes.filterValues { it == BlockMode.SCHEDULED }.keys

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
            if (uiState.config.schedules.isNotEmpty()) {
                item(key = "schedule_status_banner") {
                    Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            when {
                                !uiState.config.masterEnabled -> "Bảo vệ đang tắt"
                                anyRuleActiveNow -> "$runningRuleCount lịch đang chạy"
                                enabledRuleCount > 0 -> "$enabledRuleCount lịch đang bật"
                                else -> "Tất cả lịch đang tắt"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (anyRuleActiveNow && uiState.config.masterEnabled) statusColors.emerald
                                else MaterialTheme.colorScheme.onSurface,
                        )
                        val next = uiState.nextTransitionLabel
                        Text(
                            when {
                                !uiState.config.masterEnabled -> "Bật lại ở mục Bảo vệ để áp dụng lịch."
                                configured.isEmpty() -> "Chọn chế độ Lịch cho nền tảng bạn muốn chặn."
                                enabledRuleCount == 0 -> "Bật một lịch bên dưới để chặn tự động."
                                !next.isNullOrBlank() -> "Thay đổi tiếp theo · $next"
                                else -> "Lịch tự áp dụng vào những ngày đã chọn."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (missing.isNotEmpty()) {
                item(key = "missing_rules") {
                    SectionCard(containerColor = statusColors.amberContainer, borderColor = statusColors.amberBorder) {
                        Text(
                            "Chưa có lịch đang bật cho ${missing.joinToString { UiFormatters.targetLabel(it) }}. " +
                                "Ngoài phiên tập trung, các nền tảng này được phép sử dụng.",
                            color = statusColors.amber, style = MaterialTheme.typography.bodyMedium,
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
                                    text = "Chưa có quyền báo thức chính xác",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = statusColors.amber,
                                )
                            }
                            Text(
                                text = "Android 14/15 có thể trì hoãn chuyển lịch nếu thiếu quyền. Hiện đang dùng chế độ fallback an toàn.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedButton(onClick = onRequestExactAlarmPermission) {
                                Text("Cho phép báo thức chính xác")
                            }
                        }
                    }
                }
            }

            if (uiState.config.schedules.isEmpty()) {
                item(key = "empty_state", contentType = "empty") {
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Lên lịch đầu tiên", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Chọn một mẫu để chỉnh giờ và nền tảng, hoặc nhấn Thêm lịch để tự đặt.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SCHEDULE_PRESETS.forEachIndexed { index, preset ->
                            Card(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    presetIndex = index
                                    editingId = 0L
                                },
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(preset.ruleName, style = MaterialTheme.typography.titleMedium)
                                        Text(if (preset.days == WEEKDAYS_ONLY) "Thứ hai đến thứ sáu" else "Mỗi ngày",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        "${UiFormatters.formatMinuteOfDay(preset.startMinute)} – ${UiFormatters.formatMinuteOfDay(preset.endMinute)}",
                                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                                    )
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
                    val isActiveNow = rule.id in uiState.runningRuleIds
                    ScheduleRuleCard(
                        rule = rule,
                        isActiveNow = isActiveNow,
                        unused = rule.targets - configured,
                        onToggle = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRule(rule.id, enabled)
                        },
                        onEdit = {
                            presetIndex = -1
                            editingId = rule.id
                        },
                        onRequestDelete = {
                            pendingDeleteId = rule.id
                        },
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("Thêm lịch") },
            onClick = {
                presetIndex = -1
                editingId = 0L
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
        )
    }

    editingId?.let { id ->
        val initial = if (id == 0L) SCHEDULE_PRESETS.getOrNull(presetIndex)?.let {
            ScheduleRule(0, it.ruleName, it.startMinute, it.endMinute, it.days, BlockTarget.entries.toSet())
        } else uiState.config.schedules.firstOrNull { it.id == id } ?: return@let
        ScheduleEditorDialog(
            initial = initial,
            configured = configured,
            onSave = { rule, apply ->
                onUpsertRule(rule, apply)
                editingId = null
            },
            onDismiss = { editingId = null },
        )
    }

    uiState.config.schedules.firstOrNull { it.id == pendingDeleteId }?.let { targetRule ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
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
                        pendingDeleteId = null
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
                TextButton(onClick = { pendingDeleteId = null }) {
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
    unused: Set<BlockTarget>,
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
                    Text(rule.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${UiFormatters.formatMinuteOfDay(rule.startMinuteOfDay)} – ${UiFormatters.formatMinuteOfDay(rule.endMinuteOfDay)}",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isActiveNow) statusColors.emerald else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        listOfNotNull(
                            if (isActiveNow) "Đang chạy" else null,
                            durationText,
                            if (rule.isOvernight) "Qua đêm" else null,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
            if (rule.enabled && unused.isNotEmpty()) {
                Text(
                    "Chưa dùng Lịch · ${unused.joinToString { UiFormatters.targetLabel(it) }}. Chạm để chỉnh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.amber,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
    initial: ScheduleRule?,
    configured: Set<BlockTarget>,
    onSave: (ScheduleRule, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val draftKey = initial?.id ?: -1L
    var apply by rememberSaveable(draftKey) { mutableStateOf(false) }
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
        title = { Text(if (draftKey <= 0L) "Tạo lịch trình" else "Sửa lịch trình") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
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
                                    if (draftKey <= 0L) {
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

                val unused = selectedTargets - configured
                if (candidate.enabled && unused.isNotEmpty()) {
                    ToggleSettingRow(
                        title = "Chuyển sang chế độ Lịch khi lưu",
                        subtitle = "${unused.joinToString { UiFormatters.targetLabel(it) }} sẽ chỉ bị chặn trong các khung giờ đã chọn. Nếu bỏ chọn, chế độ cũ vẫn giữ nguyên.",
                        checked = apply,
                        onCheckedChange = { apply = it },
                    )
                } else if (!candidate.enabled) {
                    Text("Lịch này đang tắt. Bật công tắc sau khi lưu để áp dụng.")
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
                onClick = { onSave(candidate, apply && candidate.enabled && !configured.containsAll(selectedTargets)) },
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
