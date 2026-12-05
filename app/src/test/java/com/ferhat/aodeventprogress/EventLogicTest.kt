package com.ferhat.aodeventprogress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class EventLogicTest {

    private val zone = ZoneId.of("Europe/Amsterdam")
    private fun at(hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, 3, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun event(id: Long, from: Long, to: Long, title: String = "E$id", allDay: Boolean = false) =
        CalendarEvent(id, title, from, to, allDay)

    // selectCurrentEvent

    @Test
    fun select_noEvents_isNull() {
        assertNull(selectCurrentEvent(emptyList(), at(9)))
    }

    @Test
    fun select_singleRunningEvent() {
        val shift = event(1, at(8), at(11))
        assertEquals(shift, selectCurrentEvent(listOf(shift), at(9, 30)))
    }

    @Test
    fun select_overlapping_picksLongest() {
        val shift = event(1, at(8), at(11))
        val meeting = event(2, at(9), at(10))
        assertEquals(shift, selectCurrentEvent(listOf(meeting, shift), at(9, 30)))
    }

    @Test
    fun select_ignoresAllDayEvents() {
        val birthday = event(1, at(0), at(24 - 1, 59), allDay = true)
        val shift = event(2, at(8), at(11))
        assertEquals(shift, selectCurrentEvent(listOf(birthday, shift), at(9)))
        assertNull(selectCurrentEvent(listOf(birthday), at(9)))
    }

    @Test
    fun select_beginIsInclusive_endIsExclusive() {
        val shift = event(1, at(8), at(11))
        assertEquals(shift, selectCurrentEvent(listOf(shift), at(8)))
        assertNull(selectCurrentEvent(listOf(shift), at(11)))
        assertNull(selectCurrentEvent(listOf(shift), at(7, 59)))
    }

    @Test
    fun select_tie_picksEarlierStartThenLowerId() {
        val early = event(5, at(8), at(10))
        val late = event(1, at(9), at(11))
        assertEquals(early, selectCurrentEvent(listOf(late, early), at(9, 30)))

        val a = event(2, at(8), at(10))
        val b = event(1, at(8), at(10))
        assertEquals(b, selectCurrentEvent(listOf(a, b), at(9)))
    }

    @Test
    fun select_ignoresBrokenEvents() {
        assertNull(selectCurrentEvent(listOf(event(1, at(10), at(10)), event(2, at(11), at(9))), at(10)))
    }

    // progressPercent

    @Test
    fun percent_halfwayIsFifty() {
        assertEquals(50, progressPercent(at(8), at(11), at(9, 30)))
    }

    @Test
    fun percent_roundsDown_andIsHundredOnlyAtEnd() {
        assertEquals(0, progressPercent(at(8), at(11), at(8)))
        assertEquals(0, progressPercent(at(8), at(11), at(8, 1)))   // 0.55%
        assertEquals(99, progressPercent(at(8), at(11), at(10, 59))) // 99.4%
        assertEquals(100, progressPercent(at(8), at(11), at(11)))
    }

    @Test
    fun percent_isClampedOutsideEvent() {
        assertEquals(0, progressPercent(at(8), at(11), at(6)))
        assertEquals(100, progressPercent(at(8), at(11), at(14)))
    }

    @Test
    fun percent_zeroOrNegativeDuration_isHundred() {
        assertEquals(100, progressPercent(at(8), at(8), at(8)))
        assertEquals(100, progressPercent(at(9), at(8), at(8)))
    }

    @Test
    fun percent_veryLongEvent_doesNotOverflow() {
        val begin = 0L
        val end = 365L * 24 * 60 * MINUTE_MILLIS * 50
        assertEquals(50, progressPercent(begin, end, end / 2))
    }

    // updateIntervalMillis

    @Test
    fun interval_threeHours_is1_8MinutesRoundedUpToTwo() {
        assertEquals(2 * MINUTE_MILLIS, updateIntervalMillis(at(8), at(11)))
    }

    @Test
    fun interval_exactMinutes_stayExact() {
        assertEquals(1 * MINUTE_MILLIS, updateIntervalMillis(at(8), at(9, 40)))  // 100 min
        assertEquals(5 * MINUTE_MILLIS, updateIntervalMillis(at(8), at(16, 20))) // 500 min
    }

    @Test
    fun interval_shortEvents_areAtLeastOneMinute() {
        assertEquals(MINUTE_MILLIS, updateIntervalMillis(at(8), at(8, 10)))
        assertEquals(MINUTE_MILLIS, updateIntervalMillis(at(8), at(8)))
        assertEquals(MINUTE_MILLIS, updateIntervalMillis(at(9), at(8)))
    }

    @Test
    fun interval_justOverAMinute_roundsUp() {
        // 101 minutes → 1.01 min per percent → 2 min
        assertEquals(2 * MINUTE_MILLIS, updateIntervalMillis(at(8), at(9, 41)))
    }

    // nextWakeAt

    @Test
    fun wake_duringEvent_isNextUpdate() {
        val shift = event(1, at(8), at(11))
        assertEquals(at(9, 32), nextWakeAt(listOf(shift), at(9, 30)))
    }

    @Test
    fun wake_nearEnd_isEventEnd() {
        val shift = event(1, at(8), at(11))
        assertEquals(at(11), nextWakeAt(listOf(shift), at(10, 59)))
    }

    @Test
    fun wake_idle_isNextStart() {
        val shift = event(1, at(13), at(17))
        val later = event(2, at(18), at(19))
        assertEquals(at(13), nextWakeAt(listOf(later, shift), at(9)))
    }

    @Test
    fun wake_nextStartBeforeNextUpdate_wins() {
        val long = event(1, at(8), at(18))     // updates every 6 min
        val other = event(2, at(9, 32), at(23)) // starts sooner and is longer
        assertEquals(at(9, 32), nextWakeAt(listOf(long, other), at(9, 30)))
    }

    @Test
    fun wake_nothingComing_isRecheck_neverNever() {
        assertEquals(at(9) + RECHECK_MILLIS, nextWakeAt(emptyList(), at(9)))
        assertEquals(at(9) + RECHECK_MILLIS, nextWakeAt(listOf(event(1, at(6), at(8))), at(9)))
    }

    @Test
    fun wake_ignoresAllDayAndFarAwayEvents_butStillRechecks() {
        val allDay = event(1, at(12), at(23), allDay = true)
        val tomorrowLate = event(2, at(9) + LOOKAHEAD_MILLIS + MINUTE_MILLIS, at(10) + LOOKAHEAD_MILLIS)
        assertEquals(at(9) + RECHECK_MILLIS, nextWakeAt(listOf(allDay, tomorrowLate), at(9)))
    }

    @Test
    fun wake_nextStartFurtherThanRecheck_wakesAtRecheck() {
        val evening = event(1, at(20), at(22))
        assertEquals(at(9) + RECHECK_MILLIS, nextWakeAt(listOf(evening), at(9)))
        assertEquals(at(20), nextWakeAt(listOf(evening), at(15)))
    }

    @Test
    fun wake_isAlwaysInTheFuture() {
        val events = listOf(event(1, at(8), at(11)), event(2, at(13), at(14)), event(3, at(0), at(23), allDay = true))
        var now = at(0)
        while (now < at(23, 59)) {
            val wake = nextWakeAt(events, now)
            assertTrue("now=$now wake=$wake", wake > now)
            now += 7 * MINUTE_MILLIS
        }
    }

    // formatting

    @Test
    fun timeRange_24h_and_12h() {
        assertEquals("08:00 → 11:00", formatTimeRange(at(8), at(11), zone, use24Hour = true))
        assertEquals("1:05 PM → 5:30 PM", formatTimeRange(at(13, 5), at(17, 30), zone, use24Hour = false, locale = java.util.Locale.US))
    }

    @Test
    fun timeRange_usesGivenZone() {
        assertEquals("07:00 → 10:00", formatTimeRange(at(8), at(11), ZoneId.of("UTC"), use24Hour = true))
    }

    @Test
    fun eventProgress_buildsNotificationInput() {
        val p = eventProgress(event(1, at(8), at(11), title = "Shift"), at(9, 30), zone, true, "Untitled")
        assertEquals(EventProgress("Shift", "08:00 → 11:00", 50), p)
    }

    @Test
    fun eventProgress_blankTitle_usesFallback() {
        val p = eventProgress(event(1, at(8), at(11), title = "  "), at(8), zone, true, "Untitled")
        assertEquals("Untitled", p.title)
    }
}
