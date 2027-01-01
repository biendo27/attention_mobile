package dev.attention

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun Screen.Today(protect: () -> Unit, insights: () -> Unit, settings: () -> Unit) {
    var goal by rememberSaveable { mutableStateOf(false) }
    var duration by rememberSaveable { mutableStateOf(false) }
    var stop by rememberSaveable { mutableStateOf(false) }
    val inactive = data.protection && access[Access.PROTECTION] != Grant.GRANTED
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 480.dp && maxWidth > maxHeight
        val tablet = wide && maxWidth >= 840.dp && maxHeight >= 500.dp
        val tall = maxHeight >= 645.dp
        val pageWidth = maxWidth
        val viewport = maxHeight
        val priority: @Composable ColumnScope.() -> Unit = {
            Priority({ goal = true }, tall)
            if (inactive) Inactive(protect)
        }
        Row(Modifier.fillMaxSize()) {
            if (wide) {
                val space = viewport - if (tablet) 190.dp else 50.dp
                val width = minOf(pageWidth * .5f - 8.dp, space / .82f, 430.dp).coerceAtLeast(194.dp)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).heightIn(min = viewport),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    BrandHeader(insights, settings, compact = !tablet,
                        markOnly = pageWidth / 2 / LocalDensity.current.fontScale < 234.dp)
                    if (tablet) {
                        Spacer(Modifier.height(20.dp))
                        priority()
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Dial(width) { duration = true }
                    }
                }
            }
            val frame = if (tablet) Modifier.padding(24.dp).clip(RoundedCornerShape(32.dp)) else Modifier
            Column(Modifier.weight(1f).fillMaxHeight().then(frame), horizontalAlignment = Alignment.CenterHorizontally) {
                if (tablet) Lake(Modifier.fillMaxWidth().weight(1f), framed = true)
                else SessionScene(Modifier.weight(1f), wide, {
                    if (!wide) BrandHeader(insights, settings, compact = !tall)
                    priority()
                }) { duration = true }
                Box(Modifier.fillMaxWidth().background(paints.forest).padding(
                    bottom = when { tablet -> 24.dp; tall -> 14.dp; else -> 8.dp }),
                    contentAlignment = Alignment.Center) { SessionButtons { stop = true } }
            }
        }
    }
    if (goal) GoalEditor { goal = false }
    if (duration && data.timer.phase == Phase.IDLE) Durations { duration = false }
    if (stop && data.timer.phase != Phase.IDLE) {
        val rest = data.timer.phase == Phase.BREAK
        Confirm(if (rest) t("Kết thúc giờ nghỉ?", "End your break?") else t("Dừng phiên này?", "End this session?"),
            if (rest) t("Bạn có thể bắt đầu phiên mới ngay.", "You can start another session right away.")
            else t("Thời gian đã tập trung vẫn được ghi lại.", "The time you’ve focused so far will still count."),
            t("Kết thúc", "End now"), { stop = false }, destructive = true) {
            change { stop(it) }
            stop = false
        }
    }
    LaunchedEffect(data.timer.phase) {
        if (data.timer.phase != Phase.IDLE) duration = false
        if (data.timer.phase == Phase.IDLE) stop = false
    }
}

@Composable
private fun Screen.BrandHeader(insights: () -> Unit, settings: () -> Unit, compact: Boolean, markOnly: Boolean = false) {
    val focused = data.focusTotals(now)[now.day] ?: 0L
    val minutes = if (focused in 1..59_999) "<1" else (focused / 60_000).toString()
    val amount = t("$minutes phút", "$minutes min")
    val description = t("Hôm nay đã tập trung $amount. Xem báo cáo", "Focused for $amount today. View insights")
    Row(Modifier.widthIn(max = MaxWidth).fillMaxWidth().padding(
        start = if (compact) 14.dp else Gutter, end = 10.dp,
        top = if (compact) 0.dp else 7.dp, bottom = if (compact) 0.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Mark(if (compact) 26.dp else 31.dp)
        Spacer(Modifier.width(8.dp))
        if (markOnly) Spacer(Modifier.weight(1f))
        else Text("Attention", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
            letterSpacing = (-.8).sp, fontSize = with(LocalDensity.current) {
                (if (compact) 18.dp else 21.dp).toSp()
            }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = insights)
            .clearAndSetSemantics { contentDescription = description; onClick { insights(); true } }
            .heightIn(min = 48.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Symbol(Glyph.Leaf, 17.dp, paints.accent)
            Text(amount, color = paints.accent, style = MaterialTheme.typography.titleSmall)
        }
        ActionIcon(Glyph.Settings, t("Cài đặt", "Settings"), settings)
    }
}

@Composable
private fun Screen.Priority(edit: () -> Unit, tall: Boolean) {
    val blank = data.goal.isBlank()
    val label = if (blank) t("Thêm mục tiêu", "Add a goal") else t("Sửa mục tiêu", "Edit goal")
    Column(Modifier.widthIn(max = MaxWidth).fillMaxWidth().padding(
        horizontal = if (tall) Gutter else 12.dp, vertical = if (tall) 9.dp else 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Eyebrow(t("Ưu tiên hôm nay", "Today’s priority"))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            if (!blank) {
                val done = t("Hoàn thành mục tiêu", "Complete goal")
                Checkbox(data.goalDone, { value -> change { copy(goalDone = value) } },
                    Modifier.semantics { contentDescription = done })
            }
            Row(Modifier.weight(1f, fill = false).clip(SmallShape)
                .clickable(role = Role.Button, onClickLabel = label, onClick = edit)
                .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(data.goal.ifBlank { t("Đặt một mục tiêu", "Set a goal") }, Modifier.weight(1f, fill = false),
                    color = if (data.goalDone) paints.secondary else paints.ink,
                    style = when {
                        !tall -> MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp, lineHeight = 25.sp)
                        data.goal.length <= 36 -> MaterialTheme.typography.headlineMedium
                        else -> MaterialTheme.typography.headlineSmall
                    },
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (data.goalDone) TextDecoration.LineThrough else null)
                Symbol(Glyph.PencilLine, 18.dp, paints.accent)
            }
        }
    }
}

