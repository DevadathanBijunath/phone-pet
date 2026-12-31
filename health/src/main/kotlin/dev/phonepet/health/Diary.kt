package dev.phonepet.health

import java.time.LocalDate
import java.time.ZoneId

/** What one finished day was like. [mood] is the worst the pet felt because of that day. */
data class DayNote(val date: LocalDate, val usedMinutes: Int, val limitMinutes: Int, val mood: PetState) {
    val good: Boolean get() = usedMinutes <= limitMinutes
}

/** One short line for each day, so years of notes stay tiny. */
object Diary {
    fun write(notes: Collection<DayNote>): String =
        notes.sortedBy { it.date }.joinToString("\n") {
            "${it.date},${it.usedMinutes},${it.limitMinutes},${it.mood}"
        }

    /** A line that cannot be read is skipped. The other days are still good. */
    fun read(text: String): List<DayNote> = text.lines().mapNotNull { line ->
        runCatching {
            val (date, used, limit, mood) = line.split(",")
            DayNote(LocalDate.parse(date), used.toInt(), limit.toInt(), PetState.valueOf(mood))
        }.getOrNull()
    }.distinctBy { it.date }.sortedBy { it.date }

    /** Days that are over but have no note yet. */
    fun missing(notes: Collection<DayNote>, firstDay: LocalDate, today: LocalDate): List<LocalDate> {
        val known = notes.mapTo(HashSet()) { it.date }
        // Android forgets the details after about a week, so looking further back finds nothing.
        val from = maxOf(firstDay, today.minusDays(7))
        return generateSequence(from) { it.plusDays(1) }
            .takeWhile { it < today }
            .filter { it !in known }
            .toList()
    }

    /** Null when the phone has no record of that day. An empty record is not the same as a good day. */
    fun note(
        date: LocalDate,
        events: List<UsageEvent>,
        apps: Set<String>,
        limit: Long,
        zone: ZoneId,
    ): DayNote? {
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        if (apps.isEmpty() || events.none { it.time in start..end }) return null
        val sessions = buildSessions(events, apps, end)
        val worst = sessions.map { it.end.coerceAtMost(end) }.filter { it > start }
            .maxOfOrNull { time ->
                PetHealth.assess(sessions.filter { it.start < time }, limit, time, zone).condition
            } ?: PetState.HEALTHY
        val used = PetHealth.assess(sessions, limit, end, zone).usedToday
        return DayNote(date, (used / PetHealth.MINUTE).toInt(), (limit / PetHealth.MINUTE).toInt(), worst)
    }
}
