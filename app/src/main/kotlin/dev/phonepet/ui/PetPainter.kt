package dev.phonepet.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import dev.phonepet.bunny.Bit
import dev.phonepet.bunny.BitKind
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Ear
import dev.phonepet.bunny.Mood
import dev.phonepet.bunny.Mouth
import dev.phonepet.bunny.Move
import dev.phonepet.bunny.TURN_AROUND
import dev.phonepet.pets.Ears
import dev.phonepet.pets.Outfit
import dev.phonepet.pets.Tail
import dev.phonepet.pets.Wear
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a pet in the Pencil style: thin blue sketchy lines, with the colour slightly outside them.
 *
 * It runs up to 60 times a second, so it keeps and reuses all its lists and paths, and each pencil
 * line is one ribbon instead of dozens of short strokes. The hand-drawn wobble is worked out
 * once and only changes 7 times a second.
 */
class PetPainter(private val outfit: Outfit = Outfit(), triangles: Triangles? = null) {
    private val kind = outfit.species
    private val mesh = triangles?.let(::Mesh)
    private val fur = solid(outfit.coat.fur)
    private val second = solid(outfit.coat.second)
    private val pink = solid(outfit.coat.pink)
    private val white = Color.White
    private val gold = Color(0xFFF7C948)
    private val pencil = Color(SOLID)
    private val cloth = Color(0xFFF0614F)
    private val ice = Color(0xFF86C5DD)

    private val spot = DoubleArray(2)
    private val chainX = DoubleArray(Ear.JOINTS + 1)
    private val chainY = DoubleArray(Ear.JOINTS + 1)

    // Corner points going in, smooth lines coming out.
    private val corners = Points(32)
    private val inside = Points(32)
    private val body = Points(128)
    private val curve = Points(128)
    private val earLine = Points(128)
    private val shared = Points(256)
    private val ribbon = Ribbon()

    private val paths = Array(PATHS) { Path() }
    private var nextPath = 0
    private var wobbleFrame = 0

    private fun path(): Path = paths[nextPath++ % PATHS].apply { rewind() }

    /**
     * Draws with the floor under the pet's middle at (0, 0). The caller places and scales the canvas.
     * @param scale how many pixels one drawing unit is
     */
    fun DrawScope.draw(b: Bunny, floor: Color, scale: Float) {
        nextPath = 0
        mesh?.pixel = 1 / scale
        mesh?.begin(this)
        wobbleFrame = if (b.calm) 0 else floor(b.t * 7).toInt() % 4
        val melt = b.melt.v

        val high = (1 + b.py / 260).coerceIn(.35, 1.0)
        oval(b.x + b.px.v + 4, 7.0, 172 * high * (1 + melt * .28), 13 * high, floor)
        if (b.x == 0.0 && b.turn == 0.0) {
            pet(b, melt)
        } else {
            withTransform({
                translate(b.x.toFloat(), 0f)
                rotate(degrees(b.turn), offset(b.px.v, TURN_AROUND + b.py))
            }) { pet(b, melt) }
        }
        for (bit in b.bits) bit(b, bit)
    }

