package dev.attention

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun Screen.groupName(group: Group) = when (group) {
    Group.PROMPT -> t("Nhắc trước khi mở", "Prompt before opening")
    Group.BLOCK -> t("Chặn ứng dụng", "Block apps")
    Group.ALLOW -> t("Luôn cho phép", "Always allow")
    Group.BUDGET -> t("Ứng dụng tính giờ", "Apps in budget")
}

@Composable
internal fun Screen.GroupButton(group: Group) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val count = selected(group)
    val (glyph, detail) = when (group) {
        Group.PROMPT -> Glyph.MessageCircle to t("Dừng lại một nhịp mỗi lần mở", "Take a moment each time you open an app")
        Group.BLOCK -> Glyph.LockKeyhole to t("Trong phiên tập trung hoặc theo lịch", "During focus or a daily schedule")
        Group.ALLOW -> Glyph.CircleCheck to t("Bỏ qua cả nhắc và chặn", "Skip all prompts and blocks")
        Group.BUDGET -> Glyph.AppWindow to t("Dùng chung hạn mức mỗi ngày", "Share one daily budget")
    }
    Option(glyph, groupName(group), detail, action = {
        if (host.isIos) host.pick(group) else choosing = true
    }) {
        Box(Modifier.defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
            .background(if (count > 0) paints.mint else paints.quiet, CircleShape).padding(horizontal = 5.dp),
            contentAlignment = Alignment.Center) {
            Text(count.toString(), color = if (count > 0) paints.accent else paints.secondary,
                style = MaterialTheme.typography.titleSmall)
        }
    }
    if (choosing) AppPicker(group) { choosing = false }
}

@Composable
internal fun Screen.AppPicker(group: Group?, dismiss: () -> Unit) {
    var apps by remember { mutableStateOf<List<AppChoice>?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf(data.apps[group].orEmpty().toList()) }
    var candidate by remember { mutableStateOf<AppChoice?>(null) }
    val initial = data.apps[group].orEmpty()
    LaunchedEffect(host) {
        apps = withContext(Dispatchers.Default) {
            host.applications().sortedWith(compareBy({ it.id !in initial }, { it.label.lowercase() }))
        }
    }
    Sheet(group?.let { groupName(it) } ?: t("Truy cập khẩn cấp", "Emergency access"), dismiss, scroll = false) {
        val visible = remember(apps, query) {
            apps.orEmpty().filter { it.label.contains(query.trim(), true) || it.id.contains(query.trim(), true) }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), shape = SmallShape,
            label = { Text(t("Tìm ứng dụng", "Find app")) }, singleLine = true,
            leadingIcon = { Symbol(Glyph.Search, 20.dp) },
            trailingIcon = if (query.isBlank()) null else {
                { ActionIcon(Glyph.X, t("Xóa tìm kiếm", "Clear search"), { query = "" }, size = 18.dp) }
            })
        val scroll = rememberLazyListState()
        val surface = paints.surface
        LaunchedEffect(query) { scroll.scrollToItem(0) }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).height(420.dp).clip(GroupShape)
            .background(surface).drawWithContent {
                drawContent()
                if (scroll.canScrollForward) {
                    val y = size.height - 22.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(surface.copy(alpha = 0f), surface), startY = y),
                        topLeft = Offset(0f, y))
                }
            }, state = scroll, contentPadding = PaddingValues(bottom = 6.dp)) {
            if (apps == null) item { Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp))
            } } else if (visible.isEmpty()) item {
                Option(Glyph.SearchX, t("Không có kết quả", "No matches"),
                    t("Thử tên khác hoặc xóa tìm kiếm.", "Try another name or clear the search."))
            }
            items(visible, key = { it.id }) { app ->
                val selected = app.id in chosen
                val icon by produceState<ImageBitmap?>(null, app.id) {
                    value = withContext(Dispatchers.Default) { host.applicationIcon(app.id) }
                }
                val select = if (group == null) Modifier.clickable(role = Role.Button) { candidate = app }
                else Modifier.toggleable(selected, role = Role.Checkbox) {
                    chosen = if (selected) chosen - app.id else chosen + app.id
                }
                Row(select.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val bitmap = icon
                    if (bitmap != null) Image(bitmap, null, Modifier.size(34.dp))
                    else Box(Modifier.size(34.dp).background(paints.mint, CircleShape), contentAlignment = Alignment.Center) {
                        Text(app.label.take(1), color = paints.accent, style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleMedium)
                        if (apps.orEmpty().count { it.label == app.label } > 1)
                            Text(app.id, style = MaterialTheme.typography.bodySmall, color = paints.secondary)
                    }
                    if (group == null) Symbol(Glyph.ChevronRight, 18.dp, paints.secondary) else Checkbox(selected, null)
                }
            }
        }
        if (group == null) Note(t("Chọn một ứng dụng để bỏ qua nhắc và chặn trong 15 phút.",
            "Choose an app to bypass prompts and blocks for 15 minutes."))
        else Primary(t("Lưu lựa chọn", "Save selection") + " (${chosen.size})", {
            change { copy(apps = this.apps + (group to chosen.toSet())) }
            dismiss()
        }, Modifier.fillMaxWidth(), Glyph.Check)
    }
    candidate?.let { app ->
        Confirm(t("Cho phép ${app.label}?", "Allow ${app.label}?"),
            t("Bỏ qua chặn và lời nhắc trong 15 phút. Bạn có thể thu hồi sớm trong Bảo vệ.",
                "Skip blocks and prompts for 15 minutes. Revoke early in Protect."),
            t("Cho phép 15 phút", "Allow for 15 minutes"), { candidate = null }) {
            change { pass(app.id, it) }
            dismiss()
        }
    }
}
