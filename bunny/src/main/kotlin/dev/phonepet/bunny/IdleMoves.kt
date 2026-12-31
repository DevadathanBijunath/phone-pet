package dev.phonepet.bunny

import kotlin.math.sin

/*
 * What the pet does by itself: hopping, yawning, sneezing and so on. The list of them all is in Move.kt.
 *
 * Each function is one movement. It is called again and again while the movement runs, and [t] is how many
 * seconds that has been. `at(.5)` is true once, half a second in, and that is where new targets are set.
 * The springs in Bunny.kt do the rest: `lean.to = .3` means "lean over to .3", and the body swings there.
 */

/** When the foot comes down in [thump], in seconds. */
private val THUMPS = doubleArrayOf(.0, .3, .6)

/** The happy twisting jump real rabbits do. */
internal fun Bunny.binky(t: Double): Boolean {
    if (at(.0)) {
        stretch.to = .66
        earLeft.to = .5
        earRight.to = .5
        lookY.to = .5
    }
    if (at(.24)) {
        stretch.to = 1.16
        jump(860.0)
        mouth = Mouth.CAT
        mouthOpen.to = 1.0
        twist.to = .5
        lean.to = .3
        paws(-66.0, -70.0, 70.0, -78.0)
    }
    if (at(.46)) {
        twist.to = -.36
        lean.to = -.35
    }
    if (at(.66)) {
        twist.to = .0
        lean.to = .0
        stretch.to = 1.0
    }
    if (at(.95)) stretch.to = .8
    if (at(1.08)) {
        stretch.to = 1.06
        jump(430.0)
        paws()
    }
    if (at(1.4)) {
        stretch.to = 1.0
        mouthOpen.to = .0
    }
    return t < 2
}

/** Two small hops: to one side and back. */
internal fun Bunny.hop(t: Double): Boolean {
    if (at(.0)) side = if (random() < .5) -1 else 1
    for (back in 0..1) {
        val start = back * .62
        val way = if (back == 1) -side else side
        if (at(start)) {
            stretch.to = .8
            lookX.to = way.toDouble()
        }
        if (at(start + .14)) {
            jump(400.0)
            stretch.to = 1.06
            shift.to = if (back == 1) .0 else side * 46.0
            lean.to = way * .14
        }
        if (at(start + .42)) {
            stretch.to = 1.0
            lean.to = .0
        }
    }
    return t < 1.6
}

internal fun Bunny.look(t: Double): Boolean {
    if (at(.0)) {
        lookX.to = -1.0
        lookY.to = -.4
        earLeft.to -= .1
        bendRight.to += .05
    }
    if (at(.9)) {
        lookX.to = 1.0
        lookY.to = -.1
        lean.to = .08
    }
    if (at(1.7)) {
        lookX.to = .2
        lean.to = .0
    }
    return t < 2.1
}

internal fun Bunny.earFlick(t: Double): Boolean {
    if (at(.0)) ears[0].speed[1] -= 26.0
    if (at(.16)) ears[0].speed[2] += 24.0
    if (at(.5)) {
        ears[1].speed[2] += 22.0
        blink = 1.0
    }
    return t < 1.1
}

/** Washes an ear with both paws. */
internal fun Bunny.groom(t: Double): Boolean {
    if (at(.0)) {
        lean.to = -.2
        earLeft.to = 1.95
        bendLeft.to = .2
        lookX.to = -1.0
        lookY.to = .5
    }
    if (at(.35)) lid.to = 1.0
    if (t > .35 && t < 2) {
        val rub = sin((t - .35) * 13) * 15
        paws(-124.0, -92 + rub, -92.0, -80 + rub)
        lookY.to = .5 + rub * .02
    }
    if (at(2.0)) {
        rest()
        lean.to = .05
    }
    return t < 2.4
}

/** Bangs one foot on the floor, like a rabbit that wants attention. */
internal fun Bunny.thump(t: Double): Boolean {
    for (i in 0..2) {
        val start = THUMPS[i]
        if (at(start)) foot.to = 1.0
        if (at(start + .13)) {
            foot.to = .0
            stretch.speed -= .5
        }
    }
    if (at(.0)) {
        lookY.to = -.2
        squint.to = .0
    }
    return t < 1.2
}

