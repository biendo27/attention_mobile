package dev.attention

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val Ink = Color(0xff103f42)
internal val Teal = Color(0xff126a65)
internal val Muted = Color(0xff476665)
internal val Paper = Color(0xfff6f7ef)
private val palette = lightColorScheme(
    primary = Teal, onPrimary = Color.White, background = Paper, surface = Paper,
    onSurface = Ink, onBackground = Ink, onSurfaceVariant = Muted,
    secondaryContainer = Color(0xffd6ebe1), onSecondaryContainer = Ink,
    surfaceContainerHigh = Paper, outline = Muted,
)

@Stable
internal class Screen(val host: AttentionPlatform) {
    var now by mutableStateOf(host.moment())
        private set
    var data by mutableStateOf(host.read().tick(now))
        private set
    var access by mutableStateOf(Access.entries.associateWith(host::status))
        private set
    var counts by mutableStateOf(emptyMap<Group, Int>())
        private set
    fun t(vi: String, en: String) = if (data.language == "vi") vi else en
    fun selected(group: Group) = if (host.isIos) counts[group] ?: 0 else data.apps[group].orEmpty().size
    fun change(edit: AttentionState.(Moment) -> AttentionState) {
        val at = host.moment()
        now = at
        data = host.update { it.tick(at).edit(at) }
    }
    fun refresh() {
        now = host.moment()
        val stored = host.read()
        if (stored.tick(now) != stored) change { this } else data = stored
        access = Access.entries.associateWith(host::status)
        if (host.isIos) counts = Group.entries.associateWith(host::selectedCount)
    }
}

@Composable
fun AttentionApp(platform: AttentionPlatform) {
    val screen = remember(platform) { Screen(platform) }
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(screen) {
        while (true) {
            screen.refresh()
            delay(1_000)
        }
    }
    MaterialTheme(colorScheme = palette) {
        val titles = with(screen) {
            listOf(t("Hôm nay", "Today"), t("Bảo vệ", "Protect"), t("Báo cáo", "Insights"), t("Cài đặt", "Settings"))
        }
        Column(Modifier.fillMaxSize().background(Paper)) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                key(tab) {
                    if (tab == 0) screen.Today { tab = 1 }
                    else Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().statusBarsPadding()
                        .verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(titles[tab], color = Ink, fontFamily = FontFamily.Serif, fontSize = 35.sp)
                        when (tab) {
                            1 -> screen.Protection()
                            2 -> screen.Insights()
                            else -> screen.Settings()
                        }
                    }
                }
            }
            NavigationBar(containerColor = Paper, tonalElevation = 0.dp) {
                titles.forEachIndexed { index, title ->
                    NavigationBarItem(tab == index, { tab = index }, icon = {
                        Symbol(index, if (tab == index) Teal else Muted)
                    }, label = { Text(title, fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Normal) })
                }
            }
        }
    }
}

@Composable
private fun Symbol(index: Int, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24
        val stroke = Stroke(1.8f * u, cap = StrokeCap.Round)
        when (index) {
            0 -> drawPath(Path().apply {
                moveTo(3*u, 10*u); lineTo(12*u, 3*u); lineTo(21*u, 10*u)
                lineTo(21*u, 21*u); lineTo(15*u, 21*u); lineTo(15*u, 14*u)
                lineTo(9*u, 14*u); lineTo(9*u, 21*u); lineTo(3*u, 21*u); close()
            }, color, style = stroke)
            1 -> drawPath(Path().apply {
                moveTo(12*u, 2*u); lineTo(21*u, 6*u)
                cubicTo(21*u, 14*u, 20*u, 18*u, 12*u, 22*u)
                cubicTo(4*u, 18*u, 3*u, 14*u, 3*u, 6*u); close()
            }, color, style = stroke)
            2 -> listOf(13, 5, 9).forEachIndexed { i, y ->
                val x = (5 + 7*i)*u
                drawLine(color, Offset(x, y*u), Offset(x, 20*u), 3*u, StrokeCap.Round)
            }
            else -> {
                drawCircle(color, 7*u, style = stroke)
                drawCircle(color, 2.5f*u, style = stroke)
                repeat(8) {
                    val ray = Offset(cos(it*PI/4).toFloat(), sin(it*PI/4).toFloat())
                    drawLine(color, center + ray * (7*u), center + ray * (10*u), 2*u, StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
internal fun Heading(text: String) = Text(text, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)

@Composable
internal fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = Muted)
