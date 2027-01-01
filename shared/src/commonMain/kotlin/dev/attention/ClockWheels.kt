package dev.attention

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun Screen.ClockWheels(hour: Int, minute: Int, selectHour: (Int) -> Unit, selectMinute: (Int) -> Unit) {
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
