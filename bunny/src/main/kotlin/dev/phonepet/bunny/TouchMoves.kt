package dev.phonepet.bunny

import kotlin.math.sin

/* What the pet does when you touch it, never by itself. They work like the ones in IdleMoves.kt. */

/** A tap: it squashes, and hops when it is well. */
internal fun Bunny.boop(t: Double): Boolean {
    val well = mood == Mood.HEALTHY
    if (at(.0)) {
        stretch.to = .74
        squint.to = 1.0
        earLeft.to += .35
        earRight.to += .35
    }
    if (at(.2)) {
        stretch.to = 1.1
        jump(if (well) 420.0 else 170.0)
    }
    if (at(.42)) {
        rest()
        stretch.to = 1.0
        mouthOpen.to = if (well) .7 else .0
    }
    if (at(1.0)) rest()
    return t < 1.3
}

/** Someone touched its ear. */
internal fun Bunny.flinch(t: Double): Boolean {
    val ear = ears[if (side < 0) 0 else 1]
    if (at(.0)) {
        ear.speed[1] += side * 30.0
        lean.to = -side * .2
        lookX.to = side * 1.0
        lookY.to = -1.0
        blink = 1.0
        stretch.to = .92
    }
    if (at(.22)) ear.speed[2] -= side * 32.0
    if (at(.75)) rest()
    return t < 1.1
}

/** Ticklish tummy. */
internal fun Bunny.giggle(t: Double): Boolean {
    if (t < 1.1) {
        squint.to = 1.0
        mouthOpen.to = .55 + sin(t * 26) * .25
        stretch.to = .98 + sin(t * 26) * .07
        lean.to = sin(t * 13) * .11
        paws(-22.0, -58 + sin(t * 26) * 5, 24.0, -58 - sin(t * 26) * 5)
    }
    if (at(1.1)) rest()
    return t < 1.5
}

/** Ticklish feet. */
internal fun Bunny.ticklishFoot(t: Double): Boolean {
    if (at(.0)) {
        jump(310.0)
        lean.to = -side * .16
    }
    if (t < .9) {
        foot.to = .5 + sin(t * 34) * .5
        mouthOpen.to = .7
        squint.to = if (t < .3) 1.0 else .0
    }
    if (at(.9)) rest()
    return t < 1.2
}

/** Enough poking. */
internal fun Bunny.huff(t: Double): Boolean {
    if (at(.0)) {
        mouth = Mouth.FLAT
        stretch.to = .84
        lookX.to = -side * 1.3
        lookY.to = -.5
        lid.to = .5
        earLeft.to += .5
        earRight.to += .5
        lean.to = -side * .12
    }
    if (at(.5)) stretch.to = 1.05
    if (at(.8)) stretch.to = .9
    return t < 2.2
}

/** Eats, with crumbs, and thanks you with hearts. */
internal fun Bunny.munch(t: Double): Boolean {
    if (t < 1.5) {
        mouthOpen.to = if (sin(t * 21) > 0) .6 else .0
        lookY.to = .4
        stretch.to = 1 + sin(t * 21) * .03
    }
    if (at(.1) || at(.4) || at(.7) || at(1.0) || at(1.3)) crumbs()
    if (at(1.5)) {
        rest()
        stretch.speed += 3.5
        hearts(3)
    }
    return t < 2.1
}
