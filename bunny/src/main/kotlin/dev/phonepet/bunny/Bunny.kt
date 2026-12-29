package dev.phonepet.bunny

import dev.phonepet.pets.Ears
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/*
 * The bunny's body: springs for the shape, and a physical chain for each ear.
 * Units are drawing units: the bunny is about 250 tall without ears, y points down, and the floor is y = 0.
 * The numbers are a direct port of the shared bunny.js, so change them there first.
 */

enum class Mouth { CAT, FLAT, WOBBLE, SMALL, YAWN }

/** Rest pose for each mood. Ear angle: 0 is straight up, positive falls outwards. */
enum class Mood(
    internal val height: Double,
    internal val earL: Double, internal val earR: Double,
    internal val bendL: Double, internal val bendR: Double,
    internal val lid: Double,
    internal val melt: Double,
    internal val mouth: Mouth,
    internal val breathDepth: Double, internal val breathSpeed: Double,
) {
    HEALTHY(1.0, .16, .10, .02, .13, .0, .0, Mouth.CAT, .012, 3.2),
    TIRED(.96, .7, 1.0, .2, .3, .52, .12, Mouth.FLAT, .018, 2.0),
    SICK(.94, 1.55, 1.75, .3, .27, .22, .2, Mouth.WOBBLE, .016, 2.6),
    VERY_SICK(.86, 1.75, 1.85, .17, .14, .72, .95, Mouth.FLAT, .03, 1.5),
    SLEEPING(.88, 1.65, 1.8, .27, .24, 1.0, .4, Mouth.SMALL, .035, 1.35),
}

/** A value that is pulled towards [to] and overshoots a little. */
class Spring internal constructor(private val stiffness: Double, private val damping: Double, start: Double = 0.0) {
    var v = start
        internal set
    var vel = 0.0
        internal set
    internal var to = start

    internal fun tick(dt: Double) {
        vel += (stiffness * (to - v) - damping * vel) * dt
        v += vel * dt
    }
}

/** One ear: [JOINTS] joints that swing when the head moves. Side is -1 for left, 1 for right. */
class Ear internal constructor(val side: Int) {
    val angle = DoubleArray(JOINTS)
    internal val speed = DoubleArray(JOINTS)
    internal var placed = false
    internal val root = DoubleArray(2)
    internal val rootSpeed = DoubleArray(2)

    companion object {
        const val JOINTS = 6
        internal const val PIECE = 27.0
    }
}

/** A puff of dust or a sneeze line. */
class Bit internal constructor(
    val dust: Boolean, var x: Double, var y: Double, var vx: Double, var vy: Double,
    val radius: Double, val life: Double,
) {
    var t = 0.0
}

