package dev.phonepet.bunny

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sign

/**
 * Moves the whole pet about: jumping, being carried and thrown, rolling through the air, bumping into
 * the sides, sliding when the phone is tipped, and hopping home. [Bunny] looks after its shape.
 */
internal class Flight(private val pet: Bunny) {
    /** Where it is, from the middle. */
    var x = 0.0
    /** Height above the floor. 0 is standing, negative is in the air. */
    var y = 0.0
    var speedX = 0.0
    var speedY = 0.0
    /** How far it has turned over, in radians. */
    var turn = 0.0
    var spin = 0.0

    var inAir = false
    var carried = false
    /** It was let go of or shaken, so it rolls and bounces. A jump of its own does not. */
    var thrown = false

    /** How far it can go to each side. */
    var room = 0.0
        set(value) {
            field = value
            x = x.coerceIn(-value, value)
        }
    var ceiling = 300.0
    /** How far the phone leans: 0 is upright, 1 is on its side. */
    var tilt = 0.0
    private var wasTipped = false

    /** The place it hops back to, or towards a toy. */
    var homeX = 0.0
    private var nextHop = 0.0

    private var handX = 0.0
    private var handY = 0.0
    private var grabbedX = 0.0
    /** How far it has rolled since it was thrown, in radians. */
    private var rolled = 0.0

    fun jump(speed: Double) {
        speedY = -speed
        inAir = true
    }

    /** A finger takes hold. It may lift the pet later, or only stretch it. */
    fun grab() {
        grabbedX = x
    }

    /** True when the finger has pulled far enough for the feet to come off the floor. */
    fun isLifted(dx: Double, dy: Double) = room > 0 && (dy < -LIFT || abs(dx) > LIFT)

    fun lift() {
        carried = true
        thrown = false
        inAir = false
    }

    fun carryTo(dx: Double, dy: Double) {
        handX = (grabbedX + dx).coerceIn(-room, room)
        handY = min(0.0, dy + LIFT * .6).coerceAtLeast(-ceiling)
    }

    /** Let go of in the air. A fast finger makes it a throw. */
    fun throwIt() {
        carried = false
        speedX = speedX.coerceIn(-FASTEST, FASTEST)
        speedY = speedY.coerceIn(-FASTEST, FASTEST)
        fly(speedX * .0065)
    }

    /** The phone was shaken. */
    fun toss() {
        speedX = (pet.random() - .5) * 1500
        speedY = -1250.0
        fly(if (pet.random() < .5) -9.0 else 9.0)
    }

    private fun fly(spinning: Double) {
        pet.rest()
        thrown = true
        inAir = true
        rolled = 0.0
        spin = spinning.coerceIn(-13.0, 13.0)
        pet.mouthOpen.to = .8
        pet.paws(-70.0, -66.0, 72.0, -72.0)
        pet.cue(Sound.WHEE)
    }

    fun step(dt: Double) {
        if (carried) {
            followHand(dt)
        } else if (inAir) {
            speedY += GRAVITY * dt
            y += speedY * dt
            if (y >= 0) land()
        }
        if (room > 0 && !carried) roam(dt)
    }

    /** Follows the finger like something soft on a string, so a flick turns into a throw. */
    private fun followHand(dt: Double) {
        speedX += (420 * (handX - x) - 34 * speedX) * dt
        speedY += (420 * (handY - y) - 34 * speedY) * dt
        x += speedX * dt
        y = min(0.0, y + speedY * dt)
        val swing = (speedX * .0004).coerceIn(-.7, .7)
        spin += (150 * (swing - turn) - 15 * spin) * dt
        turn += spin * dt
    }

    private fun land() {
        val hard = speedY
        y = 0.0
        pet.stretch.speed -= hard.coerceAtMost(1500.0) * .0062
        pet.dust()
        if (thrown) pet.bump(hard / 2200)
        if (thrown && hard > BOUNCES_FROM) {
            pet.cue(Sound.BUMP)
            speedY = -hard * .4
            speedX *= .72
            spin *= .55
            return
        }
        speedY = 0.0
        inAir = false
        if (thrown) {
            thrown = false
            pet.rest()
            nextHop = pet.time + .9
            pet.nextIdle = pet.time + 1.2
            if (!pet.calm && rolled > 5) pet.dizzy = DIZZY_SECONDS
        }
    }

    /** Everything it does while no finger carries it. */
    private fun roam(dt: Double) {
        if (inAir && thrown) roll(dt) else if (turn != 0.0 || spin != 0.0) standUp(dt)
        val tipped = !pet.calm && !pet.held && abs(tilt) > TIPPED_FROM
        if (!inAir) slide(tipped, dt)
        wasTipped = tipped
        x += speedX * dt
        if (abs(x) > room) hitSide()
    }

    private fun roll(dt: Double) {
        turn += spin * dt
        rolled += abs(spin) * dt
        if (y < -ceiling) {
            y = -ceiling
            speedY = abs(speedY) * .5
            pet.bump(.3)
        }
    }

    /** Back on its feet, the short way round. */
    private fun standUp(dt: Double) {
        val upright = round(turn / (2 * PI)) * 2 * PI
        spin += (210 * (upright - turn) - 19 * spin) * dt
        turn += spin * dt
        if (abs(turn - upright) < .004 && abs(spin) < .05) {
            turn = 0.0
            spin = 0.0
        }
    }

    private fun slide(tipped: Boolean, dt: Double) {
        val idle = pet.move == null && pet.dizzy <= 0
        if (tipped) {
            speedX += (tilt - sign(tilt) * .16) * 2600 * dt
            nextHop = pet.time + .8
            if (idle) pet.lean.to = (-tilt * .35).coerceIn(-.3, .3)
        } else if (wasTipped && pet.move == null) {
            pet.lean.to = 0.0
        }
        val friction = if (tipped) 1.6 else 7.0
        speedX -= speedX * friction * dt
        val free = !tipped && !pet.held && idle && pet.joy.to == 0.0
        if (free && abs(x - homeX) > 1 && pet.time > nextHop) goHome()
    }

    private fun hitSide() {
        x = sign(x) * room
        if (abs(speedX) > 260) {
            pet.bump(abs(speedX) / 1800)
            pet.stretch.speed += min(abs(speedX), 1600.0) * .0022
            if (inAir) spin = -spin * .6 - sign(speedX) * 2
        }
        speedX *= -.55
    }

    private fun goHome() {
        val far = x - homeX
        val tooTired = pet.calm || pet.mood.melt > .15
        if (tooTired || abs(far) < 26) {
            // It shuffles there instead of hopping.
            speedX = (-far * 2.2).coerceIn(-90.0, 90.0)
            if (abs(far) < 2) {
                x = homeX
                speedX = 0.0
            }
        } else {
            jump(330.0)
            speedX = (-far / .22).coerceIn(-430.0, 430.0)
            pet.stretch.speed += 1.5
            nextHop = pet.time + .42
            pet.nextIdle = pet.time + 1
        }
    }

    private companion object {
        const val GRAVITY = 3000
        /** How far you pull before the feet come off the floor. */
        const val LIFT = 95.0
        const val FASTEST = 2600.0
        /** Slower than this, it stays where it lands. */
        const val BOUNCES_FROM = 620
        /** How far the phone must lean before the pet slides. */
        const val TIPPED_FROM = .22
    }
}
