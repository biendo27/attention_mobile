package dev.attention

import kotlin.test.*

class RulesTest {
    private val base = AttentionState(goal = "A", goalDay = 0, goalDone = true)
    private fun at(min: Int, ms: Int = 0) =
        Moment(min * 60_000L + ms, min / 1440, min % 1440, min / 1440 * 86_400_000L)
    private val rules = base.copy(
        protection = true,
        apps = mapOf(Group.PROMPT to setOf("a", "b"), Group.BLOCK to setOf("a", "b", "c"),
            Group.ALLOW to setOf("b")),
        schedules = listOf(Schedule(1320, 120), Schedule(60, 180), Schedule(540, 600)),
    )

    @Test fun persistence() {
        val state = rules.pass("a", at(0)).start(at(2)).pause(at(3))
        assertEquals(state, decodeState(state.encode()))
        assertEquals(AttentionState(), decodeState(null))
        assertEquals(AttentionState(), decodeState("broken"))
        assertEquals("en", decodeState("""{"language":"en","unknown":3}""").language)
    }

    @Test fun sessionSurvivesLockAndStartsBreakExactlyOnce() {
        val state = base.start(at(0))
        assertEquals(state, state.start(at(1)))
        assertEquals(1L, state.timer.remaining(at(24, 59_999)))
        val rest = decodeState(state.encode()).tick(at(25))
        assertEquals(Phase.BREAK, rest.timer.phase)
        assertEquals(5 * 60_000L, rest.timer.remaining(at(25)))
        assertEquals(rest, rest.tick(at(26)))
        assertEquals(Phase.IDLE, rest.tick(at(30)).timer.phase)
        assertEquals(25 * 60_000L, state.tick(at(50)).focusMs[0])
    }

    @Test fun pauseResumeAndStopAreIdempotent() {
        val paused = base.start(at(0)).pause(at(4))
        assertEquals(paused, paused.pause(at(6)))
        assertEquals(21 * 60_000L, paused.timer.remaining(at(900)))
        assertEquals(mapOf(0 to 240_000L), paused.stop(at(100)).focusMs)
        val resumed = paused.resume(at(100))
        assertEquals(resumed, resumed.resume(at(101)))
        val stopped = resumed.stop(at(102))
        assertEquals(360_000L, stopped.focusMs[0])
        assertEquals(stopped, stopped.stop(at(110)))
    }

    @Test fun pausedBreakDoesNotIncreaseTotals() {
        val state = base.start(at(0)).tick(at(25)).pause(at(26)).resume(at(36))
        assertEquals(Phase.BREAK, state.tick(at(39)).timer.phase)
        assertEquals(Phase.IDLE, state.tick(at(40)).timer.phase)
        assertEquals(1_500_000L, state.focusTotals(at(40))[0])
    }

    @Test fun dateRolloverAndHistoryExpiry() {
        val session = base.start(at(1430))
        val midnight = session.tick(at(1440))
        assertEquals("", midnight.goal)
        assertFalse(midnight.goalDone)
        assertEquals(mapOf(0 to 600_000L), midnight.focusTotals(at(1440)))
        assertEquals(mapOf(0 to 600_000L, 1 to 900_000L), session.focusTotals(at(3 * 1440)))
        assertEquals(mapOf(1 to 900_000L), session.focusTotals(at(7 * 1440)))
        assertTrue(session.focusTotals(at(8 * 1440)).isEmpty())
    }

    @Test fun shortCalendarDayBoundarySurvivesLateWakeup() {
        val start = at(1375).copy(nextMidnightMs = 1380 * 60_000L)
        assertEquals(mapOf(0 to 300_000L, 1 to 1_200_000L), base.start(start).focusTotals(at(4000)))
    }

    @Test fun eraseWhileRunningOnlyCountsSubsequentTime() {
        val state = base.start(at(0)).clearHistory(at(10))
        assertEquals("", state.goal)
        assertTrue(state.focusTotals(at(10)).isEmpty())
        assertEquals(900_000L, state.tick(at(40)).focusMs[0])
    }

    @Test fun schedulesIncludeStartExcludeEndAndOverlap() {
        for (minute in listOf(1320, 1439, 0, 119, 120, 179, 540, 599)) {
            assertEquals(Decision.BLOCK, rules.decision("a", at(minute), true))
        }
        for (minute in listOf(180, 539, 600, 1319)) {
            assertEquals(Decision.PROMPT, rules.decision("a", at(minute), true))
        }
        assertFalse(Schedule(0, 0).contains(0))
        assertEquals(15, Schedule(1430, 5).length())
    }

    @Test fun overrideOrderAndRevocation() {
        val state = rules.start(at(200))
        assertEquals(Decision.ALLOW, state.decision("b", at(200), true))
        assertEquals(Decision.ALLOW, state.decision("a", at(200), false))
        assertEquals(Decision.ALLOW, state.copy(protection = false).decision("a", at(200), true))
        assertEquals(Decision.BLOCK, state.decision("a", at(200), true))
        assertEquals(Decision.PROMPT, state.pause(at(201)).decision("a", at(205), true))
        assertEquals(Decision.PROMPT, state.decision("a", at(225), true))
        val pass = state.pass("a", at(200))
        assertEquals(Decision.ALLOW, pass.decision("a", at(214, 59_999), true))
        assertEquals(Decision.BLOCK, pass.decision("c", at(214), true))
        assertEquals(Decision.BLOCK, pass.decision("a", at(215), true))
        assertTrue(pass.tick(at(215)).passes.isEmpty())
    }

    @Test fun warningAndLimitRequireAvailableAuthorizedData() {
        val state = base.copy(usage = true)
        assertFalse(state.warningDue(at(10), 47, true))
        assertTrue(state.warningDue(at(10), 48, true))
        assertFalse(state.copy(warnedDay = 0).warningDue(at(11), 49, true))
        assertFalse(state.warningDue(at(10), 60, true))
        assertFalse(state.budgetDue(at(10), null, true))
        assertFalse(state.budgetDue(at(10), 0, true))
        assertFalse(state.budgetDue(at(10), 59, true))
        assertTrue(state.budgetDue(at(10), 60, true))
        assertFalse(base.budgetDue(at(10), 60, true))
        assertFalse(state.budgetDue(at(10), 60, false))
        val alerted = state.copy(alertedDay = 0)
        assertFalse(alerted.budgetDue(at(1439), 70, true))
        assertTrue(alerted.budgetDue(at(1440), 70, true))
    }
}
