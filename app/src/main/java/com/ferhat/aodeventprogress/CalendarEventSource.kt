package com.ferhat.aodeventprogress

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CalendarContract.Instances

/** Where events come from. Replaced by a fake in tests. */
fun interface EventSource {
    /** Event instances that overlap [from, to). */
    fun events(from: Long, to: Long): List<CalendarEvent>
}

fun hasCalendarPermission(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

/** Reads event instances from every visible calendar on the phone. */
class CalendarEventSource(private val context: Context) : EventSource {

    override fun events(from: Long, to: Long): List<CalendarEvent> {
        if (!hasCalendarPermission(context)) return emptyList()
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        return try {
            context.contentResolver.query(
                uri,
                PROJECTION,
                "${Instances.VISIBLE} = 1",
                null,
                "${Instances.BEGIN} ASC",
            )?.use(::eventsFromCursor) ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    companion object {
        val PROJECTION = arrayOf(
            Instances._ID,
            Instances.TITLE,
            Instances.BEGIN,
            Instances.END,
            Instances.ALL_DAY,
        )
    }
}

/** Maps rows of [CalendarEventSource.PROJECTION] to events. Rows without times are skipped. */
fun eventsFromCursor(cursor: Cursor): List<CalendarEvent> {
    val id = cursor.getColumnIndexOrThrow(Instances._ID)
    val title = cursor.getColumnIndexOrThrow(Instances.TITLE)
    val begin = cursor.getColumnIndexOrThrow(Instances.BEGIN)
    val end = cursor.getColumnIndexOrThrow(Instances.END)
    val allDay = cursor.getColumnIndexOrThrow(Instances.ALL_DAY)
    val events = mutableListOf<CalendarEvent>()
    while (cursor.moveToNext()) {
        if (cursor.isNull(begin) || cursor.isNull(end)) continue
        events += CalendarEvent(
            id = cursor.getLong(id),
            title = if (cursor.isNull(title)) "" else cursor.getString(title),
            begin = cursor.getLong(begin),
            end = cursor.getLong(end),
            allDay = !cursor.isNull(allDay) && cursor.getInt(allDay) != 0,
        )
    }
    return events
}
