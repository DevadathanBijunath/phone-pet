package dev.phonepet.bunny

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PlaygroundTest {
    private fun place(mood: Mood = Mood.HEALTHY) = Playground(Bunny(mood).apply { room = 180.0 })
    private fun Playground.wait(seconds: Double, each: () -> Unit = {}) = repeat((seconds * 60).toInt()) {
        step(1 / 60.0)
        each()
    }

    @Test fun `a well pet fetches its food and then goes home`() {
        repeat(20) {
            val place = place()
            place.feed(Food.CARROT)
            var munched = false
            place.wait(9.0) { munched = munched || place.pet.move == Move.MUNCH }
            assertTrue(munched)
            assertNull(place.toy)
            place.wait(4.0)
            assertEquals(0.0, place.pet.x, 60.0)
        }
    }

    @Test fun `a sick pet eats from your hand and a sleeping one does not`() {
        for (mood in listOf(Mood.SICK, Mood.VERY_SICK, Mood.SLEEPING)) {
            val place = place(mood)
            place.feed(Food.FISH)
            place.wait(.1)
            val toy = place.toy!!
            assertTrue(place.grab(toy.x, toy.y))
            place.drag(place.pet.x, -70.0)
            place.wait(1.0)
            if (mood == Mood.SLEEPING) assertNotNull(place.toy) else assertNull("$mood", place.toy)
        }
    }

    @Test fun `the ball stays in the room and gets hit`() {
        for (mood in Mood.entries) {
            val place = place(mood)
            place.throwBall()
            var most = 0
            for (i in 0 until 3600) {
                place.step(1 / 60.0)
                val ball = place.toy!!
                if (i % 200 == 0 && place.grab(ball.x, ball.y)) place.release(tap = true)
                if (i % 370 == 5) place.pet.shake()
                most = maxOf(most, place.hits)
                assertTrue("$mood ${ball.x}, ${ball.y}", abs(ball.x) <= 300 && ball.y <= -30 && ball.y >= -431)
                assertTrue(abs(place.pet.x) <= 180)
            }
            if (mood == Mood.HEALTHY) assertTrue("most $most", most >= 3)
        }
    }

    @Test fun `asking again puts the toy away`() {
        val place = place()
        place.throwBall()
        place.throwBall()
        assertNull(place.toy)
        place.throwBall()
        place.feed(Food.FLY)
        assertEquals(Food.FLY, place.toy!!.food)
    }

    @Test fun `each place feels different`() {
        fun moveAt(x: Double, y: Double): Move? {
            val pet = Bunny(Mood.HEALTHY)
            pet.step(.02)
            pet.touch(x, y)
            return pet.move
        }
        assertEquals(Move.SNEEZE, moveAt(.0, -92.0))
        assertEquals(Move.GIGGLE, moveAt(10.0, -45.0))
        assertEquals(Move.FOOT, moveAt(82.0, -8.0))
        assertEquals(Move.FLINCH, moveAt(-60.0, -300.0))
        assertEquals(Move.BOOP, moveAt(.0, -190.0))
    }

    @Test fun `too much poking annoys it and then makes it dizzy`() {
        val pet = Bunny(Mood.HEALTHY)
        val seen = List(9) {
            pet.touch(10.0, -45.0)
            val move = pet.move
            pet.step(.05)
            pet.step(.05)
            move
        }
        assertEquals(Move.GIGGLE, seen[3])
        assertEquals(Move.HUFF, seen[4])
        assertTrue(pet.dizzy > 0)
    }

    @Test fun `it talks with its mouth and then shuts it`() {
        val pet = Bunny(Mood.HEALTHY)
        pet.listening = true
        repeat(60) { pet.step(1 / 60.0) }
        assertNull(pet.move)
        pet.listening = false
        pet.voice = .8
        repeat(20) { pet.step(1 / 60.0) }
        assertTrue(pet.mouthOpen.now > .5)
        pet.voice = null
        repeat(40) { pet.step(1 / 60.0) }
        assertEquals(0.0, pet.mouthOpen.now, .1)
    }
}
