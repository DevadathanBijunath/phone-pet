package dev.phonepet.ui

import kotlin.math.floor
import kotlin.math.sin

/**
 * The shaky hand behind every line. A line is told apart by its seed, a number from 0 to 199.
 * The same seed always shakes in the same way, so everything here is worked out once and then kept.
 */
internal object Wobble {
    /** The longest line, in points. */
    const val MOST_POINTS = 128
    private const val SEEDS = 200

    private val offsets = arrayOfNulls<FloatArray>(SEEDS)
    private val pressures = arrayOfNulls<FloatArray>(SEEDS)

    /** How far each point of a line is off, to one side or the other. */
    fun offsets(seed: Int): FloatArray = offsets[seed]
        ?: FloatArray(MOST_POINTS) { (noise(it * .23, seed) * 2.1).toFloat() }
            .also { offsets[seed] = it }

    /** How hard the pencil presses at each point. 1 is normal. */
    fun pressure(seed: Int): FloatArray = pressures[seed]
        ?: FloatArray(MOST_POINTS) { (.8 + .5 * noise(it * .3, seed)).toFloat() }
            .also { pressures[seed] = it }

    /** Random hills between -1 and 1: a random height at every whole number, and smooth in between. */
    private fun noise(x: Double, seed: Int): Double {
        val i = floor(x)
        val part = x - i
        val smooth = part * part * (3 - 2 * part)
        val from = random(i + seed * 57)
        val to = random(i + 1 + seed * 57)
        return (from + (to - from) * smooth) * 2 - 1
    }

    /** Looks random, from 0 to 1, but is always the same for the same [n]. */
    private fun random(n: Double): Double {
        val s = sin(n * 127.1 + 11.7) * 43758.5453
        return s - floor(s)
    }
}
