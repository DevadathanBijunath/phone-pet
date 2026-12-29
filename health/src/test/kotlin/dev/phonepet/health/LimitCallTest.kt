package dev.phonepet.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LimitCallTest {
    private val minute = PetHealth.MINUTE

    @Test fun `quiet while there is time left`() = assertNull(LimitCall.due(1, 0, -1))

    @Test fun `calls once at the limit and then every ten minutes`() {
        var last = -1
        val calls = (0L..50L).filter { over -> LimitCall.due(0, over * minute, last)?.also { last = it } != null }
        assertEquals(listOf(0L, 10L, 20L, 30L, 40L, 50L), calls)
    }

    @Test fun `far over the limit it calls once, not once for each missed time`() {
        assertEquals(5, LimitCall.due(0, 50 * minute, -1))
        assertNull(LimitCall.due(0, 50 * minute, 5))
    }
}
