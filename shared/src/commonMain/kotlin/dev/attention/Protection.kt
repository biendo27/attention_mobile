package dev.attention

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun Toggle(title: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = change)
        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Ink)
        Switch(checked, null)
    }
}

@Composable
internal fun Screen.Permission(key: Access) {
    val name = when (key) {
        Access.NOTIFICATIONS -> t("Thông báo", "Notifications")
        Access.PROTECTION -> if (host.isIos) "Screen Time" else t("Trợ năng", "Accessibility")
        Access.USAGE -> if (host.isIos) "Screen Time" else t("Quyền truy cập sử dụng", "Usage access")
    }
    val status = access[key]
    val label = when (status) {
        Grant.GRANTED -> t("Đã cấp", "Granted")
        Grant.MONITORING_FAILED -> t("Đã cấp · Theo dõi bị gián đoạn", "Granted · Monitoring stopped")
        Grant.DENIED -> t("Bị từ chối", "Denied")
        Grant.UNAVAILABLE -> t("Không khả dụng", "Unavailable")
        else -> t("Chưa cấp", "Not granted")
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("$name · $label", Modifier.weight(1f), color = Ink)
        if (status == Grant.DENIED || status == Grant.UNKNOWN) {
            TextButton({ host.request(key) }) {
                Text(if (status == Grant.DENIED) t("Thử lại", "Retry") else t("Cho phép", "Enable"))
            }
        }
    }
    if (status == Grant.DENIED) Note(t("Nếu vẫn bị từ chối, hãy kiểm tra $name trong cài đặt hệ thống.",
        "If access stays denied, check $name in system settings."))
    if ((status == Grant.UNAVAILABLE || status == Grant.MONITORING_FAILED) && host.isIos && key != Access.NOTIFICATIONS)
        Note(t("Kiểm tra Screen Time trên iPhone. Nếu không lập được lịch, hãy giảm số khung giờ rồi mở lại ứng dụng.",
            "Check Screen Time on your iPhone. If monitoring failed, reduce the number of schedules and reopen the app."))
}

private fun Screen.name(group: Group) = when (group) {
    Group.PROMPT -> t("Nhắc trước khi mở", "Prompt before opening")
    Group.BLOCK -> t("Chặn khi tập trung hoặc theo lịch", "Block during focus or a schedule")
    Group.ALLOW -> t("Luôn cho phép", "Always allow")
    Group.BUDGET -> t("Ứng dụng tính thời gian", "Apps in budget")
}

@Composable
internal fun Screen.GroupButton(group: Group) {
    var choosing by remember { mutableStateOf(false) }
    val count = selected(group)
    OutlinedButton({
        if (host.isIos) host.pick(group) else choosing = true
    }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(name(group), Modifier.weight(1f))
        Text("  $count  ›")
    }
    if (choosing) AppPicker(group) { choosing = false }
}

@Composable
private fun Screen.AppPicker(group: Group?, dismiss: () -> Unit) {
    var apps by remember { mutableStateOf<List<AppChoice>?>(null) }
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(data.apps[group].orEmpty()) }
    LaunchedEffect(host) { apps = withContext(Dispatchers.Default) { host.applications().sortedBy { it.label.lowercase() } } }
    AlertDialog(dismiss, title = { Text(group?.let { name(it) } ?: t("Cho phép 15 phút", "Allow for 15 minutes")) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text(t("Tìm ứng dụng", "Find app")) }, singleLine = true)
                val visible = apps.orEmpty().filter { it.label.contains(query, true) || it.id.contains(query, true) }
                if (apps == null) CircularProgressIndicator()
                else if (visible.isEmpty()) Note(t("Không tìm thấy ứng dụng", "No matching apps"))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(visible, key = { it.id }) { app ->
                        val selected = app.id in chosen
                        Row(Modifier.fillMaxWidth().clickable {
                            if (group == null) {
                                change { pass(app.id, it) }
                                dismiss()
                            } else chosen = if (selected) chosen - app.id else chosen + app.id
                        }.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (group != null) Checkbox(selected, null, Modifier.padding(end = 10.dp))
                            Column { Text(app.label); Note(app.id) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (group != null) TextButton({
                change { copy(apps = this.apps + (group to chosen)) }
                dismiss()
            }) { Text(t("Lưu", "Save") + " (${chosen.size})") }
        }, dismissButton = { TextButton(dismiss) { Text(t("Hủy", "Cancel")) } })
}

private fun clockText(minute: Int) = "${(minute/60).two()}:${(minute%60).two()}"
private fun clockValue(text: String): Int? {
    val value = text.toIntOrNull() ?: return null
    return if (text.length == 4 && value/100 < 24 && value%100 < 60) value/100*60 + value%100 else null
}

