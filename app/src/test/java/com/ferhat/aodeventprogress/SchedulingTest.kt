package com.ferhat.aodeventprogress

import android.app.AlarmManager
import android.app.job.JobScheduler
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SchedulingTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarms get() = context.getSystemService(AlarmManager::class.java)
    private val jobs get() = context.getSystemService(JobScheduler::class.java)

    @Before
    fun clearPrefs() {
        context.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun alarm_isScheduledAtGivenTime_forUpdateReceiver() {
        AlarmWakeScheduler(context).scheduleAt(123_456L)

        val alarm = shadowOf(alarms).peekNextScheduledAlarm()
        assertNotNull(alarm)
        assertEquals(123_456L, alarm!!.triggerAtMs)
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
        val intent = shadowOf(alarm.operation).savedIntent
        assertEquals(UpdateReceiver.ACTION_UPDATE, intent.action)
        assertEquals(UpdateReceiver::class.java.name, intent.component!!.className)
    }

    @Test
    fun alarm_rescheduleReplacesPrevious_andCancelRemoves() {
        val scheduler = AlarmWakeScheduler(context)
        scheduler.scheduleAt(1_000L)
        scheduler.scheduleAt(2_000L)
        assertEquals(1, shadowOf(alarms).scheduledAlarms.size)
        assertEquals(2_000L, shadowOf(alarms).peekNextScheduledAlarm()!!.triggerAtMs)

        scheduler.cancel()
        assertNull(shadowOf(alarms).peekNextScheduledAlarm())
    }

    @Test
    fun calendarJob_watchesCalendarContent() {
        CalendarChangeJob.schedule(context)

        val job = jobs.getPendingJob(CalendarChangeJob.JOB_ID)
        assertNotNull(job)
        val trigger = job!!.triggerContentUris!!.single()
        assertEquals(CalendarContract.CONTENT_URI, trigger.uri)
        assertTrue(trigger.flags and android.app.job.JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS != 0)

        CalendarChangeJob.cancel(context)
        assertNull(jobs.getPendingJob(CalendarChangeJob.JOB_ID))
    }

    @Test
    fun refreshAll_enabled_keepsWatchingCalendar() {
        SettingsStore(context).autoEnabled = true
        refreshAll(context)
        assertNotNull(jobs.getPendingJob(CalendarChangeJob.JOB_ID))
    }

    @Test
    fun refreshAll_disabled_stopsWatchingAndCancelsAlarm() {
        CalendarChangeJob.schedule(context)
        AlarmWakeScheduler(context).scheduleAt(5_000L)

        SettingsStore(context).autoEnabled = false
        refreshAll(context)

        assertNull(jobs.getPendingJob(CalendarChangeJob.JOB_ID))
        assertNull(shadowOf(alarms).peekNextScheduledAlarm())
    }

    @Test
    fun receiver_bootRunsRefresh_unknownActionIsIgnored() {
        SettingsStore(context).autoEnabled = true

        UpdateReceiver().onReceive(context, Intent("some.other.ACTION"))
        assertNull(jobs.getPendingJob(CalendarChangeJob.JOB_ID))

        UpdateReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertNotNull(jobs.getPendingJob(CalendarChangeJob.JOB_ID))
    }

    @Test
    fun manifest_registersReceiverForSystemEvents() {
        for (action in listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )) {
            val receivers = context.packageManager.queryBroadcastReceivers(
                Intent(action).setPackage(context.packageName), PackageManager.GET_META_DATA,
            )
            assertTrue(action, receivers.any { it.activityInfo.name == UpdateReceiver::class.java.name })
        }
    }

    @Test
    fun manifest_declaresPermissions() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions!!.toSet()
        listOf(
            "android.permission.READ_CALENDAR",
            "android.permission.USE_EXACT_ALARM",
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.POST_PROMOTED_NOTIFICATIONS",
        ).forEach { assertTrue(it, it in requested) }
    }
}
