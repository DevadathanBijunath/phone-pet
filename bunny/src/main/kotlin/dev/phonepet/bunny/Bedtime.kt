package dev.phonepet.bunny

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The pet tucks the app you are in into bed: it comes up, yawns and pulls a blanket over the screen.
 * You can press a button, or pull the blanket down. The pet pulls back.
 *
 * This is only the story and its numbers. BedPainter draws it, and BedtimeView passes on the touches.
 *
 * Places are parts of the screen: x and y go from 0 to 1, with y = 0 at the top.
 * So turning the phone changes nothing here.
 */
class Bedtime(val pet: Bunny) {
    enum class Stage {
        /** Coming up, and then waiting for an answer. */
        TUCK,
        /** Good night was chosen. The pet falls asleep. */
        NIGHT,
        /** The blanket slides away, and the app is free again. */
        DROP,
        /** Nothing left to show. */
        GONE,
    }

    enum class Answer { NIGHT, MORE }

    private val calm = pet.calm

    var stage = Stage.TUCK
        private set
    /** Seconds since this stage began. */
    var age = 0.0
        private set
    /** How much of the screen the blanket covers. Below 0 it is under the screen. */
    var cover = if (calm) REST else START
        private set
    private var coverSpeed = 0.0
    /** 0 is day, [DUSK] is a little darker, 1 is night. */
    var dark = if (calm) DUSK else 0.0
        private set
    /** What was chosen, by button or by pulling. Stays null when something else ended it. */
    var answer: Answer? = null
        private set
    /** True when the answer was won by pulling. */
    var won = false
        private set

    /**
     * The upper edge of the blanket, from left to right: how far each place hangs down.
     * One unit is a 340th of the screen's width.
     */
    val edge = DoubleArray(EDGE)
    private val edgeSpeed = DoubleArray(EDGE)

    /** How much the blanket covers while it waits. More on small screens, so that the buttons fit on it. */
    var rest = REST
        set(value) {
            field = value.coerceIn(REST, MOST)
            if (calm && stage == Stage.TUCK && !held) cover = field
        }

    var held = false
        private set
    /** How hard you pull, 0 to 1. */
    var tug = 0.0
        private set
    private var fingerX = 0.0
    private var fingerY = 0.0
    /** Where the finger and the blanket were when it took hold. */
    private var fromY = 0.0
    private var fromCover = 0.0
    /** How far the blanket goes for each bit the finger moves. */
    private var gain = GAIN
    private var time = 0.0

    init {
        if (!calm) pet.play(Move.YAWN)
    }

    /** Never later than [BUTTONS_LATEST], whatever the blanket is doing. */
    val showsButtons: Boolean
        get() {
            val nearlyUp = age > UP_AT && cover > rest * .75
            return stage == Stage.TUCK && (calm || nearlyUp || age >= BUTTONS_LATEST)
        }

    /** The night has lasted long enough. Time to go to the home screen. */
    val nightIsOver get() = stage == Stage.NIGHT && age >= if (calm) CALM_NIGHT else NIGHT

    /** Something is moving, so it must be drawn again. */
    val moving get() = stage != Stage.GONE && (!calm || held || stage != Stage.TUCK)

    /** Everything has settled and only the pet breathes. */
    val quiet: Boolean
        get() {
            val settled = abs(coverSpeed) < .004 && abs(cover - rest) < .004
            return stage == Stage.TUCK && !held && age > 3 && settled
        }

    /** A finger comes down. Returns true when it has the blanket. */
    fun grab(x: Double, y: Double): Boolean {
        val onBlanket = y >= 1 - cover - .04
        if (!showsButtons || !onBlanket) return false
        held = true
        fingerX = x
        fingerY = y
        fromY = y
        fromCover = cover
        // From wherever you took hold, the last bit of the screen is always enough to win.
        gain = max(GAIN, (cover - WIN + .03) / max(.12, .93 - y)).coerceAtMost(MOST_GAIN)
        return true
    }

    fun drag(x: Double, y: Double) {
        fingerX = x
        fingerY = y
    }

    /** The finger decides, not the blanket, which comes a little behind it. */
    fun letGo() {
        if (!held) return
        if (stage == Stage.TUCK && wanted < WIN) return win()
        drop()
    }

    private fun win() {
        won = true
        choose(Answer.MORE)
    }

    /** Where the finger wants the blanket to be. */
    private val wanted get() = min(fromCover - (fingerY - fromY) * gain, HIGHEST)

    private fun drop() {
        if (!held) return
        held = false
        tug = 0.0
        pet.letGo()
        if (!calm && stage == Stage.TUCK) pet.play(Move.THUMP)
    }

