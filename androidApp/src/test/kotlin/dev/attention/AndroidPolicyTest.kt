package dev.attention

import android.app.usage.UsageEvents.Event
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidPolicyTest {
    private val at = Moment(600_000, 0, 10, 0)
    private val rules = AttentionState(protection = true, nativeFilter = true,
        apps = mapOf(Group.PROMPT to setOf(YOUTUBE, INSTAGRAM),
            Group.BLOCK to setOf(INSTAGRAM, FACEBOOK), Group.ALLOW to setOf(FACEBOOK)))

    @Test fun allowedAppsAndDisabledProtectionAreNeverObserved() {
        assertEquals(setOf(YOUTUBE, INSTAGRAM), rules.protectedIds())
        assertTrue(rules.copy(protection = false).protectedIds().isEmpty())
        assertEquals(Decision.ALLOW, rules.start(at).decision(INSTAGRAM, at, false))
        assertEquals(Decision.ALLOW, rules.start(at).decision(FACEBOOK, at, true))
    }

    @Test fun emergencyAccessExpiresWithoutASecondOpen() {
        val state = rules.start(at).pass(INSTAGRAM, at)
        assertEquals(Decision.ALLOW, state.decision(INSTAGRAM, at, true))
        val later = at.copy(nowMs = at.nowMs + 900_000)
        assertEquals(Decision.BLOCK, state.tick(later).decision(INSTAGRAM, later, true))
        assertEquals(Decision.PROMPT, state.pause(later).decision(INSTAGRAM, later, true))
    }

    @Test fun matchingFeedRequiresTheExpectedPackageAndMultipleSignals() {
        val shorts = setOf("reel_watch_fragment", "reel_recycler")
        assertTrue(feed(YOUTUBE, shorts, emptySet()))
        assertFalse(feed(YOUTUBE, setOf("reel_recycler"), emptySet()))
        assertFalse(feed(INSTAGRAM, shorts, emptySet()))
        assertFalse(feed(YOUTUBE, shorts + "search_box", emptySet()))
        assertFalse(feed(YOUTUBE, shorts + "chat", emptySet()))
        assertFalse(feed(INSTAGRAM, setOf("feed_recycler_view", "feed_tab"), emptySet()))
        assertTrue(feed(INSTAGRAM, setOf("feed_recycler_view"), setOf("feed_tab")))
    }

    @Test fun browserChecksExactOriginAndRejectsUserInfoAndOtherNetworks() {
        assertTrue(Viewer.YOUTUBE.allows("https://m.youtube.com/watch?v=1"))
        assertTrue(Viewer.FACEBOOK.allows("https://facebook.com/"))
        assertFalse(Viewer.INSTAGRAM.allows("https://www.facebook.com/"))
        listOf("https://youtube.com.attacker.invalid/", "https://u@youtube.com/",
            "https://youtube.com@other.invalid/", "https://youtube.com:8080/", "javascript:alert(1)",
            "file:///tmp/", "http://youtube.com/", "https://youtube.com\\@other.invalid")
            .forEach { assertFalse(Viewer.YOUTUBE.allows(it), it) }
    }

    @Test fun distinguishesNoEventsFromNoSelectedUsage() {
        val window = UsageWindow(100, 1_000_000)
        assertNull(window.minutes())
        window.event(200, null, Event.ACTIVITY_RESUMED)
        assertEquals(0, window.minutes())
    }

    @Test fun queuedAppTransitionEndsContinuationEvenAfterTheWindowDisappears() {
        val keyboards = setOf("keyboard")
        fun ends(app: String, type: Int? = null) = endsContinuation(app, "self", keyboards, type)
        assertTrue(ends("other"))
        assertFalse(ends("keyboard"))
        assertFalse(ends("self"))
        assertFalse(ends("com.android.systemui"))
        assertFalse(ends("other", android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY))
        assertTrue(ends("other", android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION))
    }

    @Test fun samePackageRemainsActiveUntilItsLastResumedInstancePauses() {
        val window = UsageWindow(0, 360_000)
        window.event(0, "a", Event.ACTIVITY_RESUMED)
        window.event(60_000, "a", Event.ACTIVITY_RESUMED)
        window.event(120_000, "a", Event.ACTIVITY_PAUSED)
        window.event(240_000, "a", Event.ACTIVITY_PAUSED)
        window.event(300_000, "a", Event.ACTIVITY_PAUSED)
        assertEquals(4, window.minutes())
    }

    @Test fun countsOpenAppsAndOverlapsOnceAndStopsOnLock() {
        val window = UsageWindow(60_000, 360_000)
        window.event(1, "a", Event.ACTIVITY_RESUMED)
        window.event(120_000, "b", Event.ACTIVITY_RESUMED)
        window.event(150_000, "a", Event.ACTIVITY_PAUSED)
        window.event(180_000, null, Event.KEYGUARD_SHOWN)
        window.event(300_000, "a", Event.ACTIVITY_RESUMED)
        assertEquals(3, window.minutes())
    }
}
