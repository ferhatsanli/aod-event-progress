package com.ferhat.aodeventprogress

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveUpdateNotificationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val event = EventProgress(title = "Shift", timeRange = "08:00 → 11:00", percent = 50)

    private fun build(theme: BarTheme, mode: DisplayMode, percent: Int = 50): Notification =
        buildLiveUpdateNotification(
            context,
            liveUpdateContent(event.copy(percent = percent), theme, mode, context.resources),
        )

    private fun progressStyle(notification: Notification): Notification.ProgressStyle =
        Notification.Builder.recoverBuilder(context, notification).style as Notification.ProgressStyle

    @Test
    fun requestsPromotion_andIsOngoing() {
        val n = build(BarTheme.GRAY, DisplayMode.DETAILED)

        assertTrue(n.extras.getBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING))
        assertNotEquals(0, n.flags and Notification.FLAG_ONGOING_EVENT)
        assertFalse(n.extras.getBoolean(Notification.EXTRA_COLORIZED))
        assertNull(n.contentView)
        assertEquals(LiveUpdateNotifier.CHANNEL_ID, n.channelId)
    }

    /**
     * Checks every documented Live Update requirement one by one. We don't use
     * Notification.hasPromotableCharacteristics() here: in the SDK 36 framework that Robolectric
     * runs, it still requires a colorized notification, which is the opposite of the documented
     * rule and of Android 17 (One UI 9) where promoted notifications must not be colorized.
     */
    @Test
    fun everyThemeAndMode_meetsLiveUpdateRequirements() {
        for (theme in BarTheme.entries) {
            for (mode in DisplayMode.entries) {
                for (percent in listOf(0, 1, 50, 99, 100)) {
                    val case = "$theme $mode $percent"
                    val n = build(theme, mode, percent)

                    assertTrue(case, n.extras.getBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING))
                    assertNotEquals(case, 0, n.flags and Notification.FLAG_ONGOING_EVENT)
                    assertFalse(case, n.extras.getCharSequence(Notification.EXTRA_TITLE).isNullOrEmpty())
                    assertFalse(case, n.extras.getBoolean(Notification.EXTRA_COLORIZED))
                    assertEquals(case, 0, n.flags and Notification.FLAG_GROUP_SUMMARY)
                    assertNull(case, n.contentView)
                    assertNull(case, n.bigContentView)
                    assertTrue(case, progressStyle(n) is Notification.ProgressStyle)
                }
            }
        }
    }

    @Test
    fun detailed_setsTitleTextAndShortCriticalText() {
        val n = build(BarTheme.GRAY, DisplayMode.DETAILED)

        assertEquals("Shift", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("08:00 → 11:00   50%", n.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals("50%", n.shortCriticalText)
    }

    @Test
    fun barOnly_hasBlankTitleAndNoText() {
        val n = build(BarTheme.BLACK, DisplayMode.BAR_ONLY)

        assertEquals(BLANK_TITLE, n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertNull(n.extras.getCharSequence(Notification.EXTRA_TEXT))
        assertNull(n.shortCriticalText)
    }

    @Test
    fun progressStyle_usesTwoFixedColoredSegments() {
        val style = progressStyle(build(BarTheme.BLACK, DisplayMode.DETAILED, percent = 30))

        assertFalse(style.isStyledByProgress)
        assertEquals(30, style.progress)
        assertEquals(100, style.progressMax)
        assertEquals(listOf(30, 70), style.progressSegments.map { it.length })
        assertEquals(listOf(FILLED_COLOR, BarTheme.BLACK.emptyColor), style.progressSegments.map { it.color })
    }

    @Test
    fun progressStyle_edgesHaveSingleSegment() {
        val empty = progressStyle(build(BarTheme.GRAY, DisplayMode.DETAILED, percent = 0))
        assertEquals(listOf(BarTheme.GRAY.emptyColor), empty.progressSegments.map { it.color })
        assertEquals(100, empty.progressMax)

        val full = progressStyle(build(BarTheme.GRAY, DisplayMode.DETAILED, percent = 100))
        assertEquals(listOf(FILLED_COLOR), full.progressSegments.map { it.color })
        assertEquals(100, full.progress)
    }

    @Test
    fun channel_isSilentAndNotMinImportance() {
        val channel = eventProgressChannel(context)

        assertEquals(LiveUpdateNotifier.CHANNEL_ID, channel.id)
        assertEquals(context.getString(R.string.channel_name), channel.name.toString())
        assertTrue(channel.importance > NotificationManager.IMPORTANCE_MIN)
        assertNull(channel.sound)
        assertFalse(channel.shouldVibrate())
    }

    @Test
    fun settingsIntent_opensPromotionSettingsForThisApp() {
        val intent = liveUpdateSettingsIntent("com.example.app")

        assertEquals("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS", intent.action)
        assertEquals("com.example.app", intent.getStringExtra(android.provider.Settings.EXTRA_APP_PACKAGE))
    }
}
