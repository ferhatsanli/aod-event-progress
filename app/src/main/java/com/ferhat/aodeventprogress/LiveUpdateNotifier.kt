package com.ferhat.aodeventprogress

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings

/**
 * Posts the event progress as an Android 16+ Live Update (promoted ongoing notification).
 * On One UI 8+ promoted notifications appear in the Now Bar, which is also shown on the AOD.
 */
class LiveUpdateNotifier(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        manager.createNotificationChannel(eventProgressChannel(context))
    }

    fun canPostPromoted(): Boolean = manager.canPostPromotedNotifications()

    fun notificationsEnabled(): Boolean = manager.areNotificationsEnabled()

    fun post(
        event: EventProgress,
        theme: BarTheme,
        mode: DisplayMode,
        samsungMode: SamsungNowBarMode = SamsungNowBarMode.OFF,
        thickness: BarThickness = BarThickness.THIN,
    ) {
        ensureChannel()
        val content = liveUpdateContent(event, theme, mode, context.resources)
        val samsungExtras = samsungNowBarExtras(context, content, theme, samsungMode, thickness)
        manager.notify(NOTIFICATION_ID, buildLiveUpdateNotification(context, content, samsungExtras))
    }

    fun post(event: EventProgress, settings: DisplaySettings) =
        post(event, settings.theme, settings.mode, settings.samsungMode, settings.thickness)

    fun cancel() = manager.cancel(NOTIFICATION_ID)

    /** True when the system actually promoted the notification we posted. */
    fun isCurrentlyPromoted(): Boolean =
        manager.activeNotifications
            .firstOrNull { it.id == NOTIFICATION_ID }
            ?.notification
            ?.let { it.flags and Notification.FLAG_PROMOTED_ONGOING != 0 }
            ?: false

    companion object {
        const val CHANNEL_ID = "event_progress"
        private const val NOTIFICATION_ID = 1
    }
}

fun eventProgressChannel(context: Context): NotificationChannel =
    NotificationChannel(
        LiveUpdateNotifier.CHANNEL_ID,
        context.getString(R.string.channel_name),
        // Must not be IMPORTANCE_MIN, otherwise the notification is never promoted.
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
        description = context.getString(R.string.channel_description)
        setSound(null, null)
        enableVibration(false)
        setShowBadge(false)
    }

fun buildLiveUpdateNotification(
    context: Context,
    content: LiveUpdateContent,
    extraExtras: Bundle = Bundle(),
): Notification {
    // setStyledByProgress(false): every segment keeps the exact color we give it.
    val style = Notification.ProgressStyle()
        .setStyledByProgress(false)
        .setProgress(content.progress)
    content.segments.forEach { segment ->
        style.addProgressSegment(
            Notification.ProgressStyle.Segment(segment.length).setColor(segment.color)
        )
    }

    val openApp = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val builder = Notification.Builder(context, LiveUpdateNotifier.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_progress)
        .setStyle(style)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setColorized(false)
        .setContentIntent(openApp)
        .setContentTitle(content.title)
        .addExtras(Bundle().apply {
            putBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING, true)
            putAll(extraExtras)
        })
    content.text?.let { builder.setContentText(it) }
    content.shortCriticalText?.let { builder.setShortCriticalText(it) }

    return builder.build()
}

/** Opens the system screen where the user allows Live Updates for this app (API 36). */
fun liveUpdateSettingsIntent(packageName: String): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
