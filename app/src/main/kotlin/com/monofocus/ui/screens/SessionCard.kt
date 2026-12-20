package com.monofocus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.TimedSession
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.theme.MonoFocusThemeDefaults
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private val SESSION_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun SessionCard(
    session: TimedSession?,
    ready: Set<BlockTarget>,
    onStart: (Boolean, Int, Set<BlockTarget>) -> Unit,
    onFinish: () -> Unit,
    onOpenEngine: () -> Unit,
) {
    var creating by rememberSaveable { mutableStateOf<Boolean?>(null) }
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (session == null) {
                Text("Phiên hẹn giờ", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { creating = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) { Text("Tập trung", textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                    OutlinedButton(
                        onClick = { creating = false },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) { Text("Tạm nghỉ", textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                }
            } else {
                val remaining by produceState(session.endsAtMillis - System.currentTimeMillis(), session) {
                    while (true) {
                        value = (session.endsAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                        if (value == 0L) break
                        delay(minOf(1_000L, value))
                    }
                }
                val seconds = (remaining.coerceAtLeast(0L) + 999) / 1_000
                val until = Instant.ofEpochMilli(session.endsAtMillis).atZone(ZoneId.systemDefault())
                    .format(SESSION_TIME_FORMATTER)
                val durationMs = (session.endsAtMillis - session.startedAtMillis).coerceAtLeast(1L)
                val statusColors = MonoFocusThemeDefaults.statusColors
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (session.block) "Tập trung đến $until" else "Nghỉ đến $until",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "%02d:%02d".format(seconds / 60, seconds % 60),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (session.block) MaterialTheme.colorScheme.primary else statusColors.amber,
                    )
                }
                LinearProgressIndicator(
                    progress = { (1f - remaining.toFloat() / durationMs).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (session.block) statusColors.emerald else statusColors.amber,
                )
                Text(
                    session.targets.joinToString(" · ") { UiFormatters.targetLabel(it) },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onFinish, modifier = Modifier.align(Alignment.End)) { Text("Kết thúc sớm") }
            }
        }
    }

    creating?.let { block ->
        SessionDialog(
            block, ready, onDismiss = { creating = null },
            onConfirm = { minutes, targets ->
                creating = null
                onStart(block, minutes, targets)
            },
            onOpenEngine = {
                creating = null
                onOpenEngine()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionDialog(
    block: Boolean,
    ready: Set<BlockTarget>,
    onDismiss: () -> Unit,
    onConfirm: (Int, Set<BlockTarget>) -> Unit,
    onOpenEngine: () -> Unit,
) {
    val durations = if (block) listOf(15, 25, 45, 60, 90, 120) else listOf(5, 10, 15, 30, 60)
    var minutes by rememberSaveable { mutableIntStateOf(if (block) 25 else 5) }
    var mask by rememberSaveable { mutableIntStateOf((1 shl BlockTarget.entries.size) - 1) }
    val selected = BlockTarget.entries.filterTo(mutableSetOf()) { (mask and (1 shl it.ordinal)) != 0 }
    val missing = if (block) selected - ready else emptySet()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (block) "Phiên tập trung" else "Tạm nghỉ") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (block) "Chặn các nền tảng đã chọn trong suốt phiên, kể cả ngoài lịch."
                    else "Cho phép dùng các nền tảng đã chọn trong giờ nghỉ.",
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    durations.forEach { length ->
                        FilterChip(minutes == length, { minutes = length }, label = { Text("$length phút") })
                    }
                }
                Text("Nền tảng", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockTarget.entries.forEach { target ->
                        FilterChip(
                            selected = target in selected,
                            onClick = { mask = mask xor (1 shl target.ordinal) },
                            label = { Text(UiFormatters.targetLabel(target)) },
                        )
                    }
                }
                if (missing.isNotEmpty()) {
                    Text(
                        "Cần bật lớp chặn cho ${missing.joinToString { UiFormatters.targetLabel(it) }}.",
                        color = MonoFocusThemeDefaults.statusColors.amber,
                    )
                    TextButton(onClick = onOpenEngine) { Text("Mở cài đặt bảo vệ") }
                }
                Text(
                    "Hết giờ, MonoFocus tự áp dụng lại chế độ và lịch hiện tại.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(minutes, selected) }, enabled = selected.isNotEmpty() && missing.isEmpty()) {
                Text("Bắt đầu")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
    )
}
