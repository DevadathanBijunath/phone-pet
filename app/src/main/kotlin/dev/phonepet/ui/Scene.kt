package dev.phonepet.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.phonepet.bunny.Mood
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** What the phone feels: how far it leans, and whether it was shaken. */
@Stable
class Motion {
    /** 0 is upright, 1 is on its right side, -1 on its left. */
    var tilt = 0f
    internal var shakes = 0

    fun shaken() {
        shakes++
    }
}

/** The colours of one time of day. */
private class Light(sky: Long, low: Long, far: Long, near: Long, val dark: Boolean = false) {
    val sky = Color(sky)
    val low = Color(low)
    val far = Color(far)
    val near = Color(near)
}

private val DAWN = Light(0xFFF4C6B4, 0xFFFBE8D2, 0xFFD6D9AE, 0xFFBCCB96)
private val DAY = Light(0xFFA9D6EA, 0xFFE9F3EC, 0xFFCDE0AE, 0xFFA9CB88)
private val DUSK = Light(0xFFE98F78, 0xFFF9D3A2, 0xFFC7B98A, 0xFF9FAF7A)
private val NIGHT = Light(0xFF18214A, 0xFF3D4C86, 0xFF35507A, 0xFF2B4468, dark = true)

private fun lightAt(hour: Float) = when {
    hour < 5.5f || hour >= 19.5f -> NIGHT
    hour < 8f -> DAWN
    hour < 17f -> DAY
    else -> DUSK
}

fun isNight(hour: Float) = lightAt(hour).dark

/** How much bad weather each mood brings. */
private fun gloom(mood: Mood) = when (mood) {
    Mood.HEALTHY, Mood.SLEEPING -> 0f
    Mood.TIRED -> .3f
    Mood.SICK -> .6f
    Mood.VERY_SICK -> .85f
}

/**
 * Where the pet lives: hills under the sky of this hour. The weather is the pet's health.
 *
 * Each part is drawn once and kept as a picture, so a frame only moves them.
 * @param floor how far down the pet stands
 */
@Composable
fun Scene(hour: Float, mood: Mood, motion: Motion?, floor: Dp, page: Color, modifier: Modifier = Modifier) {
    val light = lightAt(hour)
    val gloom = gloom(mood)
    val grey = if (light.dark) Color(0xFF2A3148) else Color(0xFFA9B3BF)
    val sky = lerp(light.sky, grey, gloom)
    val low = lerp(light.low, grey, gloom * .75f)
    val far = lerp(light.far, grey, gloom * .55f)
    val near = lerp(light.near, grey, gloom * .4f)
    val pencil = if (light.dark) Color(0x809FB0E6) else Color(0xCC2B3F7E)
    val cloud = lerp(if (light.dark) Color(0xFF55659B) else Color.White, grey, gloom * .7f)

    var time by remember { mutableFloatStateOf(0f) }
    var lean by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val still = coroutineContext[MotionDurationScale]?.scaleFactor == 0f
        var start = 0L
        while (!still) withFrameNanos { now ->
            if (start == 0L) start = now
            time = (now - start) / 1e9f
            lean += ((motion?.tilt ?: 0f) - lean) * .08f
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(floor + 46.dp).clipToBounds(), Alignment.TopCenter) {
        // Wider than the screen, because it moves when the phone leans.
        val wide = Modifier.requiredWidth(maxWidth + 64.dp).height(floor + 46.dp)
        fun moving(by: Dp) = wide.graphicsLayer {
            translationX = -lean.coerceIn(-1f, 1f) * by.toPx()
            compositingStrategy = CompositingStrategy.Offscreen
        }
        Canvas(moving(5.dp)) {
            drawRect(Brush.verticalGradient(listOf(sky, low), endY = size.height * .8f))
            if (gloom < .5f) sunOrMoon(hour, light, pencil)
            if (light.dark && gloom < .5f) stars()
        }
        for (i in 0 until if (gloom > .5f) 4 else if (gloom > 0f) 3 else 2) {
            val size = CLOUD_SIZE[i]
            Canvas(
                Modifier.requiredWidth(150.dp * size).height(70.dp * size).graphicsLayer {
                    val road = (maxWidth + 180.dp).toPx()
                    val at = (CLOUD_START[i] * road + time * (5 + i * 2).dp.toPx()) % road
                    translationX = at - road / 2 - lean * 9.dp.toPx()
                    translationY = floor.toPx() * CLOUD_HEIGHT[i]
                    compositingStrategy = CompositingStrategy.Offscreen
                },
            ) { cloud(cloud, pencil) }
        }
        Canvas(moving(10.dp)) { hill(floor.toPx() * .80f, 26.dp.toPx(), .7f, 1.2f, far, pencil) }
        if (gloom > .5f) {
            val drops = if (gloom > .7f) 46 else 20
            Canvas(Modifier.fillMaxWidth().height(floor)) { rain(time, drops, if (light.dark) Color(0x99AFC0EE) else Color(0x995B6F9E), lean) }
        }
        Canvas(moving(18.dp)) {
            hill(floor.toPx() * .925f, 9.dp.toPx(), 1.1f, .3f, near, pencil)
            meadow(floor.toPx(), gloom, light, pencil)
            pageEdge(page, pencil)
        }
    }
}

