package dev.attention

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val SmallShape = RoundedCornerShape(14.dp)
internal val GroupShape = RoundedCornerShape(22.dp)

@Composable
internal fun Note(text: String, color: Color = paints.secondary, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
internal fun Eyebrow(text: String, color: Color = paints.secondary) {
    Text(text.uppercase(), color = color, style = MaterialTheme.typography.labelSmall)
}

@Composable
internal fun ActionIcon(icon: Glyph, label: String, action: () -> Unit, tint: Color = paints.ink,
                        size: Dp = 23.dp, enabled: Boolean = true, fill: Color = Color.Transparent) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(fill)
        .semantics { contentDescription = label }
        .clickable(enabled, role = Role.Button, onClick = action), contentAlignment = Alignment.Center) {
        Symbol(icon, size, tint.copy(alpha = if (enabled) 1f else .35f))
    }
}

@Composable
internal fun Primary(
    label: String, action: () -> Unit, modifier: Modifier = Modifier, icon: Glyph? = null,
    fill: Color = paints.accent, ink: Color = paints.onAccent, enabled: Boolean = true, solid: Boolean = false,
) {
    Row(modifier.clip(RoundedCornerShape(18.dp)).background(if (enabled) fill else paints.quiet)
        .clickable(enabled, role = Role.Button, onClick = action)
        .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        val color = if (enabled) ink else paints.secondary
        if (icon != null) Symbol(icon, 19.dp, color, weight = 2f, solid = solid)
        Text(label, style = MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun Section(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, Modifier.padding(start = 2.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium)
        Column(Modifier.fillMaxWidth().clip(GroupShape).background(paints.surface), content = content)
    }
}

@Composable
internal fun Rule(inset: Dp = 52.dp) {
    HorizontalDivider(Modifier.padding(start = inset, end = 16.dp), color = paints.stroke, thickness = .8.dp)
}

@Composable
internal fun Option(
    icon: Glyph, title: String, detail: String? = null, tint: Color = paints.accent,
    destructive: Boolean = false, action: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    OptionLine(icon, title, detail, tint, destructive,
        if (action != null) Modifier.clickable(role = Role.Button, onClick = action) else Modifier) {
        trailing?.invoke()
        if (action != null) Symbol(Glyph.ChevronRight, 18.dp, paints.secondary)
    }
}

@Composable
internal fun Toggle(icon: Glyph, title: String, detail: String?, checked: Boolean, change: (Boolean) -> Unit) {
    OptionLine(icon, title, detail, paints.accent, false,
        Modifier.toggleable(checked, role = Role.Switch, onValueChange = change)) {
        Switch(checked, null)
    }
}

@Composable
private fun OptionLine(
    icon: Glyph, title: String, detail: String?, tint: Color, destructive: Boolean,
    modifier: Modifier, trailing: @Composable () -> Unit,
) {
    Row(modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Symbol(icon, 22.dp, if (destructive) paints.danger else tint)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (destructive) paints.danger else paints.ink)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = paints.secondary)
        }
        trailing()
    }
}

@Composable
internal fun Segments(
    labels: List<String>, selected: Int, icons: List<Glyph> = emptyList(), choose: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(16.dp))
        .background(paints.quiet).padding(4.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        labels.forEachIndexed { i, text ->
            val active = selected == i
            val color = if (active) paints.onAccent else paints.secondary
            Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                .background(if (active) paints.accent else Color.Transparent)
                .selectable(active, role = Role.RadioButton, onClick = { choose(i) }).padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally) {
                icons.getOrNull(i)?.let { Symbol(it, 20.dp, color) }
                Text(text, style = MaterialTheme.typography.titleSmall, color = color, textAlign = TextAlign.Center,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Screen.Sheet(
    title: String, dismiss: () -> Unit, search: Boolean = false, back: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheet, properties = sheetProperties(paints.dark, data.hideGoal),
        sheetMaxWidth = MaxWidth,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), containerColor = paints.paper,
        contentColor = paints.ink, scrimColor = Color(0x83031110), dragHandle = null) {
        SheetWindow(paints.dark, back)
        Box(Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally)
            .size(40.dp, 4.dp).background(paints.stroke, CircleShape))
        val typing = search && WindowInsets.ime.getBottom(LocalDensity.current) > 0
        if (typing) Spacer(Modifier.height(8.dp))
        else Row(Modifier.fillMaxWidth().padding(start = Gutter, end = 12.dp, top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (back != null) ActionIcon(Glyph.ArrowLeft, t("Quay lại", "Go back"), back)
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            ActionIcon(Glyph.X, t("Đóng", "Close"), dismiss)
        }
        val body = Modifier.fillMaxWidth().weight(1f, fill = false)
        val scrollState = key(back != null) { rememberScrollState() }
        Column((if (search) body else body.verticalScroll(scrollState))
            .padding(horizontal = Gutter).padding(bottom = if (typing) 8.dp else 22.dp),
            verticalArrangement = Arrangement.spacedBy(if (typing) 8.dp else 16.dp), content = content)
    }
}

@Composable
internal fun Screen.Confirm(
    title: String, body: String, confirm: String, dismiss: () -> Unit, destructive: Boolean = false,
    action: () -> Unit,
) {
    Sheet(title, dismiss) {
        ConfirmActions(body, confirm, dismiss, destructive) { action(); dismiss() }
    }
}

@Composable
internal fun Screen.ConfirmActions(
    body: String, confirm: String, cancel: () -> Unit, destructive: Boolean = false, action: () -> Unit,
) {
    Note(body)
    Primary(confirm, action, Modifier.fillMaxWidth(),
        fill = if (destructive) paints.danger else paints.accent,
        ink = if (destructive && !paints.dark) Color.White else paints.onAccent)
    Primary(t("Hủy", "Cancel"), cancel, Modifier.fillMaxWidth(), fill = paints.quiet, ink = paints.ink)
}

@OptIn(ExperimentalMaterial3Api::class)
internal expect fun sheetProperties(dark: Boolean, secure: Boolean): ModalBottomSheetProperties

@Composable
internal expect fun SheetWindow(dark: Boolean, back: (() -> Unit)?)
