package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.graphics.withTranslation
import dev.phonepet.bunny.Mood
import dev.phonepet.health.timer
import dev.phonepet.pets.Outfit
import dev.phonepet.ui.PetStamp
import dev.phonepet.ui.SHADOW
import dev.phonepet.ui.bodyOf
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/** The small pet that sits at the bottom of the app you are in, holding the time you have left. */
@SuppressLint("ViewConstructor") // Only ever made by PeekService.
class TimerPetView(
    context: Context,
    outfit: Outfit,
    mood: Mood,
    calm: Boolean,
    private val onMove: (dx: Float, dy: Float) -> Unit,
    private val onPlaced: () -> Unit,
    /** The person flicked it away. */
    private val onSentAway: () -> Unit,
    /** It has slipped off the screen. */
    private val onGone: () -> Unit,
) : View(context) {
    private val pet = bodyOf(outfit, mood, calm)
    private val stamp = PetStamp(outfit, quick = true)
    private var last = 0L

    /** 0 is hidden below, 1 is sitting there. */
    private var up = if (calm) 1f else 0f
    private var leaving = false

    // The time when it was last read. In between, the view counts by itself.
    private var left = 0L
    private var over = 0L
    private var readAt = 0L

    // The finger: where and when it was last, how far it went, and how fast it goes sideways.
    private var lastX = 0f
    private var lastY = 0f
    private var lastTime = 0L
    private var moved = 0f
    private var speed = 0f
    private var dragging = false

    /** Until then it draws every picture, because somebody touched it. */
    private var smoothUntil = 0L

    fun show(timeLeft: Long, overLimit: Long, mood: Mood) {
        left = timeLeft
        over = overLimit
        readAt = SystemClock.elapsedRealtime()
        pet.changeMood(mood)
    }

    fun leave() {
        leaving = true
        if (pet.calm) onGone() else invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f)
        last = now
        pet.step(seconds.toDouble())
        if (!pet.calm) up += ((if (leaving) -.15f else 1f) - up) * (1 - exp(-seconds * 8))
        if (leaving && up <= 0f) {
            post(onGone)
            return
        }
        val scale = height / UNITS_HIGH
        val hidden = (1 - up) * height
        stamp.draw(canvas, pet, MIDDLE * scale, height * FLOOR + hidden, scale, SHADOW)
        sign(canvas, scale, hidden)
        // Far fewer pictures a second while nobody touches it, to save battery.
        when {
            dragging || leaving || up < .98f || now < smoothUntil -> postInvalidateOnAnimation()
            pet.calm -> postInvalidateDelayed(250)
            else -> postInvalidateDelayed(if (pet.move != null) 40 else 90)
        }
    }

    /** The paper with the time on it. */
    private fun sign(canvas: Canvas, scale: Float, hidden: Float) {
        val time = timer(left, over, SystemClock.elapsedRealtime() - readAt)
        // As wide as the widest digits, so it does not shake while it counts.
        val wide = number.measureText(time.replace(Regex("\\d"), "0")) + 44
        canvas.withTranslation((MIDDLE + 103 + wide / 2) * scale, height * .80f + hidden) {
            scale(scale, scale)
            rotate(-3f + if (pet.calm) 0f else sin(pet.time * 2.1).toFloat() * 1.2f)
            // The paper is a little off its line, like the colours of the pet.
            drawRoundRect(-wide / 2 + 4, -58f, wide / 2 + 4, 52f, 16f, 16f, paper)
            drawRoundRect(-wide / 2, -62f, wide / 2, 48f, 16f, 16f, edge)
            number.color = if (time.startsWith("+")) RED else INK
            drawText(time, 0f, 19f, number)
        }
    }

    private val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 74f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
    }
    private val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFCF3.toInt() }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2B3F7E.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 7f
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called below.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val far = ViewConfiguration.get(context).scaledTouchSlop
        // The window moves with the finger, so only places on the whole screen count.
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                moved = 0f
                speed = 0f
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - lastX
                val dy = event.rawY - lastY
                moved += hypot(dx, dy)
                val seconds = (event.eventTime - lastTime) / 1000f
                if (seconds > 0) speed += (dx / seconds - speed) * .5f
                if (moved > far) {
                    if (!dragging) pet.pull(0.0, -60.0)
                    dragging = true
                    onMove(dx, dy)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                // A finger that stopped before it let go was not flicking.
                val fast = if (event.eventTime - lastTime > 80) 0f else speed
                pet.letGo()
                when {
                    !dragging -> if (event.actionMasked == MotionEvent.ACTION_UP) tap(event)
                    abs(fast) > FLICK * resources.displayMetrics.density -> onSentAway()
                    else -> onPlaced()
                }
                dragging = false
            }
        }
        if (event.actionMasked != MotionEvent.ACTION_UP) lastTime = event.eventTime
        lastX = event.rawX
        lastY = event.rawY
        smoothUntil = System.nanoTime() + SMOOTH_FOR
        invalidate()
        return true
    }

    /** Where the finger was, in the pet's units. Null when TalkBack clicked. */
    private var tapped: DoubleArray? = null

    private fun tap(event: MotionEvent) {
        val scale = height / UNITS_HIGH
        val x = event.x / scale - MIDDLE
        val y = (event.y - height * FLOOR) / scale
        tapped = doubleArrayOf(x.toDouble(), y.toDouble())
        performClick()
    }

    override fun performClick(): Boolean {
        super.performClick()
        tapped?.let { pet.touch(it[0], it[1]) } ?: pet.poke()
        tapped = null
        return true
    }

    private companion object {
        /** The window is this many of the pet's units high. */
        const val UNITS_HIGH = 400f

        /** How far down the window the pet's feet are. */
        const val FLOOR = .95f

        /** The pet's middle, in units from the left. There is room for a sick pet, which is wider. */
        const val MIDDLE = 222f

        /** A finger this fast sends it away, in dp a second. */
        const val FLICK = 1300

        /** Two seconds, in nanoseconds. */
        const val SMOOTH_FOR = 2_000_000_000L

        const val INK = 0xFF22305F.toInt()
        const val RED = 0xFFD23B2A.toInt()
    }
}