    private fun DrawScope.pet(b: Bunny, melt: Double) {

        when (kind.tail) {
            Tail.PUFF -> {
                b.bend(148.0, -46.0, spot)
                corners.oval(spot[0] + 6, spot[1], 25.0, 22.0)
                shape(fur, 5)
            }
            Tail.LONG -> longTail(b)
            Tail.NONE -> Unit
        }
        if (kind.eyeBumps > 0) for (d in SIDES) {
            b.face(d * kind.eyeX, kind.eyeY + 3, BUMP_DEPTH, spot)
            corners.oval(spot[0], spot[1], kind.eyeBumps, kind.eyeBumps)
            shape(fur, 9 + d)
        }

        corners.clear()
        for (i in kind.body.indices step 2) corners.bent(b, kind.body[i], kind.body[i + 1])
        body.smooth(corners, closed = true, 7)
        fill(body, fur, 0.0)
        kind.patch?.let { patch ->
            corners.clear()
            for (i in patch.indices step 2) {
                b.face(patch[i], patch[i + 1], .55, spot)
                corners.add(spot[0], spot[1])
            }
            curve.smooth(corners, closed = true, 5)
            fillInside(body, curve, second, SHIFT)
        }
        ink(body, 1, WIDTH, closed = true)

        kind.ears?.let { shape -> for (e in b.ears) ear(b, e, shape) }
        if (kind.stripes.isNotEmpty()) {
            mesh?.flush()
            for (i in kind.stripes.indices step 4) {
                b.face(kind.stripes[i], kind.stripes[i + 1], .55, spot)
                val from = offset(spot[0], spot[1])
                b.face(kind.stripes[i + 2], kind.stripes[i + 3], .55, spot)
                drawLine(second, from, offset(spot[0], spot[1]), 8f, StrokeCap.Round)
            }
        }

        for (d in SIDES) {
            val kick = if (d > 0) b.foot.v else 0.0
            b.bend(d * 82 * (1 + melt * .12), -7.0, spot)
            val y = if (b.inAir) spot[1] + 12 else min(spot[1], -7.0)
            corners.oval(
                spot[0] + if (b.inAir) d * 10 else 0, y - kick * 26, 38.0, 16.0,
                d * (if (b.inAir) .5 else .04) - kick * .5,
            )
            shape(fur, 30 + d, WIDTH * .9)
        }

        face(b)
        outfit.wear?.let { wear(b, it) }
        if (b.mood == Mood.SICK) blanket(b) else frontPaws(b)
        if (b.mood == Mood.VERY_SICK) iceBag(b)

        mesh?.flush()
    }

    private fun DrawScope.bit(b: Bunny, bit: Bit) {
        val left = 1 - bit.t / bit.life
        val alpha = min(1.0, left * 1.6).toFloat()
        val x = bit.x + b.x
        when (bit.kind) {
            BitKind.DUST -> drawCircle(white, (bit.radius * (.6 + bit.t * 2.2)).toFloat(), offset(x + b.px.v, bit.y), alpha)
            BitKind.SNEEZE -> {
                val d = hypot(bit.vx, bit.vy).takeIf { it > 0 } ?: 1.0
                drawLine(
                    pencil, offset(x, bit.y), offset(x + bit.vx / d * 24 * left, bit.y + bit.vy / d * 24 * left),
                    THIN.toFloat(), StrokeCap.Round, alpha = alpha,
                )
            }
            BitKind.CRUMB -> drawCircle(CRUMB, bit.radius.toFloat(), offset(x, bit.y), alpha)
            BitKind.HEART -> {
                val r = bit.radius * min(1.0, bit.t * 7)
                val y = bit.y + b.py
                val sway = x + sin(bit.t * 5 + bit.radius) * 6
                val heart = path().apply {
                    moveTo(sway.toFloat(), (y + r).toFloat())
                    for (d in SIDES) {
                        cubicTo(
                            (sway + d * r * 1.7).toFloat(), (y - r * .1).toFloat(), (sway + d * r * .9).toFloat(), (y - r * 1.3).toFloat(),
                            sway.toFloat(), (y - r * .45).toFloat(),
                        )
                        if (d == SIDES.first()) moveTo(sway.toFloat(), (y + r).toFloat())
                    }
                    close()
                }
                drawPath(heart, cloth, alpha)
            }
        }
    }

