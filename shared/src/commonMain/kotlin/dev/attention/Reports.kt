package dev.attention

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun Screen.Insights(focus: () -> Unit) {
    var weekly by rememberSaveable { mutableStateOf(false) }
    val days = (now.day - if (weekly) 6 else 0)..now.day
    val totals = data.focusTotals(now)
    val sum = days.sumOf { totals[it] ?: 0L }
    Segments(listOf(t("Hôm nay", "Today"), t("7 ngày qua", "Last 7 days")), if (weekly) 1 else 0) {
        weekly = it == 1
    }
    Column(Modifier.fillMaxWidth().clip(GroupShape).background(if (weekly) paints.surface else paints.mint)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTitle(Glyph.Leaf, t("Thời gian tập trung", "Focus time"))
            Total((sum / 60_000L).toInt(), sum > 0)
            if (weekly) WeekChart(days, totals.mapValues { (it.value / 60_000).toInt() },
                small = totals.filterValues { it in 1..59_999 }.keys)
            else if (data.timer.phase == Phase.IDLE) {
                Row(Modifier.clip(SmallShape).clickable(role = Role.Button, onClick = focus)
                    .heightIn(min = 48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Symbol(Glyph.CirclePlay, 21.dp, paints.accent)
                    Text(if (sum == 0L) t("Bắt đầu phiên đầu tiên", "Start your first session")
                        else t("Tập trung thêm", "Focus again"),
                        style = MaterialTheme.typography.titleSmall, color = paints.accent)
                }
            }
        }
    }
    Usage(weekly, days)
    Budget()
}

@Composable
private fun MetricTitle(glyph: Glyph, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Symbol(glyph, 19.dp, paints.accent)
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Screen.Total(minutes: Int, positive: Boolean = false) {
    val text = if (minutes == 0 && positive) "<1" else minutes.toString()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text, Modifier.alignByBaseline(), style = MaterialTheme.typography.titleLarge,
            fontSize = 46.sp, lineHeight = 55.sp, letterSpacing = (-2).sp, color = paints.accent)
        Text(t("phút", "min"), Modifier.alignByBaseline(), style = MaterialTheme.typography.titleMedium, color = paints.accent)
    }
}

@Composable
private fun Screen.Usage(weekly: Boolean, days: IntRange) {
    val permission = access[Access.USAGE]
    val allowed = data.usage && (permission == Grant.GRANTED || (host.isIos && permission == Grant.MONITORING_FAILED))
    val selected = selected(Group.BUDGET)
    val apps = data.apps[Group.BUDGET]
    var usage by remember(allowed, now.day, apps) { mutableStateOf<Map<Int, Int>?>(null) }
    LaunchedEffect(allowed, now.day, apps) {
        while (allowed && !host.isIos && selected > 0) {
            usage = host.usageMinutes()
            delay(30_000)
        }
    }
    Section(t("Thời gian dùng ứng dụng", "App usage")) {
        Toggle(Glyph.ChartSpline, t("Thống kê sử dụng", "Usage tracking"),
            t("Chỉ tính các ứng dụng bạn chọn", "Only measure the apps you choose"), data.usage) { enabled ->
            change { copy(usage = enabled) }
        }
        if (data.usage) {
            Rule()
            when {
                !allowed -> Permission(Access.USAGE)
                selected == 0 -> GroupButton(Group.BUDGET)
                host.isIos -> Option(Glyph.ChartColumnIncreasing,
                    if (weekly) t("Xem báo cáo tuần", "View weekly report") else t("Xem báo cáo ngày", "View daily report"),
                    "Screen Time", action = { host.showReport(weekly) })
                else -> Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val measured = days.mapNotNull { usage?.get(it) }
                    when {
                        usage == null -> CircularProgressIndicator(Modifier.size(24.dp))
                        measured.isEmpty() -> Note(t("Chưa có dữ liệu trong khoảng này.", "No measurements for this period."))
                        else -> {
                            val total = measured.sum()
                            Total(total)
                            if (weekly) WeekChart(days, usage.orEmpty(), data.budgetMinutes)
                            else BudgetProgress(total)
                        }
                    }
                }
            }
        }
        if (data.usage && (!allowed || selected > 0)) {
            Rule()
            GroupButton(Group.BUDGET)
        }
    }
}

