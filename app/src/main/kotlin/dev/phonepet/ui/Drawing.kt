package dev.phonepet.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit

/** Draws a pet on any Android canvas, outside the app's own screens. */
class PetStamp(outfit: Outfit, quick: Boolean = false) {
    private val scope = CanvasDrawScope()
    private val painter = PetPainter(outfit, if (quick) phoneTriangles() else null)

    /** @param x and [y] where the floor under the pet's middle is. @param turn in degrees */
    fun draw(canvas: Canvas, pet: Bunny, x: Float, y: Float, scale: Float, floor: Color, turn: Float = 0f) {
        val size = Size(canvas.width.toFloat(), canvas.height.toFloat())
        scope.draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(canvas), size) {
            withTransform({
                translate(x, y)
                rotate(turn, Offset.Zero)
                scale(scale, scale, Offset.Zero)
            }) { with(painter) { draw(pet, floor, scale) } }
        }
    }
}

/** A pet sitting still, after its body has settled. */
fun stillPet(outfit: Outfit, mood: Mood): Bunny = bodyOf(outfit, mood, calm = true).apply {
    repeat(90) { step(1 / 60.0) }
}

/** A square picture for the widget. The shadow is see-through, so it fits light and dark. */
fun petPicture(outfit: Outfit, mood: Mood, pixels: Int): Bitmap = createBitmap(pixels, pixels).also {
    PetStamp(outfit).draw(Canvas(it), stillPet(outfit, mood), pixels * .48f, pixels * .95f, pixels / 420f, SHADOW)
}

val SHADOW = Color(0x2E10182F)
