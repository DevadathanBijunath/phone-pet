package dev.phonepet.ui

import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.hypot
import kotlin.math.max

/**
 * Collects lines and filled shapes as triangles, and draws them all at once.
 * Every edge fades out over one pixel, because triangles have hard edges by themselves.
 */
internal class Mesh(private val triangles: Triangles) {
    private val points = FloatArray(MOST * 2)
    private val colors = IntArray(MOST)
    private val order = ShortArray(MOST * 3)
    private var used = 0
    private var corners = 0
    private var scope: DrawScope? = null

    /** The size of one pixel in drawing units. */
    var pixel = 1f

    fun begin(scope: DrawScope) {
        this.scope = scope
    }

    /** Draws what was collected. Needed before anything else is drawn on top. */
    fun flush() {
        if (corners > 0) scope?.let { triangles.draw(it, points, used * 2, colors, order, corners) }
        used = 0
        corners = 0
    }

    /** Makes sure that [more] points still fit. */
    private fun room(more: Int) {
        if (used + more > MOST || corners + more * 6 > order.size) flush()
    }

    private fun point(x: Float, y: Float, color: Int): Int {
        points[used * 2] = x
        points[used * 2 + 1] = y
        colors[used] = color
        return used++
    }

    private fun triangle(a: Int, b: Int, c: Int) {
        order[corners++] = a.toShort()
        order[corners++] = b.toShort()
        order[corners++] = c.toShort()
    }

    fun beginLine(rows: Int) = room(rows * 4)

    /**
     * One cut across a line, with four points on it: clear, solid, solid, clear.
     * (cx, cy) is its middle, (sx, sy) points sideways, and [half] is half the line's width.
     * [joined] connects it to the cut before.
     */
    fun row(cx: Float, cy: Float, sx: Float, sy: Float, half: Float, color: Int, joined: Boolean) {
        val inner = max(0f, half - pixel / 2)
        val outer = half + pixel / 2
        val clear = color and 0xFFFFFF
        val at = point(cx - sx * outer, cy - sy * outer, clear)
        point(cx - sx * inner, cy - sy * inner, color)
        point(cx + sx * inner, cy + sy * inner, color)
        point(cx + sx * outer, cy + sy * outer, clear)
        if (joined) for (k in at..at + 2) {
            triangle(k - 4, k - 3, k)
            triangle(k - 3, k, k + 1)
        }
    }

    private val next = IntArray(MOST_SIDES)
    private val before = IntArray(MOST_SIDES)
    private val hollow = BooleanArray(MOST_SIDES)

    /** Fills a shape of [n] points, moved by (dx, dy), by cutting off one corner after another. */
    fun fill(xs: FloatArray, ys: FloatArray, n: Int, dx: Float, dy: Float, color: Int) {
        if (n < 3) return
        room(n * 2)
        var area = 0f
        for (i in 0 until n) {
            val j = if (i + 1 == n) 0 else i + 1
            area += xs[i] * ys[j] - xs[j] * ys[i]
        }
        val turn = if (area > 0) 1f else -1f
        val first = used
        val clear = color and 0xFFFFFF
        // Two points at each corner: a solid one just inside and a clear one just outside.
        for (i in 0 until n) {
            val a = if (i == 0) n - 1 else i - 1
            val c = if (i + 1 == n) 0 else i + 1
            val ex = xs[c] - xs[a]
            val ey = ys[c] - ys[a]
            val length = hypot(ex, ey).takeIf { it > 0f } ?: 1f
            val ox = ey / length * turn * pixel / 2
            val oy = -ex / length * turn * pixel / 2
            point(xs[i] + dx - ox, ys[i] + dy - oy, color)
            point(xs[i] + dx + ox, ys[i] + dy + oy, clear)
            before[i] = a
            next[i] = c
        }
        // The edge that fades out.
        for (i in 0 until n) {
            val a = first + i * 2
            val b = first + next[i] * 2
            triangle(a, a + 1, b)
            triangle(a + 1, b, b + 1)
        }
        for (i in 0 until n) hollow[i] = bend(xs, ys, before[i], i, next[i]) * turn < 0

        var left = n
        var i = 0
        var misses = 0
        while (left > 3) {
            val a = before[i]
            val c = next[i]
            // If the shape crosses itself there may be no clean corner left. Then take any.
            if (misses > left || (!hollow[i] && empty(xs, ys, a, i, c, turn))) {
                triangle(first + a * 2, first + i * 2, first + c * 2)
                next[a] = c
                before[c] = a
                hollow[a] = bend(xs, ys, before[a], a, c) * turn < 0
                hollow[c] = bend(xs, ys, a, c, next[c]) * turn < 0
                left--
                misses = 0
                i = next[c] // Skipping one keeps the triangles from getting very thin.
            } else {
                misses++
                i = c
            }
        }
        triangle(first + before[i] * 2, first + i * 2, first + next[i] * 2)
    }

    /** Which way the line from a to b to c bends: above 0 to one side, below 0 to the other. */
    private fun bend(x: FloatArray, y: FloatArray, a: Int, b: Int, c: Int) =
        (x[b] - x[a]) * (y[c] - y[b]) - (y[b] - y[a]) * (x[c] - x[b])

    /** No other point of the shape is inside this corner. Only hollow points can be. */
    private fun empty(x: FloatArray, y: FloatArray, a: Int, b: Int, c: Int, turn: Float): Boolean {
        var p = next[c]
        while (p != a) {
            val inside = hollow[p] &&
                bend(x, y, a, b, p) * turn >= 0 &&
                bend(x, y, b, c, p) * turn >= 0 &&
                bend(x, y, c, a, p) * turn >= 0
            if (inside) return false
            p = next[p]
        }
        return true
    }

    private companion object {
        const val MOST = 12_000
        const val MOST_SIDES = 260
    }
}
