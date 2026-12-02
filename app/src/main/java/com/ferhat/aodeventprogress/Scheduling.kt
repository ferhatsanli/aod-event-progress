package com.ferhat.aodeventprogress

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract

/** Exact alarms, so the bar moves on time even in Doze (USE_EXACT_ALARM). */
class AlarmWakeScheduler(private val context: Context) : WakeScheduler {

    private val alarms = context.getSystemService(AlarmManager::class.java)

    override fun scheduleAt(timeMillis: Long) {
        val intent = updatePendingIntent(context)
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, intent)
        }
    }

    override fun cancel() = alarms.cancel(updatePendingIntent(context))
}

fun updatePendingIntent(context: Context): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, UpdateReceiver::class.java).setAction(UpdateReceiver.ACTION_UPDATE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

/** Runs an update on our alarm, after a reboot, an app update and clock or time zone changes. */
class UpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        refreshAll(context)
    }

    companion object {
        const val ACTION_UPDATE = "com.ferhat.aodeventprogress.action.UPDATE"
        val HANDLED_ACTIONS = setOf(
            ACTION_UPDATE,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

/** Re-runs the update whenever any calendar data changes. */
class CalendarChangeJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        refreshAll(this)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        const val JOB_ID = 1001

        /** Content trigger jobs fire once, so this is called again after every run. */
        fun schedule(context: Context) {
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, CalendarChangeJob::class.java))
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(
                        CalendarContract.CONTENT_URI,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS,
                    )
                )
                .setTriggerContentUpdateDelay(1_000)
                .setTriggerContentMaxDelay(5_000)
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }

        fun cancel(context: Context) =
            context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
    }
}

/** Update now and keep watching the calendar while automatic mode is on. */
fun refreshAll(context: Context): UpdateResult {
    val result = ProgressUpdater.create(context).update()
    if (SettingsStore(context).autoEnabled) {
        CalendarChangeJob.schedule(context)
    } else {
        CalendarChangeJob.cancel(context)
    }
    return result
}
