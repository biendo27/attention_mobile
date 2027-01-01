package dev.attention

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun Screen.GoalEditor(dismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(data.goal) }
    val focus = remember { FocusRequester() }
    val removing = text.isBlank() && data.goal.isNotBlank()
    fun save() {
        if (text.isBlank() && !removing) return
        change { copy(goal = text.trim(), goalDay = it.day, goalDone = goalDone && goal == text.trim()) }
        dismiss()
    }
    Sheet(t("Ưu tiên hôm nay", "Today’s priority"), dismiss) {
        OutlinedTextField(text, { text = it.take(140) }, Modifier.fillMaxWidth().focusRequester(focus),
            shape = SmallShape, minLines = 2, maxLines = 4,
            label = { Text(t("Mục tiêu", "Goal")) },
            placeholder = { Text(t("Ví dụ, đọc xong một chương sách", "For example, finish one chapter")) },
            supportingText = {
                Row {
                    Text(t("Đặt lại lúc nửa đêm", "Resets at midnight"), Modifier.weight(1f))
                    Text("${text.length}/140")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }))
        Primary(if (removing) t("Xóa mục tiêu", "Remove goal") else t("Lưu mục tiêu", "Save goal"),
            ::save, Modifier.fillMaxWidth(), if (removing) Glyph.Trash else Glyph.Check,
            enabled = removing || text.isNotBlank())
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

@Composable
internal fun Screen.Durations(dismiss: () -> Unit) {
    val min = if (host.isIos && data.protection) 15 else 1
    var focus by rememberSaveable { mutableStateOf(data.focusMinutes.toString()) }
    var rest by rememberSaveable { mutableStateOf(data.breakMinutes.toString()) }
    val pair = focus.toIntOrNull() to rest.toIntOrNull()
    val valid = pair.first in min..120 && pair.second in 1..60
    Sheet(t("Thời lượng phiên", "Session length"), dismiss) {
        Note(t("Tập trung và nghỉ, tính bằng phút", "Focus and break lengths in minutes"))
        Segments(Intervals.map { "${it.first} / ${it.second}" }, Intervals.indexOfFirst { it == pair }) {
            focus = Intervals[it].first.toString()
            rest = Intervals[it].second.toString()
        }
        Section {
            Minutes(Glyph.Timer, t("Tập trung", "Focus"), focus, min..120) { focus = it }
            Rule()
            Minutes(Glyph.Coffee, t("Tự động nghỉ", "Auto break"), rest, 1..60) { rest = it }
        }
        if (min == 15) Note(t("Screen Time cần ít nhất 15 phút để bảo vệ phiên.",
            "Screen Time needs at least 15 minutes for a protected session."))
        Primary(t("Áp dụng", "Apply"), {
            change { copy(focusMinutes = focus.toInt(), breakMinutes = rest.toInt()) }
            dismiss()
        }, Modifier.fillMaxWidth(), enabled = valid)
    }
}

@Composable
internal fun Screen.Minutes(
    icon: Glyph, label: String, text: String, limits: IntRange, step: Int = 1, update: (String) -> Unit,
) {
    val minutes = text.toIntOrNull()
    val hint = t("${limits.first}–${limits.last} phút", "${limits.first}–${limits.last} min")
    val keyboard = LocalFocusManager.current
    val minus = t("Giảm $label", "Decrease $label")
    val plus = t("Tăng $label", "Increase $label")
    fun adjust(delta: Int) {
        keyboard.clearFocus()
        update(((minutes ?: limits.first) + delta).coerceIn(limits).toString())
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Symbol(icon, 21.dp, paints.accent)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = if (minutes in limits) paints.secondary else paints.danger)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
            ActionIcon(Glyph.Minus, minus, { adjust(-step) }, enabled = minutes != limits.first, fill = paints.quiet)
            OutlinedTextField(text, { value -> update(value.filter { it in '0'..'9' }.take(limits.last.toString().length)) },
                Modifier.weight(1f).widthIn(max = 162.dp).semantics { contentDescription = label },
                isError = minutes !in limits, shape = SmallShape, singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboard.clearFocus() }))
            ActionIcon(Glyph.Plus, plus, { adjust(step) }, enabled = minutes != limits.last, fill = paints.quiet)
        }
    }
}
