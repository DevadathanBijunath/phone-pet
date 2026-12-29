package dev.phonepet.widget

import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import dev.phonepet.MainActivity
import dev.phonepet.R
import dev.phonepet.data.Choices
import dev.phonepet.data.DayNotes
import dev.phonepet.data.PhoneUsage
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading
import dev.phonepet.health.Unknown
import dev.phonepet.ui.Words
import dev.phonepet.ui.duration
import dev.phonepet.ui.feeling
import dev.phonepet.ui.mood
import dev.phonepet.ui.petPicture
import dev.phonepet.ui.roundedUp
import java.util.Date
import java.util.concurrent.Executors

/**
 * The home screen widget.
 *
 * It cannot be live: Android only lets a widget update now and then. So it always shows the time of
 * its last update, and tapping that time updates it.
 */
class PetWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            REFRESH, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    // Also called after a restart and after an app update, so the job is always there when needed.
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetRefreshJob.start(context)
        refresh(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    override fun onDisabled(context: Context) = WidgetRefreshJob.stop(context)

    private fun refresh(context: Context) {
        val pending = goAsync()
        refreshSoon(context) { pending.finish() }
    }

    companion object {
        const val REFRESH = "dev.phonepet.REFRESH_WIDGET"
        private val worker = Executors.newSingleThreadExecutor()

        /** Updates every placed widget off the main thread. Does nothing when there are none. */
        fun refreshSoon(context: Context, done: () -> Unit = {}) {
            val app = context.applicationContext
            worker.execute {
                try {
                    draw(app)
                } finally {
                    done()
                }
            }
        }

        private fun draw(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, PetWidget::class.java))
            if (ids.isEmpty()) return
            val now = System.currentTimeMillis()
            val choices = Choices(context)
            val reading = PhoneUsage(context).readPet(choices, now)
            val picture = petPicture(choices.outfit, mood(reading), PICTURE)
            val small = views(context, R.layout.widget_small, reading, picture, now)
            val wide = views(context, R.layout.widget_wide, reading, picture, now)
            for (id in ids) {
                val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RemoteViews(mapOf(SizeF(100f, 100f) to small, SizeF(WIDE_FROM.toFloat(), 80f) to wide))
                } else {
                    val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                    if (width >= WIDE_FROM) wide else small
                }
                manager.updateAppWidget(id, views)
            }
        }

        private fun views(context: Context, layout: Int, reading: Reading, picture: Bitmap, now: Long): RemoteViews {
            fun text(words: Words): String =
                context.getString(words.id, *words.parts.map { if (it is Words) text(it) else it }.toTypedArray())

            val time = DateFormat.getTimeFormat(context).format(Date(now))
            val left = when (reading) {
                is Reading.Known ->
                    if (reading.timeLeft > 0) Words(R.string.widget_left, duration(roundedUp(reading.timeLeft)))
                    else Words(R.string.widget_over, duration(reading.overLimit / PetHealth.MINUTE))
                is Reading.NotSure ->
                    Words(if (reading.why == Unknown.NO_DATA) R.string.widget_unsure_data else R.string.widget_unsure)
            }
            val leftText = text(left)
            val feelingText = text(feeling(reading))
            return RemoteViews(context.packageName, layout).apply {
                setImageViewBitmap(R.id.pet, picture)
                setTextViewText(R.id.time_left, leftText)
                setTextViewText(R.id.as_of, context.getString(R.string.widget_as_of, time))
                setContentDescription(R.id.as_of, context.getString(R.string.widget_refresh, time))
                if (layout == R.layout.widget_wide) {
                    setTextViewText(R.id.feeling, feelingText)
                    setViewVisibility(R.id.feeling, if (reading is Reading.Known) View.VISIBLE else View.GONE)
                }
                setContentDescription(android.R.id.background, "$feelingText. $leftText")
                setOnClickPendingIntent(
                    android.R.id.background,
                    PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
                )
                setOnClickPendingIntent(
                    R.id.as_of,
                    PendingIntent.getBroadcast(
                        context, 0, Intent(context, PetWidget::class.java).setAction(REFRESH), PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
        }

        private const val WIDE_FROM = 200
        private const val PICTURE = 400
    }
}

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
