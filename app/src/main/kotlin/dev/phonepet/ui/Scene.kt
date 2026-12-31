package dev.phonepet.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.phonepet.bunny.Mood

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
internal class Light(sky: Long, low: Long, far: Long, near: Long, val dark: Boolean = false) {
    val sky = Color(sky)
    /** The sky just above the hills. */
    val low = Color(low)
    /** The hill at the back, and the one the pet stands on. */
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

private val CLOUD_SIZE = floatArrayOf(1f, .72f, .85f, 1.15f)
private val CLOUD_START = floatArrayOf(.24f, .78f, .5f, .02f)
private val CLOUD_HEIGHT = floatArrayOf(.16f, .30f, .12f, .24f)

/**
 * Where the pet lives: hills under the sky of this hour. The weather is the pet's health.
 * The parts themselves are drawn in Scenery.kt.
 *
 * Each part is drawn once and kept as a picture, so a frame only moves them.
 * @param floor how far down the pet stands
 * @param page the colour of the page that begins under the meadow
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
    val clouds = if (gloom > .5f) 4 else if (gloom > 0f) 3 else 2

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
        // Wider than the screen, because it moves when the phone leans. What is nearer moves further.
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
        for (i in 0 until clouds) {
            val size = CLOUD_SIZE[i]
            Canvas(
                Modifier.requiredWidth(150.dp * size).height(70.dp * size).graphicsLayer {
                    // From one side to the other, and then again from the start.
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
            val water = if (light.dark) Color(0x99AFC0EE) else Color(0x995B6F9E)
            Canvas(Modifier.fillMaxWidth().height(floor)) { rain(time, drops, water, lean) }
        }
        Canvas(moving(18.dp)) {
            hill(floor.toPx() * .925f, 9.dp.toPx(), 1.1f, .3f, near, pencil)
            meadow(floor.toPx(), gloom, light, pencil)
            pageEdge(page, pencil)
        }
    }
}
