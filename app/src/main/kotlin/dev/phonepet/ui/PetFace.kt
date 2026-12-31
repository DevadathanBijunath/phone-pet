package dev.phonepet.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Mood
import dev.phonepet.bunny.Mouth
import dev.phonepet.pets.Species
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Draws the eyes, cheeks, nose, mouth and whiskers, and the bubble of a sleeping pet. */
internal class PetFace(
    private val pencil: Pencil,
    private val kind: Species,
    private val colors: PetColors,
) {
    private val corners = pencil.corners
    private val curve = pencil.curve
    private val spot = DoubleArray(2)
    private val eyeDepth = eyeDepth(kind)

    /** The bumps a frog's eyes sit on. They are behind the body. */
    fun eyeBumps(pet: Bunny) {
        if (kind.eyeBumps <= 0) return
        for (side in SIDES) {
            pet.face(side * kind.eyeX, kind.eyeY + 3, eyeDepth, spot)
            corners.oval(spot[0], spot[1], kind.eyeBumps, kind.eyeBumps)
            pencil.shape(colors.fur, 9 + side)
        }
    }

    fun draw(pet: Bunny) {
        for (side in SIDES) {
            eye(pet, side)
            cheek(pet, side)
        }
        val twitch = pet.noseTwitch()
        pet.face(0.0, kind.cheekY - 13 - twitch * .5, FRONT, spot)
        val x = spot[0]
        val y = spot[1]
        mouth(pet, x, y)
        if (kind.nose) nose(x, y, twitch)
        if (kind.whiskers) whiskers(pet, twitch)
        if (pet.bubble > .05) sleepBubble(x + 14, y, 27 * pet.bubble)
    }

    private fun eye(pet: Bunny, side: Int) {
        pet.face(side * kind.eyeX, kind.eyeY, eyeDepth, spot)
        val x = spot[0]
        val y = spot[1]
        val lid = max(pet.lid.now, pet.blink).coerceIn(0.0, 1.0)
        when {
            pet.dizzy > 0 -> dizzyEye(x, y, pet.time * 9 * side, 76 + side)
            pet.joy.now > .5 -> pencil.line(
                6, 78 + side, Pencil.THIN,
                x - 16, y + 6, x - 8, y - 5, x, y - 8, x + 8, y - 5, x + 16, y + 6,
            )
            pet.squint.now.coerceIn(0.0, 1.0) > .5 -> {
                val out = 15.0 * side
                pencil.line(5, 70 + side, Pencil.THIN, x + out, y - 11, x - out * .6, y, x + out, y + 9)
            }
            lid > .85 -> pencil.line(5, 72 + side, Pencil.THIN, x - 15, y + 1, x, y + 9, x + 15, y + 1)
            else -> openEye(pet, side, x, y, lid)
        }
    }

    /** A spiral that turns. */
    private fun dizzyEye(x: Double, y: Double, turn: Double, seed: Int) {
        corners.clear()
        for (i in 0..11) {
            val angle = i * .95 + turn
            corners.add(x + cos(angle) * (1.5 + i * 1.35), y + sin(angle) * (1.5 + i * 1.35))
        }
        curve.smooth(corners, closed = false, 4)
        pencil.ink(curve, seed, Pencil.THIN * .8)
    }

    /** The eye is always whole. The lid cuts off its upper part. */
    private fun openEye(pet: Bunny, side: Int, x: Double, y: Double, lid: Double) {
        val top = y - EYE_HIGH + lid * EYE_HIGH * 1.7
        val shineY = y - 6 + lid * 8
        with(pencil.plain()) {
            clipRect((x - 40).toFloat(), top.toFloat(), (x + 40).toFloat(), (top + 60).toFloat()) {
                rotate(degrees(side * .06), offset(x, y)) {
                    pencil.oval(x, y, EYE_WIDE, EYE_HIGH, Pencil.INK)
                }
                rotate(degrees(-.4), offset(x - 4, shineY)) {
                    pencil.oval(x - 4, shineY, 3.6, 4.4, Color.White)
                }
            }
        }
        if (lid <= .2) return
        // A lid that slopes outwards looks sad.
        val slope = side * when (pet.mood) {
            Mood.SICK -> 7.0
            Mood.VERY_SICK -> 5.0
            Mood.TIRED -> 2.5
            else -> 0.0
        }
        pencil.line(8, 74 + side, Pencil.THIN, x - 17, top - slope, x + 17, top + slope)
    }

    /** Two quick strokes. */
    private fun cheek(pet: Bunny, side: Int) {
        pet.face(side * 100.0, kind.cheekY, .8, spot)
        val canvas = pencil.plain()
        for (stroke in SIDES) {
            val x = spot[0] + stroke * 7
            canvas.drawLine(
                colors.pink, offset(x + 4, spot[1] - 6), offset(x - 3, spot[1] + 7),
                6f, StrokeCap.Round,
            )
        }
    }

    private fun mouth(pet: Bunny, x: Double, noseY: Double) {
        val y = noseY + 14
        val open = pet.mouthOpen.now.coerceIn(0.0, 1.2)
        val width = Pencil.THIN * .9
        when {
            open > .12 -> openMouth(x, y, open, teeth = pet.mouth != Mouth.YAWN && open > .4)
            pet.mouth == Mouth.CAT && !kind.nose -> pencil.line(
                8, 80, Pencil.THIN,
                x - 40, y - 12, x - 20, y + 1, x, y + 5, x + 20, y + 1, x + 40, y - 12,
            )
            pet.mouth == Mouth.CAT -> {
                pencil.line(6, 80, width, x, noseY + 5, x - 3, y + 1, x - 12, y + 3, x - 18, y - 3)
                pencil.line(6, 81, width, x, noseY + 5, x + 3, y + 1, x + 12, y + 3, x + 18, y - 4)
            }
            pet.mouth == Mouth.WOBBLE -> pencil.line(
                6, 82, width,
                x - 17, y + 5, x - 9, y, x - 1, y + 5, x + 8, y, x + 16, y + 4,
            )
            pet.mouth == Mouth.SMALL -> pencil.line(6, 83, width, x - 6, y, x, y + 3, x + 6, y)
            else -> pencil.line(6, 84, width, x - 11, y + 3, x, y + 1, x + 11, y + 4)
        }
    }

    private fun openMouth(x: Double, y: Double, open: Double, teeth: Boolean) {
        val wide = 13 + open * 5
        val high = open * 30
        corners.set(
            x - wide, y, x, y - 3, x + wide, y,
            x + wide * .72, y + high * .75, x, y + high, x - wide * .72, y + high * .75,
        )
        curve.smooth(corners, closed = true, 5)
        val hole = pencil.path().apply { trace(curve) }
        with(pencil.plain()) {
            drawPath(hole, Pencil.INK)
            clipPath(hole) {
                pencil.oval(x, y + high * .95, wide * .7, high * .42, colors.pink)
                if (teeth && kind.ears != null) drawRect(Color.White, offset(x - 5.5, y - 5), Size(11f, 12f))
            }
        }
    }

    private fun nose(x: Double, y: Double, twitch: Double) {
        corners.set(x - 9, y - 5 - twitch, x, y - 7, x + 9, y - 5 - twitch, x + 1, y + 5)
        curve.smooth(corners, closed = true, 4)
        pencil.fill(curve, colors.pink, 0.0)
        pencil.ink(curve, 85, Pencil.THIN * .6, closed = true)
    }

    private fun whiskers(pet: Bunny, twitch: Double) {
        for (side in SIDES) for (row in SIDES) {
            pet.face(side * 92.0, kind.cheekY + 1 + row * 9, .9, spot)
            val x = spot[0]
            val y = spot[1]
            pencil.line(
                4, 87 + side + row * 3, Pencil.THIN * .6,
                x + side * 26, y - 1 + twitch * side, x + side * 62, y + row * 6 - 3,
            )
        }
    }

    /** It hangs on the nose at [x] and [y], and grows to the right. */
    private fun sleepBubble(x: Double, y: Double, r: Double) {
        pencil.oval(x + r * .8, y + r * .3, r, r * .94, ICE, .75f)
        corners.oval(x + r * .8, y + r * .3, r, r * .94)
        curve.smooth(corners, closed = true, 4)
        pencil.ink(curve, 86, Pencil.THIN * .6, closed = true)
    }

    companion object {
        private const val EYE_WIDE = 12.5
        private const val EYE_HIGH = 16.5

        /** The nose and mouth slide further than the eyes when the pet looks around. See [Bunny.face]. */
        private const val FRONT = 1.35

        /** Eyes on bumps are at the top of the head, so they slide less. */
        fun eyeDepth(kind: Species) = if (kind.eyeBumps > 0) .5 else 1.0
    }
}
