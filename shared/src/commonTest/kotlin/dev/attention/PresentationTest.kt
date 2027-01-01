package dev.attention

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.*

class PresentationTest {
    @Test fun existingSnapshotsAdoptDeviceColorsWithoutLosingPreferences() {
        val previous = """{"language":"en","focusMinutes":35,"hideGoal":false,"goal":"Read"}"""
        val state = decodeState(previous)
        assertEquals(Appearance.SYSTEM, state.appearance)
        assertEquals(35, state.focusMinutes)
        assertFalse(state.hideGoal)
        assertEquals("Read", state.goal)
        for (style in Appearance.entries) {
            val chosen = state.copy(appearance = style)
            assertEquals(chosen, decodeState(chosen.encode()))
        }
    }

    @Test fun fingerPositionsMatchEngravedMinutesAndInactiveGap() {
        for (minimum in listOf(1, 15)) {
            for (minutes in 0..120 step 5) {
                val angle = (150 + 2 * minutes) * PI / 180
                assertEquals(minutes.coerceAtLeast(minimum),
                    dialMinutes(cos(angle).toFloat(), sin(angle).toFloat(), minimum))
            }
            assertNull(dialMinutes(0f, 5f, minimum))
        }
    }

    @Test fun clockKeepsItsLastSecondAndSupportsLongSessions() {
        assertEquals("00:00", countdown(0L))
        assertEquals("00:01", countdown(1L))
        assertEquals("00:59", countdown(59_000L))
        assertEquals("01:00", countdown(59_001L))
        assertEquals("120:00", countdown(7_200_000L))
        assertEquals("00:00", clockText(0))
        assertEquals("23:59", clockText(1439))
    }

    @Test fun chartHasRoomForSmallValuesAndTheDailyBudget() {
        assertEquals(30, chartCeiling(emptyList(), null))
        assertEquals(30, chartCeiling(listOf(0, 1), null))
        assertEquals(60, chartCeiling(listOf(2, 7), 60))
        assertEquals(120, chartCeiling(listOf(115), 30))
        assertEquals(1440, chartCeiling(listOf(1410), null))
    }
}
