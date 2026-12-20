package com.monofocus.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monofocus.core.model.DailyBlockCount
import com.monofocus.ui.MonoFocusUiState
import com.monofocus.ui.UiFormatters
import com.monofocus.ui.theme.MonoFocusRadii
import java.time.LocalDate

private val ink = Color(0xFF112622)
private val mint = Color(0xFF43E5A0)
private val muted = Color(0xFFB5CBC3)

@Composable
internal fun DailyOverview(
    state: MonoFocusUiState,
    selected: DailyBlockCount? = null,
    openStats: (() -> Unit)? = null,
    selectDay: (DailyBlockCount?) -> Unit = {},
) {
    val stats = state.stats
    val days = stats.dailyCounts
    val today = days.lastOrNull()
    val compact = openStats != null
    val day = if (compact) today else selected
    val date = day?.dateIso ?: today?.dateIso ?: LocalDate.now(stats.zoneId).toString()
    val title = when {
        !compact && day == null -> "7 ngày qua"
        date == today?.dateIso || compact -> "Hôm nay · ${UiFormatters.formatShortDateLabel(date)}"
        else -> "Ngày ${UiFormatters.formatShortDateLabel(date)}"
    }
    val count = if (compact) stats.todayCount else day?.count ?: stats.last7DaysCount
    val action = if (openStats == null) Modifier else Modifier.clickable(
        role = Role.Button, onClickLabel = "Mở thống kê chi tiết", onClick = openStats,
    )
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(MonoFocusRadii.Hero))
            .background(ink).then(action).padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleMedium)
            if (compact) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = mint)
            } else if (stats.last7DaysCount > 0) {
                TextButton(onClick = { selectDay(if (selected == null) today else null) }) {
                    Text(if (selected == null) "Hôm nay" else "7 ngày", color = mint)
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                count.toString(), Modifier.weight(1f, fill = false).alignByBaseline(), color = mint,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum", letterSpacing = (-1).sp,
                ),
            )
            Text("lượt chặn", Modifier.alignByBaseline(), color = Color.White, style = MaterialTheme.typography.bodyLarge)
        }
        if (stats.last7DaysCount > 0 && days.isNotEmpty()) {
            val peak = days.maxOf { it.count }.coerceAtLeast(1)
            val average = UiFormatters.formatDailyAverage(state.dailyAverage7d)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                days.forEach { entry ->
                    val active = day == entry
                    val label = UiFormatters.formatShortDateLabel(entry.dateIso)
                    val fraction by animateFloatAsState(entry.count.toFloat() / peak, label = "dailyCount")
                    val description = Modifier.semantics {
                        contentDescription = "Ngày $label, ${entry.count} lượt chặn"
                    }
                    val control = if (compact) {
                        Modifier.clearAndSetSemantics {}
                    } else {
                        Modifier
                            .selectable(active, role = Role.Button) { selectDay(if (active) null else entry) }
                            .then(description)
                    }
                    Column(Modifier.weight(1f).then(control), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!compact) {
                            Text(
                                entry.count.toString(),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                color = if (active) mint else Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                        Box(Modifier.padding(vertical = 5.dp).height(if (compact) 48.dp else 96.dp)
                            .width(18.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF233F37)),
                            contentAlignment = Alignment.BottomCenter) {
                            if (entry.count > 0) {
                                Box(Modifier.fillMaxWidth().fillMaxHeight(fraction.coerceAtLeast(0.07f))
                                    .clip(RoundedCornerShape(6.dp)).background(if (active) mint else Color(0xFF80B9A4)))
                            }
                        }
                        val weekday = runCatching { LocalDate.parse(entry.dateIso).dayOfWeek.value }.getOrDefault(1)
                        Text(if (weekday == 7) "CN" else "T${weekday + 1}",
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) mint else muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF335047))
            Text(
                if (compact) "${stats.last7DaysCount} lượt trong 7 ngày · TB $average/ngày"
                else "TB $average lượt/ngày · Chạm cột để lọc",
                Modifier.padding(top = 10.dp), color = muted, style = MaterialTheme.typography.bodySmall,
            )
        } else {
            Text("Biểu đồ 7 ngày sẽ hiện sau lượt chặn đầu tiên.",
                Modifier.padding(top = 6.dp), color = muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
