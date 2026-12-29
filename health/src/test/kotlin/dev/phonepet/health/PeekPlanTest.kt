package dev.phonepet.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeekPlanTest {
    private val plan = PeekPlan()

    /** Seconds in which the pet was on the screen. */
    private fun shown(seconds: IntRange, inApp: Boolean = true, state: PetState = PetState.HEALTHY) =
        seconds.filter { plan.update(it * 1000L, inApp, state) }

    @Test fun `never comes outside the picked apps`() =
        assertEquals(emptyList<Int>(), shown(0..1000, inApp = false, state = PetState.VERY_SICK))

    @Test fun `comes soon after opening, then leaves`() = assertEquals((3..10).toList(), shown(0..200))

    @Test fun `comes more often when it feels worse`() {
        val healthy = shown(0..1200).size
        val sick = PeekPlan().let { p -> (0..1200).count { p.update(it * 1000L, true, PetState.VERY_SICK) } }
        assertTrue("$healthy and $sick", sick > healthy * 4)
    }

    @Test fun `comes at once when it gets worse`() {
        shown(0..60)
        assertTrue(plan.update(61_000, true, PetState.TIRED))
    }

    @Test fun `does not come at once when it gets better`() {
        shown(0..60, state = PetState.SICK)
        assertFalse(plan.update(61_000, true, PetState.TIRED))
    }

    @Test fun `leaves with the app, and jumping back in does not bring it straight back`() {
        shown(0..5)
        assertFalse(plan.update(6_000, false, PetState.HEALTHY))
        assertEquals((36..43).toList(), shown(8..100))
    }

    @Test fun `stays away for longer when sent away`() {
        shown(0..5, state = PetState.SICK)
        plan.sendAway(5_000)
        assertEquals(125, shown(6..300, state = PetState.SICK).first())
    }
}
