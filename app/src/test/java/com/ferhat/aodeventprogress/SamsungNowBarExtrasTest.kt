package com.ferhat.aodeventprogress

import android.app.Notification
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SamsungNowBarExtrasTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val event = EventProgress(title = "Shift", timeRange = "08:00 → 11:00", percent = 50)

    private fun content(mode: DisplayMode, percent: Int = 50, theme: BarTheme = BarTheme.GRAY) =
        liveUpdateContent(event.copy(percent = percent), theme, mode, context.resources)

    @Test
    fun off_addsNothing() {
        val extras = samsungNowBarExtras(context, content(DisplayMode.DETAILED), BarTheme.GRAY, SamsungNowBarMode.OFF)
        assertTrue(extras.isEmpty)
    }

    @Test
    fun textBar_detailed_setsStyleTextsAndProgress() {
        val extras = samsungNowBarExtras(context, content(DisplayMode.DETAILED), BarTheme.GRAY, SamsungNowBarMode.TEXT_BAR)

        assertEquals(1, extras.getInt(SAMSUNG_STYLE))
        assertEquals("Shift", extras.getString(SAMSUNG_PRIMARY_INFO))
        assertEquals("▰▰▰▰▰▱▱▱▱▱  50%", extras.getString(SAMSUNG_SECONDARY_INFO))
        assertEquals("▰▰▰▰▰▱▱▱▱▱  50%", extras.getString(SAMSUNG_NOWBAR_PRIMARY_INFO))
        assertEquals("Shift", extras.getString(SAMSUNG_NOWBAR_SECONDARY_INFO))
        assertEquals("50%", extras.getString(SAMSUNG_CHIP_EXPANDED_TEXT))
        assertEquals(50, extras.getInt(SAMSUNG_PROGRESS))
        assertEquals(100, extras.getInt(SAMSUNG_PROGRESS_MAX))
        assertFalse(extras.containsKey(SAMSUNG_REMOTE_VIEW))
    }

    @Test
    fun textBar_barOnly_showsOnlyTheBar() {
        val extras = samsungNowBarExtras(
            context, content(DisplayMode.BAR_ONLY, theme = BarTheme.BLACK), BarTheme.BLACK, SamsungNowBarMode.TEXT_BAR,
        )

        assertEquals("▰▰▰▰▰", extras.getString(SAMSUNG_PRIMARY_INFO))
        assertEquals("▰▰▰▰▰", extras.getString(SAMSUNG_NOWBAR_PRIMARY_INFO))
        assertEquals("▰▰▰▰▰", extras.getString(SAMSUNG_CHIP_EXPANDED_TEXT))
        assertNull(extras.getString(SAMSUNG_SECONDARY_INFO))
        assertNull(extras.getString(SAMSUNG_NOWBAR_SECONDARY_INFO))
    }

    @Test
    fun customView_setsRemoteViewKeys() {
        val extras = samsungNowBarExtras(context, content(DisplayMode.DETAILED), BarTheme.GRAY, SamsungNowBarMode.CUSTOM_VIEW)

        assertEquals(1, extras.getInt(SAMSUNG_STYLE))
        @Suppress("DEPRECATION")
        assertNotNull(extras.getParcelable<RemoteViews>(SAMSUNG_REMOTE_VIEW))
        assertEquals(1, extras.getInt(SAMSUNG_REMOTE_VIEW_POSITION))
        assertEquals(REMOTE_VIEW_TAG, extras.getString(SAMSUNG_REMOTE_VIEW_TAG))
        assertEquals(1, extras.getInt(SAMSUNG_NOWBAR_REMOTE_VIEW_POSITION))
        // Custom style needs chip text.
        assertEquals("50%", extras.getString(SAMSUNG_CHIP_EXPANDED_TEXT))
        assertFalse(extras.containsKey(SAMSUNG_NOWBAR_PRIMARY_INFO))
    }

    private fun inflate(
        content: LiveUpdateContent,
        theme: BarTheme,
        thickness: BarThickness = BarThickness.THIN,
    ): View = nowBarProgressView(context, content, theme, thickness).apply(context, FrameLayout(context))

    @Test
    fun customView_progressBarShowsPercentAndThemeColors() {
        val view = inflate(content(DisplayMode.DETAILED, percent = 30, theme = BarTheme.BLACK), BarTheme.BLACK)
        val bar = view.findViewById<ProgressBar>(R.id.now_bar_progress)

        assertEquals(30, bar.progress)
        assertEquals(100, bar.max)
        assertEquals(FILLED_COLOR, bar.progressTintList!!.defaultColor)
        assertEquals(BarTheme.BLACK.emptyColor, bar.progressBackgroundTintList!!.defaultColor)
    }

    @Test
    fun customView_grayTheme_usesDarkGrayTrack() {
        val view = inflate(content(DisplayMode.DETAILED, percent = 0), BarTheme.GRAY)
        val bar = view.findViewById<ProgressBar>(R.id.now_bar_progress)

        assertEquals(0, bar.progress)
        assertEquals(BarTheme.GRAY.emptyColor, bar.progressBackgroundTintList!!.defaultColor)
    }

    @Test
    fun customView_detailedShowsPercent_barOnlyHidesIt() {
        val detailed = inflate(content(DisplayMode.DETAILED, percent = 100), BarTheme.GRAY)
        val percent = detailed.findViewById<TextView>(R.id.now_bar_percent)
        assertEquals(View.VISIBLE, percent.visibility)
        assertEquals("100%", percent.text.toString())

        val barOnly = inflate(content(DisplayMode.BAR_ONLY), BarTheme.GRAY)
        assertEquals(View.GONE, barOnly.findViewById<TextView>(R.id.now_bar_percent).visibility)
    }

    @Test
    fun everySamsungMode_keepsAndroidLiveUpdateRequirements() {
        for (samsung in SamsungNowBarMode.entries) {
            for (mode in DisplayMode.entries) {
                val c = content(mode)
                val n = buildLiveUpdateNotification(
                    context, c, samsungNowBarExtras(context, c, BarTheme.GRAY, samsung),
                )
                val case = "$samsung $mode"
                assertTrue(case, n.extras.getBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING))
                assertFalse(case, n.extras.getCharSequence(Notification.EXTRA_TITLE).isNullOrEmpty())
                assertFalse(case, n.extras.getBoolean(Notification.EXTRA_COLORIZED))
                // Samsung's RemoteViews travel in extras; the notification itself has no custom view.
                assertNull(case, n.contentView)
                assertNull(case, n.bigContentView)
                assertEquals(case, samsung != SamsungNowBarMode.OFF, n.extras.containsKey(SAMSUNG_STYLE))
            }
        }
    }

    @Test
    fun customView_heightFollowsThickness() {
        val density = context.resources.displayMetrics.density
        for (thickness in BarThickness.entries) {
            val bar = inflate(content(DisplayMode.DETAILED), BarTheme.GRAY, thickness)
                .findViewById<ProgressBar>(R.id.now_bar_progress)
            val expected = (thickness.viewHeightDp * density).toInt()
            assertEquals(thickness.name, expected.toFloat(), bar.layoutParams.height.toFloat(), 1f)
        }
    }

    @Test
    fun textBarExtras_useChosenThickness() {
        val extras = samsungNowBarExtras(
            context, content(DisplayMode.DETAILED), BarTheme.GRAY, SamsungNowBarMode.TEXT_BAR, BarThickness.THICK,
        )
        assertEquals("█████░░░░░  50%", extras.getString(SAMSUNG_NOWBAR_PRIMARY_INFO))
    }
}
