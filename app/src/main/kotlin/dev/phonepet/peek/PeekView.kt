package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import dev.phonepet.ui.PetStamp
import dev.phonepet.ui.SHADOW
import dev.phonepet.ui.bodyOf
import kotlin.math.exp

/** The pet, leaning in from the right edge of the screen. */
@SuppressLint("ViewConstructor") // Only ever made by PeekService.
class PeekView(context: Context, outfit: Outfit, mood: Mood, calm: Boolean, private val onSentAway: () -> Unit, private val onGone: () -> Unit) : View(context) {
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
        stamp.draw(canvas, pet, width * (.74f + (1 - inside) * .95f), height * .93f, scale, SHADOW, turn = -9f)
        postInvalidateOnAnimation()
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