/** The body of every pet, not only the bunny. @param calm no idle movements, for people who turned animations off */
class Bunny(
    mood: Mood,
    var calm: Boolean = false,
    /** Other animals have shorter ears that fall less. */
    private val earShape: Ears = NORMAL_EARS,
    private val random: () -> Double = Random.Default::nextDouble,
) {
    var t = 0.0
        private set
    /** Height above the floor. 0 is standing, negative is in the air. */
    var py = 0.0
        private set
    private var vy = 0.0
    var inAir = false
        private set

    val sy = Spring(260.0, 13.0, 1.0)
    val lean = Spring(120.0, 10.0)
    val rot = Spring(190.0, 16.0)
    val px = Spring(90.0, 15.0)
    val melt = Spring(40.0, 11.0)
    val lid = Spring(420.0, 34.0)
    val lookX = Spring(70.0, 14.0)
    val lookY = Spring(70.0, 14.0)
    val open = Spring(300.0, 22.0)
    val pawLx = Spring(220.0, 18.0, -31.0)
    val pawLy = Spring(220.0, 18.0, -24.0)
    val pawRx = Spring(220.0, 18.0, 33.0)
    val pawRy = Spring(220.0, 18.0, -24.0)
    val foot = Spring(260.0, 16.0)
    val earL = Spring(60.0, 11.0)
    val earR = Spring(60.0, 11.0)
    val bendL = Spring(60.0, 11.0)
    val bendR = Spring(60.0, 11.0)
    val squint = Spring(260.0, 24.0)
    /** How far the blanket or ice bag has arrived, 0 to 1. */
    val prop = Spring(120.0, 12.0)
    private val springs = arrayOf(
        sy, lean, rot, px, melt, lid, lookX, lookY, open, pawLx, pawLy, pawRx, pawRy, foot,
        earL, earR, bendL, bendR, squint, prop,
    )

    val ears = arrayOf(Ear(-1), Ear(1))
    val bits = ArrayList<Bit>()

    var mood = mood
        private set
    var mouth = mood.mouth
        internal set
    var blink = 0.0
        internal set
    internal var blinkAt = 1.5
    /** Size of the sleeping nose bubble, 0 to 1. */
    var bubble = 0.0
        private set
    internal var twitch = 0.0
    internal var hopSide = 1

    /** The movement being played now, if any. */
    var move: Move? = null
        private set
    private var moveTime = 0.0
    private var moveBefore = 0.0
    internal var nextIdle = 1.6

    private var held = false
    private var heldX = 0.0
    private var heldY = 0.0
    private var gazing = false
    private var gazeX = 0.0
    private var gazeY = 0.0

    private val spot = DoubleArray(2)

    init {
        rest()
        for (s in arrayOf(sy, melt, lid, earL, earR, bendL, bendR)) s.v = s.to
        prop.v = 1.0
        prop.to = 1.0
        for (e in ears) for (i in 0 until Ear.JOINTS) e.angle[i] = earTarget(e, i)
    }

    /** Changes mood with a movement. Getting well again is worth a happy jump. */
    fun changeMood(to: Mood) {
        if (to == mood) return
        val worse = to.melt > mood.melt
        mood = to
        move = null
        rest()
        nextIdle = t + 1.6
        bubble = 0.0
        prop.v = 0.0
        prop.to = 1.0
        sy.vel += if (worse) -2.6 else 3.0
        if (to == Mood.HEALTHY && !calm) play(Move.BINKY)
    }

    internal fun paws(lx: Double = -31.0, ly: Double = -24.0, rx: Double = 33.0, ry: Double = -24.0) {
        pawLx.to = lx
        pawLy.to = ly
        pawRx.to = rx
        pawRy.to = ry
    }

    internal fun rest() {
        sy.to = mood.height
        melt.to = mood.melt
        lid.to = mood.lid
        earL.to = mood.earL
        earR.to = mood.earR
        bendL.to = mood.bendL
        bendR.to = mood.bendR
        for (s in arrayOf(lean, rot, px, open, foot, squint, lookX, lookY)) s.to = 0.0
        mouth = mood.mouth
        paws()
    }

    internal fun jump(speed: Double) {
        vy = -speed
        inAir = true
    }

    fun play(next: Move) {
        rest()
        move = next
        moveTime = 0.0
        moveBefore = 0.0
    }

    /** A tap. */
    fun poke() = play(
        when (mood) {
            Mood.SLEEPING -> Move.STIR
            Mood.VERY_SICK -> Move.PEEK
            else -> Move.BOOP
        },
    )

    /** Grab the bunny and pull it this far. */
    fun pull(dx: Double, dy: Double) {
        held = true
        heldX = dx.coerceIn(-190.0, 190.0)
        heldY = dy.coerceIn(-190.0, 120.0)
        move = null
    }

    fun letGo() {
        if (!held) return
        held = false
        rest()
        if (heldY < -90 && mood.melt < .3) jump(260.0)
        nextIdle = t + 2
    }

    /** Look at a point in drawing units. */
    fun lookAt(x: Double, y: Double) {
        gazing = true
        gazeX = (x / 230).coerceIn(-1.0, 1.0)
        gazeY = ((y + 130) / 230).coerceIn(-1.0, 1.0)
    }

    fun lookAway() {
        if (!gazing) return
        gazing = false
        if (!held && move == null) {
            lookX.to = 0.0
            lookY.to = 0.0
        }
    }

    internal fun random() = random.invoke()

    /** True once, in the moment the movement passes [q] seconds. */
    internal fun at(q: Double) = moveBefore <= q && moveTime > q

    private fun earTarget(e: Ear, i: Int) =
        e.side * earShape.droop * (if (e.side < 0) earL.v + bendL.v * i else earR.v + bendR.v * i)

    /** Moves time on. Long gaps are cut short so nothing flies apart after a pause. */
    fun step(seconds: Double) {
        val dt = min(seconds, .05)
        if (dt <= 0) return
        val n = max(1, ceil(dt * 240).toInt())
        repeat(n) { tick(dt / n) }
    }

    private fun tick(dt: Double) {
        t += dt
        val playing = move
        if (held) {
            sy.to = (1 - heldY / 260).coerceIn(.55, 1.72)
            lean.to = heldX / 230
            squint.to = (hypot(heldX, heldY) / 130).coerceIn(0.0, 1.0)
            open.to = if (heldY < -110) .5 else .0
        } else if (playing != null) {
            moveBefore = moveTime
            moveTime += dt
            if (!playing.run(this, moveTime)) {
                move = null
                rest()
                nextIdle = t + 1.4 + random() * 2.6
            }
        } else if (!calm && t > nextIdle) {
            val choices = Move.idle(mood)
            play(choices[floor(random() * choices.size).toInt()])
        }
        if (!held && move == null && gazing) {
            lookX.to = gazeX
            lookY.to = gazeY
        }
        for (s in springs) s.tick(dt)
        if (inAir) {
            vy += 3000 * dt
            py += vy * dt
            if (py >= 0) {
                py = 0.0
                inAir = false
                sy.vel -= vy * .0062
                puff()
                vy = 0.0
            }
        }
        for (e in ears) swing(e, dt)
        blink = max(0.0, blink - dt * 7.5)
        if (t > blinkAt) {
            blink = 1.0
            blinkAt = t + if (random() < .2) .28 else 1.8 + random() * 3.4
        }
        bubble = if (mood == Mood.SLEEPING && move == null && !held) {
            val p = (t % 4.6) / 4.6
            if (p < .8) .25 + .75 * abs(sin(t * 1.35)) * (.4 + p) else max(0.0, bubble - dt * 9)
        } else {
            0.0
        }
        if (bits.isNotEmpty()) {
            for (b in bits) {
                b.t += dt
                b.x += b.vx * dt
                b.y += b.vy * dt
                b.vx *= 1 - 2 * dt
            }
            bits.removeAll { it.t >= it.life }
        }
    }

    /** An ear is a chain of springs, dragged about by however the head moves. */
    private fun swing(e: Ear, dt: Double) {
        earRoot(e.side, spot)
        if (e.placed) {
            val speedX = (spot[0] - e.root[0]) / dt
            val speedY = (spot[1] - e.root[1]) / dt
            val ax = ((speedX - e.rootSpeed[0]) / dt).coerceIn(-9000.0, 9000.0)
            val ay = ((speedY - e.rootSpeed[1]) / dt).coerceIn(-9000.0, 9000.0)
            e.rootSpeed[0] = speedX
            e.rootSpeed[1] = speedY
            val a = e.angle
            val w = e.speed
            for (i in a.indices) {
                val stiff = 330 * (1 - i * .1)
                val drive = (-ax * cos(a[i]) - ay * sin(a[i])) * (.011 + i * .0035)
                val follow = if (i > 0) a[i - 1] - a[i] + earTarget(e, i) - earTarget(e, i - 1) else 0.0
                w[i] += (stiff * (earTarget(e, i) - a[i]) + 260 * follow - (15 - i) * w[i] + drive * 4) * dt
            }
            for (i in a.indices) {
                val wanted = a[i] + w[i] * dt
                a[i] = wanted.coerceIn(-3.5, 3.5)
                if (a[i] != wanted) w[i] = 0.0
                if (i > 0) {
                    val rest = earTarget(e, i) - earTarget(e, i - 1)
                    val off = a[i] - a[i - 1] - rest
                    if (abs(off) > MOST_KINK) {
                        a[i] = a[i - 1] + rest + sign(off) * MOST_KINK
                        w[i] = mix(w[i], w[i - 1], .5)
                    }
                }
            }
        }
        e.placed = true
        e.root[0] = spot[0]
        e.root[1] = spot[1]
    }

    private fun puff() {
        if (calm) return
        for (d in intArrayOf(-1, 1)) for (i in 0..1) {
            bits += Bit(true, d * (135.0 + i * 18), -6.0 - i * 9, d * (150.0 + i * 70), -40.0 - i * 30, 11.0 - i * 3, .42)
        }
    }

    internal fun sneezeLines() {
        face(.0, -92.0, 1.35, spot)
        for (i in 0 until 7) {
            val a = PI * (.12 + i * .127)
            bits += Bit(false, spot[0] + cos(a) * 60, spot[1] + 34 + sin(a) * 22, cos(a) * 420, sin(a) * 160, 0.0, .36)
        }
    }

    // Where things are drawn. Each writes x and y into out, so drawing a frame makes no garbage.

    /** Bends a point of the resting drawing into the current pose. */
    fun bend(x: Double, y: Double, out: DoubleArray) {
        val height = (sy.v + sin(t * mood.breathSpeed) * mood.breathDepth).coerceIn(.4, 1.9)
        val up = (-y / 250).coerceIn(-.1, 1.2)
        var bx = x * height.pow(-.62) * (1 + melt.v * .3 * (1 - up * .75))
        var by = y * height * (1 - melt.v * .36)
        bx += lean.v * 120 * max(0.0, up).pow(1.35)
        val c = cos(rot.v)
        val n = sin(rot.v)
        by -= TURN_AROUND
        out[0] = bx * c - by * n + px.v
        out[1] = bx * n + by * c + TURN_AROUND + py
    }

    /** Like [bend], for things on the face, which slide a little when the bunny looks around. */
    fun face(x: Double, y: Double, depth: Double, out: DoubleArray) =
        bend(x + lookX.v * 15 * depth, y + lookY.v * 9 * depth, out)

    private fun earRoot(side: Int, out: DoubleArray) = bend(side * earShape.x + (if (side > 0) 3.0 else 0.0), -214.0, out)

    /** The points along an ear, from the head to the tip: x in [xs], y in [ys], both of size [Ear.JOINTS] + 1. */
    fun earChain(e: Ear, xs: DoubleArray, ys: DoubleArray) {
        val piece = Ear.PIECE * earShape.length * if (e.side < 0) 1.03 else .98
        if (!e.placed) earRoot(e.side, e.root)
        xs[0] = e.root[0]
        ys[0] = e.root[1]
        val lowest = -15 + min(0.0, py)
        for (i in 0 until Ear.JOINTS) {
            xs[i + 1] = xs[i] + sin(e.angle[i]) * piece
            ys[i + 1] = min(lowest, ys[i] - cos(e.angle[i]) * piece)
        }
    }

    /** How far the nose is wiggling. */
    fun noseTwitch(): Double =
        if (calm || mood == Mood.VERY_SICK) 0.0 else max(0.0, sin(t * 1.1)) * sin(t * 21) * 2.1 + twitch

    private companion object {
        val NORMAL_EARS = Ears(length = 1.0, width = DoubleArray(Ear.JOINTS))
        const val MOST_KINK = .34
        const val TURN_AROUND = -105.0
    }
}

internal fun mix(a: Double, b: Double, t: Double) = a + (b - a) * t
