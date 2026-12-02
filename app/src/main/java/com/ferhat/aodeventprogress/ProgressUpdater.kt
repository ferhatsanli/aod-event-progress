package com.ferhat.aodeventprogress

import android.content.Context
import android.text.format.DateFormat
import java.time.ZoneId

/** Shows or removes the progress notification. */
interface ProgressDisplay {
    fun show(event: EventProgress, settings: DisplaySettings)
    fun clear()
}

/** Wakes the app up at a given time. */
interface WakeScheduler {
    fun scheduleAt(timeMillis: Long)
    fun cancel()
}

/** What one update did, for the screen and for tests. */
data class UpdateResult(val shown: EventProgress?, val nextWake: Long?)

/**
 * One pass: read the calendar, show the longest running event (or nothing),
 * and schedule the next pass.
 */
class ProgressUpdater(
    private val source: EventSource,
    private val display: ProgressDisplay,
    private val scheduler: WakeScheduler,
    private val settings: SettingsStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val use24Hour: () -> Boolean = { true },
    private val untitled: String = "",
) {

    fun update(): UpdateResult {
        if (!settings.autoEnabled) {
            display.clear()
            scheduler.cancel()
            return UpdateResult(shown = null, nextWake = null)
        }

        val now = clock()
        // Instances overlapping the window: running events and those starting within it.
        val events = source.events(now, now + LOOKAHEAD_MILLIS)

        val shown = selectCurrentEvent(events, now)
            ?.let { eventProgress(it, now, zone(), use24Hour(), untitled) }
        if (shown != null) display.show(shown, settings.display) else display.clear()

        val nextWake = nextWakeAt(events, now)
        if (nextWake != null) scheduler.scheduleAt(nextWake) else scheduler.cancel()
        return UpdateResult(shown, nextWake)
    }

    companion object {
        fun create(context: Context): ProgressUpdater {
            val app = context.applicationContext
            return ProgressUpdater(
                source = CalendarEventSource(app),
                display = NotifierDisplay(LiveUpdateNotifier(app)),
                scheduler = AlarmWakeScheduler(app),
                settings = SettingsStore(app),
                use24Hour = { DateFormat.is24HourFormat(app) },
                untitled = app.getString(R.string.untitled_event),
            )
        }
    }
}

private class NotifierDisplay(private val notifier: LiveUpdateNotifier) : ProgressDisplay {
    override fun show(event: EventProgress, settings: DisplaySettings) = notifier.post(event, settings)
    override fun clear() = notifier.cancel()
}
