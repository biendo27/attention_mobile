package dev.attention

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun Screen.Protection() {
    var pass by rememberSaveable { mutableStateOf(false) }
    var viewer by rememberSaveable { mutableStateOf(false) }
    var disclose by rememberSaveable { mutableStateOf(false) }
    Section {
        ProtectionStatus()
        Permission(Access.PROTECTION)
    }
    Section(t("Quy tắc ứng dụng", "App rules")) {
        GroupButton(Group.PROMPT)
        Rule()
        GroupButton(Group.BLOCK)
        Rule()
        GroupButton(Group.ALLOW)
    }
    Schedules()
    Section(t("Truy cập khẩn cấp", "Emergency access")) {
        Option(Glyph.ClockPlus, t("Cho phép 15 phút", "Allow for 15 minutes"),
            t("Tạm bỏ qua nhắc và chặn cho một ứng dụng", "Skip prompts and blocks for one app"),
            action = { if (host.isIos) host.requestPass() else pass = true })
        if (data.passes.isNotEmpty()) {
            Rule()
            val count = data.passes.size
            Option(Glyph.RotateCcw, t("Thu hồi quyền tạm thời ($count)", "Revoke temporary passes ($count)"),
                destructive = true, action = { change { copy(passes = emptyMap()) } })
        }
    }
    Section(t("Lọc nội dung", "Content filters")) {
        Option(Glyph.ListFilter, t("Trình xem có bộ lọc", "Filtered viewer"), "YouTube, Facebook, Instagram",
            action = { viewer = true })
        if (!host.isIos) {
            Rule()
            val help = when {
                !data.nativeFilter -> t("Thử nghiệm · Bảng tin và video ngắn", "Experimental · Feeds and short videos")
                !data.protection -> t("Bật bảo vệ để dùng bộ lọc này.", "Turn on protection to use this filter.")
                else -> t("Thêm YouTube, Facebook hoặc Instagram vào nhóm nhắc hoặc chặn.",
                    "Add YouTube, Facebook or Instagram to prompts or blocks.")
            }
            Toggle(Glyph.Clapperboard, t("Lọc trong ứng dụng", "Filter in apps"), help, data.nativeFilter) { on ->
                if (on) disclose = true else change { copy(nativeFilter = false) }
            }
        }
    }
    if (pass) AppPicker(null) { pass = false }
    if (viewer) FilteredSites { viewer = false }
    if (disclose) Confirm(t("Bật lọc thử nghiệm?", "Enable experimental filtering?"),
        t("Khi bảo vệ bật, Trợ năng đọc cấu trúc giao diện trong ứng dụng được hỗ trợ để nhận biết và che bảng tin, video ngắn. Có thể nhận diện sai. Nội dung không được lưu hoặc gửi đi.",
            "With protection on, Accessibility reads the interface structure in supported apps to detect and cover feeds and short videos. It can misidentify screens. Content is never saved or sent."),
        t("Đồng ý", "Agree"), { disclose = false }) { change { copy(nativeFilter = true) } }
}

@Composable
private fun Screen.ProtectionStatus() {
    val on = data.protection
    val authorized = access[Access.PROTECTION] == Grant.GRANTED
    val configured = selected(Group.PROMPT) + selected(Group.BLOCK) > 0
    val title = when {
        !on -> t("Bảo vệ đang tắt", "Protection is off")
        !authorized -> t("Chưa thể bảo vệ", "Protection inactive")
        !configured -> t("Chưa chọn ứng dụng", "No apps selected")
        else -> t("Đã bật bảo vệ", "Protection is on")
    }
    val hint = when {
        on && !authorized -> t("Kiểm tra quyền ${accessName(Access.PROTECTION)} bên dưới.",
            "Check ${accessName(Access.PROTECTION)} access below.")
        on && !configured -> t("Chọn ứng dụng cần nhắc hoặc chặn.", "Choose apps to prompt or block.")
        host.isIos -> t("Screen Time giữ lựa chọn trên máy. Mỗi phiên từ 15 phút.",
            "Screen Time keeps your choices private. Sessions start at 15 min.")
        else -> t("Nhắc hoặc chặn khi bạn mở ứng dụng đã chọn.", "Pause or block the apps you choose when you open them.")
    }
    val warning = on && !authorized
    val tint = when {
        warning -> paints.warning
        !on -> paints.secondary
        else -> paints.accent
    }
    val background = when {
        !on -> paints.quiet
        warning -> paints.warm
        else -> paints.mint
    }
    Row(Modifier.fillMaxWidth().background(background)
        .toggleable(on, role = Role.Switch) { enabled ->
            change {
                copy(protection = enabled, focusMinutes = if (host.isIos && enabled) maxOf(focusMinutes, 15) else focusMinutes)
            }
        }.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(42.dp).background(paints.surface, CircleShape), contentAlignment = Alignment.Center) {
            val glyph = when {
                !on -> Glyph.Shield
                warning -> Glyph.ShieldExclamationPoint
                !configured -> Glyph.ShieldPlus
                else -> Glyph.ShieldCheck
            }
            Symbol(glyph, 25.dp, tint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tint)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = paints.ink)
        }
        Switch(on, null)
    }
}

@Composable
private fun Screen.FilteredSites(dismiss: () -> Unit) {
    Sheet(t("Trình xem có bộ lọc", "Filtered viewer"), dismiss) {
        Note(t("Các trang web mở trong Attention. Bộ lọc ẩn bớt bảng tin và video ngắn, đôi khi vẫn có thể bỏ sót.",
            "Sites open in Attention. The filter hides common feeds and short videos, but may miss some."))
        Section {
            Viewer.entries.forEachIndexed { index, site ->
                if (index > 0) Rule()
                val (glyph, title) = when (site) {
                    Viewer.YOUTUBE -> Glyph.TvMinimalPlay to "YouTube"
                    Viewer.FACEBOOK -> Glyph.MessageCircle to "Facebook"
                    Viewer.INSTAGRAM -> Glyph.GalleryHorizontalEnd to "Instagram"
                }
                Option(glyph, title, action = { dismiss(); host.open(site) })
            }
        }
    }
}
