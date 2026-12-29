package dev.phonepet.data

import android.content.Context
import dev.phonepet.health.DayNote
import dev.phonepet.health.Diary
import dev.phonepet.health.PetHealth
import java.time.LocalDate
import java.time.ZoneId

/** The pet's diary: one short note for each finished day, kept only on this phone. */
class DayNotes(context: Context) {
    private val choices = Choices(context)
    private val usage = PhoneUsage(context.applicationContext)

    /** Slow. Writes the notes that are missing and returns all of them. */
    fun update(zone: ZoneId = ZoneId.systemDefault()): List<DayNote> = synchronized(LOCK) {
        val notes = Diary.read(choices.diary)
        if (!choices.setUp) return notes
        val today = LocalDate.now(zone)
        val first = choices.firstDay ?: today.also { choices.firstDay = it }
        if (!usage.hasAccess()) return notes
        val apps = choices.apps
        val new = Diary.missing(notes, first, today).mapNotNull { day ->
            val from = day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val until = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            Diary.note(day, usage.events(from, until), apps, choices.limitMinutes * PetHealth.MINUTE, zone)
        }
        if (new.isEmpty()) return notes
        val all = (notes + new).sortedBy { it.date }
        choices.diary = Diary.write(all)
        return all
    }

    private companion object {
        val LOCK = Any()
    }
}