    private fun DrawScope.ear(b: Bunny, e: Ear, shape: Ears) {
        b.earChain(e, chainX, chainY)
        val n = Ear.JOINTS
        val wide = if (e.side < 0) .97 else 1.03
        corners.clear()
        inside.clear()
        // Up one side, over the tip, and down the other.
        for (pass in 0..1) {
            val way = if (pass == 0) 1 else -1
            for (step in 0 until n) {
                val i = if (pass == 0) step else n - 1 - step
                val a = max(0, i - 1)
                val c = min(n, i + 1)
                val length = hypot(chainX[c] - chainX[a], chainY[c] - chainY[a]).takeIf { it > 0 } ?: 1.0
                val nx = -(chainY[c] - chainY[a]) / length
                val ny = (chainX[c] - chainX[a]) / length
                val w = shape.width[i] * wide
                corners.add(chainX[i] + way * nx * w, chainY[i] + way * ny * w)
                if (i > 0) {
                    val q = way * w * (if (i == 1) .3 else .5) - e.side * 4
                    inside.add(chainX[i] + nx * q, chainY[i] + ny * q)
                }
            }
            if (pass == 0) {
                corners.add(chainX[n], chainY[n])
                inside.add(chainX[n - 1] + (chainX[n] - chainX[n - 1]) * .35, chainY[n - 1] + (chainY[n] - chainY[n - 1]) * .35)
            }
        }
        curve.smooth(corners, closed = false, 6)
        earLine.copy(curve)
        b.bend(e.side * shape.x, -188.0, spot)
        curve.add(spot[0], spot[1])
        if (shape.bothSecond || (shape.rightIsSecond && e.side > 0)) fill(curve, second, SHIFT * .6) else fill(curve, fur, 0.0)
        curve.smooth(inside, closed = true, 4)
        fill(curve, pink, SHIFT * .6)
        ink(earLine, 20 + e.side, WIDTH)
    }

    private fun DrawScope.face(b: Bunny) {
        val lid = max(b.lid.v, b.blink).coerceIn(0.0, 1.0)
        val squint = b.squint.v.coerceIn(0.0, 1.0)
        for (d in SIDES) {
            b.face(d * kind.eyeX, kind.eyeY, if (kind.eyeBumps > 0) BUMP_DEPTH else 1.0, spot)
            val x = spot[0]
            val y = spot[1]
            when {
                b.dizzy > 0 -> {
                    corners.clear()
                    for (i in 0..11) {
                        val a = i * .95 + b.t * 9 * d
                        corners.add(x + cos(a) * (1.5 + i * 1.35), y + sin(a) * (1.5 + i * 1.35))
                    }
                    curve.smooth(corners, closed = false, 4)
                    ink(curve, 76 + d, THIN * .8)
                }
                b.joy.v > .5 -> line(6, 78 + d, THIN, x - 16, y + 6, x - 8, y - 5, x, y - 8, x + 8, y - 5, x + 16, y + 6)
                squint > .5 -> {
                    val k = 15.0 * d
                    line(5, 70 + d, THIN, x + k, y - 11, x - k * .6, y, x + k, y + 9)
                }
                lid > .85 -> line(5, 72 + d, THIN, x - 15, y + 1, x, y + 9, x + 15, y + 1)
                else -> {
                    val top = y - EYE_H + lid * EYE_H * 1.7
                    mesh?.flush()
                    clipRect((x - 40).toFloat(), top.toFloat(), (x + 40).toFloat(), (top + 60).toFloat()) {
                        rotate(degrees(d * .06), offset(x, y)) { oval(x, y, EYE_W, EYE_H, pencil) }
                        rotate(degrees(-.4), offset(x - 4, y - 6 + lid * 8)) { oval(x - 4, y - 6 + lid * 8, 3.6, 4.4, white) }
                    }
                    if (lid > .2) {
                        val sad = when (b.mood) {
                            Mood.SICK -> 7.0
                            Mood.VERY_SICK -> 5.0
                            Mood.TIRED -> 2.5
                            else -> 0.0
                        }
                        line(8, 74 + d, THIN, x - 17, top - sad * d, x + 17, top + sad * d)
                    }
                }
            }
            // Cheeks: two quick strokes.
            b.face(d * 100.0, kind.cheekY, .8, spot)
            mesh?.flush()
            for (k in SIDES) {
                drawLine(
                    pink, offset(spot[0] + k * 7 + 4, spot[1] - 6), offset(spot[0] + k * 7 - 3, spot[1] + 7),
                    6f, StrokeCap.Round,
                )
            }
        }

        val twitch = b.noseTwitch()
        b.face(0.0, kind.cheekY - 13 - twitch * .5, 1.35, spot)
        val x = spot[0]
        val y = spot[1]
        val low = y + 14
        val open = b.open.v.coerceIn(0.0, 1.2)
        val soft = THIN * .9
        when {
            open > .12 -> openMouth(x, low, open, b.mouth != Mouth.YAWN && open > .4)
            b.mouth == Mouth.CAT && !kind.nose -> line(8, 80, THIN, x - 40, low - 12, x - 20, low + 1, x, low + 5, x + 20, low + 1, x + 40, low - 12)
            b.mouth == Mouth.CAT -> {
                line(6, 80, soft, x, y + 5, x - 3, low + 1, x - 12, low + 3, x - 18, low - 3)
                line(6, 81, soft, x, y + 5, x + 3, low + 1, x + 12, low + 3, x + 18, low - 4)
            }
            b.mouth == Mouth.WOBBLE -> line(6, 82, soft, x - 17, low + 5, x - 9, low, x - 1, low + 5, x + 8, low, x + 16, low + 4)
            b.mouth == Mouth.SMALL -> line(6, 83, soft, x - 6, low, x, low + 3, x + 6, low)
            else -> line(6, 84, soft, x - 11, low + 3, x, low + 1, x + 11, low + 4)
        }

        if (kind.nose) {
            corners.set(x - 9, y - 5 - twitch, x, y - 7, x + 9, y - 5 - twitch, x + 1, y + 5)
            curve.smooth(corners, closed = true, 4)
            fill(curve, pink, 0.0)
            ink(curve, 85, THIN * .6, closed = true)
        }
        if (kind.whiskers) for (d in SIDES) for (k in SIDES) {
            b.face(d * 92.0, kind.cheekY + 1 + k * 9, .9, spot)
            line(4, 87 + d + k * 3, THIN * .6, spot[0] + d * 26, spot[1] - 1 + twitch * d, spot[0] + d * 62, spot[1] + k * 6 - 3)
        }

        if (b.bubble > .05) {
            val r = 27 * b.bubble
            mesh?.flush()
            oval(x + 14 + r * .8, y + r * .3, r, r * .94, ice, .75f)
            corners.oval(x + 14 + r * .8, y + r * .3, r, r * .94)
            curve.smooth(corners, closed = true, 4)
            ink(curve, 86, THIN * .6, closed = true)
        }
    }

