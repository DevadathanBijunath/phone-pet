package dev.phonepet.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// Finding the words in what the microphone heard. Pure maths, so it is tested without a phone.

/** The average loudness of [count] samples. Silence is 0 and a normal voice is a few thousand. */
internal fun loudness(samples: ShortArray, from: Int, count: Int): Float {
    if (count <= 0) return 0f
    var sum = 0.0
    for (i in from until from + count) sum += samples[i].toDouble() * samples[i]
    return sqrt(sum / count).toFloat()
}

/** Quiet voices are made louder. */
internal fun tidy(words: ShortArray): ShortArray {
    val most = words.maxOf { abs(it.toInt()) }.coerceAtLeast(1)
    val more = (26_000f / most).coerceIn(1f, 8f)
    return ShortArray(words.size) { (words[it] * more).toInt().coerceIn(-32_767, 32_767).toShort() }
}

/** Finds where the words start and stop, one piece of a fiftieth of a second at a time. */
internal class Hearing {
    var first = -1
        private set
    var last = -1
        private set

    /** How many pieces there were, and how loud the room is when nobody speaks. */
    private var n = 0
    private var room = Float.MAX_VALUE
    private var loudInARow = 0

    val heard get() = first >= 0

    /** Quiet for a while after some words, or nobody said anything. */
    val done get() = if (heard) n - last > QUIET_AFTER else n > NOBODY

    fun add(loudness: Float) {
        // The first pieces can be empty while the microphone wakes up.
        if (loudness > 1f) room = min(room, loudness) * 1.002f
        val loud = loudness > max(LEAST, room * 3.2f)
        loudInARow = if (loud) loudInARow + 1 else 0
        if (loudInARow >= 3) {
            if (first < 0) first = n - 2
            last = n
        }
        n++
    }

    private companion object {
        /** Anything softer is never a voice. */
        const val LEAST = 260f

        /** Counted in pieces: about three quarters of a second, and five seconds. */
        const val QUIET_AFTER = 38
        const val NOBODY = 250
    }
}
