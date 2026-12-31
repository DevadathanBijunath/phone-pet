package dev.phonepet.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The parts of the pet's meadow: the sky, the clouds, the hills, the grass and the rain.
// Scene.kt puts them together.

private fun DrawScope.pencilLine(path: Path, color: Color, width: Dp = 2.dp) =
    drawPath(path, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

/** The sun crosses the sky from left to right, and so does the moon. */
internal fun DrawScope.sunOrMoon(hour: Float, light: Light, pencil: Color) {
    // How much of the day or the night is over, 0 to 1.
    val way = if (light.dark) ((hour + 4.5f) % 24) / 10f else (hour - 5.5f) / 14f
    val x = size.width * (.17f + .66f * way.coerceIn(0f, 1f))
    val y = size.height * (.40f - .20f * sin(way.coerceIn(0f, 1f) * PI).toFloat())
    val r = 23.dp.toPx()
    val shift = Offset(2.5f.dp.toPx(), 1.5f.dp.toPx())
    val edge = Stroke(2.dp.toPx())
    if (light.dark) {
        // A crescent: down along the round side, and back up along the hollow one.
        val moon = Path().apply {
            moveTo(x + r * .35f, y - r * .95f)
            cubicTo(x - r * 1.35f, y - r * .9f, x - r * 1.35f, y + r * .95f, x + r * .45f, y + r * .92f)
            cubicTo(x - r * .5f, y + r * .5f, x - r * .55f, y - r * .5f, x + r * .35f, y - r * .95f)
            close()
        }
        drawPath(moon, Color(0xFFF8EBC4))
        drawPath(moon, pencil, style = edge)
    } else {
        drawCircle(Color(0xFFF9CB55), r, Offset(x, y) + shift)
        drawCircle(pencil, r, Offset(x, y), style = edge)
        val middle = Offset(x, y)
        for (i in 0 until 10) {
            val angle = i * PI.toFloat() / 5 + .2f
            val out = Offset(cos(angle), sin(angle))
            // Every second ray is a little longer.
            val end = r * (1.55f + i % 2 * .14f)
            drawLine(pencil, middle + out * (r * 1.32f), middle + out * end, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

internal fun DrawScope.stars() {
    for (i in 0 until 34) {
        val x = part(i * 7 + 1) * size.width
        val y = part(i * 13 + 5) * size.height * .62f
        val r = (.8f + part(i * 3) * 1.1f).dp.toPx()
        drawCircle(Color(0xFFFDF6DF), r, Offset(x, y), alpha = .45f + part(i) * .5f)
    }
}

internal fun DrawScope.cloud(color: Color, pencil: Color) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * .14f, h * .84f)
        cubicTo(w * .00f, h * .84f, w * .01f, h * .50f, w * .19f, h * .52f)
        cubicTo(w * .20f, h * .20f, w * .43f, h * .10f, w * .50f, h * .34f)
        cubicTo(w * .60f, h * .16f, w * .80f, h * .26f, w * .77f, h * .53f)
        cubicTo(w * .97f, h * .48f, w * .99f, h * .84f, w * .84f, h * .84f)
        close()
    }
    drawPath(path, color)
    pencilLine(path, pencil, 1.8f.dp)
}

/** The height of a hill at x, always the same so nothing jumps. */
private fun DrawScope.hillAt(x: Float, top: Float, high: Float, waves: Float, seed: Float): Float {
    val q = x / size.width * 2 * PI.toFloat()
    return top - high * (sin(q * waves + seed) * .7f + sin(q * waves * 2.3f + seed * 3) * .3f)
}

/**
 * @param waves how many hills there are side by side
 * @param seed makes each row of hills a different one
 */
internal fun DrawScope.hill(top: Float, high: Float, waves: Float, seed: Float, color: Color, pencil: Color) {
    val line = Path()
    val steps = 60
    for (i in 0..steps) {
        val x = size.width * i / steps
        val y = hillAt(x, top, high, waves, seed)
        if (i == 0) line.moveTo(x, y) else line.lineTo(x, y + (part(i * 11) - .5f) * 1.2f.dp.toPx())
    }
    val area = Path().apply {
        addPath(line)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(area, color)
    pencilLine(line, pencil)
}

/** Grass, and flowers that close when the pet is not well. */
internal fun DrawScope.meadow(floor: Float, gloom: Float, light: Light, pencil: Color) {
    val one = 1.dp.toPx()
    for (i in 0 until 26) {
        val x = (i + part(i * 5)) / 26 * size.width
        val y = floor + (-10 + part(i * 17 + 3) * 34) * one
        // Three blades: left, middle and right.
        for (side in -1..1) {
            val root = Offset(x + side * 2.5f * one, y)
            val tip = Offset(x + side * 5f * one, y - (6 - abs(side) * 1.5f) * one)
            drawLine(pencil, root, tip, 1.4f * one, StrokeCap.Round, alpha = .55f)
        }
    }
    for (i in 0 until 7) {
        val side = if (i % 2 == 0) -1 else 1
        val x = size.width / 2 + side * (118 + i * 17 + part(i) * 12) * one
        val y = floor + (2 + part(i * 23) * 20) * one
        val droop = gloom * 7 * one * side
        val head = Offset(x + droop, y - (15 - gloom * 7) * one)
        drawLine(pencil, Offset(x, y), head, 1.6f * one, StrokeCap.Round)
        if (gloom < .7f) {
            val petals = if (i % 3 == 0) Color(0xFFF0614F) else Color.White
            val r = (3.4f - gloom * 1.6f) * one
            for (k in 0 until 5) {
                val angle = k * 2 * PI.toFloat() / 5 - .3f
                val middle = head + Offset(cos(angle), sin(angle)) * (r * 1.15f)
                drawCircle(petals, r, middle, alpha = if (light.dark) .75f else 1f)
            }
            drawCircle(Color(0xFFF7C948), r * .8f, head)
        }
    }
}

/** The ground ends like a torn page, and the paper of the app begins. */
internal fun DrawScope.pageEdge(page: Color, pencil: Color) {
    val line = Path()
    val steps = 48
    val y = size.height - 13.dp.toPx()
    for (i in 0..steps) {
        val x = size.width * i / steps
        val h = y + (sin(i * .42f) * 4 + (part(i * 29) - .5f) * 2.4f) * 1.dp.toPx()
        if (i == 0) line.moveTo(x, h) else line.lineTo(x, h)
    }
    drawPath(
        Path().apply {
            addPath(line)
            lineTo(size.width, size.height + 2)
            lineTo(0f, size.height + 2)
            close()
        },
        page,
    )
    pencilLine(line, pencil, 1.8f.dp)
}

/** Each drop falls again and again on its own line. */
internal fun DrawScope.rain(time: Float, drops: Int, color: Color, lean: Float) {
    val fall = 13.dp.toPx()
    val slant = (-.18f - lean * .5f) * fall
    for (i in 0 until drops) {
        val speed = 1.1f + part(i * 7) * .5f
        val way = (part(i * 13) + time * speed) % 1f
        val x = part(i * 31 + 2) * (size.width + 40.dp.toPx()) - 20.dp.toPx() + slant * way * 12
        val y = way * size.height
        drawLine(color, Offset(x, y), Offset(x + slant, y + fall), 1.6f.dp.toPx(), StrokeCap.Round)
    }
}

/** A fixed random number from 0 to 1. */
private fun part(i: Int): Float {
    val v = sin(i * 127.1 + 311.7) * 43758.5453
    return (v - floor(v)).toFloat()
}
