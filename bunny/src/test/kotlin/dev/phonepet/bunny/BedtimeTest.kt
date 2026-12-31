package dev.phonepet.bunny

import dev.phonepet.bunny.Bedtime.Answer
import dev.phonepet.bunny.Bedtime.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BedtimeTest {
    private fun bed(calm: Boolean = false) = Bedtime(Bunny(Mood.TIRED, calm, random = { .5 }))
    private fun Bedtime.run(seconds: Double) = repeat((seconds * 60).toInt()) { step(1 / 60.0) }
    private fun Bedtime.pullTo(y: Double, seconds: Double = .6, from: Double = .6, x: Double = .3) {
        assertTrue(grab(x, from))
        val n = (seconds * 60).toInt()
        for (i in 1..n) {
            if (stage != Stage.TUCK) return
            drag(x, from + (y - from) * i / n)
            step(1 / 60.0)
        }
    }

    @Test fun `comes up, and shows its buttons within two seconds`() {
        val b = bed()
        b.run(1.0)
        assertTrue(b.cover in .0..(.3))
        assertFalse(b.showsButtons)
        b.run(1.1)
        assertTrue(b.showsButtons)
        b.run(1.5)
        assertEquals(.56, b.cover, .02)
        assertEquals(Bedtime.DUSK, b.dark, .02)
        assertEquals(Stage.TUCK, b.stage)
    }

    @Test fun `the buttons come in time on a phone that hardly draws`() {
        val b = bed()
        repeat(5) { b.step(.4) }
        assertTrue(b.showsButtons)
    }

    @Test fun `pulled nearly all the way down, you win`() {
        val b = bed()
        b.run(4.0)
        b.pullTo(.95)
        b.run(.3)
        assertEquals(Answer.MORE, b.answer)
        assertTrue(b.won)
        assertFalse(b.held)
        b.run(1.3)
        assertEquals(Stage.GONE, b.stage)
    }

    @Test fun `you can win from anywhere on the blanket`() {
        for (from in listOf(.45, .55, .65, .75)) {
            val b = bed()
            b.run(4.0)
            b.pullTo(.95, from = from)
            b.run(.5)
            assertEquals("from $from", Answer.MORE, b.answer)
        }
    }

    @Test fun `a quick pull wins too, though the blanket is still behind the finger`() {
        val b = bed()
        b.run(4.0)
        b.pullTo(.95, seconds = .1)
        assertTrue(b.cover > .3)
        b.letGo()
        assertEquals(Answer.MORE, b.answer)
        assertTrue(b.won)
        assertFalse(b.held)
    }

    @Test fun `turning the phone never counts as winning`() {
        val b = bed()
        b.run(4.0)
        b.pullTo(.95, seconds = .1)
        b.turned()
        assertNull(b.answer)
        assertFalse(b.held)
    }

    @Test fun `let go early, and the pet pulls it back up`() {
        val b = bed()
        b.run(4.0)
        b.pullTo(.8)
        assertTrue(b.cover < .45)
        assertTrue(b.tug > .3)
        // Lowest where the finger is.
        val finger = b.edge.indices.maxBy { b.edge[it] }
        assertTrue("$finger", finger in 3..6)
        b.letGo()
        b.run(2.0)
        assertEquals(.56, b.cover, .02)
        assertEquals(Stage.TUCK, b.stage)
        assertNull(b.answer)
        assertTrue(b.showsButtons)
    }

    @Test fun `the pet stretches while you pull`() {
        val b = bed()
        b.run(4.5)
        val before = b.pet.stretch.now
        b.pullTo(.85, seconds = .8)
        assertTrue(b.pet.stretch.now > before + .1)
    }

    @Test fun `good night makes it dark, and then it is over`() {
        val b = bed()
        b.run(3.0)
        b.choose(Answer.NIGHT)
        assertEquals(Stage.NIGHT, b.stage)
        assertEquals(Mood.SLEEPING, b.pet.mood)
        assertFalse(b.showsButtons)
        assertFalse(b.nightIsOver)
        b.run(2.9)
        assertTrue(b.nightIsOver)
        assertTrue(b.dark > .98)
    }

    @Test fun `five more minutes slides the blanket away`() {
        val b = bed()
        b.run(3.0)
        b.choose(Answer.MORE)
        assertFalse(b.won)
        assertEquals(Stage.DROP, b.stage)
        b.run(1.3)
        assertEquals(Stage.GONE, b.stage)
    }

    @Test fun `only the first answer counts`() {
        val b = bed()
        b.run(3.0)
        b.choose(Answer.NIGHT)
        b.choose(Answer.MORE)
        assertEquals(Answer.NIGHT, b.answer)
        assertFalse(b.grab(.5, .7))
    }

    @Test fun `turning the phone drops the finger and nothing else`() {
        val b = bed()
        b.run(4.0)
        b.pullTo(.75)
        b.turned()
        b.rest = .7
        assertFalse(b.held)
        assertNull(b.answer)
        assertTrue(b.showsButtons)
        b.run(2.0)
        assertEquals(.7, b.cover, .02)
        b.drag(.5, .99) // The lost finger moves on.
        b.run(.5)
        assertEquals(.7, b.cover, .02)
    }

    @Test fun `a call ends it at once, whatever it was doing`() {
        for (at in listOf(.2, 1.0, 3.0)) {
            val b = bed()
            b.run(at)
            b.interrupt()
            assertEquals(Stage.GONE, b.stage)
            assertNull(b.answer)
            assertFalse(b.moving)
        }
        val pulling = bed()
        pulling.run(4.0)
        pulling.pullTo(.8)
        pulling.interrupt()
        pulling.run(1.0)
        assertEquals(Stage.GONE, pulling.stage)
        assertNull(pulling.answer)
    }

    @Test fun `the free part of the screen is not the blanket`() {
        val b = bed()
        assertFalse(b.grab(.5, .9)) // Still on its way up.
        b.run(4.0)
        assertFalse(b.grab(.5, .2))
        assertTrue(b.grab(.5, .5))
    }

    @Test fun `with animations off it is simply there`() {
        val b = bed(calm = true)
        assertEquals(.56, b.cover, .0)
        assertTrue(b.showsButtons)
        assertFalse(b.moving)
        b.grab(.5, .6)
        val seen = HashSet<Double>()
        b.drag(.5, .7)
        repeat(30) {
            b.step(1 / 60.0)
            seen += b.cover
        }
        assertEquals(1, seen.size) // No tugging shake.
        assertTrue(b.edge.all { it == .0 })
        b.letGo()
        b.step(1 / 60.0)
        assertEquals(.56, b.cover, .0)
        b.choose(Answer.MORE)
        assertEquals(Stage.GONE, b.stage)
    }

    @Test fun `with animations off you can still pull it down`() {
        val b = bed(calm = true)
        b.pullTo(.95)
        assertEquals(Answer.MORE, b.answer)
    }

    @Test fun `stays sane however wildly it is pulled`() {
        val b = bed()
        b.run(4.0)
        var up = false
        repeat(400) {
            if (b.stage != Stage.TUCK) return@repeat
            if (!b.held) b.grab(.5, .5)
            b.drag(if (up) .0 else 1.0, if (up) -.5 else .7)
            up = !up
            b.step(if (it % 7 == 0) 3.0 else 1 / 60.0)
            assertTrue(b.cover in -.4..1.0)
            assertTrue(b.edge.all { e -> abs(e) <= 90 })
        }
    }
}