@Composable
private fun Screen.BudgetProgress(minutes: Int) {
    val limit = data.budgetMinutes
    val left = limit - minutes
    val ink = if (left <= 0) paints.warning else paints.accent
    LinearProgressIndicator(progress = { (minutes.toFloat() / limit).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape), color = ink, trackColor = paints.quiet)
    Note(when {
        left > 0 -> t("Còn $left phút trong hạn mức hôm nay.", "$left min left in today’s budget.")
        left < 0 -> t("Đã vượt hạn mức ${-left} phút.", "${-left} min over budget.")
        else -> t("Vừa hết hạn mức hôm nay.", "You reached today’s budget.")
    }, ink)
}

@Composable
private fun Screen.Budget() {
    var edit by rememberSaveable { mutableStateOf(false) }
    val limit = data.budgetMinutes
    Section(t("Hạn mức hằng ngày", "Daily budget")) {
        Option(Glyph.Hourglass, t("Hạn mức", "Budget"),
            t("Nhắc ở 80% và 100% khi bật thống kê", "Alerts at 80% and 100% with tracking on"),
            action = { edit = true }) {
            Text(t("$limit phút", "$limit min"), style = MaterialTheme.typography.titleSmall, color = paints.accent)
        }
        if (data.usage) {
            Rule()
            Permission(Access.NOTIFICATIONS)
        }
    }
    if (edit) {
        var value by rememberSaveable { mutableStateOf(limit.toString()) }
        Sheet(t("Hạn mức hằng ngày", "Daily budget"), { edit = false }) {
            val choices = listOf(30, 60, 90, 120)
            Segments(choices.map { it.toString() }, choices.indexOf(value.toIntOrNull())) {
                value = choices[it].toString()
            }
            Section { Minutes(Glyph.Hourglass, t("Hạn mức", "Budget"), value, 1..1440, 5) { value = it } }
            Note(t("Hạn mức dùng chung cho các ứng dụng đã chọn. Hết hạn mức chỉ có lời nhắc.",
                "The apps you choose share this budget. Reaching it triggers a reminder only."))
            Primary(t("Lưu hạn mức", "Save budget"), {
                change { copy(budgetMinutes = value.toInt()) }
                edit = false
            }, Modifier.fillMaxWidth(), enabled = value.toIntOrNull() in 1..1440)
        }
    }
}

internal fun chartCeiling(values: List<Int>, budget: Int?): Int {
    val high = maxOf(30, values.maxOrNull() ?: 0, budget ?: 0)
    val step = when {
        high <= 90 -> 15
        high <= 180 -> 30
        else -> 60
    }
    return (high + step - 1) / step * step
}

@Composable
private fun Screen.WeekChart(days: IntRange, values: Map<Int, Int>, budget: Int? = null, small: Set<Int> = emptySet()) {
    val names = if (data.language == "vi") listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        else listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    val ceiling = chartCeiling(days.mapNotNull { values[it] }, budget)
    var pick by rememberSaveable(days.last) { mutableIntStateOf(days.last) }
    val limit = paints.warning
    val none = t("Chưa có dữ liệu", "No data")
    val today = t("Hôm nay", "Today")
    fun dayName(day: Int) = if (day == days.last) today else names[(day + 3).mod(7)]
    fun length(day: Int) = values[day]?.let { n ->
        val text = if (day in small) "<1" else n.toString()
        t("$text phút", "$text min")
    } ?: none
    val description: (Int) -> String = { "${dayName(it)}, ${length(it)}" }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        if (maxWidth / LocalDensity.current.fontScale < 215.dp) {
            DayRows(days, values, budget, ceiling, names, small, pick, { pick = it }, description)
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.height(112.dp), verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End) {
                listOf(ceiling, ceiling / 2, 0).forEach { level ->
                    Text(level.toString(), style = MaterialTheme.typography.bodySmall, color = paints.secondary)
                }
            }
            Plot(days, values, budget, ceiling, names, small, pick, { pick = it }, description)
        }
    }
    Text("${dayName(pick)}  ·  ${length(pick)}", style = MaterialTheme.typography.titleSmall)
    if (budget != null) Note(t("Nét đứt là hạn mức $budget phút mỗi ngày.", "Dashed line shows the $budget min daily budget."), limit)
    if (days.any { it !in values }) Note(
        if (budget != null) t("Chấm tròn là ngày thiếu dữ liệu. Tổng chỉ gồm ngày đã đo.",
            "Dots mark missing data. Only measured days count toward the total.")
        else t("Chấm tròn là ngày chưa ghi nhận phiên.", "Dots mark days with no recorded focus."))
}

