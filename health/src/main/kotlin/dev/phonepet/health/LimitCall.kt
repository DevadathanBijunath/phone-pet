package dev.phonepet.health

/**
 * Decides when the pet comes to tuck the app in: once when the limit is reached, and again for every
 * ten minutes after that, never twice for the same one. If you asked for five more minutes, it stays
 * away for exactly those five minutes of app time, and then it comes back.
 *
 * @param step the last ten minutes it came for, or -1
 * @param quietUntil how far over the limit it promised to stay away, or null
 */
data class LimitCall(val step: Int = -1, val quietUntil: Long? = null) {

    /** What to remember when it should come now, or null to stay away. */
    fun due(timeLeft: Long, overLimit: Long): LimitCall? {
        if (timeLeft > 0) return null
        val now = (overLimit / EVERY).toInt()
        val come = if (quietUntil != null) overLimit >= quietUntil else now > step
        return if (come) LimitCall(maxOf(now, step)) else null
    }

    fun moreTime(overLimit: Long) = copy(quietUntil = overLimit + MORE)

    /** As it is saved, after which day and limit it belongs to. */
    fun write(day: String) = day + step + if (quietUntil != null) ":$quietUntil" else ""

    companion object {
        const val EVERY = 10 * PetHealth.MINUTE
        const val MORE = 5 * PetHealth.MINUTE

        /** A new day or a new limit starts again, and so does anything that cannot be read. */
        fun read(text: String, day: String): LimitCall {
            if (!text.startsWith(day)) return LimitCall()
            val parts = text.removePrefix(day).split(":")
            return LimitCall(parts[0].toIntOrNull() ?: return LimitCall(), parts.getOrNull(1)?.toLongOrNull())
        }
    }
}

/** Things that are always more important than a pet. */
data class Busy(val locked: Boolean = false, val call: Boolean = false, val alarm: Boolean = false) {
    val any get() = locked || call || alarm
}
