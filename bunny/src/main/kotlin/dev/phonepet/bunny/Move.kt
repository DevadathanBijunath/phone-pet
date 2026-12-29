package dev.phonepet.bunny

import kotlin.math.sin

/** Everything the bunny can do. Each runs every tick with its own time, and returns false when finished. */
enum class Move(internal val run: Bunny.(t: Double) -> Boolean) {
    /** The happy twisting jump real rabbits do. */
    BINKY({ t ->
        if (at(.0)) { sy.to = .66; earL.to = .5; earR.to = .5; lookY.to = .5 }
        if (at(.24)) {
            sy.to = 1.16; jump(860.0); mouth = Mouth.CAT; open.to = 1.0; rot.to = .5; lean.to = .3
            paws(-66.0, -70.0, 70.0, -78.0)
        }
        if (at(.46)) { rot.to = -.36; lean.to = -.35 }
        if (at(.66)) { rot.to = .0; lean.to = .0; sy.to = 1.0 }
        if (at(.95)) sy.to = .8
        if (at(1.08)) { sy.to = 1.06; jump(430.0); paws() }
        if (at(1.4)) { sy.to = 1.0; open.to = .0 }
        t < 2
    }),
    HOP({ t ->
        if (at(.0)) hopSide = if (random() < .5) -1 else 1
        for (back in 0..1) {
            val q = back * .62
            val side = if (back == 1) -hopSide else hopSide
            if (at(q)) { sy.to = .8; lookX.to = side.toDouble() }
            if (at(q + .14)) { jump(400.0); sy.to = 1.06; px.to = if (back == 1) .0 else hopSide * 46.0; lean.to = side * .14 }
            if (at(q + .42)) { sy.to = 1.0; lean.to = .0 }
        }
        t < 1.6
    }),
    LOOK({ t ->
        if (at(.0)) { lookX.to = -1.0; lookY.to = -.4; earL.to -= .1; bendR.to += .05 }
        if (at(.9)) { lookX.to = 1.0; lookY.to = -.1; lean.to = .08 }
        if (at(1.7)) { lookX.to = .2; lean.to = .0 }
        t < 2.1
    }),
    EAR_FLICK({ t ->
        if (at(.0)) ears[0].speed[1] -= 26.0
        if (at(.16)) ears[0].speed[2] += 24.0
        if (at(.5)) { ears[1].speed[2] += 22.0; blink = 1.0 }
        t < 1.1
    }),
    /** Washes an ear with both paws. */
    GROOM({ t ->
        if (at(.0)) { lean.to = -.2; earL.to = 1.95; bendL.to = .2; lookX.to = -1.0; lookY.to = .5 }
        if (at(.35)) lid.to = 1.0
        if (t > .35 && t < 2) {
            val k = sin((t - .35) * 13) * 15
            paws(-124.0, -92 + k, -92.0, -80 + k)
            lookY.to = .5 + k * .02
        }
        if (at(2.0)) { rest(); lean.to = .05 }
        t < 2.4
    }),
    THUMP({ t ->
        for (i in 0..2) {
            val q = THUMPS[i]
            if (at(q)) foot.to = 1.0
            if (at(q + .13)) { foot.to = .0; sy.vel -= .5 }
        }
        if (at(.0)) { lookY.to = -.2; squint.to = .0 }
        t < 1.2
    }),
    BOOP({ t ->
        val well = mood == Mood.HEALTHY
        if (at(.0)) { sy.to = .74; squint.to = 1.0; earL.to += .35; earR.to += .35 }
        if (at(.2)) { sy.to = 1.1; jump(if (well) 420.0 else 170.0) }
        if (at(.42)) { rest(); sy.to = 1.0; open.to = if (well) .7 else .0 }
        if (at(1.0)) rest()
        t < 1.3
    }),
    WAVE({ t ->
        if (at(.0)) { lean.to = -.12; open.to = .7 }
        if (t < 1.5) paws(rx = 158 + sin(t * 16) * 13, ry = -132.0) else paws()
        if (at(1.5)) rest()
        t < 1.9
    }),
    YAWN({ t ->
        if (at(.0)) { mouth = Mouth.YAWN; lid.to = .8; sy.to = 1.02 }
        if (at(.4)) {
            open.to = 1.15; lid.to = 1.0; sy.to = 1.14; earL.to += .5; earR.to += .4
            paws(rx = 24.0, ry = -74.0)
        }
        if (at(1.6)) { rest(); sy.to = .88 }
        if (at(1.8)) rest()
        t < 2.3
    }),
    /** Dozes off and catches itself. */
    NOD({ t ->
        if (t < 1.7) {
            lid.to = mix(.55, 1.0, (t / 1.2).coerceIn(.0, 1.0))
            lean.to = .3 * (t / 1.7).coerceIn(.0, 1.0)
            lookY.to = 1.3 * (t / 1.7).coerceIn(.0, 1.0)
        }
        if (at(1.75)) { rest(); sy.vel += 4.0; lid.to = .0; ears[0].speed[3] -= 15.0; ears[1].speed[3] += 15.0 }
        if (at(2.5)) lookX.to = -.8
        if (at(3.0)) { lookX.to = .0; lid.to = .52 }
        t < 3.4
    }),
    SNEEZE({ t ->
        if (at(.0)) { lookY.to = -.8; sy.to = 1.04; lid.to = .5 }
        if (at(.45)) sy.to = 1.0
        if (at(.7)) { sy.to = 1.16; lookY.to = -1.5; open.to = .5; lid.to = 1.0; lean.to = -.12 }
        if (at(1.1)) { sy.to = .62; squint.to = 1.0; open.to = .3; lookY.to = 1.6; lean.to = .18; sneezeLines() }
        if (at(1.28)) { rest(); sy.to = 1.02; twitch = 2.0 }
        if (at(1.8)) { rest(); twitch = .0; lid.to = .5 }
        t < 2.4
    }),
    SHIVER({ t ->
        px.to = if (t < 1.1) sin(t * 62) * 5 else .0
        squint.to = if (t < 1.1) .7 else .0
        t < 1.4
    }),
    PEEK({ t ->
        if (at(.0)) { lid.to = .15; lookY.to = -.6; sy.to = .95; earL.to -= .25 }
        if (at(.8)) lookX.to = .7
        if (at(1.5)) { rest(); sy.vel -= 1.2 }
        t < 2
    }),
    SIGH({ t ->
        if (at(.0)) sy.to = 1.02
        if (at(.8)) { sy.to = .78; open.to = .25 }
        if (at(1.5)) rest()
        t < 2.2
    }),
    STIR({ t ->
        if (at(.0)) { sy.vel += 1.6; ears[0].speed[2] -= 20.0 }
        if (at(.3)) lookX.to = -.7
        if (at(1.1)) lookX.to = .0
        t < 1.6
    }),
    DREAM({ t ->
        for (i in 0..2) {
            val q = i * .22
            if (at(q)) foot.to = .5 else if (at(q + .11)) foot.to = .0
        }
        if (at(.3)) ears[1].speed[3] += 16.0
        t < 1.2
    }),

