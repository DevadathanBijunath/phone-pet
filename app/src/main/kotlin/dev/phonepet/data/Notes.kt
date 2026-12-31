package dev.phonepet.data

import dev.phonepet.bunny.Sound
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Samples a second. */
internal const val RATE = 22_050

/** Every noise as a list of samples. All times are in seconds, and pitches in hertz. */
internal fun notes(sound: Sound): ShortArray = when (sound) {
    Sound.SQUEAK -> notes(.16) {
        tone(.0, .13, 820.0, 1450.0, .5)
    }
    Sound.GIGGLE -> notes(.75) {
        for (i in 0..5) tone(i * .115, .085, 1250.0 - i * 45, 1020.0 - i * 45, .42)
    }
    Sound.BOING -> notes(.3) {
        tone(.0, .28, 210.0, 560.0, .6, wobble = 24.0)
    }
    Sound.SNEEZE -> notes(.34) {
        hiss(.0, .2, .5, .55)
        tone(.02, .2, 1300.0, 500.0, .35)
    }
    Sound.MUNCH -> notes(1.5) {
        for (i in 0..4) {
            hiss(.08 + i * .3, .07, .45, .35)
            hiss(.17 + i * .3, .05, .3, .25)
        }
    }
    Sound.WHEE -> notes(.75) {
        tone(.0, .32, 650.0, 1650.0, .42)
        tone(.31, .4, 1650.0, 800.0, .42, wobble = 9.0)
    }
    Sound.BUMP -> notes(.18) {
        tone(.0, .16, 190.0, 70.0, .85)
    }
    Sound.HUFF -> notes(.42) {
        hiss(.0, .36, .3, .12)
        tone(.02, .3, 330.0, 210.0, .4)
    }
    Sound.PURR -> notes(1.1) {
        for (i in 0..23) tone(i * .044, .04, 118.0, 92.0, .5)
    }
}

private fun notes(seconds: Double, write: Notes.() -> Unit) = Notes(seconds).apply(write).samples()

/** An empty stretch of sound that tones and hisses are added to. */
private class Notes(seconds: Double) {
    private val sum = DoubleArray((seconds * RATE).toInt())
    private val random = Random(4)

    /** A soft note that slides from one pitch to another. The [wobble] is how often a second it shakes. */
    fun tone(start: Double, seconds: Double, from: Double, to: Double, loud: Double, wobble: Double = 0.0) {
        var turn = 0.0
        each(start, seconds) { q, t ->
            val shake = if (wobble > 0) sin(t * wobble * 2 * PI) * .06 else .0
            val pitch = from * (to / from).pow(q) * (1 + shake)
            turn += 2 * PI * pitch / RATE
            // One pure wave alone sounds like a machine, so there are two higher ones in it.
            (sin(turn) + .28 * sin(turn * 2) + .1 * sin(turn * 3)) * loud * swell(q, t, seconds)
        }
    }

    /** A breath or a crunch. The higher [bright], the sharper. */
    fun hiss(start: Double, seconds: Double, loud: Double, bright: Double) {
        var soft = 0.0
        each(start, seconds) { q, t ->
            soft += (random.nextDouble(-1.0, 1.0) - soft) * bright
            soft * loud * 1.6 * swell(q, t, seconds) * exp(-q * 2.2)
        }
    }

    /** No clicks at the start and the end. */
    private fun swell(q: Double, t: Double, seconds: Double): Double {
        val starting = t / .008
        val ending = (seconds - t) / (seconds * .35)
        return min(1.0, min(starting, ending)) * (1 - q * .25)
    }

    /** Adds a sample for every moment. q goes from 0 to 1, and t is the time in seconds. */
    private inline fun each(start: Double, seconds: Double, sample: (q: Double, t: Double) -> Double) {
        val first = (start * RATE).toInt()
        val n = (seconds * RATE).toInt()
        for (i in 0 until n) {
            if (first + i < sum.size) sum[first + i] += sample(i / n.toDouble(), i / RATE.toDouble())
        }
    }

    /** The largest sample there can be is 32,767, so this is not the full loudness. */
    fun samples() = ShortArray(sum.size) { (sum[it].coerceIn(-1.0, 1.0) * 22_000).toInt().toShort() }
}
