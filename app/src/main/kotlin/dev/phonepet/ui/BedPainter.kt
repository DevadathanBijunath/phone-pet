package dev.phonepet.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.ColorUtils
import dev.phonepet.bunny.Bedtime
import dev.phonepet.pets.Outfit
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Draws the evening, the pet and its blanket over the whole screen.
 * It keeps and reuses every list, path and brush, so a picture makes next to no garbage.
 */
class BedPainter(outfit: Outfit) {
    private val scope = CanvasDrawScope()
    private val stamp = PetStamp(outfit, quick = true)
    private val triangles = phoneTriangles()
    private val mesh = triangles?.let(::Mesh)
    private val path = Path()
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    private val paw = outfit.coat.fur or Color.BLACK

    // The edge of the blanket: a few points, and the smooth line through them.
    private val edgeX = FloatArray(Bedtime.EDGE)
    private val edgeY = FloatArray(Bedtime.EDGE)
    private val lineX = FloatArray(POINTS)
    private val lineY = FloatArray(POINTS)
    private var points = 0

    private val foldX = FloatArray(FOLD)
    private val foldY = FloatArray(FOLD)

    private var width = 0f
    private var height = 0f

    /** One drawing unit in pixels. The demo was drawn 340 wide. */
    var unit = 1f
        private set

    /** Where the middle of the blanket's edge is now. */
    var edgeMiddle = 0f
        private set

    /** The dots start this far under the edge, so that they are never behind the words. */
    var wordsEnd = 0f

    fun size(width: Int, height: Int, density: Float, rest: Double) {
        this.width = width.toFloat()
        this.height = height.toFloat()
        // The whole pet has to fit above the blanket, also when the phone lies on its side.
        unit = minOf(width / 340f, height * (1 - rest.toFloat()) / PET_ROOM, 1.7f * density)
    }

    /** Works out where the blanket is. Call it before [draw] and before placing the words. */
    fun shape(bed: Bedtime) {
        val top = height * (1 - bed.cover.toFloat())
        val last = Bedtime.EDGE - 1
        // It goes a little over both sides of the screen, and hangs down more there.
        val over = 14 * unit
        for (i in 0..last) {
            val side = (i - last / 2f) / (last / 2f) // From -1 to 1.
            edgeX[i] = -over + (width + 2 * over) * i / last
            edgeY[i] = top + bed.edge[i].toFloat() * unit + side * side * 14 * unit
        }
        edgeMiddle = edgeY[last / 2]
        // A smooth line through the middles between the points.
        points = 0
        point(edgeX[0], edgeY[0])
        for (i in 1..last) {
            val fromX = if (i == 1) edgeX[0] else (edgeX[i - 2] + edgeX[i - 1]) / 2
            val fromY = if (i == 1) edgeY[0] else (edgeY[i - 2] + edgeY[i - 1]) / 2
            val toX = (edgeX[i - 1] + edgeX[i]) / 2
            val toY = (edgeY[i - 1] + edgeY[i]) / 2
            for (j in 1..STEPS) {
                val t = j / STEPS.toFloat()
                point(curve(fromX, edgeX[i - 1], toX, t), curve(fromY, edgeY[i - 1], toY, t))
            }
        }
        point(edgeX[last], edgeY[last])
    }

    /** On the way from [from] to [to], pulled towards [by]. [t] goes from 0 to 1. */
    private fun curve(from: Float, by: Float, to: Float, t: Float): Float {
        val a = (1 - t) * (1 - t)
        val b = 2 * t * (1 - t)
        return a * from + b * by + t * t * to
    }

    private fun point(x: Float, y: Float) {
        lineX[points] = x
        lineY[points++] = y
    }

    /** How high the blanket's edge is at [x]. */
    private fun edgeAt(x: Float): Float {
        val last = Bedtime.EDGE - 1
        val at = ((x - edgeX[0]) / (edgeX[last] - edgeX[0]) * last).coerceIn(0f, last - .001f)
        val i = at.toInt()
        return edgeY[i] + (edgeY[i + 1] - edgeY[i]) * (at - i)
    }

