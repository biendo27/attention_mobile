package dev.attention

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

private const val START = 150f
private const val SWEEP = 240f
private const val RADIUS = .438f
private const val CENTER_Y = .472f

internal fun Int.two() = toString().padStart(2, '0')
internal fun clockText(minute: Int) = "${(minute / 60).two()}:${(minute % 60).two()}"

internal fun countdown(ms: Long): String {
    val seconds = ((ms.coerceAtLeast(0) + 999) / 1000).toInt()
    return "${(seconds / 60).two()}:${(seconds % 60).two()}"
}

// Map a finger angle onto the printed scale. Leave the gap below the clock inactive.
internal fun dialMinutes(x: Float, y: Float, minimum: Int): Int? {
    val degrees = (atan2(y, x) * 180 / PI + 360 - START) % 360
    if (degrees > SWEEP + 7 && degrees < 353) return null
    val turn = if (degrees >= 353) 0.0 else degrees / SWEEP
    return ((turn * 24).roundToInt() * 5).coerceIn(minimum, 120)
}

@Composable
internal fun Screen.Dial(width: Dp, edit: () -> Unit) {
    val timer = data.timer
    val idle = timer.phase == Phase.IDLE
    val paused = timer.pausedMs > 0
    val rest = timer.phase == Phase.BREAK
    val minimum = if (host.isIos && data.protection) 15 else 1
    var preview by remember(idle) { mutableStateOf<Int?>(null) }
    val focus = preview ?: data.focusMinutes
    val time = if (idle) focus * 60_000L else timer.remaining(now)
    val fraction by animateFloatAsState(
        targetValue = if (idle) focus / 120f else time.toFloat() / timer.durationMs.coerceAtLeast(1),
        animationSpec = if (preview != null) snap() else tween(360),
        label = "Focus progress",
    )
    val label = when {
        paused -> t("Tạm dừng", "Paused")
        rest -> t("Nghỉ ngơi", "Break")
        else -> t("Tập trung", "Focus")
    }
    val settings = t("Chỉnh thời lượng", "Edit durations")
    val description = t("$focus phút", "$focus minutes")
    val haptics = LocalHapticFeedback.current
    fun commit(minutes: Int) {
        change {
            if (this.timer.phase == Phase.IDLE) copy(focusMinutes = minutes.coerceIn(minimum, 120)) else this
        }
    }
    val input = if (!idle) Modifier else Modifier
        .semantics {
            contentDescription = settings
            stateDescription = description
            progressBarRangeInfo = ProgressBarRangeInfo(focus.toFloat(), minimum.toFloat()..120f)
            setProgress { commit(it.roundToInt()); true }
            onClick(settings) { edit(); true }
        }
        .pointerInput(minimum) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val center = Offset(size.width * .5f, size.width * CENTER_Y)
                val origin = down.position - center
                if (abs(origin.getDistance() - size.width * RADIUS) > 23.dp.toPx()) return@awaitEachGesture
                val first = dialMinutes(origin.x, origin.y, minimum) ?: return@awaitEachGesture
                down.consume()
                preview = first
                try {
                    val finished = drag(down.id) { pointer ->
                        val offset = pointer.position - center
                        val next = dialMinutes(offset.x, offset.y, minimum)
                        if (next != null && next != preview) {
                            preview = next
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        pointer.consume()
                    }
                    if (finished) preview?.let(::commit)
                } finally {
                    preview = null
                }
            }
        }
    val scheme = paints
    val dial = when {
        paused -> scheme.secondary
        rest -> scheme.warning
        else -> scheme.accent
    }
    Box(Modifier.size(width, width * .82f), contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.matchParentSize().then(input)) {
            val radius = size.width * RADIUS
            val pivot = Offset(size.width / 2, size.width * CENTER_Y)
            val corner = pivot - Offset(radius, radius)
            val bounds = Size(radius * 2, radius * 2)
            fun unit(turn: Float): Offset {
                val angle = (START + turn * SWEEP) * PI / 180
                return Offset(cos(angle).toFloat(), sin(angle).toFloat())
            }
            val stroke = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round)
            drawArc(scheme.ink.copy(alpha = .13f), START, SWEEP, false, corner, bounds, style = stroke)
            drawArc(dial, START, SWEEP * fraction, false, corner, bounds, style = stroke)
            for (i in 0..48) {
                val major = i % 6 == 0
                val ray = unit(i / 48f)
                val inner = radius - (if (major) 20.dp else 15.dp).toPx()
                drawLine(dial.copy(alpha = if (major) .74f else .36f), pivot + ray * inner,
                    pivot + ray * (radius - 10.dp.toPx()), (if (major) 1.7.dp else 1.dp).toPx(), StrokeCap.Round)
            }
            val sun = pivot + unit(fraction) * radius
            if (idle) drawCircle(scheme.sun.copy(alpha = .15f), 17.dp.toPx(), sun)
            drawCircle(scheme.paper, (if (idle) 11.dp else 8.dp).toPx(), sun)
            drawCircle(scheme.sun, (if (idle) 8.5.dp else 5.5.dp).toPx(), sun)
        }
        val density = LocalDensity.current
        val digits = with(density) { (width * if (time > 5_999_000L) .177f else .207f).toSp() }
        val action = if (idle) Modifier.clip(GroupShape).clickable(
            onClickLabel = settings, role = Role.Button, onClick = edit) else Modifier
        Column(Modifier.offset(y = width * (if (width < 240.dp) .19f else .215f)).then(action).padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(width * .112f), contentAlignment = Alignment.Center) {
                Text(label.uppercase(), color = dial, style = MaterialTheme.typography.labelSmall,
                    fontSize = with(density) { (width * .039f).coerceIn(11.dp, 14.dp).toSp() },
                    letterSpacing = with(density) { 2.dp.toSp() }, lineHeight = with(density) { 18.dp.toSp() })
            }
            Text(countdown(time), style = MaterialTheme.typography.titleLarge, color = scheme.ink,
                fontSize = digits, fontWeight = FontWeight.Medium, lineHeight = digits * 1.17f,
                letterSpacing = digits * -.065f, maxLines = 1)
        }
        if (idle && width >= 305.dp) {
            Row(Modifier.align(Alignment.BottomCenter).width(width * .80f).height(48.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(minimum.toString(), "120").forEach { value ->
                    Text(value, Modifier.clearAndSetSemantics { }, color = scheme.secondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = with(density) { 11.dp.toSp() })
                }
            }
        }
        val end = (now.minute + ((time + now.nowMs.mod(60_000)) / 60_000).toInt()) % 1440
        val hint = when {
            idle -> t("$focus / ${data.breakMinutes} phút", "$focus / ${data.breakMinutes} min")
            paused -> if (rest) t("Đang nghỉ", "On break") else t("Phiên tập trung", "Focus session")
            else -> t("Đến ${clockText(end)}", "Until ${clockText(end)}")
        }
        val hintAction = if (idle) Modifier.clip(CircleShape).clickable(
            role = Role.Button, onClickLabel = settings, onClick = edit) else Modifier
        Box(Modifier.align(Alignment.BottomCenter).then(hintAction).heightIn(min = 48.dp),
            contentAlignment = Alignment.Center) {
            Row(Modifier.then(if (idle) Modifier.background(scheme.mint, CircleShape) else Modifier)
                .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val color = if (idle) scheme.accent else scheme.secondary
                if (idle) Symbol(Glyph.SlidersHorizontal, 16.dp, color)
                val hintSize = with(density) { 14.sp.toDp().coerceAtMost(width * .063f).toSp() }
                Text(hint, style = MaterialTheme.typography.titleSmall, color = color,
                    fontSize = hintSize, lineHeight = hintSize * 1.35f,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