private val CLOUD_SIZE = floatArrayOf(1f, .72f, .85f, 1.15f)
private val CLOUD_START = floatArrayOf(.24f, .78f, .5f, .02f)
private val CLOUD_HEIGHT = floatArrayOf(.16f, .30f, .12f, .24f)

private fun DrawScope.pencilLine(path: Path, color: Color, width: Dp = 2.dp) =
    drawPath(path, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

/** The sun crosses the sky from left to right, and so does the moon. */
private fun DrawScope.sunOrMoon(hour: Float, light: Light, pencil: Color) {
    val way = if (light.dark) ((hour + 4.5f) % 24) / 10f else (hour - 5.5f) / 14f
    val x = size.width * (.17f + .66f * way.coerceIn(0f, 1f))
    val y = size.height * (.40f - .20f * sin(way.coerceIn(0f, 1f) * PI).toFloat())
    val r = 23.dp.toPx()
    val shift = Offset(2.5f.dp.toPx(), 1.5f.dp.toPx())
    val edge = Stroke(2.dp.toPx())
    if (light.dark) {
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
        for (i in 0 until 10) {
            val a = i * PI.toFloat() / 5 + .2f
            val way2 = Offset(cos(a), sin(a))
            drawLine(pencil, Offset(x, y) + way2 * (r * 1.32f), Offset(x, y) + way2 * (r * (1.55f + i % 2 * .14f)), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun DrawScope.stars() {
    for (i in 0 until 34) {
        val x = part(i * 7 + 1) * size.width
        val y = part(i * 13 + 5) * size.height * .62f
        val r = (.8f + part(i * 3) * 1.1f).dp.toPx()
        drawCircle(Color(0xFFFDF6DF), r, Offset(x, y), alpha = .45f + part(i) * .5f)
    }
}

private fun DrawScope.cloud(color: Color, pencil: Color) {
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

private fun DrawScope.hill(top: Float, high: Float, waves: Float, seed: Float, color: Color, pencil: Color) {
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
private fun DrawScope.meadow(floor: Float, gloom: Float, light: Light, pencil: Color) {
    val one = 1.dp.toPx()
    for (i in 0 until 26) {
        val x = (i + part(i * 5)) / 26 * size.width
        val y = floor + (-10 + part(i * 17 + 3) * 34) * one
        for (d in -1..1) drawLine(pencil, Offset(x + d * 2.5f * one, y), Offset(x + d * 5f * one, y - (6 - abs(d) * 1.5f) * one), 1.4f * one, StrokeCap.Round, alpha = .55f)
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
                val a = k * 2 * PI.toFloat() / 5 - .3f
                drawCircle(petals, r, head + Offset(cos(a), sin(a)) * (r * 1.15f), alpha = if (light.dark) .75f else 1f)
            }
            drawCircle(Color(0xFFF7C948), r * .8f, head)
        }
    }
}

/** The ground ends like a torn page, and the paper of the app begins. */
private fun DrawScope.pageEdge(page: Color, pencil: Color) {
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

private fun DrawScope.rain(time: Float, drops: Int, color: Color, lean: Float) {
    val fall = 13.dp.toPx()
    val slant = (-.18f - lean * .5f) * fall
    for (i in 0 until drops) {
        val speed = 1.1f + part(i * 7) * .5f
        val way = (part(i * 13) + time * speed) % 1f
        val x = part(i * 31 + 2) * (size.width + 40.dp.toPx()) - 20.dp.toPx() + slant * way * 12
        drawLine(color, Offset(x, way * size.height), Offset(x + slant, way * size.height + fall), 1.6f.dp.toPx(), StrokeCap.Round)
    }
}

/** A fixed random number from 0 to 1. */
private fun part(i: Int): Float {
    val v = sin(i * 127.1 + 311.7) * 43758.5453
    return (v - kotlin.math.floor(v)).toFloat()
}
