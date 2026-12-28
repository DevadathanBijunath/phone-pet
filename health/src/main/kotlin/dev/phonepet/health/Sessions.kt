package dev.phonepet.health

/** One stretch of time spent in the chosen apps. Times are wall clock milliseconds. */
data class Session(val start: Long, val end: Long) {
    val length: Long get() = end - start
}

/** The few things the phone reports that matter for counting time. */
data class UsageEvent(
    val time: Long,
    val kind: Kind,
    val app: String = "",
    val screen: String = "",
) {
    enum class Kind { OPENED, PAUSED, CLOSED, SCREEN_OFF, SHUTDOWN, STARTUP }
}

/**
 * Turns raw phone events into clean sessions.
 *
 * - Two chosen apps side by side count once, not twice.
 * - Events from the future (the clock was moved back) are ignored.
 * - A session still open counts up to [now].
 * - If the phone died without saying so, the session ends at the last thing we saw, not at restart.
 */
fun buildSessions(events: List<UsageEvent>, chosenApps: Set<String>, now: Long): List<Session> {
    val open = mutableMapOf<String, Long>()
    // A pause is normally followed by a close. That close must not end a newer copy of the same screen.
    val closesToSkip = mutableMapOf<String, Int>()
    val raw = mutableListOf<Session>()
    var lastSeen = Long.MIN_VALUE

    fun end(key: String, time: Long) {
        val start = open.remove(key) ?: return
        if (time > start) raw += Session(start, time)
    }

    fun endAll(time: Long) {
        open.keys.toList().forEach { end(it, time) }
        closesToSkip.clear()
    }

    for (event in events.filter { it.time <= now }.sortedBy { it.time }) {
        val key = "${event.app}/${event.screen}"
        val chosen = event.app in chosenApps
        when (event.kind) {
            UsageEvent.Kind.OPENED -> if (chosen) open.getOrPut(key) { event.time }
            UsageEvent.Kind.PAUSED -> if (chosen) {
                end(key, event.time)
                closesToSkip[key] = (closesToSkip[key] ?: 0) + 1
            }
            UsageEvent.Kind.CLOSED -> if (chosen) {
                val skip = closesToSkip[key] ?: 0
                if (skip > 0) closesToSkip[key] = skip - 1 else end(key, event.time)
            }
            UsageEvent.Kind.SCREEN_OFF, UsageEvent.Kind.SHUTDOWN -> endAll(event.time)
            UsageEvent.Kind.STARTUP -> endAll(lastSeen)
        }
        lastSeen = event.time
    }
    endAll(now)
    return mergeSessions(raw)
}

/** Sorts sessions, drops broken ones and joins any that touch or overlap. */
fun mergeSessions(sessions: List<Session>): List<Session> {
    val merged = mutableListOf<Session>()
    for (session in sessions.filter { it.end > it.start }.sortedBy { it.start }) {
        val last = merged.lastOrNull()
        if (last != null && session.start <= last.end) {
            merged[merged.lastIndex] = Session(last.start, maxOf(last.end, session.end))
        } else {
            merged += session
        }
    }
    return merged
}
