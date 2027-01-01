package dev.attention

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

internal fun Screen.accessName(key: Access) = when (key) {
    Access.NOTIFICATIONS -> t("Thông báo", "Notifications")
    Access.PROTECTION -> if (host.isIos) "Screen Time" else t("Trợ năng", "Accessibility")
    Access.USAGE -> if (host.isIos) "Screen Time" else t("Dữ liệu sử dụng", "Usage access")
}

@Composable
internal fun Screen.Permission(key: Access, explain: ((Access) -> Unit)? = null) {
    var show by rememberSaveable { mutableStateOf(false) }
    val state = access[key]
    val icon = when (key) {
        Access.PROTECTION -> Glyph.KeyRound
        Access.USAGE -> Glyph.ChartNoAxesColumn
        Access.NOTIFICATIONS -> Glyph.Bell
    }
    val label = when (state) {
        Grant.GRANTED -> t("Đã cấp", "Granted")
        Grant.MONITORING_FAILED -> t("Theo dõi gián đoạn. Thử giảm số lịch và mở lại app.",
            "Monitoring stopped. Try fewer schedules and reopen the app.")
        Grant.DENIED -> t("Bị từ chối · Chạm để thử lại", "Denied · Tap to retry")
        Grant.UNAVAILABLE -> if (host.isIos && key != Access.NOTIFICATIONS)
            t("Cần iPhone thật và quyền sử dụng", "Needs a physical iPhone with access")
            else t("Không khả dụng", "Unavailable")
        else -> t("Chưa cấp", "Not granted")
    }
    val canAsk = state == Grant.DENIED || state == Grant.UNKNOWN
    val largeText = LocalDensity.current.fontScale > 1.35f
    val actionText = if (state == Grant.DENIED) t("Thử lại", "Retry") else t("Cấp quyền", "Allow")
    val detail = if (largeText && state == Grant.UNKNOWN) "$label · $actionText" else label
    Option(icon, accessName(key), detail, action = if (canAsk) ({
        if (explain != null) explain(key) else show = true
    }) else null) {
        when {
            state == Grant.GRANTED -> Symbol(Glyph.CircleCheck, 21.dp, paints.accent)
            canAsk -> if (!largeText) Text(actionText, style = MaterialTheme.typography.titleSmall, color = paints.accent)
            else -> Symbol(Glyph.CircleExclamationPoint, 21.dp, paints.warning)
        }
    }
    if (show) Sheet(accessName(key), { show = false }) {
        ExplainPermission(key) { show = false }
    }
}

@Composable
private fun Screen.ExplainPermission(key: Access, dismiss: () -> Unit) {
    val info = when {
        key == Access.NOTIFICATIONS -> listOf(t(
            "Attention sẽ nhắc khi bạn dùng hết 80% và 100% hạn mức trong ngày.",
            "Get a reminder at 80% and 100% of your daily budget."))
        host.isIos -> listOf(
            t("Screen Time cho phép bạn chọn ứng dụng, đặt giới hạn và xem báo cáo trên iPhone.",
                "Screen Time lets you choose apps, set limits and view activity on your iPhone."),
            t("Lựa chọn của bạn được giữ riêng trên máy. Bạn có thể thu hồi quyền trong Cài đặt.",
                "Your selections stay private on this device. Revoke access anytime in Settings."))
        key == Access.USAGE -> listOf(
            t("Android cấp quyền đọc sự kiện sử dụng của mọi ứng dụng.",
                "Android grants access to all usage events."),
            t("Attention chỉ tính thời gian các ứng dụng bạn chọn và kiểm tra hạn mức ngay trên máy.",
                "Attention only totals your selected apps and checks your budget on this device."))
        else -> listOf(
            t("Trong Trợ năng, bật Attention để nhận biết ứng dụng bạn chọn và hiển thị lời nhắc hoặc chặn tạm thời.",
                "Enable Attention in Accessibility to detect selected apps and show prompts or temporary blocks."),
            t("Sau khi bạn chọn Tiếp tục lần này, Attention theo dõi chuyển cửa sổ cho đến khi bạn rời ứng dụng, không đọc nội dung ứng dụng khác.",
                "After Continue this time, Attention checks window changes across apps until you leave, without reading other apps’ content."),
            t("Bộ lọc tùy chọn kiểm tra mã giao diện trên các màn hình đã chọn. Nội dung màn hình không được lưu hay gửi đi. Thu hồi quyền bất cứ lúc nào trong Cài đặt.",
                "Optional filtering checks interface IDs on selected screens. No screen content is stored or sent. Revoke access anytime in Settings."))
    }
    info.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
    Primary(t("Tiếp tục", "Continue"), { dismiss(); host.request(key) }, Modifier.fillMaxWidth(), Glyph.ArrowRight)
    Primary(t("Để sau", "Not now"), dismiss, Modifier.fillMaxWidth(), fill = paints.quiet, ink = paints.ink)
}