internal fun Bunny.wave(t: Double): Boolean {
    if (at(.0)) {
        lean.to = -.12
        mouthOpen.to = .7
    }
    if (t < 1.5) paws(rightX = 158 + sin(t * 16) * 13, rightY = -132.0) else paws()
    if (at(1.5)) rest()
    return t < 1.9
}

internal fun Bunny.yawn(t: Double): Boolean {
    if (at(.0)) {
        mouth = Mouth.YAWN
        lid.to = .8
        stretch.to = 1.02
    }
    if (at(.4)) {
        mouthOpen.to = 1.15
        lid.to = 1.0
        stretch.to = 1.14
        earLeft.to += .5
        earRight.to += .4
        paws(rightX = 24.0, rightY = -74.0)
    }
    if (at(1.6)) {
        rest()
        stretch.to = .88
    }
    if (at(1.8)) rest()
    return t < 2.3
}

/** Dozes off and catches itself. */
internal fun Bunny.nod(t: Double): Boolean {
    if (t < 1.7) {
        lid.to = mix(.55, 1.0, (t / 1.2).coerceIn(.0, 1.0))
        lean.to = .3 * (t / 1.7).coerceIn(.0, 1.0)
        lookY.to = 1.3 * (t / 1.7).coerceIn(.0, 1.0)
    }
    if (at(1.75)) {
        rest()
        stretch.speed += 4.0
        lid.to = .0
        ears[0].speed[3] -= 15.0
        ears[1].speed[3] += 15.0
    }
    if (at(2.5)) lookX.to = -.8
    if (at(3.0)) {
        lookX.to = .0
        lid.to = .52
    }
    return t < 3.4
}

internal fun Bunny.sneeze(t: Double): Boolean {
    if (at(.0)) {
        lookY.to = -.8
        stretch.to = 1.04
        lid.to = .5
    }
    if (at(.45)) stretch.to = 1.0
    if (at(.7)) {
        stretch.to = 1.16
        lookY.to = -1.5
        mouthOpen.to = .5
        lid.to = 1.0
        lean.to = -.12
    }
    if (at(1.1)) {
        stretch.to = .62
        squint.to = 1.0
        mouthOpen.to = .3
        lookY.to = 1.6
        lean.to = .18
        sneezeLines()
    }
    if (at(1.28)) {
        rest()
        stretch.to = 1.02
        twitch = 2.0
    }
    if (at(1.8)) {
        rest()
        twitch = .0
        lid.to = .5
    }
    return t < 2.4
}

internal fun Bunny.shiver(t: Double): Boolean {
    shift.to = if (t < 1.1) sin(t * 62) * 5 else .0
    squint.to = if (t < 1.1) .7 else .0
    return t < 1.4
}

/** Opens its eyes for a moment to see who is there. */
internal fun Bunny.peek(t: Double): Boolean {
    if (at(.0)) {
        lid.to = .15
        lookY.to = -.6
        stretch.to = .95
        earLeft.to -= .25
    }
    if (at(.8)) lookX.to = .7
    if (at(1.5)) {
        rest()
        stretch.speed -= 1.2
    }
    return t < 2
}

internal fun Bunny.sigh(t: Double): Boolean {
    if (at(.0)) stretch.to = 1.02
    if (at(.8)) {
        stretch.to = .78
        mouthOpen.to = .25
    }
    if (at(1.5)) rest()
    return t < 2.2
}

/** Moves a little in its sleep. */
internal fun Bunny.stir(t: Double): Boolean {
    if (at(.0)) {
        stretch.speed += 1.6
        ears[0].speed[2] -= 20.0
    }
    if (at(.3)) lookX.to = -.7
    if (at(1.1)) lookX.to = .0
    return t < 1.6
}

/** Runs in its dream: one foot twitches. */
internal fun Bunny.dream(t: Double): Boolean {
    for (i in 0..2) {
        val start = i * .22
        if (at(start)) foot.to = .5 else if (at(start + .11)) foot.to = .0
    }
    if (at(.3)) ears[1].speed[3] += 16.0
    return t < 1.2
}