    private fun DrawScope.openMouth(x: Double, low: Double, open: Double, teeth: Boolean) {
        val w = 13 + open * 5
        val g = open * 30
        corners.set(x - w, low, x, low - 3, x + w, low, x + w * .72, low + g * .75, x, low + g, x - w * .72, low + g * .75)
        curve.smooth(corners, closed = true, 5)
        mesh?.flush()
        val hole = path().apply { trace(curve) }
        drawPath(hole, pencil)
        clipPath(hole) {
            oval(x, low + g * .95, w * .7, g * .42, pink)
            if (teeth && kind.ears != null) drawRect(white, offset(x - 5.5, low - 5), Size(11f, 12f))
        }
    }

    /** Wrapped round like a burrito. */
    private fun DrawScope.blanket(b: Bunny) {
        val late = (1 - b.prop.v) * 90
        fun place(x: Double, y: Double) {
            b.bend(x, y, spot)
            if (y < -30) spot[1] += late
        }
        fun trace(points: DoubleArray) {
            corners.clear()
            for (i in points.indices step 2) {
                place(points[i], points[i + 1])
                corners.add(spot[0], spot[1])
            }
        }
        trace(BLANKET)
        shape(cloth, 50)
        trace(FOLD)
        curve.smooth(corners, closed = false, 7)
        ink(curve, 52, WIDTH * .8)
        mesh?.flush()
        for (i in DOTS.indices step 2) {
            place(DOTS[i], DOTS[i + 1])
            drawCircle(white, 5f, offset(spot[0], spot[1]))
        }
    }