@Composable
private fun Screen.Inactive(protect: () -> Unit) {
    Row(Modifier.padding(horizontal = Gutter).clip(SmallShape).background(paints.warm)
        .clickable(role = Role.Button, onClick = protect).heightIn(min = 48.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Symbol(Glyph.ShieldExclamationPoint, 18.dp, paints.warning)
        Text(t("Chưa bảo vệ · Kiểm tra quyền", "Protection inactive · Review access"),
            Modifier.weight(1f, fill = false), color = paints.warning, style = MaterialTheme.typography.titleSmall)
        Symbol(Glyph.ChevronRight, 16.dp, paints.warning)
    }
}

/** Reserve the actions first. Measure real text before sizing the instrument and landscape. */
@Composable
private fun Screen.SessionScene(modifier: Modifier, wide: Boolean, header: @Composable ColumnScope.() -> Unit,
                                edit: () -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val viewport = maxHeight
        val gutter = if (viewport >= 590.dp) 14.dp else 0.dp
        Layout(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), content = {
            Column(Modifier.fillMaxWidth().padding(vertical = gutter), horizontalAlignment = Alignment.CenterHorizontally,
                content = header)
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val width = minOf(maxWidth - 12.dp, maxHeight * .635f, 378.dp).coerceAtLeast(210.dp)
                val lakeHeight = (maxHeight - if (wide) 0.dp else width * .82f).coerceAtMost(maxWidth * .675f)
                val centerY = (maxHeight - lakeHeight - width * .82f) / 2
                if (!wide) Box(Modifier.align(Alignment.TopCenter).padding(top = centerY.coerceAtLeast(0.dp))) {
                    Dial(width, edit)
                }
                Lake(Modifier.fillMaxWidth().height(lakeHeight).align(Alignment.BottomCenter))
            }
        }) { children, constraints ->
            val heading = children[0].measure(constraints)
            val space = maxOf(viewport.roundToPx() - heading.height, (if (wide) 88.dp else 248.dp).roundToPx())
            val art = children[1].measure(constraints.copy(minHeight = space, maxHeight = space))
            layout(constraints.maxWidth, heading.height + art.height) {
                heading.placeRelative(0, 0)
                art.placeRelative(0, heading.height)
            }
        }
    }
}

@Composable
private fun Screen.SessionButtons(stop: () -> Unit) {
    val idle = data.timer.phase == Phase.IDLE
    val paused = data.timer.pausedMs > 0
    val label = when {
        idle -> t("Bắt đầu tập trung", "Start focus")
        paused -> t("Tiếp tục", "Resume")
        else -> t("Tạm dừng", "Pause")
    }
    BoxWithConstraints(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
        val narrow = maxWidth / LocalDensity.current.fontScale < 330.dp
        val small = maxWidth / LocalDensity.current.fontScale < 235.dp
        val padding = if (narrow) 12.dp else Gutter
        Row(Modifier.fillMaxWidth().padding(horizontal = padding).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!idle) {
                val end = t("Dừng", "Stop")
                val border = Modifier.border(1.dp, Cream.copy(.5f), RoundedCornerShape(18.dp))
                if (small) {
                    Box(border.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Cream.copy(.09f))
                        .clickable(role = Role.Button, onClick = stop).semantics { contentDescription = end },
                        contentAlignment = Alignment.Center) { Symbol(Glyph.Square, 18.dp, Cream, solid = true) }
                } else {
                    Primary(end, stop, Modifier.weight(.85f).fillMaxHeight().then(border),
                        if (narrow) null else Glyph.Square, fill = Cream.copy(.09f), ink = Cream, solid = true)
                }
            }
            Primary(label, {
                change { at -> when {
                    idle -> start(at)
                    paused -> resume(at)
                    else -> pause(at)
                } }
            }, Modifier.weight(1.2f).fillMaxHeight(), when {
                small || (narrow && !idle) -> null
                idle || paused -> Glyph.Play
                else -> Glyph.Pause
            }, fill = Pollen, ink = Forest, solid = true)
        }
    }
}