/** At large text sizes, put each day on a separate line with its value in minutes. */
@Composable
private fun DayRows(days: IntRange, values: Map<Int, Int>, budget: Int?, ceiling: Int,
                    names: List<String>, small: Set<Int>, pick: Int, choose: (Int) -> Unit,
                    describe: (Int) -> String) {
    // Scale from the actual text sizes. Android scales larger sp units less aggressively.
    val labelWidth = with(LocalDensity.current) { 13.sp.toDp() * 2.1f }
    val valueWidth = with(LocalDensity.current) { 14.sp.toDp() * 2.8f }
    val limit = paints.warning
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        days.forEach { day ->
            val value = values[day]
            val selected = day == pick
            val tone = if (budget != null && value != null && value >= budget) paints.sun else paints.accent
            Row(Modifier.fillMaxWidth().clip(SmallShape).then(if (selected) Modifier.background(paints.mint) else Modifier)
                .semantics { contentDescription = describe(day) }
                .selectable(selected, role = Role.RadioButton) { choose(day) }
                .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(names[(day + 3).mod(7)], Modifier.width(labelWidth).clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium)
                Box(Modifier.weight(1f).height(24.dp), contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.fillMaxWidth().height(7.dp).background(paints.quiet, CircleShape))
                    if (value == null) Box(Modifier.size(7.dp).background(paints.secondary, CircleShape))
                    else if (value > 0 || day in small) Box(Modifier.widthIn(min = 7.dp)
                        .fillMaxWidth(value.toFloat() / ceiling).height(7.dp).background(tone, CircleShape))
                    if (budget != null) Canvas(Modifier.fillMaxSize()) {
                        val x = size.width * budget / ceiling
                        drawLine(limit, Offset(x, 0f), Offset(x, size.height), 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())))
                    }
                }
                Box(Modifier.width(valueWidth), contentAlignment = Alignment.CenterEnd) {
                    Text(if (day in small) "<1" else value?.toString() ?: "–", Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun Plot(days: IntRange, values: Map<Int, Int>, budget: Int?, ceiling: Int,
                 names: List<String>, small: Set<Int>, pick: Int, choose: (Int) -> Unit,
                 describe: (Int) -> String) {
    val line = paints.stroke
    val limit = paints.warning
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            for (i in 0..2) {
                val y = size.height * i / 2
                drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            if (budget != null) {
                val y = size.height * (1f - budget.toFloat() / ceiling)
                drawLine(limit, Offset(0f, y), Offset(size.width, y), 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            days.forEach { day ->
                val value = values[day]
                val active = pick == day
                val label = describe(day)
                val tone = when {
                    budget != null && value != null && value >= budget -> paints.sun
                    active -> paints.accent
                    else -> paints.accent.copy(alpha = .56f)
                }
                Column(Modifier.weight(1f).clip(SmallShape)
                    .semantics { contentDescription = label }.selectable(active, role = Role.RadioButton) { choose(day) },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(96.dp), contentAlignment = Alignment.BottomCenter) {
                        if (value == null) Box(Modifier.size(6.dp).background(paints.secondary, CircleShape))
                        else Box(Modifier.width(20.dp).height(maxOf(if (day in small || value > 0) 6.dp else 3.dp, 96.dp * (value.toFloat() / ceiling)))
                            .background(tone, RoundedCornerShape(7.dp, 7.dp, 2.dp, 2.dp)))
                    }
                    Text(names[(day + 3).mod(7)], Modifier.padding(top = 10.dp, bottom = 3.dp).clearAndSetSemantics {},
                        color = if (active) paints.accent else paints.secondary, style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    Box(Modifier.size(5.dp).background(if (active) paints.sun else paints.surface, CircleShape))
                }
            }
        }
    }
}