    // What it does when you touch it, never by itself.

    /** Someone touched its ear. */
    FLINCH({ t ->
        val ear = ears[if (hopSide < 0) 0 else 1]
        if (at(.0)) {
            ear.speed[1] += hopSide * 30.0
            lean.to = -hopSide * .2; lookX.to = hopSide * 1.0; lookY.to = -1.0; blink = 1.0; sy.to = .92
        }
        if (at(.22)) ear.speed[2] -= hopSide * 32.0
        if (at(.75)) rest()
        t < 1.1
    }),
    /** Ticklish tummy. */
    GIGGLE({ t ->
        if (t < 1.1) {
            squint.to = 1.0; open.to = .55 + sin(t * 26) * .25
            sy.to = .98 + sin(t * 26) * .07; lean.to = sin(t * 13) * .11
            paws(-22.0, -58 + sin(t * 26) * 5, 24.0, -58 - sin(t * 26) * 5)
        }
        if (at(1.1)) rest()
        t < 1.5
    }),
    /** Ticklish feet. */
    FOOT({ t ->
        if (at(.0)) { jump(310.0); lean.to = -hopSide * .16 }
        if (t < .9) { foot.to = .5 + sin(t * 34) * .5; open.to = .7; squint.to = if (t < .3) 1.0 else .0 }
        if (at(.9)) rest()
        t < 1.2
    }),
    /** Enough poking. */
    HUFF({ t ->
        if (at(.0)) {
            mouth = Mouth.FLAT; sy.to = .84; lookX.to = -hopSide * 1.3; lookY.to = -.5; lid.to = .5
            earL.to += .5; earR.to += .5; lean.to = -hopSide * .12
        }
        if (at(.5)) { sy.to = 1.05 }
        if (at(.8)) { sy.to = .9 }
        t < 2.2
    }),
    MUNCH({ t ->
        if (t < 1.5) { open.to = if (sin(t * 21) > 0) .6 else .0; lookY.to = .4; sy.to = 1 + sin(t * 21) * .03 }
        if (at(.1) || at(.4) || at(.7) || at(1.0) || at(1.3)) crumbs()
        if (at(1.5)) { rest(); sy.vel += 3.5; hearts(3) }
        t < 2.1
    });

    companion object {
        private val HEALTHY = arrayOf(LOOK, EAR_FLICK, GROOM, HOP, BINKY, THUMP, WAVE)
        private val TIRED = arrayOf(YAWN, NOD, NOD, EAR_FLICK)
        private val SICK = arrayOf(SNEEZE, SHIVER, LOOK)
        private val VERY_SICK = arrayOf(SIGH, PEEK)
        private val SLEEPING = arrayOf(DREAM, STIR)

        /** What the bunny does by itself when nobody touches it. */
        internal fun idle(mood: Mood) = when (mood) {
            Mood.HEALTHY -> HEALTHY
            Mood.TIRED -> TIRED
            Mood.SICK -> SICK
            Mood.VERY_SICK -> VERY_SICK
            Mood.SLEEPING -> SLEEPING
        }
    }
}

private val THUMPS = doubleArrayOf(.0, .3, .6)
