package dev.phonepet.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.phonepet.bunny.Bit
import dev.phonepet.bunny.BitKind
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Ear
import dev.phonepet.bunny.Mood
import dev.phonepet.bunny.Move
import dev.phonepet.bunny.TURN_AROUND
import dev.phonepet.pets.Coat
import dev.phonepet.pets.Ears
import dev.phonepet.pets.Outfit
import dev.phonepet.pets.Tail
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a pet: its body, ears, tail and paws, in the order in which they lie on top of each other.
 * [PetFace] draws the face and [PetClothes] what it wears. How a pencil line is made is in [Pencil].
 *
 * It only looks at the [Bunny] and never changes it. It runs up to 60 times a second, so it makes as few
 * new objects as it can.
 */
class PetPainter(outfit: Outfit = Outfit(), triangles: Triangles? = null) {
    private val kind = outfit.species
    private val colors = PetColors(outfit.coat)
    private val pencil = Pencil(triangles)
    private val face = PetFace(pencil, kind, colors)
    private val clothes = PetClothes(pencil, outfit, colors)

    private val corners = pencil.corners
    private val curve = pencil.curve
    private val body = Points(128)
    private val earLine = Points(128)
    private val earInside = Points(32)

    private val spot = DoubleArray(2)
    private val chainX = DoubleArray(Ear.JOINTS + 1)
    private val chainY = DoubleArray(Ear.JOINTS + 1)

    /**
     * Draws with the floor under the pet's middle at (0, 0). The caller places and scales the canvas.
     * @param floor the colour of the shadow
     * @param scale how many pixels one drawing unit is
     */
    fun DrawScope.draw(pet: Bunny, floor: Color, scale: Float) {
        pencil.begin(this, scale, if (pet.calm) 0.0 else pet.time)
        shadow(pet, floor)
        if (pet.x == 0.0 && pet.turn == 0.0) {
            drawPet(pet)
        } else {
            withTransform({
                translate(pet.x.toFloat(), 0f)
                rotate(degrees(pet.turn), offset(pet.shift.now, TURN_AROUND + pet.y))
            }) { drawPet(pet) }
        }
        for (bit in pet.bits) drawBit(pet, bit)
    }

    /** Smaller when the pet is in the air, and wider when it melts. */
    private fun shadow(pet: Bunny, floor: Color) {
        val near = (1 + pet.y / 260).coerceIn(.35, 1.0)
        val wide = 172 * near * (1 + pet.melt.now * .28)
        pencil.oval(pet.x + pet.shift.now + 4, 7.0, wide, 13 * near, floor)
    }

    private fun drawPet(pet: Bunny) {
        when (kind.tail) {
            Tail.PUFF -> puffTail(pet)
            Tail.LONG -> longTail(pet)
            Tail.NONE -> Unit
        }
        face.eyeBumps(pet)
        drawBody(pet)
        kind.ears?.let { shape -> for (ear in pet.ears) drawEar(pet, ear, shape) }
        stripes(pet)
        feet(pet)
        face.draw(pet)
        clothes.wear(pet)
        if (pet.mood == Mood.SICK) clothes.blanket(pet) else frontPaws(pet)
        if (pet.mood == Mood.VERY_SICK) clothes.iceBag(pet)
        pencil.end()
    }

    private fun puffTail(pet: Bunny) {
        pet.bend(148.0, -46.0, spot)
        corners.oval(spot[0] + 6, spot[1], 25.0, 22.0)
        pencil.shape(colors.fur, 5)
    }

    /** A tail that sways by itself and swings with the body. */
    private fun longTail(pet: Bunny) {
        val sway = if (pet.calm) 0.0 else sin(pet.time * 1.3) * 7
        val droop = pet.melt.now * 46
        val last = TAIL.size / 2 - 1
        corners.clear()
        // Up one side and down the other.
        for (pass in 0..1) for (step in 0..last) {
            val i = if (pass == 0) step else last - step
            // The tip moves most.
            val lift = i / 3.0
            val x = TAIL[i * 2] + (sway - pet.lean.speed * 6) * lift
            pet.bend(x, TAIL[i * 2 + 1] + droop * lift, spot)
            val half = (if (pass == 0) -1 else 1) * (15 - i)
            // It runs mostly sideways first and then up, so its two sides are first above and then beside it.
            val sideX = if (i < 1) .2 else 1.0
            val sideY = if (i < 1) 1.0 else if (i < 2) .8 else -.1
            corners.add(spot[0] + half * sideX, spot[1] + half * sideY)
        }
        pencil.shape(colors.fur, 5)
    }

