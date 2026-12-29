package dev.phonepet.health

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerTest {
    @Test fun `counts down`() {
        assertEquals("23:41", timer(23 * 60_000L + 41_000, 0, 0))
        assertEquals("23:39", timer(23 * 60_000L + 41_000, 0, 2_000))
        assertEquals("1:05:20", timer(65 * 60_000L + 20_000, 0, 0))
    }

    @Test fun `goes past the limit without a jump`() {
        assertEquals("0:01", timer(2_000, 0, 1_500))
        assertEquals("+0:00", timer(2_000, 0, 2_000))
        assertEquals("+0:03", timer(2_000, 0, 5_100))
        assertEquals("+8:12", timer(0, 8 * 60_000L + 10_000, 2_000))
    }
}
