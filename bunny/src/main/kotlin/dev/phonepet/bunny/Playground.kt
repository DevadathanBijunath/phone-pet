package dev.phonepet.bunny

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

enum class Food { CARROT, FISH, FLY }

/** A ball, or something to eat. */
class Toy internal constructor(/** Null for the ball. */ val food: Food?, x: Double, y: Double) {
    var x = x
        internal set
    var y = y
        internal set
    var turn = 0.0
        internal set
    internal var vx = 0.0
    internal var vy = 0.0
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
class Playground(val pet: Bunny, private val random: () -> Double = kotlin.random.Random.Default::nextDouble) {
    var toy: Toy? = null
        private set
    /** Half the width of the place. */
    var side = 300.0
    /** How often the ball was hit without touching the floor. */
    var hits = 0
        private set
    private var handX = 0.0
    private var handY = 0.0
    private var quiet = 0.0

    /** Drops food from the sky. Asking again while there is some takes it away. */
    fun feed(food: Food) = swap(food)

    fun throwBall() = swap(null)

    private fun swap(food: Food?) {
        val now = toy
        clear()
        if (now != null && now.food == food) return
        val from = if (random() < .5) -1 else 1
        toy = Toy(food, from * side * .55, -HIGH).apply { vx = -from * (60 + random() * 120) }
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
        toy.vx = toy.vx.coerceIn(-FASTEST, FASTEST)
        toy.vy = toy.vy.coerceIn(-FASTEST, FASTEST)
        if (tap && toy.food == null) {
            toy.vy = -KICK
            toy.vx = -toy.x * .5 + (random() - .5) * 200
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
        quiet = max(0.0, quiet - dt)
        val mouthY = pet.py - 78 * pet.sy.v * (1 - pet.melt.v * .36)
        if (toy.held || toy.bitten) {
            val toX = if (toy.bitten) pet.x else handX
            val toY = if (toy.bitten) mouthY else handY
            toy.vx += (900 * (toX - toy.x) - 50 * toy.vx) * dt
            toy.vy += (900 * (toY - toy.y) - 50 * toy.vy) * dt
        } else {
            toy.vy += GRAVITY * dt
        }
        toy.x += toy.vx * dt
        toy.y += toy.vy * dt
        if (pet.awake) {
            pet.lookAt(toy.x, toy.y)
            pet.busy()
        }
        if (toy.food == null) ball(toy) else food(toy, mouthY)
        if (!toy.bitten) stayInside(toy, dt)
    }

    private fun stayInside(toy: Toy, dt: Double) {
        val r = toy.radius
        val bounce = if (toy.food == null) .74 else .3
        if (abs(toy.x) > side - r) {
            toy.x = sign(toy.x) * (side - r)
            toy.vx *= -bounce
        }
        if (toy.y < -HIGH) {
            toy.y = -HIGH
            toy.vy = abs(toy.vy) * .4
        }
        if (toy.y >= -r) {
            toy.y = -r
            if (toy.vy > 0) {
                toy.vy = if (toy.vy > 130) -toy.vy * bounce else 0.0
                if (!toy.held) hits = 0
            }
            toy.vx -= toy.vx * 1.6 * dt
        }
        toy.turn += toy.vx / r * dt
    }

    /** As close to the toy as the pet can be without going off the screen. A melted pet is wider. */
    private fun near(toy: Toy): Double {
        val most = max(0.0, pet.room - pet.melt.v * 55)
        return toy.x.coerceIn(-most, most)
    }

    private fun ball(toy: Toy) {
        val plays = pet.awake
        // An unwell pet joins in, but it crawls and does not jump.
        val strong = pet.mood == Mood.HEALTHY || pet.mood == Mood.TIRED
        pet.homeX = if (plays && !pet.carried) near(toy) else 0.0
        if (toy.held) return
        val dx = toy.x - pet.x
        if (plays && strong && toy.vy > 0 && abs(dx) < 95 && toy.y - pet.py in -400.0..-290.0) pet.leap()

        // The pet is round enough. Out of it along the shortest way, and off again.
        val wide = 122 + toy.radius
        val soft = 1 - pet.melt.v * .36
        val high = 112 * soft + toy.radius
        val dy = toy.y - (pet.py - 108 * soft)
        val depth = (dx / wide) * (dx / wide) + (dy / high) * (dy / high)
        if (depth >= 1) return
        var nx = dx / (wide * wide)
        var ny = dy / (high * high)
        val length = hypot(nx, ny)
        if (length == 0.0) return
        nx /= length
        ny /= length
        val out = 1 / kotlin.math.sqrt(max(depth, .2))
        toy.x = pet.x + dx * out
        toy.y = min(-toy.radius, pet.py - 108 * soft + dy * out)
        val into = toy.vx * nx + toy.vy * ny
        if (into < 0) {
            toy.vx -= 1.7 * into * nx
            toy.vy -= 1.7 * into * ny
        }
        if (quiet > 0) return
        quiet = .16
        if (plays) {
            val fromAbove = ny < -.35
            toy.vy = -KICK * (if (strong) 1.0 else .85) * (if (fromAbove) .9 + random() * .15 else .8)
            toy.vx = if (fromAbove) -toy.x * .6 + (random() - .5) * 700 else sign(nx) * 330
            hits++
            pet.knock(.5)
        } else if (into < -200) {
            pet.knock(.2)
        }
    }

    private fun food(toy: Toy, mouthY: Double) {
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
        val lying = toy.y > -toy.radius - 2 && !toy.held && toy.age > 1.2 && abs(toy.x - pet.x) < 150
        if ((away < 62 || lying) && !pet.inAir) {
            toy.held = false
            toy.bitten = true
        }
    }

    private companion object {
        const val STEPS = 4
        const val GRAVITY = 1900.0
        const val KICK = 1020.0
        const val HIGH = 430.0
        const val FASTEST = 1900.0
    }
}
