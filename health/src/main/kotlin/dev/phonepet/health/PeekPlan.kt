package dev.phonepet.health

/**
 * Decides when the pet peeks in over an app you picked.
 *
 * It comes for a few seconds and leaves again. The worse it feels, the longer it stays and the
 * sooner it comes back. It never blocks the app.
 */
class PeekPlan {
    private var inside = false
    private var lastState: PetState? = null
    private var until = NEVER
    private var next = NEVER

    /** Call this often. Returns true while the pet should be on the screen. */
    fun update(now: Long, inChosenApp: Boolean, state: PetState): Boolean {
        if (!inChosenApp) {
            inside = false
            until = minOf(until, now)
            return false
        }
        val before = lastState
        if (!inside) {
            // Jumping in and out of an app does not bring the pet back every time.
            next = maxOf(now + FIRST, if (until == NEVER) now else until + PAUSE)
            inside = true
        } else if (before != null && state != PetState.SLEEPING && state > before) {
            next = minOf(next, now)
        }
        lastState = state
        if (now >= next) {
            until = now + stay(state)
            next = until + gap(state)
        }
        return until != NEVER && now < until
    }

    /** The person sent it away, so it waits twice as long. */
    fun sendAway(now: Long) {
        until = now
        next = now + 2 * gap(lastState ?: PetState.HEALTHY)
    }

    companion object {
        private const val NEVER = Long.MAX_VALUE
        private const val SECOND = 1000L
        const val FIRST = 3 * SECOND
        const val PAUSE = 30 * SECOND

        fun stay(state: PetState) = SECOND * when (state) {
            PetState.HEALTHY, PetState.SLEEPING -> 8
            PetState.TIRED -> 10
            PetState.SICK -> 12
            PetState.VERY_SICK -> 15
        }

        fun gap(state: PetState) = SECOND * when (state) {
            PetState.HEALTHY, PetState.SLEEPING -> 240
            PetState.TIRED -> 120
            PetState.SICK -> 60
            PetState.VERY_SICK -> 40
        }
    }
}
