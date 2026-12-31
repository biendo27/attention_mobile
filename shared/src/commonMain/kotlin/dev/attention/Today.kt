package dev.attention

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun Int.two() = toString().padStart(2, '0')

@Composable
internal fun Screen.Today(reviewProtection: () -> Unit) {
    var goalEditor by remember { mutableStateOf(false) }
    var timeEditor by remember { mutableStateOf(false) }
    val timer = data.timer
    val idle = timer.phase == Phase.IDLE
    val paused = timer.pausedMs > 0
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = maxHeight.coerceAtLeast(560.dp)
        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Landscape(Modifier.matchParentSize())
            Column(Modifier.widthIn(max = 540.dp).fillMaxWidth().align(Alignment.TopCenter)
                .heightIn(min = height).statusBarsPadding().padding(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Attention", Modifier.weight(1f), color = Ink, fontFamily = FontFamily.Serif, fontSize = 28.sp)
                    TextButton({ timeEditor = true }, enabled = idle,
                        colors = ButtonDefaults.textButtonColors(disabledContentColor = Muted)) {
                        Text("${data.focusMinutes} / ${data.breakMinutes} " + t("phút", "min"),
                            Modifier.semantics { contentDescription = t("Thời lượng phiên", "Session lengths") })
                    }
                }
                Row(Modifier.fillMaxWidth().background(Color.White.copy(.64f), RoundedCornerShape(18.dp))
                    .padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { goalEditor = true }.padding(vertical = 12.dp)) {
                        Text(t("ƯU TIÊN HÔM NAY", "TODAY’S PRIORITY"), color = Muted, fontSize = 11.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                        Text(data.goal.ifBlank { t("Đặt một mục tiêu", "Set a goal") }, color = Ink,
                            fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            textDecoration = if (data.goalDone) TextDecoration.LineThrough else null)
                    }
                    if (data.goal.isBlank()) TextButton({ goalEditor = true }) { Text(t("Thêm", "Add")) }
                    else {
                        val mark = t("Hoàn thành mục tiêu", "Goal completed")
                        Checkbox(data.goalDone, { change { _ -> copy(goalDone = it) } },
                            Modifier.semantics { contentDescription = mark })
                    }
                }
                if (data.protection && access[Access.PROTECTION] != Grant.GRANTED) {
                    TextButton(reviewProtection) {
                        Text(t("Bảo vệ chưa hoạt động · Kiểm tra quyền", "Protection inactive · Review access"),
                            color = Color(0xff853920), fontWeight = FontWeight.SemiBold)
                    }
                } else Spacer(Modifier.height((height * .045f).coerceAtMost(40.dp)))
                val total = if (idle) data.focusMinutes * 60_000L else timer.durationMs
                val remain = if (idle) total else timer.remaining(now)
                val seconds = ((remain + 999) / 1000).toInt()
                val label = when {
                    paused -> t("ĐÃ TẠM DỪNG", "PAUSED")
                    timer.phase == Phase.BREAK -> t("NGHỈ NGƠI", "BREAK")
                    else -> t("TẬP TRUNG", "FOCUS")
                }
                Dial(label, seconds, remain.toFloat() / total.coerceAtLeast(1),
                    Modifier.size((height*.36f).coerceIn(192.dp, 300.dp)))
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.height(48.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!idle) Button({ change { stop(it) } }, Modifier.heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColors(Ink, Color.White)) { Text(t("Dừng", "Stop")) }
                    Button({
                        change { at -> when {
                            idle -> start(at)
                            paused -> resume(at)
                            else -> pause(at)
                        } }
                    }, Modifier.weight(1f).heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColors(Color(0xffffe1af), Ink)) {
                        Text(when {
                            idle -> t("Bắt đầu tập trung", "Start focus")
                            paused -> t("Tiếp tục", "Resume")
                            else -> t("Tạm dừng", "Pause")
                        }, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                val minutes = (data.focusTotals(now)[now.day] ?: 0L) / 60_000
                Text(t("Hôm nay  ·  $minutes phút tập trung", "Today  ·  $minutes min focused"),
                    color = Color.White, fontSize = 14.sp)
            }
        }
    }
    if (goalEditor) {
        var text by remember { mutableStateOf(data.goal) }
        EditDialog(t("Ưu tiên hôm nay", "Today’s priority"), true, { goalEditor = false }, {
            change { copy(goal = text.trim(), goalDay = it.day, goalDone = false) }
        }) {
            OutlinedTextField(text, { text = it.take(140) }, label = { Text(t("Mục tiêu", "Goal")) }, maxLines = 4)
            Note(t("Để trống để xóa. Mục tiêu đặt lại lúc nửa đêm.", "Clear to remove. Your goal resets at midnight."))
        }
    }
    if (timeEditor) {
        var focus by remember { mutableStateOf(data.focusMinutes.toString()) }
        var rest by remember { mutableStateOf(data.breakMinutes.toString()) }
        val min = if (host.isIos && data.protection) 15 else 1
        EditDialog(t("Thời lượng (phút)", "Session lengths (min)"),
            focus.toIntOrNull() in min..120 && rest.toIntOrNull() in 1..60, { timeEditor = false }, {
                change { copy(focusMinutes = focus.toInt(), breakMinutes = rest.toInt()) }
            }) {
            NumberField(t("Tập trung", "Focus") + " ($min–120)", focus) { focus = it }
            NumberField(t("Tự động nghỉ", "Auto break") + " (1–60)", rest) { rest = it }
        }
    }
}

@Composable
private fun Dial(label: String, seconds: Int, fraction: Float, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().padding(8.dp)) {
            val arc = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Color.White.copy(.32f))
            drawArc(Ink.copy(.17f), 130f, 280f, false, style = arc)
            drawArc(Teal, 130f, 280f*fraction, false, style = arc)
            val angle = (130 + 280*fraction) * PI / 180
            val dot = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (size.width/2)
            drawCircle(Ink, 7.dp.toPx(), dot)
            drawCircle(Color(0xffffdf9b), 4.dp.toPx(), dot)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Ink, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("${(seconds/60).two()}:${(seconds%60).two()}", color = Ink, fontSize = if (seconds >= 6000) 43.sp else 55.sp,
                fontWeight = FontWeight.Light, letterSpacing = (-2).sp, maxLines = 1)
        }
    }
}

@Composable
internal fun Screen.EditDialog(title: String, valid: Boolean, dismiss: () -> Unit, save: () -> Unit,
                               content: @Composable ColumnScope.() -> Unit) {
    AlertDialog(dismiss, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content)
    }, confirmButton = { TextButton({ save(); dismiss() }, enabled = valid) { Text(t("Lưu", "Save")) } },
        dismissButton = { TextButton(dismiss) { Text(t("Hủy", "Cancel")) } })
}

@Composable
internal fun NumberField(label: String, text: String, change: (String) -> Unit) {
    OutlinedTextField(text, { change(it.filter(Char::isDigit).take(4)) },
        label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
}
