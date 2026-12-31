package dev.attention

private const val MINUTE = 60_000L

fun Schedule.length(): Int = (end - start + 1440) % 1440
fun Schedule.contains(minute: Int): Boolean = (minute - start + 1440) % 1440 < length()

fun Timer.remaining(at: Moment): Long = when {
    phase == Phase.IDLE -> 0
    pausedMs > 0 -> pausedMs
    else -> (endMs - at.nowMs).coerceIn(0L, durationMs)
}

fun AttentionState.pass(id: String, at: Moment, minutes: Int = 15): AttentionState =
    copy(passes = passes + (id to (at.nowMs + minutes.coerceIn(1, 120) * MINUTE)))

fun AttentionState.decision(id: String, at: Moment, granted: Boolean): Decision {
    if (!granted || !protection || id in apps[Group.ALLOW].orEmpty() ||
        (passes[id] ?: 0) > at.nowMs
    ) return Decision.ALLOW
    val focusing = timer.phase == Phase.FOCUS && timer.pausedMs == 0L && timer.remaining(at) > 0
    if (id in apps[Group.BLOCK].orEmpty() && (focusing || schedules.any { it.contains(at.minute) })) {
        return Decision.BLOCK
    }
    return if (id in apps[Group.PROMPT].orEmpty()) Decision.PROMPT else Decision.ALLOW
}

fun AttentionState.warningDue(at: Moment, minutes: Int?, granted: Boolean): Boolean =
    granted && usage && warnedDay != at.day && alertedDay != at.day && minutes != null &&
        minutes < budgetMinutes && minutes * 5 >= budgetMinutes * 4

fun AttentionState.budgetDue(at: Moment, minutes: Int?, granted: Boolean): Boolean =
    granted && usage && alertedDay != at.day && minutes != null && minutes >= budgetMinutes

// Focus spans at most two local dates. Split at the actual local midnight, even on DST days.
private fun AttentionState.credit(at: Moment): AttentionState {
    if (timer.phase != Phase.FOCUS || timer.pausedMs > 0) return this
    val start = timer.creditedUntilMs
    val end = minOf(at.nowMs, timer.endMs)
    if (end <= start) return this
    val totals = focusMs.toMutableMap()
    fun add(day: Int, ms: Long) {
        if (ms > 0) totals[day] = (totals[day] ?: 0L) + ms
    }
    // If the host slept for multiple days, infer the earlier day from the last midnight.
    var cursor = start
    while (cursor < end) {
        val daysAgo = maxOf(0, (at.midnightMs - cursor + 86_399_999L) / 86_400_000L)
        val next = if (daysAgo == 0L) end else minOf(end, at.midnightMs - (daysAgo - 1) * 86_400_000L)
        add(at.day - daysAgo.toInt(), next - cursor)
        cursor = next
    }
    return copy(focusMs = totals, timer = timer.copy(creditedUntilMs = end))
}

fun AttentionState.focusTotals(at: Moment): Map<Int, Long> = tick(at).credit(at).focusMs

/** Only write at transitions, never on every displayed second. */
fun AttentionState.tick(at: Moment): AttentionState {
    var state = this
    if (goalDay != at.day && goal.isNotEmpty()) state = state.copy(goal = "", goalDay = -1)
    if (passes.values.any { it <= at.nowMs }) state = state.copy(passes = passes.filterValues { it > at.nowMs })
    if (timer.phase != Phase.IDLE && timer.pausedMs == 0L && timer.endMs <= at.nowMs) {
        val restMs = breakMinutes * MINUTE
        val end = timer.endMs + restMs
        val next = if (timer.phase == Phase.FOCUS && end > at.nowMs) {
            Timer(Phase.BREAK, end, durationMs = restMs)
        } else Timer()
        state = state.credit(at).copy(timer = next)
    }
    if (state.focusMs.keys.any { it < at.day - 6 }) {
        state = state.copy(focusMs = state.focusMs.filterKeys { it >= at.day - 6 })
    }
    return state
}

fun AttentionState.start(at: Moment): AttentionState {
    val state = tick(at)
    if (state.timer.phase != Phase.IDLE) return state
    val duration = focusMinutes.coerceIn(1, 120) * MINUTE
    return state.copy(timer = Timer(Phase.FOCUS, at.nowMs + duration, durationMs = duration, creditedUntilMs = at.nowMs))
}

fun AttentionState.pause(at: Moment): AttentionState {
    val state = tick(at).credit(at)
    if (state.timer.phase == Phase.IDLE || state.timer.pausedMs > 0) return state
    return state.copy(timer = state.timer.copy(pausedMs = state.timer.remaining(at), endMs = 0))
}

fun AttentionState.resume(at: Moment): AttentionState {
    val state = tick(at)
    if (state.timer.pausedMs == 0L) return state
    return state.copy(timer = state.timer.copy(endMs = at.nowMs + state.timer.pausedMs,
        pausedMs = 0, creditedUntilMs = at.nowMs))
}

fun AttentionState.stop(at: Moment): AttentionState = tick(at).credit(at).copy(timer = Timer())

fun AttentionState.clearHistory(at: Moment): AttentionState = tick(at).let { state ->
    state.copy(focusMs = emptyMap(), goal = "", goalDay = -1,
        timer = if (state.timer.phase == Phase.FOCUS) state.timer.copy(creditedUntilMs = at.nowMs) else state.timer)
}
