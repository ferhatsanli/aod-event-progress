package com.ferhat.aodeventprogress

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProgressUpdaterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Europe/Amsterdam")
    private fun at(hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, 3, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private class FakeDisplay : ProgressDisplay {
        val shown = mutableListOf<Pair<EventProgress, DisplaySettings>>()
        var clears = 0
        override fun show(event: EventProgress, settings: DisplaySettings) {
            shown += event to settings
        }
        override fun clear() {
            clears++
        }
    }

    private class FakeScheduler : WakeScheduler {
        val scheduled = mutableListOf<Long>()
        var cancels = 0
        override fun scheduleAt(timeMillis: Long) {
            scheduled += timeMillis
        }
        override fun cancel() {
            cancels++
        }
    }

    private val display = FakeDisplay()
    private val scheduler = FakeScheduler()
    private lateinit var store: SettingsStore
    private var queriedWindow: Pair<Long, Long>? = null

    @Before
    fun setUp() {
        context.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        store = SettingsStore(context)
    }

    private fun updater(now: Long, vararg events: CalendarEvent) = ProgressUpdater(
        source = { from, to ->
            queriedWindow = from to to
            events.toList()
        },
        display = display,
        scheduler = scheduler,
        settings = store,
        clock = { now },
        zone = { zone },
        use24Hour = { true },
        untitled = "Untitled",
    )

    @Test
    fun disabled_clearsAndCancels_withoutReadingCalendar() {
        store.autoEnabled = false
        val result = updater(at(9), CalendarEvent(1, "Shift", at(8), at(11))).update()

        assertEquals(UpdateResult(null, null), result)
        assertEquals(1, display.clears)
        assertTrue(display.shown.isEmpty())
        assertEquals(1, scheduler.cancels)
        assertNull(queriedWindow)
    }

    @Test
    fun runningEvent_isShownWithSavedStyle_andNextUpdateScheduled() {
        store.autoEnabled = true
        val style = DisplaySettings(BarTheme.BLACK, DisplayMode.BAR_ONLY, SamsungNowBarMode.CUSTOM_VIEW, BarThickness.THIN)
        store.display = style

        val result = updater(at(9, 30), CalendarEvent(1, "Shift", at(8), at(11))).update()

        val expected = EventProgress("Shift", "08:00 → 11:00", 50)
        assertEquals(listOf(expected to style), display.shown)
        assertEquals(listOf(at(9, 32)), scheduler.scheduled)
        assertEquals(UpdateResult(expected, at(9, 32)), result)
        assertEquals(at(9, 30) to at(9, 30) + LOOKAHEAD_MILLIS, queriedWindow)
    }

    @Test
    fun overlappingEvents_showLongest() {
        store.autoEnabled = true
        updater(
            at(9, 30),
            CalendarEvent(1, "Meeting", at(9), at(10)),
            CalendarEvent(2, "Shift", at(8), at(11)),
        ).update()
        assertEquals("Shift", display.shown.single().first.title)
    }

    @Test
    fun noRunningEvent_clears_andWakesAtNextStart() {
        store.autoEnabled = true
        val result = updater(at(7), CalendarEvent(1, "Shift", at(8), at(11))).update()

        assertEquals(1, display.clears)
        assertTrue(display.shown.isEmpty())
        assertEquals(listOf(at(8)), scheduler.scheduled)
        assertNull(result.shown)
    }

    @Test
    fun nothingComing_clears_andSchedulesRecheck() {
        store.autoEnabled = true
        updater(at(12), CalendarEvent(1, "Done", at(8), at(11))).update()

        assertEquals(1, display.clears)
        assertEquals(0, scheduler.cancels)
        assertEquals(listOf(at(12) + RECHECK_MILLIS), scheduler.scheduled)
    }

    @Test
    fun allDayOnly_showsNothing() {
        store.autoEnabled = true
        updater(at(12), CalendarEvent(1, "Holiday", at(0), at(23), allDay = true)).update()
        assertTrue(display.shown.isEmpty())
    }

    @Test
    fun lastMinute_wakesAtEnd_andThenClears() {
        store.autoEnabled = true
        val shift = CalendarEvent(1, "Shift", at(8), at(11))
        updater(at(10, 59), shift).update()
        assertEquals(listOf(at(11)), scheduler.scheduled)
        assertEquals(99, display.shown.single().first.percent)

        updater(at(11), shift).update()
        assertEquals(1, display.clears)
    }

    @Test
    fun untitledEvent_usesFallbackTitle() {
        store.autoEnabled = true
        updater(at(9), CalendarEvent(1, "", at(8), at(11))).update()
        assertEquals("Untitled", display.shown.single().first.title)
    }

    /**
     * Regression: an event ended, the next one started more than a day later, and the app never
     * woke up for it. Follows every scheduled wake-up with a fake clock, like the alarms would.
     */
    @Test
    fun nextEventMoreThanADayLater_isStillPickedUpWithoutHelp() {
        store.autoEnabled = true
        val friday = CalendarEvent(1, "Friday shift", at(8), at(17))
        val saturdayEvening = CalendarEvent(2, "Saturday shift", at(18) + LOOKAHEAD_MILLIS, at(22) + LOOKAHEAD_MILLIS)

        var now = at(16, 58)
        repeat(200) {
            display.shown.clear()
            updater(now, friday, saturdayEvening).update()
            if (display.shown.any { it.first.title == "Saturday shift" }) {
                assertEquals("shown as soon as it starts", saturdayEvening.begin, now)
                return
            }
            val next = scheduler.scheduled.lastOrNull()
            assertTrue("no wake-up scheduled at $now, the app would sleep forever", next != null && next > now)
            scheduler.scheduled.clear()
            now = next!!
        }
        throw AssertionError("Saturday shift never shown")
    }
}
