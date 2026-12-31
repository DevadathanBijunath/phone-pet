package dev.phonepet.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The few ways a mark is made: thin blue sketchy lines, with the colour slightly outside them.
 * [PetPainter], [PetFace] and [PetClothes] draw everything with these.
 *
 * To draw a shape, put its corners in [corners] and call [shape]. Every line has a seed of its own, so
 * that no two lines wobble in the same way.
 *
 * This runs up to 60 times a second, so it keeps and reuses all its lists and paths, and each pencil line
 * is one ribbon instead of dozens of short strokes.
 *
 * @param triangles the fast way to draw, or null to draw everything with paths
 */
internal class Pencil(triangles: Triangles?) {
    private val mesh = triangles?.let(::Mesh)
    private lateinit var scope: DrawScope

    /** Corner points going in, and the smooth line that comes out. */
    val corners = Points(32)
    val curve = Points(Wobble.MOST_POINTS)
    private val shared = Points(256)

    private val paths = Array(PATHS) { Path() }
    private var nextPath = 0
    private var wobbleFrame = 0

    /**
     * Call this before every picture.
     * @param scale how many pixels one drawing unit is
     * @param time in seconds. The wobble follows it, so the same time gives the same picture.
     */
    fun begin(scope: DrawScope, scale: Float, time: Double) {
        this.scope = scope
        nextPath = 0
        mesh?.pixel = 1 / scale
        mesh?.begin(scope)
        wobbleFrame = floor(time * WOBBLES_PER_SECOND).toInt() % WOBBLE_FRAMES
    }

    /** Draws everything that is still waiting. Call this after every picture. */
    fun end() {
        mesh?.flush()
    }

    /** For marks without the pencil. First draws what is still waiting, so that the order stays right. */
    fun plain(): DrawScope {
        mesh?.flush()
        return scope
    }

    /** Smooths [corners], colours the shape in a little off the line, and draws the line. */
    fun shape(color: Color, seed: Int, width: Double = WIDTH) {
        curve.smooth(corners, closed = true, 5)
        fill(curve, color, SHIFT)
        ink(curve, seed, width, closed = true)
    }

    fun fill(points: Points, color: Color, shift: Double) {
        val dx = shift.toFloat()
        val dy = (shift * .6).toFloat()
        if (mesh != null) mesh.fill(points.x, points.y, points.n, dx, dy, color.toArgb())
        else scope.drawPath(path().apply { trace(points, dx, dy) }, color)
    }

    /** Fills the part of [shape] that is inside [area]. */
    fun fillInside(area: Points, shape: Points, color: Color, shift: Double) {
        shape.move(shift.toFloat(), (shift * .6).toFloat())
        if (mesh != null && shared.overlap(shape, area)) {
            fill(shared, color, 0.0)
        } else {
            plain().clipPath(path().apply { trace(area) }) {
                drawPath(path().apply { trace(shape) }, color)
            }
        }
    }

    /** A smooth line through the points [xy]. [detail] is how many steps there are from one to the next. */
    fun line(detail: Int, seed: Int, width: Double, vararg xy: Double) {
        corners.set(*xy)
        curve.smooth(corners, closed = false, detail)
        ink(curve, seed, width)
    }

    fun oval(x: Double, y: Double, rx: Double, ry: Double, color: Color, alpha: Float = 1f) {
        val size = Size((rx * 2).toFloat(), (ry * 2).toFloat())
        plain().drawOval(color, offset(x - rx, y - ry), size, alpha)
    }

    /** An empty path. Use it at once: after [PATHS] more it is used again. */
    fun path(): Path = paths[nextPath++ % PATHS].apply { rewind() }

    // The pencil line. It is worked out as a ribbon: its middle, half its width, and which way is sideways.

    private val x = FloatArray(Wobble.MOST_POINTS)
    private val y = FloatArray(Wobble.MOST_POINTS)
    private val half = FloatArray(Wobble.MOST_POINTS)
    private val sideX = FloatArray(Wobble.MOST_POINTS)
    private val sideY = FloatArray(Wobble.MOST_POINTS)

