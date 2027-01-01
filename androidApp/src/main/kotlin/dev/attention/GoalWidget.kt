package dev.attention

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_IMMUTABLE
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.os.Build
import android.util.SizeF
import android.view.View
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class GoalWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val snapshot = context.change {
            if (intent.action == START) it.start(now()) else it
        }
        context.refresh(snapshot)
    }

    companion object {
        private const val START = "dev.attention.START_FOCUS"

        fun draw(context: Context, snapshot: AttentionState) {
            val widgets = AppWidgetManager.getInstance(context)
            val ids = widgets.getAppWidgetIds(ComponentName(context, GoalWidget::class.java))
            val alarm = context.getSystemService(AlarmManager::class.java)
            val redraw = PendingIntent.getBroadcast(context, 1,
                Intent(context, GoalWidget::class.java), FLAG_IMMUTABLE)
            if (ids.isEmpty()) {
                alarm.cancel(redraw)
                return
            }
            val at = now()
            val current = snapshot.tick(at)
            val open = PendingIntent.getActivity(context, 0,
                Intent(context, MainActivity::class.java), FLAG_IMMUTABLE)
            val start = PendingIntent.getBroadcast(context, 0,
                Intent(context, GoalWidget::class.java).setAction(START), FLAG_IMMUTABLE)
            val total = current.focusTotals(at)[at.day] ?: 0
            val focused = if (total in 1..59_999) "<1" else (total / 60_000).toString()
            val title = when {
                current.hideGoal -> current.say("Today · $focused min", "Hôm nay · $focused phút")
                current.goal.isBlank() -> current.say("Add a goal", "Thêm mục tiêu")
                current.goalDone -> "✓ " + current.goal
                else -> current.goal
            }
            val timer = current.timer
            val label = when {
                timer.phase == Phase.IDLE -> current.say("Start focus", "Tập trung") + "\n" +
                    current.focusMinutes + current.say(" min", " phút")
                timer.pausedMs > 0 -> current.say("Paused", "Đã tạm dừng")
                else -> {
                    val until = Instant.ofEpochMilli(timer.endMs).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                    val phase = if (timer.phase == Phase.FOCUS) current.say("Focus", "Tập trung")
                        else current.say("Rest", "Nghỉ")
                    phase + current.say(" until ", " đến ") + until
                }
            }
            val style = NativeStyle(context, context.isDark(current))
            fun layout(compact: Boolean = false, withArt: Boolean = false) = RemoteViews(
                context.packageName, if (compact) R.layout.goal_slim else R.layout.goal
            ).apply {
                setTextViewText(R.id.priority, title)
                setTextViewText(R.id.focus, label)
                val dark = style.dark
                setInt(R.id.widget, "setBackgroundResource", if (dark) R.drawable.widget_night else R.drawable.widget_paper)
                if (!compact) setTextColor(R.id.widget_name, style.accent)
                setTextColor(R.id.priority, style.ink)
                val icon = if (timer.phase == Phase.IDLE) R.drawable.widget_play else R.drawable.widget_timer
                if (compact) setTextViewCompoundDrawablesRelative(R.id.focus, icon, 0, 0, 0)
                else setImageViewResource(R.id.widget_icon, icon)
                setOnClickPendingIntent(if (compact) R.id.priority else R.id.summary, open)
                setOnClickPendingIntent(if (compact) R.id.focus else R.id.focus_panel, if (timer.phase == Phase.IDLE) start else open)
                if (withArt) {
                    setViewVisibility(R.id.widget_lake, View.VISIBLE)
                    setImageViewBitmap(R.id.widget_lake, style.lake(4))
                    setOnClickPendingIntent(R.id.widget_lake, open)
                }
            }
            val views = if (Build.VERSION.SDK_INT >= 31) RemoteViews(mapOf(
                SizeF(160f, 48f) to layout(compact = true),
                SizeF(160f, 88f) to layout(),
                SizeF(160f, 182f) to layout(withArt = true),
            )) else layout(compact = true)
            widgets.updateAppWidget(ids, views)
            val next = minOf(at.nextMidnightMs, timer.endMs.takeIf { it > at.nowMs } ?: Long.MAX_VALUE)
            alarm.set(AlarmManager.RTC, next, redraw)
        }
    }
}
