package dev.phonepet.widget

import android.app.PendingIntent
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

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, options: Bundle,
    ) = refresh(context)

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
                    val options = manager.getAppWidgetOptions(id)
                    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                    if (width >= WIDE_FROM) wide else small
                }
                manager.updateAppWidget(id, views)
            }
        }

        private fun views(
            context: Context, layout: Int, reading: Reading, picture: Bitmap, now: Long,
        ): RemoteViews {
            val time = DateFormat.getTimeFormat(context).format(Date(now))
            val leftText = context.text(timeLeft(reading))
            val feelingText = context.text(feeling(reading))
            val openApp = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            val refresh = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, PetWidget::class.java).setAction(REFRESH), PendingIntent.FLAG_IMMUTABLE,
            )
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
                setOnClickPendingIntent(android.R.id.background, openApp)
                setOnClickPendingIntent(R.id.as_of, refresh)
            }
        }

        private fun timeLeft(reading: Reading): Words = when (reading) {
            is Reading.Known ->
                if (reading.timeLeft > 0) Words(R.string.widget_left, duration(roundedUp(reading.timeLeft)))
                else Words(R.string.widget_over, duration(reading.overLimit / PetHealth.MINUTE))
            is Reading.NotSure ->
                if (reading.why == Unknown.NO_DATA) Words(R.string.widget_unsure_data)
                else Words(R.string.widget_unsure)
        }

        /** Words can have other words inside them, like "20 min" in "20 min left". */
        private fun Context.text(words: Words): String =
            getString(words.id, *words.parts.map { if (it is Words) text(it) else it }.toTypedArray())

        /** From this width on, in dp, there is room for words next to the pet. */
        private const val WIDE_FROM = 200

        /** The pet's picture is this many pixels wide and high. */
        private const val PICTURE = 400
    }
}
