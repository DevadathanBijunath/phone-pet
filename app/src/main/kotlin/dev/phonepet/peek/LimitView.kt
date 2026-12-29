package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.withSave
import dev.phonepet.R
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import dev.phonepet.ui.PetStamp
import dev.phonepet.ui.SHADOW
import dev.phonepet.ui.bodyOf
import kotlin.math.exp

/** The pet stands on a card at the bottom of the screen and says that the time is up. */
@SuppressLint("ViewConstructor") // Only ever made by PeekService.
class LimitView(
    context: Context, outfit: Outfit, mood: Mood, calm: Boolean, title: String, body: String,
    onStop: () -> Unit, private val onLater: () -> Unit,
) : FrameLayout(context) {
    private val one = resources.displayMetrics.density
    private fun dp(n: Int) = (n * one).toInt()

    private val pet = Standing(context, outfit, mood, calm)
    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val corner = 28 * one
        background = GradientDrawable().apply {
            setColor(context.getColor(R.color.background))
            cornerRadii = floatArrayOf(corner, corner, corner, corner, 0f, 0f, 0f, 0f)
        }
        setPadding(dp(24), dp(30), dp(24), dp(20))
        // Touches on the card are not touches next to it.
        isClickable = true
    }

    init {
        setBackgroundColor(0x8010182F.toInt())
        setOnClickListener { onLater() }
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        card.addView(words(title, 30f, R.color.ink, bold = true))
        card.addView(words(body, 17f, R.color.ink_soft, bold = false), room(top = 6))
        card.addView(button(R.string.call_stop, filled = true, onStop), room(top = 22, wide = true))
        card.addView(button(R.string.call_later, filled = false, onLater), room(top = 4, wide = true))
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            // Its paws hang over the edge of the card.
            addView(card, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(PET_HIGH - 26) })
        }
        clipChildren = false
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply { width = LayoutParams.MATCH_PARENT })
        addView(pet, LayoutParams(LayoutParams.MATCH_PARENT, dp(PET_HIGH), Gravity.BOTTOM))
        column.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> pet.translationY = -(card.height - 26 * one) }
        setOnApplyWindowInsetsListener { _, insets ->
            @Suppress("DEPRECATION")
            val below = if (android.os.Build.VERSION.SDK_INT >= 30) insets.getInsets(WindowInsets.Type.systemBars()).bottom else insets.systemWindowInsetBottom
            card.setPadding(dp(24), dp(30), dp(24), dp(20) + below)
            insets
        }
        if (!calm) {
            alpha = 0f
            animate().alpha(1f).setDuration(180)
            card.translationY = 320 * one
            card.animate().translationY(0f).setDuration(320).setInterpolator(android.view.animation.DecelerateInterpolator(2f))
        }
    }

    private fun room(top: Int, wide: Boolean = false) = LinearLayout.LayoutParams(
        if (wide) LayoutParams.MATCH_PARENT else LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = dp(top) }

    private fun words(text: String, size: Float, color: Int, bold: Boolean) = TextView(context).apply {
        this.text = text
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(context.getColor(color))
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun button(text: Int, filled: Boolean, onClick: () -> Unit) =
        words(context.getString(text), 17f, if (filled) R.color.background else R.color.ink, bold = filled).apply {
            minHeight = dp(54)
            val shape = GradientDrawable().apply {
                cornerRadius = 27 * one
                setColor(if (filled) context.getColor(R.color.ink) else 0)
            }
            val mask = GradientDrawable().apply { cornerRadius = 27 * one; setColor(-1) }
            background = RippleDrawable(ColorStateList.valueOf(0x338090C0), shape, mask)
            isClickable = true
            isFocusable = true
            accessibilityDelegate = object : AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = "android.widget.Button"
                }
            }
            setOnClickListener { onClick() }
        }

    /** Jumps up from behind the card and waits there. */
    private class Standing(context: Context, outfit: Outfit, mood: Mood, calm: Boolean) : View(context) {
        private val pet = bodyOf(outfit, mood, calm)
        private val stamp = PetStamp(outfit, quick = true)
        private var last = 0L
        private var up = if (calm) 1f else 0f
        private var waited = 0f

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onDraw(canvas: Canvas) {
            val now = System.nanoTime()
            val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f)
            last = now
            waited += seconds
            pet.step(seconds.toDouble())
            if (!pet.calm && waited > .12f) up += (1 - up) * (1 - exp(-seconds * 9))
            val scale = height / 400f
            canvas.withSave {
                // Behind the card until it has jumped up.
                if (up < .97f) clipRect(0f, -height.toFloat(), width.toFloat(), height * .9f)
                stamp.draw(this, pet, width / 2f, height * (.94f + (1 - up) * .95f), scale, SHADOW)
            }
            postInvalidateOnAnimation()
        }

        @SuppressLint("ClickableViewAccessibility") // Only for fun, the buttons do the work.
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val scale = height / 400f
            val x = (event.x - width / 2f) / scale
            if (kotlin.math.abs(x) > 180) return false
            if (event.actionMasked == MotionEvent.ACTION_UP) pet.touch(x.toDouble(), ((event.y - height * .94f) / scale).toDouble())
            return true
        }
    }

    private companion object {
        const val PET_HIGH = 260
    }
}