    private fun DrawScope.frontPaws(b: Bunny) {
        for (d in SIDES) {
            if (d < 0) b.bend(b.pawLx.v, b.pawLy.v, spot) else b.bend(b.pawRx.v, b.pawRy.v, spot)
            val x = spot[0]
            val y = spot[1]
            if (d > 0 && b.move == Move.WAVE && y < -70) arm(b, x, y)
            corners.oval(x, y, 19.0, 15.0, d * .15)
            shape(fur, 40 + d, WIDTH * .85)
        }
    }

    /** A short arm that grows out of the body for a wave. */
    private fun DrawScope.arm(b: Bunny, x: Double, y: Double) {
        b.bend(106.0, -58.0, spot)
        val sx = spot[0]
        val sy = spot[1]
        corners.set(sx, sy, sx + (x - sx) * .6 + 6, sy + (y - sy) * .45, x, y)
        curve.smooth(corners, closed = false, 9)
        mesh?.flush()
        val arm = path().apply { trace(curve, close = false) }
        drawPath(arm, pencil, style = ARM_EDGE)
        drawPath(arm, fur, style = ARM)
        drawCircle(fur, 23f, offset(sx - 6, sy + 4))
    }

    private fun DrawScope.iceBag(b: Bunny) {
        b.bend(-6.0, kind.top - 2, spot)
        val x = spot[0]
        val y = spot[1] - (1 - b.prop.v) * 160
        val w = sin(b.t * 1.5) * 1.5 + b.lean.vel * 5
        corners.set(
            x - 52, y + 6, x - 40, y - 20, x - 14 + w, y - 34, x + 16 + w, y - 33,
            x + 44, y - 18, x + 54, y + 8, x + 10, y + 17,
        )
        shape(ice, 60)
        corners.oval(x + w * 1.6, y - 40, 15.0, 9.0)
        shape(white, 61, WIDTH * .8)
    }

    /** A tail that sways by itself and swings with the body. */
    private fun DrawScope.longTail(b: Bunny) {
        val sway = if (b.calm) 0.0 else sin(b.t * 1.3) * 7
        val droop = b.melt.v * 46
        corners.clear()
        for (pass in 0..1) for (step in 0..3) {
            val i = if (pass == 0) step else 3 - step
            val lift = i / 3.0
            b.bend(TAIL[i * 2] + (sway - b.lean.vel * 6) * lift, TAIL[i * 2 + 1] + droop * lift, spot)
            val w = (if (pass == 0) -1 else 1) * (15 - i)
            // The tail runs mostly sideways first and then up.
            corners.add(spot[0] + w * (if (i < 1) .2 else 1.0), spot[1] + w * (if (i < 1) 1.0 else if (i < 2) .8 else -.1))
        }
        shape(fur, 5)
    }

