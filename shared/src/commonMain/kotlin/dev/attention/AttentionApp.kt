package dev.attention

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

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
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val pages = rememberSaveableStateHolder()
    LaunchedEffect(screen) {
        while (true) {
            screen.refresh()
            delay(1_000)
        }
    }
    AttentionTheme(screen.data.appearance) {
        val dark = paints.dark
        LaunchedEffect(dark) { platform.applyBarStyle(dark) }
        with(screen) {
            val titles = listOf(t("Hôm nay", "Today"), t("Bảo vệ", "Protect"), t("Báo cáo", "Insights"))
            Column(Modifier.fillMaxSize().background(paints.paper)) {
                Box(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(
                    WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                ), contentAlignment = Alignment.TopCenter) {
                    pages.SaveableStateProvider(tab) {
                        if (tab == 0) Today({ tab = 1 }, { tab = 2 }, { settings = true })
                        else Column(Modifier.widthIn(max = MaxWidth).fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = Gutter).padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            PageHeader(titles[tab], { tab = 0 }, { settings = true })
                            if (tab == 1) Protection() else Insights { tab = 0 }
                        }
                    }
                }
                Navigation(tab, titles) { tab = it }
            }
            if (settings) Settings { settings = false }
        }
    }
}

@Composable
private fun Screen.PageHeader(title: String, timer: () -> Unit, settings: () -> Unit) {
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
            ActionIcon(Glyph.Settings, t("Cài đặt", "Settings"), settings)
        }
        if (data.timer.phase != Phase.IDLE) {
            val label = when {
                data.timer.pausedMs > 0 -> t("Đã tạm dừng", "Paused")
                data.timer.phase == Phase.BREAK -> t("Đang nghỉ", "On break")
                else -> t("Đang tập trung", "Focusing")
            }
            Row(Modifier.padding(top = 6.dp).fillMaxWidth().clip(SmallShape).background(paints.mint)
                .clickable(role = Role.Button, onClick = timer).heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Symbol(Glyph.Timer, 18.dp, paints.accent)
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = paints.accent)
                Text(countdown(data.timer.remaining(now)), style = MaterialTheme.typography.titleSmall,
                    color = paints.accent)
                Symbol(Glyph.ChevronRight, 16.dp, paints.accent)
            }
        }
    }
}

@Composable
private fun Navigation(index: Int, titles: List<String>, choose: (Int) -> Unit) {
    val icons = listOf(Glyph.Timer, Glyph.ShieldCheck, Glyph.ChartNoAxesColumn)
    val bg = paints.forest
    Column(Modifier.fillMaxWidth().background(bg).windowInsetsPadding(
        WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    ), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(color = Cream.copy(alpha = .095f), thickness = .7.dp)
        Row(Modifier.widthIn(max = MaxWidth).fillMaxWidth().selectableGroup().padding(horizontal = 12.dp)) {
            titles.forEachIndexed { i, title ->
                val active = i == index
                val ink = if (active) Pollen else Cream.copy(alpha = .76f)
                Column(Modifier.weight(1f).selectable(active, role = Role.Tab, onClick = { choose(i) })
                    .padding(top = 1.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.padding(bottom = 4.dp).size(24.dp, 3.dp).background(if (active) Pollen else bg, CircleShape))
                    Symbol(icons[i], 23.dp, ink, if (active) 2.2f else 1.7f)
                    Text(title, color = ink, style = MaterialTheme.typography.labelMedium,
                        fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
}
