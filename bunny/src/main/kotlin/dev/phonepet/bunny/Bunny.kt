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
import kotlin.math.round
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

enum class BitKind { DUST, SNEEZE, HEART, CRUMB }

/** The noises it makes. The app decides how they sound. */
enum class Sound { SQUEAK, GIGGLE, BOING, SNEEZE, MUNCH, WHEE, BUMP, HUFF, PURR }

/** A puff of dust, a sneeze line, a little heart or a crumb. */
class Bit internal constructor(
    val kind: BitKind, var x: Double, var y: Double, var vx: Double, var vy: Double,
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
    /** How much it enjoys being stroked, 0 to 1. */
    val joy = Spring(140.0, 20.0)
    private val springs = arrayOf(
        sy, lean, rot, px, melt, lid, lookX, lookY, open, pawLx, pawLy, pawRx, pawRy, foot,
        earL, earR, bendL, bendR, squint, prop, joy,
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

    // Being carried, thrown and tipped about. This moves and turns the finished drawing as a whole.

    /** How far it can go to each side. 0 keeps it in its place, and then it can only be stretched. */
    var room = 0.0
        set(value) {
            field = value
            x = x.coerceIn(-value, value)
        }
    /** How high it can fly. */
    var ceiling = 300.0
    /** Where it is, from the middle. */
    var x = 0.0
        private set
    /** How far it has turned over, in radians. */
    var turn = 0.0
        private set
    /** How far the phone leans to a side: 0 is upright, 1 is on its side. */
    var tilt = 0.0
    var carried = false
        private set
    private var vx = 0.0
    private var vxBefore = 0.0
    private var spin = 0.0
    private var fromX = 0.0
    private var thrown = false
    private var spun = 0.0
    /** Seconds until its head stops spinning. */
    var dizzy = 0.0
        private set
    private var strokedUntil = -1.0
    private var nextHeart = 0.0
    private var nextHop = 0.0
    private var bumpWaiting = 0.0
    private var soundWaiting: Sound? = null

    /** The place it hops back to, or towards a toy. */
    internal var homeX = 0.0
    private var pokes = 0
    private var lastPoke = -9.0

    /** Someone is talking to it: ears up and still. */
    var listening = false
        set(value) {
            if (field == value) return
            field = value
            move = null
            rest()
            if (value) {
                earL.to = min(earL.to, .06)
                earR.to = min(earR.to, .06)
                bendL.to = 0.0
                bendR.to = 0.0
                lookY.to = -.4
                lean.to = .1
                sy.to = mood.height * 1.05
            }
        }

    /** How loud it is talking now, 0 to 1, or null when it is not. */
    var voice: Double? = null
        set(value) {
            if (field != null && value == null) rest()
            if (field == null && value != null) move = null
            field = value
        }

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
        for (s in arrayOf(lean, rot, px, open, foot, squint, lookX, lookY, joy)) s.to = 0.0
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

    /** A tap on one place. The nose, the tummy, the ears and the feet all feel different. */
    fun touch(atX: Double, atY: Double) {
        if (inAir || carried || dizzy > 0) return
        pokes = if (t - lastPoke < 1.3) pokes + 1 else 1
        lastPoke = t
        if (mood == Mood.SLEEPING) return poke()
        if (pokes >= 9 && !calm) {
            pokes = 0
            move = null
            rest()
            dizzy = 2.4
            cue(Sound.WHEE)
            return
        }
        val from = atX - x - px.v
        val high = (atY - py) / (sy.v * (1 - melt.v * .36))
        val (next, sound) = when {
            pokes >= 5 -> Move.HUFF to Sound.HUFF
            high < -215 -> Move.FLINCH to Sound.SQUEAK
            high in -120.0..-68.0 && abs(from) < 28 -> Move.SNEEZE to null
            high > -36 && abs(from) > 48 -> Move.FOOT to Sound.GIGGLE
            high > -72 && abs(from) < 95 -> Move.GIGGLE to Sound.GIGGLE
            else -> Move.BOOP to Sound.SQUEAK
        }
        play(next)
        hopSide = if (from < 0) -1 else 1
        if (sound != null) cue(sound)
    }

    /** It got something to eat. */
    internal fun eat() {
        play(Move.MUNCH)
        cue(Sound.MUNCH)
    }

    /** Opens its mouth for food that comes near, or closes it again. */
    internal fun wantsBite(near: Boolean) {
        if (move == null && !held && !carried) open.to = if (near) .85 else .0
    }

    /** Stops it from starting something of its own while it plays. */
    internal fun busy() {
        nextIdle = max(nextIdle, t + .8)
    }

    /** Jumps up to a ball. */
    internal fun leap() {
        if (inAir || carried || held || move != null || dizzy > 0 || calm) return
        sy.vel += 2.0
        jump(430.0)
    }

    /** A ball hit it. */
    internal fun knock(hard: Double) {
        sy.vel -= hard * 3
        bump(.2 + hard * .3)
        cue(Sound.BOING)
    }

    internal val awake get() = mood != Mood.SLEEPING && dizzy <= 0

    internal fun cue(sound: Sound) {
        soundWaiting = sound
    }

    /** The noise it made since the last time this was asked, if any. */
    fun takeSound(): Sound? = soundWaiting.also { soundWaiting = null }

    /** Grab the bunny and pull it this far. Pull far enough and its feet come off the floor. */
    fun pull(dx: Double, dy: Double) {
        if (!held && !carried) fromX = x
        if (room > 0 && !carried && (dy < -LIFT || abs(dx) > LIFT)) {
            held = false
            carried = true
            thrown = false
            inAir = false
            rest()
            sy.vel += 2.0
            bump(.35)
            cue(Sound.SQUEAK)
        }
        if (carried) {
            heldX = (fromX + dx).coerceIn(-room, room)
            heldY = min(0.0, dy + LIFT * .6).coerceAtLeast(-ceiling)
            move = null
            return
        }
        held = true
        heldX = dx.coerceIn(-190.0, 190.0)
        heldY = dy.coerceIn(-190.0, 120.0)
        move = null
    }

    fun letGo() {
        if (carried) {
            carried = false
            vx = vx.coerceIn(-FASTEST, FASTEST)
            vy = vy.coerceIn(-FASTEST, FASTEST)
            fly(vx * .0065)
            return
        }
        if (!held) return
        held = false
        rest()
        if (heldY < -90 && mood.melt < .3) jump(260.0)
        nextIdle = t + 2
    }

    private fun fly(spinning: Double) {
        rest()
        thrown = true
        inAir = true
        spun = 0.0
        spin = spinning.coerceIn(-13.0, 13.0)
        open.to = .8
        paws(-70.0, -66.0, 72.0, -72.0)
        cue(Sound.WHEE)
    }

    /** The phone was shaken. */
    fun shake() {
        if (carried || held || inAir || room <= 0 || calm) return
        move = null
        vx = (random() - .5) * 1500
        vy = -1250.0
        fly(if (random() < .5) -9.0 else 9.0)
        bump(.8)
    }

    /** A finger rubbing it. [dx] is where the finger is, from where it started. */
    fun stroke(dx: Double) {
        if (carried) return
        held = false
        if (joy.to == 0.0) {
            move = null
            rest()
            nextHeart = t + .25
            cue(Sound.PURR)
        }
        strokedUntil = t + .7
        nextIdle = t + 2
        joy.to = 1.0
        lean.to = (dx / 420).coerceIn(-.22, .22)
        lookY.to = -.35
        if (mood == Mood.HEALTHY || mood == Mood.TIRED) mouth = Mouth.CAT
    }

    /** How hard it hit something since the last time this was asked, 0 to 1. For a small buzz. */
    fun takeBump(): Double = bumpWaiting.also { bumpWaiting = 0.0 }

    private fun bump(strength: Double) {
        bumpWaiting = max(bumpWaiting, strength.coerceIn(0.0, 1.0))
    }

    /** Look at a point in drawing units. */
    fun lookAt(px: Double, y: Double) {
        gazing = true
        gazeX = ((px - x) / 230).coerceIn(-1.0, 1.0)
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
        if (listening) busy()
        voice?.let {
            busy()
            open.to = it * 1.1
            sy.to = mood.height * (1 + it * .09)
        }
        if (dizzy > 0) {
            dizzy -= dt
            lean.to = sin(t * 6.5) * .17
            lookX.to = cos(t * 6.5) * .7
            nextIdle = t + 1
            if (dizzy <= 0) { dizzy = 0.0; rest() }
        }
        if (joy.to > 0 && t > strokedUntil) rest()
        if (joy.to > 0 && t > nextHeart) {
            nextHeart = t + .42
            if (!calm) bits += Bit(BitKind.HEART, -70 + random() * 140, -235.0, (random() - .5) * 50, -95.0, 11 + random() * 6, 1.3)
            bump(.12)
        }
        if (carried) {
            sy.to = (1.08 - vy * .00018).coerceIn(.8, 1.35)
            open.to = if (mood == Mood.HEALTHY) .75 else .3
            val kick = sin(t * 17) * 7
            paws(-62.0, -60 + kick, 64.0, -60 - kick)
        } else if (held) {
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
        } else if (!calm && !thrown && dizzy <= 0 && joy.to == 0.0 && t > nextIdle) {
            val choices = Move.idle(mood)
            play(choices[floor(random() * choices.size).toInt()])
        }
        if (!held && move == null && gazing) {
            lookX.to = gazeX
            lookY.to = gazeY
        }
        for (s in springs) s.tick(dt)
        if (carried) {
            carry(dt)
        } else if (inAir) {
            vy += 3000 * dt
            py += vy * dt
            if (py >= 0) land()
        }
        if (room > 0 && !carried) roam(dt)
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

    /** Follows the finger like something soft on a string, so a flick turns into a throw. */
    private fun carry(dt: Double) {
        vx += (420 * (heldX - x) - 34 * vx) * dt
        vy += (420 * (heldY - py) - 34 * vy) * dt
        x += vx * dt
        py = min(0.0, py + vy * dt)
        spin += (150 * ((vx * .0004).coerceIn(-.7, .7) - turn) - 15 * spin) * dt
        turn += spin * dt
    }

    private fun land() {
        val hard = vy
        py = 0.0
        sy.vel -= hard.coerceAtMost(1500.0) * .0062
        puff()
        if (thrown) bump(hard / 2200)
        if (thrown && hard > 620) cue(Sound.BUMP)
        if (thrown && hard > 620) {
            vy = -hard * .4
            vx *= .72
            spin *= .55
        } else {
            vy = 0.0
            inAir = false
            if (thrown) {
                thrown = false
                rest()
                nextHop = t + .9
                nextIdle = t + 1.2
                if (!calm && spun > 5) dizzy = 2.4
            }
        }
    }

    /** Rolls through the air, bumps into the sides, slides when the phone is tipped, and hops home. */
    private fun roam(dt: Double) {
        if (inAir && thrown) {
            turn += spin * dt
            spun += abs(spin) * dt
            if (py < -ceiling) {
                py = -ceiling
                vy = abs(vy) * .5
                bump(.3)
            }
        } else if (turn != 0.0 || spin != 0.0) {
            // Back on its feet, the short way round.
            val upright = round(turn / (2 * PI)) * 2 * PI
            spin += (210 * (upright - turn) - 19 * spin) * dt
            turn += spin * dt
            if (abs(turn - upright) < .004 && abs(spin) < .05) {
                turn = 0.0
                spin = 0.0
            }
        }
        val tipped = !calm && !held && abs(tilt) > .22
        if (!inAir) {
            if (tipped) {
                vx += (tilt - sign(tilt) * .16) * 2600 * dt
                nextHop = t + .8
                if (move == null && dizzy <= 0) lean.to = (-tilt * .35).coerceIn(-.3, .3)
            } else if (wasTipped && move == null) {
                lean.to = 0.0
            }
            vx -= vx * (if (tipped) 1.6 else 7.0) * dt
            if (!tipped && !held && move == null && dizzy <= 0 && joy.to == 0.0 && abs(x - homeX) > 1 && t > nextHop) goHome()
        }
        wasTipped = tipped
        x += vx * dt
        if (abs(x) > room) {
            x = sign(x) * room
            if (abs(vx) > 260) {
                bump(abs(vx) / 1800)
                sy.vel += min(abs(vx), 1600.0) * .0022
                if (inAir) spin = -spin * .6 - sign(vx) * 2
            }
            vx *= -.55
        }
    }

    private fun goHome() {
        val far = x - homeX
        if (calm || mood.melt > .15 || abs(far) < 26) {
            // Too tired to hop, or nearly there.
            vx = (-far * 2.2).coerceIn(-90.0, 90.0)
            if (abs(far) < 2) {
                x = homeX
                vx = 0.0
            }
        } else {
            jump(330.0)
            vx = (-far / .22).coerceIn(-430.0, 430.0)
            sy.vel += 1.5
            nextHop = t + .42
            nextIdle = t + 1
        }
    }

    private var wasTipped = false

    /** An ear is a chain of springs, dragged about by however the head moves. */
    private fun swing(e: Ear, dt: Double) {
        earRoot(e.side, spot)
        // How the whole body was thrown about, seen from the body.
        val push = if (room > 0) ((vx - vxBefore) / dt).coerceIn(-9000.0, 9000.0) else 0.0
        if (e.side > 0) vxBefore = vx
        val pushX = push * cos(turn) + spin * abs(spin) * 25
        val pushY = -push * sin(turn)
        if (e.placed) {
            val speedX = (spot[0] - e.root[0]) / dt
            val speedY = (spot[1] - e.root[1]) / dt
            val ax = ((speedX - e.rootSpeed[0]) / dt + pushX).coerceIn(-9000.0, 9000.0)
            val ay = ((speedY - e.rootSpeed[1]) / dt + pushY).coerceIn(-9000.0, 9000.0)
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
            bits += Bit(BitKind.DUST, d * (135.0 + i * 18), -6.0 - i * 9, d * (150.0 + i * 70), -40.0 - i * 30, 11.0 - i * 3, .42)
        }
    }

    internal fun crumbs() {
        if (calm) return
        face(.0, -72.0, 1.35, spot)
        for (i in 0..2) bits += Bit(BitKind.CRUMB, spot[0], spot[1], (random() - .5) * 190, 60 + random() * 70, 4 + random() * 3, .55)
    }

    internal fun hearts(n: Int) {
        if (calm) return
        repeat(n) { bits += Bit(BitKind.HEART, -60 + random() * 120, -225.0, (random() - .5) * 60, -95.0, 11 + random() * 6, 1.3) }
    }

    internal fun sneezeLines() {
        cue(Sound.SNEEZE)
        face(.0, -92.0, 1.35, spot)
        for (i in 0 until 7) {
            val a = PI * (.12 + i * .127)
            bits += Bit(BitKind.SNEEZE, spot[0] + cos(a) * 60, spot[1] + 34 + sin(a) * 22, cos(a) * 420, sin(a) * 160, 0.0, .36)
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
        val lowest = if (abs(turn) > .15 || carried) 1e6 else -15 + min(0.0, py)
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
        const val LIFT = 95.0
        const val FASTEST = 2600.0
    }
}

/** The height of the middle of the body, which it turns around. */
const val TURN_AROUND = -105.0

internal fun mix(a: Double, b: Double, t: Double) = a + (b - a) * t
