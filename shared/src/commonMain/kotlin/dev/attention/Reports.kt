package dev.attention

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun Screen.Insights() {
    var weekly by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    val usageAccess = access[Access.USAGE]
    // Screen Time can still render an authorized report when activity scheduling fails.
    val allowed = data.usage && (usageAccess == Grant.GRANTED ||
        (host.isIos && usageAccess == Grant.MONITORING_FAILED))
    val days = (now.day - if (weekly) 6 else 0)..now.day
    val totals = data.focusTotals(now)
    var usage by remember(allowed, now.day, data.apps[Group.BUDGET]) { mutableStateOf(emptyMap<Int, Int>()) }
    LaunchedEffect(allowed, now.day, data.apps[Group.BUDGET]) {
        while (allowed && !host.isIos && data.apps[Group.BUDGET].orEmpty().isNotEmpty()) {
            usage = host.usageMinutes()
            delay(30_000)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilterChip(!weekly, { weekly = false }, label = { Text(t("Hôm nay", "Today")) })
        FilterChip(weekly, { weekly = true }, label = { Text(t("7 ngày qua", "Last 7 days")) })
    }
    Panel {
        Heading(t("Thời gian tập trung", "Focus time"))
        val minutes = days.sumOf { totals[it] ?: 0L } / 60_000L
        Text("$minutes " + t("phút", "min"), color = Teal, fontSize = 32.sp, fontFamily = FontFamily.Serif)
        if (weekly) Chart(days, totals.mapValues { (it.value/60_000).toInt() })
    }
    Panel {
        Heading(t("Thời gian sử dụng", "App usage"))
        if (!allowed) {
            Note(t("Bật thống kê và cấp quyền để xem thời gian sử dụng.",
                "Turn on usage tracking and grant access to see screen time."))
        } else if (selected(Group.BUDGET) == 0) {
            Note(t("Chọn ứng dụng trong phần giới hạn hàng ngày.", "Select apps under Daily budget to begin."))
        } else if (host.isIos) {
            OutlinedButton({ host.showReport(weekly) }) {
                Text(if (weekly) t("Xem báo cáo tuần", "View weekly report") else t("Xem báo cáo ngày", "View daily report"))
            }
        } else {
            val measured = days.mapNotNull { usage[it] }
            if (measured.isEmpty()) Note(t("Chưa có dữ liệu", "No data available"))
            else {
                Text("${measured.sum()} " + t("phút", "min"), color = Teal, fontSize = 32.sp, fontFamily = FontFamily.Serif)
                if (weekly) {
                    Chart(days, usage)
                    if (measured.size < 7) Note(t("Tổng chỉ gồm những ngày có dữ liệu. Dấu — là thiếu dữ liệu.",
                        "Total includes measured days only. A dash means missing data."))
                }
            }
        }
    }
    Panel {
        Heading(t("Giới hạn hàng ngày", "Daily budget"))
        Toggle(t("Thống kê sử dụng", "Usage tracking"), data.usage) { enabled ->
            change { copy(usage = enabled) }
        }
        Note(t("Dùng thống kê hệ thống cho các ứng dụng đã chọn. Nhắc ở mức 80% và 100%.",
            "Uses system activity for selected apps. Alerts at 80% and 100%."))
        if (data.usage) {
            Permission(Access.USAGE)
            Permission(Access.NOTIFICATIONS)
            GroupButton(Group.BUDGET)
            TextButton({ edit = true }) {
                Text(t("Giới hạn", "Budget") + " · ${data.budgetMinutes} " + t("phút", "min"))
            }
        }
    }
    if (edit) {
        var limit by remember { mutableStateOf(data.budgetMinutes.toString()) }
        EditDialog(t("Giới hạn hàng ngày", "Daily budget"), limit.toIntOrNull() in 1..1440, { edit = false },
            { change { copy(budgetMinutes = limit.toInt()) } }) {
            NumberField(t("Phút", "Minutes") + " (1–1440)", limit) { limit = it }
        }
    }
}

@Composable
private fun Screen.Chart(days: IntRange, values: Map<Int, Int>) {
    val names = if (data.language == "vi") listOf("T2","T3","T4","T5","T6","T7","CN")
        else listOf("Mo","Tu","We","Th","Fr","Sa","Su")
    val peak = maxOf(1, days.maxOf { values[it] ?: 0 })
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        days.forEach { day ->
            val value = values[day]
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Note(value?.toString() ?: "—")
                Box(Modifier.height(86.dp).width(15.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color(0xffe8f1ec)), contentAlignment = Alignment.BottomCenter) {
                    if (value != null) Box(Modifier.fillMaxWidth().fillMaxHeight(value.toFloat()/peak)
                        .background(if (day == now.day) Teal else Color(0xff79b4a5)))
                }
                Note(names[(day + 3).mod(7)])
            }
        }
    }
}

@Composable
internal fun Screen.Settings() {
    var deleting by remember { mutableStateOf(false) }
    Panel {
        Heading(t("Ngôn ngữ", "Language"))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(data.language == "vi", { change { copy(language = "vi") } }, label = { Text("Tiếng Việt") })
            FilterChip(data.language == "en", { change { copy(language = "en") } }, label = { Text("English") })
        }
    }
    Panel {
        Heading(t("Quyền riêng tư", "Privacy"))
        Toggle(t("Ẩn mục tiêu trên tiện ích, lời nhắc và bản xem trước",
            "Hide goal on widgets, prompts and app previews"), data.hideGoal) { hide ->
            change { copy(hideGoal = hide) }
        }
        Note(t("Không cần tài khoản. Mục tiêu và lịch sử tập trung ở trên máy. Trình xem kết nối với các trang đã chọn.",
            "No account needed. Goals and focus history stay on this device. The viewer connects to sites you open."))
        TextButton({ deleting = true }) {
            Text(t("Xóa lịch sử", "Delete history"), color = MaterialTheme.colorScheme.error)
        }
    }
    Panel {
        Heading(t("Quyền hệ thống", "System access"))
        Permission(Access.PROTECTION)
        if (!host.isIos) Permission(Access.USAGE)
        Permission(Access.NOTIFICATIONS)
        Note(t("Thu hồi quyền trong cài đặt hệ thống. Bạn vẫn có thể dùng đồng hồ mà không cần cấp quyền.",
            "Revoke access in system settings. The timer works without permissions."))
    }
    if (deleting) AlertDialog({ deleting = false }, title = { Text(t("Xóa lịch sử?", "Delete history?")) },
        text = { Text(t("Xóa mục tiêu và thời gian tập trung đã lưu. Thao tác này không xóa thống kê của hệ thống.",
            "Removes your goal and recorded focus time. System activity records remain available.")) },
        confirmButton = { TextButton({
            change { clearHistory(it) }
            host.deleteHistory()
            deleting = false
        }) { Text(t("Xóa", "Delete"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ deleting = false }) { Text(t("Hủy", "Cancel")) } })
}
