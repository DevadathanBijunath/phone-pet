package dev.phonepet.peek

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.phonepet.R
import dev.phonepet.bunny.Bedtime
import dev.phonepet.bunny.Sound
import dev.phonepet.data.Choices
import dev.phonepet.data.PetSounds
import dev.phonepet.data.PhoneUsage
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
 * Lets the pet sit at the bottom of the apps you picked, with a running clock, and tucks the app into bed
 * when your time is up. Off until the person turns it on.
 *
 * It only looks at which app is open, the same record the rest of the app uses. It cannot see what
 * is on the screen. While the screen is off it does nothing at all.
 *
 * Every two seconds [lookAtPhone] reads the record on the worker thread and hands the result to [decide]
 * on the main thread, which shows the small [TimerPetView] or the big [BedtimeView], or takes them away.
 */
class PeekService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private val lazySounds = lazy { PetSounds(this) }
    private val sounds by lazySounds
    private lateinit var usage: PhoneUsage
    private lateinit var choices: Choices

    // Only used on the worker.
    private var openApp: String? = null
    private var readUntil = 0L

    /** The blanket is over the app. Then only the app in front matters, and it is looked at more often. */
    @Volatile private var tucking = false

    // Only used on the main thread.
    private var looking = false
    private var timerPet: TimerPetView? = null
    /** The person flicked the timer pet away. It stays away until they leave the app. */
    private var sentAway = false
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
            val busy = busyNow(this@PeekService)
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

    // Starting and stopping.

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        usage = PhoneUsage(applicationContext)
        choices = Choices(this)
        val needsType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val type = if (needsType) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, peekNotice(this), type)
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
        if (lazySounds.isInitialized()) sounds.close()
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
        removeTimerPet()
    }

    // Looking and deciding.

    private fun lookAtPhone() {
        val now = System.currentTimeMillis()
        // The first look goes back an hour, in case an app has been open for a while.
        val from = if (readUntil == 0L || readUntil > now) now - PetHealth.HOUR else readUntil - 2 * EVERY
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

    /** @param reading how the pet is, or null when none of the picked apps is open */
    private fun decide(reading: Reading.Known?) {
        if (!looking) return
        if (!allowed(this)) return stopSelf()
        if (bed != null) return
        if (reading != null) tuckIn(reading)
        if (bed != null) {
            // The small one slips away to fetch the blanket.
            timerPet?.leave()
            return
        }
        if (reading == null) {
            sentAway = false
            return removeTimerPet()
        }
        if (timerPet == null && !sentAway) addTimerPet(reading)
        timerPet?.show(reading.timeLeft, reading.overLimit, mood(reading))
        timerPet?.contentDescription = described(reading)
    }

    /** What TalkBack says about the timer pet. */
    private fun described(reading: Reading.Known): String {
        val over = reading.timeLeft == 0L
        val time = duration(if (over) reading.overLimit / PetHealth.MINUTE else roundedUp(reading.timeLeft))
        val meaning = getString(if (over) R.string.over_today else R.string.left_today)
        return "${getString(time.id, *time.parts)} $meaning"
    }

    // The blanket.

    /** Comes when the limit is reached, and again as [LimitCall] says. */
    private fun tuckIn(reading: Reading.Known) {
        // A new day or a new limit starts again.
        val day = "${reading.dayStart}/${reading.limit}/"
        val before = LimitCall.read(choices.lastCall, day)
        val due = before.due(reading.timeLeft, reading.overLimit) ?: return
        if (busyNow(this).any) return
        val since = SystemClock.elapsedRealtime()
        lateinit var new: BedtimeView
        new = BedtimeView(
            this, choices.outfit, animationsOff(this), bedMessage(reading, before),
            onAnswer = { answer ->
                if (answer == Bedtime.Answer.MORE) {
                    // The clock went on while the blanket was there.
                    val over = reading.overLimit + SystemClock.elapsedRealtime() - since
                    choices.lastCall = due.moreTime(over).write(day)
                }
                main.postDelayed(giveUp, STUCK)
            },
            onAsleep = ::goHome,
            onEnd = { if (bed === new) endBed() },
        )
        if (!show(new, bedPlace(getString(R.string.bed_name)))) return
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

    private fun bedMessage(reading: Reading.Known, before: LimitCall): String {
        val limit = words(reading.limit)
        return when {
            before.quietUntil != null -> getString(R.string.bed_promised)
            reading.overLimit < PetHealth.MINUTE -> getString(R.string.bed_first, limit)
            else -> getString(R.string.bed_again, words(reading.overLimit), limit)
        }
    }

    private fun words(time: Long) = duration(time / PetHealth.MINUTE).let { getString(it.id, *it.parts) }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(home)
    }

    private fun endBed() {
        main.removeCallbacks(guard)
        main.removeCallbacks(giveUp)
        tucking = false
        val old = bed ?: return
        bed = null
        takeAway(old)
    }

    // The timer pet.

    /** Sits down at the bottom of the app, where the person last put it. */
    private fun addTimerPet(reading: Reading.Known) {
        val density = resources.displayMetrics.density
        val place = timerPlace(choices, density)
        lateinit var new: TimerPetView
        new = TimerPetView(
            this, choices.outfit, mood(reading), animationsOff(this),
            onMove = { dx, dy ->
                val screen = resources.displayMetrics
                place.x = (place.x + dx.toInt()).coerceIn(0, max(0, screen.widthPixels - place.width))
                // Counted from the bottom, so up is more.
                place.y = (place.y - dy.toInt()).coerceIn(0, max(0, screen.heightPixels - place.height))
                if (timerPet === new) windows.updateViewLayout(new, place)
            },
            onPlaced = {
                choices.petX = (place.x / density).toInt()
                choices.petY = (place.y / density).toInt()
            },
            onSentAway = {
                sentAway = true
                new.leave()
            },
            onGone = { if (timerPet === new) removeTimerPet() },
        )
        if (show(new, place)) timerPet = new
    }

    private fun removeTimerPet() {
        val old = timerPet ?: return
        timerPet = null
        takeAway(old)
    }

    // Both.

    /** Puts a view over the open app. False when Android did not let it. */
    private fun show(view: View, place: WindowManager.LayoutParams): Boolean = try {
        windows.addView(view, place)
        true
    } catch (e: WindowManager.BadTokenException) {
        // The permission was taken away this very moment.
        Log.w("PhonePet", "Could not show ${view.javaClass.simpleName}", e)
        false
    }

    private fun takeAway(old: View) {
        try {
            windows.removeViewImmediate(old)
        } catch (e: IllegalArgumentException) {
            // Android has taken it away already.
            Log.w("PhonePet", "Was gone", e)
        }
    }

    companion object {
        /** How often it looks which app is open, in milliseconds. */
        private const val EVERY = 2_000L
        private const val EVERY_IN_BED = 500L

        /** How often it checks for calls and alarms while the blanket is there. */
        private const val GUARD = 250L

        /** After this long without a sign of life, the blanket is taken away. */
        private const val STUCK = 6_000L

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
