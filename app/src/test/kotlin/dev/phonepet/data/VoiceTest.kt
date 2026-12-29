package dev.phonepet.data

import dev.phonepet.bunny.Sound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VoiceTest {
    /** Pieces until it stops listening. */
    private fun Hearing.hear(vararg parts: Pair<Int, Float>): Int {
        var n = 0
        for ((pieces, loud) in parts) repeat(pieces) {
            if (done) return n
            add(loud * if (n % 2 == 0) 1f else 1.15f)
            n++
        }
        return n
    }

    @Test fun `stops soon after the words and knows where they are`() {
        val hearing = Hearing()
        val n = hearing.hear(5 to 0f, 40 to 60f, 60 to 3000f, 200 to 60f)
        assertTrue(hearing.heard)
        assertEquals(45, hearing.first)
        assertEquals(104, hearing.last)
        assertTrue("$n", n in 140..150)
    }

    @Test fun `a short breath between words does not stop it`() {
        val hearing = Hearing()
        hearing.hear(20 to 60f, 30 to 2500f, 20 to 60f, 30 to 2500f, 200 to 60f)
        assertEquals(99, hearing.last)
    }

    @Test fun `gives up when nobody speaks, even in a noisy room`() {
        for (noise in listOf(0f, 50f, 900f)) {
            val hearing = Hearing()
            assertTrue(hearing.hear(1000 to noise) < 300)
            assertFalse("$noise", hearing.heard)
        }
    }

    @Test fun `quiet voices get louder and nothing gets too loud`() {
        assertEquals(8000, tidy(shortArrayOf(0, 1000, -500))[1].toInt())
        assertEquals(32_000, tidy(shortArrayOf(32_000, -100))[0].toInt())
        assertTrue(tidy(ShortArray(4)).all { it.toInt() == 0 })
    }

    @Test fun `every noise can be heard and starts and ends without a click`() {
        for (sound in Sound.entries) {
            val samples = notes(sound)
            assertTrue("$sound", samples.maxOf { abs(it.toInt()) } in 3000..22_000)
            assertTrue("$sound", abs(samples.first().toInt()) < 400 && abs(samples.last().toInt()) < 400)
        }
    }
}
