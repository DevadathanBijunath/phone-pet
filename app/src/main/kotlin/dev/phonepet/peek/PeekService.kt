package dev.phonepet.peek

import android.app.KeyguardManager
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
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.phonepet.MainActivity
import dev.phonepet.R
import dev.phonepet.bunny.Bedtime
import dev.phonepet.bunny.Sound
import dev.phonepet.data.Choices
import dev.phonepet.data.PetSounds
import dev.phonepet.data.PhoneUsage
import dev.phonepet.health.Busy
import dev.phonepet.health.LimitCall
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading
import dev.phonepet.health.UsageEvent
import dev.phonepet.ui.duration
import dev.phonepet.ui.mood
import dev.phonepet.ui.roundedUp
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Lets the pet sit at the bottom of the apps you picked, with a running clock, and tucks the app into bed when your time is up. Off until the person turns it on.
 *
 * It only looks at which app is open, the same record the rest of the app uses. It cannot see what
 * is on the screen. While the screen is off it does nothing at all.
 */
class PeekService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private val sounded = lazy { PetSounds(this) }
    private val sounds by sounded
    private lateinit var usage: PhoneUsage
    private lateinit var choices: Choices

    // Only used on the worker.
    private var openApp: String? = null
    private var readUntil = 0L

    /** The blanket is over the app. Then only the app in front matters, and it is looked at more often. */
    @Volatile private var tucking = false

    // Only used on the main thread.
    private var view: TimerPetView? = null
    private var sentAway = false
    private var looking = false
    private var bed: BedtimeView? = null
    private var bedSince = 0L
    private var lookedAt = 0L

    private val look = object : Runnable {
        override fun run() {
            worker.execute(::lookAtPhone)
            main.postDelayed(this, if (bed == null) EVERY else EVERY_IN_BED)
        }
    }

    /** Calls, alarms and the lock screen come first. And if the blanket is stuck in any way, it goes. */
    private val guard = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val view = bed ?: return
            val stuck = (!view.drawn && now - bedSince > STUCK) || now - lookedAt > STUCK
            val busy = busy()
            if (stuck || busy.any) {
                Log.i("PhonePet", "The blanket makes room: stuck $stuck, $busy")
                return endBed()
            }
            main.postDelayed(this, GUARD)
        }
    }
    private val giveUp = Runnable { endBed() }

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
        if (sounded.isInitialized()) sounds.close()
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
        endBed()
        sentAway = false
        remove()
    }

    private fun lookAtPhone() {
        val now = System.currentTimeMillis()
        // The first look goes back an hour, in case an app has been open for a while.
        val from = if (readUntil == 0L || readUntil > now) now - 60 * 60_000L else readUntil - 2 * EVERY
        readUntil = now
        usage.events(from, now).lastOrNull { it.kind == UsageEvent.Kind.OPENED }?.let { openApp = it.app }
        val picked = openApp in choices.apps
        if (tucking) {
            main.post {
                lookedAt = SystemClock.elapsedRealtime()
                if (!allowed(this)) endBed() else if (!picked) bed?.leave()
            }
            return
        }
        val reading = if (picked) usage.readPet(choices, now) as? Reading.Known else null
        main.post { decide(reading) }
    }

    private fun decide(reading: Reading.Known?) {
        if (!looking) return
        if (!allowed(this)) return stopSelf()
        if (bed != null) return
        if (reading != null) tuckIn(reading)
        // The small one slips away to fetch the blanket.
        if (bed != null) return view?.leave() ?: Unit
        if (reading == null) {
            sentAway = false
            return remove()
        }
        if (view == null && !sentAway) add(reading)
        view?.show(reading.timeLeft, reading.overLimit, mood(reading))
        view?.contentDescription = described(reading)
    }

    private fun described(reading: Reading.Known): String {
        val over = reading.timeLeft == 0L
        val time = duration(if (over) reading.overLimit / PetHealth.MINUTE else roundedUp(reading.timeLeft))
        return "${getString(time.id, *time.parts)} ${getString(if (over) R.string.over_today else R.string.left_today)}"
    }

    /** Comes when the limit is reached, and again as [LimitCall] says. */
    private fun tuckIn(reading: Reading.Known) {
        // A new day or a new limit starts again.
        val day = "${reading.dayStart}/${reading.limit}/"
        val before = LimitCall.read(choices.lastCall, day)
        val due = before.due(reading.timeLeft, reading.overLimit) ?: return
        if (busy().any) return
        val limit = words(reading.limit)
        val message = when {
            before.quietUntil != null -> getString(R.string.bed_promised)
            reading.overLimit < PetHealth.MINUTE -> getString(R.string.bed_first, limit)
            else -> getString(R.string.bed_again, words(reading.overLimit), limit)
        }
        val since = SystemClock.elapsedRealtime()
        lateinit var new: BedtimeView
        new = BedtimeView(
            this, choices.outfit, calm(), message,
            onAnswer = { answer ->
                if (answer == Bedtime.Answer.MORE) {
                    val over = reading.overLimit + SystemClock.elapsedRealtime() - since
                    choices.lastCall = due.moreTime(over).write(day)
                }
                main.postDelayed(giveUp, STUCK)
            },
            onAsleep = {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            onEnd = { if (bed === new) endBed() },
        )
        // It never takes the focus, so Back, Home and the notifications work as always.
        val place = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = getString(R.string.bed_name)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        try {
            windows.addView(new, place)
        } catch (e: WindowManager.BadTokenException) {
            Log.w("PhonePet", "Could not tuck in", e)
            return
        }
        bed = new
        bedSince = since
        lookedAt = since
        tucking = true
        choices.lastCall = due.write(day)
        if (choices.sounds) sounds.play(Sound.SQUEAK)
        main.postDelayed(guard, GUARD)
        main.removeCallbacks(look)
        main.postDelayed(look, EVERY_IN_BED)
    }

    private fun words(time: Long) = duration(time / PetHealth.MINUTE).let { getString(it.id, *it.parts) }

    private fun endBed() {
        main.removeCallbacks(guard)
        main.removeCallbacks(giveUp)
        tucking = false
        val old = bed ?: return
        bed = null
        takeAway(old)
    }

    /** None of this needs a permission. */
    private fun busy(): Busy {
        val audio = getSystemService(AudioManager::class.java)
        val playing = audio.activePlaybackConfigurations.map { it.audioAttributes.usage }
        return Busy(
            locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked,
            call = audio.mode != AudioManager.MODE_NORMAL || playing.any { it == AudioAttributes.USAGE_NOTIFICATION_RINGTONE || it == AudioAttributes.USAGE_VOICE_COMMUNICATION },
            alarm = AudioAttributes.USAGE_ALARM in playing,
        )
    }

    private fun calm() = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    /** Sits down at the bottom of the app, where the person last put it. */
    private fun add(reading: Reading.Known) {
        val density = resources.displayMetrics.density
        val place = WindowManager.LayoutParams(
            (WIDTH * density).toInt(), (HEIGHT * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = ((choices.petX ?: LEFT) * density).toInt()
            y = ((choices.petY ?: UP) * density).toInt()
        }
        lateinit var new: TimerPetView
        new = TimerPetView(
            this, choices.outfit, mood(reading), calm(),
            onMove = { dx, dy ->
                val screen = resources.displayMetrics
                place.x = (place.x + dx.toInt()).coerceIn(0, max(0, screen.widthPixels - place.width))
                place.y = (place.y - dy.toInt()).coerceIn(0, max(0, screen.heightPixels - place.height))
                if (view === new) windows.updateViewLayout(new, place)
            },
            onPlaced = {
                choices.petX = (place.x / density).toInt()
                choices.petY = (place.y / density).toInt()
            },
            onSentAway = {
                sentAway = true
                new.leave()
            },
            onGone = { if (view === new) remove() },
        )
        try {
            windows.addView(new, place)
            view = new
        } catch (e: WindowManager.BadTokenException) {
            // The permission was taken away this very moment.
            Log.w("PhonePet", "Could not peek", e)
        }
    }

    private fun remove() {
        val old = view ?: return
        view = null
        takeAway(old)
    }

    private fun takeAway(old: View) {
        try {
            windows.removeViewImmediate(old)
        } catch (e: IllegalArgumentException) {
            // Android has taken it away already.
            Log.w("PhonePet", "Was gone", e)
        }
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
        private const val EVERY = 2_000L
        private const val EVERY_IN_BED = 500L
        private const val GUARD = 250L
        private const val STUCK = 6_000L
        private const val WIDTH = 174
        private const val HEIGHT = 104
        /** Above the row of buttons most apps have at the bottom. */
        private const val UP = 58
        private const val LEFT = 8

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
