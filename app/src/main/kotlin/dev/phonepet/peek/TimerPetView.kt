package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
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
    context: Context, outfit: Outfit, mood: Mood, calm: Boolean,
    private val onMove: (dx: Float, dy: Float) -> Unit,
    private val onPlaced: () -> Unit,
    private val onSentAway: () -> Unit,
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

    private var lastX = 0f
    private var lastY = 0f
    private var moved = 0f
    private var dragging = false
    private var smoothUntil = 0L
    private var speed: VelocityTracker? = null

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
        val scale = height / 400f
        val hidden = (1 - up) * height
        stamp.draw(canvas, pet, MIDDLE * scale, height * .95f + hidden, scale, SHADOW)
        sign(canvas, scale, hidden)
        // Far fewer pictures a second while nobody touches it, to save battery.
        when {
            dragging || leaving || up < .98f || now < smoothUntil -> postInvalidateOnAnimation()
            pet.calm -> postInvalidateDelayed(250)
            else -> postInvalidateDelayed(if (pet.move != null) 40 else 90)
        }
    }

    private fun sign(canvas: Canvas, scale: Float, hidden: Float) {
        val time = timer(left, over, SystemClock.elapsedRealtime() - readAt)
        // As wide as the widest digits, so it does not shake while it counts.
        val wide = number.measureText(time.replace(Regex("\\d"), "0")) + 44
        canvas.withTranslation((MIDDLE + 103 + wide / 2) * scale, height * .80f + hidden) {
            scale(scale, scale)
            rotate(-3f + if (pet.calm) 0f else sin(pet.t * 2.1).toFloat() * 1.2f)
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
        val place = MotionEvent.obtain(event).apply { setLocation(event.rawX, event.rawY) }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                moved = 0f
                speed = VelocityTracker.obtain()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - lastX
                val dy = event.rawY - lastY
                moved += hypot(dx, dy)
                if (moved > far) {
                    if (!dragging) pet.pull(0.0, -60.0)
                    dragging = true
                    onMove(dx, dy)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                speed?.addMovement(place)
                speed?.computeCurrentVelocity(1000)
                val fast = speed?.xVelocity ?: 0f
                pet.letGo()
                when {
                    !dragging -> if (event.actionMasked == MotionEvent.ACTION_UP) {
                        val scale = height / 400f
                        tapped = doubleArrayOf((event.x / scale - MIDDLE).toDouble(), ((event.y - height * .95f) / scale).toDouble())
                        performClick()
                    }
                    abs(fast) > FLICK * resources.displayMetrics.density -> onSentAway()
                    else -> onPlaced()
                }
                dragging = false
                speed?.recycle()
                speed = null
            }
        }
        speed?.addMovement(place)
        place.recycle()
        lastX = event.rawX
        lastY = event.rawY
        smoothUntil = System.nanoTime() + 2_000_000_000L
        invalidate()
        return true
    }

    private var tapped: DoubleArray? = null

    override fun performClick(): Boolean {
        super.performClick()
        tapped?.let { pet.touch(it[0], it[1]) } ?: pet.poke()
        tapped = null
        return true
    }

    private companion object {
        /** Room for a sick pet, which is wider. */
        const val MIDDLE = 222f
        const val FLICK = 1300
        const val INK = 0xFF22305F.toInt()
        const val RED = 0xFFD23B2A.toInt()
    }
}
