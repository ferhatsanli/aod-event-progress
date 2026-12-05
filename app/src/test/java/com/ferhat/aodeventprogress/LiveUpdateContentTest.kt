package com.ferhat.aodeventprogress

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveUpdateContentTest {

    private lateinit var resources: Resources
    private val event = EventProgress(title = "Shift", timeRange = "08:00 → 11:00", percent = 50)

    @Before
    fun setUp() {
        resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources
    }

    @Test
    fun detailed_showsTitleTimeRangeAndPercent() {
        val content = liveUpdateContent(event, BarTheme.GRAY, DisplayMode.DETAILED, resources)

        assertEquals("Shift", content.title)
        assertEquals("08:00 → 11:00   50%", content.text)
        assertEquals("50%", content.shortCriticalText)
        assertEquals(50, content.progress)
        assertEquals(barSegments(50, BarTheme.GRAY), content.segments)
    }

    @Test
    fun detailed_textComesFromResources() {
        val content = liveUpdateContent(event.copy(percent = 7), BarTheme.GRAY, DisplayMode.DETAILED, resources)

        assertEquals(resources.getString(R.string.notification_text, "08:00 → 11:00", 7), content.text)
        assertEquals(resources.getString(R.string.notification_short_percent, 7), content.shortCriticalText)
    }

    @Test
    fun barOnly_hasBlankTitleAndNoText() {
        val content = liveUpdateContent(event, BarTheme.BLACK, DisplayMode.BAR_ONLY, resources)

        assertEquals(BLANK_TITLE, content.title)
        assert(content.title.isNotEmpty()) { "title must not be empty, Live Updates need one" }
        assertNull(content.text)
        assertNull(content.shortCriticalText)
        assertEquals(barSegments(50, BarTheme.BLACK), content.segments)
    }

    @Test
    fun outOfRangePercent_isClampedInTextAndProgress() {
        val over = liveUpdateContent(event.copy(percent = 140), BarTheme.GRAY, DisplayMode.DETAILED, resources)
        assertEquals(100, over.progress)
        assertEquals("100%", over.shortCriticalText)

        val under = liveUpdateContent(event.copy(percent = -3), BarTheme.GRAY, DisplayMode.DETAILED, resources)
        assertEquals(0, under.progress)
        assertEquals("0%", under.shortCriticalText)
    }

    @Test
    fun emptyEventTitle_isPassedThroughInDetailedMode() {
        val content = liveUpdateContent(event.copy(title = ""), BarTheme.GRAY, DisplayMode.DETAILED, resources)
        assertEquals("", content.title)
    }
}
