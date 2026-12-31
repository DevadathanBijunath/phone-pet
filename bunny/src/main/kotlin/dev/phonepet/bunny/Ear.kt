package dev.phonepet.bunny

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin

/**
 * One ear: a chain of [JOINTS] springs that is dragged about by however the head moves.
 * [side] is -1 for the left ear and 1 for the right one. An angle of 0 points straight up.
 */
class Ear internal constructor(val side: Int) {
    val angle = DoubleArray(JOINTS)
    internal val speed = DoubleArray(JOINTS)
    /** The angles it hangs at when nothing moves. */
    internal val rest = DoubleArray(JOINTS)

    /** Where it is fixed to the head, as x and y, and how fast that place moves. */
    internal val root = DoubleArray(2)
    private val rootSpeed = DoubleArray(2)
    /** False until the first tick, when there is no movement of the head to go by yet. */
    internal var placed = false

    /**
     * Moves time on.
     * @param newRoot where the head has taken the ear since the last tick
     * @param pushX how hard the whole body is thrown about, added to the movement of the head
     */
    internal fun swing(newRoot: DoubleArray, pushX: Double, pushY: Double, dt: Double) {
        if (placed) {
            val speedX = (newRoot[0] - root[0]) / dt
            val speedY = (newRoot[1] - root[1]) / dt
            val pullX = ((speedX - rootSpeed[0]) / dt + pushX).coerceIn(-HARDEST_PULL, HARDEST_PULL)
            val pullY = ((speedY - rootSpeed[1]) / dt + pushY).coerceIn(-HARDEST_PULL, HARDEST_PULL)
            rootSpeed[0] = speedX
            rootSpeed[1] = speedY
            speedUp(pullX, pullY, dt)
            turnJoints(dt)
        }
        placed = true
        root[0] = newRoot[0]
        root[1] = newRoot[1]
    }

    /** Three things pull at a joint: its rest angle, the joint before it, and the moving head. */
    private fun speedUp(pullX: Double, pullY: Double, dt: Double) {
        for (i in angle.indices) {
            // Towards the tip the ear is softer and lags behind more.
            val stiffness = 330 * (1 - i * .1)
            val damping = 15 - i
            val drag = (-pullX * cos(angle[i]) - pullY * sin(angle[i])) * (.011 + i * .0035)
            val follow = if (i > 0) angle[i - 1] - angle[i] + rest[i] - rest[i - 1] else 0.0
            speed[i] += (stiffness * (rest[i] - angle[i]) + 260 * follow - damping * speed[i] + drag * 4) * dt
        }
    }

    private fun turnJoints(dt: Double) {
        for (i in angle.indices) {
            val wanted = angle[i] + speed[i] * dt
            angle[i] = wanted.coerceIn(-MOST_ANGLE, MOST_ANGLE)
            if (angle[i] != wanted) speed[i] = 0.0
            if (i == 0) continue
            // Never a sharp fold between two joints.
            val straight = rest[i] - rest[i - 1]
            val fold = angle[i] - angle[i - 1] - straight
            if (abs(fold) > MOST_FOLD) {
                angle[i] = angle[i - 1] + straight + sign(fold) * MOST_FOLD
                speed[i] = mix(speed[i], speed[i - 1], .5)
            }
        }
    }

    companion object {
        const val JOINTS = 6
        /** The length from one joint to the next. */
        internal const val PIECE = 27.0
        private const val MOST_ANGLE = 3.5
        private const val MOST_FOLD = .34
        private const val HARDEST_PULL = 9000.0
    }
}
