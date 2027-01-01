package dev.attention

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val work = Schedule(540, 1020)
private val evening = Schedule(1140, 1260)
private val overnight = Schedule(1320, 420)
private val presets = listOf(work, evening, overnight)

private fun Screen.rangeLabel(window: Schedule): String {
    val hours = window.length() / 60
    val minutes = window.length() % 60
    val length = listOfNotNull(
        if (hours > 0) t("$hours giờ", "$hours hr") else null,
        if (minutes != 0 || hours == 0) t("$minutes phút", "$minutes min") else null,
    ).joinToString(" ")
    return if (window.end < window.start) t("$length · Qua đêm", "$length · Overnight") else length
}

@Composable
internal fun Screen.Schedules() {
    var editing by rememberSaveable { mutableIntStateOf(-1) }
    Section(t("Lịch chặn hằng ngày", "Daily schedule")) {
        data.schedules.forEachIndexed { index, interval ->
            val active = data.protection && access[Access.PROTECTION] == Grant.GRANTED && interval.contains(now.minute)
            Option(if (interval.end < interval.start) Glyph.Moon else Glyph.Sun,
                "${clockText(interval.start)} – ${clockText(interval.end)}",
                rangeLabel(interval) + if (active) t(" · Trong lịch", " · In schedule") else "",
                action = { editing = index })
            Rule()
        }
        Option(Glyph.CalendarClock, t("Thêm khung giờ", "Add time window"),
            if (data.schedules.isEmpty()) t("Chặn theo giờ địa phương, kể cả qua đêm", "Local time, including overnight") else null,
            action = { editing = data.schedules.size })
    }
    if (editing >= 0) ScheduleEditor(data.schedules.getOrNull(editing)) { editing = -1 }
}

@Composable
private fun Screen.ScheduleEditor(original: Schedule?, dismiss: () -> Unit) {
    var start by rememberSaveable { mutableIntStateOf((original ?: work).start) }
    var end by rememberSaveable { mutableIntStateOf((original ?: work).end) }
    var pick by rememberSaveable { mutableIntStateOf(-1) }
    var remove by rememberSaveable { mutableStateOf(false) }
    val window = Schedule(start, end)
    val violation = when {
        start == end -> t("Giờ kết thúc phải khác giờ bắt đầu.", "Choose a different end time.")
        host.isIos && window.length() < 15 -> t("Screen Time cần ít nhất 15 phút.", "Screen Time needs at least 15 minutes.")
        original != window && window in data.schedules -> t("Khung giờ này đã có trong lịch.", "This window already exists.")
        else -> null
    }
    val from = t("Bắt đầu", "Starts")
    val until = t("Kết thúc", "Ends")
    Sheet(if (original == null) t("Thêm khung giờ", "Add time window") else t("Sửa khung giờ", "Edit time window"),
        dismiss) {
        Segments(listOf(t("Giờ làm", "Work"), t("Buổi tối", "Evening"), t("Qua đêm", "Overnight")),
            presets.indexOf(window), listOf(Glyph.Sun, Glyph.Sunset, Glyph.Moon)) { preset ->
            start = presets[preset].start
            end = presets[preset].end
        }
        Section {
            Option(Glyph.Clock, from, action = { pick = 0 }) {
                Text(clockText(start), style = MaterialTheme.typography.titleLarge, color = paints.accent)
            }
            Rule()
            Option(Glyph.AlarmClock, until, action = { pick = 1 }) {
                Text(clockText(end), style = MaterialTheme.typography.titleLarge, color = paints.accent)
            }
        }
        Note(violation ?: (rangeLabel(window) + t(" · Mỗi ngày theo giờ địa phương", " · Daily, local time")),
            if (violation == null) paints.secondary else paints.danger)
        Primary(t("Lưu lịch", "Save schedule"), {
            change {
                val kept = if (original != null) schedules - original else schedules
                copy(schedules = (kept + window).sortedBy { it.start })
            }
            dismiss()
        }, Modifier.fillMaxWidth(), Glyph.Check, enabled = violation == null)
        if (original != null) Primary(t("Xóa khung giờ", "Remove window"), { remove = true },
            Modifier.fillMaxWidth(), Glyph.Trash, paints.quiet, paints.danger)
    }
    if (pick >= 0) ClockPicker(if (pick == 0) from else until, if (pick == 0) start else end, { pick = -1 }) {
        if (pick == 0) start = it else end = it
        pick = -1
    }
    if (remove && original != null) Confirm(t("Xóa khung giờ?", "Remove window?"),
        t("Ngừng chặn theo lịch này hằng ngày.", "Stop blocking during this daily window."),
        t("Xóa", "Remove"), { remove = false }, destructive = true) {
        change { copy(schedules = schedules - original) }
        dismiss()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Screen.ClockPicker(title: String, minute: Int, dismiss: () -> Unit, save: (Int) -> Unit) {
    val clock = rememberTimePickerState(minute / 60, minute % 60, is24Hour = true)
    var keyboard by rememberSaveable { mutableStateOf(false) }
    Sheet(title, dismiss) {
        if (keyboard) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimeInput(clock) }
        } else {
            ClockWheels(clock.hour, clock.minute, { clock.hour = it }, { clock.minute = it })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionIcon(if (keyboard) Glyph.Clock else Glyph.PencilLine,
                if (keyboard) t("Cuộn chọn giờ", "Use wheels") else t("Dùng bàn phím", "Use keyboard"),
                { keyboard = !keyboard }, fill = paints.quiet)
            Primary(t("Chọn ${clockText(clock.hour * 60 + clock.minute)}", "Set ${clockText(clock.hour * 60 + clock.minute)}"),
                { save(clock.hour * 60 + clock.minute) }, Modifier.weight(1f))
        }
    }
}