    fun choose(choice: Answer) {
        if (stage != Stage.TUCK) return
        drop()
        answer = choice
        when (choice) {
            Answer.NIGHT -> {
                go(Stage.NIGHT)
                pet.changeMood(Mood.SLEEPING)
                if (calm) dark = 1.0
            }
            Answer.MORE -> {
                go(if (calm) Stage.GONE else Stage.DROP)
                if (!calm) pet.play(if (won) Move.BOOP else Move.SIGH)
            }
        }
    }

    /** The phone was turned. The finger has lost the blanket, everything else stays. */
    fun turned() = drop()

    /** A call, an alarm or the lock screen. Gone at once, with nothing chosen. */
    fun interrupt() {
        held = false
        tug = 0.0
        go(Stage.GONE)
    }

    private fun go(next: Stage) {
        stage = next
        age = 0.0
    }

    /** Moves time on. Long gaps are cut short, but [age] always tells the real time. */
    fun step(seconds: Double) {
        if (seconds <= 0 || stage == Stage.GONE) return
        age += seconds
        val dt = min(seconds, LONGEST)
        val n = max(1, ceil(dt * TICKS_PER_SECOND).toInt())
        repeat(n) {
            if (stage != Stage.GONE) tick(dt / n)
            pet.step(dt / n)
        }
    }

    private fun tick(dt: Double) {
        time += dt
        val target = if (held) pullTarget() else restTarget()
        if (calm) {
            cover = target
            coverSpeed = 0.0
        } else {
            val stiffness = if (held) 260.0 else if (stage == Stage.TUCK) 34.0 else 60.0
            coverSpeed += (stiffness * (target - cover) - sqrt(stiffness) * 1.5 * coverSpeed) * dt
            cover += coverSpeed * dt
            changeLight(dt)
            wave(dt)
        }
        if (held && cover < WIN) win()
        if (stage == Stage.DROP && (cover < -.3 || age > DROP)) go(Stage.GONE)
    }

    /** Where the blanket wants to be when nobody holds it. It peeks up a little before the yawn is over. */
    private fun restTarget() = when (stage) {
        Stage.TUCK -> if (calm || age >= UP_AT) rest else if (age < .5) .05 else .1
        Stage.NIGHT -> rest - .06
        else -> UNDER
    }

    /** Where your finger wants it. The harder you pull, the more the pet stretches and the blanket shakes. */
    private fun pullTarget(): Double {
        tug = ((fingerY - fromY) * 2.2).coerceIn(0.0, 1.0)
        if (calm) return wanted
        pet.pull(sin(time * 30) * 5 * tug, -40 - 90 * tug)
        return if (tug > .15) wanted + sin(time * 38) * .008 * tug else wanted
    }

    private fun changeLight(dt: Double) {
        val target = when (stage) {
            Stage.TUCK -> DUSK
            Stage.NIGHT -> 1.0
            else -> 0.0
        }
        val pace = if (stage == Stage.DROP) 6.0 else 2.4
        dark += (target - dark) * min(1.0, dt * pace)
    }

    /** The edge is a string of weights: it swings when the blanket moves, and stretches at the finger. */
    private fun wave(dt: Double) {
        val breeze = if (stage == Stage.TUCK) 160.0 else 90.0
        for (i in 0 until EDGE) {
            val along = i / (EDGE - 1.0)
            val here = edge[i]
            val beside = (edge[max(0, i - 1)] + edge[min(EDGE - 1, i + 1)]) / 2
            // Back to straight, along with its neighbours, and slower and slower.
            // On the second line: the blanket's own movement, and a breeze.
            var force = -120 * here + 420 * (beside - here) - 7 * edgeSpeed[i] +
                coverSpeed * HIGH * 5 * sin(along * PI) + sin(time * 2 + i * .8) * breeze
            if (held) {
                val far = (along - fingerX) * 6
                force += 5200 * exp(-far * far) * tug
            }
            edgeSpeed[i] += force * dt
        }
        for (i in 0 until EDGE) edge[i] = (edge[i] + edgeSpeed[i] * dt).coerceIn(-SWING, SWING)
    }

    companion object {
        /** How many points the edge has. */
        const val EDGE = 15
        const val DUSK = .42
        /** Pull it down to here and you win. */
        const val WIN = .17
        const val BUTTONS_LATEST = 2.0
        private const val REST = .56
        /** The pet's face always stays free. */
        private const val MOST = .8
        private const val HIGHEST = .86
        private const val START = -.3
        private const val UNDER = -.36
        /** When the blanket comes all the way up, after the yawn. */
        private const val UP_AT = 1.4
        private const val TICKS_PER_SECOND = 120
        private const val GAIN = .82
        private const val MOST_GAIN = 2.2
        private const val NIGHT = 2.8
        private const val CALM_NIGHT = 1.6
        private const val DROP = 1.2
        /** How high the screen is in the demo's units, for how strongly the edge swings. */
        private const val HIGH = 740
        /** The longest gap between two pictures that is played in full. */
        private const val LONGEST = .2
        private const val SWING = 90.0
    }
}
