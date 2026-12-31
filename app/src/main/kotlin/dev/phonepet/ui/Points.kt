package dev.phonepet.ui

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * A list of points that is filled again and again without making new objects.
 * This is where corners become smooth lines, and where one shape is cut off at the edge of another.
 */
internal class Points(most: Int) {
    val x = FloatArray(most)
    val y = FloatArray(most)
    var n = 0

    fun clear() {
        n = 0
    }

    fun copy(from: Points) {
        from.x.copyInto(x, 0, 0, from.n)
        from.y.copyInto(y, 0, 0, from.n)
        n = from.n
    }

    fun at(i: Int) = Offset(x[i], y[i])

    fun add(px: Double, py: Double) {
        x[n] = px.toFloat()
        y[n++] = py.toFloat()
    }

    fun move(dx: Float, dy: Float) {
        for (i in 0 until n) {
            x[i] += dx
            y[i] += dy
        }
    }

    /** Counts how often a line from the point to the right crosses the edge. Odd means inside. */
    private fun contains(px: Float, py: Float): Boolean {
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            val between = (y[i] > py) != (y[j] > py)
            if (between && px < (x[j] - x[i]) * (py - y[i]) / (y[j] - y[i]) + x[i]) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * The side of this shape that the line from (ax, ay) to (bx, by) crosses, or -1.
     * Adds the crossing to [out].
     */
    private fun crossing(ax: Float, ay: Float, bx: Float, by: Float, out: Points): Int {
        for (i in 0 until n) {
            val j = if (i + 1 == n) 0 else i + 1
            val ex = x[j] - x[i]
            val ey = y[j] - y[i]
            val across = (bx - ax) * ey - (by - ay) * ex
            if (across == 0f) continue
            val t = ((x[i] - ax) * ey - (y[i] - ay) * ex) / across
            val u = ((x[i] - ax) * (by - ay) - (y[i] - ay) * (bx - ax)) / across
            if (t in 0f..1f && u in 0f..1f) {
                out.add((ax + (bx - ax) * t).toDouble(), (ay + (by - ay) * t).toDouble())
                return i
            }
        }
        return -1
    }

    /**
     * Becomes the part of [shape] inside [area], when [shape] sticks out in exactly one place:
     * the points inside, and then back along the edge of [area].
     * The two must go round in opposite directions.
     * Returns false when it is not that simple.
     */
    fun overlap(shape: Points, area: Points): Boolean {
        clear()
        var start = -1
        var length = 0
        var last = area.contains(shape.x[shape.n - 1], shape.y[shape.n - 1])
        for (i in 0 until shape.n) {
            val here = area.contains(shape.x[i], shape.y[i])
            if (here) length++
            if (here && !last) {
                if (start >= 0) return false
                start = i
            }
            last = here
        }
        if (length == shape.n) {
            copy(shape)
            return true
        }
        if (start < 0) return false
        val m = shape.n
        val a = (start - 1 + m) % m
        val entry = area.crossing(shape.x[a], shape.y[a], shape.x[start], shape.y[start], this)
        for (k in 0 until length) {
            val i = (start + k) % m
            add(shape.x[i].toDouble(), shape.y[i].toDouble())
        }
        val z = (start + length - 1) % m
        val c = (z + 1) % m
        val exit = area.crossing(shape.x[z], shape.y[z], shape.x[c], shape.y[c], this)
        if (entry < 0 || exit < 0) return false
        var i = exit
        while (i != entry) {
            add(area.x[i].toDouble(), area.y[i].toDouble())
            i = (i - 1 + area.n) % area.n
        }
        return true
    }

    fun set(vararg xy: Double) {
        clear()
        for (i in xy.indices step 2) add(xy[i], xy[i + 1])
    }

    /** The corners of an oval, turned by [turn] radians. */
    fun oval(cx: Double, cy: Double, rx: Double, ry: Double, turn: Double = 0.0) {
        clear()
        val c = cos(turn)
        val s = sin(turn)
        for (i in 0 until 10) {
            val a = i / 10.0 * 2 * PI
            val ox = cos(a) * rx
            val oy = sin(a) * ry
            add(cx + ox * c - oy * s, cy + ox * s + oy * c)
        }
    }

    /** A smooth curve through every point of [p], with [detail] steps between two points. */
    fun smooth(p: Points, closed: Boolean, detail: Int) {
        clear()
        val m = p.n
        for (i in 0 until if (closed) m else m - 1) {
            val a = if (closed) (i - 1 + m) % m else max(0, i - 1)
            val c = if (closed) (i + 1) % m else i + 1
            val d = if (closed) (i + 2) % m else min(m - 1, i + 2)
            for (j in 0 until detail) {
                val t = j / detail.toFloat()
                x[n] = between(p.x[a], p.x[i], p.x[c], p.x[d], t)
                y[n++] = between(p.y[a], p.y[i], p.y[c], p.y[d], t)
            }
        }
        if (!closed) {
            x[n] = p.x[m - 1]
            y[n++] = p.y[m - 1]
        }
    }

    /** Straight sides, with a few points on each so the pencil still wobbles. */
    fun straight(p: Points) {
        clear()
        for (i in 0 until p.n) {
            val c = (i + 1) % p.n
            for (j in 0 until 5) {
                x[n] = p.x[i] + (p.x[c] - p.x[i]) * j / 5
                y[n++] = p.y[i] + (p.y[c] - p.y[i]) * j / 5
            }
        }
    }

    /** The place from [b] to [c] at time [t], 0 to 1, on a curve that also looks at [a] and [d]. */
    private fun between(a: Float, b: Float, c: Float, d: Float, t: Float) =
        .5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
}
