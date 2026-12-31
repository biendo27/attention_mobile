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
            val title = when {
                current.hideGoal -> "Attention"
                current.goal.isBlank() -> current.say("Set today’s priority", "Đặt ưu tiên hôm nay")
                current.goalDone -> "✓ " + current.goal
                else -> current.goal
            }
            val timer = current.timer
            val label = when {
                timer.phase == Phase.IDLE -> current.say("Start focus", "Tập trung") + " · " +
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
            widgets.updateAppWidget(ids, RemoteViews(context.packageName, R.layout.goal).apply {
                setTextViewText(R.id.priority, title)
                setTextViewText(R.id.focus, label)
                setOnClickPendingIntent(R.id.priority, open)
                setOnClickPendingIntent(R.id.focus, if (timer.phase == Phase.IDLE) start else open)
            })
            val next = minOf(at.nextMidnightMs, timer.endMs.takeIf { it > at.nowMs } ?: Long.MAX_VALUE)
            alarm.set(AlarmManager.RTC, next, redraw)
        }
    }
}