    /** Where the pet's feet are. It comes up a little for the night. */
    fun petY(bed: Bedtime) = edgeMiddle + (62 - 30 * night(bed)) * unit
    fun petScale() = PET * unit

    /** 0 while it is only dusk, 1 when it is night. */
    private fun night(bed: Bedtime) =
        ((bed.dark - Bedtime.DUSK) / (1 - Bedtime.DUSK)).coerceIn(0.0, 1.0).toFloat()

    fun draw(canvas: Canvas, bed: Bedtime) {
        val night = night(bed)
        val alpha = (bed.dark.toFloat() * 255).toInt().coerceIn(0, 255)
        canvas.drawColor(ColorUtils.setAlphaComponent(SKY, alpha))
        if (night > .15f) sky(canvas, bed, (night - .15f) / .85f)
        // The blanket is still below the screen, and so is the pet.
        if (edgeMiddle > height + 40 * unit) return
        stamp.draw(canvas, bed.pet, width / 2, petY(bed), petScale(), ComposeColor.Transparent)
        scope.draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(canvas), Size(width, height)) {
            blanket(canvas, night)
        }
        for (side in SIDES) paw(canvas, bed, side)
    }

    private fun sky(canvas: Canvas, bed: Bedtime, bright: Float) {
        brush.style = Paint.Style.FILL
        brush.color = STAR
        val free = edgeMiddle.coerceAtLeast(1f)
        for (i in 0 until STARS) {
            val glow = if (bed.pet.calm) 1f else .7f + .3f * sin(bed.pet.time * 2 + i).toFloat()
            brush.alpha = (bright * glow * 255).toInt()
            // These numbers spread the stars evenly without a pattern that shows.
            val starX = (i * .2146f + .03f) % 1f * width
            val starY = (i * .3819f + .06f) % 1f * free
            canvas.drawCircle(starX, starY, (1.1f + i % 3 * .6f) * unit, brush)
        }
        val x = width * .78f
        val y = minOf(free * .3f, 120 * unit)
        val r = 27 * unit
        brush.color = MOON
        brush.alpha = (bright * 255).toInt()
        canvas.drawCircle(x, y, r, brush)
        // The night in front of the rest of the moon.
        brush.color = SKY
        brush.alpha = (bright * 255).toInt()
        canvas.drawCircle(x - r * .44f, y - r * .25f, r * .88f, brush)
    }

    private fun DrawScope.blanket(canvas: Canvas, night: Float) {
        mesh?.pixel = 1f
        mesh?.begin(this)
        band(canvas, height + 20 * unit, ColorUtils.blendARGB(CLOTH, CLOTH_AT_NIGHT, night))
        mesh?.flush()
        dots(canvas)
        folds(canvas)
        // The white hem, with a line on both sides.
        band(canvas, 0f, HEM, thick = HEM_WIDTH * unit)
        line(canvas, lineX, lineY, points, 0f, INK)
        line(canvas, lineX, lineY, points, HEM_WIDTH * unit, INK)
        mesh?.flush()
    }

    /** Rows of dots that follow the edge. Every second row is half a step to the side. */
    private fun dots(canvas: Canvas) {
        brush.style = Paint.Style.FILL
        brush.color = DOT
        val gap = 42 * unit
        val columns = (width / gap).toInt() + 2
        var down = wordsEnd.coerceAtLeast(70 * unit)
        var odd = false
        while (edgeMiddle + down < height + gap) {
            for (i in 0 until columns) {
                val x = i * gap + if (odd) gap / 2 else 0f
                canvas.drawCircle(x, edgeAt(x) + down, 4.4f * unit, brush)
            }
            down += 38 * unit
            odd = !odd
        }
    }

    private fun folds(canvas: Canvas) {
        for (f in FOLDS) {
            val x = edgeX[f]
            val y = edgeY[f]
            val inX = x + (width / 2 - x) * .12f
            val outX = x - (width / 2 - x) * .05f
            val low = maxOf(height + 20 * unit, y + 170 * unit)
            for (i in 0 until FOLD) {
                val t = i / (FOLD - 1f)
                foldX[i] = curve(x, inX, outX, t)
                foldY[i] = curve(y + 34 * unit, y + 150 * unit, low, t)
            }
            line(canvas, foldX, foldY, FOLD, 0f, FOLD_INK)
        }
    }

    /** The cloth under the edge, down to [bottom], or [thick] wide when that is given. */
    private fun band(canvas: Canvas, bottom: Float, color: Int, thick: Float = 0f) {
        if (mesh != null) {
            mesh.beginLine(points)
            for (i in 0 until points) {
                val top = lineY[i]
                val half = (if (thick > 0) thick else maxOf(0f, bottom - top)) / 2
                mesh.row(lineX[i], top + half, 0f, 1f, half, color, joined = i > 0)
            }
            return
        }
        path.rewind()
        path.moveTo(lineX[0], lineY[0])
        for (i in 1 until points) path.lineTo(lineX[i], lineY[i])
        for (i in points - 1 downTo 0) {
            path.lineTo(lineX[i], if (thick > 0) lineY[i] + thick else bottom)
        }
        path.close()
        brush.style = Paint.Style.FILL
        brush.color = color
        canvas.drawPath(path, brush)
    }

    /** A line through the first [n] points, moved [down]. */
    private fun line(canvas: Canvas, xs: FloatArray, ys: FloatArray, n: Int, down: Float, color: Int) {
        val wide = LINE * unit
        if (mesh != null) {
            mesh.beginLine(n)
            for (i in 0 until n) {
                val a = maxOf(0, i - 1)
                val c = minOf(n - 1, i + 1)
                val dx = xs[c] - xs[a]
                val dy = ys[c] - ys[a]
                val length = hypot(dx, dy).takeIf { it > 0f } ?: 1f
                mesh.row(xs[i], ys[i] + down, -dy / length, dx / length, wide / 2, color, joined = i > 0)
            }
            return
        }
        path.rewind()
        path.moveTo(xs[0], ys[0] + down)
        for (i in 1 until n) path.lineTo(xs[i], ys[i] + down)
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = wide
        brush.color = color
        canvas.drawPath(path, brush)
    }

    /** The paw that holds the edge of the blanket. */
    private fun paw(canvas: Canvas, bed: Bedtime, side: Int) {
        val x = width / 2 + (side * 74 + bed.pet.lean.now.toFloat() * 8) * unit
        val y = edgeMiddle + (edgeAt(x) - edgeMiddle) * .6f + 6 * unit
        val rx = 21 * unit
        val ry = 16 * unit
        brush.style = Paint.Style.FILL
        brush.color = paw
        canvas.drawOval(x - rx, y - ry, x + rx, y + ry, brush)
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = LINE * unit
        brush.color = INK
        canvas.drawOval(x - rx, y - ry, x + rx, y + ry, brush)
    }

    companion object {
        /** From the edge of the blanket down to the words. */
        const val HEM_ROOM = 44

        /** How big the pet is, compared with the rest. */
        private const val PET = .83f

        /** How many units the pet needs above the blanket, with its ears. */
        private const val PET_ROOM = 215

        /** How wide the pencil line and the white hem are, in units. */
        private const val LINE = 3
        private const val HEM_WIDTH = 32

        /** From one point of the edge to the next, the smooth line has this many steps. */
        private const val STEPS = 4
        private const val POINTS = Bedtime.EDGE * STEPS + 2
        private const val STARS = 30

        /** Which points of the edge have a fold under them, and how many points a fold has. */
        private val FOLDS = intArrayOf(2, 5, 9, 12)
        private const val FOLD = 14

        private const val SKY = 0xFF1B244E.toInt()
        private const val INK = 0xFF2B3C78.toInt()
        private const val FOLD_INK = 0x382B3C78
        private const val CLOTH = 0xFFF0614F.toInt()
        private const val CLOTH_AT_NIGHT = 0xFFB9483F.toInt()
        private const val HEM = 0xFFFFFDF8.toInt()
        private const val DOT = 0xBFFFFFFF.toInt()
        private const val STAR = 0xFFFFF3CF.toInt()
        private const val MOON = 0xFFF7D774.toInt()
    }
}