    private fun DrawScope.wear(b: Bunny, wear: Wear) {
        // The ice bag needs the head and the blanket covers the neck.
        if (wear.onHead && b.mood == Mood.VERY_SICK) return
        if (wear == Wear.SCARF && b.mood == Mood.SICK) return
        if (wear.onHead) b.bend(if (wear == Wear.FLOWER) -52.0 else 0.0, kind.top + if (wear == Wear.FLOWER) 26 else 4, spot)
        val x = spot[0]
        val y = spot[1]
        when (wear) {
            Wear.SCARF -> {
                corners.bentAll(b, SCARF_END)
                shape(cloth, 90)
                corners.bentAll(b, SCARF)
                shape(cloth, 92)
            }
            Wear.FLOWER -> {
                for (i in 0 until 5) {
                    val a = i * 2 * PI / 5 - PI / 2
                    corners.oval(x + cos(a) * 15, y + sin(a) * 15, 12.0, 9.5, a)
                    shape(if (outfit.coat.fur == 0xFFFFFF) pink else white, 94 + i, WIDTH * .7)
                }
                corners.oval(x, y, 8.0, 8.0)
                shape(gold, 99, WIDTH * .7)
            }
            Wear.GLASSES -> {
                val depth = if (kind.eyeBumps > 0) BUMP_DEPTH else 1.0
                for (d in SIDES) {
                    b.face(d * kind.eyeX, kind.eyeY, depth, spot)
                    corners.oval(spot[0], spot[1], 30.0, 28.0)
                    curve.smooth(corners, closed = true, 5)
                    ink(curve, 101 + d, WIDTH * 1.1, closed = true)
                }
                b.face(-kind.eyeX + 30, kind.eyeY - 3, depth, spot)
                val left = spot[0]
                val high = spot[1]
                b.face(kind.eyeX - 30, kind.eyeY - 3, depth, spot)
                line(6, 103, WIDTH, left, high, (left + spot[0]) / 2, (high + spot[1]) / 2 - 7, spot[0], spot[1])
            }
            Wear.BOW -> {
                for (d in SIDES) {
                    corners.set(x + d * 4, y - 8, x + d * 24, y - 27, x + d * 40, y - 24, x + d * 41, y + 2, x + d * 25, y + 5)
                    shape(cloth, 105 + d)
                }
                corners.oval(x, y - 9, 10.0, 11.0)
                shape(cloth, 108)
            }
            Wear.BEANIE -> {
                corners.set(x - 48, y - 2, x - 42, y - 38, x, y - 58, x + 42, y - 38, x + 48, y - 2, x, y + 4)
                shape(ice, 110)
                corners.set(x - 50, y - 14, x, y - 9, x + 50, y - 14, x + 52, y + 4, x, y + 11, x - 52, y + 4)
                shape(white, 111)
                corners.oval(x + b.lean.vel * 5, y - 62, 13.0, 12.0)
                shape(white, 112)
            }
            Wear.CROWN -> {
                corners.set(x - 36, y + 2, x - 42, y - 36, x - 20, y - 18, x, y - 44, x + 20, y - 18, x + 42, y - 36, x + 36, y + 2, x, y + 8)
                curve.straight(corners)
                fill(curve, gold, SHIFT * .7)
                ink(curve, 114, WIDTH, closed = true)
            }
        }
    }

    private fun Points.bentAll(b: Bunny, shape: DoubleArray) {
        clear()
        for (i in shape.indices step 2) bent(b, shape[i], shape[i + 1])
    }

    // The few ways a mark is made.

    /** Smooths [corners], colours the shape in a little off the line, and draws the line. */
    private fun DrawScope.shape(color: Color, seed: Int, width: Double = WIDTH) {
        curve.smooth(corners, closed = true, 5)
        fill(curve, color, SHIFT)
        ink(curve, seed, width, closed = true)
    }

    private fun DrawScope.fill(points: Points, color: Color, shift: Double) {
        val dx = shift.toFloat()
        val dy = (shift * .6).toFloat()
        if (mesh != null) mesh.fill(points.x, points.y, points.n, dx, dy, color.toArgb())
        else drawPath(path().apply { trace(points, dx, dy) }, color)
    }

    /** Fills the part of [shape] that is inside [area]. */
    private fun DrawScope.fillInside(area: Points, shape: Points, color: Color, shift: Double) {
        shape.move(shift.toFloat(), (shift * .6).toFloat())
        if (mesh != null && shared.overlap(shape, area)) {
            fill(shared, color, 0.0)
        } else {
            mesh?.flush()
            clipPath(path().apply { trace(area) }) { drawPath(path().apply { trace(shape) }, color) }
        }
    }

    private fun DrawScope.ink(points: Points, seed: Int, width: Double, closed: Boolean = false) =
        with(ribbon) { draw(points, seed, width, closed) }

    private fun DrawScope.line(detail: Int, seed: Int, width: Double, vararg xy: Double) {
        corners.set(*xy)
        curve.smooth(corners, closed = false, detail)
        ink(curve, seed, width)
    }

