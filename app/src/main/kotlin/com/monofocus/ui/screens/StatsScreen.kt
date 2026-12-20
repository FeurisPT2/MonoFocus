package com.monofocus.ui.screens

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monofocus.core.data.repository.StatsAggregator
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.components.DailyOverview
import com.monofocus.ui.components.PlatformMonogram
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.components.StatusPill
import com.monofocus.ui.theme.MonoFocusThemeDefaults
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    uiState: MonoFocusUiState,
    onClearStats: () -> Unit,
    onExportStats: (Uri) -> Unit,
    onMessage: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            if (uri.scheme == ContentResolver.SCHEME_CONTENT) onExportStats(uri)
            else onMessage("Nơi lưu tệp CSV không hợp lệ.")
        }
    }
    StatsContent(
        uiState = uiState,
        onClearStats = onClearStats,
        onCreateCsv = {
            try {
                createCsv.launch("MonoFocus-${LocalDate.now()}.csv")
            } catch (_: RuntimeException) {
                onMessage("Không thể mở trình chọn nơi lưu tệp CSV.")
            }
        },
        contentPadding = contentPadding,
        modifier = modifier,
    )
}

@Composable
private fun StatsContent(
    uiState: MonoFocusUiState,
    onClearStats: () -> Unit,
    onCreateCsv: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val today = uiState.stats.dailyCounts.lastOrNull()?.dateIso
    var selectedDate by rememberSaveable(today) { mutableStateOf(today) }
    var logTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val stats = uiState.stats
    val selectedDay = stats.dailyCounts.firstOrNull { it.dateIso == selectedDate && stats.last7DaysCount > 0 }
    val period = selectedDay?.let { UiFormatters.formatShortDateLabel(it.dateIso) } ?: "7 ngày"
    val targets = selectedDay?.countsByTarget ?: stats.countsByTarget
    val mechanisms = selectedDay?.countsByMechanism ?: stats.countsByMechanism
    val periodCount = selectedDay?.count ?: stats.last7DaysCount
    val recentEvents = uiState.filteredRecentEvents(selectedDay?.dateIso, logTarget)
    val statusColors = MonoFocusThemeDefaults.statusColors
    val layoutDirection = LocalLayoutDirection.current
    val activeDays = uiState.activeDays7d
    val topTarget = uiState.topTarget7d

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
        item(key = "daily_chart") {
            DailyOverview(uiState, selected = selectedDay, selectDay = { selectedDate = it?.dateIso })
        }

        item(key = "breakdown_target", contentType = "breakdown") {
            BreakdownCard(
                title = "Theo nền tảng · $period",
                entries = BlockTarget.entries.map { target ->
                    UiFormatters.targetLabel(target) to (targets[target] ?: 0)
                },
                totalReference = periodCount,
            )
        }

        if (mechanisms.isNotEmpty()) {
            item(key = "breakdown_mechanism", contentType = "breakdown") {
                val mechEntries = BlockMechanism.entries
                    .mapNotNull { mech ->
                        val count = mechanisms[mech] ?: return@mapNotNull null
                        UiFormatters.mechanismLabel(mech) to count
                    }
                BreakdownCard(
                    title = "Theo cơ chế chặn · $period",
                    entries = mechEntries,
                    totalReference = periodCount,
                )
            }
        }

        if (stats.last7DaysCount > 0) item(key = "weekly_summary") {
            SectionCard {
                Text("Trong 7 ngày qua", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Ước tính tiết kiệm ${UiFormatters.formatSavedDuration(stats.estimatedSavedMinutes)}",
                    style = MaterialTheme.typography.titleLarge, color = statusColors.emerald,
                )
                Text(
                    "$activeDays ngày có lượt chặn · Tính ${StatsAggregator.DEFAULT_MINUTES_SAVED_PER_BLOCK} phút mỗi lượt",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (topTarget != null && stats.last7DaysCount > 0) {
            item(key = "insight_callout", contentType = "insight") {
                val topCount = stats.countsByTarget[topTarget] ?: 0
                val sharePercent = ((topCount.toFloat() / stats.last7DaysCount.toFloat()) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)
                SectionCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlatformMonogram(
                            target = topTarget,
                            isBlocked = true,
                            size = 28.dp,
                        )
                        Text(
                            text = "${UiFormatters.targetLabel(topTarget)} chiếm $sharePercent% trong 7 ngày",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "$topCount lượt",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        item(key = "recent_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedDay == null) "Nhật ký" else "Nhật ký · $period",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (stats.totalCount > 0) {
                            Text(
                                text = "Tổng ${stats.totalCount} lượt",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (stats.totalCount > 0) {
                        OutlinedButton(onClick = onCreateCsv) { Text("Xuất CSV") }
                        IconButton(onClick = { confirmClear = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Xóa toàn bộ thống kê",
                                tint = statusColors.crimson,
                            )
                        }
                    }
                }
                if (uiState.recentEvents.isNotEmpty()) {
                    Text(
                        text = "Hiện ${recentEvents.size} trong ${uiState.recentEvents.size} lượt gần nhất. CSV gồm toàn bộ lịch sử.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = logTarget == null,
                            onClick = { logTarget = null },
                            label = { Text("Tất cả") },
                        )
                        BlockTarget.entries.forEach { target ->
                            FilterChip(
                                selected = logTarget == target.name,
                                onClick = { logTarget = target.name.takeUnless { it == logTarget } },
                                label = { Text(UiFormatters.targetLabel(target)) },
                            )
                        }
                    }
                }
            }
        }

        if (recentEvents.isEmpty()) {
            item(key = "no_events", contentType = "empty") {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (uiState.recentEvents.isEmpty()) {
                            "Chưa có lượt chặn nào được ghi nhận."
                        } else {
                            "Không có lượt chặn nào khớp với bộ lọc trong nhật ký gần nhất."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(
                items = recentEvents,
                key = { it.id },
                contentType = { "block_event" },
            ) { event ->
                BlockEventRow(event = event, zoneId = stats.zoneId)
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Xóa toàn bộ thống kê?") },
            text = { Text("Tất cả lượt chặn trên thiết bị sẽ bị xóa vĩnh viễn, kể cả những lượt ngoài bộ lọc. Lịch trình và cài đặt được giữ nguyên.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        selectedDate = today
                        logTarget = null
                        onClearStats()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = statusColors.crimson),
                ) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Hủy")
                }
            },
        )
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    entries: List<Pair<String, Int>>,
    totalReference: Int,
) {
    val safeDenominator = totalReference.coerceAtLeast(1)
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            entries.forEach { (label, count) ->
                val fraction = if (totalReference > 0) {
                    (count.toFloat() / safeDenominator.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                        Text(
                            text = "$percent% · $count",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = if (count > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockEventRow(event: BlockEvent, zoneId: ZoneId) {
    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformMonogram(
                target = event.target,
                isBlocked = true,
                size = 28.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = UiFormatters.targetLabel(event.target),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = UiFormatters.mechanismLabel(event.mechanism),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        showDot = false,
                    )
                    Text(
                        text = event.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            Text(
                text = UiFormatters.formatEventTimestamp(event.timestampMillis, zoneId),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
