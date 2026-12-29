package dev.phonepet.peek

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.phonepet.MainActivity
import dev.phonepet.R
import dev.phonepet.data.Choices
import dev.phonepet.data.PhoneUsage
import dev.phonepet.health.PeekPlan
import dev.phonepet.health.PetHealth
import dev.phonepet.health.PetState
import dev.phonepet.health.Reading
import dev.phonepet.health.UsageEvent
import dev.phonepet.ui.duration
import dev.phonepet.ui.mood
import dev.phonepet.ui.roundedUp
import java.util.concurrent.Executors

/**
 * Lets the pet peek in over the apps you picked. Off until the person turns it on.
 *
 * It only looks at which app is open, the same record the rest of the app uses. It cannot see what
 * is on the screen. While the screen is off it does nothing at all.
 */
class PeekService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private lateinit var usage: PhoneUsage
    private lateinit var choices: Choices

    // Only used on the worker.
    private var openApp: String? = null
    private var readUntil = 0L

    // Only used on the main thread.
    private val plan = PeekPlan()
    private var view: PeekView? = null
    private var shown: Reading.Known? = null
    private var looking = false

    private val look = object : Runnable {
        override fun run() {
            worker.execute(::lookAtPhone)
            main.postDelayed(this, EVERY)
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) =
            if (intent.action == Intent.ACTION_SCREEN_OFF) stopLooking() else startLooking()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        usage = PhoneUsage(applicationContext)
        choices = Choices(this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, notice(), type)
        ContextCompat.registerReceiver(
            this, screen,
            IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (getSystemService(PowerManager::class.java).isInteractive) startLooking()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!choices.peek || !allowed(this)) stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        stopLooking()
        unregisterReceiver(screen)
        worker.shutdown()
        super.onDestroy()
    }

    private fun startLooking() {
        if (looking) return
        looking = true
        main.post(look)
    }

    private fun stopLooking() {
        looking = false
        main.removeCallbacks(look)
        plan.update(System.currentTimeMillis(), false, PetState.HEALTHY)
        remove()
    }

    private fun lookAtPhone() {
        val now = System.currentTimeMillis()
        // The first look goes back an hour, in case an app has been open for a while.
        val from = if (readUntil == 0L || readUntil > now) now - 60 * 60_000L else readUntil - 2 * EVERY
        readUntil = now
        usage.events(from, now).lastOrNull { it.kind == UsageEvent.Kind.OPENED }?.let { openApp = it.app }
        val reading = if (openApp in choices.apps) usage.readPet(choices, now) as? Reading.Known else null
        main.post { decide(now, reading) }
    }

    private fun decide(now: Long, reading: Reading.Known?) {
        if (!looking) return
        if (!allowed(this)) return stopSelf()
        val show = plan.update(now, reading != null, reading?.condition ?: PetState.HEALTHY)
        if (reading != null) shown = reading
        when {
            show && view == null -> reading?.let(::add)
            show -> reading?.let { view?.changeMood(mood(it)) }
            reading == null -> remove()
            else -> view?.leave()
        }
    }

    private fun add(reading: Reading.Known) {
        val density = resources.displayMetrics.density
        val calm = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val over = reading.timeLeft == 0L
        val time = duration(if (over) reading.overLimit / PetHealth.MINUTE else roundedUp(reading.timeLeft))
        val number = getString(time.id, *time.parts)
        val label = getString(if (over) R.string.peek_over else R.string.peek_left)
        val new = PeekView(
            this, choices.outfit, mood(reading), calm, number, label,
            onSentAway = {
                plan.sendAway(System.currentTimeMillis())
                view?.leave()
            },
            onGone = ::remove,
        )
        new.contentDescription = "$number $label"
        val place = WindowManager.LayoutParams(
            (WIDTH * density).toInt(), (HEIGHT * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            y = (DOWN * density).toInt()
        }
        try {
            windows.addView(new, place)
            view = new
        } catch (e: WindowManager.BadTokenException) {
            // The permission was taken away this very moment.
            Log.w("PhonePet", "Could not peek", e)
        }
    }

    private fun remove() {
        view?.let(windows::removeView)
        view = null
    }

    private fun notice(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.peek_channel), NotificationManager.IMPORTANCE_MIN),
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.note_icon)
            .setContentTitle(getString(R.string.peek_notice))
            .setContentText(getString(R.string.peek_notice_more))
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "peek"
        private const val EVERY = 2_500L
        private const val WIDTH = 200
        private const val HEIGHT = 150
        private const val DOWN = 90

        fun allowed(context: Context) = Settings.canDrawOverlays(context)

        /** Starts or stops it, whichever the person chose. */
        fun update(context: Context) {
            val service = Intent(context, PeekService::class.java)
            if (Choices(context).peek && allowed(context)) {
                try {
                    ContextCompat.startForegroundService(context, service)
                } catch (e: IllegalStateException) {
                    // Android can refuse in the background. It starts the next time the app is opened.
                    Log.w("PhonePet", "Could not start peeking", e)
                }
            } else {
                context.stopService(service)
            }
        }
    }
}

/** Starts peeking again after the phone restarts or the app is updated, if it was on. */
class PeekStarter : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) PeekService.update(context)
    }
}
