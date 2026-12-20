package com.monofocus.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.DailyBlockCount
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.components.PlatformMonogram
import com.monofocus.ui.components.SectionCard
import com.monofocus.ui.components.StatusPill
import com.monofocus.ui.theme.MonoFocusThemeDefaults
import kotlin.math.roundToInt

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
    val layoutDirection = LocalLayoutDirection.current
    val dailyAverage = uiState.dailyAverage7d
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
            SectionCard(
                containerColor = statusColors.emeraldContainer,
                borderColor = statusColors.emeraldBorder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Thời gian tập trung ước tính",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = UiFormatters.formatSavedDuration(stats.estimatedSavedMinutes),
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                color = statusColors.emerald,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        StatusPill(
                            text = "7 ngày",
                            color = statusColors.emerald,
                            containerColor = statusColors.emerald.copy(alpha = 0.14f),
                            showDot = false,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "TB ${UiFormatters.formatDailyAverage(dailyAverage)} lượt/ngày",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = statusColors.emerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "$activeDays/7 ngày có chặn",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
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
                            text = "${UiFormatters.targetLabel(topTarget)} chiếm $sharePercent% · 7 ngày",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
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

        item(key = "chart_7d", contentType = "chart") {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Biểu đồ 7 ngày",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (stats.last7DaysCount > 0) {
                            Text(
                                text = "Chạm cột để xem",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    WeeklyBarChart(
                        dailyCounts = stats.dailyCounts,
                        last7DaysCount = stats.last7DaysCount,
                        dailyAverage = dailyAverage,
                    )
                }
            }
        }

        item(key = "breakdown_target", contentType = "breakdown") {
            BreakdownCard(
                title = "Phân bổ theo nền tảng (7 ngày)",
                entries = BlockTarget.entries.map { target ->
                    UiFormatters.targetLabel(target) to (stats.countsByTarget[target] ?: 0)
                },
                totalReference = stats.last7DaysCount,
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
                    totalReference = stats.last7DaysCount,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (stats.totalCount > 0) {
                    OutlinedButton(onClick = { confirmClear = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Xóa",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (uiState.recentEvents.isEmpty()) {
            item(key = "no_events", contentType = "empty") {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Chưa có lượt chặn nào được ghi nhận.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    SectionCard(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WeeklyBarChart(
    dailyCounts: List<DailyBlockCount>,
    last7DaysCount: Int,
    dailyAverage: Double,
) {
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val selectedBarColor = MaterialTheme.colorScheme.primary
    val todayColor = MonoFocusThemeDefaults.statusColors.emerald
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val avgLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)

    if (dailyCounts.isEmpty() || last7DaysCount <= 0) {
        Text(
            text = "Chưa có lượt chặn nào trong 7 ngày qua. Biểu đồ sẽ xuất hiện khi MonoFocus chặn nội dung đầu tiên.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    var selectedIndex by remember(dailyCounts) { mutableStateOf<Int?>(null) }
    val maxCount = (dailyCounts.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val peakIndex = remember(dailyCounts, maxCount) {
        dailyCounts.indexOfFirst { it.count == maxCount && it.count > 0 }
    }
    val chartDescription = remember(dailyCounts, last7DaysCount, dailyAverage, peakIndex) {
        val todayCount = dailyCounts.lastOrNull()?.count ?: 0
        val peakText = dailyCounts.getOrNull(peakIndex)?.let {
            "cao nhất ${it.count} lượt ngày ${UiFormatters.formatShortDateLabel(it.dateIso)}"
        } ?: ""
        "Biểu đồ 7 ngày: tổng $last7DaysCount lượt chặn, trung bình ${UiFormatters.formatDailyAverage(dailyAverage)} lượt mỗi ngày, hôm nay $todayCount lượt${if (peakText.isNotEmpty()) ", $peakText" else ""}."
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            dailyCounts.forEachIndexed { index, day ->
                val isToday = index == dailyCounts.lastIndex
                val isSelected = index == selectedIndex
                val isPeak = index == peakIndex
                val showValue = isSelected || (day.count > 0 && (isToday || isPeak))
                Text(
                    text = if (showValue) day.count.toString() else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = when {
                        isToday -> todayColor
                        isSelected -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .pointerInput(dailyCounts) {
                    detectTapGestures { offset ->
                        val slotCount = dailyCounts.size.coerceAtLeast(1)
                        val slotWidth = size.width.toFloat() / slotCount.toFloat()
                        if (slotWidth > 0f) {
                            val tappedIndex = (offset.x / slotWidth)
                                .toInt()
                                .coerceIn(0, dailyCounts.lastIndex)
                            selectedIndex = if (selectedIndex == tappedIndex) null else tappedIndex
                        }
                    }
                }
                .clearAndSetSemantics {
                    contentDescription = chartDescription
                },
        ) {
            val slotCount = dailyCounts.size.coerceAtLeast(1)
            val slotWidth = size.width / slotCount
            val barWidth = (slotWidth * 0.54f).coerceAtLeast(8.dp.toPx())
            val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            dailyCounts.forEachIndexed { index, day ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val isToday = index == dailyCounts.lastIndex
                val isSelected = index == selectedIndex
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
                        color = when {
                            isToday -> todayColor
                            isSelected -> selectedBarColor
                            else -> barColor
                        },
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                }
                if (isSelected) {
                    drawRoundRect(
                        color = if (isToday) todayColor else selectedBarColor,
                        topLeft = Offset(x - 1.5.dp.toPx(), 0f),
                        size = Size(barWidth + 3.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                        alpha = 0.25f,
                    )
                }
            }

            if (dailyAverage > 0.0) {
                val avgFraction = (dailyAverage / maxCount.toDouble()).toFloat().coerceIn(0f, 1f)
                val avgY = size.height - (size.height * avgFraction)
                drawLine(
                    color = avgLineColor,
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(6.dp.toPx(), 4.dp.toPx()),
                        phase = 0f,
                    ),
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            dailyCounts.forEachIndexed { index, day ->
                val isToday = index == dailyCounts.lastIndex
                val isSelected = index == selectedIndex
                Text(
                    text = if (isToday) "HN" else UiFormatters.formatShortDateLabel(day.dateIso),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = when {
                        isToday -> todayColor
                        isSelected -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(1.5.dp)
                        .background(avgLineColor, RoundedCornerShape(1.dp)),
                )
                Text(
                    text = "TB ${UiFormatters.formatDailyAverage(dailyAverage)}/ngày",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val selectedDay = selectedIndex?.let { dailyCounts.getOrNull(it) }
            if (selectedDay != null) {
                val dayText = if (selectedIndex == dailyCounts.lastIndex) {
                    "Hôm nay (${UiFormatters.formatShortDateLabel(selectedDay.dateIso)})"
                } else {
                    UiFormatters.formatShortDateLabel(selectedDay.dateIso)
                }
                Text(
                    text = "$dayText: ${selectedDay.count} lượt chặn",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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
private fun BlockEventRow(event: BlockEvent) {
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
                text = UiFormatters.formatEventTimestamp(event.timestampMillis),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