    private fun DrawScope.oval(x: Double, y: Double, rx: Double, ry: Double, color: Color, alpha: Float = 1f) =
        drawOval(color, offset(x - rx, y - ry), Size((rx * 2).toFloat(), (ry * 2).toFloat()), alpha)

    private fun Points.bent(b: Bunny, x: Double, y: Double) {
        b.bend(x, y, spot)
        add(spot[0], spot[1])
    }

    /** Turns a line into a pencil mark: two passes that press harder and softer and never quite agree. */
    private inner class Ribbon {
        private val x = FloatArray(MOST_POINTS)
        private val y = FloatArray(MOST_POINTS)
        private val half = FloatArray(MOST_POINTS)
        private val sideX = FloatArray(MOST_POINTS)
        private val sideY = FloatArray(MOST_POINTS)

        fun DrawScope.draw(line: Points, seed: Int, width: Double, closed: Boolean) {
            val path = if (mesh == null) path() else null
            for (pass in 0 until PASSES) {
                val n = if (closed) line.n + 2 else line.n
                val wobbleX = wobble(seed + pass * 13 + wobbleFrame * 9)
                val wobbleY = wobble(seed + pass * 13 + 40 + wobbleFrame * 9)
                val press = press(seed + pass)
                for (i in 0 until n) {
                    val from = if (i < line.n) i else i - line.n
                    x[i] = line.x[from] + wobbleX[i]
                    y[i] = line.y[from] + wobbleY[i]
                }
                // Width of the piece that ends at point i, then the average of the two pieces at each point.
                var before = 0f
                for (i in n - 1 downTo 0) {
                    val here = if (i == 0) before else {
                        val end = if (closed) 1.0 else min(1.0, min(i, n - i) / (n * .22) + .35)
                        max(.8, width * end * press[i]).toFloat()
                    }
                    half[i] = (if (i == n - 1) here else (here + before) / 2) / 2
                    before = here
                }
                for (i in 0 until n) {
                    val a = max(0, i - 1)
                    val c = min(n - 1, i + 1)
                    val dx = x[c] - x[a]
                    val dy = y[c] - y[a]
                    val length = hypot(dx, dy).takeIf { it > 0f } ?: 1f
                    sideX[i] = -dy / length
                    sideY[i] = dx / length
                }
                // Pointed ends, half a line width long.
                val z = n - 1
                val startX = x[0] - sideY[0] * half[0]
                val startY = y[0] + sideX[0] * half[0]
                val endX = x[z] + sideY[z] * half[z]
                val endY = y[z] - sideX[z] * half[z]
                if (mesh != null) {
                    mesh.beginLine(n + 2)
                    mesh.row(startX, startY, sideX[0], sideY[0], 0f, SOLID, joined = false)
                    for (i in 0 until n) mesh.row(x[i], y[i], sideX[i], sideY[i], half[i], SOLID, joined = true)
                    mesh.row(endX, endY, sideX[z], sideY[z], 0f, SOLID, joined = true)
                } else if (path != null) {
                    path.moveTo(startX, startY)
                    for (i in 0 until n) path.lineTo(x[i] + sideX[i] * half[i], y[i] + sideY[i] * half[i])
                    path.lineTo(endX, endY)
                    for (i in n - 1 downTo 0) path.lineTo(x[i] - sideX[i] * half[i], y[i] - sideY[i] * half[i])
                    path.close()
                }
            }
            if (path != null) drawPath(path, pencil)
        }
    }