    /** Draws a line twice. The two press harder and softer in other places, and never quite agree. */
    fun ink(line: Points, seed: Int, width: Double, closed: Boolean = false) {
        val path = if (mesh == null) path() else null
        // A closed line goes on over its own beginning.
        val n = if (closed) line.n + 2 else line.n
        for (pass in 0 until PASSES) {
            shake(line, n, seed + pass * 13 + wobbleFrame * 9)
            press(n, width, Wobble.pressure(seed + pass), closed)
            findSides(n)
            if (path == null) addToMesh(n) else addTo(path, n)
        }
        if (path != null) scope.drawPath(path, INK)
    }

    private fun shake(line: Points, n: Int, seed: Int) {
        val wobbleX = Wobble.offsets(seed)
        val wobbleY = Wobble.offsets(seed + 40)
        for (i in 0 until n) {
            val from = if (i < line.n) i else i - line.n
            x[i] = line.x[from] + wobbleX[i]
            y[i] = line.y[from] + wobbleY[i]
        }
    }

    /** Works out [half]: at each point the average of the two pieces of line that meet there. */
    private fun press(n: Int, width: Double, pressure: FloatArray, closed: Boolean) {
        var before = 0f
        for (i in n - 1 downTo 0) {
            val here = if (i == 0) before else {
                // An open line starts and ends thin.
                val thin = if (closed) 1.0 else min(1.0, min(i, n - i) / (n * .22) + .35)
                max(THINNEST, width * thin * pressure[i]).toFloat()
            }
            half[i] = (if (i == n - 1) here else (here + before) / 2) / 2
            before = here
        }
    }

    private fun findSides(n: Int) {
        for (i in 0 until n) {
            val a = max(0, i - 1)
            val c = min(n - 1, i + 1)
            val dx = x[c] - x[a]
            val dy = y[c] - y[a]
            val length = hypot(dx, dy).takeIf { it > 0f } ?: 1f
            sideX[i] = -dy / length
            sideY[i] = dx / length
        }
    }

    // Both ways to draw the ribbon give it pointed ends, half a line width long.

    private fun addToMesh(n: Int) {
        val mesh = mesh ?: return
        val z = n - 1
        mesh.beginLine(n + 2)
        mesh.row(startX(), startY(), sideX[0], sideY[0], 0f, INK_ARGB, joined = false)
        for (i in 0 until n) mesh.row(x[i], y[i], sideX[i], sideY[i], half[i], INK_ARGB, joined = true)
        mesh.row(endX(z), endY(z), sideX[z], sideY[z], 0f, INK_ARGB, joined = true)
    }

    /** Along one side of the ribbon and back along the other. */
    private fun addTo(path: Path, n: Int) {
        path.moveTo(startX(), startY())
        for (i in 0 until n) path.lineTo(x[i] + sideX[i] * half[i], y[i] + sideY[i] * half[i])
        path.lineTo(endX(n - 1), endY(n - 1))
        for (i in n - 1 downTo 0) path.lineTo(x[i] - sideX[i] * half[i], y[i] - sideY[i] * half[i])
        path.close()
    }

    private fun startX() = x[0] - sideY[0] * half[0]
    private fun startY() = y[0] + sideX[0] * half[0]
    private fun endX(last: Int) = x[last] + sideY[last] * half[last]
    private fun endY(last: Int) = y[last] - sideX[last] * half[last]

    companion object {
        /** How wide lines are, in drawing units. */
        const val WIDTH = 3.6
        const val THIN = WIDTH * .82
        private const val THINNEST = .8
        /** How far the colour is off the line. */
        const val SHIFT = 7.0

        const val INK_ARGB = 0xFF2B3C78.toInt()
        val INK = Color(INK_ARGB)

        private const val PASSES = 2
        private const val PATHS = 64
        private const val WOBBLES_PER_SECOND = 7
        /** After this many different wobbles, the first comes again. */
        private const val WOBBLE_FRAMES = 4
    }
}

internal fun Path.trace(points: Points, dx: Float = 0f, dy: Float = 0f, close: Boolean = true) {
    moveTo(points.x[0] + dx, points.y[0] + dy)
    for (i in 1 until points.n) lineTo(points.x[i] + dx, points.y[i] + dy)
    if (close) close()
}

/** A colour from 0xRRGGBB, as pets write them. */
internal fun solid(rgb: Int) = Color(0xFF000000.toInt() or rgb)

internal fun offset(x: Double, y: Double) = Offset(x.toFloat(), y.toFloat())

internal fun degrees(radians: Double) = (radians * 180 / PI).toFloat()
