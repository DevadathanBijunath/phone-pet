package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.util.Log
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat.Type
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

/**
 * The pet tucks the app into bed when the time is up. The rules are in [Bedtime], the drawing is in
 * [BedPainter], and the words and buttons are in [BedtimeWords].
 *
 * It must never trap anyone. The buttons are normal Android buttons, the window never takes the Back button,
 * and when anything goes wrong in here, [onEnd] takes it away.
 */
@SuppressLint("ViewConstructor") // Only ever made by PeekService.
class BedtimeView(
    context: Context,
    outfit: Outfit,
    calm: Boolean,
    message: String,
    private val onAnswer: (Answer) -> Unit,
    /** The pet is asleep. Go to the home screen. */
    private val onAsleep: () -> Unit,
    /** Nothing left to show, or something went wrong. */
    private val onEnd: () -> Unit,
) : ViewGroup(context) {
    private val density = resources.displayMetrics.density

    private val bed = Bedtime(bodyOf(outfit, Mood.TIRED, calm).apply { if (calm) settle() })
    private val painter = BedPainter(outfit)

    private val words = BedtimeWords(
        context, message,
        onNight = { safely { choose(Answer.NIGHT) } },
        onMore = { safely { choose(Answer.MORE) } },
    ).apply { visibility = INVISIBLE }

    /** The bars and the camera take this much of the left, the right and the bottom. */
    private var insets = intArrayOf(0, 0, 0)

    /** When it last moved, or 0 after standing still. */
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
        addView(words)
        ViewCompat.setAccessibilityPaneTitle(this, context.getString(R.string.bed_name))
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, all ->
            val bars = all.getInsets(Type.systemBars() or Type.displayCutout())
            insets = intArrayOf(bars.left, bars.right, bars.bottom)
            requestLayout()
            all
        }
    }

    private fun dp(n: Number) = (n.toFloat() * density).toInt()

    // Sizes. The blanket comes up as far as the words need.

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val h = MeasureSpec.getSize(heightSpec)
        setMeasuredDimension(w, h)
        if (w == 0 || h == 0) return
        val free = minOf(w - insets[0] - insets[1] - dp(32), dp(520))
        val hem = dp(BedPainter.HEM_ROOM * 1.25)
        words.fit(free, most = h * MOST_COVER - hem - insets[2], lyingDown = w > h)
        bed.rest = (words.measuredHeight + hem + insets[2] + dp(6)).toDouble() / h
        painter.size(w, h, density, bed.rest)
        painter.wordsEnd = words.measuredHeight + painter.unit * (BedPainter.HEM_ROOM + 22)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val left = insets[0] + (r - l - insets[0] - insets[1] - words.measuredWidth) / 2
        words.layout(left, 0, left + words.measuredWidth, words.measuredHeight)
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

    /** Tells the service what happened, each thing once. */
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

    /** Puts the words where the blanket is now. */
    private fun place() {
        painter.shape(bed)
        words.translationY = painter.edgeMiddle + BedPainter.HEM_ROOM * painter.unit
        if (!bed.showsButtons) return
        if (words.visibility != VISIBLE) showWords()
        words.says.alpha = if (bed.held) 0f else 1f
    }

    @SuppressLint("AccessibilityFocus") // The blanket covers the app, so TalkBack has to come along.
    private fun showWords() {
        words.visibility = VISIBLE
        // Otherwise TalkBack stays in the app under the blanket and the buttons are hard to find.
        if (context.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled) {
            postDelayed({
                words.says.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
            }, 250)
        }
        if (!bed.pet.calm) {
            words.alpha = 0f
            words.animate().alpha(1f).setDuration(160)
        }
    }

    private fun choose(answer: Answer) {
        if (bed.stage != Stage.TUCK) return
        bed.choose(answer)
        if (answer == Answer.NIGHT) {
            words.sayGoodNight()
            if (bed.pet.calm) bed.pet.settle()
        } else {
            words.animate().alpha(0f).setDuration(140)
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
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        return event.actionMasked == MotionEvent.ACTION_MOVE && abs(event.y - downY) > slop && grab()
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
                val onPet = petY < 0 && hypot(petX, petY + 125) < 170
                if (!grab() && !pet.calm && onPet) pet.touch(petX, petY)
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

    /** Whatever goes wrong in here, the person gets their phone back. */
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
