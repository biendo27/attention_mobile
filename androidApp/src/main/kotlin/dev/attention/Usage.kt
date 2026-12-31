package dev.attention

import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.UserManager
import java.time.LocalDate
import java.time.ZoneId

// Count the union of foreground intervals, including multi-window use, once per local day.
internal class UsageWindow(private val start: Long, private val end: Long) {
    // Android exposes resume/pause pairs but no public activity instance ID.
    private val active = mutableMapOf<String, Int>()
    private var opened = start
    private var total = 0L
    private var observed = false

    fun event(time: Long, app: String?, type: Int) {
        if (time >= end) return
        if (time >= start) observed = true
        val wasOpen = active.isNotEmpty()
        when (type) {
            Event.ACTIVITY_RESUMED -> if (app != null) active[app] = active.getOrDefault(app, 0) + 1
            Event.ACTIVITY_PAUSED -> if (app != null) {
                val remaining = active.getOrDefault(app, 0) - 1
                if (remaining > 0) active[app] = remaining else active.remove(app)
            }
            Event.SCREEN_NON_INTERACTIVE, Event.KEYGUARD_SHOWN, Event.DEVICE_SHUTDOWN -> active.clear()
        }
        if (!wasOpen && active.isNotEmpty()) opened = maxOf(start, time)
        if (wasOpen && active.isEmpty()) total += (time - opened).coerceAtLeast(0L)
    }

    fun minutes(): Int? {
        if (!observed && active.isEmpty()) return null
        return ((total + if (active.isEmpty()) 0L else end - opened) / 60_000L).toInt()
    }
}

internal fun Context.report(days: Int): Map<Int, Int> {
    val snapshot = state()
    val since = prefs.getLong("since", 0L)
    val ids = snapshot.apps[Group.BUDGET].orEmpty()
    if (!snapshot.usage || since <= 0 || ids.isEmpty() || !granted(Access.USAGE) ||
        !getSystemService(UserManager::class.java).isUserUnlocked) return emptyMap()
    val now = now()
    val zone = ZoneId.systemDefault()
    fun midnight(day: Int) = LocalDate.ofEpochDay(day.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
    val windows = (now.day - days + 1..now.day).mapNotNull { day ->
        val start = maxOf(midnight(day), since)
        val end = minOf(midnight(day + 1), now.nowMs)
        if (start < end) day to UsageWindow(start, end) else null
    }.toMap()
    if (windows.isEmpty()) return emptyMap()
    // Include cross-midnight sessions, but never query before consent or history deletion.
    val start = maxOf(midnight(windows.keys.first() - 1), since)
    val events = try {
        getSystemService(UsageStatsManager::class.java).queryEvents(start, now.nowMs)
    } catch (_: SecurityException) {
        null
    } ?: return emptyMap()
    val event = Event()
    while (events.getNextEvent(event)) {
        val selected = event.packageName?.takeIf { it in ids }
        for (window in windows.values) window.event(event.timeStamp, selected, event.eventType)
    }
    if (!granted(Access.USAGE) || since != prefs.getLong("since", 0L)) return emptyMap()
    return windows.mapNotNull { (day, window) -> window.minutes()?.let { day to it } }.toMap()
}
