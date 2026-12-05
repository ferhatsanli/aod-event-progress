package com.ferhat.aodeventprogress

import android.Manifest
import android.app.Application
import android.content.Context
import android.database.MatrixCursor
import android.provider.CalendarContract.Instances
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CalendarAndSettingsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearPrefs() {
        context.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun cursor(vararg rows: Array<Any?>) = MatrixCursor(CalendarEventSource.PROJECTION).apply {
        rows.forEach { addRow(it) }
    }

    // eventsFromCursor

    @Test
    fun cursor_mapsRows() {
        val events = eventsFromCursor(
            cursor(
                arrayOf(1L, "Shift", 1_000L, 2_000L, 0),
                arrayOf(2L, "Birthday", 0L, 86_400_000L, 1),
            )
        )
        assertEquals(
            listOf(
                CalendarEvent(1, "Shift", 1_000, 2_000, allDay = false),
                CalendarEvent(2, "Birthday", 0, 86_400_000, allDay = true),
            ),
            events,
        )
    }

    @Test
    fun cursor_nullTitleBecomesEmpty_nullAllDayIsFalse() {
        val events = eventsFromCursor(cursor(arrayOf(3L, null, 10L, 20L, null)))
        assertEquals(listOf(CalendarEvent(3, "", 10, 20, allDay = false)), events)
    }

    @Test
    fun cursor_rowsWithoutTimesAreSkipped() {
        val events = eventsFromCursor(
            cursor(
                arrayOf(1L, "No start", null, 20L, 0),
                arrayOf(2L, "No end", 10L, null, 0),
                arrayOf(3L, "Ok", 10L, 20L, 0),
            )
        )
        assertEquals(listOf(3L), events.map { it.id })
    }

    @Test
    fun cursor_empty() {
        assertTrue(eventsFromCursor(cursor()).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun cursor_missingColumn_fails() {
        eventsFromCursor(MatrixCursor(arrayOf(Instances._ID, Instances.TITLE)))
    }

    // CalendarEventSource

    @Test
    fun source_withoutPermission_returnsNothing() {
        shadowOf(context as Application).denyPermissions(Manifest.permission.READ_CALENDAR)
        assertFalse(hasCalendarPermission(context))
        assertTrue(CalendarEventSource(context).events(0, 1_000).isEmpty())
    }

    @Test
    fun source_withPermissionButNoProvider_returnsNothing() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.READ_CALENDAR)
        assertTrue(hasCalendarPermission(context))
        assertTrue(CalendarEventSource(context).events(0, 1_000).isEmpty())
    }

    // SettingsStore

    @Test
    fun settings_defaults() {
        val store = SettingsStore(context)
        assertFalse(store.autoEnabled)
        assertEquals(DisplaySettings(), store.display)
        assertEquals(BarThickness.THICK, store.display.thickness)
        assertEquals(SamsungNowBarMode.TEXT_BAR, store.display.samsungMode)
    }

    @Test
    fun settings_roundTrip() {
        val chosen = DisplaySettings(BarTheme.BLACK, DisplayMode.BAR_ONLY, SamsungNowBarMode.CUSTOM_VIEW, BarThickness.MEDIUM)
        SettingsStore(context).apply {
            display = chosen
            autoEnabled = true
        }
        val reloaded = SettingsStore(context)
        assertEquals(chosen, reloaded.display)
        assertTrue(reloaded.autoEnabled)
    }

    @Test
    fun settings_unknownOrBrokenValues_fallBackToDefaults() {
        context.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(SettingsStore.KEY_THEME, "PURPLE")
            .putString(SettingsStore.KEY_MODE, "")
            .putInt(SettingsStore.KEY_SAMSUNG, 7)
            .putString(SettingsStore.KEY_THICKNESS, "thick")
            .commit()
        assertEquals(DisplaySettings(), SettingsStore(context).display)
    }
}
