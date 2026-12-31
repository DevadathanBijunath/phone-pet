package dev.phonepet.bunny

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/* The little things that fly off the pet, and how each kind is made. */

enum class BitKind { DUST, SNEEZE, HEART, CRUMB }

/** A puff of dust, a sneeze line, a little heart or a crumb. */
class Bit internal constructor(
    val kind: BitKind,
    var x: Double,
    var y: Double,
    var speedX: Double,
    var speedY: Double,
    val radius: Double,
    /** Seconds until it is gone. */
    val life: Double,
) {
    var age = 0.0

    internal fun step(dt: Double) {
        age += dt
        x += speedX * dt
        y += speedY * dt
        speedX *= 1 - 2 * dt
    }
}

/** Dust on both sides, where the pet lands. */
internal fun Bunny.dust() {
    if (calm) return
    for (side in intArrayOf(-1, 1)) for (i in 0..1) {
        bits += Bit(
            BitKind.DUST,
            x = side * (135.0 + i * 18),
            y = -6.0 - i * 9,
            speedX = side * (150.0 + i * 70),
            speedY = -40.0 - i * 30,
            radius = 11.0 - i * 3,
            life = .42,
        )
    }
}

internal fun Bunny.crumbs() {
    if (calm) return
    face(.0, -72.0, FRONT_OF_FACE, spot)
    for (i in 0..2) {
        bits += Bit(
            BitKind.CRUMB,
            x = spot[0],
            y = spot[1],
            speedX = (random() - .5) * 190,
            speedY = 60 + random() * 70,
            radius = 4 + random() * 3,
            life = .55,
        )
    }
}

/** Hearts for food. */
internal fun Bunny.hearts(n: Int) {
    if (calm) return
    repeat(n) { heart(reach = 60, y = -225.0, drift = 60) }
}

/** One heart, somewhere above the head. */
internal fun Bunny.heart(reach: Int, y: Double, drift: Int) {
    bits += Bit(
        BitKind.HEART,
        x = -reach + random() * (reach * 2),
        y = y,
        speedX = (random() - .5) * drift,
        speedY = -95.0,
        radius = 11 + random() * 6,
        life = 1.3,
    )
}

/** Seven short lines that fly out of the nose. */
internal fun Bunny.sneezeLines() {
    cue(Sound.SNEEZE)
    face(.0, -92.0, FRONT_OF_FACE, spot)
    for (i in 0 until 7) {
        val angle = PI * (.12 + i * .127)
        bits += Bit(
            BitKind.SNEEZE,
            x = spot[0] + cos(angle) * 60,
            y = spot[1] + 34 + sin(angle) * 22,
            speedX = cos(angle) * 420,
            speedY = sin(angle) * 160,
            radius = 0.0,
            life = .36,
        )
    }
}

/** How much the nose and mouth slide when the pet looks around. See [Bunny.face]. */
private const val FRONT_OF_FACE = 1.35
