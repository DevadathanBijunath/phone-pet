package dev.phonepet.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DiaryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val day = LocalDate.of(2026, 3, 10)
    private val limit = 60 * PetHealth.MINUTE

    private fun at(date: LocalDate, hour: Int, minute: Int = 0) =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun use(from: Long, minutes: Int, app: String = "clips") = listOf(
        UsageEvent(from, UsageEvent.Kind.OPENED, app, "main"),
        UsageEvent(from + minutes * PetHealth.MINUTE, UsageEvent.Kind.PAUSED, app, "main"),
    )

    private fun note(events: List<UsageEvent>) = Diary.note(day, events, setOf("clips"), limit, zone)

    @Test fun `a short day is a good day`() =
        assertEquals(DayNote(day, 20, 60, PetState.HEALTHY), note(use(at(day, 9), 20)))

    @Test fun `remembers the worst moment even after a rest`() {
        val note = note(use(at(day, 9), 95) + use(at(day, 23, 50), 2, "other"))!!
        assertEquals(PetState.VERY_SICK, note.mood)
        assertEquals(95, note.usedMinutes)
        assertTrue(!note.good)
    }

    @Test fun `only that day counts`() {
        val note = note(use(at(day.minusDays(1), 9), 50) + use(at(day, 9), 5) + use(at(day.plusDays(1), 9), 50))!!
        assertEquals(5, note.usedMinutes)
    }

    @Test fun `use across midnight is split`() {
        val note = note(use(at(day, 23, 50), 30))!!
        assertEquals(9, note.usedMinutes) // One millisecond short of ten minutes.
    }

    @Test fun `no record is not a good day`() {
        assertNull(note(emptyList()))
        assertNull(note(use(at(day.minusDays(1), 9), 5)))
    }

    @Test fun `a day without the picked apps is a good day`() =
        assertEquals(DayNote(day, 0, 60, PetState.HEALTHY), note(use(at(day, 9), 30, "other")))

    @Test fun `written notes read back the same`() {
        val notes = listOf(DayNote(day, 5, 60, PetState.HEALTHY), DayNote(day.plusDays(1), 95, 60, PetState.VERY_SICK))
        assertEquals(notes, Diary.read(Diary.write(notes.reversed())))
        assertEquals(notes, Diary.read("nonsense\n" + Diary.write(notes) + "\n2026-99-99,1,1,HEALTHY\n"))
        assertEquals(emptyList<DayNote>(), Diary.read(""))
    }

    @Test fun `looks for finished days without a note`() {
        val known = listOf(DayNote(day.minusDays(1), 5, 60, PetState.HEALTHY))
        assertEquals(listOf(day.minusDays(2)), Diary.missing(known, day.minusDays(2), day))
        assertEquals(7, Diary.missing(emptyList(), day.minusDays(100), day).size)
        assertEquals(emptyList<LocalDate>(), Diary.missing(emptyList(), day, day))
    }
}
