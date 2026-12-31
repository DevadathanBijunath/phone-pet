package dev.phonepet.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import dev.phonepet.data.DayNotes
import dev.phonepet.health.PetHealth

/**
 * Updates the widget about every 15 minutes, the shortest gap Android allows for repeating work.
 * It never wakes a sleeping phone and it waits when the battery is low.
 */
class WidgetRefreshJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        PetWidget.refreshSoon(this) {
            // A good moment to write yesterday in the diary, before Android forgets it.
            DayNotes(this).update()
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        private const val ID = 1

        fun start(context: Context) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (jobs.getPendingJob(ID) != null) return
            jobs.schedule(
                JobInfo.Builder(ID, ComponentName(context, WidgetRefreshJob::class.java))
                    .setPeriodic(15 * PetHealth.MINUTE)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
        }

        fun stop(context: Context) = context.getSystemService(JobScheduler::class.java).cancel(ID)
    }
}
