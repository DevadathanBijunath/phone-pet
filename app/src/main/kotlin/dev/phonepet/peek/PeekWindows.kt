package dev.phonepet.peek

import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager.LayoutParams
import dev.phonepet.R
import dev.phonepet.data.Choices

// Where and how the two views lie over other apps. Neither ever takes the focus, so Back, Home and the
// notifications work as always.

/** The timer pet's window, in dp. */
private const val WIDTH = 174
private const val HEIGHT = 104

/** Where it sits until the person moves it: above the row of buttons most apps have at the bottom. */
private const val LEFT = 8
private const val UP = 58

/** A small window for the timer pet, where the person last put it. */
internal fun timerPlace(choices: Choices, density: Float) = LayoutParams(
    (WIDTH * density).toInt(), (HEIGHT * density).toInt(),
    LayoutParams.TYPE_APPLICATION_OVERLAY,
    LayoutParams.FLAG_NOT_FOCUSABLE or
        LayoutParams.FLAG_NOT_TOUCH_MODAL or
        LayoutParams.FLAG_HARDWARE_ACCELERATED,
    PixelFormat.TRANSLUCENT,
).apply {
    gravity = Gravity.BOTTOM or Gravity.START
    x = ((choices.petX ?: LEFT) * density).toInt()
    y = ((choices.petY ?: UP) * density).toInt()
}

/** The whole screen for the blanket, also behind the clock and the camera. */
internal fun bedPlace(name: String) = LayoutParams(
    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT,
    LayoutParams.TYPE_APPLICATION_OVERLAY,
    LayoutParams.FLAG_NOT_FOCUSABLE or
        LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        LayoutParams.FLAG_HARDWARE_ACCELERATED,
    PixelFormat.TRANSLUCENT,
).apply {
    title = name
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
}
