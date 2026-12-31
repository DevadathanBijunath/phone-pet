package dev.phonepet.pets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Catches the usual slips when somebody adds a pet. */
class PetsTest {
    private fun turn(shape: DoubleArray): Double {
        val n = shape.size / 2
        return (0 until n).sumOf { i ->
            val j = (i + 1) % n
            shape[i * 2] * shape[j * 2 + 1] - shape[j * 2] * shape[i * 2 + 1]
        }
    }

    @Test fun `ids are different and simple`() {
        assertEquals(ALL_PETS.size, ALL_PETS.map { it.id }.toSet().size)
        for (pet in ALL_PETS) assertTrue(pet.id, pet.id.matches(Regex("[a-z]+")))
    }

    @Test fun `every pet can be drawn`() {
        for (pet in ALL_PETS) {
            val corners = pet.body.size / 2
            val heights = pet.body.filterIndexed { i, _ -> i % 2 == 1 }
            assertTrue("${pet.id}: body needs 6 to 18 corners", pet.body.size % 2 == 0 && corners in 6..18)
            assertTrue("${pet.id}: go round the body clockwise", turn(pet.body) > 0)
            assertTrue("${pet.id}: stand on the floor", heights.all { it <= 0 && it > -330 })
            assertTrue("${pet.id}: needs a coat", pet.coats.isNotEmpty())
            pet.ears?.let { assertEquals("${pet.id}: ears need six widths", 6, it.width.size) }
            assertEquals("${pet.id}: stripes are four numbers each", 0, pet.stripes.size % 4)
            pet.patch?.let {
                assertTrue("${pet.id}: patch needs 4 to 18 corners", it.size % 2 == 0 && it.size / 2 in 4..18)
                assertTrue("${pet.id}: go round the patch the other way", turn(it) < 0)
            }
        }
    }

    @Test fun `an unknown pet becomes the bunny`() {
        assertEquals(BUNNY, petCalled("dragon"))
        assertEquals(CAT, petCalled("cat"))
    }

    @Test fun `presents are never taken back`() {
        var before = emptyList<Wear>()
        for (days in 0..40) {
            val now = Wear.earned(days)
            assertTrue(now.containsAll(before))
            before = now
        }
        assertEquals(Wear.entries, before)
        assertEquals(emptyList<Wear>(), Wear.earned(0))
    }
}
