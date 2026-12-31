package dev.phonepet.health

import dev.phonepet.health.PetHealth.HOUR
import dev.phonepet.health.PetHealth.MINUTE
import dev.phonepet.health.PetState.HEALTHY
import dev.phonepet.health.PetState.SICK
import dev.phonepet.health.PetState.SLEEPING
import dev.phonepet.health.PetState.TIRED
import dev.phonepet.health.PetState.VERY_SICK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PetHealthTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val limit = HOUR

    /** "15 09:30" is 15 June 2026 at 09:30. */
    private fun at(text: String, zone: ZoneId = india): Long {
        val (day, time) = text.split(" ")
        return LocalDateTime.parse("2026-06-${day}T$time").atZone(zone).toInstant().toEpochMilli()
    }

    private fun used(start: String, minutes: Long) = at(start).let { Session(it, it + minutes * MINUTE) }

    private fun assess(now: String, vararg sessions: Session, limit: Long = this.limit, zone: ZoneId = india) =
        PetHealth.assess(sessions.toList(), limit, at(now, zone), zone)

    // How ill it gets

    @Test fun `no use is healthy with all time left`() {
        val pet = assess("15 12:00")
        assertEquals(HEALTHY, pet.state)
        assertEquals(limit, pet.timeLeft)
        assertNull(pet.restNeeded)
    }

    @Test fun `it gets worse step by step`() {
        val expected = mapOf(
            44L to HEALTHY,
            45L to TIRED, 59L to TIRED,
            60L to SICK, 89L to SICK,
            90L to VERY_SICK, 300L to VERY_SICK,
        )
        for ((minutes, state) in expected) {
            val start = at("15 12:00")
            val now = start + minutes * MINUTE
            assertEquals("$minutes minutes", state, PetHealth.assess(listOf(Session(start, now)), limit, now, india).state)
        }
    }

    @Test fun `time left never goes below zero`() {
        val pet = assess("15 14:00", used("15 12:00", 100))
        assertEquals(0L, pet.timeLeft)
        assertEquals(40 * MINUTE, pet.overLimit)
    }

    @Test fun `in use right now means no time away`() {
        assertNull(assess("15 12:30", used("15 12:00", 30)).awayFor)
        assertEquals(10 * MINUTE, assess("15 12:40", used("15 12:00", 30)).awayFor)
    }

    // Recovery

    @Test fun `a very short break does not help`() =
        assertEquals(SICK, assess("15 13:05", used("15 12:00", 60)).state)

    @Test fun `a sick pet gets better with time away`() {
        val scroll = used("15 12:00", 75)
        assertEquals(SICK, assess("15 13:15", scroll).state)
        assertEquals(TIRED, assess("15 15:15", scroll).state)
    }

    @Test fun `a tired pet under the limit gets fully well`() =
        assertEquals(HEALTHY, assess("15 14:00", used("15 12:00", 50)).state)

    @Test fun `past the limit rest does not make it fully well on the same day`() =
        assertEquals(TIRED, assess("15 22:00", used("15 08:00", 60)).state)

    @Test fun `even the worst day gets one step better with rest`() =
        assertEquals(SICK, assess("15 22:00", used("15 08:00", 300)).state)

    @Test fun `short visits spread over the day still add up`() {
        val visits = (8..21).map { used("15 %02d:00".format(it), 10) }.toTypedArray()
        // 140 minutes against a limit of 60, but with breaks: ill, though not as ill as in one go.
        assertEquals(SICK, assess("15 21:10", *visits).state)
        assertEquals(VERY_SICK, assess("15 21:10", used("15 18:50", 140)).state)
    }

    @Test fun `more use never makes the pet healthier`() {
        var worst = HEALTHY
        for (minutes in 1L..200L) {
            val start = at("15 08:00")
            val now = start + minutes * MINUTE
            val state = PetHealth.assess(listOf(Session(start, now)), limit, now, india).condition
            assertTrue(state >= worst)
            worst = state
        }
    }

    @Test fun `the promised rest is enough and not too much`() {
        for (minutes in listOf(50L, 70L, 95L, 110L)) {
            val start = at("15 08:00")
            val end = start + minutes * MINUTE
            val scroll = listOf(Session(start, end))
            for (now in listOf(end, end + 2 * MINUTE, end + 20 * MINUTE)) {
                val before = PetHealth.assess(scroll, limit, now, india)
                val rest = before.restNeeded ?: continue
                val after = PetHealth.assess(scroll, limit, now + rest, india)
                assertTrue("$minutes min", after.condition < before.condition)
                val almost = PetHealth.assess(scroll, limit, now + rest - 1_000, india)
                assertEquals("$minutes min", before.condition, almost.condition)
            }
        }
    }

    @Test fun `no promise when only a night helps`() =
        assertNull(assess("15 22:00", used("15 08:00", 60)).restNeeded)

    // Midnight and the new day

    @Test fun `midnight resets the count but does not cure a late night`() {
        val late = used("15 22:00", 125)
        val pet = assess("16 00:05", late)
        assertEquals(5 * MINUTE, pet.usedToday)
        assertEquals(55 * MINUTE, pet.timeLeft)
        assertEquals(VERY_SICK, pet.state)
        assertTrue(pet.leftOverFromYesterday)
        assertNotNull(pet.restNeeded)
    }

    @Test fun `a session across midnight is split between the days`() {
        val across = used("15 23:40", 40)
        assertEquals(19 * MINUTE, assess("15 23:59", across).usedToday)
        assertEquals(20 * MINUTE, assess("16 00:20", across).usedToday)
        assertEquals(listOf(Session(at("16 00:00"), at("16 00:20"))), assess("16 08:00", across).todaySessions)
    }

    @Test fun `a night of sleep heals the worst day`() {
        val pet = assess("16 08:30", used("15 14:00", 600))
        assertEquals(HEALTHY, pet.state)
        assertEquals(limit, pet.timeLeft)
        assertFalse(pet.leftOverFromYesterday)
    }

    @Test fun `use older than yesterday does not matter`() {
        val without = assess("15 12:00")
        val with = assess("15 12:00", used("13 10:00", 600))
        assertEquals(without, with.copy(awayFor = without.awayFor))
    }

    // Sleep

    @Test fun `it sleeps at night when left alone`() {
        val pet = assess("15 23:30", used("15 21:00", 95))
        assertEquals(SLEEPING, pet.state)
        assertEquals(SICK, pet.condition)
        assertEquals(SLEEPING, assess("16 06:59").state)
        assertEquals(HEALTHY, assess("16 07:00").state)
    }

    @Test fun `it stays awake while you scroll at night`() {
        assertEquals(HEALTHY, assess("16 02:10", used("16 02:00", 10)).state)
        assertEquals(HEALTHY, assess("16 02:20", used("16 02:00", 10)).state)
        assertEquals(SLEEPING, assess("16 02:30", used("16 02:00", 10)).state)
    }

    // Changing the limit

    @Test fun `a new limit counts at once in both directions`() {
        val scroll = used("15 12:00", 60)
        assertEquals(SICK, assess("15 13:00", scroll).state)
        assertEquals(VERY_SICK, assess("15 13:00", scroll, limit = 30 * MINUTE).state)
        val higher = assess("15 13:00", scroll, limit = 2 * HOUR)
        assertEquals(HEALTHY, higher.state)
        assertEquals(HOUR, higher.timeLeft)
    }

    @Test fun `a broken limit does not crash`() {
        assertEquals(MINUTE, assess("15 12:00", limit = 0).limit)
        assertEquals(HEALTHY, assess("15 12:00", limit = -5).state)
    }

    // Clock and time zone changes

    @Test fun `moving the clock back hides later use`() =
        assertEquals(0L, assess("15 09:00", used("15 12:00", 90)).usedToday)

    @Test fun `moving the clock back into a session keeps only the past part`() =
        assertEquals(30 * MINUTE, assess("15 12:30", used("15 12:00", 90)).usedToday)

    @Test fun `moving the clock far ahead starts a fresh day`() {
        val pet = assess("20 12:00", used("15 08:00", 200))
        assertEquals(HEALTHY, pet.state)
        assertEquals(0L, pet.usedToday)
    }

    @Test fun `flying to another time zone uses the new day`() {
        val scroll = used("15 23:00", 30) // 19:30 to 20:00 in Paris
        val now = at("16 01:00")
        assertEquals(0L, PetHealth.assess(listOf(scroll), limit, now, india).usedToday)
        assertEquals(30 * MINUTE, PetHealth.assess(listOf(scroll), limit, now, ZoneId.of("Europe/Paris")).usedToday)
    }

    @Test fun `days with a clock change have the right length`() {
        val newYork = ZoneId.of("America/New_York")
        fun noon(date: String) = LocalDateTime.parse("${date}T12:00").atZone(newYork).toInstant().toEpochMilli()
        fun length(date: String): Long {
            val day = PetHealth.assess(emptyList(), limit, noon(date), newYork)
            return day.dayEnd - day.dayStart
        }
        assertEquals(23 * HOUR, length("2026-03-08"))
        assertEquals(25 * HOUR, length("2026-11-01"))
    }

    // When we do not know

    private fun read(
        access: Boolean = true,
        apps: Set<String> = setOf("video"),
        events: List<UsageEvent> = emptyList(),
    ) = PetHealth.read(access, apps, events, limit, at("15 12:00"), india)

    @Test fun `without access it does not guess`() =
        assertEquals(Reading.NotSure(Unknown.NO_ACCESS), read(access = false))

    @Test fun `without chosen apps it does not guess`() =
        assertEquals(Reading.NotSure(Unknown.NO_APPS_CHOSEN), read(apps = emptySet()))

    @Test fun `without any phone history it does not claim to be healthy`() {
        assertEquals(Reading.NotSure(Unknown.NO_DATA), read())
        val future = UsageEvent(at("15 18:00"), UsageEvent.Kind.OPENED, "maps")
        assertEquals(Reading.NotSure(Unknown.NO_DATA), read(events = listOf(future)))
    }

    @Test fun `history without the chosen apps is a real zero`() {
        val maps = UsageEvent(at("15 11:00"), UsageEvent.Kind.OPENED, "maps")
        assertEquals(0L, (read(events = listOf(maps)) as Reading.Known).usedToday)
    }
}
