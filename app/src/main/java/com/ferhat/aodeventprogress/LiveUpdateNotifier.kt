package com.ferhat.aodeventprogress

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Color of the unfilled part of the bar. The filled part is always light gray. */
enum class BarTheme(val emptyColor: Int) {
    GRAY(0xFF3A3A3A.toInt()),
    BLACK(0xFF000000.toInt()),
}

/** What is shown next to the bar. */
enum class DisplayMode {
    /** Event title, time range and percentage. */
    DETAILED,

    /** Only the bar. A Live Update must have a title, so a blank one is used. */
    BAR_ONLY,
}

/** Everything the notification needs to render one event. */
data class EventProgress(
    val title: String,
    val timeRange: String,
    val percent: Int,
)

/**
 * Posts the event progress as an Android 16+ Live Update (promoted ongoing notification).
 * On One UI 8+ promoted notifications appear in the Now Bar, which is also shown on the AOD.
 */
class LiveUpdateNotifier(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Event progress",
            // Must not be IMPORTANCE_MIN, otherwise the notification is never promoted.
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Shows the progress of the current calendar event"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostPromoted(): Boolean = manager.canPostPromotedNotifications()

    fun notificationsEnabled(): Boolean = manager.areNotificationsEnabled()

    fun post(event: EventProgress, theme: BarTheme, mode: DisplayMode) {
        ensureChannel()
        manager.notify(NOTIFICATION_ID, build(event, theme, mode))
    }

    fun cancel() = manager.cancel(NOTIFICATION_ID)

    /** True when the system actually promoted the notification we posted. */
    fun isCurrentlyPromoted(): Boolean =
        manager.activeNotifications
            .firstOrNull { it.id == NOTIFICATION_ID }
            ?.notification
            ?.let { it.flags and Notification.FLAG_PROMOTED_ONGOING != 0 }
            ?: false

    private fun build(event: EventProgress, theme: BarTheme, mode: DisplayMode): Notification {
        val percent = event.percent.coerceIn(0, MAX)

        // Two fixed segments with setStyledByProgress(false) give us full control over both
        // colors: the filled part and the empty part (dark gray or pure black).
        val style = Notification.ProgressStyle()
            .setStyledByProgress(false)
            .setProgress(percent)
        if (percent > 0) {
            style.addProgressSegment(Notification.ProgressStyle.Segment(percent).setColor(FILLED_COLOR))
        }
        if (percent < MAX) {
            style.addProgressSegment(Notification.ProgressStyle.Segment(MAX - percent).setColor(theme.emptyColor))
        }

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_progress)
            .setStyle(style)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setColorized(false)
            .setContentIntent(openApp)
            .addExtras(Bundle().apply {
                putBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING, true)
            })

        when (mode) {
            DisplayMode.DETAILED -> builder
                .setContentTitle(event.title)
                .setContentText("${event.timeRange}   $percent%")
                .setShortCriticalText("$percent%")

            // contentTitle is required for promotion, so we use a single space.
            DisplayMode.BAR_ONLY -> builder
                .setContentTitle(" ")
        }

        return builder.build()
    }

    companion object {
        const val CHANNEL_ID = "event_progress"
        private const val NOTIFICATION_ID = 1
        private const val MAX = 100
        private val FILLED_COLOR = 0xFFE6E6E6.toInt()
    }
}
