package dev.phonepet.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitCallTest {
    private val minute = PetHealth.MINUTE

    @Test fun `quiet while there is time left`() = assertNull(LimitCall().due(1, 0))

    @Test fun `comes once at the limit and then every ten minutes`() {
        var last = LimitCall()
        val calls = (0L..50L).filter { over -> last.due(0, over * minute)?.also { last = it } != null }
        assertEquals(listOf(0L, 10L, 20L, 30L, 40L, 50L), calls)
    }

    @Test fun `far over the limit it comes once, not once for each missed time`() {
        val came = LimitCall().due(0, 50 * minute)
        assertEquals(LimitCall(5), came)
        assertNull(came!!.due(0, 50 * minute))
    }

    @Test fun `five more minutes are five minutes, and then it comes back`() {
        var last = LimitCall().due(0, 0)!!.moreTime(0)
        val calls = (0L..22L).filter { over ->
            val call = last.due(0, over * minute)
            if (call != null) last = call.moreTime(over * minute)
            call != null
        }
        assertEquals(listOf(5L, 10L, 15L, 20L), calls)
    }

    @Test fun `a promise is kept over the ten minute mark`() {
        val last = LimitCall(0).moreTime(8 * minute)
        assertNull(last.due(0, 10 * minute))
        assertNull(last.due(0, 13 * minute - 1))
        assertEquals(LimitCall(1), last.due(0, 13 * minute))
    }

    @Test fun `after good night it only comes at the next ten minutes`() {
        val back = LimitCall(0).moreTime(0).due(0, 5 * minute)!!
        assertNull(back.due(0, 9 * minute))
        assertEquals(LimitCall(1), back.due(0, 10 * minute))
    }

    @Test fun `is saved and read again`() {
        for (call in listOf(LimitCall(), LimitCall(3), LimitCall(2, 1_500_000))) {
            assertEquals(call, LimitCall.read(call.write("1798482600000/600000/"), "1798482600000/600000/"))
        }
    }

    @Test fun `reads what version 0_1_1 saved, and starts again on a new day`() {
        assertEquals(LimitCall(4), LimitCall.read("1798482600000/600000/4", "1798482600000/600000/"))
        assertEquals(LimitCall(), LimitCall.read("1798482600000/600000/4", "1798569000000/600000/"))
        assertEquals(LimitCall(), LimitCall.read("nonsense", "1798482600000/600000/"))
        assertEquals(LimitCall(), LimitCall.read("", "1798482600000/600000/"))
    }

    @Test fun `calls, alarms and the lock screen come first`() {
        assertFalse(Busy().any)
        assertTrue(Busy(locked = true).any)
        assertTrue(Busy(call = true).any)
        assertTrue(Busy(alarm = true).any)
    }
}