    internal companion object {
        const val WIDTH = 3.6
        const val THIN = WIDTH * .82
        const val SHIFT = 7.0
        const val PASSES = 2
        const val EYE_W = 12.5
        const val EYE_H = 16.5
        const val MOST_POINTS = 128
        const val PATHS = 64
        const val BUMP_DEPTH = .5

        fun solid(rgb: Int) = Color(0xFF000000.toInt() or rgb)

        const val SOLID = 0xFF2B3C78.toInt()

        val CRUMB = Color(0xFFF2B26B)
        val SIDES = intArrayOf(-1, 1)
        val ARM = Stroke(30f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val ARM_EDGE = Stroke((30 + WIDTH * 1.9).toFloat(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val TAIL = doubleArrayOf(126.0, -24.0, 178.0, -34.0, 200.0, -78.0, 182.0, -122.0)
        val SCARF = doubleArrayOf(
            -148.0, -88.0, -64.0, -62.0, 36.0, -60.0, 142.0, -88.0, 153.0, -62.0, 112.0, -44.0, 40.0, -32.0, -62.0, -34.0, -156.0, -62.0,
        )
        val SCARF_END = doubleArrayOf(72.0, -52.0, 108.0, -56.0, 118.0, -18.0, 108.0, 2.0, 82.0, 0.0, 74.0, -20.0)
        val BLANKET = doubleArrayOf(
            -146.0, -112.0, -96.0, -84.0, -30.0, -64.0, 34.0, -62.0, 98.0, -80.0, 144.0, -112.0,
            172.0, -62.0, 168.0, -8.0, 60.0, 6.0, -60.0, 6.0, -168.0, -8.0, -172.0, -60.0,
        )
        val FOLD = doubleArrayOf(-140.0, -96.0, -60.0, -58.0, 28.0, -30.0, 74.0, 3.0)
        val DOTS = doubleArrayOf(-112.0, -44.0, -58.0, -20.0, 70.0, -36.0, 118.0, -54.0, 122.0, -18.0, -10.0, -10.0)

        // Each line has its own seed, and its wobble never changes, so both are worked out once.
        private val wobbles = arrayOfNulls<FloatArray>(200)
        private val presses = arrayOfNulls<FloatArray>(200)

        private fun wobble(seed: Int) = wobbles[seed]
            ?: FloatArray(MOST_POINTS) { (noise(it * .23, seed) * 2.1).toFloat() }.also { wobbles[seed] = it }

        private fun press(seed: Int) = presses[seed]
            ?: FloatArray(MOST_POINTS) { (.8 + .5 * noise(it * .3, seed)).toFloat() }.also { presses[seed] = it }

        private fun hash(n: Double): Double {
            val s = sin(n * 127.1 + 11.7) * 43758.5453
            return s - floor(s)
        }

        private fun noise(x: Double, seed: Int): Double {
            val i = floor(x)
            val f = x - i
            val u = f * f * (3 - 2 * f)
            val a = hash(i + seed * 57)
            return (a + (hash(i + 1 + seed * 57) - a) * u) * 2 - 1
        }

        fun offset(x: Double, y: Double) = Offset(x.toFloat(), y.toFloat())
        fun degrees(radians: Double) = (radians * 180 / PI).toFloat()

        fun Path.trace(p: Points, dx: Float = 0f, dy: Float = 0f, close: Boolean = true) {
            moveTo(p.x[0] + dx, p.y[0] + dy)
            for (i in 1 until p.n) lineTo(p.x[i] + dx, p.y[i] + dy)
            if (close) close()
        }
    }
}

/** A list of points that is filled again and again without making new objects. */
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

    private fun contains(px: Float, py: Float): Boolean {
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            if ((y[i] > py) != (y[j] > py) && px < (x[j] - x[i]) * (py - y[i]) / (y[j] - y[i]) + x[i]) inside = !inside
            j = i
        }
        return inside
    }

    /** The side of this shape that the line from (ax, ay) to (bx, by) crosses, or -1. Adds the crossing to [out]. */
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
     * the points inside, and then back along the edge of [area]. The two must go round in opposite directions.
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
            for (j in 0 until 5) add((p.x[i] + (p.x[c] - p.x[i]) * j / 5).toDouble(), (p.y[i] + (p.y[c] - p.y[i]) * j / 5).toDouble())
        }
    }

    private fun between(a: Float, b: Float, c: Float, d: Float, t: Float) =
        .5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
}