@Composable
internal fun Screen.Protection() {
    var adding by remember { mutableStateOf(false) }
    var pass by remember { mutableStateOf(false) }
    var disclose by remember { mutableStateOf(false) }
    Panel {
        Toggle(t("Bảo vệ tập trung", "Focus protection"), data.protection) { on ->
            change {
                copy(protection = on, focusMinutes = if (host.isIos && on) maxOf(focusMinutes, 15) else focusMinutes)
            }
        }
        Note(if (host.isIos) t("Screen Time lưu lựa chọn riêng trên máy. Phiên được bảo vệ tối thiểu 15 phút.",
            "Screen Time keeps app selections private on this device. Protected sessions need at least 15 min.")
        else t("Dịch vụ trợ năng nhận biết ứng dụng đang mở và hiển thị lời nhắc hoặc màn hình chặn. Dữ liệu ở trên máy.",
            "The Accessibility service detects which app opens to show a prompt or block screen. Data stays on this device."))
        Permission(Access.PROTECTION)
        if (data.protection && access[Access.PROTECTION] in listOf(Grant.UNKNOWN, Grant.DENIED))
            Note(t("Bảo vệ chưa hoạt động. Hãy cấp quyền.", "Protection is inactive until you grant access."))
        if (!data.protection && data.nativeFilter)
            Note(t("Bật bảo vệ để chạy bộ lọc ứng dụng gốc.", "Turn on protection to run the native filter."))
    }
    Panel {
        Heading(t("Ứng dụng", "Apps"))
        GroupButton(Group.PROMPT)
        GroupButton(Group.BLOCK)
        GroupButton(Group.ALLOW)
        Note(t("Luôn cho phép và quyền khẩn cấp được ưu tiên hơn chặn và lời nhắc.",
            "Always allow and emergency access override blocks and prompts."))
        TextButton({ if (host.isIos) host.requestPass() else pass = true }) {
            Text(t("Truy cập khẩn cấp · 15 phút", "Emergency access · 15 min"))
        }
        if (data.passes.isNotEmpty()) {
            TextButton({ change { copy(passes = emptyMap()) } }) {
                Text(t("Thu hồi mọi quyền tạm thời", "Revoke all temporary passes"))
            }
        }
    }
    Panel {
        Heading(t("Lịch chặn hàng ngày", "Daily block schedule"))
        Note(t("Theo giờ địa phương. Có thể kéo dài qua đêm.", "Local time. Windows can cross midnight."))
        data.schedules.forEach { interval ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${clockText(interval.start)} – ${clockText(interval.end)}", Modifier.weight(1f))
                TextButton({ change { copy(schedules = schedules - interval) } }) { Text(t("Xóa", "Remove")) }
            }
        }
        TextButton({ adding = true }) { Text(t("+ Thêm khung giờ", "+ Add window")) }
    }
    Panel {
        Heading(t("Trình xem có bộ lọc", "Filtered viewer"))
        Note(t("Mở trang web bên ngoài trong ứng dụng. Bộ lọc có thể bỏ sót nội dung.",
            "Loads third-party sites in the app. Filters may miss content."))
        Viewer.entries.forEach { viewer ->
            OutlinedButton({ host.open(viewer) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(when (viewer) {
                    Viewer.YOUTUBE -> "YouTube"
                    Viewer.FACEBOOK -> "Facebook"
                    Viewer.INSTAGRAM -> "Instagram"
                })
            }
        }
        if (!host.isIos) {
            Toggle(t("Lọc ứng dụng gốc · thử nghiệm", "Native app filter · experimental"),
                data.nativeFilter) { on ->
                if (on) disclose = true else change { copy(nativeFilter = false) }
            }
            if (data.nativeFilter) Note(t(
                "Thêm YouTube, Facebook hoặc Instagram vào nhóm nhắc hoặc chặn để lọc bảng tin và video ngắn được nhận diện.",
                "Add YouTube, Facebook or Instagram to prompts or blocks to filter recognized feeds and short videos."))
        }
    }
    if (pass) AppPicker(null) { pass = false }
    if (adding) {
        var from by remember { mutableStateOf("0900") }
        var to by remember { mutableStateOf("1700") }
        val min = if (host.isIos) 15 else 1
        val window = Schedule(clockValue(from) ?: -1, clockValue(to) ?: -1)
        EditDialog(t("Thêm khung giờ", "Add window"),
            window.start >= 0 && window.end >= 0 && window.length() >= min && window !in data.schedules,
            { adding = false }, { change { copy(schedules = schedules + window) } }) {
            Note(t("Nhập 4 chữ số, tối thiểu $min phút.", "Enter four digits, minimum $min min."))
            NumberField(t("Từ", "From") + " (HHmm)", from) { from = it }
            NumberField(t("Đến", "Until") + " (HHmm)", to) { to = it }
        }
    }
    if (disclose) AlertDialog({ disclose = false }, title = { Text(t("Bật lọc thử nghiệm?", "Enable experimental filtering?")) },
        text = { Text(t("Khi bảo vệ bật, dịch vụ trợ năng đọc cấu trúc giao diện trong ứng dụng được hỗ trợ để nhận biết và che màn hình gây xao nhãng. Có thể nhận diện sai. Không lưu hoặc gửi nội dung.",
            "With protection on, Accessibility reads the interface structure in supported apps to detect and cover distracting screens. It can misidentify screens. Content is never saved or sent.")) },
        confirmButton = { TextButton({ change { copy(nativeFilter = true) }; disclose = false }) { Text(t("Đồng ý", "Agree")) } },
        dismissButton = { TextButton({ disclose = false }) { Text(t("Hủy", "Cancel")) } })
}