    private fun drawBody(pet: Bunny) {
        corners.clear()
        for (i in kind.body.indices step 2) {
            pet.bend(kind.body[i], kind.body[i + 1], spot)
            corners.add(spot[0], spot[1])
        }
        body.smooth(corners, closed = true, 7)
        pencil.fill(body, colors.fur, 0.0)
        kind.patch?.let { patch ->
            corners.clear()
            for (i in patch.indices step 2) {
                pet.face(patch[i], patch[i + 1], ON_FUR, spot)
                corners.add(spot[0], spot[1])
            }
            curve.smooth(corners, closed = true, 5)
            pencil.fillInside(body, curve, colors.second, Pencil.SHIFT)
        }
        pencil.ink(body, 1, Pencil.WIDTH, closed = true)
    }

    private fun stripes(pet: Bunny) {
        for (i in kind.stripes.indices step 4) {
            pet.face(kind.stripes[i], kind.stripes[i + 1], ON_FUR, spot)
            val from = offset(spot[0], spot[1])
            pet.face(kind.stripes[i + 2], kind.stripes[i + 3], ON_FUR, spot)
            pencil.plain().drawLine(colors.second, from, offset(spot[0], spot[1]), 8f, StrokeCap.Round)
        }
    }

    private fun drawEar(pet: Bunny, ear: Ear, shape: Ears) {
        pet.earChain(ear, chainX, chainY)
        earOutline(ear, shape)
        curve.smooth(corners, closed = false, 6)
        earLine.copy(curve)
        // One more point inside the head, so that the colour covers the line of the body under the ear.
        pet.bend(ear.side * shape.x, -188.0, spot)
        curve.add(spot[0], spot[1])
        val isSecond = shape.bothSecond || (shape.rightIsSecond && ear.side > 0)
        if (isSecond) pencil.fill(curve, colors.second, Pencil.SHIFT * .6)
        else pencil.fill(curve, colors.fur, 0.0)
        curve.smooth(earInside, closed = true, 4)
        pencil.fill(curve, colors.pink, Pencil.SHIFT * .6)
        pencil.ink(earLine, 20 + ear.side, Pencil.WIDTH)
    }

    /** Fills [corners] with the edge of the ear and [earInside] with the edge of the pink part. */
    private fun earOutline(ear: Ear, shape: Ears) {
        val tip = Ear.JOINTS
        val wide = if (ear.side < 0) .97 else 1.03
        corners.clear()
        earInside.clear()
        // Up one side, over the tip, and down the other.
        for (pass in 0..1) {
            val way = if (pass == 0) 1 else -1
            for (step in 0 until tip) {
                val i = if (pass == 0) step else tip - 1 - step
                // Straight out from the ear at this joint.
                val a = max(0, i - 1)
                val c = min(tip, i + 1)
                val length = hypot(chainX[c] - chainX[a], chainY[c] - chainY[a]).takeIf { it > 0 } ?: 1.0
                val outX = -(chainY[c] - chainY[a]) / length
                val outY = (chainX[c] - chainX[a]) / length
                val half = shape.width[i] * wide
                corners.add(chainX[i] + way * outX * half, chainY[i] + way * outY * half)
                if (i > 0) {
                    val inner = way * half * (if (i == 1) .3 else .5) - ear.side * 4
                    earInside.add(chainX[i] + outX * inner, chainY[i] + outY * inner)
                }
            }
            if (pass == 0) {
                corners.add(chainX[tip], chainY[tip])
                earInside.add(
                    chainX[tip - 1] + (chainX[tip] - chainX[tip - 1]) * .35,
                    chainY[tip - 1] + (chainY[tip] - chainY[tip - 1]) * .35,
                )
            }
        }
    }

    private fun feet(pet: Bunny) {
        for (side in SIDES) {
            val kick = if (side > 0) pet.foot.now else 0.0
            pet.bend(side * 82 * (1 + pet.melt.now * .12), -7.0, spot)
            // In the air they hang down and outwards.
            val x = spot[0] + if (pet.inAir) side * 10 else 0
            val y = if (pet.inAir) spot[1] + 12 else min(spot[1], -7.0)
            val turn = side * (if (pet.inAir) .5 else .04) - kick * .5
            corners.oval(x, y - kick * 26, 38.0, 16.0, turn)
            pencil.shape(colors.fur, 30 + side, Pencil.WIDTH * .9)
        }
    }

