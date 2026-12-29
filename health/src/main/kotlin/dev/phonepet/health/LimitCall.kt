package dev.phonepet.health

/**
 * Decides when the pet stands up and says that the time is over: once when the limit is reached,
 * and again for every quarter of an hour after that. Never twice for the same one.
 */
object LimitCall {
    const val EVERY = 15 * PetHealth.MINUTE

    /** @param last what this returned the last time today, or -1. Returns the new number, or null to stay quiet. */
    fun due(timeLeft: Long, overLimit: Long, last: Int): Int? =
        if (timeLeft > 0) null else (overLimit / EVERY).toInt().takeIf { it > last }
}
