package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.graphics.withTranslation
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import dev.phonepet.ui.PetStamp
import dev.phonepet.ui.SHADOW
import dev.phonepet.ui.bodyOf
import kotlin.math.exp
import kotlin.math.sin

/** The pet, leaning in from the right edge of the screen. */
@SuppressLint("ViewConstructor") // Only ever made by PeekService.
class PeekView(
    context: Context, outfit: Outfit, mood: Mood, calm: Boolean, private val number: String, private val label: String,
    private val onSentAway: () -> Unit, private val onGone: () -> Unit,
) : View(context) {
    private val pet = bodyOf(outfit, mood, calm)
    private val stamp = PetStamp(outfit, quick = true)
    private var last = 0L

    /** 0 is hidden behind the edge, 1 is all the way in. */
    private var inside = if (calm) 1f else 0f
    private var leaving = false
    private var downX = 0f

    fun changeMood(mood: Mood) = pet.changeMood(mood)

    fun leave() {
        leaving = true
        if (pet.calm) onGone() else invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f)
        last = now
        pet.step(seconds.toDouble())
        if (!pet.calm) inside += ((if (leaving) -.15f else 1f) - inside) * (1 - exp(-seconds * 7))
        if (leaving && inside <= 0f) {
            post(onGone)
            return
        }
        val scale = height / 360f
        val hidden = (1 - inside) * width
        stamp.draw(canvas, pet, width - 110 * scale + hidden, height * .93f, scale, SHADOW, turn = -9f)
        sign(canvas, scale, hidden * 1.3f)
        postInvalidateOnAnimation()
    }

    /** A piece of paper with today's time on it, held up next to the pet. */
    private fun sign(canvas: Canvas, scale: Float, hidden: Float) {
        val wide = maxOf(bold.apply { textSize = 46f }.measureText(number), small.measureText(label)).coerceIn(90f, 210f) + 36
        // Its right side stays clear of the face.
        canvas.withTranslation(width - (205 + wide / 2) * scale + hidden, height * .81f) {
            scale(scale, scale)
            rotate(-5f + sin(pet.t * 2.1).toFloat() * 1.6f)
            drawRoundRect(-wide / 2 + 3, -47f, wide / 2 + 3, 51f, 10f, 10f, paper)
            drawRoundRect(-wide / 2, -50f, wide / 2, 48f, 10f, 10f, edge)
            if (bold.measureText(number) > wide - 24) bold.textSize *= (wide - 24) / bold.measureText(number)
            drawText(number, 0f, 0f, bold)
            drawText(label, 0f, 32f, small)
        }
    }

    private fun ink(size: Float, face: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF22305F.toInt()
        textSize = size
        typeface = face
        textAlign = Paint.Align.CENTER
    }
    private val bold = ink(46f, Typeface.DEFAULT_BOLD)
    private val small = ink(27f, Typeface.DEFAULT)
    private val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFCF3.toInt() }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2B3F7E.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called below.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val slop = ViewConfiguration.get(context).scaledTouchSlop * 2
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> downX = event.rawX
            MotionEvent.ACTION_UP -> if (event.rawX - downX > slop) onSentAway() else performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        pet.poke()
        return true
    }
}
