package dev.phonepet.bunny

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

enum class Food { CARROT, FISH, FLY }

/** A ball, or something to eat. */
class Toy internal constructor(
    /** Null for the ball. */
    val food: Food?,
    x: Double,
    y: Double,
) {
    var x = x
        internal set
    var y = y
        internal set
    var turn = 0.0
        internal set
    internal var speedX = 0.0
    internal var speedY = 0.0
    internal var held = false
    /** On its way into the mouth. */
    internal var bitten = false
    internal var age = 0.0

    val radius get() = if (food == null) BALL else FOOD

    companion object {
        const val BALL = 36.0
        const val FOOD = 26.0
    }
}

/**
 * The pet and the thing it plays with. One toy at a time.
 *
 * Playing never changes how healthy the pet is. Only time away from the phone does.
 */
class Playground(
    val pet: Bunny,
    private val random: () -> Double = kotlin.random.Random.Default::nextDouble,
) {
    var toy: Toy? = null
        private set
    /** Half the width of the place. */
    var side = 300.0
    /** How often the ball was hit without touching the floor. */
    var hits = 0
        private set
    private var handX = 0.0
    private var handY = 0.0
    /** Seconds until the ball can be hit again, so that one touch is not counted twice. */
    private var pause = 0.0

    /** Drops food from the sky. Asking again while there is some takes it away. */
    fun feed(food: Food) = swap(food)

    fun throwBall() = swap(null)

    private fun swap(food: Food?) {
        val now = toy
        clear()
        if (now != null && now.food == food) return
        val from = if (random() < .5) -1 else 1
        toy = Toy(food, from * side * .55, -HIGH).apply {
            speedX = -from * (60 + random() * 120)
        }
    }

    private fun clear() {
        toy = null
        hits = 0
        pet.homeX = 0.0
        pet.wantsBite(false)
        pet.lookAway()
    }

    /** Returns true when there is a toy under this finger. */
    fun grab(x: Double, y: Double): Boolean {
        val toy = toy ?: return false
        if (toy.bitten || hypot(x - toy.x, y - toy.y) > toy.radius + 26) return false
        toy.held = true
        handX = x
        handY = y
        return true
    }

    fun drag(x: Double, y: Double) {
        handX = x
        handY = y
    }

    /** @param tap the finger did not move: that kicks the ball up */
    fun release(tap: Boolean) {
        val toy = toy ?: return
        if (!toy.held) return
        toy.held = false
        toy.speedX = toy.speedX.coerceIn(-FASTEST, FASTEST)
        toy.speedY = toy.speedY.coerceIn(-FASTEST, FASTEST)
        if (tap && toy.food == null) {
            toy.speedY = -KICK
            toy.speedX = -toy.x * .5 + (random() - .5) * 200
            hits++
            pet.cue(Sound.BOING)
        }
    }

    fun step(seconds: Double) {
        pet.step(seconds)
        val dt = min(seconds, .05)
        if (dt <= 0) return
        repeat(STEPS) { move(dt / STEPS) }
    }

    private fun move(dt: Double) {
        val toy = toy ?: return
        toy.age += dt
        pause = max(0.0, pause - dt)
        val mouthY = pet.y - 78 * pet.stretch.now * (1 - pet.melt.now * MELT_LOWERS)
        if (toy.held || toy.bitten) {
            val toX = if (toy.bitten) pet.x else handX
            val toY = if (toy.bitten) mouthY else handY
            toy.speedX += (900 * (toX - toy.x) - 50 * toy.speedX) * dt
            toy.speedY += (900 * (toY - toy.y) - 50 * toy.speedY) * dt
        } else {
            toy.speedY += GRAVITY * dt
        }
        toy.x += toy.speedX * dt
        toy.y += toy.speedY * dt
        if (pet.awake) {
            pet.lookAt(toy.x, toy.y)
            pet.busy()
        }
        if (toy.food == null) playBall(toy) else eat(toy, mouthY)
        if (!toy.bitten) stayInside(toy, dt)
    }

    private fun stayInside(toy: Toy, dt: Double) {
        val r = toy.radius
        val bounce = if (toy.food == null) .74 else .3
        if (abs(toy.x) > side - r) {
            toy.x = sign(toy.x) * (side - r)
            toy.speedX *= -bounce
        }
        if (toy.y < -HIGH) {
            toy.y = -HIGH
            toy.speedY = abs(toy.speedY) * .4
        }
        if (toy.y >= -r) {
            toy.y = -r
            if (toy.speedY > 0) {
                toy.speedY = if (toy.speedY > 130) -toy.speedY * bounce else 0.0
                if (!toy.held) hits = 0
            }
            toy.speedX -= toy.speedX * 1.6 * dt
        }
        toy.turn += toy.speedX / r * dt
    }

    /** As close to the toy as the pet can be without going off the screen. A melted pet is wider. */
    private fun near(toy: Toy): Double {
        val most = max(0.0, pet.room - pet.melt.now * 55)
        return toy.x.coerceIn(-most, most)
    }

    private fun playBall(toy: Toy) {
        // An unwell pet joins in, but it crawls and does not jump.
        val strong = pet.mood == Mood.HEALTHY || pet.mood == Mood.TIRED
        pet.homeX = if (pet.awake && !pet.carried) near(toy) else 0.0
        if (toy.held) return
        val inReach = abs(toy.x - pet.x) < 95 && toy.y - pet.y in -400.0..-290.0
        if (pet.awake && strong && toy.speedY > 0 && inReach) pet.leap()
        bounceOff(toy, strong)
    }

    /** The pet is round enough: when the ball is inside it, out along the shortest way, and off again. */
    private fun bounceOff(toy: Toy, strong: Boolean) {
        val dx = toy.x - pet.x
        val wide = 122 + toy.radius
        val soft = 1 - pet.melt.now * MELT_LOWERS
        val high = 112 * soft + toy.radius
        val dy = toy.y - (pet.y - 108 * soft)
        val depth = (dx / wide) * (dx / wide) + (dy / high) * (dy / high)
        if (depth >= 1) return
        var nx = dx / (wide * wide)
        var ny = dy / (high * high)
        val length = hypot(nx, ny)
        if (length == 0.0) return
        nx /= length
        ny /= length
        val out = 1 / sqrt(max(depth, .2))
        toy.x = pet.x + dx * out
        toy.y = min(-toy.radius, pet.y - 108 * soft + dy * out)
        val into = toy.speedX * nx + toy.speedY * ny
        if (into < 0) {
            toy.speedX -= 1.7 * into * nx
            toy.speedY -= 1.7 * into * ny
        }
        if (pause > 0) return
        pause = .16
        if (pet.awake) {
            val fromAbove = ny < -.35
            val strength = if (strong) 1.0 else .85
            toy.speedY = -KICK * strength * (if (fromAbove) .9 + random() * .15 else .8)
            toy.speedX = if (fromAbove) -toy.x * .6 + (random() - .5) * 700 else sign(nx) * 330
            hits++
            pet.knock(.5)
        } else if (into < -200) {
            pet.knock(.2)
        }
    }

    private fun eat(toy: Toy, mouthY: Double) {
        val away = hypot(toy.x - pet.x, toy.y - mouthY)
        if (toy.bitten) {
            if (away < 24) {
                clear()
                pet.eat()
            }
            return
        }
        if (!pet.awake || pet.carried) {
            pet.homeX = 0.0
            return
        }
        pet.wantsBite(away < 190)
        if (!toy.held) pet.homeX = near(toy)
        // Food on the floor is too low for its mouth, so being near is enough.
        val onFloor = toy.y > -toy.radius - 2 && !toy.held && toy.age > 1.2
        val lying = onFloor && abs(toy.x - pet.x) < 150
        if ((away < 62 || lying) && !pet.inAir) {
            toy.held = false
            toy.bitten = true
        }
    }

    private companion object {
        /** Small steps for each picture, so a fast ball does not jump through the pet. */
        const val STEPS = 4
        const val GRAVITY = 1900.0
        const val KICK = 1020.0
        /** Nothing flies higher than this. */
        const val HIGH = 430.0
        const val FASTEST = 1900.0
    }
}