@Composable
internal fun Screen.Settings(dismiss: () -> Unit) {
    var deleting by rememberSaveable { mutableStateOf(false) }
    var explaining by rememberSaveable { mutableStateOf<Access?>(null) }
    val permission = explaining
    val title = when {
        deleting -> t("Xóa lịch sử?", "Delete history?")
        permission != null -> accessName(permission)
        else -> t("Cài đặt", "Settings")
    }
    fun back() {
        deleting = false
        explaining = null
    }
    Sheet(title, dismiss, back = if (deleting || permission != null) ::back else null) {
        if (permission != null) {
            ExplainPermission(permission, ::back)
            return@Sheet
        }
        if (deleting) {
            ConfirmActions(
                t("Xóa mục tiêu và thời gian tập trung đã lưu. Phiên đang chạy và thống kê của hệ thống vẫn được giữ lại.",
                    "Your goal and recorded focus time will be removed. The current timer and system records will stay."),
                t("Xóa lịch sử", "Delete history"), ::back, destructive = true,
            ) {
                change { clearHistory(it) }
                host.deleteHistory()
                back()
            }
            return@Sheet
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("Giao diện", "Appearance"), style = MaterialTheme.typography.titleMedium)
            Segments(listOf(t("Hệ thống", "System"), t("Sáng", "Light"), t("Tối", "Dark")), data.appearance.ordinal,
                listOf(Glyph.SunMoon, Glyph.Sun, Glyph.Moon)) { choice ->
                change { copy(appearance = Appearance.entries[choice]) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("Ngôn ngữ", "Language"), style = MaterialTheme.typography.titleMedium)
            Segments(listOf("Tiếng Việt", "English"), if (data.language == "vi") 0 else 1) { index ->
                change { copy(language = if (index == 0) "vi" else "en") }
            }
        }
        Section(t("Quyền riêng tư", "Privacy")) {
            Toggle(Glyph.EyeOff, t("Ẩn mục tiêu", "Hide goal"),
                t("Trên tiện ích, lời nhắc và bản xem trước", "On widgets, prompts and app previews"), data.hideGoal) {
                value -> change { copy(hideGoal = value) }
            }
            Rule()
            Option(Glyph.Trash, t("Xóa lịch sử", "Delete history"), destructive = true, action = { deleting = true })
        }
        Note(t("Mục tiêu và lịch sử tập trung ở trên máy. Chỉ trình xem web kết nối với các trang bạn mở.",
            "Goals and focus history stay on this device. The viewer connects to the sites you open."))
        Section(t("Quyền hệ thống", "System access")) {
            Permission(Access.PROTECTION) { explaining = it }
            if (!host.isIos) {
                Rule()
                Permission(Access.USAGE) { explaining = it }
            }
            Rule()
            Permission(Access.NOTIFICATIONS) { explaining = it }
        }
        Note(t("Đồng hồ hoạt động không cần cấp quyền. Bạn có thể thu hồi quyền trong cài đặt hệ thống.",
            "The timer works without permissions. You can revoke access in system settings."))
    }
}
