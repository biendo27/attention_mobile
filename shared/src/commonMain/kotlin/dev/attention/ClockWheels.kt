package dev.attention

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun Screen.ClockPicker(minute: Int, save: (Int) -> Unit) {
    val hours = rememberTextFieldState((minute / 60).two())
    val minutes = rememberTextFieldState((minute % 60).two())
    var keyboard by rememberSaveable { mutableStateOf(false) }
    val hour = hours.text.toString().toIntOrNull()?.takeIf { it in 0..23 }
    val part = minutes.text.toString().toIntOrNull()?.takeIf { it in 0..59 }
    val valid = hour != null && part != null
    val total = (hour ?: minute / 60) * 60 + (part ?: minute % 60)
    if (keyboard) {
        val hourField = remember { FocusRequester() }
        val minuteField = remember { FocusRequester() }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            ClockField(t("Giờ", "Hour"), hours, hour == null, hourField, ImeAction.Next)
            Text(":", style = MaterialTheme.typography.titleLarge)
            ClockField(t("Phút", "Minute"), minutes, part == null, minuteField, ImeAction.Done)
        }
        LaunchedEffect(Unit) {
            hourField.requestFocus()
            // Wait for the edit to commit before handing input to the other field.
            snapshotFlow { hours.text.toString() }.drop(1).collect {
                if (it.length == 2 && it.toIntOrNull() in 0..23) minuteField.requestFocus()
            }
        }
        if (!valid) Note(t("Giờ từ 00 đến 23, phút từ 00 đến 59.", "Enter 00–23 hours and 00–59 minutes."), paints.danger)
    } else {
        ClockWheels(total / 60, total % 60,
            { hours.setTextAndPlaceCursorAtEnd(it.two()) }, { minutes.setTextAndPlaceCursorAtEnd(it.two()) })
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionIcon(if (keyboard) Glyph.Clock else Glyph.PencilLine,
            if (keyboard) t("Cuộn chọn giờ", "Use wheels") else t("Dùng bàn phím", "Use keyboard"),
            { keyboard = !keyboard }, fill = paints.quiet)
        val label = if (valid) t("Chọn ${clockText(total)}", "Set ${clockText(total)}") else t("Chọn giờ", "Set time")
        Primary(label, { save(total) }, Modifier.weight(1f), enabled = valid)
    }
}

@Composable
private fun RowScope.ClockField(label: String, state: TextFieldState, invalid: Boolean,
                               field: FocusRequester, action: ImeAction) {
    OutlinedTextField(state, Modifier.weight(1f, fill = false).widthIn(max = 136.dp).focusRequester(field)
        .onFocusChanged { if (it.isFocused) state.edit { selectAll() } },
        shape = SmallShape, label = { Text(label) }, lineLimits = TextFieldLineLimits.SingleLine, isError = invalid,
        inputTransformation = { if (length > 2 || !asCharSequence().all { it in '0'..'9' }) revertAllChanges() },
        textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center,
            fontSize = 28.sp, lineHeight = 36.sp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = action))
}

@Composable
private fun Screen.ClockWheels(hour: Int, minute: Int, selectHour: (Int) -> Unit, selectMinute: (Int) -> Unit) {
    val slot = with(LocalDensity.current) { maxOf(50.dp, 38.sp.toDp()) }
    val hours = t("Giờ", "Hours")
    val minutes = t("Phút", "Minutes")
    Column(Modifier.fillMaxWidth().clip(GroupShape).background(paints.surface).padding(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            listOf(hours, minutes).forEach { label ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Eyebrow(label) }
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(slot).background(paints.mint, SmallShape))
            Row(Modifier.fillMaxWidth()) {
                Wheel(hours, hour, 24, slot, selectHour)
                Wheel(minutes, minute, 60, slot, selectMinute)
            }
            Text(":", color = paints.accent, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun RowScope.Wheel(label: String, initial: Int, count: Int, slot: Dp, select: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val scope = rememberCoroutineScope()
    val pixels = with(LocalDensity.current) { slot.roundToPx() }
    val current by remember(state, pixels) {
        derivedStateOf {
            (state.firstVisibleItemIndex + if (2 * state.firstVisibleItemScrollOffset >= pixels) 1 else 0)
                .coerceIn(0, count - 1)
        }
    }
    LaunchedEffect(current) { select(current) }
    fun scrollTo(index: Int) {
        scope.launch { state.animateScrollToItem(index.coerceIn(0, count - 1)) }
    }
    LazyColumn(
        Modifier.weight(1f).height(slot * 5).semantics {
            contentDescription = label
            stateDescription = current.two()
            progressBarRangeInfo = ProgressBarRangeInfo(current.toFloat(), 0f..(count - 1).toFloat(), count - 2)
            setProgress { scrollTo(it.roundToInt()); true }
        },
        state = state, contentPadding = PaddingValues(vertical = slot * 2),
        flingBehavior = rememberSnapFlingBehavior(state),
    ) {
        items(count) { index ->
            val distance = abs(current - index)
            Box(Modifier.fillMaxWidth().height(slot).clickable { scrollTo(index) },
                contentAlignment = Alignment.Center) {
                Text(index.two(), style = MaterialTheme.typography.titleLarge,
                    color = when (distance) {
                        0 -> paints.accent
                        1 -> paints.secondary
                        else -> paints.secondary.copy(alpha = .66f)
                    }, fontSize = if (distance == 0) 27.sp else 20.sp)
            }
        }
    }
}
