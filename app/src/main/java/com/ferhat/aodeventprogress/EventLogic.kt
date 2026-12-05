package com.ferhat.aodeventprogress

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One occurrence of a calendar event (an "instance"), times in epoch millis. */
data class CalendarEvent(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean = false,
) {
    val duration: Long get() = end - begin
}

const val MINUTE_MILLIS = 60_000L

/** How far ahead we look for the next event to start. */
const val LOOKAHEAD_MILLIS = 24 * 60 * MINUTE_MILLIS

/**
 * The event to show at [now]: running right now, not all-day, and the longest one
 * when several overlap. Ties go to the earlier start, then the lower id.
 */
fun selectCurrentEvent(events: List<CalendarEvent>, now: Long): CalendarEvent? =
    events
        .filter { !it.allDay && it.end > it.begin && it.begin <= now && now < it.end }
        .sortedWith(compareByDescending<CalendarEvent> { it.duration }.thenBy { it.begin }.thenBy { it.id })
        .firstOrNull()

/** Elapsed share of the event, rounded down, so 100% only once the event is over. */
fun progressPercent(begin: Long, end: Long, now: Long): Int {
    if (end <= begin) return MAX_PROGRESS
    val elapsed = (now - begin).coerceIn(0, end - begin)
    return (elapsed * MAX_PROGRESS / (end - begin)).toInt()
}

/** Time for 1% of the event, rounded up to whole minutes (3 h → 1.8 min → 2 min). */
fun updateIntervalMillis(begin: Long, end: Long): Long {
    val duration = (end - begin).coerceAtLeast(0)
    val onePercent = (duration + MAX_PROGRESS - 1) / MAX_PROGRESS
    val minutes = (onePercent + MINUTE_MILLIS - 1) / MINUTE_MILLIS
    return minutes.coerceAtLeast(1) * MINUTE_MILLIS
}

/**
 * Longest sleep between two checks when nothing is running. A safety net: the next event may be
 * further away than [LOOKAHEAD_MILLIS], or a calendar change may not wake us up.
 */
const val RECHECK_MILLIS = 6 * 60 * MINUTE_MILLIS

/**
 * When to run again: the next update of the current event (never after it ends), the start of
 * the next event, or at the latest after [RECHECK_MILLIS]. Never "never": a missing wake-up means
 * the app sleeps until the user opens it.
 */
fun nextWakeAt(events: List<CalendarEvent>, now: Long): Long {
    val current = selectCurrentEvent(events, now)
    val nextStart = events
        .filter { !it.allDay && it.end > it.begin && it.begin > now && it.begin <= now + LOOKAHEAD_MILLIS }
        .minOfOrNull { it.begin }
    val recheck = now + RECHECK_MILLIS

    if (current == null) return minOf(nextStart ?: recheck, recheck)

    val nextUpdate = minOf(now + updateIntervalMillis(current.begin, current.end), current.end)
    // A longer event may start before our next update and take over.
    return if (nextStart != null) minOf(nextUpdate, nextStart) else nextUpdate
}

/** "08:00 → 11:00" in the given zone. */
fun formatTimeRange(
    begin: Long,
    end: Long,
    zone: ZoneId,
    use24Hour: Boolean,
    locale: Locale = Locale.getDefault(),
): String {
    val formatter = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale).withZone(zone)
    return "${formatter.format(Instant.ofEpochMilli(begin))} → ${formatter.format(Instant.ofEpochMilli(end))}"
}

/** What the notification shows for [event] at [now]. */
fun eventProgress(
    event: CalendarEvent,
    now: Long,
    zone: ZoneId,
    use24Hour: Boolean,
    untitled: String,
): EventProgress = EventProgress(
    title = event.title.ifBlank { untitled },
    timeRange = formatTimeRange(event.begin, event.end, zone, use24Hour),
    percent = progressPercent(event.begin, event.end, now),
)
