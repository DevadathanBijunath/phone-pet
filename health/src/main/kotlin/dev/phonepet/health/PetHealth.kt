package dev.phonepet.health

import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil

enum class PetState { HEALTHY, TIRED, SICK, VERY_SICK, SLEEPING }

/** Why the pet cannot say how it feels. */
enum class Unknown { NO_ACCESS, NO_APPS_CHOSEN, NO_DATA }

sealed interface Reading {
    /** We do not know, so we say so instead of guessing. */
    data class NotSure(val why: Unknown) : Reading

    data class Known(
        /** What to show. SLEEPING hides [condition] at night. */
        val state: PetState,
        /** How the pet is doing underneath. Never SLEEPING. */
        val condition: PetState,
        val usedToday: Long,
        val limit: Long,
        /** Time since the chosen apps were last used. Null when they are open right now. */
        val awayFor: Long?,
        /** Time away needed to feel one step better. Null when well, or when only a night's rest helps. */
        val restNeeded: Long?,
        /** True when the pet is still unwell from yesterday, not from today. */
        val leftOverFromYesterday: Boolean,
        val todaySessions: List<Session>,
        val dayStart: Long,
        val dayEnd: Long,
    ) : Reading {
        val timeLeft: Long get() = (limit - usedToday).coerceAtLeast(0)
        val overLimit: Long get() = (usedToday - limit).coerceAtLeast(0)
    }
}

/**
 * The pet's rules.
 *
 * The pet carries a "strain". It goes up minute for minute in the chosen apps, and goes down while
 * you are away. The time limit sets the scale:
 *
 * - below 3/4 of the limit: healthy
 * - from 3/4 of the limit: tired
 * - from the whole limit: sick
 * - from one and a half limits: very sick
 *
 * Away from the apps for [GRACE], the pet starts to recover: a full limit's worth every [FULL_REST].
 * On the same day rest gives back at most half a limit, so the pet gets better but the day still
 * counts. At midnight the day's count starts again and the strain left over keeps fading, so a late
 * night is not wiped away at 00:00 but a night's sleep does heal everything.
 *
 * Everything is worked out again from the phone's own history each time. Nothing is saved, so
 * restarts, clock changes and a new limit cannot leave the pet stuck.
 */
object PetHealth {
    const val MINUTE = 60_000L
    const val HOUR = 60 * MINUTE

    const val GRACE = 5 * MINUTE
    const val FULL_REST = 4 * HOUR
    private const val ASLEEP_AFTER = 15 * MINUTE
    private const val NIGHT_STARTS = 23
    private const val NIGHT_ENDS = 7

    private const val TIRED = 0.75
    private const val SICK = 1.0
    private const val VERY_SICK = 1.5
    private const val MOST_STRAIN = 2.0
    private const val MOST_SAME_DAY_REST = 0.5
    private const val WORST_AFTER_REST = 1.25

    /** Start of the history the rules need: the beginning of yesterday. */
    fun historyStart(now: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    fun read(
        hasAccess: Boolean,
        chosenApps: Set<String>,
        events: List<UsageEvent>,
        limit: Long,
        now: Long,
        zone: ZoneId,
    ): Reading = when {
        !hasAccess -> Reading.NotSure(Unknown.NO_ACCESS)
        chosenApps.isEmpty() -> Reading.NotSure(Unknown.NO_APPS_CHOSEN)
        events.none { it.time <= now } -> Reading.NotSure(Unknown.NO_DATA)
        else -> assess(buildSessions(events, chosenApps, now), limit, now, zone)
    }

    fun assess(sessions: List<Session>, limit: Long, now: Long, zone: ZoneId): Reading.Known {
        val cap = limit.coerceAtLeast(MINUTE)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val from = historyStart(now, zone)
        val known = clip(mergeSessions(sessions), from, now)

        val yesterday = Day(cap)
        yesterday.live(clip(known, from, dayStart), from, dayStart, restingSince = from)
        val lastBefore = known.lastOrNull { it.start < dayStart }?.end?.coerceAtMost(dayStart) ?: from
        val todaySessions = clip(known, dayStart, now)
        val day = Day(cap, yesterday.strain)
        day.live(todaySessions, dayStart, now, restingSince = lastBefore)

        val condition = condition(day.strain / cap, day.used >= cap)
        val lastEnd = known.lastOrNull()?.end
        val inUse = lastEnd == now
        val away = now - (lastEnd ?: from)
        val hour = Instant.ofEpochMilli(now).atZone(zone).hour
        val asleep = !inUse && away >= ASLEEP_AFTER && (hour >= NIGHT_STARTS || hour < NIGHT_ENDS)

        return Reading.Known(
            state = if (asleep) PetState.SLEEPING else condition,
            condition = condition,
            usedToday = day.used,
            limit = cap,
            awayFor = if (inUse) null else away,
            restNeeded = restNeeded(condition, day, if (inUse) 0 else away),
            leftOverFromYesterday = condition != condition(day.used.toDouble() / cap, day.used >= cap) &&
                day.strain > day.used,
            todaySessions = todaySessions,
            dayStart = dayStart,
            dayEnd = dayEnd,
        )
    }

    private class Day(val limit: Long, var strain: Double = 0.0) {
        var used = 0L

        /** Rest cannot take the strain below this until the day is over. */
        val floor: Double
            get() = (used - MOST_SAME_DAY_REST * limit).coerceIn(0.0, WORST_AFTER_REST * limit)

        fun live(sessions: List<Session>, from: Long, until: Long, restingSince: Long) {
            var clock = from
            var lastUse = restingSince
            for (session in sessions) {
                rest(clock, session.start, lastUse)
                used += session.length
                strain = (strain + session.length).coerceAtMost(MOST_STRAIN * limit)
                clock = session.end
                lastUse = session.end
            }
            rest(clock, until, lastUse)
        }

        private fun rest(start: Long, end: Long, lastUse: Long) {
            val resting = end - maxOf(start, lastUse + GRACE)
            if (resting <= 0 || strain <= floor) return
            strain = (strain - resting * limit.toDouble() / FULL_REST).coerceAtLeast(floor)
        }
    }

    private fun condition(strain: Double, limitReached: Boolean): PetState = when {
        strain >= VERY_SICK -> PetState.VERY_SICK
        strain >= SICK -> PetState.SICK
        strain >= TIRED || limitReached -> PetState.TIRED
        else -> PetState.HEALTHY
    }

    private fun restNeeded(condition: PetState, day: Day, away: Long): Long? {
        val target = when (condition) {
            PetState.VERY_SICK -> VERY_SICK
            PetState.SICK -> SICK
            PetState.TIRED -> if (day.used >= day.limit) return null else TIRED
            PetState.HEALTHY, PetState.SLEEPING -> return null
        } * day.limit
        if (day.floor >= target) return null
        val waiting = (GRACE - away).coerceAtLeast(0)
        val resting = ceil((day.strain - target) * FULL_REST / day.limit).toLong() + 1
        return waiting + resting
    }

    private fun clip(sessions: List<Session>, from: Long, until: Long): List<Session> =
        sessions.mapNotNull {
            val start = maxOf(it.start, from)
            val end = minOf(it.end, until)
            if (end > start) Session(start, end) else null
        }
}
