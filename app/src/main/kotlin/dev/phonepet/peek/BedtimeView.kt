package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.text.LineBreaker
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.phonepet.R
import dev.phonepet.bunny.Bedtime
import dev.phonepet.bunny.Bedtime.Answer
import dev.phonepet.bunny.Bedtime.Stage
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import dev.phonepet.ui.BedPainter
import dev.phonepet.ui.bodyOf
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * The pet tucks the app into bed when the time is up. The rules are in [Bedtime], the drawing is in [BedPainter].
 *
 * It must never trap anyone. The buttons are normal Android buttons, the window never takes the Back button,
 * and when anything goes wrong in here, [onEnd] takes it away.
 */
@SuppressLint("ViewConstructor") // Only ever made by PeekService.
class BedtimeView(
    context: Context, outfit: Outfit, calm: Boolean, message: String,
    private val onAnswer: (Answer) -> Unit,
    /** The pet is asleep. Go to the home screen. */
    private val onAsleep: () -> Unit,
    /** Nothing left to show, or something went wrong. */
    private val onEnd: () -> Unit,
) : ViewGroup(context) {
    private val one = resources.displayMetrics.density
    private fun dp(n: Number) = (n.toFloat() * one).toInt()

    private val bed = Bedtime(bodyOf(outfit, Mood.TIRED, calm).apply { if (calm) settle() })
    private val painter = BedPainter(outfit)

    private val says = words(message, SAYS)
    private val night = button(R.string.bed_night) { choose(Answer.NIGHT) }
    private val more = button(R.string.bed_more) { choose(Answer.MORE) }
    private val hint = words(context.getString(R.string.bed_hint), HINT)
    private val buttons = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        addView(night)
        addView(more)
    }
    private val content = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(says)
        addView(buttons)
        addView(hint)
        visibility = INVISIBLE
    }

    private var insets = intArrayOf(0, 0, 0)
    private var last = 0L
    private var told = false
    private var asleep = false
    private var fading = false
    private var ended = false

    /** The first picture is on the screen. */
    var drawn = false
        private set

    init {
        setWillNotDraw(false)
        clipChildren = false
        addView(content)
        ViewCompat.setAccessibilityPaneTitle(this, context.getString(R.string.bed_name))
        says.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, all ->
            val bars = all.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            insets = intArrayOf(bars.left, bars.right, bars.bottom)
            requestLayout()
            all
        }
    }

    private fun words(text: String, size: Float) = TextView(context).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        gravity = Gravity.CENTER
        // No single word alone on the last line.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) breakStrategy = LineBreaker.BREAK_STRATEGY_BALANCED
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(-1)
    }

    private fun button(text: Int, onClick: () -> Unit) = words(context.getString(text), BUTTON).apply {
        setTextColor(context.getColor(R.color.ink))
        maxLines = 2
        minHeight = dp(52)
        minWidth = dp(120)
        setPadding(dp(18), dp(8), dp(18), dp(8))
        val round = 17 * one
        val shape = GradientDrawable().apply {
            cornerRadius = round
            setColor(0xFFFFFDF8.toInt())
            setStroke(dp(2.6), 0xFF2B3C78.toInt())
        }
        val mask = GradientDrawable().apply { cornerRadius = round; setColor(-1) }
        background = RippleDrawable(ColorStateList.valueOf(0x338090C0), shape, mask)
        isFocusable = true
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Button"
            }
        }
        setOnClickListener { safely(onClick) }
    }

    // Sizes. The words are made smaller only when they would not fit on the blanket.

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val h = MeasureSpec.getSize(heightSpec)
        setMeasuredDimension(w, h)
        if (w == 0 || h == 0) return
        val free = minOf(w - insets[0] - insets[1] - dp(32), dp(520))
        val hem = dp(BedPainter.HEM_ROOM * 1.25)
        val most = h * MOST_COVER - hem - insets[2]
        val wide = w > h
        for (percent in 100 downTo 55 step 9) {
            fit(percent / 100f, free, wide)
            if (content.measuredHeight <= most) break
        }
        bed.rest = (content.measuredHeight + hem + insets[2] + dp(6)).toDouble() / h
        painter.size(w, h, one, bed.rest)
        painter.wordsEnd = content.measuredHeight + painter.unit * (BedPainter.HEM_ROOM + 22)
    }

    private fun fit(size: Float, width: Int, wide: Boolean) {
        says.setTextSize(TypedValue.COMPLEX_UNIT_SP, SAYS * size)
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, HINT * size)
        for (b in arrayOf(night, more)) b.setTextSize(TypedValue.COMPLEX_UNIT_SP, BUTTON * size)
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        night.measure(any, any)
        more.measure(any, any)
        val gap = dp(10)
        val row = night.measuredWidth + more.measuredWidth + gap <= width
        buttons.orientation = if (row) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val across = if (row) LayoutParams.WRAP_CONTENT else LayoutParams.MATCH_PARENT
        night.layoutParams = LinearLayout.LayoutParams(across, LayoutParams.WRAP_CONTENT)
        more.layoutParams = LinearLayout.LayoutParams(across, LayoutParams.WRAP_CONTENT).apply {
            if (row) marginStart = gap else topMargin = dp(8)
        }
        buttons.layoutParams = LinearLayout.LayoutParams(if (row) LayoutParams.WRAP_CONTENT else LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(if (wide) 8 else 14) }
        hint.layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(if (wide) 6 else 12) }
        content.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), any)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val left = insets[0] + (r - l - insets[0] - insets[1] - content.measuredWidth) / 2
        content.layout(left, 0, left + content.measuredWidth, content.measuredHeight)
        place()
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        if (oldW > 0) safely { bed.turned() }
        wake()
    }

    // Time.

    private val frame = Runnable { safely(::move) }

    private fun wake() {
        removeCallbacks(frame)
        postOnAnimation(frame)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        wake()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(frame)
        ended = true
    }

    private fun move() {
        if (ended || width == 0) return
        val now = System.nanoTime()
        // After standing still, one normal step.
        bed.step(if (last == 0L) 1 / 60.0 else (now - last) / 1e9)
        last = now
        place()
        invalidate()
        tell()
        if (ended) return
        // A picture only when something moves, and fewer of them when only the pet breathes.
        when {
            bed.pet.calm -> if (bed.stage != Stage.TUCK) postDelayed(frame, 200) else last = 0L
            bed.quiet && bed.pet.move == null -> postDelayed(frame, 50)
            bed.quiet -> postDelayed(frame, 25)
            else -> postOnAnimation(frame)
        }
    }

    private fun tell() {
        bed.answer?.let {
            if (!told) {
                told = true
                onAnswer(it)
            }
        }
        if (bed.nightIsOver && !asleep) {
            asleep = true
            onAsleep()
            postDelayed(::fade, LONGEST_WAIT)
        }
        if (bed.stage == Stage.GONE) end()
    }

    /** The app is not in front any more. After Good night, the night fades into the home screen. */
    fun leave() = if (asleep) fade() else end()

    private fun fade() {
        if (fading || ended) return
        fading = true
        animate().alpha(0f).setDuration(if (bed.pet.calm) 0 else 350).withEndAction(::end)
    }

    private fun end() {
        if (ended) return
        ended = true
        // Never take the window away in the middle of drawing it.
        post(onEnd)
    }

    @SuppressLint("AccessibilityFocus") // The blanket covers the app, so TalkBack has to come along.
    private fun place() {
        painter.shape(bed)
        content.translationY = painter.edgeMiddle + BedPainter.HEM_ROOM * painter.unit
        if (bed.showsButtons) {
            if (content.visibility != VISIBLE) {
                content.visibility = VISIBLE
                // Otherwise TalkBack stays in the app under the blanket and the buttons are hard to find.
                if (context.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled) {
                    postDelayed({ says.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null) }, 250)
                }
                if (!bed.pet.calm) {
                    content.alpha = 0f
                    content.animate().alpha(1f).setDuration(160)
                }
            }
            says.alpha = if (bed.held) 0f else 1f
        }
    }

    private fun choose(answer: Answer) {
        if (bed.stage != Stage.TUCK) return
        bed.choose(answer)
        if (answer == Answer.NIGHT) {
            buttons.visibility = INVISIBLE
            hint.visibility = INVISIBLE
            says.setText(R.string.bed_asleep)
            if (bed.pet.calm) bed.pet.settle()
        } else {
            content.animate().alpha(0f).setDuration(140)
        }
        wake()
    }

    override fun onDraw(canvas: Canvas) {
        if (ended) return
        try {
            painter.draw(canvas, bed)
            drawn = true
        } catch (e: RuntimeException) {
            trouble(e)
        }
    }

    // Fingers.

    private var downX = 0f
    private var downY = 0f

    /** A finger that starts on a button and moves down is pulling the blanket. */
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = event.x
            downY = event.y
        }
        if (event.actionMasked == MotionEvent.ACTION_MOVE && abs(event.y - downY) > ViewConfiguration.get(context).scaledTouchSlop) {
            return grab()
        }
        return false
    }

    private fun grab() = bed.grab((downX / width).toDouble(), (downY / height).toDouble())

    @SuppressLint("ClickableViewAccessibility") // Only for fun. The buttons do everything too.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        safely { touched(event) }
        return true
    }

    private fun touched(event: MotionEvent) {
        val pet = bed.pet
        val scale = painter.petScale()
        val petX = ((event.x - width / 2f) / scale).toDouble()
        val petY = ((event.y - painter.petY(bed)) / scale).toDouble()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                if (!grab() && !pet.calm && petY < 0 && hypot(petX, petY + 125) < 170) pet.touch(petX, petY)
            }
            MotionEvent.ACTION_MOVE -> {
                if (bed.held) bed.drag((event.x / width).toDouble(), (event.y / height).toDouble())
                if (!pet.calm) pet.lookAt(petX, petY)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                bed.letGo()
                pet.lookAway()
            }
        }
        wake()
    }

    private inline fun safely(what: () -> Unit) {
        try {
            what()
        } catch (e: RuntimeException) {
            trouble(e)
        }
    }

    private fun trouble(e: RuntimeException) {
        Log.e("PhonePet", "The blanket goes away", e)
        end()
    }

    private companion object {
        const val SAYS = 21f
        const val BUTTON = 18f
        const val HINT = 19f
        /** For the home screen to appear under the night. */
        const val LONGEST_WAIT = 1500L
        /** The pet's face stays free above it. */
        const val MOST_COVER = .78f
    }
}

/** Lets the body come to rest with its eyes open, for people who turned animations off. */
private fun Bunny.settle() {
    repeat(90) { step(1 / 60.0) }
    while (blink > 0) step(1 / 60.0)
}
