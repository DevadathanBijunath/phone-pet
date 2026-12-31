package dev.phonepet.bunny

import dev.phonepet.pets.Ears
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * The body of every pet, not only the bunny. It knows nothing about screens or drawing: it only works
 * out where everything is. For every picture, the app calls [step] and then asks for places with [bend]
 * and [face].
 *
 * The shape is a set of springs. Anything that happens (a mood, a touch, a [Move]) gives them new targets,
 * and [tick] lets them swing there. [Flight] moves the whole body about, and each [Ear] swings by itself.
 *
 * Units are drawing units: the body is about 250 high, the floor is y = 0, and up is negative.
 *
 * @param calm no movements of its own, for people who turned animations off
 * @param earShape other animals have shorter ears that fall less
 */
class Bunny(
    mood: Mood,
    var calm: Boolean = false,
    private val earShape: Ears = NORMAL_EARS,
    private val random: () -> Double = Random.Default::nextDouble,
) {
    /** Seconds since it was made. */
    var time = 0.0
        private set

    // The springs. Stiff ones are quick. The second number is how soon they stop swinging.

    /** How tall it is: 1 is normal, less is squashed. */
    val stretch = Spring(260.0, 13.0, 1.0)
    val lean = Spring(120.0, 10.0)
    /** How far the body is tipped over, in radians. */
    val twist = Spring(190.0, 16.0)
    /** How far it has moved to the side during a movement. */
    val shift = Spring(90.0, 15.0)
    val melt = Spring(40.0, 11.0)
    /** The eyelids: 0 is open, 1 is shut. */
    val lid = Spring(420.0, 34.0)
    val lookX = Spring(70.0, 14.0)
    val lookY = Spring(70.0, 14.0)
    val mouthOpen = Spring(300.0, 22.0)
    val pawLeftX = Spring(220.0, 18.0, PAW_LEFT_X)
    val pawLeftY = Spring(220.0, 18.0, PAW_Y)
    val pawRightX = Spring(220.0, 18.0, PAW_RIGHT_X)
    val pawRightY = Spring(220.0, 18.0, PAW_Y)
    /** How far one foot is lifted. */
    val foot = Spring(260.0, 16.0)
    val earLeft = Spring(60.0, 11.0)
    val earRight = Spring(60.0, 11.0)
    val bendLeft = Spring(60.0, 11.0)
    val bendRight = Spring(60.0, 11.0)
    val squint = Spring(260.0, 24.0)
    /** How far the blanket or ice bag has arrived, 0 to 1. */
    val prop = Spring(120.0, 12.0)
    /** How much it enjoys being stroked, 0 to 1. */
    val joy = Spring(140.0, 20.0)
    private val springs = arrayOf(
        stretch, lean, twist, shift, melt, lid, lookX, lookY, mouthOpen,
        pawLeftX, pawLeftY, pawRightX, pawRightY, foot,
        earLeft, earRight, bendLeft, bendRight, squint, prop, joy,
    )

    val ears = arrayOf(Ear(-1), Ear(1))
    val bits = ArrayList<Bit>()

    var mood = mood
        private set
    var mouth = mood.mouth
        internal set
    /** 1 in the moment it blinks, and then quickly back to 0. */
    var blink = 0.0
        internal set
    internal var blinkAt = 1.5
    /** Size of the sleeping nose bubble, 0 to 1. */
    var bubble = 0.0
        private set
    internal var twitch = 0.0

    /** The movement being played now, if any. */
    var move: Move? = null
        private set
    private var moveTime = 0.0
    private var moveBefore = 0.0
    /** The side the movement goes to: -1 is left, 1 is right. */
    internal var side = 1
    /** When it may start a movement by itself again. */
    internal var nextIdle = 1.6

    // Where the whole body is. See Flight.kt.
    private val flight = Flight(this)
    /** Where it is, from the middle. */
    val x get() = flight.x
    /** Height above the floor. 0 is standing, negative is in the air. */
    val y get() = flight.y
    /** How far it has turned over, in radians. */
    val turn get() = flight.turn
    val inAir get() = flight.inAir
    val carried get() = flight.carried
    /** How far it can go to each side. 0 keeps it in its place, and then it can only be stretched. */
    var room by flight::room
    /** How high it can fly. */
    var ceiling by flight::ceiling
    /** How far the phone leans to a side: 0 is upright, 1 is on its side. */
    var tilt by flight::tilt
    internal var homeX by flight::homeX

    /** A finger stretches it, while its feet stay on the floor. */
    internal var held = false
        private set
    private var pullX = 0.0
    private var pullY = 0.0

    private var gazing = false
    private var gazeX = 0.0
    private var gazeY = 0.0

    /** Seconds until its head stops spinning. */
    var dizzy = 0.0
        internal set
    private var strokedUntil = -1.0
    private var nextHeart = 0.0
    private var pokes = 0
    private var lastPoke = -9.0

    private var bumpWaiting = 0.0
    private var soundWaiting: Sound? = null
    private var speedBefore = 0.0

    /** One point, used again and again, so that drawing a frame makes no garbage. */
    internal val spot = DoubleArray(2)

    /** Someone is talking to it: ears up and still. */
    var listening = false
        set(value) {
            if (field == value) return
            field = value
            move = null
            rest()
            if (value) {
                earLeft.to = min(earLeft.to, .06)
                earRight.to = min(earRight.to, .06)
                bendLeft.to = 0.0
                bendRight.to = 0.0
                lookY.to = -.4
                lean.to = .1
                stretch.to = mood.height * 1.05
            }
        }

    /** How loud it is talking now, 0 to 1, or null when it is not. */
    var voice: Double? = null
        set(value) {
            if (field != null && value == null) rest()
            if (field == null && value != null) move = null
            field = value
        }

    init {
        // Start in the right pose, not swinging into it.
        rest()
        for (s in arrayOf(stretch, melt, lid, earLeft, earRight, bendLeft, bendRight)) s.now = s.to
        prop.now = 1.0
        prop.to = 1.0
        for (ear in ears) {
            restEar(ear)
            ear.rest.copyInto(ear.angle)
        }
    }

    // Moods and movements.

    /** Changes mood with a movement. Getting well again is worth a happy jump. */
    fun changeMood(to: Mood) {
        if (to == mood) return
        val worse = to.melt > mood.melt
        mood = to
        move = null
        rest()
        nextIdle = time + 1.6
        bubble = 0.0
        prop.now = 0.0
        prop.to = 1.0
        stretch.speed += if (worse) -2.6 else 3.0
        if (to == Mood.HEALTHY && !calm) play(Move.BINKY)
    }

    /** Sends every spring back to the pose of this mood. */
    internal fun rest() {
        stretch.to = mood.height
        melt.to = mood.melt
        lid.to = mood.lid
        earLeft.to = mood.earLeft
        earRight.to = mood.earRight
        bendLeft.to = mood.bendLeft
        bendRight.to = mood.bendRight
        for (s in arrayOf(lean, twist, shift, mouthOpen, foot, squint, lookX, lookY, joy)) s.to = 0.0
        mouth = mood.mouth
        paws()
    }

    internal fun paws(
        leftX: Double = PAW_LEFT_X,
        leftY: Double = PAW_Y,
        rightX: Double = PAW_RIGHT_X,
        rightY: Double = PAW_Y,
    ) {
        pawLeftX.to = leftX
        pawLeftY.to = leftY
        pawRightX.to = rightX
        pawRightY.to = rightY
    }

    internal fun jump(speed: Double) = flight.jump(speed)

    fun play(next: Move) {
        rest()
        move = next
        moveTime = 0.0
        moveBefore = 0.0
    }

    /** True once, in the moment the movement passes this many seconds. */
    internal fun at(seconds: Double) = moveBefore <= seconds && moveTime > seconds

    /** Stops it from starting something of its own while it plays. */
    internal fun busy() {
        nextIdle = max(nextIdle, time + .8)
    }

    internal val awake get() = mood != Mood.SLEEPING && dizzy <= 0

    internal fun random() = random.invoke()

    // Being touched.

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
        pokes = if (time - lastPoke < 1.3) pokes + 1 else 1
        lastPoke = time
        if (mood == Mood.SLEEPING) return poke()
        if (pokes >= POKES_UNTIL_DIZZY && !calm) {
            pokes = 0
            move = null
            rest()
            dizzy = DIZZY_SECONDS
            cue(Sound.WHEE)
            return
        }
        // The same place on a pet that is standing still, not squashed or melted.
        val fromMiddle = atX - x - shift.now
        val high = (atY - y) / (stretch.now * (1 - melt.now * MELT_LOWERS))
        val (next, sound) = when {
            pokes >= POKES_UNTIL_CROSS -> Move.HUFF to Sound.HUFF
            high < -215 -> Move.FLINCH to Sound.SQUEAK
            high in -120.0..-68.0 && abs(fromMiddle) < 28 -> Move.SNEEZE to null
            high > -36 && abs(fromMiddle) > 48 -> Move.FOOT to Sound.GIGGLE
            high > -72 && abs(fromMiddle) < 95 -> Move.GIGGLE to Sound.GIGGLE
            else -> Move.BOOP to Sound.SQUEAK
        }
        play(next)
        side = if (fromMiddle < 0) -1 else 1
        if (sound != null) cue(sound)
    }

    /** Grab the pet and pull it this far. Pull far enough and its feet come off the floor. */
    fun pull(dx: Double, dy: Double) {
        if (!held && !carried) flight.grab()
        if (!carried && flight.isLifted(dx, dy)) {
            held = false
            flight.lift()
            rest()
            stretch.speed += 2.0
            bump(.35)
            cue(Sound.SQUEAK)
        }
        move = null
        if (carried) {
            flight.carryTo(dx, dy)
            return
        }
        held = true
        pullX = dx.coerceIn(-190.0, 190.0)
        pullY = dy.coerceIn(-190.0, 120.0)
    }

    fun letGo() {
        if (carried) return flight.throwIt()
        if (!held) return
        held = false
        rest()
        if (pullY < -90 && mood.melt < .3) jump(260.0)
        nextIdle = time + 2
    }

    /** The phone was shaken. */
    fun shake() {
        if (carried || held || inAir || room <= 0 || calm) return
        move = null
        flight.toss()
        bump(.8)
    }

    /** A finger rubbing it. [dx] is where the finger is, from where it started. */
    fun stroke(dx: Double) {
        if (carried) return
        held = false
        if (joy.to == 0.0) {
            move = null
            rest()
            nextHeart = time + .25
            cue(Sound.PURR)
        }
        strokedUntil = time + .7
        nextIdle = time + 2
        joy.to = 1.0
        lean.to = (dx / 420).coerceIn(-.22, .22)
        lookY.to = -.35
        if (mood == Mood.HEALTHY || mood == Mood.TIRED) mouth = Mouth.CAT
    }

    /** Look at a point in drawing units. */
    fun lookAt(atX: Double, atY: Double) {
        gazing = true
        gazeX = ((atX - x) / 230).coerceIn(-1.0, 1.0)
        gazeY = ((atY + 130) / 230).coerceIn(-1.0, 1.0)
    }

    fun lookAway() {
        if (!gazing) return
        gazing = false
        if (!held && move == null) {
            lookX.to = 0.0
            lookY.to = 0.0
        }
    }

    // Playing. See Playground.kt.

    /** It got something to eat. */
    internal fun eat() {
        play(Move.MUNCH)
        cue(Sound.MUNCH)
    }

    /** Opens its mouth for food that comes near, or closes it again. */
    internal fun wantsBite(near: Boolean) {
        if (move == null && !held && !carried) mouthOpen.to = if (near) .85 else .0
    }

    /** Jumps up to a ball. */
    internal fun leap() {
        if (inAir || carried || held || move != null || dizzy > 0 || calm) return
        stretch.speed += 2.0
        jump(430.0)
    }

    /** A ball hit it. */
    internal fun knock(hard: Double) {
        stretch.speed -= hard * 3
        bump(.2 + hard * .3)
        cue(Sound.BOING)
    }

    // Noises and buzzes wait here until the app asks for them.

    internal fun cue(sound: Sound) {
        soundWaiting = sound
    }

    /** The noise it made since the last time this was asked, if any. */
    fun takeSound(): Sound? = soundWaiting.also { soundWaiting = null }

    internal fun bump(strength: Double) {
        bumpWaiting = max(bumpWaiting, strength.coerceIn(0.0, 1.0))
    }

    /** How hard it hit something since the last time this was asked, 0 to 1. For a small buzz. */
    fun takeBump(): Double = bumpWaiting.also { bumpWaiting = 0.0 }

    // Time.

    /** Moves time on. Long gaps are cut short so nothing flies apart after a pause. */
    fun step(seconds: Double) {
        val dt = min(seconds, LONGEST_STEP)
        if (dt <= 0) return
        // Stiff springs go wild in big steps, so each picture is worked out in several small ones.
        val n = max(1, ceil(dt * TICKS_PER_SECOND).toInt())
        repeat(n) { tick(dt / n) }
    }

    /** The order matters: first what it wants to do, then the springs, then what they drag along. */
    private fun tick(dt: Double) {
        time += dt
        val playing = move
        talk()
        if (dizzy > 0) spinHead(dt)
        enjoy()
        when {
            carried -> dangle()
            held -> beStretched()
            playing != null -> continueMove(playing, dt)
            !calm && !flight.thrown && dizzy <= 0 && joy.to == 0.0 && time > nextIdle -> {
                val choices = Move.idle(mood)
                play(choices[floor(random() * choices.size).toInt()])
            }
        }
        if (!held && move == null && gazing) {
            lookX.to = gazeX
            lookY.to = gazeY
        }
        for (s in springs) s.tick(dt)
        flight.step(dt)
        swingEars(dt)
        blinkSometimes(dt)
        bubble = nextBubble(dt)
        if (bits.isNotEmpty()) {
            for (bit in bits) bit.step(dt)
            bits.removeAll { it.age >= it.life }
        }
    }

    private fun talk() {
        if (listening) busy()
        voice?.let { loud ->
            busy()
            mouthOpen.to = loud * 1.1
            stretch.to = mood.height * (1 + loud * .09)
        }
    }

    private fun spinHead(dt: Double) {
        dizzy -= dt
        lean.to = sin(time * 6.5) * .17
        lookX.to = cos(time * 6.5) * .7
        nextIdle = time + 1
        if (dizzy <= 0) {
            dizzy = 0.0
            rest()
        }
    }

    /** Hearts while it is stroked, until a moment after the finger stops. */
    private fun enjoy() {
        if (joy.to > 0 && time > strokedUntil) rest()
        if (joy.to > 0 && time > nextHeart) {
            nextHeart = time + .42
            if (!calm) heart(reach = 70, y = -235.0, drift = 50)
            bump(.12)
        }
    }

    /** Kicks its feet while a finger carries it. */
    private fun dangle() {
        stretch.to = (1.08 - flight.speedY * .00018).coerceIn(.8, 1.35)
        mouthOpen.to = if (mood == Mood.HEALTHY) .75 else .3
        val kick = sin(time * 17) * 7
        paws(-62.0, -60 + kick, 64.0, -60 - kick)
    }

    private fun beStretched() {
        stretch.to = (1 - pullY / 260).coerceIn(.55, 1.72)
        lean.to = pullX / 230
        squint.to = (hypot(pullX, pullY) / 130).coerceIn(0.0, 1.0)
        mouthOpen.to = if (pullY < -110) .5 else .0
    }

    private fun continueMove(playing: Move, dt: Double) {
        moveBefore = moveTime
        moveTime += dt
        if (playing.run(this, moveTime)) return
        move = null
        rest()
        nextIdle = time + 1.4 + random() * 2.6
    }

    private fun swingEars(dt: Double) {
        // How the whole body was thrown about, seen from the body.
        val push = if (room > 0) ((flight.speedX - speedBefore) / dt).coerceIn(-9000.0, 9000.0) else 0.0
        speedBefore = flight.speedX
        val pushX = push * cos(turn) + flight.spin * abs(flight.spin) * 25
        val pushY = -push * sin(turn)
        for (ear in ears) {
            restEar(ear)
            earRoot(ear.side, spot)
            ear.swing(spot, pushX, pushY, dt)
        }
    }

    /** Works out how an ear hangs in this mood when nothing moves it. */
    private fun restEar(ear: Ear) {
        for (i in 0 until Ear.JOINTS) {
            val angle = if (ear.side < 0) earLeft.now + bendLeft.now * i else earRight.now + bendRight.now * i
            ear.rest[i] = ear.side * earShape.droop * angle
        }
    }

    private fun blinkSometimes(dt: Double) {
        blink = max(0.0, blink - dt * 7.5)
        if (time > blinkAt) {
            blink = 1.0
            // Now and then it blinks twice.
            blinkAt = time + if (random() < .2) .28 else 1.8 + random() * 3.4
        }
    }

    /** The bubble grows with each breath, and bursts every few seconds. */
    private fun nextBubble(dt: Double): Double {
        if (mood != Mood.SLEEPING || move != null || held) return 0.0
        val part = (time % BUBBLE_SECONDS) / BUBBLE_SECONDS
        if (part >= .8) return max(0.0, bubble - dt * 9)
        return .25 + .75 * abs(sin(time * 1.35)) * (.4 + part)
    }

    // Where things are drawn. Each writes x and y into out, so drawing a frame makes no garbage.

    /** Bends a point of the resting drawing into the current pose. */
    fun bend(x: Double, y: Double, out: DoubleArray) {
        val height = (stretch.now + sin(time * mood.breathSpeed) * mood.breathDepth).coerceIn(.4, 1.9)
        // 0 at the feet, 1 at the top of the head.
        val up = (-y / 250).coerceIn(-.1, 1.2)
        // Squashed is wider and stretched is thinner. A melting pet spreads out on the floor.
        var bentX = x * height.pow(-.62) * (1 + melt.now * .3 * (1 - up * .75))
        var bentY = y * height * (1 - melt.now * MELT_LOWERS)
        bentX += lean.now * 120 * max(0.0, up).pow(1.35)
        val c = cos(twist.now)
        val s = sin(twist.now)
        bentY -= TURN_AROUND
        out[0] = bentX * c - bentY * s + shift.now
        out[1] = bentX * s + bentY * c + TURN_AROUND + flight.y
    }

    /**
     * Like [bend], for things on the face, which slide a little when the pet looks around.
     * @param depth how far in front they are. More slides further.
     */
    fun face(x: Double, y: Double, depth: Double, out: DoubleArray) =
        bend(x + lookX.now * 15 * depth, y + lookY.now * 9 * depth, out)

    private fun earRoot(side: Int, out: DoubleArray) =
        bend(side * earShape.x + (if (side > 0) 3.0 else 0.0), -214.0, out)

    /** Fills [xs] and [ys] with the points of an ear, head to tip: one more than [Ear.JOINTS]. */
    fun earChain(ear: Ear, xs: DoubleArray, ys: DoubleArray) {
        val piece = Ear.PIECE * earShape.length * if (ear.side < 0) 1.03 else .98
        if (!ear.placed) earRoot(ear.side, ear.root)
        xs[0] = ear.root[0]
        ys[0] = ear.root[1]
        // Long ears lie on the floor instead of going through it.
        val lowest = if (abs(turn) > .15 || carried) NO_FLOOR else -15 + min(0.0, flight.y)
        for (i in 0 until Ear.JOINTS) {
            xs[i + 1] = xs[i] + sin(ear.angle[i]) * piece
            ys[i + 1] = min(lowest, ys[i] - cos(ear.angle[i]) * piece)
        }
    }

    /** How far the nose is wiggling. */
    fun noseTwitch(): Double {
        if (calm || mood == Mood.VERY_SICK) return 0.0
        return max(0.0, sin(time * 1.1)) * sin(time * 21) * 2.1 + twitch
    }

    private companion object {
        val NORMAL_EARS = Ears(length = 1.0, width = DoubleArray(Ear.JOINTS))

        const val PAW_LEFT_X = -31.0
        const val PAW_RIGHT_X = 33.0
        const val PAW_Y = -24.0

        const val POKES_UNTIL_CROSS = 5
        const val POKES_UNTIL_DIZZY = 9
        const val BUBBLE_SECONDS = 4.6

        const val LONGEST_STEP = .05
        const val TICKS_PER_SECOND = 240
        const val NO_FLOOR = 1e6
    }
}

/** The height of the middle of the body, which it turns around. */
const val TURN_AROUND = -105.0

/** How much lower a fully melted pet is. */
internal const val MELT_LOWERS = .36

internal const val DIZZY_SECONDS = 2.4

internal fun mix(a: Double, b: Double, t: Double) = a + (b - a) * t
