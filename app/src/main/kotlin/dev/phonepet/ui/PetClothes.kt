package dev.phonepet.ui

import androidx.compose.ui.graphics.Color
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import dev.phonepet.pets.Wear
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Draws the presents a pet can wear, and the blanket and ice bag it gets when it is sick. */
internal class PetClothes(
    private val pencil: Pencil,
    private val outfit: Outfit,
    private val colors: PetColors,
) {
    private val kind = outfit.species
    private val corners = pencil.corners
    private val curve = pencil.curve
    private val spot = DoubleArray(2)

    fun wear(pet: Bunny) {
        val wear = outfit.wear ?: return
        // The ice bag needs the head and the blanket covers the neck.
        if (wear.onHead && pet.mood == Mood.VERY_SICK) return
        if (wear == Wear.SCARF && pet.mood == Mood.SICK) return
        if (wear == Wear.FLOWER) pet.bend(-52.0, kind.top + 26, spot)
        else if (wear.onHead) pet.bend(0.0, kind.top + 4, spot)
        val x = spot[0]
        val y = spot[1]
        when (wear) {
            Wear.SCARF -> scarf(pet)
            Wear.FLOWER -> flower(x, y)
            Wear.GLASSES -> glasses(pet)
            Wear.BOW -> bow(x, y)
            Wear.BEANIE -> beanie(x, y, pet.lean.speed * 5)
            Wear.CROWN -> crown(x, y)
        }
    }

    private fun scarf(pet: Bunny) {
        bend(pet, SCARF_END)
        pencil.shape(CLOTH, 90)
        bend(pet, SCARF)
        pencil.shape(CLOTH, 92)
    }

    private fun flower(x: Double, y: Double) {
        // A white flower cannot be seen on a white pet.
        val petals = if (outfit.coat.fur == 0xFFFFFF) colors.pink else Color.White
        for (i in 0 until 5) {
            val angle = i * 2 * PI / 5 - PI / 2
            corners.oval(x + cos(angle) * 15, y + sin(angle) * 15, 12.0, 9.5, angle)
            pencil.shape(petals, 94 + i, Pencil.WIDTH * .7)
        }
        corners.oval(x, y, 8.0, 8.0)
        pencil.shape(GOLD, 99, Pencil.WIDTH * .7)
    }

    private fun glasses(pet: Bunny) {
        val depth = PetFace.eyeDepth(kind)
        for (side in SIDES) {
            pet.face(side * kind.eyeX, kind.eyeY, depth, spot)
            corners.oval(spot[0], spot[1], 30.0, 28.0)
            curve.smooth(corners, closed = true, 5)
            pencil.ink(curve, 101 + side, Pencil.WIDTH * 1.1, closed = true)
        }
        // The bridge over the nose.
        pet.face(-kind.eyeX + 30, kind.eyeY - 3, depth, spot)
        val leftX = spot[0]
        val leftY = spot[1]
        pet.face(kind.eyeX - 30, kind.eyeY - 3, depth, spot)
        val rightX = spot[0]
        val rightY = spot[1]
        pencil.line(
            6, 103, Pencil.WIDTH,
            leftX, leftY, (leftX + rightX) / 2, (leftY + rightY) / 2 - 7, rightX, rightY,
        )
    }

    private fun bow(x: Double, y: Double) {
        for (side in SIDES) {
            corners.set(
                x + side * 4, y - 8, x + side * 24, y - 27, x + side * 40, y - 24,
                x + side * 41, y + 2, x + side * 25, y + 5,
            )
            pencil.shape(CLOTH, 105 + side)
        }
        corners.oval(x, y - 9, 10.0, 11.0)
        pencil.shape(CLOTH, 108)
    }

    /** @param swing how far the bobble is behind the head */
    private fun beanie(x: Double, y: Double, swing: Double) {
        corners.set(x - 48, y - 2, x - 42, y - 38, x, y - 58, x + 42, y - 38, x + 48, y - 2, x, y + 4)
        pencil.shape(ICE, 110)
        corners.set(x - 50, y - 14, x, y - 9, x + 50, y - 14, x + 52, y + 4, x, y + 11, x - 52, y + 4)
        pencil.shape(Color.White, 111)
        corners.oval(x + swing, y - 62, 13.0, 12.0)
        pencil.shape(Color.White, 112)
    }

    private fun crown(x: Double, y: Double) {
        corners.set(
            x - 36, y + 2, x - 42, y - 36, x - 20, y - 18, x, y - 44,
            x + 20, y - 18, x + 42, y - 36, x + 36, y + 2, x, y + 8,
        )
        curve.straight(corners)
        pencil.fill(curve, GOLD, Pencil.SHIFT * .7)
        pencil.ink(curve, 114, Pencil.WIDTH, closed = true)
    }

    /** Wrapped round like a burrito. It slides up when the pet falls ill. */
    fun blanket(pet: Bunny) {
        val late = (1 - pet.prop.now) * 90
        bend(pet, BLANKET, late)
        pencil.shape(CLOTH, 50)
        bend(pet, FOLD, late)
        curve.smooth(corners, closed = false, 7)
        pencil.ink(curve, 52, Pencil.WIDTH * .8)
        bend(pet, DOTS, late)
        val canvas = pencil.plain()
        for (i in 0 until corners.n) canvas.drawCircle(Color.White, 5f, corners.at(i))
    }

    /** It falls on the head from above, and then sways a little. */
    fun iceBag(pet: Bunny) {
        pet.bend(-6.0, kind.top - 2, spot)
        val x = spot[0]
        val y = spot[1] - (1 - pet.prop.now) * 160
        val sway = sin(pet.time * 1.5) * 1.5 + pet.lean.speed * 5
        corners.set(
            x - 52, y + 6, x - 40, y - 20, x - 14 + sway, y - 34, x + 16 + sway, y - 33,
            x + 44, y - 18, x + 54, y + 8, x + 10, y + 17,
        )
        pencil.shape(ICE, 60)
        corners.oval(x + sway * 1.6, y - 40, 15.0, 9.0)
        pencil.shape(Color.White, 61, Pencil.WIDTH * .8)
    }

    /**
     * Fills [corners] with a shape, bent like the body it lies on.
     * @param late how far the upper part still has to come up. The lower part is on the floor already.
     */
    private fun bend(pet: Bunny, shape: DoubleArray, late: Double = 0.0) {
        corners.clear()
        for (i in shape.indices step 2) {
            pet.bend(shape[i], shape[i + 1], spot)
            corners.add(spot[0], if (shape[i + 1] < -30) spot[1] + late else spot[1])
        }
    }

    // Shapes are lists of corners, x and y in turn, like the pets themselves. See docs/make-a-pet.md.
    private companion object {
        val GOLD = Color(0xFFF7C948)

        val SCARF = doubleArrayOf(
            -148.0, -88.0, -64.0, -62.0, 36.0, -60.0, 142.0, -88.0,
            153.0, -62.0, 112.0, -44.0, 40.0, -32.0, -62.0, -34.0, -156.0, -62.0,
        )
        /** The end that hangs down. */
        val SCARF_END = doubleArrayOf(
            72.0, -52.0, 108.0, -56.0, 118.0, -18.0, 108.0, 2.0, 82.0, 0.0, 74.0, -20.0,
        )
        val BLANKET = doubleArrayOf(
            -146.0, -112.0, -96.0, -84.0, -30.0, -64.0, 34.0, -62.0, 98.0, -80.0, 144.0, -112.0,
            172.0, -62.0, 168.0, -8.0, 60.0, 6.0, -60.0, 6.0, -168.0, -8.0, -172.0, -60.0,
        )
        val FOLD = doubleArrayOf(-140.0, -96.0, -60.0, -58.0, 28.0, -30.0, 74.0, 3.0)
        /** Single points, not a shape. */
        val DOTS = doubleArrayOf(
            -112.0, -44.0, -58.0, -20.0, 70.0, -36.0, 118.0, -54.0, 122.0, -18.0, -10.0, -10.0,
        )
    }
}