    private fun frontPaws(pet: Bunny) {
        for (side in SIDES) {
            if (side < 0) pet.bend(pet.pawLeftX.now, pet.pawLeftY.now, spot)
            else pet.bend(pet.pawRightX.now, pet.pawRightY.now, spot)
            val x = spot[0]
            val y = spot[1]
            if (side > 0 && pet.move == Move.WAVE && y < -70) arm(pet, x, y)
            corners.oval(x, y, 19.0, 15.0, side * .15)
            pencil.shape(colors.fur, 40 + side, Pencil.WIDTH * .85)
        }
    }

    /** A short arm that grows out of the body for a wave. */
    private fun arm(pet: Bunny, x: Double, y: Double) {
        pet.bend(106.0, -58.0, spot)
        val fromX = spot[0]
        val fromY = spot[1]
        corners.set(fromX, fromY, fromX + (x - fromX) * .6 + 6, fromY + (y - fromY) * .45, x, y)
        curve.smooth(corners, closed = false, 9)
        val arm = pencil.path().apply { trace(curve, close = false) }
        with(pencil.plain()) {
            drawPath(arm, Pencil.INK, style = ARM_EDGE)
            drawPath(arm, colors.fur, style = ARM)
            drawCircle(colors.fur, 23f, offset(fromX - 6, fromY + 4))
        }
    }

    // The little things that fly off the pet.

    private fun DrawScope.drawBit(pet: Bunny, bit: Bit) {
        val left = 1 - bit.age / bit.life
        val alpha = min(1.0, left * 1.6).toFloat()
        val x = bit.x + pet.x
        when (bit.kind) {
            BitKind.DUST -> {
                val radius = bit.radius * (.6 + bit.age * 2.2)
                drawCircle(Color.White, radius.toFloat(), offset(x + pet.shift.now, bit.y), alpha)
            }
            BitKind.SNEEZE -> {
                val speed = hypot(bit.speedX, bit.speedY).takeIf { it > 0 } ?: 1.0
                val to = offset(x + bit.speedX / speed * 24 * left, bit.y + bit.speedY / speed * 24 * left)
                val width = Pencil.THIN.toFloat()
                drawLine(Pencil.INK, offset(x, bit.y), to, width, StrokeCap.Round, alpha = alpha)
            }
            BitKind.CRUMB -> drawCircle(CRUMB, bit.radius.toFloat(), offset(x, bit.y), alpha)
            BitKind.HEART -> {
                val sway = sin(bit.age * 5 + bit.radius) * 6
                drawHeart(x + sway, bit.y + pet.y, bit.radius * min(1.0, bit.age * 7), alpha)
            }
        }
    }

    private fun DrawScope.drawHeart(x: Double, y: Double, r: Double, alpha: Float) {
        val heart = pencil.path()
        // Two halves, each from the point at the bottom to the dent at the top.
        for (side in SIDES) {
            heart.moveTo(x.toFloat(), (y + r).toFloat())
            heart.cubicTo(
                (x + side * r * 1.7).toFloat(), (y - r * .1).toFloat(),
                (x + side * r * .9).toFloat(), (y - r * 1.3).toFloat(),
                x.toFloat(), (y - r * .45).toFloat(),
            )
        }
        heart.close()
        drawPath(heart, CLOTH, alpha)
    }

    private companion object {
        /** Marks on the fur slide less than the face when the pet looks around. See [Bunny.face]. */
        const val ON_FUR = .55

        val CRUMB = Color(0xFFF2B26B)
        val ARM = Stroke(30f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        /** The same arm a little wider, so that its edge shows around it. */
        val ARM_EDGE = Stroke(
            (30 + Pencil.WIDTH * 1.9).toFloat(), cap = StrokeCap.Round, join = StrokeJoin.Round,
        )

        /** The middle of the long tail, from the body to the tip. */
        val TAIL = doubleArrayOf(126.0, -24.0, 178.0, -34.0, 200.0, -78.0, 182.0, -122.0)
    }
}

/** The three colours of a coat. */
internal class PetColors(coat: Coat) {
    val fur = solid(coat.fur)
    val second = solid(coat.second)
    val pink = solid(coat.pink)
}

/** The red of the scarf, the bow, the blanket and the hearts. */
internal val CLOTH = Color(0xFFF0614F)
internal val ICE = Color(0xFF86C5DD)

/** Left and right. */
internal val SIDES = intArrayOf(-1, 1)
