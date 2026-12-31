package dev.phonepet.peek

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.text.LineBreaker
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import dev.phonepet.R

/**
 * What is written on the blanket: a sentence, the two buttons and a hint.
 * The words are made smaller only when they would not fit.
 */
@SuppressLint("ViewConstructor") // Only ever made by BedtimeView.
internal class BedtimeWords(
    context: Context,
    message: String,
    onNight: () -> Unit,
    onMore: () -> Unit,
) : LinearLayout(context) {
    private val density = resources.displayMetrics.density

    val says = words(message, SAYS)
    private val night = button(R.string.bed_night, onNight)
    private val more = button(R.string.bed_more, onMore)
    private val hint = words(context.getString(R.string.bed_hint), HINT)
    private val buttons = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        addView(night)
        addView(more)
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(says)
        addView(buttons)
        addView(hint)
        says.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
    }

    /** The pet sleeps, and there is nothing left to choose. */
    fun sayGoodNight() {
        buttons.visibility = INVISIBLE
        hint.visibility = INVISIBLE
        says.setText(R.string.bed_asleep)
    }

    /** Makes everything as big as fits into [most] pixels of height. */
    fun fit(width: Int, most: Float, lyingDown: Boolean) {
        for (percent in 100 downTo 55 step 9) {
            measureAt(percent / 100f, width, lyingDown)
            if (measuredHeight <= most) break
        }
    }

    private fun measureAt(size: Float, width: Int, lyingDown: Boolean) {
        says.setTextSize(TypedValue.COMPLEX_UNIT_SP, SAYS * size)
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, HINT * size)
        night.setTextSize(TypedValue.COMPLEX_UNIT_SP, BUTTON * size)
        more.setTextSize(TypedValue.COMPLEX_UNIT_SP, BUTTON * size)
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        night.measure(any, any)
        more.measure(any, any)

        // The buttons are side by side when there is room, or else one under the other and equally wide.
        val gap = dp(10)
        val row = night.measuredWidth + more.measuredWidth + gap <= width
        val across = if (row) LayoutParams.WRAP_CONTENT else LayoutParams.MATCH_PARENT
        buttons.orientation = if (row) HORIZONTAL else VERTICAL
        night.layoutParams = LayoutParams(across, LayoutParams.WRAP_CONTENT)
        more.layoutParams = LayoutParams(across, LayoutParams.WRAP_CONTENT).apply {
            if (row) marginStart = gap else topMargin = dp(8)
        }
        buttons.layoutParams = LayoutParams(across, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(if (lyingDown) 8 else 14)
        }
        hint.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(if (lyingDown) 6 else 12)
        }
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), any)
    }

    private fun words(text: String, size: Float) = TextView(context).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        gravity = Gravity.CENTER
        // No single word alone on the last line.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) breakStrategy = LineBreaker.BREAK_STRATEGY_BALANCED
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
    }

    private fun button(text: Int, onClick: () -> Unit) = words(context.getString(text), BUTTON).apply {
        setTextColor(context.getColor(R.color.ink))
        maxLines = 2
        minHeight = dp(52)
        minWidth = dp(120)
        setPadding(dp(18), dp(8), dp(18), dp(8))
        background = buttonGround()
        isFocusable = true
        // TalkBack says that it is a button.
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Button"
            }
        }
        setOnClickListener { onClick() }
    }

    /** White with a blue line, and a ripple when it is touched. */
    private fun buttonGround(): RippleDrawable {
        val round = 17 * density
        val shape = GradientDrawable().apply {
            cornerRadius = round
            setColor(BUTTON_GROUND)
            setStroke(dp(2.6), BUTTON_EDGE)
        }
        val mask = GradientDrawable().apply {
            cornerRadius = round
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(RIPPLE), shape, mask)
    }

    private fun dp(n: Number) = (n.toFloat() * density).toInt()

    private companion object {
        /** Letter sizes in sp. */
        const val SAYS = 21f
        const val BUTTON = 18f
        const val HINT = 19f

        const val BUTTON_GROUND = 0xFFFFFDF8.toInt()
        const val BUTTON_EDGE = 0xFF2B3C78.toInt()
        const val RIPPLE = 0x338090C0
    }
}
