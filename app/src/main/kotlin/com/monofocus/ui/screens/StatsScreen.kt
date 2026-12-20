package com.monofocus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.DailyBlockCount
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.theme.MonoFocusThemeDefaults

@Composable
fun StatsScreen(
    uiState: MonoFocusUiState,
    onClearStats: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var confirmClear by remember { mutableStateOf(false) }
    val stats = uiState.stats
    val statusColors = MonoFocusThemeDefaults.statusColors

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
        item(key = "kpi_row", contentType = "kpi") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KpiTile(label = "Hôm nay", value = stats.todayCount.toString(), modifier = Modifier.weight(1f))
                KpiTile(label = "7 ngày", value = stats.last7DaysCount.toString(), modifier = Modifier.weight(1f))
                KpiTile(label = "Tất cả", value = stats.totalCount.toString(), modifier = Modifier.weight(1f))
            }
        }

        item(key = "saved_time", contentType = "banner") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = statusColors.emeraldContainer),
                border = BorderStroke(1.dp, statusColors.emerald.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Thời gian tập trung ước tính",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = UiFormatters.formatSavedDuration(stats.estimatedSavedMinutes),
                            style = MaterialTheme.typography.titleLarge,
                            color = statusColors.emerald,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "7 ngày gần nhất",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColors.emerald,
                    )
                }
            }
        }

        item(key = "chart_7d", contentType = "chart") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Biểu đồ 7 ngày",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    WeeklyBarChart(dailyCounts = stats.dailyCounts)
                }
            }
        }

        item(key = "breakdown_target", contentType = "breakdown") {
            BreakdownCard(
                title = "Phân bổ theo nền tảng (7 ngày)",
                entries = BlockTarget.entries.map { target ->
                    UiFormatters.targetLabel(target) to (stats.countsByTarget[target] ?: 0)
                },
                maxReference = stats.last7DaysCount.coerceAtLeast(1),
            )
        }

        if (stats.countsByMechanism.isNotEmpty()) {
            item(key = "breakdown_mechanism", contentType = "breakdown") {
                val mechEntries = BlockMechanism.entries
                    .mapNotNull { mech ->
                        val count = stats.countsByMechanism[mech] ?: return@mapNotNull null
                        UiFormatters.mechanismLabel(mech) to count
                    }
                BreakdownCard(
                    title = "Phân bổ theo cơ chế chặn (7 ngày)",
                    entries = mechEntries,
                    maxReference = stats.last7DaysCount.coerceAtLeast(1),
                )
            }
        }

        item(key = "recent_header", contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nhật ký gần nhất",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (uiState.recentEvents.isNotEmpty()) {
                    OutlinedButton(onClick = { confirmClear = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Xóa")
                    }
                }
            }
        }

        if (uiState.recentEvents.isEmpty()) {
            item(key = "no_events", contentType = "empty") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Chưa có lượt chặn nào được ghi nhận.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(
                items = uiState.recentEvents,
                key = { it.id },
                contentType = { "block_event" },
            ) { event ->
                BlockEventRow(event = event)
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Xóa toàn bộ thống kê?") },
            text = { Text("Nhật ký lượt chặn sẽ bị xóa vĩnh viễn khỏi thiết bị.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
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
private fun KpiTile(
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
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeeklyBarChart(dailyCounts: List<DailyBlockCount>) {
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    val todayColor = MonoFocusThemeDefaults.statusColors.emerald
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val maxCount = (dailyCounts.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)

    if (dailyCounts.isEmpty()) {
        Text(
            text = "Chưa có dữ liệu 7 ngày.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            dailyCounts.forEach { day ->
                Text(
                    text = day.count.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        ) {
            val slotCount = dailyCounts.size.coerceAtLeast(1)
            val slotWidth = size.width / slotCount
            val barWidth = (slotWidth * 0.54f).coerceAtLeast(8.dp.toPx())
            val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            dailyCounts.forEachIndexed { index, day ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner,
                )
                val fraction = day.count.toFloat() / maxCount.toFloat()
                val barHeight = (size.height * fraction).coerceAtLeast(
                    if (day.count > 0) 6.dp.toPx() else 0f,
                )
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = if (index == dailyCounts.lastIndex) todayColor else barColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            dailyCounts.forEach { day ->
                Text(
                    text = UiFormatters.formatShortDateLabel(day.dateIso),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    entries: List<Pair<String, Int>>,
    maxReference: Int,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            entries.forEach { (label, count) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (count.toFloat() / maxReference.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockEventRow(event: BlockEvent) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = UiFormatters.targetLabel(event.target),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${UiFormatters.mechanismLabel(event.mechanism)} · ${event.packageName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = UiFormatters.formatEventTimestamp(event.timestampMillis),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
